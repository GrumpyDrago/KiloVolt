package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import org.jetbrains.annotations.Nullable;

/**
 * What a block (or one slot of a cable route) contributes to the grid.
 *
 * @param cable        conductor inside the block (null for devices, which connect with a tiny contact resistance)
 * @param ratingFactor multiplier on the cable's current rating (grouping derating in shared routes)
 * @param tapSlot      for junction boxes: the route slot they connect to (-1 = none)
 * @param source       non-null for generators
 * @param load         non-null for consumers
 */
public record ElectricalNode(Kind kind, double nominalVolts, @Nullable CableSpec cable, double ratingFactor,
                             int tapSlot, @Nullable Source source, @Nullable Load load) {

    /** Everything runs at single-phase LV until transformers arrive (Phase 5). */
    public static final double LV_VOLTS = 230.0;

    public enum Kind { CABLE, ROUTE_SLOT, JUNCTION, CONNECTOR, GENERATOR, LOAD, FE_OUTLET }

    public record Source(SourceKind kind, double maxWatts, double setpointVolts) {}

    public record Load(int priority) {}

    public static ElectricalNode cable(CableSpec spec) {
        return new ElectricalNode(Kind.CABLE, LV_VOLTS, spec, 1.0, -1, null, null);
    }

    public static ElectricalNode routeSlot(CableSpec spec, double ratingFactor) {
        return new ElectricalNode(Kind.ROUTE_SLOT, LV_VOLTS, spec, ratingFactor, -1, null, null);
    }

    public static ElectricalNode junction(int tapSlot) {
        return new ElectricalNode(Kind.JUNCTION, LV_VOLTS, null, 1.0, tapSlot, null, null);
    }

    public static ElectricalNode connector() {
        return new ElectricalNode(Kind.CONNECTOR, LV_VOLTS, null, 1.0, -1, null, null);
    }

    public static ElectricalNode generator(double maxWatts) {
        return new ElectricalNode(Kind.GENERATOR, LV_VOLTS, null, 1.0, -1,
                new Source(SourceKind.GRID_FORMING, maxWatts, LV_VOLTS), null);
    }

    public static ElectricalNode load(Kind kind, int priority) {
        return new ElectricalNode(kind, LV_VOLTS, null, 1.0, -1, null, new Load(priority));
    }

    /** Continuous current rating, or 0 for "no thermal limit" (devices). */
    public double ratedAmps() {
        return cable == null ? 0 : cable.ratedAmps() * ratingFactor;
    }
}
