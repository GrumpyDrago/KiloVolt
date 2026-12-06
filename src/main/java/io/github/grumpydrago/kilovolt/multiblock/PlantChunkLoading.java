package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

/**
 * Keeps formed power stations' chunks loaded (and ticking), so a plant nobody is standing next to keeps
 * generating. The tickets are saved with the world and come back after a restart. Turn it off with the
 * {@code chunkLoadPowerStations} server option (existing tickets are then dropped at the next start).
 */
public final class PlantChunkLoading {
    static final TicketController CONTROLLER = new TicketController(KiloVolt.id("power_station"),
            (level, tickets) -> {
                if (!KiloVoltConfig.CHUNK_LOAD_POWER_STATIONS.get()) {
                    List.copyOf(tickets.getBlockTickets().keySet()).forEach(tickets::removeAllTickets);
                }
            });

    private PlantChunkLoading() {}

    public static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    /** The chunks a structure covers: its controller, terminal and every matched part. */
    static Set<Long> chunksOf(BlockPos controller, PlantControllerBlockEntity.Structure structure) {
        Set<Long> out = new HashSet<>();
        out.add(ChunkPos.asLong(controller));
        if (structure.terminal() != null) {
            out.add(ChunkPos.asLong(structure.terminal()));
        }
        if (structure.match() != null) {
            for (List<BlockPos> parts : structure.match().parts().values()) {
                for (BlockPos p : parts) {
                    out.add(ChunkPos.asLong(p));
                }
            }
        }
        return out;
    }

    /** Moves {@code owner}'s tickets from {@code held} to {@code want}; returns what is now held. */
    static Set<Long> update(ServerLevel level, BlockPos owner, Set<Long> held, Set<Long> want) {
        if (!KiloVoltConfig.CHUNK_LOAD_POWER_STATIONS.get()) {
            want = Set.of();
        }
        for (long c : held) {
            if (!want.contains(c)) {
                CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), false, true);
            }
        }
        for (long c : want) {
            if (!held.contains(c)) {
                CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), true, true);
            }
        }
        return Set.copyOf(want);
    }
}
