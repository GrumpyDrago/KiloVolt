package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.util.LongIntMap;
import java.util.List;

/**
 * Immutable outcome of one solve. Safe to read from any thread once published.
 * Lookups by id return {@code NaN} (or {@code null} / {@code -1}) for unknown ids.
 */
public final class SimResult {
    public static final SimResult EMPTY = new SimResult(Long.MIN_VALUE, null, new double[0], new double[3][0],
            new double[0], new double[3][0], new double[0], new double[0], new double[0], new double[0], new double[0],
            new ThermalStage[0], new double[0], new double[0], new double[0], new double[0], new double[0],
            new double[0], List.of(), List.of());

    private final long tick;
    private final CompiledGrid grid;
    private final double[] nodeVolts;
    private final double[][] nodePhaseVolts;
    private final double[] branchAmps;
    private final double[][] branchPhaseAmps;
    private final double[] branchNeutralAmps;
    private final double[] branchWatts;
    private final double[] branchVars;
    private final double[] branchLossWatts;
    private final double[] branchHeat;
    private final ThermalStage[] branchStage;
    private final double[] loadDemand;
    private final double[] loadDemandVars;
    private final double[] loadServed;
    private final double[] loadServedVars;
    private final double[] sourceOutput;
    private final double[] sourceVars;
    private final List<IslandSummary> islands;
    private final List<SimEvent> events;

    SimResult(long tick, CompiledGrid grid, double[] nodeVolts, double[][] nodePhaseVolts, double[] branchAmps,
              double[][] branchPhaseAmps, double[] branchNeutralAmps, double[] branchWatts, double[] branchVars,
              double[] branchLossWatts, double[] branchHeat, ThermalStage[] branchStage, double[] loadDemand,
              double[] loadDemandVars, double[] loadServed, double[] loadServedVars, double[] sourceOutput,
              double[] sourceVars, List<IslandSummary> islands, List<SimEvent> events) {
        this.tick = tick;
        this.grid = grid;
        this.nodeVolts = nodeVolts;
        this.nodePhaseVolts = nodePhaseVolts;
        this.branchAmps = branchAmps;
        this.branchPhaseAmps = branchPhaseAmps;
        this.branchNeutralAmps = branchNeutralAmps;
        this.branchWatts = branchWatts;
        this.branchVars = branchVars;
        this.branchLossWatts = branchLossWatts;
        this.branchHeat = branchHeat;
        this.branchStage = branchStage;
        this.loadDemand = loadDemand;
        this.loadDemandVars = loadDemandVars;
        this.loadServed = loadServed;
        this.loadServedVars = loadServedVars;
        this.sourceOutput = sourceOutput;
        this.sourceVars = sourceVars;
        this.islands = List.copyOf(islands);
        this.events = List.copyOf(events);
    }

    /** Game tick this result was solved for. */
    public long tick() {
        return tick;
    }

    // ---- nodes

    /** Voltage magnitude at a node (with three phases, the mean of the three phase-to-neutral voltages). */
    public double nodeVolts(long nodeId) {
        int i = index(grid == null ? null : grid.nodeIndex, nodeId);
        return i < 0 ? Double.NaN : nodeVolts[i];
    }

    /** One phase's voltage magnitude at a node (0 = L1); all equal without three-phase. */
    public double nodePhaseVolts(long nodeId, int phase) {
        int i = index(grid == null ? null : grid.nodeIndex, nodeId);
        return i < 0 ? Double.NaN : nodePhaseVolts[phase][i];
    }

    /** Whether the solve modelled separate phases. */
    public boolean threePhase() {
        return grid != null && grid.threePhase;
    }

    /** Voltage as a fraction of the node's nominal voltage (1.0 = perfect). */
    public double nodeVoltsPerUnit(long nodeId) {
        int i = index(grid == null ? null : grid.nodeIndex, nodeId);
        return i < 0 ? Double.NaN : nodeVolts[i] / grid.nodeNominal[i];
    }

    /** Island the node belongs to, or {@code null} if unknown. */
    public IslandSummary islandOfNode(long nodeId) {
        int i = index(grid == null ? null : grid.nodeIndex, nodeId);
        return i < 0 ? null : islands.get(grid.nodeIsland[i]);
    }

    // ---- branches

    /**
     * Current in the most loaded phase (signed: positive when power flows from → to). On the same basis as
     * always: for MV / HV and transformers, the balanced-equivalent current.
     */
    public double branchAmps(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchAmps[i];
    }

    /** One phase's current (0 = L1), on the same basis as {@link #branchAmps}. */
    public double branchPhaseAmps(long branchId, int phase) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchPhaseAmps[phase][i];
    }

    /** Current in the neutral of an LV branch (the phases' imbalance); 0 without three-phase. */
    public double branchNeutralAmps(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchNeutralAmps[i];
    }

    /** Real power through a branch, delivered at its {@code to} side, W. */
    public double branchWatts(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchWatts[i];
    }

    /** Reactive power through a branch, delivered at its {@code to} side, var. */
    public double branchVars(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchVars[i];
    }

    /** |current| / rated current (the most loaded phase, or the neutral); NaN if unknown or unrated. */
    public double branchLoadFraction(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        if (i < 0 || grid.branchRated[i] <= 0) {
            return Double.NaN;
        }
        return Math.max(Math.abs(branchAmps[i]), branchNeutralAmps[i]) / grid.branchRated[i];
    }

    public double branchLossWatts(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchLossWatts[i];
    }

    /** Normalised heat: steady state is (I / I_rated)². */
    public double branchHeat(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchHeat[i];
    }

    public ThermalStage branchStage(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? null : branchStage[i];
    }

    // ---- loads

    public double loadDemandWatts(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        return i < 0 ? Double.NaN : loadDemand[i];
    }

    public double loadDemandVars(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        return i < 0 ? Double.NaN : loadDemandVars[i];
    }

    /** Reactive power the load actually draws, var. */
    public double loadServedVars(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        return i < 0 ? Double.NaN : loadServedVars[i];
    }

    /** The phase a load asked for, or null if unknown. */
    public io.github.grumpydrago.kilovolt.sim.Phase loadRequestedPhase(long loadId) {
        int i = grid == null ? -1 : grid.loadIndex.get(loadId);
        return i < 0 ? null : grid.loadRequested[i];
    }

    /** Whether any phase the load can use reaches it (false: it gets nothing); true if unknown. */
    public boolean loadServable(long loadId) {
        int i = grid == null ? -1 : grid.loadIndex.get(loadId);
        return i < 0 || grid.loadServable[i];
    }

    /** The phase a load is on (where it asked for one its supply doesn't carry, the one it got), or null if unknown. */
    public io.github.grumpydrago.kilovolt.sim.Phase loadPhase(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        return i < 0 ? null : grid.loadPhase[i];
    }

    /** Power the load actually receives. FE outlets should deliver this much. */
    public double loadServedWatts(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        return i < 0 ? Double.NaN : loadServed[i];
    }

    /** served / demand, 0..1. A load demanding nothing reports 1 when energised, 0 when dead. */
    public double loadSatisfaction(long loadId) {
        int i = index(grid == null ? null : grid.loadIndex, loadId);
        if (i < 0) {
            return Double.NaN;
        }
        if (loadDemand[i] <= 0) {
            return islands.get(grid.nodeIsland[grid.loadNode[i]]).energised() ? 1.0 : 0.0;
        }
        return Math.min(1.0, loadServed[i] / loadDemand[i]);
    }

    // ---- sources

    public double sourceOutputWatts(long sourceId) {
        int i = index(grid == null ? null : grid.sourceIndex, sourceId);
        return i < 0 ? Double.NaN : sourceOutput[i];
    }

    /** Reactive power a source supplies, var (only the island's slack supplies any). */
    public double sourceOutputVars(long sourceId) {
        int i = index(grid == null ? null : grid.sourceIndex, sourceId);
        return i < 0 ? Double.NaN : sourceVars[i];
    }

    // ---- whole grid

    public List<IslandSummary> islands() {
        return islands;
    }

    public List<SimEvent> events() {
        return events;
    }

    private static int index(LongIntMap map, long id) {
        return map == null ? -1 : map.get(id);
    }
}
