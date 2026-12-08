package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.solver.ComplexLdl;
import io.github.grumpydrago.kilovolt.sim.util.LongIntMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Array form of the topology, rebuilt only when the topology changes. Splits the grid into
 * islands and factorises each island's admittance matrix once.
 *
 * <p>Model per island: the grid-forming source with the largest capacity is the <em>slack</em>
 * (reference) node with fixed voltage. Every other source and load is a current injection, so the
 * admittance matrix is constant between topology changes and only the right-hand side varies.
 *
 * <p><b>Phases.</b> With {@link SimSettings#threePhase()} each phase is solved as its own network with this one
 * matrix (an ideal neutral decouples them). Branch values are kept on the old single-phase-equivalent basis, so
 * equipment that only ever sees balanced three-phase power (everything above LV, and transformers) has its
 * impedance scaled by {@link #branchScale} = 3 per phase: a balanced load then gives exactly the drop and the
 * (equivalent) current it always did. LV conductors keep scale 1: a single-phase load on one of them is unchanged,
 * and three of them spread over the phases share the cable, as a four-core cable carries three circuits.
 *
 * <p>An LV branch can carry fewer than all three phases ({@link #branchPhases}: a single-pole breaker, a two-core
 * cable). Then each phase has its own reduced system, of the nodes that phase reaches from the slack, and each load
 * is put on a phase that reaches it ({@link #loadPhase}, {@link #loadServable}).
 */
final class CompiledGrid {
    // Nodes
    final long[] nodeIds;
    final double[] nodeNominal;
    /** 1 / nominal², for convergence checks without a square root per node. */
    final double[] nodeInvNominal2;
    final int[] nodeIsland;
    /**
     * Per phase: index in its island's reduced system for that phase; -1 for the slack node, a dead island, or a
     * node that phase doesn't reach.
     */
    final int[][] reducedOf;
    /** Per phase: whether the node is connected to its island's slack on that phase (false in a dead island). */
    final boolean[][] nodeReached;
    final LongIntMap nodeIndex;

    // Branches (open ones included, with branchIsland == -1)
    final long[] branchIds;
    final int[] branchFrom;
    final int[] branchTo;
    final double[] branchOhms;
    final double[] branchRatio;
    final double[] branchRated;
    final double[] branchLineFactor;
    final double[] branchX;
    /**
     * The phases it carries, as a {@link Phase#mask()}: all three except some LV branches in three-phase mode. Two-core
     * cable ({@link Phase#ANY_ONE}) is given its run's phase as the islands are built.
     */
    final int[] branchPhases;
    /** Per-phase impedance multiplier (and current multiplier back to the equivalent basis): 1 or 3. */
    final double[] branchScale;
    /**
     * MV / HV conductors in three-phase mode: the transformers' delta windings spread LV imbalance over the
     * phases, so they report (and heat with) the balanced equivalent, the sum of the phase currents.
     */
    final boolean[] branchBalanced;
    /**
     * Per-phase impedance multiplier: {@link #branchScale}, except LV conductors in three-phase mode, which take 1/2.
     * Their R and X are on the single-phase out-and-back basis (both conductors); with phases each phase conductor
     * is one of the two, and the neutral (the other) is solved on its own (see {@link Island#neutralLdl}).
     */
    final double[] branchZ;
    /** Carries a neutral alongside its phases: an LV conductor (not a transformer) in three-phase mode. */
    final boolean[] branchNeutral;
    final boolean[] branchTransformer;
    /** Per-phase series admittance, 1 / (z · (R + jX)) with z = {@link #branchZ}. */
    final double[] branchYRe;
    final double[] branchYIm;
    /** Where the LV neutral is earthed: transformer secondaries and grid-forming sources at LV. */
    final boolean[] nodeEarthed;
    /** Index in its island's neutral system, -1 if earthed or not on a neutral with an earth. */
    final int[] neutralOf;
    final int[] branchIsland;
    final LongIntMap branchIndex;

    // Loads
    final long[] loadIds;
    final int[] loadNode;
    final int[] loadPriority;
    /**
     * The phase a load actually draws from: the one it asked for if that reaches it, else one that does; a
     * three-phase load that may fall back runs on one phase if not all three reach it.
     */
    final Phase[] loadPhase;
    /** The phase a load asked for. */
    final Phase[] loadRequested;
    /** False if no phase the load can use reaches it (it gets nothing). */
    final boolean[] loadServable;
    final LongIntMap loadIndex;

    // Sources
    final long[] sourceIds;
    final int[] sourceNode;
    final boolean[] sourceForming;
    final double[] sourceMax;
    final double[] sourceSetpoint;
    /** Share of the phases that reach a source's node: it splits its output evenly over them. */
    final double[] sourceReach;
    final LongIntMap sourceIndex;

    final Island[] islands;
    /** Energised islands by their slack node's id. */
    final LongIntMap islandBySlack;
    final boolean threePhase;
    /** Islands whose factorisation was reused from the previous compile (diagnostics and tests). */
    int reusedIslands;

    /**
     * What an island's conductance matrix was built from, by id: if the next compile finds an island with
     * exactly the same, it reuses the factorisation. Compared in full, so a match is never a false one.
     */
    private record MatrixKey(long slackNode, long[] reducedNodeIds, long[] branchData, double[] branchValues) {
        boolean sameAs(MatrixKey o) {
            return slackNode == o.slackNode && Arrays.equals(reducedNodeIds, o.reducedNodeIds)
                    && Arrays.equals(branchData, o.branchData) && Arrays.equals(branchValues, o.branchValues);
        }
    }

    private record Factored(MatrixKey key, double[] couplingRe, double[] couplingIm, ComplexLdl ldl) {}

    private record FactorKey(long slackNode, int phase) {}

    /** Factorisations by slack node id and phase, for the next compile. */
    private final java.util.Map<FactorKey, Factored> factored = new java.util.HashMap<>();

    /** One phase's network in an island: the nodes it reaches (less the slack) and the branches carrying it. */
    static final class PhaseSystem {
        final int[] reducedNodes;
        final int[] branches;
        /** Coupling of each reduced node to the slack: the right-hand side gets coupling · V_slack. */
        final double[] couplingRe;
        final double[] couplingIm;
        final ComplexLdl ldl;
        final double[] workRe;
        final double[] workIm;

        PhaseSystem(int[] reducedNodes, int[] branches, double[] couplingRe, double[] couplingIm, ComplexLdl ldl) {
            this.reducedNodes = reducedNodes;
            this.branches = branches;
            this.couplingRe = couplingRe;
            this.couplingIm = couplingIm;
            this.ldl = ldl;
            this.workRe = new double[reducedNodes.length];
            this.workIm = new double[reducedNodes.length];
        }

        static final PhaseSystem EMPTY = new PhaseSystem(new int[0], new int[0], new double[0], new double[0], null);
    }

    /** One electrically connected part of the grid. */
    static final class Island {
        final int id;
        final int[] nodes;
        final int[] branches;
        final int[] loads;
        /** Loads ordered by priority (highest first), then id: shedding order. */
        final int[] loadsByPriority;
        final int[] sources;
        final int slackSource; // -1 if the island has no grid-forming source (dead)
        final int slackNode;
        /** Per phase; the same object three times when every branch carries all three phases. */
        final PhaseSystem[] systems;
        /** Every branch carries all three phases. */
        final boolean allPhases;
        /** Everything the island's solution depends on, by id (null for a dead island). */
        IslandKey key;
        /**
         * The island in the previous compile that was the same in every respect (its solution still holds, so it
         * carries over), or -1.
         */
        int previous = -1;
        /**
         * Every branch carries all three phases and every load draws from all three equally: the phases solve
         * alike, so one solve does.
         */
        final boolean balanced;
        /** Nodes of the neutral system (three-phase mode), in its order; see {@link CompiledGrid#neutralOf}. */
        int[] neutralNodes = new int[0];
        /** Branches carrying the neutral. */
        int[] neutralBranches = new int[0];
        /**
         * The neutral's admittance matrix, earthed nodes eliminated (they sit at 0 V), or null if the island has
         * no earthed neutral to solve.
         */
        ComplexLdl neutralLdl;
        double[] neutralRe = new double[0];
        double[] neutralIm = new double[0];

        Island(int id, int[] nodes, int[] branches, int[] loads, int[] loadsByPriority, int[] sources,
               int slackSource, int slackNode, PhaseSystem[] systems, boolean allPhases, boolean balanced) {
            this.id = id;
            this.nodes = nodes;
            this.branches = branches;
            this.loads = loads;
            this.loadsByPriority = loadsByPriority;
            this.sources = sources;
            this.slackSource = slackSource;
            this.slackNode = slackNode;
            this.systems = systems;
            this.allPhases = allPhases;
            this.balanced = balanced;
        }

        boolean energised() {
            return slackSource >= 0;
        }
    }

    private CompiledGrid(GridModel m, SimSettings settings, CompiledGrid previous) {
        threePhase = settings.threePhase();
        // ---- nodes
        int nN = m.nodes.size();
        nodeIds = new long[nN];
        nodeNominal = new double[nN];
        nodeInvNominal2 = new double[nN];
        nodeIndex = new LongIntMap(nN);
        int i = 0;
        for (GridModel.Node n : m.nodes.values()) {
            nodeIds[i] = n.id();
            nodeNominal[i] = n.nominalVolts();
            nodeInvNominal2[i] = 1 / (nodeNominal[i] * nodeNominal[i]);
            nodeIndex.put(n.id(), i);
            i++;
        }

        // ---- branches
        int nB = m.branches.size();
        branchIds = new long[nB];
        branchFrom = new int[nB];
        branchTo = new int[nB];
        branchOhms = new double[nB];
        branchRatio = new double[nB];
        branchRated = new double[nB];
        branchLineFactor = new double[nB];
        branchX = new double[nB];
        branchPhases = new int[nB];
        branchScale = new double[nB];
        branchBalanced = new boolean[nB];
        branchZ = new double[nB];
        branchNeutral = new boolean[nB];
        branchYRe = new double[nB];
        branchYIm = new double[nB];
        branchIsland = new int[nB];
        boolean[] closed = new boolean[nB];
        boolean[] transformer = branchTransformer = new boolean[nB];
        branchIndex = new LongIntMap(nB);
        i = 0;
        for (GridModel.Branch b : m.branches.values()) {
            branchIds[i] = b.id();
            branchFrom[i] = nodeIndex.get(b.from());
            branchTo[i] = nodeIndex.get(b.to());
            branchOhms[i] = Math.max(b.ohms(), settings.minBranchOhms());
            branchRatio[i] = b.ratio();
            branchRated[i] = b.ratedAmps();
            branchLineFactor[i] = b.circuit().lineCurrentFactor();
            branchX[i] = b.reactance();
            boolean aboveLv = nodeNominal[branchFrom[i]] > LV_LIMIT || nodeNominal[branchTo[i]] > LV_LIMIT;
            branchScale[i] = threePhase && (aboveLv || b.kind() == BranchKind.TRANSFORMER) ? 3 : 1;
            branchBalanced[i] = threePhase && aboveLv && b.kind() != BranchKind.TRANSFORMER;
            branchNeutral[i] = threePhase && !aboveLv && b.kind() != BranchKind.TRANSFORMER;
            branchPhases[i] = branchNeutral[i] ? b.phases() : Phase.ALL;
            branchZ[i] = branchNeutral[i] ? 0.5 : branchScale[i];
            double zr = branchZ[i] * branchOhms[i];
            double zx = branchZ[i] * branchX[i];
            double den = zr * zr + zx * zx;
            branchYRe[i] = zr / den;
            branchYIm[i] = -zx / den;
            closed[i] = b.closed();
            transformer[i] = b.kind() == BranchKind.TRANSFORMER;
            branchIndex.put(b.id(), i);
            i++;
        }

        // ---- loads
        int nL = m.loads.size();
        loadIds = new long[nL];
        loadNode = new int[nL];
        loadPriority = new int[nL];
        loadPhase = new Phase[nL];
        loadServable = new boolean[nL];
        loadRequested = new Phase[nL];
        Phase[] loadWants = loadRequested;
        boolean[] loadFallback = new boolean[nL];
        loadIndex = new LongIntMap(nL);
        i = 0;
        for (GridModel.Load l : m.loads.values()) {
            loadIds[i] = l.id();
            loadNode[i] = nodeIndex.get(l.node());
            loadPriority[i] = l.priority();
            loadWants[i] = l.phase();
            loadFallback[i] = l.singleFallback();
            loadPhase[i] = l.phase();
            loadServable[i] = true;
            loadIndex.put(l.id(), i);
            i++;
        }

        // ---- sources
        int nS = m.sources.size();
        sourceIds = new long[nS];
        sourceNode = new int[nS];
        sourceForming = new boolean[nS];
        sourceMax = new double[nS];
        sourceSetpoint = new double[nS];
        sourceReach = new double[nS];
        sourceIndex = new LongIntMap(nS);
        i = 0;
        for (GridModel.Source s : m.sources.values()) {
            sourceIds[i] = s.id();
            sourceNode[i] = nodeIndex.get(s.node());
            sourceForming[i] = s.kind() == SourceKind.GRID_FORMING;
            sourceMax[i] = s.maxWatts();
            sourceSetpoint[i] = s.setpointVolts();
            sourceIndex.put(s.id(), i);
            i++;
        }

        // ---- neutral earths (three-phase mode): transformer star points on the LV side, LV generators
        nodeEarthed = new boolean[nN];
        neutralOf = new int[nN];
        Arrays.fill(neutralOf, -1);
        if (threePhase) {
            for (int b = 0; b < nB; b++) {
                if (transformer[b] && nodeNominal[branchTo[b]] <= LV_LIMIT) {
                    nodeEarthed[branchTo[b]] = true;
                }
            }
            for (int s = 0; s < nS; s++) {
                if (sourceForming[s] && nodeNominal[sourceNode[s]] <= LV_LIMIT) {
                    nodeEarthed[sourceNode[s]] = true;
                }
            }
        }

        // ---- islands via union-find over closed branches
        int[] parent = new int[nN];
        for (i = 0; i < nN; i++) {
            parent[i] = i;
        }
        for (int b = 0; b < nB; b++) {
            if (closed[b]) {
                union(parent, branchFrom[b], branchTo[b]);
            }
        }
        nodeIsland = new int[nN];
        int[] rootToIsland = new int[nN];
        Arrays.fill(rootToIsland, -1);
        int islandCount = 0;
        for (i = 0; i < nN; i++) { // islands numbered in order of their lowest node id
            int r = find(parent, i);
            if (rootToIsland[r] < 0) {
                rootToIsland[r] = islandCount++;
            }
            nodeIsland[i] = rootToIsland[r];
        }

        List<IntList> islandNodes = lists(islandCount);
        List<IntList> islandBranches = lists(islandCount);
        List<IntList> islandLoads = lists(islandCount);
        List<IntList> islandSources = lists(islandCount);
        for (i = 0; i < nN; i++) {
            islandNodes.get(nodeIsland[i]).add(i);
        }
        for (int b = 0; b < nB; b++) {
            if (closed[b]) {
                branchIsland[b] = nodeIsland[branchFrom[b]];
                islandBranches.get(branchIsland[b]).add(b);
            } else {
                branchIsland[b] = -1;
            }
        }
        for (int l = 0; l < nL; l++) {
            islandLoads.get(nodeIsland[loadNode[l]]).add(l);
        }
        for (int s = 0; s < nS; s++) {
            islandSources.get(nodeIsland[sourceNode[s]]).add(s);
        }

        reducedOf = new int[3][nN];
        nodeReached = new boolean[3][nN];
        for (int p = 0; p < 3; p++) {
            Arrays.fill(reducedOf[p], -1);
        }
        int[] scratch = new int[nN];
        boolean[] mark = new boolean[nN];
        islands = new Island[islandCount];
        for (int k = 0; k < islandCount; k++) {
            islands[k] = buildIsland(k, islandNodes.get(k).toArray(), islandBranches.get(k).toArray(),
                    islandLoads.get(k).toArray(), islandSources.get(k).toArray(), previous, scratch, loadWants,
                    loadFallback);
            if (threePhase && islands[k].energised()) {
                buildNeutral(islands[k], previous, scratch, mark);
            }
        }
        islandBySlack = new LongIntMap(islandCount);
        for (Island is : islands) {
            if (is.energised()) {
                is.key = islandKey(is);
                islandBySlack.put(nodeIds[is.slackNode], is.id);
                int before = previous == null ? -1 : previous.islandBySlack.get(nodeIds[is.slackNode]);
                if (before >= 0 && previous.islands[before].key.sameAs(is.key)) {
                    is.previous = before;
                }
            }
        }
    }

    /**
     * The island's LV neutral: every branch that carries one, with the nodes on a stretch of neutral that reaches an
     * earth (the slack's node counts, if it is LV). Stretches with no earth float and are left out (their loads see
     * their phase voltage). Factorised here, per compile.
     */
    private void buildNeutral(Island is, CompiledGrid previous, int[] parent, boolean[] mark) {
        IntList branches = new IntList();
        for (int b : is.branches) {
            if (branchNeutral[b]) {
                branches.add(b);
            }
        }
        if (branches.size == 0) {
            return;
        }
        int[] nb = branches.toArray();
        // Union-find over the neutral, by node index (only this island's nodes are touched); mark: on the neutral,
        // then, for roots, reaches an earth.
        for (int n : is.nodes) {
            parent[n] = n;
            mark[n] = false;
        }
        for (int b : nb) {
            union(parent, branchFrom[b], branchTo[b]);
            mark[branchFrom[b]] = true;
            mark[branchTo[b]] = true;
        }
        boolean[] onNeutral = new boolean[is.nodes.length];
        for (int k = 0; k < is.nodes.length; k++) {
            onNeutral[k] = mark[is.nodes[k]];
            mark[is.nodes[k]] = false;
        }
        for (int k = 0; k < is.nodes.length; k++) {
            int n = is.nodes[k];
            if (onNeutral[k] && (nodeEarthed[n] || (n == is.slackNode && nodeNominal[n] <= LV_LIMIT))) {
                mark[find(parent, n)] = true;
            }
        }
        IntList order = new IntList();
        for (int k = 0; k < is.nodes.length; k++) {
            int n = is.nodes[k];
            boolean earth = nodeEarthed[n] || n == is.slackNode;
            if (onNeutral[k] && !earth && mark[find(parent, n)]) {
                neutralOf[n] = order.size;
                order.add(n);
            }
        }
        if (order.size == 0) {
            return;
        }
        int[] neutralNodes = order.toArray();
        // The matrix depends only on which nodes are in it and the branches: reuse last compile's if they match.
        MatrixKey key = matrixKey(is.slackNode, neutralNodes, nb);
        FactorKey at = new FactorKey(key.slackNode(), NEUTRAL);
        Factored old = previous == null ? null : previous.factored.get(at);
        ComplexLdl ldl;
        if (old != null && old.key().sameAs(key)) {
            ldl = old.ldl();
        } else {
            ComplexLdl.Builder builder = ComplexLdl.builder(order.size);
            for (int b : nb) {
                int rf = neutralOf[branchFrom[b]];
                int rt = neutralOf[branchTo[b]];
                if (rf >= 0) {
                    builder.addDiagonal(rf, branchYRe[b], branchYIm[b]);
                }
                if (rt >= 0) {
                    builder.addDiagonal(rt, branchYRe[b], branchYIm[b]);
                }
                if (rf >= 0 && rt >= 0) {
                    builder.addSymmetric(rf, rt, -branchYRe[b], -branchYIm[b]);
                }
            }
            ldl = builder.factor();
        }
        factored.put(at, new Factored(key, null, null, ldl));
        is.neutralNodes = neutralNodes;
        is.neutralBranches = nb;
        is.neutralLdl = ldl;
        is.neutralRe = new double[order.size];
        is.neutralIm = new double[order.size];
    }

    /**
     * Everything an energised island's solution depends on: its nodes, branches, loads and sources with all their
     * parameters, by id. Two islands with equal keys solve alike (settings don't change between compiles).
     */
    record IslandKey(long[] ids, double[] values) {
        boolean sameAs(IslandKey o) {
            return Arrays.equals(ids, o.ids) && Arrays.equals(values, o.values);
        }
    }

    private IslandKey islandKey(Island is) {
        int nIds = 1 + is.nodes.length + 5 * is.branches.length + 6 * is.loads.length + 3 * is.sources.length;
        int nValues = is.nodes.length + 9 * is.branches.length + 2 * is.sources.length;
        long[] ids = new long[nIds];
        double[] values = new double[nValues];
        int a = 0;
        int v = 0;
        ids[a++] = nodeIds[is.slackNode];
        for (int n : is.nodes) {
            ids[a++] = nodeIds[n];
            values[v++] = nodeNominal[n];
        }
        for (int b : is.branches) {
            ids[a++] = branchIds[b];
            ids[a++] = nodeIds[branchFrom[b]];
            ids[a++] = nodeIds[branchTo[b]];
            ids[a++] = branchPhases[b];
            ids[a++] = (branchTransformer[b] ? 1 : 0) | (branchBalanced[b] ? 2 : 0) | (branchNeutral[b] ? 4 : 0);
            values[v++] = branchOhms[b];
            values[v++] = branchRatio[b];
            values[v++] = branchX[b];
            values[v++] = branchZ[b];
            values[v++] = branchScale[b];
            values[v++] = branchRated[b];
            values[v++] = branchLineFactor[b];
            values[v++] = branchYRe[b];
            values[v++] = branchYIm[b];
        }
        for (int l : is.loads) {
            ids[a++] = loadIds[l];
            ids[a++] = nodeIds[loadNode[l]];
            ids[a++] = loadPriority[l];
            ids[a++] = loadRequested[l].ordinal();
            ids[a++] = loadPhase[l].ordinal();
            ids[a++] = loadServable[l] ? 1 : 0;
        }
        for (int s : is.sources) {
            ids[a++] = sourceIds[s];
            ids[a++] = nodeIds[sourceNode[s]];
            ids[a++] = sourceForming[s] ? 1 : 0;
            values[v++] = sourceMax[s];
            values[v++] = sourceSetpoint[s];
        }
        return new IslandKey(ids, values);
    }

    /** {@link FactorKey#phase} of an island's neutral system. */
    private static final int NEUTRAL = 3;

    static CompiledGrid compile(GridModel model, SimSettings settings) {
        return new CompiledGrid(model, settings, null);
    }

    /** Like {@link #compile}, reusing {@code previous}'s factorisation of every island that hasn't changed. */
    static CompiledGrid compile(GridModel model, SimSettings settings, CompiledGrid previous) {
        return new CompiledGrid(model, settings, previous);
    }

    private Island buildIsland(int id, int[] nodes, int[] branches, int[] loads, int[] sources,
                               CompiledGrid previous, int[] scratch, Phase[] loadWants, boolean[] loadFallback) {
        // Shedding order: priority desc, then id asc (loads[] is already in id order).
        Integer[] boxed = new Integer[loads.length];
        for (int t = 0; t < loads.length; t++) {
            boxed[t] = loads[t];
        }
        Arrays.sort(boxed, (a, b) -> {
            int c = Integer.compare(loadPriority[b], loadPriority[a]);
            return c != 0 ? c : Long.compare(loadIds[a], loadIds[b]);
        });
        int[] byPriority = new int[loads.length];
        for (int t = 0; t < loads.length; t++) {
            byPriority[t] = boxed[t];
        }

        // Slack: grid-forming source with the largest capacity; ties -> lowest id.
        int slack = -1;
        for (int s : sources) {
            if (sourceForming[s] && (slack < 0 || sourceMax[s] > sourceMax[slack])) {
                slack = s;
            }
        }
        boolean twin = false;
        for (int b : branches) {
            twin |= Phase.isAnyOne(branchPhases[b]);
        }
        if (twin) {
            resolveTwoCore(nodes, branches, slack < 0 ? -1 : sourceNode[slack], scratch);
        }
        boolean allPhases = true;
        for (int b : branches) {
            allPhases &= branchPhases[b] == Phase.ALL;
        }
        if (slack < 0) {
            boolean balanced = allPhases;
            for (int l : loads) {
                balanced &= loadPhase[l] == Phase.THREE;
            }
            for (int s : sources) {
                sourceReach[s] = 1; // nothing to reach it from: its capacity still counts (readouts, SCADA)
            }
            PhaseSystem[] none = {PhaseSystem.EMPTY, PhaseSystem.EMPTY, PhaseSystem.EMPTY};
            return new Island(id, nodes, branches, loads, byPriority, sources, -1, -1, none, allPhases, balanced);
        }
        int slackNode = sourceNode[slack];

        // Which nodes each phase reaches from the slack.
        for (int p = 0; p < 3; p++) {
            if (allPhases) {
                for (int n : nodes) {
                    nodeReached[p][n] = true;
                }
                continue;
            }
            for (int n : nodes) {
                scratch[n] = n;
            }
            for (int b : branches) {
                if ((branchPhases[b] & (1 << p)) != 0) {
                    union(scratch, branchFrom[b], branchTo[b]);
                }
            }
            int root = find(scratch, slackNode);
            for (int n : nodes) {
                nodeReached[p][n] = find(scratch, n) == root;
            }
        }

        // The phase each load draws from, and how much of each source's phases are there.
        boolean balanced = allPhases;
        for (int l : loads) {
            int reach = reachMask(loadNode[l]);
            Phase want = loadWants[l];
            if (!threePhase) {
                loadPhase[l] = want;
            } else if (want == Phase.THREE) {
                loadPhase[l] = reach == Phase.ALL || reach == 0 || !loadFallback[l] ? Phase.THREE : lowest(reach);
                loadServable[l] = reach == Phase.ALL || (reach != 0 && loadFallback[l]);
            } else {
                loadPhase[l] = (reach & want.mask()) != 0 || reach == 0 ? want : lowest(reach);
                loadServable[l] = reach != 0;
            }
            balanced &= loadPhase[l] == Phase.THREE;
        }
        for (int s : sources) {
            sourceReach[s] = threePhase ? Integer.bitCount(reachMask(sourceNode[s])) / 3.0 : 1;
        }

        PhaseSystem[] systems = new PhaseSystem[3];
        boolean reused = true;
        for (int p = 0; p < 3; p++) {
            if (allPhases && p > 0) {
                systems[p] = systems[0];
                for (int n : nodes) {
                    reducedOf[p][n] = reducedOf[0][n];
                }
                continue;
            }
            IntList reduced = new IntList();
            for (int n : nodes) {
                if (n != slackNode && nodeReached[p][n]) {
                    reducedOf[p][n] = reduced.size;
                    reduced.add(n);
                }
            }
            IntList carried = new IntList();
            for (int b : branches) {
                if ((branchPhases[b] & (1 << p)) != 0 && nodeReached[p][branchFrom[b]]) {
                    carried.add(b);
                }
            }
            int[] reducedNodes = reduced.toArray();
            int[] phaseBranches = carried.toArray();
            MatrixKey key = matrixKey(slackNode, reducedNodes, phaseBranches);
            FactorKey at = new FactorKey(key.slackNode(), p);
            Factored old = previous == null ? null : previous.factored.get(at);
            Factored now;
            if (old != null && old.key().sameAs(key)) {
                now = old;
            } else {
                reused = false;
                double[] couplingRe = new double[reducedNodes.length];
                double[] couplingIm = new double[reducedNodes.length];
                ComplexLdl ldl = assemble(p, phaseBranches, reducedNodes.length, couplingRe, couplingIm, null, null)
                        .factor();
                now = new Factored(key, couplingRe, couplingIm, ldl);
            }
            factored.put(at, now);
            systems[p] = new PhaseSystem(reducedNodes, phaseBranches, now.couplingRe(), now.couplingIm(), now.ldl());
        }
        if (reused) {
            reusedIslands++;
        }
        return new Island(id, nodes, branches, loads, byPriority, sources, slack, slackNode, systems, allPhases,
                balanced);
    }

    /**
     * Gives each run of two-core cable ({@link Phase#ANY_ONE} branches joined together) one phase: of those that
     * reach it from the slack (counting two-core cable as carrying all three), the one most of its branches prefer
     * (they prefer by position, so runs spread over the phases and keep theirs through a reload); ties go to the
     * lower phase.
     */
    private void resolveTwoCore(int[] nodes, int[] branches, int slackNode, int[] scratch) {
        if (slackNode >= 0) {
            for (int p = 0; p < 3; p++) {
                for (int n : nodes) {
                    scratch[n] = n;
                }
                for (int b : branches) {
                    if (Phase.isAnyOne(branchPhases[b]) || (branchPhases[b] & (1 << p)) != 0) {
                        union(scratch, branchFrom[b], branchTo[b]);
                    }
                }
                int root = find(scratch, slackNode);
                for (int n : nodes) {
                    nodeReached[p][n] = find(scratch, n) == root;
                }
            }
        }
        for (int n : nodes) {
            scratch[n] = n;
        }
        for (int b : branches) {
            if (Phase.isAnyOne(branchPhases[b])) {
                union(scratch, branchFrom[b], branchTo[b]);
            }
        }
        // Per run (by its root): the phases reaching it, and its branches' votes for a phase.
        java.util.Map<Integer, Integer> reach = new java.util.HashMap<>();
        java.util.Map<Integer, int[]> votes = new java.util.HashMap<>();
        for (int b : branches) {
            if (Phase.isAnyOne(branchPhases[b])) {
                int root = find(scratch, branchFrom[b]);
                int mask = slackNode >= 0 ? reachMask(branchFrom[b]) | reachMask(branchTo[b]) : 0;
                reach.merge(root, mask, (x, y) -> x | y);
                votes.computeIfAbsent(root, r -> new int[3])[Phase.preferredOf(branchPhases[b]).ordinal()]++;
            }
        }
        java.util.Map<Integer, Integer> chosen = new java.util.HashMap<>();
        reach.forEach((root, mask) -> {
            int[] v = votes.get(root);
            int usable = mask == 0 ? Phase.ALL : mask;
            int best = -1;
            for (int p = 0; p < 3; p++) {
                if ((usable & (1 << p)) != 0 && (best < 0 || v[p] > v[best])) {
                    best = p;
                }
            }
            chosen.put(root, 1 << best);
        });
        for (int b : branches) {
            if (Phase.isAnyOne(branchPhases[b])) {
                branchPhases[b] = chosen.get(find(scratch, branchFrom[b]));
            }
        }
    }

    /** The phases that reach node {@code n}, as a {@link Phase#mask()}. */
    int reachMask(int n) {
        return (nodeReached[0][n] ? 1 : 0) | (nodeReached[1][n] ? 2 : 0) | (nodeReached[2][n] ? 4 : 0);
    }

    private static Phase lowest(int mask) {
        return Phase.SINGLE[Integer.numberOfTrailingZeros(mask)];
    }

    private MatrixKey matrixKey(int slackNode, int[] reducedNodes, int[] branches) {
        long[] nodes = new long[reducedNodes.length];
        for (int t = 0; t < nodes.length; t++) {
            nodes[t] = nodeIds[reducedNodes[t]];
        }
        long[] data = new long[branches.length * 3];
        double[] values = new double[branches.length * 4];
        for (int t = 0; t < branches.length; t++) {
            int b = branches[t];
            data[3 * t] = branchIds[b];
            data[3 * t + 1] = nodeIds[branchFrom[b]];
            data[3 * t + 2] = nodeIds[branchTo[b]];
            values[4 * t] = branchOhms[b];
            values[4 * t + 1] = branchRatio[b];
            values[4 * t + 2] = branchX[b];
            values[4 * t + 3] = branchZ[b];
        }
        return new MatrixKey(nodeIds[slackNode], nodes, data, values);
    }

    /**
     * Factorises an island's matrix for phase {@code p} with extra shunt admittance on each reduced node. Used by the
     * heavy-load fallback, where loads are modelled as impedances inside the matrix.
     */
    ComplexLdl factorWithShunts(Island is, int p, double[] shuntRe, double[] shuntIm) {
        PhaseSystem sys = is.systems[p];
        return assemble(p, sys.branches, sys.reducedNodes.length, null, null, shuntRe, shuntIm).factor();
    }

    /**
     * Nodal admittance matrix of the reduced (slack-eliminated) system. For a branch with ratio a and
     * admittance y referred to its {@code to} side:
     * {@code Y_ff += y/a², Y_tt += y, Y_ft = Y_tf -= y/a} (a = 1 for plain conductors).
     */
    private ComplexLdl.Builder assemble(int p, int[] branches, int size, double[] couplingRe, double[] couplingIm,
                                        double[] shuntRe, double[] shuntIm) {
        ComplexLdl.Builder builder = ComplexLdl.builder(size);
        for (int b : branches) {
            double gr = branchYRe[b];
            double gi = branchYIm[b];
            double a = branchRatio[b];
            int rf = reducedOf[p][branchFrom[b]];
            int rt = reducedOf[p][branchTo[b]];
            if (rf >= 0) {
                builder.addDiagonal(rf, gr / (a * a), gi / (a * a));
            }
            if (rt >= 0) {
                builder.addDiagonal(rt, gr, gi);
            }
            if (rf >= 0 && rt >= 0) {
                builder.addSymmetric(rf, rt, -gr / a, -gi / a);
            } else if (couplingRe != null && rf >= 0) {
                couplingRe[rf] += gr / a; // moved to the right-hand side: -Y_fs · V_slack
                couplingIm[rf] += gi / a;
            } else if (couplingRe != null && rt >= 0) {
                couplingRe[rt] += gr / a;
                couplingIm[rt] += gi / a;
            }
        }
        if (shuntRe != null) {
            for (int r = 0; r < size; r++) {
                if (shuntRe[r] != 0 || shuntIm[r] != 0) {
                    builder.addDiagonal(r, shuntRe[r], shuntIm[r]);
                }
            }
        }
        return builder;
    }

    /** Nodes above this are MV / HV (always balanced three-phase). */
    static final double LV_LIMIT = 1_000;

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) {
            if (ra < rb) {
                parent[rb] = ra;
            } else {
                parent[ra] = rb;
            }
        }
    }

    private static List<IntList> lists(int count) {
        List<IntList> out = new ArrayList<>(count);
        for (int k = 0; k < count; k++) {
            out.add(new IntList());
        }
        return out;
    }

    private static final class IntList {
        int[] data = new int[4];
        int size;

        void add(int v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, size * 2);
            }
            data[size++] = v;
        }

        int[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
