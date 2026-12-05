package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.util.LongIntMap;
import java.util.List;

/**
 * Immutable outcome of one solve. Safe to read from any thread once published.
 * Lookups by id return {@code NaN} (or {@code null} / {@code -1}) for unknown ids.
 */
public final class SimResult {
    public static final SimResult EMPTY = new SimResult(Long.MIN_VALUE, null, new double[0], new double[0],
            new double[0], new double[0], new ThermalStage[0], new double[0], new double[0], new double[0],
            List.of(), List.of());

    private final long tick;
    private final CompiledGrid grid;
    private final double[] nodeVolts;
    private final double[] branchAmps;
    private final double[] branchLossWatts;
    private final double[] branchHeat;
    private final ThermalStage[] branchStage;
    private final double[] loadDemand;
    private final double[] loadServed;
    private final double[] sourceOutput;
    private final List<IslandSummary> islands;
    private final List<SimEvent> events;

    SimResult(long tick, CompiledGrid grid, double[] nodeVolts, double[] branchAmps, double[] branchLossWatts,
              double[] branchHeat, ThermalStage[] branchStage, double[] loadDemand, double[] loadServed,
              double[] sourceOutput, List<IslandSummary> islands, List<SimEvent> events) {
        this.tick = tick;
        this.grid = grid;
        this.nodeVolts = nodeVolts;
        this.branchAmps = branchAmps;
        this.branchLossWatts = branchLossWatts;
        this.branchHeat = branchHeat;
        this.branchStage = branchStage;
        this.loadDemand = loadDemand;
        this.loadServed = loadServed;
        this.sourceOutput = sourceOutput;
        this.islands = List.copyOf(islands);
        this.events = List.copyOf(events);
    }

    /** Game tick this result was solved for. */
    public long tick() {
        return tick;
    }

    // ---- nodes

    public double nodeVolts(long nodeId) {
        int i = index(grid == null ? null : grid.nodeIndex, nodeId);
        return i < 0 ? Double.NaN : nodeVolts[i];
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

    /** Physical current in each conductor (signed: positive flows from → to). */
    public double branchAmps(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        return i < 0 ? Double.NaN : branchAmps[i];
    }

    /** |current| / rated current; NaN if unknown or unrated. */
    public double branchLoadFraction(long branchId) {
        int i = index(grid == null ? null : grid.branchIndex, branchId);
        if (i < 0 || grid.branchRated[i] <= 0) {
            return Double.NaN;
        }
        return Math.abs(branchAmps[i]) / grid.branchRated[i];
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
