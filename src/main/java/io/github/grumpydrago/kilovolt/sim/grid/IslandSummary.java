package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Totals for one electrical island (a part of the grid connected through closed branches).
 *
 * @param energised       true when the island has a grid-forming source
 * @param shortage        true when demand exceeded supply and loads were shed
 * @param converged       false if the solver hit its iteration limit (voltage collapse)
 * @param frequencyHz     system frequency (0 when dead)
 * @param capacityWatts   what all sources on the island could give right now (reserve = capacity - generation)
 * @param demandVars      reactive demand of all loads, var (positive lagging; capacitors count negative)
 * @param generationVars  reactive power the grid-forming sources supply, var (loads plus the lines' own)
 * @param reactiveLimited the grid-forming sources ran out of reactive capability, so the voltage sags
 */
public record IslandSummary(int id, boolean energised, int nodeCount,
                            double demandWatts, double servedWatts, double generationWatts, double lossesWatts,
                            boolean shortage, boolean converged, double frequencyHz,
                            double capacityWatts, double demandVars, double generationVars,
                            boolean reactiveLimited) {

    public IslandSummary(int id, boolean energised, int nodeCount, double demandWatts, double servedWatts,
                         double generationWatts, double lossesWatts, boolean shortage, boolean converged,
                         double frequencyHz, double capacityWatts) {
        this(id, energised, nodeCount, demandWatts, servedWatts, generationWatts, lossesWatts, shortage, converged,
                frequencyHz, capacityWatts, 0, 0, false);
    }

    /** The same island at another frequency. */
    public IslandSummary withFrequency(double hz) {
        return new IslandSummary(id, energised, nodeCount, demandWatts, servedWatts, generationWatts, lossesWatts,
                shortage, converged, hz, capacityWatts, demandVars, generationVars, reactiveLimited);
    }

    /** Power factor of what the sources supply (1 with no reactive flow). */
    public double powerFactor() {
        double p = Math.max(0, generationWatts);
        double s = Math.hypot(p, generationVars);
        return s > 1e-9 ? p / s : 1;
    }

    public double reserveWatts() {
        return Math.max(0, capacityWatts - Math.max(0, generationWatts));
    }
}
