package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.solver.SparseLdl;
import io.github.grumpydrago.kilovolt.sim.util.LongIntMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Array form of the topology, rebuilt only when the topology changes. Splits the grid into
 * islands and factorises each island's conductance matrix once.
 *
 * <p>Model per island: the grid-forming source with the largest capacity is the <em>slack</em>
 * (reference) node with fixed voltage. Every other source and load is a current injection, so the
 * conductance matrix is constant between topology changes and only the right-hand side varies.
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
    final int[] branchIsland;
    final LongIntMap branchIndex;

    // Loads
    final long[] loadIds;
    final int[] loadNode;
    final int[] loadPriority;
    final LongIntMap loadIndex;

    // Sources
    final long[] sourceIds;
    final int[] sourceNode;
    final boolean[] sourceForming;
    final double[] sourceMax;
    final double[] sourceSetpoint;
    final LongIntMap sourceIndex;

    final Island[] islands;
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

    private record Factored(MatrixKey key, double[] slackCoupling, SparseLdl ldl) {}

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
        final double[] slackCoupling;
        final SparseLdl ldl;
        final double[] work;

        Island(int id, int[] nodes, int[] branches, int[] loads, int[] loadsByPriority, int[] sources,
               int slackSource, int slackNode, int[] reducedNodes, double[] slackCoupling, SparseLdl ldl) {
            this.id = id;
            this.nodes = nodes;
            this.branches = branches;
            this.loads = loads;
            this.loadsByPriority = loadsByPriority;
            this.sources = sources;
            this.slackSource = slackSource;
            this.slackNode = slackNode;
            this.reducedNodes = reducedNodes;
            this.slackCoupling = slackCoupling;
            this.ldl = ldl;
            this.work = new double[reducedNodes.length];
        }

        boolean energised() {
            return slackSource >= 0;
        }
    }

    private CompiledGrid(GridModel m, SimSettings settings, CompiledGrid previous) {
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
        branchIsland = new int[nB];
        boolean[] closed = new boolean[nB];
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
            closed[i] = b.closed();
            branchIndex.put(b.id(), i);
            i++;
        }

        // ---- loads
        int nL = m.loads.size();
        loadIds = new long[nL];
        loadNode = new int[nL];
        loadPriority = new int[nL];
        loadIndex = new LongIntMap(nL);
        i = 0;
        for (GridModel.Load l : m.loads.values()) {
            loadIds[i] = l.id();
            loadNode[i] = nodeIndex.get(l.node());
            loadPriority[i] = l.priority();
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
        if (slack < 0) {
            return new Island(id, nodes, branches, loads, byPriority, sources, -1, -1, new int[0], new double[0], null);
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
        double[] slackCoupling;
        SparseLdl ldl;
        if (old != null && old.key().sameAs(key)) {
            slackCoupling = old.slackCoupling();
            ldl = old.ldl();
            reusedIslands++;
        } else {
            slackCoupling = new double[reducedNodes.length];
            ldl = assemble(branches, reducedNodes.length, slackCoupling, null).factor();
        }
        factored.put(key.slackNode(), new Factored(key, slackCoupling, ldl));
        return new Island(id, nodes, branches, loads, byPriority, sources, slack, slackNode,
                reducedNodes, slackCoupling, ldl);
    }

    private MatrixKey matrixKey(int slackNode, int[] reducedNodes, int[] branches) {
        long[] nodes = new long[reducedNodes.length];
        for (int t = 0; t < nodes.length; t++) {
            nodes[t] = nodeIds[reducedNodes[t]];
        }
        long[] data = new long[branches.length * 3];
        double[] values = new double[branches.length * 2];
        for (int t = 0; t < branches.length; t++) {
            int b = branches[t];
            data[3 * t] = branchIds[b];
            data[3 * t + 1] = nodeIds[branchFrom[b]];
            data[3 * t + 2] = nodeIds[branchTo[b]];
            values[2 * t] = branchOhms[b];
            values[2 * t + 1] = branchRatio[b];
        }
        return new MatrixKey(nodeIds[slackNode], nodes, data, values);
    }

    /**
     * Factorises an island's matrix with extra shunt conductance on each reduced node. Used by the
     * heavy-load fallback, where loads are modelled as impedances inside the matrix.
     */
    SparseLdl factorWithShunts(Island is, double[] shunt) {
        return assemble(is.branches, is.reducedNodes.length, null, shunt).factor();
    }

    /**
     * Nodal conductance matrix of the reduced (slack-eliminated) system. For a branch with ratio a and
     * conductance g referred to its {@code to} side:
     * {@code G_ff += g/a², G_tt += g, G_ft = G_tf -= g/a} (a = 1 for plain conductors).
     */
    private SparseLdl.Builder assemble(int[] branches, int size, double[] slackCoupling, double[] shunt) {
        SparseLdl.Builder builder = SparseLdl.builder(size);
        for (int b : branches) {
            double g = 1.0 / branchOhms[b];
            double a = branchRatio[b];
            int rf = reducedOf[branchFrom[b]];
            int rt = reducedOf[branchTo[b]];
            if (rf >= 0) {
                builder.addDiagonal(rf, g / (a * a));
            }
            if (rt >= 0) {
                builder.addDiagonal(rt, g);
            }
            if (rf >= 0 && rt >= 0) {
                builder.addSymmetric(rf, rt, -g / a);
            } else if (slackCoupling != null && rf >= 0) {
                slackCoupling[rf] += g / a; // moved to the right-hand side: -G_fs · V_slack
            } else if (slackCoupling != null && rt >= 0) {
                slackCoupling[rt] += g / a;
            }
        }
        if (shunt != null) {
            for (int r = 0; r < size; r++) {
                if (shunt[r] > 0) {
                    builder.addDiagonal(r, shunt[r]);
                }
            }
        }
        return builder;
    }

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
