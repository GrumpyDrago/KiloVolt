package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVolt;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Drives every {@link GridManager}: collect at tick start, submit at tick end, clean up on unload. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class GridEvents {
    private GridEvents() {}

    // ---- server-thread load: levels tick one after another on the server thread ----
    /** Grid upkeep time of the level ticking now. */
    private static long levelGridNanos;
    /** KiloVolt block entity time and count in the level ticking now (see {@link #timeMachine}). */
    private static long levelMachineNanos;
    private static int levelMachines;
    /** Everything KiloVolt did on the server thread this server tick, all dimensions. */
    private static long serverTickNanos;
    private static final TickWindow SERVER_LOAD = new TickWindow();

    /** KiloVolt's server-thread time per server tick, all dimensions together. */
    public static TickWindow serverLoad() {
        return SERVER_LOAD;
    }

    /** Called by KiloVolt block entity tickers with the time one tick took. */
    public static void timeMachine(long nanos) {
        levelMachineNanos += nanos;
        levelMachines++;
    }

    @SubscribeEvent
    public static void onLevelTickPre(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            levelMachineNanos = 0;
            levelMachines = 0;
            long t0 = System.nanoTime();
            GridManager m = GridManager.getIfPresent(level);
            if (m != null) {
                m.beginTick();
            }
            levelGridNanos = System.nanoTime() - t0;
        }
    }

    @SubscribeEvent
    public static void onLevelTickPost(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            long t0 = System.nanoTime();
            GridManager m = GridManager.getIfPresent(level);
            if (m != null) {
                io.github.grumpydrago.kilovolt.hazard.Hazards.tick(level, m);
                m.endTick();
            }
            long grid = levelGridNanos + System.nanoTime() - t0;
            if (m != null) {
                m.recordLoad(grid, levelMachineNanos, levelMachines);
            }
            serverTickNanos += grid + levelMachineNanos;
        }
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        SERVER_LOAD.add(serverTickNanos);
        serverTickNanos = 0;
    }

    /** Brings back the saved passive grid (as dormant nodes) before any chunk loads. */
    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GridTopology.Snapshot saved = GridTopology.get(level).takeLoaded();
            if (saved != null && !saved.nodes().isEmpty()) {
                GridManager.get(level).restore(saved);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GridManager.close(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GridManager.closeAll();
    }
}
