package io.github.grumpydrago.kilovolt.grid;

import java.util.Locale;

/** Human-readable formatting of electrical quantities. */
public final class Units {
    private Units() {}

    public static String watts(double w) {
        return scaled(w, "W");
    }

    /** Apparent power (transformer ratings). */
    public static String voltAmps(double va) {
        return scaled(va, "VA");
    }

    /** Reactive power. */
    public static String vars(double vars) {
        return scaled(vars, "var");
    }

    public static String volts(double v) {
        return scaled(v, "V");
    }

    /** Amps; below 0.1 A in mA (MV / HV currents for small loads are tiny). */
    public static String amps(double a) {
        double abs = Math.abs(a);
        if (abs > 0 && abs < 0.1) {
            return String.format(Locale.ROOT, "%.0f mA", a * 1000);
        }
        return scaled(a, "A");
    }

    /** Energy in Wh / kWh / MWh. */
    public static String energy(double joules) {
        return scaled(joules / 3600.0, "Wh");
    }

    /** A duration such as "0.4 s", "13 s", "6.2 min", "3.5 h" or "4.2 days". */
    public static String seconds(double s) {
        if (Double.isInfinite(s)) {
            return "∞";
        }
        if (s >= 2 * 86_400) {
            return String.format(Locale.ROOT, "%.1f days", s / 86_400);
        }
        if (s >= 2 * 3600) {
            return String.format(Locale.ROOT, "%.1f h", s / 3600);
        }
        if (s >= 120) {
            return String.format(Locale.ROOT, "%.1f min", s / 60);
        }
        return s >= 10 ? String.format(Locale.ROOT, "%.0f s", s) : String.format(Locale.ROOT, "%.1f s", s);
    }

    public static final double NOMINAL_HZ = io.github.grumpydrago.kilovolt.sim.grid.GridEngine.NOMINAL_HZ;

    public static String hertz(double hz) {
        return String.format(Locale.ROOT, "%.2f Hz", hz);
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
        if (abs >= 999_995) { // rounds to 1000.00 k: show as M
            return String.format(Locale.ROOT, "%.2f M%s", value / 1e6, unit);
        }
        if (abs >= 999.95) {
            return String.format(Locale.ROOT, "%.2f k%s", value / 1e3, unit);
        }
        if (abs >= 100 || abs == 0) {
            return String.format(Locale.ROOT, "%.0f %s", value, unit);
        }
        return String.format(Locale.ROOT, "%.1f %s", value, unit);
    }
}
