package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Tuning for the grid engine.
 *
 * @param solveIntervalTicks       maximum ticks between solves when nothing changes
 * @param changeThreshold          solve early when demand/supply changed by more than this fraction of total demand
 * @param lowVoltageFraction       below this fraction of nominal, loads behave as constant impedance
 *                                 (draw less) instead of constant power; keeps the solve stable in brownouts
 * @param thermalTimeConstantSeconds how quickly conductors heat up / cool down
 * @param minBranchOhms            resistance floor to keep the matrix well-conditioned
 * @param maxIterations            fixed-point iteration limit per solve
 * @param tolerance                convergence threshold on voltage change, as a fraction of nominal
 */
public record SimSettings(int solveIntervalTicks, double changeThreshold, double lowVoltageFraction,
                          double thermalTimeConstantSeconds, double minBranchOhms,
                          int maxIterations, double tolerance) {

    public static SimSettings defaults() {
        return new SimSettings(10, 0.02, 0.7, 120.0, 1e-6, 50, 1e-9);
    }

    public SimSettings withSolveIntervalTicks(int ticks) {
        return new SimSettings(ticks, changeThreshold, lowVoltageFraction, thermalTimeConstantSeconds,
                minBranchOhms, maxIterations, tolerance);
    }

    public SimSettings withThermalTimeConstantSeconds(double seconds) {
        return new SimSettings(solveIntervalTicks, changeThreshold, lowVoltageFraction, seconds,
                minBranchOhms, maxIterations, tolerance);
    }
}
