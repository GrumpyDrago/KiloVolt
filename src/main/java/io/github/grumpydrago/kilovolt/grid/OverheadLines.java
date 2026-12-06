package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.network.WiresPayload;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Server-side API for stringing and removing overhead wires. Keeps save data, grid and clients in step. */
public final class OverheadLines {
    /** Longest LV span between two connectors, in blocks (see {@link #maxSpan}). */
    public static final double MAX_SPAN = 32.0;
    /** Wires per connector. */
    public static final int MAX_PER_CONNECTOR = 4;

    public enum Result {
        OK, SAME_POINT, TOO_LONG, CONNECTOR_FULL, ALREADY_CONNECTED, NOT_A_CONNECTOR,
        /** The wire's voltage class doesn't match the insulators. */
        WRONG_INSULATOR,
        /** Something solid is within the line's clearance distance (trees count). */
        OBSTRUCTED,
        /** The line hangs too close to the ground or a structure below it. */
        TOO_LOW
    }

    /** A check result, with the offending block for clearance problems. */
    public record Check(Result result, @Nullable BlockPos at) {
        static final Check OK = new Check(Result.OK, null);

        static Check of(Result result) {
            return new Check(result, null);
        }
    }

    private OverheadLines() {}

    /** Longest span for a voltage class: taller supports, longer spans. */
    public static double maxSpan(VoltageClass c) {
        return switch (c) {
            case LV -> MAX_SPAN;
            case MV -> 48;
            case HV -> 64;
        };
    }

    /**
     * Minimum distance (blocks) from a bare conductor to anything solid: a scaled-down version of real
     * safety clearances. LV aerial cable is insulated and isn't checked, to keep LV wiring easy.
     */
    public static int clearance(VoltageClass c) {
        return switch (c) {
            case LV -> 0;
            case MV -> 1;
            case HV -> 2;
        };
    }

    /** Minimum height of a bare conductor above the ground or anything below it. */
    public static int groundClearance(VoltageClass c) {
        return switch (c) {
            case LV -> 0;
            case MV -> 4;
            case HV -> 6;
        };
    }

    /** Wire length (blocks) and so the number of aerial cable items it costs. */
    public static int cost(BlockPos a, BlockPos b) {
        return (int) Math.ceil(Math.sqrt(a.distSqr(b)));
    }

    public static Check check(ServerLevel level, BlockPos a, BlockPos b, CableSpec spec) {
        if (a.equals(b)) {
            return Check.of(Result.SAME_POINT);
        }
        // Span first: the stored first end may be far away (or from another dimension), and looking at its
        // block would load its chunk.
        double span = maxSpan(spec.voltageClass());
        if (a.distSqr(b) > span * span) {
            return Check.of(Result.TOO_LONG);
        }
        if (!level.isLoaded(a) || !level.isLoaded(b)
                || !(level.getBlockState(a).getBlock() instanceof ConnectorBlock ca)
                || !(level.getBlockState(b).getBlock() instanceof ConnectorBlock cb)) {
            return Check.of(Result.NOT_A_CONNECTOR);
        }
        if (ca.voltageClass() != spec.voltageClass() || cb.voltageClass() != spec.voltageClass()) {
            return Check.of(Result.WRONG_INSULATOR);
        }
        OverheadWires data = OverheadWires.get(level);
        OverheadWires.Wire wire = OverheadWires.Wire.of(a, b, spec);
        if (data.all().contains(wire)) {
            return Check.of(Result.ALREADY_CONNECTED);
        }
        if (data.at(a).size() >= MAX_PER_CONNECTOR || data.at(b).size() >= MAX_PER_CONNECTOR) {
            return Check.of(Result.CONNECTOR_FULL);
        }
        return checkClearance(level, a, b, spec.voltageClass());
    }

    /**
     * Walks the wire in half-block steps. Near each end (within the clearance plus 1.5 blocks) the
     * supporting pole or tower is allowed; elsewhere nothing solid may come within {@link #clearance},
     * nor within {@link #groundClearance} straight below.
     */
    static Check checkClearance(BlockGetter level, BlockPos from, BlockPos to, VoltageClass c) {
        int radius = clearance(c);
        int below = groundClearance(c);
        if (radius == 0 && below == 0) {
            return Check.OK;
        }
        Vec3 a = WireGeometry.attachPoint(level, from);
        Vec3 b = WireGeometry.attachPoint(level, to);
        double sag = WireGeometry.sag(a, b);
        double exclusion = radius + 1.5;
        int steps = (int) Math.ceil(a.distanceTo(b) * 2);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 1; i < steps; i++) {
            Vec3 p = WireGeometry.point(a, b, i / (double) steps, sag);
            if (p.distanceTo(a) < exclusion || p.distanceTo(b) < exclusion) {
                continue;
            }
            int px = Mth.floor(p.x);
            int py = Mth.floor(p.y);
            int pz = Mth.floor(p.z);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        cursor.set(px + dx, py + dy, pz + dz);
                        if (distanceToBlock(p, cursor) <= radius && solid(level, cursor)) {
                            return new Check(Result.OBSTRUCTED, cursor.immutable());
                        }
                    }
                }
            }
            for (int dy = 1; dy <= below; dy++) {
                cursor.set(px, Mth.floor(p.y - dy), pz);
                if (solid(level, cursor)) {
                    return new Check(Result.TOO_LOW, cursor.immutable());
                }
            }
        }
        return Check.OK;
    }

    private static boolean solid(BlockGetter level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Distance from a point to the nearest point of a block's cube (0 inside). */
    private static double distanceToBlock(Vec3 p, BlockPos pos) {
        double dx = Math.max(0, Math.max(pos.getX() - p.x, p.x - (pos.getX() + 1)));
        double dy = Math.max(0, Math.max(pos.getY() - p.y, p.y - (pos.getY() + 1)));
        double dz = Math.max(0, Math.max(pos.getZ() - p.z, p.z - (pos.getZ() + 1)));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static Result connect(ServerLevel level, BlockPos a, BlockPos b, CableSpec spec) {
        Result result = check(level, a, b, spec).result();
        if (result != Result.OK) {
            return result;
        }
        OverheadWires.Wire wire = OverheadWires.Wire.of(a, b, spec);
        OverheadWires.get(level).add(wire);
        GridManager.get(level).wireAdded(wire);
        PacketDistributor.sendToPlayersInDimension(level, WiresPayload.added(wire));
        return Result.OK;
    }

    /** Removes one wire (e.g. burnt out). */
    public static void disconnect(ServerLevel level, OverheadWires.Wire wire) {
        GridManager grid = GridManager.getIfPresent(level);
        if (grid != null) {
            grid.wireRemoved(wire);
        }
        if (OverheadWires.get(level).remove(wire)) {
            PacketDistributor.sendToPlayersInDimension(level, WiresPayload.removed(List.of(wire)));
        }
    }

    /** Removes every wire attached to {@code pos}. @return the removed wires (e.g. to refund items). */
    public static List<OverheadWires.Wire> disconnectAll(ServerLevel level, BlockPos pos) {
        OverheadWires data = OverheadWires.get(level);
        List<OverheadWires.Wire> removed = List.copyOf(data.at(pos));
        GridManager grid = GridManager.getIfPresent(level);
        for (OverheadWires.Wire wire : removed) {
            if (grid != null) {
                grid.wireRemoved(wire); // before the save data changes, while both ends still resolve
            }
            data.remove(wire);
        }
        if (!removed.isEmpty()) {
            PacketDistributor.sendToPlayersInDimension(level, WiresPayload.removed(removed));
        }
        return removed;
    }
}
