package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import org.jetbrains.annotations.Nullable;

/**
 * What a block contributes to the grid at its position.
 *
 * @param cable  conductor inside the block (null for devices, which connect with a tiny contact resistance)
 * @param source non-null for generators
 * @param load   non-null for consumers
 */
public record ElectricalNode(Kind kind, double nominalVolts, @Nullable CableSpec cable,
                             @Nullable Source source, @Nullable Load load) {

    /** Phase 2 runs everything at single-phase LV. */
    public static final double LV_VOLTS = 230.0;

    public enum Kind { CABLE, GENERATOR, LOAD, FE_OUTLET }

    public record Source(SourceKind kind, double maxWatts, double setpointVolts) {}

    public record Load(int priority) {}

    public static ElectricalNode cable(CableSpec spec) {
        return new ElectricalNode(Kind.CABLE, LV_VOLTS, spec, null, null);
    }

    public static ElectricalNode generator(double maxWatts) {
        return new ElectricalNode(Kind.GENERATOR, LV_VOLTS, null,
                new Source(SourceKind.GRID_FORMING, maxWatts, LV_VOLTS), null);
    }

    public static ElectricalNode load(Kind kind, int priority) {
        return new ElectricalNode(kind, LV_VOLTS, null, null, new Load(priority));
    }
}
