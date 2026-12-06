package io.github.grumpydrago.kilovolt.api.event;

import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** An arc flash is about to happen. Cancel it and nothing happens. Posted on the NeoForge event bus. */
public final class ArcFlashEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final Vec3 position;
    private final VoltageClass voltageClass;
    private final double capacityWatts;
    private final double calories;

    public ArcFlashEvent(ServerLevel level, Vec3 position, VoltageClass voltageClass, double capacityWatts,
            double calories) {
        this.level = level;
        this.position = position;
        this.voltageClass = voltageClass;
        this.capacityWatts = capacityWatts;
        this.calories = calories;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public Vec3 getPosition() {
        return position;
    }

    public VoltageClass getVoltageClass() {
        return voltageClass;
    }

    /** What the island feeding the fault could give, W. */
    public double getCapacityWatts() {
        return capacityWatts;
    }

    /** Incident energy half a metre away, cal/cm². */
    public double getCalories() {
        return calories;
    }
}
