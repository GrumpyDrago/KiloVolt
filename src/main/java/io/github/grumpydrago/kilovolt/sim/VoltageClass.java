package io.github.grumpydrago.kilovolt.sim;

/**
 * Insulation class of a conductor or device: the highest system voltage it may safely carry, and the
 * standard system voltage equipment of that class runs at in KiloVolt.
 */
public enum VoltageClass {
    /** Low voltage: up to 1 kV (12 V DC through 480 V three-phase). Runs at 230 V. */
    LV(1_000, 230),
    /** Medium voltage: distribution, up to 36 kV (11 / 13.8 / 33 kV systems). Runs at 11 kV. */
    MV(36_000, 11_000),
    /** High voltage: transmission, up to 145 kV (66 / 132 kV systems). Runs at 132 kV. */
    HV(145_000, 132_000);

    private final double maxVolts;
    private final double systemVolts;

    VoltageClass(double maxVolts, double systemVolts) {
        this.maxVolts = maxVolts;
        this.systemVolts = systemVolts;
    }

    public double maxVolts() {
        return maxVolts;
    }

    /** The nominal system voltage of this class's equipment (230 V, 11 kV, 132 kV). */
    public double systemVolts() {
        return systemVolts;
    }

    public boolean canCarry(double systemVolts) {
        return systemVolts <= maxVolts;
    }

    /** The lowest class that can carry {@code volts}. */
    public static VoltageClass forVolts(double volts) {
        for (VoltageClass c : values()) {
            if (c.canCarry(volts)) {
                return c;
            }
        }
        return HV;
    }
}
