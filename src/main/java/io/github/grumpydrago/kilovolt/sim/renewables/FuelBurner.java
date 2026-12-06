package io.github.grumpydrago.kilovolt.sim.renewables;

/**
 * Heat engine set burning fuel (a biomass or diesel generator). Furnace fuel is converted at
 * {@link #JOULES_PER_BURN_TICK} of heat per tick of furnace burn time, so a piece of coal (1600 ticks) is
 * 24 MJ, about a kilogram of real coal; liquid fuels add their heat directly ({@link #addHeat}). Electrical
 * output is the set's efficiency times the heat ({@link #EFFICIENCY} for a solid-fuel set). Running costs a
 * little fuel even unloaded ({@link #IDLE_FRACTION} of full load).
 */
public final class FuelBurner {
    public static final double JOULES_PER_BURN_TICK = 15_000.0;
    public static final double EFFICIENCY = 0.30;
    public static final double IDLE_FRACTION = 0.05;
    /** Server default for {@link #scale}: see the {@code fuelEnergyScale} config. */
    public static final double DEFAULT_SCALE = 0.05;

    /**
     * Multiplies all fuel heat (solid and liquid). Real heating values make a piece of coal worth millions of FE,
     * far beyond other mods; the server config scales fuel down without touching renewables. 1 = real values
     * (as in unit tests, where no config is loaded).
     */
    private static volatile double scale = 1.0;

    public static double scale() {
        return scale;
    }

    public static void setScale(double value) {
        scale = Math.max(0, value);
    }

    private final double ratedWatts;
    private final double efficiency;
    private double heatJoules; // left in the current piece of fuel

    public FuelBurner(double ratedWatts) {
        this(ratedWatts, EFFICIENCY);
    }

    public FuelBurner(double ratedWatts, double efficiency) {
        this.ratedWatts = ratedWatts;
        this.efficiency = efficiency;
    }

    public double efficiency() {
        return efficiency;
    }

    /** Heat from one item with the given furnace burn time, J (scaled by {@link #scale}). */
    public static double heatOf(int burnTicks) {
        return Math.max(0, burnTicks) * JOULES_PER_BURN_TICK * scale;
    }

    public double ratedWatts() {
        return ratedWatts;
    }

    public double heatJoules() {
        return heatJoules;
    }

    public void setHeatJoules(double joules) {
        heatJoules = Math.max(0, joules);
    }

    public boolean hasHeat() {
        return heatJoules > 0;
    }

    /** Adds a piece of fuel with the given furnace burn time. */
    public void addFuel(int burnTicks) {
        heatJoules += heatOf(burnTicks);
    }

    /** Adds {@code joules} of fuel heat (a measure of liquid fuel). */
    public void addHeat(double joules) {
        heatJoules += Math.max(0, joules);
    }

    /** Heat drawn per second to deliver {@code electricWatts}. */
    public double heatRate(double electricWatts) {
        double out = Math.max(0, Math.min(ratedWatts, electricWatts));
        return out / efficiency + IDLE_FRACTION * ratedWatts / efficiency;
    }

    /**
     * Runs for {@code seconds} delivering {@code electricWatts}.
     *
     * @return heat still owed (joules) because the fuel ran out; refuel and {@link #draw} it
     */
    public double burn(double electricWatts, double seconds) {
        return draw(heatRate(electricWatts) * Math.max(0, seconds));
    }

    /** Takes {@code joules} of heat. @return what could not be taken (fuel ran out) */
    public double draw(double joules) {
        double used = Math.min(Math.max(0, joules), heatJoules);
        heatJoules -= used;
        return Math.max(0, joules) - used;
    }

    /** Seconds the remaining heat lasts at {@code electricWatts}. */
    public double secondsLeft(double electricWatts) {
        return heatJoules / heatRate(electricWatts);
    }
}
