package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Totals for one electrical island (a part of the grid connected through closed branches).
 *
 * @param energised       true when the island has a grid-forming source
 * @param shortage        true when demand exceeded supply and loads were shed
 * @param converged       false if the solver hit its iteration limit (voltage collapse)
 * @param frequencyHz     system frequency (0 when dead)
 * @param capacityWatts   what all sources on the island could give right now (reserve = capacity - generation)
 */
public record IslandSummary(int id, boolean energised, int nodeCount,
                            double demandWatts, double servedWatts, double generationWatts, double lossesWatts,
                            boolean shortage, boolean converged, double frequencyHz,
                            double capacityWatts) {

    public double reserveWatts() {
        return Math.max(0, capacityWatts - Math.max(0, generationWatts));
    }
}
