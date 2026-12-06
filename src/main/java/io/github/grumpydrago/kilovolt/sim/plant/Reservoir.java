package io.github.grumpydrago.kilovolt.sim.plant;

import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;

/**
 * Upper reservoir of a pumped-storage plant: a volume (m³) at a head (m), some fraction full. Generating lets
 * water down through the turbine; pumping lifts it back. Turbine and pump each lose {@link #EFFICIENCY}, so a
 * round trip returns ~81 %.
 */
public final class Reservoir {
    public static final double EFFICIENCY = 0.9;

    private double volume;
    private double head;
    private double fill;

    public Reservoir(double volume, double head) {
        resize(volume, head);
    }

    /** New geometry (re-surveyed); keeps the water there is, as far as it fits. */
    public void resize(double newVolume, double newHead) {
        double water = volume * fill;
        volume = Math.max(0, newVolume);
        head = Math.max(0, newHead);
        fill = volume > 0 ? Math.min(1, water / volume) : 0;
    }

    public double volume() {
        return volume;
    }

    public double head() {
        return head;
    }

    public double fill() {
        return fill;
    }

    public void setFill(double f) {
        fill = Math.max(0, Math.min(1, f));
    }

    /** Potential energy stored, J (what the turbine would turn into electricity). */
    public double energyJoules() {
        return volume * fill * Hydro.WATER_DENSITY * Hydro.GRAVITY * head * EFFICIENCY;
    }

    /** Electrical watts from a flow of {@code flow} m³/s. */
    public double turbineWatts(double flow) {
        return Hydro.WATER_DENSITY * Hydro.GRAVITY * flow * head * EFFICIENCY;
    }

    /** Lets down the water that makes {@code watts} for {@code seconds}. @return watts actually possible */
    public double generate(double watts, double seconds) {
        if (head <= 0 || volume <= 0 || !(watts > 0)) {
            return 0;
        }
        double flow = watts / turbineWatts(1);
        double water = Math.min(flow * seconds, volume * fill);
        fill -= water / volume;
        return turbineWatts(water / seconds);
    }

    /** Pumps with {@code watts} for {@code seconds}. @return watts actually used (less when nearly full) */
    public double pump(double watts, double seconds) {
        if (head <= 0 || volume <= 0 || !(watts > 0)) {
            return 0;
        }
        double flow = watts * EFFICIENCY / (Hydro.WATER_DENSITY * Hydro.GRAVITY * head);
        double water = Math.min(flow * seconds, volume * (1 - fill));
        fill += water / volume;
        return water / seconds * Hydro.WATER_DENSITY * Hydro.GRAVITY * head / EFFICIENCY;
    }
}
