package io.github.grumpydrago.kilovolt.sim.renewables;

/**
 * Heat engine burning solid fuel (a biomass generator set). Furnace fuel is converted at
 * {@link #JOULES_PER_BURN_TICK} of heat per tick of furnace burn time, so a piece of coal (1600 ticks) is
 * 24 MJ, about a kilogram of real coal. Electrical output is {@link #EFFICIENCY} of the heat. Running costs a
 * little fuel even unloaded ({@link #IDLE_FRACTION} of full load).
 */
public final class FuelBurner {
    public static final double JOULES_PER_BURN_TICK = 15_000.0;
    public static final double EFFICIENCY = 0.30;
    public static final double IDLE_FRACTION = 0.05;

    private final double ratedWatts;
    private double heatJoules; // left in the current piece of fuel

    public FuelBurner(double ratedWatts) {
        this.ratedWatts = ratedWatts;
    }

    /** Heat from one item with the given furnace burn time, J. */
    public static double heatOf(int burnTicks) {
        return Math.max(0, burnTicks) * JOULES_PER_BURN_TICK;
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

    /** Heat drawn per second to deliver {@code electricWatts}. */
    public double heatRate(double electricWatts) {
        double out = Math.max(0, Math.min(ratedWatts, electricWatts));
        return out / EFFICIENCY + IDLE_FRACTION * ratedWatts / EFFICIENCY;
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
