package io.github.grumpydrago.kilovolt.sim.renewables;

/** Micro-hydro turbine: water falling through a penstock. */
public final class Hydro {
    public static final double WATER_DENSITY = 1000.0; // kg/m³
    public static final double GRAVITY = 9.81;
    /** Design flow of the micro-hydro turbine, m³/s (a small stream). */
    public static final double FLOW = 0.02;
    /** Turbine plus generator efficiency. */
    public static final double EFFICIENCY = 0.8;
    public static final int MAX_HEAD = 16;

    private Hydro() {}

    /** P = ρ·g·Q·H·η. */
    public static double power(double head, double flow, double efficiency) {
        return WATER_DENSITY * GRAVITY * Math.max(0, flow) * Math.max(0, head) * efficiency;
    }

    /** P = ρ·g·Q·H·η for a head of {@code head} metres (capped at {@link #MAX_HEAD}). */
    public static double power(int head) {
        int h = Math.max(0, Math.min(MAX_HEAD, head));
        return WATER_DENSITY * GRAVITY * FLOW * h * EFFICIENCY;
    }
}
