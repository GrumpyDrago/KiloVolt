package io.github.grumpydrago.kilovolt.sim;

/**
 * Electrical properties of one cable size. Players see the name, voltage class and rated amps;
 * the real cross-section is only shown in the advanced (Shift) tooltip.
 *
 * @param id               registry-style id, e.g. {@code light_lv}
 * @param voltageClass     insulation class
 * @param ratedAmps        continuous current rating before the cable starts to overheat
 * @param conductor        conductor metal
 * @param crossSectionMm2  real-world equivalent cross-section
 * @param cores            4 for three phases and the neutral; 2 for a twin LV cable (one phase and the neutral)
 */
public record CableSpec(String id, VoltageClass voltageClass, double ratedAmps,
                        Conductor conductor, double crossSectionMm2, int cores) {

    public CableSpec(String id, VoltageClass voltageClass, double ratedAmps, Conductor conductor,
                     double crossSectionMm2) {
        this(id, voltageClass, ratedAmps, conductor, crossSectionMm2, 4);
    }

    /** One phase and the neutral: a run of it carries whichever single phase the grid gives it. */
    public boolean twoCore() {
        return cores == 2;
    }

    /**
     * Series reactance of one conductor at 50 Hz, ohms per metre: about 0.08 Ω/km for a multicore cable, whose
     * conductors run close together, and 0.35 Ω/km for an overhead line, whose are spaced apart.
     */
    public static final double CABLE_REACTANCE_PER_METRE = 0.08e-3;
    public static final double OVERHEAD_REACTANCE_PER_METRE = 0.35e-3;

    public CableSpec {
        if (ratedAmps <= 0 || crossSectionMm2 <= 0) {
            throw new IllegalArgumentException("Cable ratings must be positive: " + id);
        }
    }

    /** Resistance of a single conductor, per metre (= per block). */
    public double ohmsPerMetre() {
        return conductor.ohmsPerMetre(crossSectionMm2);
    }

    /** Voltage lost along a run of this cable carrying {@code amps}. */
    public double voltageDrop(double amps, double metres, CircuitType circuit) {
        return circuit.dropFactor() * amps * ohmsPerMetre() * metres;
    }

    /**
     * Longest run that keeps the drop within {@code maxDropFraction} of {@code nominalVolts}
     * while carrying the full rated current. Used for the "good for runs up to ~N m" tooltip.
     */
    public double maxRunMetres(double nominalVolts, double maxDropFraction, CircuitType circuit) {
        return (maxDropFraction * nominalVolts) / (circuit.dropFactor() * ratedAmps * ohmsPerMetre());
    }

    /** Rough power the cable can carry at its rated current, in watts. */
    public double ratedWatts(double nominalVolts, CircuitType circuit) {
        double phases = circuit == CircuitType.THREE_PHASE ? Math.sqrt(3.0) : 1.0;
        return phases * nominalVolts * ratedAmps;
    }

    /** e.g. "6 mm² Cu" for the advanced tooltip. */
    public String equivalentSize() {
        String mm2 = crossSectionMm2 == Math.rint(crossSectionMm2)
                ? String.valueOf((long) crossSectionMm2)
                : String.valueOf(crossSectionMm2);
        return mm2 + " mm² " + conductor.symbol();
    }
}
