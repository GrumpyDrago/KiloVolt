package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVolt;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Drives every {@link GridManager}: collect at tick start, submit at tick end, clean up on unload. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class GridEvents {
    private GridEvents() {}

    @SubscribeEvent
    public static void onLevelTickPre(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GridManager m = GridManager.getIfPresent(level);
            if (m != null) {
                m.beginTick();
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTickPost(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GridManager m = GridManager.getIfPresent(level);
            if (m != null) {
                io.github.grumpydrago.kilovolt.hazard.Hazards.tick(level, m);
                m.endTick();
            }
        }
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
