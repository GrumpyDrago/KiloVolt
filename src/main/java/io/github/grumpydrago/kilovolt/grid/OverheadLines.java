package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.network.WiresPayload;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-side API for stringing and removing overhead wires. Keeps save data, grid and clients in step. */
public final class OverheadLines {
    /** Longest span between two connectors, in blocks. */
    public static final double MAX_SPAN = 32.0;
    /** Wires per connector. */
    public static final int MAX_PER_CONNECTOR = 4;

    public enum Result { OK, SAME_POINT, TOO_LONG, CONNECTOR_FULL, ALREADY_CONNECTED, NOT_A_CONNECTOR }

    private OverheadLines() {}

    /** Wire length (blocks) and so the number of aerial cable items it costs. */
    public static int cost(BlockPos a, BlockPos b) {
        return (int) Math.ceil(Math.sqrt(a.distSqr(b)));
    }

    public static Result check(ServerLevel level, BlockPos a, BlockPos b, CableSpec spec) {
        if (a.equals(b)) {
            return Result.SAME_POINT;
        }
        if (!(level.getBlockState(a).getBlock() instanceof ConnectorBlock)
                || !(level.getBlockState(b).getBlock() instanceof ConnectorBlock)) {
            return Result.NOT_A_CONNECTOR;
        }
        if (a.distSqr(b) > MAX_SPAN * MAX_SPAN) {
            return Result.TOO_LONG;
        }
        OverheadWires data = OverheadWires.get(level);
        OverheadWires.Wire wire = OverheadWires.Wire.of(a, b, spec);
        if (data.all().contains(wire)) {
            return Result.ALREADY_CONNECTED;
        }
        if (data.at(a).size() >= MAX_PER_CONNECTOR || data.at(b).size() >= MAX_PER_CONNECTOR) {
            return Result.CONNECTOR_FULL;
        }
        return Result.OK;
    }

    public static Result connect(ServerLevel level, BlockPos a, BlockPos b, CableSpec spec) {
        Result result = check(level, a, b, spec);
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
