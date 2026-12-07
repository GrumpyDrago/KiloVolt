package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Power factor (reactive power, reactance) and three-phase operation. */
class AcPowerFlowTest {
    private static final CircuitType SP = CircuitType.SINGLE_PHASE;
    private static final SourceKind FORMING = SourceKind.GRID_FORMING;

    private GridEngine engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
    private long tick;

    private SimResult step(SimInputs.Builder b) {
        return engine.step(b.build());
    }

    private SimInputs.Builder at() {
        return SimInputs.builder(++tick);
    }

    private static GridEdit.AddBranch line(long id, long from, long to, double ohms, double x, double rated) {
        return new GridEdit.AddBranch(id, from, to, BranchKind.CONDUCTOR, SP, ohms, 1.0, rated, true, x);
    }

    private static void assertBalanced(SimResult r) {
        for (IslandSummary s : r.islands()) {
            if (s.energised()) {
                assertEquals(s.servedWatts() + s.lossesWatts(), s.generationWatts(),
                        1e-6 * Math.max(1, s.generationWatts()), "energy balance in island " + s.id());
            }
        }
    }

    /** Source at node 1 (230 V), load at node 2 behind one branch. */
    private SimResult radial(double ohms, double x, double watts, double vars) {
        return step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, ohms, x, 100), new GridEdit.AddSource(1, 1, FORMING, 1e6, 230),
                        new GridEdit.AddLoad(1, 2, 0)))
                .loadDemand(1, watts, vars));
    }

    @Test
    void lowPowerFactorDrawsMoreCurrentForTheSamePower() {
        SimResult unity = radial(0.05, 0, 10_000, 0);
        double unityAmps = unity.branchAmps(1);
        engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        SimResult lagging = radial(0.05, 0, 10_000, 7_500); // PF 0.8
        assertEquals(10_000, lagging.loadServedWatts(1), 1e-6, "the load still gets its 10 kW");
        assertEquals(7_500, lagging.loadServedVars(1), 1e-6);
        assertEquals(1.25, lagging.branchAmps(1) / unityAmps, 0.01, "S / P = 1.25 times the current");
        assertEquals(1.5625, lagging.branchLossWatts(1) / unity.branchLossWatts(1), 0.02, "and 1.56 × the loss");
        assertBalanced(lagging);
        IslandSummary island = lagging.islands().getFirst();
        assertEquals(7_500, island.generationVars(), 1, "the source supplies the vars (no line reactance)");
        assertEquals(0.8, island.powerFactor(), 0.01);
    }

    @Test
    void reactanceDropsVoltageUnderInductiveLoadAndCapacitorsRaiseIt() {
        double x = 0.2;
        SimResult inductive = radial(0.01, x, 0, 20_000);
        assertTrue(inductive.nodeVolts(2) < 230 - 10, "20 kvar through 0.2 Ω sags the far end: " + inductive.nodeVolts(2));
        engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        SimResult capacitive = radial(0.01, x, 0, -20_000);
        assertTrue(capacitive.nodeVolts(2) > 230 + 10, "a capacitor bank raises it: " + capacitive.nodeVolts(2));
    }

    @Test
    void capacitorCorrectsPowerFactor() {
        step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.02, 0.01, 100), new GridEdit.AddSource(1, 1, FORMING, 1e6, 230),
                        new GridEdit.AddLoad(1, 2, 0), new GridEdit.AddLoad(2, 2, 0)))
                .loadDemand(1, 10_000, 7_500).loadDemand(2, 0, -7_500));
        SimResult r = step(at());
        double amps = r.branchAmps(1);
        assertEquals(10_000 / r.nodeVolts(2), amps, 0.5, "only the real current is left on the line");
        assertTrue(r.islands().getFirst().powerFactor() > 0.99);
    }

    @Test
    void generatorOutOfVarsSagsTheVoltage() {
        // 10 kW set (12.5 kVA): at 8 kW it has 7.5 kvar left; the load wants 12 kvar.
        SimResult r = step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.01, 0, 100), new GridEdit.AddSource(1, 1, FORMING, 10_000, 230),
                        new GridEdit.AddLoad(1, 2, 0)))
                .loadDemand(1, 8_000, 12_000));
        IslandSummary island = r.islands().getFirst();
        assertTrue(island.reactiveLimited(), "out of reactive capability");
        assertTrue(r.nodeVolts(1) < 225, "its terminal voltage sags: " + r.nodeVolts(1));
        SimResult ok = step(at().loadDemand(1, 8_000, 5_000));
        assertFalse(ok.islands().getFirst().reactiveLimited());
        assertEquals(230, ok.nodeVolts(1), 1e-6, "within capability it holds 230 V");
    }

    // ---- three-phase ------------------------------------------------------------------------------

    private void threePhase() {
        engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1).withThreePhase(true));
    }

    /** Source, a 32 A LV cable, and three 7 kW loads at its far end on the given phases. */
    private SimResult threeLoads(Phase a, Phase b, Phase c) {
        return step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.02, 0.001, 32), new GridEdit.AddSource(1, 1, FORMING, 1e6, 230),
                        new GridEdit.AddLoad(1, 2, 0, a), new GridEdit.AddLoad(2, 2, 0, b),
                        new GridEdit.AddLoad(3, 2, 0, c)))
                .loadDemand(1, 7_000).loadDemand(2, 7_000).loadDemand(3, 7_000));
    }

    @Test
    void spreadOverThePhasesThreeLoadsShareOneCable() {
        threePhase();
        SimResult r = threeLoads(Phase.L1, Phase.L2, Phase.L3);
        assertEquals(7_000 / 230.0, r.branchAmps(1), 1, "≈30 A in each phase, within the cable's 32 A");
        for (int p = 0; p < 3; p++) {
            assertEquals(r.branchPhaseAmps(1, 0), r.branchPhaseAmps(1, p), 1e-6, "phases balanced");
        }
        assertEquals(0, r.branchNeutralAmps(1), 0.05, "no neutral current when balanced");
        assertTrue(r.branchLoadFraction(1) < 1);
        assertBalanced(r);
        assertEquals(21_000, r.islands().getFirst().servedWatts(), 1e-6);
    }

    @Test
    void allOnOnePhaseOverloadsIt() {
        threePhase();
        SimResult r = threeLoads(Phase.L1, Phase.L1, Phase.L1);
        assertEquals(21_000 / 230.0, r.branchPhaseAmps(1, 0), 3, "≈91 A in L1");
        assertEquals(0, r.branchPhaseAmps(1, 1), 1e-9, "nothing in L2");
        assertEquals(r.branchPhaseAmps(1, 0), r.branchNeutralAmps(1), 0.5, "it all comes back in the neutral");
        assertTrue(r.branchLoadFraction(1) > 2.5, "nearly 3 × the cable's rating");
        assertTrue(r.nodePhaseVolts(2, 0) < r.nodePhaseVolts(2, 1) - 1.5, "L1 sags (≈1.8 V), L2 doesn't");
    }

    @Test
    void twoEqualPhasesPutThatCurrentInTheNeutral() {
        threePhase();
        step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.001, 0, 0), new GridEdit.AddSource(1, 1, FORMING, 1e6, 230),
                        new GridEdit.AddLoad(1, 2, 0, Phase.L1), new GridEdit.AddLoad(2, 2, 0, Phase.L2)))
                .loadDemand(1, 2_300).loadDemand(2, 2_300));
        SimResult r = step(at());
        assertEquals(10, r.branchNeutralAmps(1), 0.05, "two 10 A phases 120° apart: 10 A in the neutral");
    }

    @Test
    void balancedThreePhaseLoadDrawsAThirdPerPhase() {
        threePhase();
        SimResult r = step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.02, 0.001, 32), new GridEdit.AddSource(1, 1, FORMING, 1e6, 230),
                        new GridEdit.AddLoad(1, 2, 0, Phase.THREE)))
                .loadDemand(1, 21_000));
        assertEquals(21_000 / 3 / 230.0, r.branchAmps(1), 1);
        assertEquals(0, r.branchNeutralAmps(1), 1e-6);
        assertBalanced(r);
    }

    /**
     * Above LV everything is balanced: a three-phase load behind a transformer gives the same (equivalent)
     * currents with or without phases, while a single-phase one loads its transformer phase three times as hard.
     */
    @Test
    void transformerSeesBalancedLoadAsBeforeAndSinglePhaseAsThreeTimes() {
        double ratio = 11_000 / 230.0;
        double ohms = 0.02 * 230 * 230 / 50_000;
        double rated = 50_000 / 230.0;
        List<GridEdit> net = List.of(new GridEdit.AddNode(1, 11_000), new GridEdit.AddNode(2, 230),
                new GridEdit.AddBranch(1, 1, 2, BranchKind.TRANSFORMER, SP, ohms, ratio, rated, true, 2 * ohms),
                new GridEdit.AddSource(1, 1, FORMING, 1e7, 11_000));
        SimResult single = step(at().edits(net).edit(new GridEdit.AddLoad(1, 2, 0, Phase.THREE))
                .loadDemand(1, 30_000));
        double before = single.branchAmps(1);

        threePhase();
        SimResult balanced = step(at().edits(net).edit(new GridEdit.AddLoad(1, 2, 0, Phase.THREE))
                .loadDemand(1, 30_000));
        assertEquals(before, balanced.branchAmps(1), 0.01 * before, "balanced: as before");
        assertEquals(single.nodeVolts(2), balanced.nodeVolts(2), 0.05, "and the same voltage");

        threePhase();
        SimResult onePhase = step(at().edits(net).edit(new GridEdit.AddLoad(1, 2, 0, Phase.L2))
                .loadDemand(1, 30_000));
        assertEquals(3 * before, onePhase.branchAmps(1), 0.1 * before, "one phase: three times the loading (a little more: it sags further)");
        assertTrue(onePhase.branchLoadFraction(1) > 1.5, "30 kW on one phase of a 50 kVA transformer overloads it");
    }

    /**
     * Two generators share the island's vars by their headroom, not all on the slack: both report some, and
     * together they make up the island's total.
     */
    @Test
    void reactivePowerIsSharedAmongGenerators() {
        step(at().edits(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                        line(1, 1, 2, 0.01, 0.005, 1000),
                        new GridEdit.AddSource(1, 1, FORMING, 200_000, 230),
                        new GridEdit.AddSource(2, 2, FORMING, 100_000, 230),
                        new GridEdit.AddLoad(1, 2, 0)))
                .loadDemand(1, 60_000, 45_000));
        SimResult r = step(at());
        IslandSummary island = r.islands().getFirst();
        double q1 = r.sourceOutputVars(1);
        double q2 = r.sourceOutputVars(2);
        assertTrue(q1 > 0 && q2 > 0, "both supply vars: " + q1 + ", " + q2);
        assertEquals(island.generationVars(), q1 + q2, 1e-6 * Math.abs(island.generationVars()), "they add up");
        assertTrue(q1 > q2, "the bigger machine (more headroom) takes more: " + q1 + " vs " + q2);
    }
}
