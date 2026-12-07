package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * How a grid-forming source behaves in the frequency model (see {@link GridEngine}).
 *
 * @param inertiaSeconds  H: stored rotating energy at nominal speed in seconds of rated output (synthetic
 *                        inertia for inverters)
 * @param droop           R: per-unit speed change for a full-load change of the governor (0.05 = 5 %)
 * @param governorSeconds Tg: how fast the prime mover follows the governor (steam valves, wicket gates,
 *                        inverter control loop)
 * @param frequencyTrip   whether the machine's protection trips it off the grid outside
 *                        {@link GridEngine#TRIP_LOW_HZ} .. {@link GridEngine#TRIP_HIGH_HZ}
 */
public record SourceDynamics(double inertiaSeconds, double droop, double governorSeconds, boolean frequencyTrip) {
    /** Small rotating set / anything that does not say. */
    public static final SourceDynamics DEFAULT = new SourceDynamics(2.0, 0.05, 0.5, false);
    /** Steam turbo-generator: heavy rotor, slow steam valves and reheat. */
    public static final SourceDynamics STEAM = new SourceDynamics(6.0, 0.05, 3.0, true);
    /** Hydro set: moderate inertia, gates limited by water hammer. */
    public static final SourceDynamics HYDRO = new SourceDynamics(3.0, 0.04, 2.0, true);
    /** Open-cycle gas turbine: lighter rotor than steam, fast fuel valve. */
    public static final SourceDynamics GAS_TURBINE = new SourceDynamics(4.0, 0.04, 1.0, true);
    /** Engine / biomass gen set. */
    public static final SourceDynamics GEN_SET = new SourceDynamics(1.5, 0.05, 1.0, false);
    /** Grid-forming inverter: synthetic inertia, very fast. */
    public static final SourceDynamics INVERTER = new SourceDynamics(0.5, 0.02, 0.05, false);
    /** Utility infeed: the rest of the country behind it. */
    public static final SourceDynamics INFINITE_BUS = new SourceDynamics(1000.0, 0.01, 0.2, false);

    /** Clamps to values the integrator handles (a source can not have zero inertia or an instant governor). */
    public SourceDynamics sanitized() {
        return new SourceDynamics(clamp(inertiaSeconds, 0.1, 10_000), clamp(droop, 0.005, 1),
                clamp(governorSeconds, 0.05, 120), frequencyTrip);
    }

    private static double clamp(double v, double lo, double hi) {
        return Double.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : lo;
    }
}
