package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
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
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class PlantChunkLoading {
    /** Ticket owners restored at startup, per dimension, not yet seen to still be power stations. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Set<Long>>> UNCHECKED = new ConcurrentHashMap<>();

    static final TicketController CONTROLLER = new TicketController(KiloVolt.id("power_station"),
            (level, tickets) -> {
                if (!KiloVoltConfig.CHUNK_LOAD_POWER_STATIONS.get()) {
                    List.copyOf(tickets.getBlockTickets().keySet()).forEach(tickets::removeAllTickets);
                    return;
                }
                // Nothing is loaded yet, so whether each owner is still a power station is checked once its
                // chunk (which its own ticket loads) is up: see onLevelTick.
                Map<BlockPos, Set<Long>> owners = new HashMap<>();
                tickets.getBlockTickets().forEach((owner, held) -> {
                    Set<Long> chunks = new HashSet<>(held.nonTicking());
                    chunks.addAll(held.ticking());
                    owners.put(owner.immutable(), chunks);
                });
                UNCHECKED.put(level.dimension(), owners);
            });


    private PlantChunkLoading() {}

    public static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    /**
     * Drops the tickets of an owner that is no longer a power station controller (removed while its chunk wasn't
     * loaded, e.g. by editing the world outside the game): they would otherwise keep its chunks loaded forever.
     */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) {
            return;
        }
        Map<BlockPos, Set<Long>> owners = UNCHECKED.get(level.dimension());
        if (owners == null) {
            return;
        }
        for (var it = owners.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            BlockPos owner = e.getKey();
            if (!level.isLoaded(owner)) {
                continue;
            }
            it.remove();
            if (!(level.getBlockEntity(owner) instanceof PlantControllerBlockEntity)) {
                update(level, owner, e.getValue(), Set.of());
            }
        }
        if (owners.isEmpty()) {
            UNCHECKED.remove(level.dimension());
        }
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
