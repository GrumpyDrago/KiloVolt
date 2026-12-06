package io.github.grumpydrago.kilovolt.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A creature is about to take an electric shock (gloves didn't stop it). Cancel it to prevent the damage, or
 * change the damage. Posted on the NeoForge event bus.
 */
public final class ElectricShockEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final LivingEntity entity;
    private final double volts;
    private final boolean rcdTripped;
    private float damage;

    public ElectricShockEvent(ServerLevel level, LivingEntity entity, double volts, boolean rcdTripped, float damage) {
        this.level = level;
        this.entity = entity;
        this.volts = volts;
        this.rcdTripped = rcdTripped;
        this.damage = damage;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    /** Touch voltage, V. */
    public double getVolts() {
        return volts;
    }

    /** Whether an RCD cut the shock short. */
    public boolean isRcdTripped() {
        return rcdTripped;
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0, damage);
    }
}
