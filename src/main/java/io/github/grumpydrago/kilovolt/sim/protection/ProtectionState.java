package io.github.grumpydrago.kilovolt.sim.protection;

/**
 * Thermal memory of one breaker or fuse. Each step adds {@code dt / tripSeconds(m)} while overloaded, so
 * a varying overload trips once the fractions sum to 1, like a bimetal strip or fuse element heating.
 * Below the threshold it cools back with a 60 s time constant (fuses too: a fuse that nearly blew
 * recovers if the overload stops).
 */
public final class ProtectionState {
    public static final double COOLING_SECONDS = 60.0;

    private double progress;

    /**
     * Advances by {@code dtSeconds} at {@code amps} through a device rated {@code ratedAmps}.
     *
     * @return true if the device trips (or blows) during this step
     */
    public boolean update(TripCurve curve, double amps, double ratedAmps, double dtSeconds) {
        if (ratedAmps <= 0 || dtSeconds <= 0) {
            return false;
        }
        double m = Math.abs(amps) / ratedAmps;
        double t = curve.tripSeconds(m);
        if (t == 0) {
            progress = 1;
            return true;
        }
        if (Double.isInfinite(t)) {
            progress *= Math.exp(-dtSeconds / COOLING_SECONDS);
            return false;
        }
        progress += dtSeconds / t;
        if (progress >= 1) {
            progress = 1;
            return true;
        }
        return false;
    }

    /** How close to tripping, 0..1. */
    public double progress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = Math.max(0, Math.min(1, progress));
    }

    /** After a reset the element is still warm; closing straight back onto the fault trips faster. */
    public void reset() {
        progress = Math.min(progress, 0.9);
    }
}
