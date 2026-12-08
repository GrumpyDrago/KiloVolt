package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The swing-equation / governor / AGC overlay in {@link GridEngine}. */
class FrequencyTest {
    private static final double KV11 = 11_000;

    /** One engine with a 1 MW machine and a load, stepped tick by tick. */
    private static final class Rig {
        final GridEngine engine = new GridEngine(SimSettings.defaults());
        final List<SimEvent> events = new ArrayList<>();
        long tick;
        double minHz;
        double maxHz;
        SimResult last;

        /** A 1 MW machine at node 1 feeding loads at node 2 over 1 Ω, starting balanced with {@code watts}. */
        private void plant(SourceDynamics dynamics, double watts) {
            last = engine.step(SimInputs.builder(++tick).edits(List.of(
                    new GridEdit.AddNode(1, KV11), new GridEdit.AddNode(2, KV11),
                    new GridEdit.AddBranch(1, 1, 2, BranchKind.CONDUCTOR, CircuitType.SINGLE_PHASE, 1.0, 1.0, 0, true),
                    new GridEdit.AddSource(1, 1, SourceKind.GRID_FORMING, 1e6, KV11),
                    new GridEdit.SetSourceDynamics(1, dynamics),
                    new GridEdit.AddLoad(1, 2, 0), new GridEdit.AddLoad(2, 2, -10))).loadDemand(1, watts).build());
        }

        private void demand(long load, double watts) {
            last = engine.step(SimInputs.builder(++tick).loadDemand(load, watts).build());
            events.addAll(last.events());
        }

        private double hz() {
            return last.islandOfNode(2).frequencyHz();
        }

        private void run(double seconds) {
            minHz = Double.MAX_VALUE;
            maxHz = 0;
            for (int i = 0; i < seconds * 20; i++) {
                last = engine.step(SimInputs.builder(++tick).build());
                events.addAll(last.events());
                minHz = Math.min(minHz, hz());
                maxHz = Math.max(maxHz, hz());
            }
        }
    }

    @Test
    void steadyLoadHoldsFiftyHertz() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 500_000);
        r.run(30);
        assertEquals(50, r.minHz, 0.01);
        assertEquals(50, r.maxHz, 0.01);
        assertTrue(r.events.isEmpty());
    }

    @Test
    void loadStepOnSteamPlantDipsThenRecovers() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 500_000);
        r.run(10);
        r.demand(1, 700_000);
        r.run(30);
        assertTrue(r.minHz < 49.8 && r.minHz > 48.8, "nadir " + r.minHz);
        r.run(120);
        assertEquals(50, r.hz(), 0.05, "AGC restored the frequency");
        assertTrue(r.events.isEmpty(), "no trip: " + r.events);
    }

    /**
     * After a load step only the swing equation runs while the frequency settles (the loads draw the same whatever
     * it is), and once it is back at rest the island isn't touched at all.
     */
    @Test
    void aSettlingIslandIsSteppedNotSolved() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 500_000);
        r.run(10);
        r.demand(1, 700_000);
        assertEquals(1, r.engine.lastSolvedIslands(), "the step itself is solved");
        double served = r.last.loadServedWatts(1);
        double hz = r.hz();
        r.last = r.engine.step(SimInputs.builder(++r.tick).build());
        assertEquals(0, r.engine.lastSolvedIslands(), "no power flow while it settles");
        assertNotEquals(hz, r.hz(), "but the frequency moves on");
        assertEquals(served, r.last.loadServedWatts(1), 1e-9);
        r.run(400);
        assertEquals(50, r.hz(), 1e-4, "back at rest");
        int solves = r.engine.solveCount();
        r.run(5);
        assertEquals(solves + 10, r.engine.solveCount(), "a solve every 10 ticks as before");
        assertEquals(0, r.engine.lastSolvedIslands(), "with nothing to do");
    }

    @Test
    void inverterBarelyDips() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 500_000);
        r.run(5);
        r.demand(1, 700_000);
        r.run(30);
        double steamNadir = r.minHz;

        Rig other = new Rig();
        other.plant(SourceDynamics.INVERTER, 500_000);
        other.run(5);
        other.demand(1, 700_000);
        other.run(30);
        assertTrue(other.minHz > 49.6, "inverter nadir " + other.minHz);
        assertTrue(other.minHz > steamNadir + 0.3, "steam " + steamNadir + " vs inverter " + other.minHz);
    }

    @Test
    void overloadSagsUntilProtectionTrips() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 500_000);
        r.run(5);
        r.demand(1, 1_300_000); // 30 % more than the machine can give
        r.run(30);
        assertTrue(r.minHz < GridEngine.TRIP_LOW_HZ, "sagged to " + r.minHz);
        assertTrue(r.events.stream().anyMatch(e -> e instanceof SimEvent.SourceTripped t && t.sourceId() == 1),
                "tripped: " + r.events);
    }

    @Test
    void sheddingBatteryChargingDoesNotSag() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 900_000);
        r.demand(2, 500_000); // charging priority: simply backs off
        r.run(30);
        assertTrue(r.minHz > 49.5, "charging load backed off: " + r.minHz);
        assertTrue(r.last.islandOfNode(2).shortage());
    }

    @Test
    void deadIslandHasNoFrequency() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 1000);
        r.last = r.engine.step(SimInputs.builder(++r.tick).sourceAvailable(1, 0).build());
        assertEquals(0, r.hz());
        assertEquals(0, r.last.islandOfNode(2).capacityWatts());
        r.last = r.engine.step(SimInputs.builder(++r.tick).sourceAvailable(1, 1e6).build());
        assertEquals(50, r.hz(), 1e-6, "black start begins at nominal");
        assertEquals(1e6 - r.last.islandOfNode(2).generationWatts(), r.last.islandOfNode(2).reserveWatts(), 1e-6);
    }

    @Test
    void parallelMachinesShareOneFrequency() {
        Rig r = new Rig();
        r.plant(SourceDynamics.STEAM, 600_000);
        r.last = r.engine.step(SimInputs.builder(++r.tick).edits(List.of(
                new GridEdit.AddSource(2, 2, SourceKind.GRID_FORMING, 1e6, KV11),
                new GridEdit.SetSourceDynamics(2, SourceDynamics.HYDRO))).build());
        r.run(60);
        assertEquals(50, r.minHz, 0.05, "a second machine joining unloaded is no disturbance");
        r.demand(1, 1_000_000);
        r.run(60);
        assertTrue(r.minHz > 48.5 && r.minHz < 49.9, "two machines share the step: " + r.minHz);
        r.run(120);
        assertEquals(50, r.hz(), 0.05);
        assertTrue(r.events.isEmpty());
    }
}
