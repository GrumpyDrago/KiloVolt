package io.github.grumpydrago.kilovolt.sim;

/**
 * Conversion between SI power and Forge Energy.
 * With the default {@code fePerJoule = 1}, 1 FE/t = 20 W.
 */
public final class EnergyUnits {
    public static final int TICKS_PER_SECOND = 20;

    private EnergyUnits() {}

    public static double wattsToFePerTick(double watts, double fePerJoule) {
        return watts / TICKS_PER_SECOND * fePerJoule;
    }

    public static double fePerTickToWatts(double fePerTick, double fePerJoule) {
        return fePerTick * TICKS_PER_SECOND / fePerJoule;
    }
}
