package io.github.grumpydrago.kilovolt.sim;

/** Insulation class of a conductor: the highest system voltage it may safely carry. */
public enum VoltageClass {
    /** Low voltage: up to 1 kV (12 V DC through 480 V three-phase). */
    LV(1_000),
    /** Medium voltage: distribution, up to 36 kV (11 / 13.8 / 33 kV systems). */
    MV(36_000),
    /** High voltage: transmission, up to 145 kV (66 / 132 kV systems). */
    HV(145_000);

    private final double maxVolts;

    VoltageClass(double maxVolts) {
        this.maxVolts = maxVolts;
    }

    public double maxVolts() {
        return maxVolts;
    }

    public boolean canCarry(double systemVolts) {
        return systemVolts <= maxVolts;
    }
}
