package io.github.grumpydrago.kilovolt.sim.grid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Everything the engine needs for one step: topology edits plus changed demand / availability values.
 * Only <em>changed</em> values need to be sent; the engine remembers the rest. Immutable once built.
 */
public final class SimInputs {
    private final long tick;
    private final List<GridEdit> edits;
    private final long[] loadIds;
    private final double[] loadWatts;
    private final double[] loadVars;
    private final long[] sourceIds;
    private final double[] sourceWatts;
    private final long[] sinkIds;
    private final double[] sinkWatts;

    private SimInputs(long tick, List<GridEdit> edits, long[] loadIds, double[] loadWatts, double[] loadVars,
                      long[] sourceIds, double[] sourceWatts, long[] sinkIds, double[] sinkWatts) {
        this.tick = tick;
        this.edits = List.copyOf(edits);
        this.loadIds = loadIds;
        this.loadWatts = loadWatts;
        this.loadVars = loadVars;
        this.sourceIds = sourceIds;
        this.sourceWatts = sourceWatts;
        this.sinkIds = sinkIds;
        this.sinkWatts = sinkWatts;
    }

    public static Builder builder(long tick) {
        return new Builder(tick);
    }

    public long tick() {
        return tick;
    }

    public List<GridEdit> edits() {
        return edits;
    }

    public int loadUpdateCount() {
        return loadIds.length;
    }

    public long loadId(int i) {
        return loadIds[i];
    }

    public double loadWatts(int i) {
        return loadWatts[i];
    }

    /** Reactive demand, var (positive lagging). */
    public double loadVars(int i) {
        return loadVars[i];
    }

    public int sourceUpdateCount() {
        return sourceIds.length;
    }

    public long sourceId(int i) {
        return sourceIds[i];
    }

    public double sourceWatts(int i) {
        return sourceWatts[i];
    }

    public int sinkUpdateCount() {
        return sinkIds.length;
    }

    public long sinkId(int i) {
        return sinkIds[i];
    }

    public double sinkWatts(int i) {
        return sinkWatts[i];
    }

    public static final class Builder {
        private final long tick;
        private final List<GridEdit> edits = new ArrayList<>();
        private long[] loadIds = new long[8];
        private double[] loadWatts = new double[8];
        private double[] loadVars = new double[8];
        private int loadCount;
        private long[] sourceIds = new long[8];
        private double[] sourceWatts = new double[8];
        private int sourceCount;
        private long[] sinkIds = new long[4];
        private double[] sinkWatts = new double[4];
        private int sinkCount;

        private Builder(long tick) {
            this.tick = tick;
        }

        public Builder edit(GridEdit edit) {
            edits.add(edit);
            return this;
        }

        public Builder edits(List<GridEdit> more) {
            edits.addAll(more);
            return this;
        }

        /** Sets how many watts a load wants right now (at unity power factor). */
        public Builder loadDemand(long loadId, double watts) {
            return loadDemand(loadId, watts, 0);
        }

        /** Sets a load's real (W) and reactive (var, positive lagging) demand. */
        public Builder loadDemand(long loadId, double watts, double vars) {
            if (loadCount == loadIds.length) {
                loadIds = Arrays.copyOf(loadIds, loadCount * 2);
                loadWatts = Arrays.copyOf(loadWatts, loadCount * 2);
                loadVars = Arrays.copyOf(loadVars, loadCount * 2);
            }
            loadIds[loadCount] = loadId;
            loadVars[loadCount] = vars;
            loadWatts[loadCount++] = watts;
            return this;
        }

        /** Sets how many watts a source can supply right now (sun, wind, fuel...). */
        public Builder sourceAvailable(long sourceId, double watts) {
            if (sourceCount == sourceIds.length) {
                sourceIds = Arrays.copyOf(sourceIds, sourceCount * 2);
                sourceWatts = Arrays.copyOf(sourceWatts, sourceCount * 2);
            }
            sourceIds[sourceCount] = sourceId;
            sourceWatts[sourceCount++] = watts;
            return this;
        }

        /**
         * Sets how many watts a grid-forming source can <em>absorb</em> (a battery inverter charging from
         * surplus solar or wind). Used only when it is the island's slack; otherwise surplus is curtailed.
         */
        public Builder sourceSink(long sourceId, double watts) {
            if (sinkCount == sinkIds.length) {
                sinkIds = Arrays.copyOf(sinkIds, sinkCount * 2);
                sinkWatts = Arrays.copyOf(sinkWatts, sinkCount * 2);
            }
            sinkIds[sinkCount] = sourceId;
            sinkWatts[sinkCount++] = watts;
            return this;
        }

        public SimInputs build() {
            return new SimInputs(tick, edits,
                    Arrays.copyOf(loadIds, loadCount), Arrays.copyOf(loadWatts, loadCount),
                    Arrays.copyOf(loadVars, loadCount),
                    Arrays.copyOf(sourceIds, sourceCount), Arrays.copyOf(sourceWatts, sourceCount),
                    Arrays.copyOf(sinkIds, sinkCount), Arrays.copyOf(sinkWatts, sinkCount));
        }
    }
}
