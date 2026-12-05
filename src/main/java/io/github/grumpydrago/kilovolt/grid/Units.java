package io.github.grumpydrago.kilovolt.grid;

import java.util.Locale;

/** Human-readable formatting of electrical quantities. */
public final class Units {
    private Units() {}

    public static String watts(double w) {
        return scaled(w, "W");
    }

    public static String volts(double v) {
        return scaled(v, "V");
    }

    public static String amps(double a) {
        return scaled(a, "A");
    }

    /** Energy in Wh / kWh / MWh. */
    public static String energy(double joules) {
        return scaled(joules / 3600.0, "Wh");
    }

    /** A duration such as "0.4 s", "13 s" or "6.2 min". */
    public static String seconds(double s) {
        if (Double.isInfinite(s)) {
            return "∞";
        }
        if (s >= 120) {
            return String.format(Locale.ROOT, "%.1f min", s / 60);
        }
        return s >= 10 ? String.format(Locale.ROOT, "%.0f s", s) : String.format(Locale.ROOT, "%.1f s", s);
    }

    public static String percent(double fraction) {
        return String.format(Locale.ROOT, "%.0f%%", fraction * 100);
    }

    public static String fe(double fePerTick) {
        return fePerTick >= 100 ? String.format(Locale.ROOT, "%,.0f", fePerTick)
                : String.format(Locale.ROOT, "%.1f", fePerTick);
    }

    static String scaled(double value, String unit) {
        double abs = Math.abs(value);
        if (abs >= 1e6) {
            return String.format(Locale.ROOT, "%.2f M%s", value / 1e6, unit);
        }
        if (abs >= 1e3) {
            return String.format(Locale.ROOT, "%.2f k%s", value / 1e3, unit);
        }
        if (abs >= 100 || abs == 0) {
            return String.format(Locale.ROOT, "%.0f %s", value, unit);
        }
        return String.format(Locale.ROOT, "%.1f %s", value, unit);
    }
}
