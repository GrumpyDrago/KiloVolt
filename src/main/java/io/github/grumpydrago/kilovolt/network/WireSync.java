package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends each player only the overhead wires near them: those whose midpoint is in the 3 × 3 block of
 * {@link OverheadWires#REGION_SHIFT 256-block} regions around the player, so at least 256 blocks in every
 * direction (the client draws at most that far). As a player crosses into another region the client gets the
 * difference; a new dimension, login or respawn replaces the whole list.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class WireSync {
    /** Ticks between checks of which region each player is in. */
    static final int CHECK_TICKS = 10;

    /** What a player's client holds: every wire in the regions around {@code centre} of {@code dimension}. */
    private record View(ResourceKey<Level> dimension, long centre) {
        boolean covers(ResourceKey<Level> dim, long region) {
            return dimension.equals(dim) && near(centre, region);
        }
    }

    private static final Map<UUID, View> VIEWS = new HashMap<>();

    private WireSync() {}

    static boolean near(long centre, long region) {
        return Math.abs(ChunkPos.getX(centre) - ChunkPos.getX(region)) <= 1
                && Math.abs(ChunkPos.getZ(centre) - ChunkPos.getZ(region)) <= 1;
    }

    private static List<Long> around(long centre) {
        List<Long> out = new ArrayList<>(9);
        int cx = ChunkPos.getX(centre);
        int cz = ChunkPos.getZ(centre);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                out.add(ChunkPos.asLong(cx + dx, cz + dz));
            }
        }
        return out;
    }

    private static long regionOf(ServerPlayer player) {
        return OverheadWires.region(player.getBlockX(), player.getBlockZ());
    }

    // ---- wire changes -----------------------------------------------------------------------

    /** A wire was strung: tell the players whose view covers it. */
    public static void added(ServerLevel level, OverheadWires.Wire wire) {
        long region = OverheadWires.region(wire);
        for (ServerPlayer player : level.players()) {
            View view = VIEWS.get(player.getUUID());
            if (view != null && view.covers(level.dimension(), region)) {
                PacketDistributor.sendToPlayer(player, WiresPayload.added(wire));
            }
        }
    }

    /** Wires were removed: tell the players whose view covers them. */
    public static void removed(ServerLevel level, Collection<OverheadWires.Wire> wires) {
        for (ServerPlayer player : level.players()) {
            View view = VIEWS.get(player.getUUID());
            if (view == null) {
                continue;
            }
            List<OverheadWires.Wire> theirs = wires.stream()
                    .filter(w -> view.covers(level.dimension(), OverheadWires.region(w))).toList();
            if (!theirs.isEmpty()) {
                PacketDistributor.sendToPlayer(player, WiresPayload.removed(theirs));
            }
        }
    }

    // ---- players moving ---------------------------------------------------------------------

    /** Brings a player's client up to date with the regions around them (all of it if {@code reset}). */
    static void update(ServerPlayer player, boolean reset) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        View now = new View(level.dimension(), regionOf(player));
        View before = reset ? null : VIEWS.get(player.getUUID());
        if (now.equals(before)) {
            return;
        }
        VIEWS.put(player.getUUID(), now);
        OverheadWires data = OverheadWires.get(level);
        if (before == null || !before.dimension().equals(now.dimension())) {
            List<OverheadWires.Wire> all = new ArrayList<>();
            for (long region : around(now.centre())) {
                all.addAll(data.inRegion(region));
            }
            for (WiresPayload part : WiresPayload.full(all)) {
                PacketDistributor.sendToPlayer(player, part);
            }
            return;
        }
        Set<Long> had = new HashSet<>(around(before.centre()));
        Set<Long> has = new HashSet<>(around(now.centre()));
        List<OverheadWires.Wire> added = new ArrayList<>();
        List<OverheadWires.Wire> removed = new ArrayList<>();
        for (long region : has) {
            if (!had.contains(region)) {
                added.addAll(data.inRegion(region));
            }
        }
        for (long region : had) {
            if (!has.contains(region)) {
                removed.addAll(data.inRegion(region));
            }
        }
        for (WiresPayload part : WiresPayload.delta(added, removed)) {
            PacketDistributor.sendToPlayer(player, part);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            update(player, false);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            update(player, true);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            update(player, true);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            update(player, true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWS.remove(event.getEntity().getUUID());
        ReadingPayloads.forget(event.getEntity().getUUID());
    }

}
