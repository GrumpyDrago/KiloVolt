package io.github.grumpydrago.kilovolt.api.event;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A protective device opened by itself: a breaker or fuse on overcurrent, an RCD on earth leakage, a frequency
 * relay shedding load, or any of them flashing over in a lightning surge. Posted on the NeoForge event bus
 * after the device has opened. Not posted for a person or a computer switching it.
 */
public final class ProtectionOperatedEvent extends Event {
    public enum Cause {
        OVERCURRENT, EARTH_FAULT, UNDER_FREQUENCY, SURGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final ServerLevel level;
    private final BlockPos pos;
    private final String device;
    private final Cause cause;
    private final double amps;

    public ProtectionOperatedEvent(ServerLevel level, BlockPos pos, String device, Cause cause, double amps) {
        this.level = level;
        this.pos = pos.immutable();
        this.device = device;
        this.cause = cause;
        this.amps = amps;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    /** breaker, fuse, rcd, frequency_relay, or board_way (an MCB in a distribution board). */
    public String getDevice() {
        return device;
    }

    public Cause getCause() {
        return cause;
    }

    /** Current through the device just before it opened, A. */
    public double getAmps() {
        return amps;
    }
}
