package io.github.grumpydrago.kilovolt.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Lightning struck near the grid and its surge is about to run along the lines. Cancel it to stop the surge,
 * or change its severity (0 sparks only, 1 protection trips, 2 also destroys transformers and electronics).
 */
public final class LightningSurgeEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private int severity;

    public LightningSurgeEvent(ServerLevel level, BlockPos pos, int severity) {
        this.level = level;
        this.pos = pos.immutable();
        this.severity = severity;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the bolt hit. */
    public BlockPos getPos() {
        return pos;
    }

    public int getSeverity() {
        return severity;
    }

    public void setSeverity(int severity) {
        this.severity = Math.max(0, Math.min(2, severity));
    }
}
