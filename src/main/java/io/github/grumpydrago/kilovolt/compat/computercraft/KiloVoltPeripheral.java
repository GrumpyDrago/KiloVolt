package io.github.grumpydrago.kilovolt.compat.computercraft;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import io.github.grumpydrago.kilovolt.api.Scada;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A KiloVolt block as a CC: Tweaked peripheral: a thin shell over {@link Scada}. Every method runs on the
 * server thread. Commands return {@code true}, or {@code false} and the reason.
 *
 * <pre>
 * local m = peripheral.find("grid_monitor")
 * print(m.getFrequency())                  -- 49.97
 * local cb = peripheral.wrap("left")       -- a breaker
 * local ok, why = cb.close()
 * </pre>
 */
public class KiloVoltPeripheral implements IPeripheral {
    protected final BlockEntity be;
    private final Scada.PointType type;

    protected KiloVoltPeripheral(BlockEntity be, Scada.PointType type) {
        this.be = be;
        this.type = type;
    }

    public static KiloVoltPeripheral of(BlockEntity be, Scada.PointType type) {
        return switch (type) {
            case SWITCHGEAR -> new Switchgear(be);
            case POWER_PLANT -> new Plant(be);
            case GRID_MONITOR -> new Monitor(be);
            default -> new KiloVoltPeripheral(be, type);
        };
    }

    @Override
    public String getType() {
        return type == Scada.PointType.NODE ? "kilovolt_node" : type.id();
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return Set.of("kilovolt");
    }

    @Override
    public Object getTarget() {
        return be;
    }

    @Override
    public boolean equals(@Nullable IPeripheral other) {
        return other instanceof KiloVoltPeripheral p && p.be == be;
    }

    protected ServerLevel level() throws LuaException {
        if (be.isRemoved() || !(be.getLevel() instanceof ServerLevel level)) {
            throw new LuaException("block is gone");
        }
        return level;
    }

    protected static Object[] result(Scada.Result r) {
        return r.ok() ? new Object[] {true} : new Object[] {false, r.reason()};
    }

    /** Everything about this block: its state, its electrical reading and its island. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> read() throws LuaException {
        Map<String, Object> m = Scada.read(level(), be.getBlockPos());
        return m == null ? Map.of() : m;
    }

    /** The island this block is on (nil when not on the grid). */
    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getIsland() throws LuaException {
        return Scada.island(level(), be.getBlockPos());
    }

    /** System frequency, Hz (0 when dead). */
    @LuaFunction(mainThread = true)
    public final double getFrequency() throws LuaException {
        Map<String, Object> island = getIsland();
        return island == null ? 0 : (double) island.get("frequencyHz");
    }

    /** Breakers, fuses, isolators, RCDs, contactors, meters and frequency relays. */
    public static final class Switchgear extends KiloVoltPeripheral {
        Switchgear(BlockEntity be) {
            super(be, Scada.PointType.SWITCHGEAR);
        }

        @LuaFunction(mainThread = true)
        public Object[] open() throws LuaException {
            return result(Scada.setClosed(level(), be.getBlockPos(), false));
        }

        @LuaFunction(mainThread = true)
        public Object[] close() throws LuaException {
            return result(Scada.setClosed(level(), be.getBlockPos(), true));
        }

        @LuaFunction(mainThread = true)
        public boolean isClosed() throws LuaException {
            return Boolean.TRUE.equals(read().get("closed"));
        }

        /** Frequency relays: the under-frequency setting, Hz. */
        @LuaFunction(mainThread = true)
        public Object[] setSetpoint(double hz) throws LuaException {
            return result(Scada.setSetpoint(level(), be.getBlockPos(), hz));
        }

        @LuaFunction
        public List<Double> getSetpoints() {
            return Scada.settings();
        }
    }

    /** Power station controllers. */
    public static final class Plant extends KiloVoltPeripheral {
        Plant(BlockEntity be) {
            super(be, Scada.PointType.POWER_PLANT);
        }

        @LuaFunction(mainThread = true)
        public Object[] resetTrip() throws LuaException {
            return result(Scada.resetPlant(level(), be.getBlockPos()));
        }
    }

    /** Grid monitors. */
    public static final class Monitor extends KiloVoltPeripheral {
        Monitor(BlockEntity be) {
            super(be, Scada.PointType.GRID_MONITOR);
        }

        /** frequency, load, reserve or alarm. */
        @LuaFunction(mainThread = true)
        public Object[] setMode(String mode) throws LuaException {
            return result(Scada.setMonitorMode(level(), be.getBlockPos(), mode));
        }
    }
}
