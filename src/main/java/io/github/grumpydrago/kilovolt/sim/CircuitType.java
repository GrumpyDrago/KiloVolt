package io.github.grumpydrago.kilovolt.sim;

/**
 * How current returns, which sets the voltage-drop multiplier:
 * {@code dV = factor * I * R_per_metre * length}.
 *
 * <p>The grid solver works with <em>system voltage</em> (line-to-line for three-phase) and a
 * <em>nodal current</em> {@code I' = P / V}. With that convention a circuit is an ordinary
 * resistor of {@link #nodalOhmsFactor()} × (single-conductor resistance), and the physical
 * line current is {@code I' × }{@link #lineCurrentFactor()}.
 */
public enum CircuitType {
    /** Current flows out and back (+ and -). */
    DC(2.0, 2.0, 1.0),
    /** Live and neutral. */
    SINGLE_PHASE(2.0, 2.0, 1.0),
    /** Balanced three-phase, drop measured line-to-line. */
    THREE_PHASE(Math.sqrt(3.0), 1.0, 1.0 / Math.sqrt(3.0));

    private final double dropFactor;
    private final double nodalOhmsFactor;
    private final double lineCurrentFactor;

    CircuitType(double dropFactor, double nodalOhmsFactor, double lineCurrentFactor) {
        this.dropFactor = dropFactor;
        this.nodalOhmsFactor = nodalOhmsFactor;
        this.lineCurrentFactor = lineCurrentFactor;
    }

    /** Voltage-drop multiplier for physical line current. */
    public double dropFactor() {
        return dropFactor;
    }

    /** Multiplier from single-conductor resistance to the solver's equivalent resistance. */
    public double nodalOhmsFactor() {
        return nodalOhmsFactor;
    }

    /** Multiplier from the solver's nodal current to the physical current in each conductor. */
    public double lineCurrentFactor() {
        return lineCurrentFactor;
    }
}
