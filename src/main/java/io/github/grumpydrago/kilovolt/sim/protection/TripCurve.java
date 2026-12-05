package io.github.grumpydrago.kilovolt.sim.protection;

/**
 * Time-current characteristic of an overcurrent device, as a multiple {@code m = I / In} of its rating.
 *
 * <ul>
 *   <li><b>MCB types B / C / D</b> (IEC 60898): a thermal (bimetal) element with an inverse-time
 *       curve {@code t = 40 s / (m² − 1)} above 1.13 × In (≈ 7 s at 2.55 × In, inside the standard's
 *       1–60 s band), plus a magnetic element that trips instantly at 4 / 7.5 / 15 × In (the middle of
 *       the 3–5, 5–10 and 10–20 × In bands).</li>
 *   <li><b>gG fuse</b> (IEC 60269): no magnetic element; a steep curve {@code t = 5500 s / m^5.78}
 *       above 1.25 × In (≈ 100 s at 2 × In, 0.5 s at 5 × In).</li>
 * </ul>
 */
public enum TripCurve {
    B("B", 4.0, 1.13),
    C("C", 7.5, 1.13),
    D("D", 15.0, 1.13),
    GG("gG", 0.0, 1.25);

    private final String label;
    private final double magneticMultiple;
    private final double thermalThreshold;

    TripCurve(String label, double magneticMultiple, double thermalThreshold) {
        this.label = label;
        this.magneticMultiple = magneticMultiple;
        this.thermalThreshold = thermalThreshold;
    }

    public String label() {
        return label;
    }

    public boolean isFuse() {
        return this == GG;
    }

    /** Multiple of In at which the device trips instantly, or {@code +∞} if it has no magnetic element. */
    public double magneticMultiple() {
        return magneticMultiple > 0 ? magneticMultiple : Double.POSITIVE_INFINITY;
    }

    /** Multiple of In below which the device never trips. */
    public double thermalThreshold() {
        return thermalThreshold;
    }

    /** Seconds to trip when carrying {@code m × In} from cold: 0 = instantly, {@code +∞} = never. */
    public double tripSeconds(double m) {
        if (m >= magneticMultiple()) {
            return 0;
        }
        if (m <= thermalThreshold) {
            return Double.POSITIVE_INFINITY;
        }
        return isFuse() ? 5500.0 / Math.pow(m, 5.78) : 40.0 / (m * m - 1.0);
    }

    public static TripCurve byLabel(String label) {
        for (TripCurve c : values()) {
            if (c.label.equalsIgnoreCase(label) || c.name().equalsIgnoreCase(label)) {
                return c;
            }
        }
        return B;
    }
}
