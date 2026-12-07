package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Branches that carry only some of the phases: single-pole breakers, two-core cables. */
class PhaseMaskTest {
    private static final CircuitType SP = CircuitType.SINGLE_PHASE;
    private static final SourceKind FORMING = SourceKind.GRID_FORMING;

    private GridEngine engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1).withThreePhase(true));
    private long tick;

    private static GridEdit.AddBranch line(long id, long from, long to, double ohms, int phases) {
        return new GridEdit.AddBranch(id, from, to, BranchKind.CONDUCTOR, SP, ohms, 1.0, 1000, true, 0, phases);
    }

    /** Source at node 1, the given branches, the given loads, each drawing {@code watts}. */
    private SimResult run(List<GridEdit> branches, List<GridEdit.AddLoad> loads, double watts) {
        List<GridEdit> edits = new ArrayList<>(List.of(new GridEdit.AddNode(1, 230), new GridEdit.AddNode(2, 230),
                new GridEdit.AddNode(3, 230), new GridEdit.AddNode(4, 230), new GridEdit.AddSource(1, 1, FORMING, 1e7, 230)));
        edits.addAll(branches);
        edits.addAll(loads);
        SimInputs.Builder b = SimInputs.builder(++tick).edits(edits);
        for (GridEdit.AddLoad l : loads) {
            b.loadDemand(l.id(), watts);
        }
        engine.step(b.build());
        return engine.step(SimInputs.builder(++tick).build());
    }

    private static void assertBalanced(SimResult r) {
        for (IslandSummary s : r.islands()) {
            if (s.energised()) {
                assertEquals(s.servedWatts() + s.lossesWatts(), s.generationWatts(),
                        1e-6 * Math.max(1, s.generationWatts()), "energy balance in island " + s.id());
            }
        }
    }

    /** A load asking for L1 behind a single-pole L2 breaker is on L2: only L2 (and the neutral) carry current. */
    @Test
    void singlePhaseLoadTakesThePhaseItsCircuitCarries() {
        SimResult r = run(List.of(line(1, 1, 2, 0.1, Phase.L2.mask())), List.of(new GridEdit.AddLoad(1, 2, 0, Phase.L1)),
                4_600);
        assertEquals(Phase.L2, r.loadPhase(1));
        assertEquals(Phase.L1, r.loadRequestedPhase(1));
        assertEquals(4_600, r.loadServedWatts(1), 1e-3, "fully served");
        assertEquals(0, r.branchPhaseAmps(1, 0), 1e-9, "nothing on L1");
        assertEquals(0, r.branchPhaseAmps(1, 2), 1e-9, "nothing on L3");
        assertTrue(r.branchPhaseAmps(1, 1) > 19, "20 A on L2: " + r.branchPhaseAmps(1, 1));
        assertEquals(r.branchPhaseAmps(1, 1), r.branchNeutralAmps(1), 0.05, "and back on the neutral");
        assertEquals(0, r.nodePhaseVolts(2, 0), 1e-9, "L1 isn't there");
        assertTrue(r.nodePhaseVolts(2, 1) > 225, "L2 is: " + r.nodePhaseVolts(2, 1));
        assertBalanced(r);
    }

    /** A single-pole L1 breaker then a single-pole L2 one: no phase gets through. */
    @Test
    void noPhaseThroughMeansNoSupply() {
        SimResult r = run(List.of(line(1, 1, 2, 0.05, Phase.L1.mask()), line(2, 2, 3, 0.05, Phase.L2.mask())),
                List.of(new GridEdit.AddLoad(1, 3, 0, Phase.L1)), 2_300);
        assertFalse(r.loadServable(1));
        assertEquals(0, r.loadServedWatts(1), 1e-9);
        assertEquals(2_300, r.loadDemandWatts(1), 1e-9, "it still asks");
        assertEquals(0, r.nodeVolts(3), 1e-9);
        assertBalanced(r);
    }

    /** A three-phase motor on one phase doesn't run; a single-phase machine wired for 3φ falls back to that phase. */
    @Test
    void threePhaseLoadNeedsAllThreeUnlessItCanFallBack() {
        List<GridEdit> net = List.of(line(1, 1, 2, 0.05, Phase.L3.mask()));
        SimResult r = run(net, List.of(new GridEdit.AddLoad(1, 2, 0, Phase.THREE),
                new GridEdit.AddLoad(2, 2, 0, Phase.THREE, true)), 3_000);
        assertFalse(r.loadServable(1));
        assertEquals(0, r.loadServedWatts(1), 1e-9, "a 3φ-only load gets nothing");
        assertEquals(Phase.L3, r.loadPhase(2), "the other runs on L3");
        assertEquals(3_000, r.loadServedWatts(2), 1e-3);
        assertBalanced(r);
    }

    /**
     * Three single-pole branches, one on each phase, side by side carry a balanced load as one three-pole branch
     * does (the phases are solved separately, but the result is the same). With an unbalanced load they would
     * differ, rightly: each brings its own neutral, three in parallel.
     */
    @Test
    void threeSinglePolesInParallelActLikeOneThreePole() {
        List<GridEdit.AddLoad> loads = List.of(new GridEdit.AddLoad(1, 2, 0, Phase.THREE));
        SimResult whole = run(List.of(line(1, 1, 2, 0.1, Phase.ALL)), loads, 6_000);
        engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1).withThreePhase(true));
        SimResult split = run(List.of(line(1, 1, 2, 0.1, Phase.L1.mask()), line(2, 1, 2, 0.1, Phase.L2.mask()),
                line(3, 1, 2, 0.1, Phase.L3.mask())), loads, 6_000);
        for (int p = 0; p < 3; p++) {
            assertEquals(whole.nodePhaseVolts(2, p), split.nodePhaseVolts(2, p), 1e-6, "phase " + p + " volts");
            assertEquals(whole.branchPhaseAmps(1, p), split.branchPhaseAmps(p + 1, p), 1e-6, "phase " + p + " amps");
        }
        assertEquals(whole.islands().getFirst().lossesWatts(), split.islands().getFirst().lossesWatts(), 1e-6);
        assertBalanced(split);
    }

    /**
     * A run of two-core cable carries one phase: every load on it is on that phase, the one most of its pieces
     * prefer (here L2, two to one) when that reaches it.
     */
    @Test
    void twoCoreRunCarriesOnePhase() {
        SimResult r = run(List.of(line(1, 1, 2, 0.05, Phase.anyOne(Phase.L2)), line(2, 2, 3, 0.05, Phase.anyOne(Phase.L2)),
                        line(3, 3, 4, 0.05, Phase.anyOne(Phase.L3))),
                List.of(new GridEdit.AddLoad(1, 2, 0, Phase.L1), new GridEdit.AddLoad(2, 3, 0, Phase.L3)), 1_000);
        assertEquals(Phase.L2, r.loadPhase(1));
        assertEquals(Phase.L2, r.loadPhase(2));
        assertEquals(0, r.branchPhaseAmps(1, 0), 1e-9);
        assertTrue(r.branchPhaseAmps(1, 1) > 8, "both loads on L2: " + r.branchPhaseAmps(1, 1));
        assertEquals(1_000, r.loadServedWatts(2), 1e-3);
        assertBalanced(r);
    }

    /** Behind a single-pole L1 breaker a two-core run takes L1, whatever it would have picked. */
    @Test
    void twoCoreRunTakesThePhaseThatReachesIt() {
        SimResult r = run(List.of(line(1, 1, 2, 0.05, Phase.L1.mask()), line(2, 2, 3, 0.05, Phase.anyOne(Phase.L3))),
                List.of(new GridEdit.AddLoad(1, 3, 0, Phase.L3)), 1_000);
        assertEquals(Phase.L1, r.loadPhase(1));
        assertEquals(1_000, r.loadServedWatts(1), 1e-3);
        assertTrue(r.branchPhaseAmps(2, 0) > 4, "on L1");
        assertBalanced(r);
    }

    /** A 3 kW inverter on a single-phase circuit puts all 3 kW on that phase, not a third of it. */
    @Test
    void sourceOnOnePhaseGivesItsWholeOutput() {
        List<GridEdit> net = List.of(line(1, 1, 2, 0.05, Phase.L2.mask()),
                new GridEdit.AddSource(2, 2, SourceKind.GRID_FOLLOWING, 3_000, 230));
        SimResult r = run(net, List.of(new GridEdit.AddLoad(1, 1, 0, Phase.L1)), 5_000);
        assertEquals(3_000, r.sourceOutputWatts(2), 30, "all of it");
        assertTrue(r.branchPhaseAmps(1, 1) > 12, "13 A back along L2: " + r.branchPhaseAmps(1, 1));
        assertBalanced(r);
    }

    /** A dead island (nothing grid-forming) still reports what its sources could give. */
    @Test
    void deadIslandKeepsItsCapacity() {
        SimResult r = engine.step(SimInputs.builder(++tick).edits(List.of(new GridEdit.AddNode(1, 230),
                new GridEdit.AddSource(1, 1, SourceKind.GRID_FOLLOWING, 2_000, 230))).build());
        assertFalse(r.islands().getFirst().energised());
        assertEquals(2_000, r.islands().getFirst().capacityWatts(), 1e-9);
    }

    /** Phases off: masks mean nothing, everything is one 230 V circuit. */
    @Test
    void masksAreIgnoredWithoutPhases() {
        engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        SimResult r = run(List.of(line(1, 1, 2, 0.05, Phase.L2.mask())),
                List.of(new GridEdit.AddLoad(1, 2, 0, Phase.THREE)), 2_000);
        assertEquals(2_000, r.loadServedWatts(1), 1e-3);
        assertTrue(r.loadServable(1));
    }
}
