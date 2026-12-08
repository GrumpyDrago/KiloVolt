package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.Cables;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GridEngineTest {
    private static final CircuitType SP = CircuitType.SINGLE_PHASE;
    private static final SourceKind FORMING = SourceKind.GRID_FORMING;
    private static final SourceKind FOLLOWING = SourceKind.GRID_FOLLOWING;

    private final GridEngine engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
    private long tick;

    private SimResult step(GridEdit... edits) {
        return engine.step(SimInputs.builder(++tick).edits(List.of(edits)).build());
    }

    private SimResult demand(long loadId, double watts) {
        return engine.step(SimInputs.builder(++tick).loadDemand(loadId, watts).build());
    }

    private static GridEdit resistor(long id, long from, long to, double ohms) {
        return new GridEdit.AddBranch(id, from, to, BranchKind.CONDUCTOR, SP, ohms, 1.0, 0, true);
    }

    private static void assertBalanced(SimResult r) {
        for (IslandSummary s : r.islands()) {
            if (s.energised()) {
                assertEquals(s.servedWatts() + s.lossesWatts(), s.generationWatts(),
                        1e-6 * Math.max(1, s.generationWatts()), "energy balance in island " + s.id());
            }
        }
    }

    /** An edit to one island reuses the other island's factorisation, and the answers are unchanged. */
    @Test
    void recompileReusesUntouchedIslands() {
        List<GridEdit> setup = List.of(
                new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.5),
                new GridEdit.AddSource(1, 1, FORMING, 1e5, 230), new GridEdit.AddLoad(1, 2, 0),
                new GridEdit.AddNode(10, 230), new GridEdit.AddNode(11, 230), new GridEdit.AddNode(12, 230),
                resistor(10, 10, 11, 0.3), resistor(11, 11, 12, 0.4),
                new GridEdit.AddSource(2, 10, FORMING, 1e5, 230), new GridEdit.AddLoad(2, 12, 0));
        engine.step(SimInputs.builder(++tick).edits(setup).loadDemand(1, 2000).loadDemand(2, 3000).build());
        SimResult before = demand(2, 3000);

        SimResult after = step(new GridEdit.AddNode(3, 230), resistor(2, 2, 3, 0.2), new GridEdit.AddLoad(3, 3, 0));
        assertEquals(1, engine.lastReusedIslands(), "island B reused");
        assertEquals(before.nodeVolts(12), after.nodeVolts(12), 1e-9, "island B unchanged");

        // A fresh engine given the same model from scratch agrees exactly.
        GridEngine fresh = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        List<GridEdit> all = new java.util.ArrayList<>(setup);
        all.addAll(List.of(new GridEdit.AddNode(3, 230), resistor(2, 2, 3, 0.2), new GridEdit.AddLoad(3, 3, 0)));
        SimResult ref = fresh.step(SimInputs.builder(1).edits(all).loadDemand(1, 2000).loadDemand(2, 3000).build());
        for (long node : new long[] {1, 2, 3, 10, 11, 12}) {
            assertEquals(ref.nodeVolts(node), after.nodeVolts(node), 1e-9, "node " + node);
        }

        // Changing a branch in B (a thicker cable) must not reuse B's old factorisation.
        step(new GridEdit.RemoveBranch(11), resistor(11, 11, 12, 0.1));
        assertEquals(1, engine.lastReusedIslands(), "only A reused");
        SimResult thicker = demand(2, 3000);
        assertTrue(thicker.nodeVolts(12) > after.nodeVolts(12) + 1, "less drop on the thicker cable");
        assertBalanced(thicker);
    }

    @Test
    void singleLoadOnResistorMatchesQuadratic() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 1.0),
                new GridEdit.AddSource(1, 1, FORMING, 10_000, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 1000);

        // V(230 - V) / 1 Ω = 1000 W  ->  V = (230 + √(230² - 4000)) / 2
        double v = (230 + Math.sqrt(230 * 230 - 4000)) / 2;
        double i = 1000 / v;
        assertEquals(v, r.nodeVolts(2), 1e-6);
        assertEquals(1000, r.loadServedWatts(1), 1e-6);
        assertEquals(i, r.branchAmps(1), 1e-6);
        assertEquals(i * i, r.branchLossWatts(1), 1e-6);
        assertEquals(1000 + i * i, r.sourceOutputWatts(1), 1e-6);
        assertBalanced(r);
    }

    @Test
    void cableBranchReproducesCableSpecVoltageDrop() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                GridEdit.cable(1, 1, 2, Cables.LIGHT_LV, 20, SP),
                new GridEdit.AddSource(1, 1, FORMING, 1e6, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 3600);
        double amps = r.branchAmps(1);
        // The cable's reactance adds a small quadrature term at unity power factor.
        assertEquals(Cables.LIGHT_LV.voltageDrop(amps, 20, SP), 230 - r.nodeVolts(2), 1e-3);
        assertTrue(amps > 15 && amps < 17, "≈16 A at 3.6 kW");
    }

    @Test
    void threePhaseCableUsesLineCurrent() {
        CircuitType tp = CircuitType.THREE_PHASE;
        step(new GridEdit.AddNode(1, 400), new GridEdit.AddNode(2, 400),
                GridEdit.cable(1, 1, 2, Cables.HEAVY_LV, 50, tp),
                new GridEdit.AddSource(1, 1, FORMING, 1e6, 400), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 50_000);
        double lineAmps = r.branchAmps(1);
        // P = √3 · V · I  ->  ~72 A for 50 kW at ~400 V
        assertEquals(50_000 / (Math.sqrt(3) * r.nodeVolts(2)), lineAmps, 1e-6);
        assertEquals(Cables.HEAVY_LV.voltageDrop(lineAmps, 50, tp), 400 - r.nodeVolts(2), 1e-3);
        // Losses: 3 conductors × I² × R
        double expectedLoss = 3 * lineAmps * lineAmps * Cables.HEAVY_LV.ohmsPerMetre() * 50;
        assertEquals(expectedLoss, r.branchLossWatts(1), 1e-6);
    }

    @Test
    void seriesRunEqualsSingleBranch() {
        GridEngine chain = new GridEngine(SimSettings.defaults());
        SimInputs.Builder b = SimInputs.builder(1);
        for (int n = 0; n <= 10; n++) {
            b.edit(new GridEdit.AddNode(n, 230));
        }
        for (int n = 0; n < 10; n++) {
            b.edit(resistor(n, n, n + 1, 0.1));
        }
        b.edit(new GridEdit.AddSource(1, 0, FORMING, 1e5, 230)).edit(new GridEdit.AddLoad(1, 10, 0));
        chain.step(b.build());
        SimResult viaChain = chain.step(SimInputs.builder(2).loadDemand(1, 2000).build());

        step(new GridEdit.AddNode(0, 230), new GridEdit.AddNode(10, 230), resistor(1, 0, 10, 1.0),
                new GridEdit.AddSource(1, 0, FORMING, 1e5, 230), new GridEdit.AddLoad(1, 10, 0));
        SimResult direct = demand(1, 2000);

        assertEquals(direct.nodeVolts(10), viaChain.nodeVolts(10), 1e-9);
        assertEquals(direct.nodeVolts(10) + (230 - direct.nodeVolts(10)) / 2, viaChain.nodeVolts(5), 1e-9);
    }

    @Test
    void transformerStepsDownAndConservesPower() {
        double ratio = 11_000.0 / 230;
        step(new GridEdit.AddNode(1, 11_000), new GridEdit.AddNode(2, 230),
                new GridEdit.AddBranch(1, 1, 2, BranchKind.TRANSFORMER, SP, 0.01, ratio, 0, true),
                new GridEdit.AddSource(1, 1, FORMING, 1e6, 11_000), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 10_000);

        // Secondary EMF = 11 kV / ratio = 230 V; V(230 - V) / 0.01 Ω = 10 kW
        double v = (230 + Math.sqrt(230 * 230 - 4 * 100)) / 2;
        assertEquals(v, r.nodeVolts(2), 1e-6);
        double secondaryAmps = 10_000 / v;
        assertEquals(secondaryAmps, r.branchAmps(1), 1e-6);
        assertEquals(10_000 + secondaryAmps * secondaryAmps * 0.01, r.sourceOutputWatts(1), 1e-6);
        assertBalanced(r);
    }

    @Test
    void transformerFactoryRatings() {
        // 500 kVA, 11 kV -> 400 V three-phase: rated line current = 500k / (√3 · 400) ≈ 721.7 A
        GridEdit.AddBranch t = GridEdit.transformer(1, 1, 2, 11_000, 400, 500_000, 0.01, CircuitType.THREE_PHASE);
        assertEquals(500_000 / (Math.sqrt(3) * 400), t.ratedAmps(), 1e-6);
        assertEquals(11_000.0 / 400, t.ratio(), 1e-12);
        // 1 % of base impedance: 400² / 500k = 0.32 Ω -> 0.0032 Ω
        assertEquals(0.0032, t.ohms(), 1e-12);
    }

    @Test
    void islandWithoutGridFormingSourceIsDead() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.1),
                new GridEdit.AddSource(1, 1, FOLLOWING, 5000, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 1000);
        assertEquals(0, r.nodeVolts(2));
        assertEquals(0, r.loadServedWatts(1));
        assertEquals(0, r.loadSatisfaction(1));
        assertFalse(r.islandOfNode(2).energised());
        assertTrue(r.islandOfNode(2).shortage());
    }

    @Test
    void generatorOutOfFuelDropsTheIsland() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.1),
                new GridEdit.AddSource(1, 1, FORMING, 5000, 230), new GridEdit.AddLoad(1, 2, 0));
        demand(1, 1000);
        SimResult r = engine.step(SimInputs.builder(++tick).sourceAvailable(1, 0).build());
        assertFalse(r.islandOfNode(2).energised());
        assertEquals(0, r.loadServedWatts(1));
    }

    @Test
    void openingABreakerSplitsTheIsland() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                GridEdit.breaker(1, 1, 2, 32, SP, true),
                new GridEdit.AddSource(1, 1, FORMING, 10_000, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult closed = demand(1, 1000);
        assertEquals(1, closed.islands().size());
        assertEquals(1000, closed.loadServedWatts(1), 1e-6);

        SimResult open = step(new GridEdit.SetBranchClosed(1, false));
        assertEquals(2, open.islands().size());
        assertEquals(0, open.loadServedWatts(1));
        assertEquals(0, open.branchAmps(1));
        assertEquals(0, open.nodeVolts(2));
    }

    @Test
    void shortageShedsLowestPriorityFirst() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.001),
                new GridEdit.AddSource(1, 1, FORMING, 1000, 230),
                new GridEdit.AddLoad(10, 2, 10), new GridEdit.AddLoad(20, 2, 0));
        SimResult r = engine.step(SimInputs.builder(++tick).loadDemand(10, 600).loadDemand(20, 600).build());
        assertEquals(600, r.loadServedWatts(10), 1e-6);
        assertTrue(r.loadServedWatts(20) > 390 && r.loadServedWatts(20) <= 400 + 1e-6, "remainder after losses");
        assertTrue(r.islandOfNode(2).shortage());
        assertEquals(1000, r.sourceOutputWatts(1), 1.0);
        assertBalanced(r);
    }

    @Test
    void surplusRenewablesAreCurtailed() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), new GridEdit.AddNode(3, 230),
                resistor(1, 1, 2, 0.01), resistor(2, 3, 2, 0.01),
                new GridEdit.AddSource(1, 1, FORMING, 10_000, 230),
                new GridEdit.AddSource(2, 3, FOLLOWING, 5000, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 1000);
        double solar = r.sourceOutputWatts(2);
        assertTrue(solar >= 1000 - 1e-6 && solar < 1010, "solar covers the load, curtailed: " + solar);
        assertEquals(0, r.sourceOutputWatts(1), 1.0);
        assertBalanced(r);
    }

    @Test
    void slackWithSinkAbsorbsSurplus() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), new GridEdit.AddNode(3, 230),
                resistor(1, 1, 2, 0.01), resistor(2, 3, 2, 0.01),
                new GridEdit.AddSource(1, 1, FORMING, 10_000, 230),
                new GridEdit.AddSource(2, 3, FOLLOWING, 5000, 230), new GridEdit.AddLoad(1, 2, 0));
        engine.step(SimInputs.builder(++tick).sourceSink(1, 3000).build());
        SimResult r = demand(1, 1000);
        // 4000 W of solar would be needed for 1000 W of load plus 3000 W into the battery: all 5000 W is
        // available, so solar runs at ~4000 W and the forming source takes in ~3000 W.
        double solar = r.sourceOutputWatts(2);
        assertTrue(solar > 3990 && solar < 4100, "solar not curtailed down to the load: " + solar);
        assertEquals(-3000, r.sourceOutputWatts(1), 60, "battery absorbs the surplus");
        assertBalanced(r);

        // The sink is capped by the surplus itself.
        engine.step(SimInputs.builder(++tick).sourceSink(1, 50_000).build());
        r = demand(1, 1000);
        assertEquals(5000, r.sourceOutputWatts(2), 1e-6);
        assertEquals(-4000, r.sourceOutputWatts(1), 60);
        assertBalanced(r);
    }

    @Test
    void gridFormingSourcesShareByCapacity() {
        step(new GridEdit.AddNode(1, 400), new GridEdit.AddNode(2, 400), new GridEdit.AddNode(3, 400),
                resistor(1, 1, 2, 0.001), resistor(2, 3, 2, 0.001),
                new GridEdit.AddSource(1, 1, FORMING, 30_000, 400), // largest -> slack
                new GridEdit.AddSource(2, 3, FORMING, 10_000, 400), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 20_000);
        assertEquals(5_000, r.sourceOutputWatts(2), 1.0); // 10k / 40k of the need
        assertEquals(15_000, r.sourceOutputWatts(1), 20.0); // plus losses
        assertBalanced(r);
    }

    @Test
    void heavyLoadOnWeakLineCollapsesGracefully() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 1.0),
                new GridEdit.AddSource(1, 1, FORMING, 1e9, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = demand(1, 1e6);
        // Below 70 % (161 V) the load is an impedance Z = 161² / 1 MW: V = 230 · Z / (1 + Z)
        double z = 161.0 * 161.0 / 1e6;
        assertEquals(230 * z / (1 + z), r.nodeVolts(2), 1e-6);
        assertTrue(r.islandOfNode(2).converged());
        assertTrue(r.loadSatisfaction(1) < 0.01);
        assertBalanced(r);
    }

    @Test
    void overloadHeatsCableAndRaisesEvents() {
        GridEngine e = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1)
                .withThermalTimeConstantSeconds(1.0));
        e.step(SimInputs.builder(0)
                .edit(new GridEdit.AddNode(1, 230)).edit(new GridEdit.AddNode(2, 230))
                .edit(GridEdit.cable(1, 1, 2, Cables.LIGHT_LV, 1, SP))
                .edit(new GridEdit.AddSource(1, 1, FORMING, 1e6, 230)).edit(new GridEdit.AddLoad(1, 2, 0))
                .loadDemand(1, 230 * 24) // ~150 % of 16 A
                .build());
        ThermalStage worst = ThermalStage.NORMAL;
        int events = 0;
        for (long t = 20; t <= 200; t += 20) { // one second per step
            SimResult r = e.step(SimInputs.builder(t).build());
            events += r.events().size();
            worst = r.branchStage(1);
        }
        assertEquals(ThermalStage.CRITICAL, worst);
        assertTrue(events >= 2, "heats through the bands up to CRITICAL");

        e.step(SimInputs.builder(201).loadDemand(1, 0).build());
        SimResult cooled = null;
        for (long t = 220; t <= 600; t += 20) {
            cooled = e.step(SimInputs.builder(t).build());
        }
        assertEquals(ThermalStage.NORMAL, cooled.branchStage(1));
    }

    @Test
    void randomMeshedNetworksConserveEnergy() {
        Random rnd = new Random(1234);
        for (int trial = 0; trial < 25; trial++) {
            GridEngine e = new GridEngine(SimSettings.defaults());
            SimInputs.Builder b = SimInputs.builder(1);
            int n = 5 + rnd.nextInt(40);
            for (int i = 0; i < n; i++) {
                b.edit(new GridEdit.AddNode(i, 400));
            }
            int branchId = 0;
            for (int i = 1; i < n; i++) { // spanning tree
                b.edit(resistor(branchId++, rnd.nextInt(i), i, 0.001 + rnd.nextDouble() * 0.05));
            }
            for (int k = 0; k < n / 2; k++) { // extra meshes
                int a = rnd.nextInt(n);
                int c = rnd.nextInt(n);
                if (a != c) {
                    b.edit(resistor(branchId++, a, c, 0.001 + rnd.nextDouble() * 0.05));
                }
            }
            b.edit(new GridEdit.AddSource(0, 0, FORMING, 200_000, 400));
            for (int s = 1; s < 4; s++) {
                b.edit(new GridEdit.AddSource(s, rnd.nextInt(n), rnd.nextBoolean() ? FORMING : FOLLOWING,
                        rnd.nextDouble() * 30_000, 400));
            }
            for (int l = 0; l < n; l++) {
                b.edit(new GridEdit.AddLoad(l, l, rnd.nextInt(3)));
                b.loadDemand(l, rnd.nextDouble() * 4000);
            }
            SimResult r = e.step(b.build());
            assertEquals(0, e.rejectedEdits());
            assertEquals(1, r.islands().size());
            assertTrue(r.islands().get(0).converged());
            assertBalanced(r);
        }
    }

    @Test
    void solvesOnlyWhenDue() {
        GridEngine e = new GridEngine(SimSettings.defaults()); // interval 10
        e.step(SimInputs.builder(0)
                .edit(new GridEdit.AddNode(1, 230)).edit(new GridEdit.AddNode(2, 230))
                .edit(resistor(1, 1, 2, 0.1))
                .edit(new GridEdit.AddSource(1, 1, FORMING, 1e5, 230)).edit(new GridEdit.AddLoad(1, 2, 0))
                .loadDemand(1, 1000).build());
        assertEquals(1, e.solveCount());

        e.step(SimInputs.builder(1).build());
        e.step(SimInputs.builder(2).loadDemand(1, 1001).build()); // tiny change: not worth a solve
        assertEquals(1, e.solveCount());

        e.step(SimInputs.builder(3).loadDemand(1, 2000).build()); // big change: solve now
        assertEquals(2, e.solveCount());

        e.step(SimInputs.builder(13).build()); // interval elapsed
        assertEquals(3, e.solveCount());

        e.step(SimInputs.builder(14).edit(new GridEdit.SetBranchClosed(1, false)).build()); // topology
        assertEquals(4, e.solveCount());
    }

    @Test
    void invalidEditsAreRejectedNotThrown() {
        SimResult r = step(new GridEdit.AddNode(1, 230),
                resistor(1, 1, 99, 0.1),                 // missing node
                new GridEdit.AddLoad(1, 42, 0),          // missing node
                new GridEdit.AddNode(2, -5),             // bad voltage
                new GridEdit.RemoveBranch(7));           // unknown
        assertEquals(4, engine.rejectedEdits());
        assertEquals(1, r.islands().size());
    }

    /**
     * Only islands whose inputs changed are solved again; an island an edit didn't touch keeps its solution
     * through the recompile, and the answers still match a fresh engine's.
     */
    @Test
    void quietIslandsAreNotSolvedAgain() {
        List<GridEdit> setup = List.of(
                new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.5),
                new GridEdit.AddSource(1, 1, FORMING, 1e5, 230), new GridEdit.AddLoad(1, 2, 0),
                new GridEdit.AddNode(10, 230), new GridEdit.AddNode(11, 230), resistor(10, 10, 11, 0.3),
                new GridEdit.AddSource(2, 10, FORMING, 1e5, 230), new GridEdit.AddLoad(2, 11, 0));
        engine.step(SimInputs.builder(++tick).edits(setup).loadDemand(1, 2000).loadDemand(2, 3000).build());
        assertEquals(2, engine.lastSolvedIslands());
        SimResult before = step();
        assertEquals(0, engine.lastSolvedIslands(), "nothing changed, nothing solved");
        assertEquals(3000, before.loadServedWatts(2), 1e-6, "and the result still holds");

        demand(1, 2500);
        assertEquals(1, engine.lastSolvedIslands(), "only A");
        demand(1, 2500);
        assertEquals(0, engine.lastSolvedIslands(), "the same demand again is no change");

        SimResult after = step(new GridEdit.AddNode(3, 230), resistor(2, 2, 3, 0.2), new GridEdit.AddLoad(3, 3, 0));
        assertEquals(1, engine.lastSolvedIslands(), "B came through the recompile unchanged");
        assertEquals(before.nodeVolts(11), after.nodeVolts(11), 1e-12);
        assertEquals(3000, after.loadServedWatts(2), 1e-6);
        assertTrue(after.islandOfNode(10) != null && after.islandOfNode(10).id() == after.islandOfNode(11).id(),
                "B's summary carries its new id");

        GridEngine fresh = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        List<GridEdit> all = new java.util.ArrayList<>(setup);
        all.addAll(List.of(new GridEdit.AddNode(3, 230), resistor(2, 2, 3, 0.2), new GridEdit.AddLoad(3, 3, 0)));
        SimResult ref = fresh.step(SimInputs.builder(1).edits(all).loadDemand(1, 2500).loadDemand(2, 3000).build());
        for (long node : new long[] {1, 2, 3, 10, 11}) {
            assertEquals(ref.nodeVolts(node), after.nodeVolts(node), 1e-9, "node " + node);
        }
        for (long load : new long[] {1, 2, 3}) {
            assertEquals(ref.loadServedWatts(load), after.loadServedWatts(load), 1e-6, "load " + load);
        }
        assertBalanced(after);
    }

    /** A branch re-added between other nodes is attached to those: removing its old end leaves it alone. */
    @Test
    void aMovedBranchBelongsToItsNewNodes() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), new GridEdit.AddNode(3, 230),
                resistor(1, 1, 2, 0.1), new GridEdit.AddSource(1, 1, FORMING, 1e5, 230));
        step(resistor(1, 1, 3, 0.1));
        SimResult r = step(new GridEdit.RemoveNode(2));
        assertFalse(Double.isNaN(r.branchAmps(1)), "the branch now runs 1-3");
        assertEquals(230, r.nodeVolts(3), 1e-9);
        r = step(new GridEdit.RemoveNode(3));
        assertTrue(Double.isNaN(r.branchAmps(1)), "and goes with node 3");
    }

    @Test
    void removingANodeRemovesWhatIsAttached() {
        step(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230), resistor(1, 1, 2, 0.1),
                new GridEdit.AddSource(1, 1, FORMING, 1e5, 230), new GridEdit.AddLoad(1, 2, 0));
        SimResult r = step(new GridEdit.RemoveNode(2));
        assertTrue(Double.isNaN(r.nodeVolts(2)));
        assertTrue(Double.isNaN(r.branchAmps(1)));
        assertTrue(Double.isNaN(r.loadServedWatts(1)));
        assertEquals(230, r.nodeVolts(1), 1e-9);
    }
}
