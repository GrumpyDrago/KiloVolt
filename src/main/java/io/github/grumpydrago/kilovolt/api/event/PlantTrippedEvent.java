package io.github.grumpydrago.kilovolt.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** A power station's frequency protection took it off the grid. Posted after the trip. */
public final class PlantTrippedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos controller;
    private final double hz;

    public PlantTrippedEvent(ServerLevel level, BlockPos controller, double hz) {
        this.level = level;
        this.controller = controller.immutable();
        this.hz = hz;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The plant's controller block. */
    public BlockPos getPos() {
        return controller;
    }

    /** The island frequency when it tripped, Hz. */
    public double getFrequency() {
        return hz;
    }
}
