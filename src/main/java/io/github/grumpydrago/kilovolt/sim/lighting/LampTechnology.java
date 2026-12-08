package io.github.grumpydrago.kilovolt.sim.lighting;

/**
 * How a kind of lamp behaves electrically. All curves take the supply voltage as a fraction of nominal
 * ({@code v} = 1 at 230 V).
 *
 * <ul>
 *   <li><b>Filament</b> (carbon, tungsten): a hot resistor. Its resistance rises with temperature, so power goes as
 *       about V<sup>1.6</sup> rather than V²; light as V<sup>3.4</sup>; and life as V<sup>-13</sup>, the
 *       classic lamp laws. 5 % over voltage halves a bulb's life, 5 % under nearly doubles it.</li>
 *   <li><b>Halogen</b>: a filament in a quartz envelope with halogen gas that puts evaporated tungsten back on the
 *       filament: the same laws, but brighter per watt and twice the life.</li>
 *   <li><b>Fluorescent</b> on a magnetic ballast: the choke makes it a 0.5 power factor load unless the fitting has
 *       a correction capacitor. A glow starter takes a moment to strike it (flickering), it goes out below about
 *       80 % voltage, and every start wears the electrodes.</li>
 *   <li><b>LED</b>: a constant-power driver. Full light down to about 75 % voltage, then the driver drops out;
 *       overvoltage wears the driver.</li>
 *   <li><b>Sodium</b> (high-pressure sodium, HID): a gas arc that takes a minute to warm up to full light, goes out
 *       in a dip below about 80 % voltage, and then has to cool for most of a minute before it will strike again.
 *       Street lighting's orange glow.</li>
 * </ul>
 */
public enum LampTechnology {
    FILAMENT(1.0, 1.0),
    HALOGEN(1.0, 1.0),
    FLUORESCENT(0.5, 0.92),
    LED(0.9, 0.9),
    SODIUM(0.9, 0.9);

    /** Lagging power factor in a plain fitting. */
    public final double powerFactor;
    /** Power factor with a correction capacitor in the fitting. */
    public final double correctedPowerFactor;

    LampTechnology(double powerFactor, double correctedPowerFactor) {
        this.powerFactor = powerFactor;
        this.correctedPowerFactor = correctedPowerFactor;
    }

    /** Below this fraction of nominal voltage an arc lamp goes out or an LED driver drops out. */
    public static final double ARC_DROPOUT = 0.8;
    public static final double LED_DROPOUT = 0.75;

    public boolean isFilament() {
        return this == FILAMENT || this == HALOGEN;
    }

    /** Whether it needs a ballast and starts like a discharge lamp. */
    public boolean isDischarge() {
        return this == FLUORESCENT || this == SODIUM;
    }

    /** Power it takes when lit at voltage {@code v}, as a fraction of its rated power. */
    public double power(double v) {
        if (v <= 0) {
            return 0;
        }
        return switch (this) {
            case FILAMENT, HALOGEN -> Math.pow(v, 1.6);
            case FLUORESCENT, SODIUM -> Math.min(1.25, v); // the ballast's choke limits it
            case LED -> 1.0; // the driver holds its output
        };
    }

    /** Light output at voltage {@code v}, as a fraction of rated (before warm-up). */
    public double flux(double v) {
        if (v <= 0) {
            return 0;
        }
        return switch (this) {
            case FILAMENT, HALOGEN -> Math.pow(v, 3.4);
            case FLUORESCENT, SODIUM -> v < ARC_DROPOUT ? 0 : Math.min(1.2, Math.pow(v, 1.5));
            case LED -> v < LED_DROPOUT ? 0 : 1.0;
        };
    }

    /**
     * How fast the lamp wears at voltage {@code v} while lit, as a multiple of its rated life's rate (1 at nominal).
     * Filaments follow the V^-13 life law; drivers and ballasts mind only overvoltage.
     */
    public double wearRate(double v) {
        if (v <= 0) {
            return 0;
        }
        return switch (this) {
            case FILAMENT, HALOGEN -> Math.pow(v, 13);
            case FLUORESCENT, SODIUM -> 1 + 10 * Math.max(0, v - 1.05);
            case LED -> 1 + 20 * Math.max(0, v - 1.10);
        };
    }

    /** Hours of life one start takes (electrode wear on discharge lamps), on top of the running hours. */
    public double hoursPerStart() {
        return switch (this) {
            case FLUORESCENT -> 3;
            case SODIUM -> 2;
            default -> 0;
        };
    }

    /**
     * Light level (0–15) for a lamp whose full level is {@code fullLevel} giving {@code flux} of its rated light.
     * Our eyes see light logarithmically: half the light looks about four levels dimmer.
     */
    public static int lightLevel(int fullLevel, double flux) {
        if (flux <= 0.02 || fullLevel <= 0) {
            return 0;
        }
        double level = fullLevel + 4 * Math.log(flux) / Math.log(2);
        return (int) Math.max(1, Math.min(15, Math.round(level)));
    }
}
