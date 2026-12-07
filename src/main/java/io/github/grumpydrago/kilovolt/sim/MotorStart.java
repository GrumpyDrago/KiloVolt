package io.github.grumpydrago.kilovolt.sim;

/**
 * Inrush current of a motor-driven load. A stopped motor draws several times its running current while it spins
 * up (a direct-on-line start is typically 5–8 × the full-load current); the excess dies away over a fraction of a
 * second. Once it is up to speed it stays up through a short dip, but after a while without power it has stopped
 * and the next start draws the inrush again (which is why a whole street's motors coming back at once after an
 * outage can trip what they never tripped one at a time).
 */
public final class MotorStart {
    /** Time constant of the decay, ticks: the excess is down to a third after 0.4 s and gone in about 2 s. */
    public static final double TAU_TICKS = 8;
    /** Below this fraction of its rating the motor is not being driven. */
    public static final double POWERED_FRACTION = 0.05;
    /**
     * Ticks without drive after which the motor has run down, whether the power failed or the machine simply had
     * nothing to do (a hopper-fed machine waiting a few ticks for its next item keeps turning).
     */
    public static final int RUN_DOWN_TICKS = 10;

    private int runningTicks;
    private int unpoweredTicks;

    /**
     * Advances one tick.
     *
     * @param wanted    whether the machine wants to run
     * @param fraction  served power as a fraction of the running rating, from the last solution
     */
    public void tick(boolean wanted, double fraction) {
        if (wanted && fraction > POWERED_FRACTION) {
            runningTicks++;
            unpoweredTicks = 0;
        } else if (++unpoweredTicks > RUN_DOWN_TICKS) {
            runningTicks = 0;
        }
    }

    /** How many times its running power the motor draws now, for a start multiple {@code k} (1 = no inrush). */
    public double factor(double k) {
        return k <= 1 ? 1 : 1 + (k - 1) * Math.exp(-runningTicks / TAU_TICKS);
    }

    public int runningTicks() {
        return runningTicks;
    }
}
