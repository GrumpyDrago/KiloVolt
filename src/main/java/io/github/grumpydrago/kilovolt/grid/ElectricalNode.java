package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.SourceDynamics;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * What a block (or one part of a block) contributes to the grid.
 *
 * @param cable        conductor inside the block (null for devices, which connect with a tiny contact resistance)
 * @param ratingFactor multiplier on the cable's current rating (grouping derating in shared routes)
 * @param channel      for route slots and distribution-board ways: which slot / way this node carries (-1 = none)
 * @param tapSlot      for junction boxes: the route slot they connect to (-1 = none)
 * @param faces        bit mask of the block faces this node may connect through ({@link #ALL_FACES} by default)
 * @param source       non-null for generators
 * @param load         non-null for consumers
 */
public record ElectricalNode(Kind kind, double nominalVolts, @Nullable CableSpec cable, double ratingFactor,
                             int channel, int tapSlot, int faces, @Nullable Source source, @Nullable Load load) {

    /** LV system voltage (single phase). MV and HV equipment run at {@link VoltageClass#systemVolts()}. */
    public static final double LV_VOLTS = 230.0;
    public static final int ALL_FACES = 0b111111;

    public enum Kind {
        CABLE, ROUTE_SLOT, JUNCTION, CONNECTOR, GENERATOR, LOAD, FE_OUTLET,
        /** One side of an in-line device (breaker, fuse, switch, meter) or a board's supply bus. */
        TERMINAL,
        /** One outgoing way of a distribution board; feeds the same-numbered slot of an adjacent route. */
        BOARD_WAY
    }

    /**
     * @param storage battery-backed (inverters, UPS): these only form the grid when nothing else does, so
     *                {@link GridManager#hasGridSupply} ignores them
     * @param dynamics inertia and governor, for the frequency model (grid-forming sources only)
     */
    public record Source(SourceKind kind, double maxWatts, double setpointVolts, boolean storage,
                         SourceDynamics dynamics) {}

    /**
     * @param phase       the LV phase a single-phase load hangs on ({@link Phase#THREE} for a balanced three-phase
     *                    load); null: chosen by the grid (the block's choice, else spread by position)
     * @param powerFactor watts / volt-amperes at full load, lagging (motors ≈ 0.8, heaters 1)
     * @param singleFallback a three-phase load that also runs on one phase (a single-phase machine wired to 3φ):
     *                    it takes one phase if not all three reach it
     */
    public record Load(int priority, @Nullable Phase phase, double powerFactor, boolean singleFallback) {
        public Load(int priority, @Nullable Phase phase, double powerFactor) {
            this(priority, phase, powerFactor, false);
        }

        public Load(int priority) {
            this(priority, null, 1.0);
        }

        /** Reactive power at {@code watts} for a lagging power factor. */
        public static double varsAt(double watts, double powerFactor) {
            if (powerFactor >= 1 || powerFactor <= 0) {
                return 0;
            }
            return watts * Math.sqrt(1 - powerFactor * powerFactor) / powerFactor;
        }
    }

    public static int face(Direction direction) {
        return 1 << direction.get3DDataValue();
    }

    public static int allExcept(Direction direction) {
        return ALL_FACES & ~face(direction);
    }

    public static ElectricalNode cable(CableSpec spec) {
        return new ElectricalNode(Kind.CABLE, spec.voltageClass().systemVolts(), spec, 1.0, -1, -1, ALL_FACES, null, null);
    }

    public static ElectricalNode routeSlot(CableSpec spec, double ratingFactor, int slot, int faces) {
        return new ElectricalNode(Kind.ROUTE_SLOT, spec.voltageClass().systemVolts(), spec, ratingFactor, slot, -1, faces, null, null);
    }

    public static ElectricalNode junction(int tapSlot) {
        return junction(tapSlot, VoltageClass.LV);
    }

    /** A junction box tapping a route slot that carries {@code voltageClass} cable. */
    public static ElectricalNode junction(int tapSlot, VoltageClass voltageClass) {
        return new ElectricalNode(Kind.JUNCTION, voltageClass.systemVolts(), null, 1.0, -1, tapSlot, ALL_FACES,
                null, null);
    }

    public static ElectricalNode connector() {
        return connector(VoltageClass.LV);
    }

    public static ElectricalNode connector(VoltageClass voltageClass) {
        return new ElectricalNode(Kind.CONNECTOR, voltageClass.systemVolts(), null, 1.0, -1, -1, ALL_FACES,
                null, null);
    }

    public static ElectricalNode generator(double maxWatts) {
        return new ElectricalNode(Kind.GENERATOR, LV_VOLTS, null, 1.0, -1, -1, ALL_FACES,
                new Source(SourceKind.GRID_FORMING, maxWatts, LV_VOLTS, false, SourceDynamics.INFINITE_BUS), null);
    }

    /** A generator connecting through {@code faces}: a grid-forming set or a grid-following renewable. */
    public static ElectricalNode generator(int faces, SourceKind kind, double maxWatts) {
        return new ElectricalNode(Kind.GENERATOR, LV_VOLTS, null, 1.0, -1, -1, faces,
                new Source(kind, maxWatts, LV_VOLTS, false, SourceDynamics.GEN_SET), null);
    }

    public static ElectricalNode load(Kind kind, int priority) {
        return load(kind, priority, LV_VOLTS);
    }

    /** A consumer at a given system voltage (11 kV for big machines). */
    public static ElectricalNode load(Kind kind, int priority, double nominalVolts) {
        return new ElectricalNode(kind, nominalVolts, null, 1.0, -1, -1, ALL_FACES, null, new Load(priority));
    }

    /** A consumer with a phase (null: let the grid choose) and lagging power factor. */
    public static ElectricalNode load(Kind kind, int priority, double nominalVolts, @Nullable Phase phase,
                                      double powerFactor) {
        return new ElectricalNode(kind, nominalVolts, null, 1.0, -1, -1, ALL_FACES, null,
                new Load(priority, phase, powerFactor));
    }

    /**
     * The same node with its load moved to {@code phase} (no-op without a load, or for a three-phase load). A
     * single-phase load moved to {@link Phase#THREE} still runs on one phase when that is all it gets.
     */
    public ElectricalNode withPhase(@Nullable Phase phase) {
        if (load == null || load.phase() == Phase.THREE || phase == null) {
            return this;
        }
        return new ElectricalNode(kind, nominalVolts, cable, ratingFactor, channel, tapSlot, faces, source,
                new Load(load.priority(), phase, load.powerFactor(), phase == Phase.THREE));
    }

    /** A device terminal that only connects through the given faces. */
    public static ElectricalNode terminal(int faces) {
        return terminal(faces, LV_VOLTS);
    }

    /** A device terminal at a given system voltage (e.g. a transformer winding). */
    public static ElectricalNode terminal(int faces, double nominalVolts) {
        return new ElectricalNode(Kind.TERMINAL, nominalVolts, null, 1.0, -1, -1, faces, null, null);
    }

    public static ElectricalNode boardWay(int way, int faces) {
        return new ElectricalNode(Kind.BOARD_WAY, LV_VOLTS, null, 1.0, way, -1, faces, null, null);
    }

    /**
     * A battery-backed device terminal (inverter, UPS) in one of its modes: forming or following the grid
     * ({@code source}), charging ({@code load}), or neither.
     */
    public static ElectricalNode storage(int faces, @Nullable SourceKind kind, double maxWatts, boolean charging) {
        return new ElectricalNode(Kind.TERMINAL, LV_VOLTS, null, 1.0, -1, -1, faces,
                kind == null ? null : new Source(kind, maxWatts, LV_VOLTS, true, SourceDynamics.INVERTER),
                charging ? new Load(CHARGING_PRIORITY) : null);
    }

    /**
     * A power-station terminal at {@code nominalVolts}: a generator ({@code kind} non-null), a load
     * ({@code load}), both, or neither (out of service).
     */
    public static ElectricalNode plant(int faces, double nominalVolts, @Nullable SourceKind kind, double maxWatts,
                                       boolean storage, boolean load) {
        return new ElectricalNode(Kind.GENERATOR, nominalVolts, null, 1.0, -1, -1, faces,
                kind == null ? null : new Source(kind, maxWatts, nominalVolts, storage,
                        storage ? SourceDynamics.INVERTER : SourceDynamics.DEFAULT),
                load ? new Load(CHARGING_PRIORITY) : null);
    }

    /** The same node with a source that has the given inertia / governor (no-op without a source). */
    public ElectricalNode withDynamics(SourceDynamics dynamics) {
        if (source == null) {
            return this;
        }
        return new ElectricalNode(kind, nominalVolts, cable, ratingFactor, channel, tapSlot, faces,
                new Source(source.kind(), source.maxWatts(), source.setpointVolts(), source.storage(), dynamics),
                load);
    }

    /** Battery charging is the first thing shed when supply runs short. */
    public static final int CHARGING_PRIORITY = -10;

    /** Route slots and board ways carry a numbered circuit and only meet the same number. */
    public boolean isChannel() {
        return kind == Kind.ROUTE_SLOT || kind == Kind.BOARD_WAY;
    }

    public boolean connectsThrough(Direction side) {
        return (faces & face(side)) != 0;
    }

    /** Insulation class: what this node may safely be energised at. */
    /** A cable, route slot or overhead connector: something that carries current rather than terminates it. */
    public boolean isConductor() {
        return kind == Kind.CABLE || kind == Kind.ROUTE_SLOT || kind == Kind.CONNECTOR;
    }

    public VoltageClass insulation() {
        return VoltageClass.forVolts(nominalVolts);
    }

    /** Continuous current rating, or 0 for "no thermal limit" (devices). */
    public double ratedAmps() {
        return cable == null ? 0 : cable.ratedAmps() * ratingFactor;
    }
}
