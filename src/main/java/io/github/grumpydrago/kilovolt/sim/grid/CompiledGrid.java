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
 */
final class CompiledGrid {
    // Nodes
    final long[] nodeIds;
    final double[] nodeNominal;
    final int[] nodeIsland;
    final int[] reducedOf; // index in its island's reduced system, -1 for the slack node or a dead island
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
    final Phase[] loadPhase;
    final LongIntMap loadIndex;

    // Sources
    final long[] sourceIds;
    final int[] sourceNode;
    final boolean[] sourceForming;
    final double[] sourceMax;
    final double[] sourceSetpoint;
    final LongIntMap sourceIndex;

    final Island[] islands;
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

    /** Factorisations by slack node id, for the next compile. */
    private final java.util.Map<Long, Factored> factored = new java.util.HashMap<>();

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
        final int[] reducedNodes;
        /** Coupling of each reduced node to the slack: the right-hand side gets coupling · V_slack. */
        final double[] couplingRe;
        final double[] couplingIm;
        final ComplexLdl ldl;
        final double[] workRe;
        final double[] workIm;
        /** Every load draws from all three phases equally: the phases solve alike, so one solve does. */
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
               int slackSource, int slackNode, int[] reducedNodes, double[] couplingRe, double[] couplingIm,
               ComplexLdl ldl, boolean balanced) {
            this.id = id;
            this.nodes = nodes;
            this.branches = branches;
            this.loads = loads;
            this.loadsByPriority = loadsByPriority;
            this.sources = sources;
            this.slackSource = slackSource;
            this.slackNode = slackNode;
            this.reducedNodes = reducedNodes;
            this.couplingRe = couplingRe;
            this.couplingIm = couplingIm;
            this.ldl = ldl;
            this.workRe = new double[reducedNodes.length];
            this.workIm = new double[reducedNodes.length];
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
        nodeIndex = new LongIntMap(nN);
        int i = 0;
        for (GridModel.Node n : m.nodes.values()) {
            nodeIds[i] = n.id();
            nodeNominal[i] = n.nominalVolts();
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
        branchScale = new double[nB];
        branchBalanced = new boolean[nB];
        branchZ = new double[nB];
        branchNeutral = new boolean[nB];
        branchYRe = new double[nB];
        branchYIm = new double[nB];
        branchIsland = new int[nB];
        boolean[] closed = new boolean[nB];
        boolean[] transformer = new boolean[nB];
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
            boolean aboveLv = m.nodes.get(b.from()).nominalVolts() > LV_LIMIT
                    || m.nodes.get(b.to()).nominalVolts() > LV_LIMIT;
            branchScale[i] = threePhase && (aboveLv || b.kind() == BranchKind.TRANSFORMER) ? 3 : 1;
            branchBalanced[i] = threePhase && aboveLv && b.kind() != BranchKind.TRANSFORMER;
            branchNeutral[i] = threePhase && !aboveLv && b.kind() != BranchKind.TRANSFORMER;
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
        loadIndex = new LongIntMap(nL);
        i = 0;
        for (GridModel.Load l : m.loads.values()) {
            loadIds[i] = l.id();
            loadNode[i] = nodeIndex.get(l.node());
            loadPriority[i] = l.priority();
            loadPhase[i] = l.phase();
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

        reducedOf = new int[nN];
        Arrays.fill(reducedOf, -1);
        islands = new Island[islandCount];
        for (int k = 0; k < islandCount; k++) {
            islands[k] = buildIsland(k, islandNodes.get(k).toArray(), islandBranches.get(k).toArray(),
                    islandLoads.get(k).toArray(), islandSources.get(k).toArray(), previous);
            if (threePhase && islands[k].energised()) {
                buildNeutral(islands[k]);
            }
        }
    }

    /**
     * The island's LV neutral: every branch that carries one, with the nodes on a stretch of neutral that reaches an
     * earth (the slack's node counts, if it is LV). Stretches with no earth float and are left out (their loads see
     * their phase voltage). Factorised here, per compile.
     */
    private void buildNeutral(Island is) {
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
        // Union-find over the neutral, by node index (only this island's nodes are touched).
        java.util.Map<Integer, Integer> parent = new java.util.HashMap<>();
        for (int b : nb) {
            nUnion(parent, branchFrom[b], branchTo[b]);
        }
        java.util.Set<Integer> earthedRoots = new java.util.HashSet<>();
        for (int n : parent.keySet()) {
            if (nodeEarthed[n] || (n == is.slackNode && nodeNominal[n] <= LV_LIMIT)) {
                earthedRoots.add(nFind(parent, n));
            }
        }
        IntList order = new IntList();
        for (int n : is.nodes) {
            boolean earth = nodeEarthed[n] || n == is.slackNode;
            if (parent.containsKey(n) && !earth && earthedRoots.contains(nFind(parent, n))) {
                neutralOf[n] = order.size;
                order.add(n);
            }
        }
        if (order.size == 0) {
            return;
        }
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
        is.neutralNodes = order.toArray();
        is.neutralBranches = nb;
        is.neutralLdl = builder.factor();
        is.neutralRe = new double[order.size];
        is.neutralIm = new double[order.size];
    }

    private static int nFind(java.util.Map<Integer, Integer> parent, int x) {
        parent.putIfAbsent(x, x);
        int root = x;
        while (parent.get(root) != root) {
            root = parent.get(root);
        }
        while (parent.get(x) != root) {
            int next = parent.get(x);
            parent.put(x, root);
            x = next;
        }
        return root;
    }

    private static void nUnion(java.util.Map<Integer, Integer> parent, int a, int b) {
        int ra = nFind(parent, a);
        int rb = nFind(parent, b);
        if (ra != rb) {
            parent.put(Math.max(ra, rb), Math.min(ra, rb));
        }
    }

    static CompiledGrid compile(GridModel model, SimSettings settings) {
        return new CompiledGrid(model, settings, null);
    }

    /** Like {@link #compile}, reusing {@code previous}'s factorisation of every island that hasn't changed. */
    static CompiledGrid compile(GridModel model, SimSettings settings, CompiledGrid previous) {
        return new CompiledGrid(model, settings, previous);
    }

    private Island buildIsland(int id, int[] nodes, int[] branches, int[] loads, int[] sources,
                               CompiledGrid previous) {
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
        boolean balanced = true;
        for (int l : loads) {
            balanced &= loadPhase[l] == Phase.THREE;
        }
        if (slack < 0) {
            return new Island(id, nodes, branches, loads, byPriority, sources, -1, -1, new int[0], new double[0],
                    new double[0], null, balanced);
        }
        int slackNode = sourceNode[slack];

        int[] reducedNodes = new int[nodes.length - 1];
        int r = 0;
        for (int n : nodes) {
            if (n != slackNode) {
                reducedOf[n] = r;
                reducedNodes[r++] = n;
            }
        }

        MatrixKey key = matrixKey(slackNode, reducedNodes, branches);
        Factored old = previous == null ? null : previous.factored.get(key.slackNode());
        double[] couplingRe;
        double[] couplingIm;
        ComplexLdl ldl;
        if (old != null && old.key().sameAs(key)) {
            couplingRe = old.couplingRe();
            couplingIm = old.couplingIm();
            ldl = old.ldl();
            reusedIslands++;
        } else {
            couplingRe = new double[reducedNodes.length];
            couplingIm = new double[reducedNodes.length];
            ldl = assemble(branches, reducedNodes.length, couplingRe, couplingIm, null, null).factor();
        }
        factored.put(key.slackNode(), new Factored(key, couplingRe, couplingIm, ldl));
        return new Island(id, nodes, branches, loads, byPriority, sources, slack, slackNode,
                reducedNodes, couplingRe, couplingIm, ldl, balanced);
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
     * Factorises an island's matrix with extra shunt admittance on each reduced node. Used by the
     * heavy-load fallback, where loads are modelled as impedances inside the matrix.
     */
    ComplexLdl factorWithShunts(Island is, double[] shuntRe, double[] shuntIm) {
        return assemble(is.branches, is.reducedNodes.length, null, null, shuntRe, shuntIm).factor();
    }

    /**
     * Nodal admittance matrix of the reduced (slack-eliminated) system. For a branch with ratio a and
     * admittance y referred to its {@code to} side:
     * {@code Y_ff += y/a², Y_tt += y, Y_ft = Y_tf -= y/a} (a = 1 for plain conductors).
     */
    private ComplexLdl.Builder assemble(int[] branches, int size, double[] couplingRe, double[] couplingIm,
                                        double[] shuntRe, double[] shuntIm) {
        ComplexLdl.Builder builder = ComplexLdl.builder(size);
        for (int b : branches) {
            double gr = branchYRe[b];
            double gi = branchYIm[b];
            double a = branchRatio[b];
            int rf = reducedOf[branchFrom[b]];
            int rt = reducedOf[branchTo[b]];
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
