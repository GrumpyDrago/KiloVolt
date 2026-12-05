package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import org.junit.jupiter.api.Test;

class GridSimulatorTest {

    private static void build(GridSimulator sim) {
        sim.queueEdit(new GridEdit.AddNode(1, 230));
        sim.queueEdit(new GridEdit.AddNode(2, 230));
        sim.queueEdit(new GridEdit.AddBranch(1, 1, 2, BranchKind.CONDUCTOR, CircuitType.SINGLE_PHASE,
                0.5, 1, 0, true));
        sim.queueEdit(new GridEdit.AddSource(1, 1, SourceKind.GRID_FORMING, 1e5, 230));
        sim.queueEdit(new GridEdit.AddLoad(1, 2, 0));
    }

    @Test
    void threadedAndInlineGiveIdenticalResults() {
        try (GridSimulator threaded = new GridSimulator(SimSettings.defaults(), true, "test-sim");
             GridSimulator inline = new GridSimulator(SimSettings.defaults(), false, "unused")) {
            build(threaded);
            build(inline);
            for (long t = 0; t < 50; t++) {
                double w = 500 + 37 * (t % 7);
                threaded.setLoadDemand(1, w);
                inline.setLoadDemand(1, w);
                threaded.endTick(t);
                inline.endTick(t);
                SimResult a = threaded.flush();
                SimResult b = inline.flush();
                assertEquals(b.tick(), a.tick());
                assertEquals(b.nodeVolts(2), a.nodeVolts(2), 0.0); // bit-identical
                assertEquals(b.sourceOutputWatts(1), a.sourceOutputWatts(1), 0.0);
            }
        }
    }

    @Test
    void resultsArriveOneTickLater() {
        try (GridSimulator sim = new GridSimulator(SimSettings.defaults(), false, "unused")) {
            assertSame(SimResult.EMPTY, sim.collect());
            build(sim);
            sim.setLoadDemand(1, 1000);
            sim.endTick(0);
            SimResult next = sim.collect(); // start of tick 1
            assertEquals(0, next.tick());
            assertEquals(1000, next.loadServedWatts(1), 1e-6);
        }
    }

    @Test
    void changesMadeWhileBusyAreNotLost() {
        try (GridSimulator sim = new GridSimulator(SimSettings.defaults().withSolveIntervalTicks(1), true, "test-sim")) {
            build(sim);
            sim.endTick(0);
            // Without collecting, keep changing demand; endTick skips while in flight, batching values.
            for (long t = 1; t <= 5; t++) {
                sim.setLoadDemand(1, 100 * t);
                sim.endTick(t);
            }
            sim.flush();
            sim.endTick(6); // hands over anything still batched
            SimResult r = sim.flush();
            assertEquals(500, r.loadDemandWatts(1), 1e-9);
        }
    }

    @Test
    void solverThreadStopsOnClose() throws InterruptedException {
        GridSimulator sim = new GridSimulator(SimSettings.defaults(), true, "kv-close-test");
        build(sim);
        sim.endTick(0);
        sim.close();
        Thread.sleep(50);
        boolean alive = Thread.getAllStackTraces().keySet().stream()
                .anyMatch(t -> t.getName().equals("kv-close-test") && t.isAlive());
        assertFalse(alive);
        sim.endTick(1); // ignored after close, must not throw
    }
}
