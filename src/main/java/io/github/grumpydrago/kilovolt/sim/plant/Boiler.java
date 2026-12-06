package io.github.grumpydrago.kilovolt.sim.plant;

/**
 * Steam boiler + turbine set, lumped into one state: steam pressure {@code p} (0..1 of rated). Firing heats the
 * drum, the turbine draws steam for its electrical output, and the drum loses a little heat standing still.
 * The turbine can only deliver {@code rated × p}, so a cold plant needs a warm-up, and running out of fuel or
 * water lets the pressure (and the available output) sag rather than vanish instantly.
 *
 * <p>Pure model: the caller supplies fuel heat and water and decides what to do with the heat demand.
 */
public final class Boiler {
    /** Below this pressure the turbine trips (no output). */
    public static final double TRIP_PRESSURE = 0.1;
    /** Most the firing can exceed the full-load heat rate (to recover pressure). */
    public static final double MAX_FIRING = 1.25;
    /** Standing heat loss at full pressure, as a fraction of the full-load heat rate. */
    public static final double STANDING_LOSS = 0.02;
    /** Heat to raise 1 kg of feed water to steam (J). */
    public static final double JOULES_PER_KG_STEAM = 2.6e6;

    private final double ratedWatts;
    private final double efficiency;
    private final double warmupSeconds;
    private double pressure;

    /**
     * @param ratedWatts    electrical rating
     * @param efficiency    heat → electricity (a steam plant is ~0.35)
     * @param warmupSeconds time from cold to full pressure at full firing with no load (roughly)
     */
    public Boiler(double ratedWatts, double efficiency, double warmupSeconds) {
        this.ratedWatts = ratedWatts;
        this.efficiency = efficiency;
        this.warmupSeconds = warmupSeconds;
    }

    public double ratedWatts() {
        return ratedWatts;
    }

    public double pressure() {
        return pressure;
    }

    public void setPressure(double p) {
        pressure = Math.max(0, Math.min(1, p));
    }

    /** Heat rate at full electrical load, W. */
    public double fullLoadHeat() {
        return ratedWatts / efficiency;
    }

    /** What the turbine can deliver now. */
    public double availableWatts() {
        return pressure < TRIP_PRESSURE ? 0 : ratedWatts * pressure;
    }

    /** Heat per unit of pressure (J): sets the warm-up time. */
    private double heatCapacity() {
        return fullLoadHeat() * warmupSeconds / MAX_FIRING;
    }

    /**
     * Heat the firing wants this step: enough for the load and losses plus a push back towards full pressure.
     */
    public double firingWatts(double electricWatts) {
        double demand = Math.max(0, electricWatts) / efficiency + STANDING_LOSS * fullLoadHeat() * pressure;
        double recover = (1 - pressure) * heatCapacity() / Math.max(1e-9, warmupSeconds / 10);
        return Math.min(MAX_FIRING * fullLoadHeat(), demand + recover);
    }

    /**
     * Advances {@code seconds} with {@code heatJoules} of fuel heat actually burnt and {@code electricWatts}
     * drawn by the turbine.
     */
    public void step(double seconds, double heatJoules, double electricWatts) {
        double out = (Math.max(0, electricWatts) / efficiency + STANDING_LOSS * fullLoadHeat() * pressure) * seconds;
        setPressure(pressure + (Math.max(0, heatJoules) - out) / heatCapacity());
    }

    /** Feed water turned to steam for {@code electricWatts} over {@code seconds}, kg (= litres = mB / 1000). */
    public double waterKg(double electricWatts, double seconds) {
        return Math.max(0, electricWatts) / efficiency * seconds / JOULES_PER_KG_STEAM;
    }
}
