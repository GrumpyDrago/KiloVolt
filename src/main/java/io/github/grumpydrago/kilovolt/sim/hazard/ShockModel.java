package io.github.grumpydrago.kilovolt.sim.hazard;

/**
 * Electric shock through a body. Current = touch voltage / body resistance (hand to hand / hand to feet);
 * harm grows with current and contact time, with a step at the ventricular-fibrillation threshold.
 * A residual-current device (RCD) limits the contact time to {@link #RCD_SECONDS}.
 *
 * <p>Damage is in Minecraft health points (half hearts) before the realism preset's scale.
 */
public final class ShockModel {
    /** Dry skin, hand to feet. */
    public static final double BODY_OHMS = 1000;
    /** Wet: in water or rain. */
    public static final double WET_BODY_OHMS = 500;
    /** Below this you feel a tingle and let go. */
    public static final double LET_GO_AMPS = 0.010;
    /** Above this, for long enough, the heart can fibrillate. */
    public static final double FIBRILLATION_AMPS = 0.050;
    public static final double FIBRILLATION_SECONDS = 0.2;
    /** A 30 mA RCD disconnects within 40 ms at 5×; take 30 ms. */
    public static final double RCD_SECONDS = 0.03;
    /** How long a shock lasts when nothing disconnects it quickly (you are thrown off). */
    public static final double CONTACT_SECONDS = 0.5;
    /** Health points per ampere-second through the body (burns). */
    public static final double DAMAGE_PER_AMP_SECOND = 30;
    /** Extra damage once fibrillation is likely. */
    public static final double FIBRILLATION_DAMAGE = 4;

    private ShockModel() {}

    public static double bodyAmps(double volts, boolean wet) {
        return Math.max(0, volts) / (wet ? WET_BODY_OHMS : BODY_OHMS);
    }

    /**
     * @param volts   touch voltage
     * @param wet     standing in water or out in the rain
     * @param seconds contact time ({@link #RCD_SECONDS} with an RCD upstream, else {@link #CONTACT_SECONDS})
     * @return damage in health points (0 below the let-go threshold)
     */
    public static double damage(double volts, boolean wet, double seconds) {
        double amps = bodyAmps(volts, wet);
        if (amps < LET_GO_AMPS) {
            return 0;
        }
        double dmg = DAMAGE_PER_AMP_SECOND * amps * seconds;
        if (amps >= FIBRILLATION_AMPS && seconds >= FIBRILLATION_SECONDS) {
            dmg += FIBRILLATION_DAMAGE;
        }
        return dmg;
    }

    /** Whether insulating gloves rated for {@code ratedVolts} protect at {@code volts}. */
    public static boolean glovesProtect(double ratedVolts, double volts) {
        return ratedVolts > 0 && volts <= ratedVolts;
    }
}
