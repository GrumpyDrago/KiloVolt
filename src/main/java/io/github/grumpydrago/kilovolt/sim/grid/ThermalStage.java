package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Conductor temperature band. Heat is normalised so that steady state = (I / I_rated)²:
 * 1.0 means "running exactly at rating".
 */
public enum ThermalStage {
    /** At or below rating. */
    NORMAL,
    /** Up to 110 % of rated current: warm, insulation ageing. Visual: none / faint shimmer. */
    WARM,
    /** Up to 130 %: smoking. */
    OVERLOADED,
    /** Beyond 130 %: glowing, sparks, fire risk. */
    CRITICAL;

    private static final double WARM_ABOVE = 1.0 + 1e-6;
    private static final double OVERLOADED_ABOVE = 1.1 * 1.1;
    private static final double CRITICAL_ABOVE = 1.3 * 1.3;

    public static ThermalStage of(double heat) {
        if (heat > CRITICAL_ABOVE) {
            return CRITICAL;
        }
        if (heat > OVERLOADED_ABOVE) {
            return OVERLOADED;
        }
        if (heat > WARM_ABOVE) {
            return WARM;
        }
        return NORMAL;
    }
}
