package io.github.grumpydrago.kilovolt.compat.kubejs;

import dev.latvian.mods.kubejs.entity.KubeLivingEntityEvent;
import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventResult;
import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
import io.github.grumpydrago.kilovolt.api.event.ArcFlashEvent;
import io.github.grumpydrago.kilovolt.api.event.ElectricShockEvent;
import io.github.grumpydrago.kilovolt.api.event.LightningSurgeEvent;
import io.github.grumpydrago.kilovolt.api.event.PlantTrippedEvent;
import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The {@code KiloVoltEvents} group: KubeJS views of KiloVolt's NeoForge events. */
public final class KiloVoltKubeEvents {
    private KiloVoltKubeEvents() {}

    public static final EventGroup GROUP = EventGroup.of("KiloVoltEvents");
    public static final EventHandler PROTECTION_OPERATED = GROUP.server("protectionOperated",
            () -> Protection.class);
    public static final EventHandler PLANT_TRIPPED = GROUP.server("plantTripped", () -> PlantTrip.class);
    public static final EventHandler ELECTRIC_SHOCK = GROUP.server("electricShock", () -> Shock.class).hasResult();
    public static final EventHandler ARC_FLASH = GROUP.server("arcFlash", () -> Arc.class).hasResult();
    public static final EventHandler LIGHTNING_SURGE = GROUP.server("lightningSurge", () -> Surge.class)
            .hasResult();

    /** Forwards KiloVolt's NeoForge events to scripts. Called once, at mod construction, if KubeJS is loaded. */
    public static void listen() {
        NeoForge.EVENT_BUS.addListener((ProtectionOperatedEvent e) -> {
            if (PROTECTION_OPERATED.hasListeners()) {
                PROTECTION_OPERATED.post(ScriptType.SERVER, new Protection(e));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlantTrippedEvent e) -> {
            if (PLANT_TRIPPED.hasListeners()) {
                PLANT_TRIPPED.post(ScriptType.SERVER, new PlantTrip(e));
            }
        });
        NeoForge.EVENT_BUS.addListener((ElectricShockEvent e) -> cancellable(ELECTRIC_SHOCK, new Shock(e), e));
        NeoForge.EVENT_BUS.addListener((ArcFlashEvent e) -> cancellable(ARC_FLASH, new Arc(e), e));
        NeoForge.EVENT_BUS.addListener((LightningSurgeEvent e) -> cancellable(LIGHTNING_SURGE, new Surge(e), e));
    }

    private static void cancellable(EventHandler handler, dev.latvian.mods.kubejs.event.KubeEvent kube,
            ICancellableEvent event) {
        if (!event.isCanceled() && handler.hasListeners()) {
            EventResult result = handler.post(ScriptType.SERVER, kube);
            result.applyCancel(event);
        }
    }

    public record Protection(ProtectionOperatedEvent event) implements KubeLevelEvent {
        @Override
        public Level getLevel() {
            return event.getLevel();
        }

        public BlockPos getPos() {
            return event.getPos();
        }

        /** breaker, fuse, rcd or frequency_relay. */
        public String getDevice() {
            return event.getDevice();
        }

        /** overcurrent, earth_fault, under_frequency or surge. */
        public String getCause() {
            return event.getCause().id();
        }

        public double getAmps() {
            return event.getAmps();
        }
    }

    public record PlantTrip(PlantTrippedEvent event) implements KubeLevelEvent {
        @Override
        public Level getLevel() {
            return event.getLevel();
        }

        public BlockPos getPos() {
            return event.getPos();
        }

        public double getFrequency() {
            return event.getFrequency();
        }
    }

    /** Cancel to prevent the shock; or change its damage. */
    public record Shock(ElectricShockEvent event) implements KubeLivingEntityEvent {
        @Override
        public LivingEntity getEntity() {
            return event.getEntity();
        }

        public double getVolts() {
            return event.getVolts();
        }

        public boolean isRcdTripped() {
            return event.isRcdTripped();
        }

        public float getDamage() {
            return event.getDamage();
        }

        public void setDamage(float damage) {
            event.setDamage(damage);
        }
    }

    /** Cancel to prevent the arc flash. */
    public record Arc(ArcFlashEvent event) implements KubeLevelEvent {
        @Override
        public Level getLevel() {
            return event.getLevel();
        }

        public Vec3 getPosition() {
            return event.getPosition();
        }

        public String getVoltageClass() {
            return event.getVoltageClass().name();
        }

        public double getCalories() {
            return event.getCalories();
        }
    }

    /** Cancel to stop the surge; or change its severity (0–2). */
    public record Surge(LightningSurgeEvent event) implements KubeLevelEvent {
        @Override
        public Level getLevel() {
            return event.getLevel();
        }

        public BlockPos getPos() {
            return event.getPos();
        }

        public int getSeverity() {
            return event.getSeverity();
        }

        public void setSeverity(int severity) {
            event.setSeverity(severity);
        }
    }
}
