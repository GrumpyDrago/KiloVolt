package io.github.grumpydrago.kilovolt.sim.renewables;

/**
 * Small wind turbine model: wind speed from height, weather and gusts; output from a standard
 * cut-in / rated / cut-out power curve (cubic between cut-in and rated).
 */
public final class Wind {
    public static final double CUT_IN = 3.0;
    public static final double RATED_SPEED = 11.0;
    public static final double CUT_OUT = 25.0;
    /** Reference height (m above sea level) the base speeds are given at. */
    public static final double REFERENCE_HEIGHT = 10.0;

    private Wind() {}

    /** Mean wind speed (m/s) at the reference height for the weather. */
    public static double baseSpeed(double rain, double thunder) {
        return 6.0 + 3.0 * Solar.clamp01(rain) + 4.0 * Solar.clamp01(thunder);
    }

    /** Wind shear: the 1/7 power law. {@code height} is metres above sea level (at least 1). */
    public static double atHeight(double speed, double height) {
        return speed * Math.pow(Math.max(1.0, height) / REFERENCE_HEIGHT, 1.0 / 7.0);
    }

    /**
     * Slow, smooth gusting around 1.0 (about 0.7..1.3), different for every {@code seed} (turbine position).
     * Deterministic in {@code gameTime}, so it needs no saved state.
     */
    public static double gust(long gameTime, long seed) {
        double a = (seed & 0xffff) / 65536.0 * 2 * Math.PI;
        double b = ((seed >>> 16) & 0xffff) / 65536.0 * 2 * Math.PI;
        return 1.0 + 0.2 * Math.sin(gameTime / 900.0 + a) + 0.1 * Math.sin(gameTime / 210.0 + b);
    }

    /**
     * Fraction of the wind left after obstructions near the rotor.
     *
     * @param obstructions solid blocks counted around the rotor
     */
    public static double shelter(int obstructions) {
        return Math.max(0.1, 1.0 - 0.04 * Math.max(0, obstructions));
    }

    /** Output at a wind speed for a turbine of {@code ratedWatts}. */
    public static double power(double speed, double ratedWatts) {
        if (!(speed >= CUT_IN) || speed >= CUT_OUT) {
            return 0;
        }
        if (speed >= RATED_SPEED) {
            return ratedWatts;
        }
        double c3 = CUT_IN * CUT_IN * CUT_IN;
        return ratedWatts * (speed * speed * speed - c3) / (RATED_SPEED * RATED_SPEED * RATED_SPEED - c3);
    }
}
