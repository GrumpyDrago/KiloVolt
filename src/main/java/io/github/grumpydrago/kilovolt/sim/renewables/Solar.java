package io.github.grumpydrago.kilovolt.sim.renewables;

/**
 * Photovoltaic model. One panel block is one square metre of ~25 % efficient modules: 250 W at
 * standard test conditions (1000 W/m², sun overhead, clear sky).
 */
public final class Solar {
    public static final double PANEL_PEAK_WATTS = 250.0;
    public static final double TICKS_PER_DAY = 24000.0;

    private Solar() {}

    /**
     * Fraction of peak irradiance (0..1) reaching an unshaded flat panel.
     *
     * @param dayTime game day time; 0 = sunrise, 6000 = noon, 12000 = sunset
     * @param rain    rain level 0..1
     * @param thunder thunder level 0..1 (only meaningful while raining)
     */
    public static double irradiance(long dayTime, double rain, double thunder) {
        double phase = Math.floorMod(dayTime, (long) TICKS_PER_DAY) / TICKS_PER_DAY;
        double elevation = Math.sin(2 * Math.PI * phase); // sine of the sun's elevation
        if (elevation <= 0) {
            return 0;
        }
        // Low sun goes through more air (air mass ~ 1/sin): a mild extra loss at dawn and dusk.
        double clearSky = elevation * Math.pow(0.7, (1 / Math.max(elevation, 0.05) - 1) * 0.25);
        return clamp01(clearSky * weather(rain, thunder));
    }

    /** Cloud cover: rain cuts output to ~30 %, a thunderstorm to ~15 %. */
    public static double weather(double rain, double thunder) {
        return clamp01(1.0 - 0.7 * clamp01(rain) - 0.15 * clamp01(thunder));
    }

    /** DC watts from {@code panels} unshaded panels. */
    public static double arrayWatts(int panels, double irradiance) {
        return Math.max(0, panels) * PANEL_PEAK_WATTS * clamp01(irradiance);
    }

    static double clamp01(double x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }
}
