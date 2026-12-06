package io.github.grumpydrago.kilovolt.api;

import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBank;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Supervisory control and data acquisition: what a computer or a script can read from, and do to, a KiloVolt
 * block. Every reading is a plain map of strings, numbers and booleans (SI units: V, A, W, Wh, Hz), so it
 * passes unchanged to Lua (CC: Tweaked) and JavaScript (KubeJS). Server thread only.
 *
 * <p>Remote operation follows what the real equipment allows: circuit breakers and frequency relays are
 * motorised and can be switched remotely; isolators, fuses and RCDs are hand-operated; contactors follow
 * redstone. A locked-out device can't be closed, and a breaker won't close two live islands out of sync.
 */
public final class Scada {
    private Scada() {}

    /** What kind of SCADA point a block is. */
    public enum PointType {
        GRID_MONITOR, SWITCHGEAR, POWER_PLANT, BATTERY, NODE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The outcome of a command: ok, or why not. */
    public record Result(boolean ok, @Nullable String reason) {
        public static final Result OK = new Result(true, null);

        public static Result fail(String reason) {
            return new Result(false, reason);
        }
    }

    public static @Nullable PointType type(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof GridMonitorBlockEntity) {
            return PointType.GRID_MONITOR;
        }
        if (be instanceof InlineDeviceBlockEntity) {
            return PointType.SWITCHGEAR;
        }
        if (be instanceof PlantControllerBlockEntity) {
            return PointType.POWER_PLANT;
        }
        if (be instanceof BatteryBlockEntity) {
            return PointType.BATTERY;
        }
        return Readings.at(level, pos) != null ? PointType.NODE : null;
    }

    /** Everything about the block at {@code pos}: its own state, its electrical reading and its island. */
    public static @Nullable Map<String, Object> read(ServerLevel level, BlockPos pos) {
        PointType type = type(level, pos);
        if (type == null) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("point", type.id());
        out.put("block", BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
        switch (type) {
            case GRID_MONITOR -> {
                GridMonitorBlockEntity monitor = (GridMonitorBlockEntity) be;
                out.put("mode", monitor.mode().key());
                out.put("signal", monitor.signal());
            }
            case SWITCHGEAR -> switchgear((InlineDeviceBlockEntity) be, out);
            case POWER_PLANT -> plant((PlantControllerBlockEntity) be, out);
            case BATTERY -> {
                BatteryBank bank = BatteryBank.scan(level, pos);
                out.put("chemistry", ((BatteryBlockEntity) be).battery().chemistry().id());
                out.put("modules", bank.size());
                out.put("energyWh", bank.energyWh());
                out.put("capacityWh", bank.capacityWh());
                out.put("soc", bank.soc());
                out.put("maxChargeWatts", bank.maxChargeWatts());
                out.put("maxDischargeWatts", bank.maxDischargeWatts());
            }
            case NODE -> { }
        }
        Reading r = Readings.at(level, pos);
        if (r != null && r.onGrid()) {
            out.put("reading", reading(r));
        }
        Map<String, Object> island = island(level, pos);
        if (island != null) {
            out.put("island", island);
        }
        return out;
    }

    /** One block's electrical reading. */
    public static Map<String, Object> reading(Reading r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", r.kind().name().toLowerCase(Locale.ROOT));
        m.put("energised", r.energised());
        m.put("volts", r.volts());
        m.put("nominalVolts", r.nominalVolts());
        m.put("amps", r.amps());
        m.put("ratedAmps", r.ratedAmps());
        m.put("load", r.loadFraction());
        m.put("thermal", r.stage().name().toLowerCase(Locale.ROOT));
        m.put("demandWatts", r.demandWatts());
        m.put("servedWatts", r.servedWatts());
        m.put("outputWatts", r.outputWatts());
        if (r.fePerTick() != 0) {
            m.put("fePerTick", r.fePerTick());
        }
        return m;
    }

    /** The electrical island the block is on, or null if it isn't on the grid. */
    public static @Nullable Map<String, Object> island(ServerLevel level, BlockPos pos) {
        IslandSummary s;
        if (level.getBlockEntity(pos) instanceof GridMonitorBlockEntity monitor) {
            s = monitor.island();
        } else {
            NodeKey key = key(level, pos);
            GridManager grid = GridManager.getIfPresent(level);
            s = key == null || grid == null ? null : grid.island(key);
        }
        return s == null ? null : island(s);
    }

    public static Map<String, Object> island(IslandSummary s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("energised", s.energised());
        m.put("frequencyHz", s.frequencyHz());
        m.put("nodes", s.nodeCount());
        m.put("demandWatts", s.demandWatts());
        m.put("servedWatts", s.servedWatts());
        m.put("generationWatts", s.generationWatts());
        m.put("lossWatts", s.lossesWatts());
        m.put("capacityWatts", s.capacityWatts());
        m.put("reserveWatts", s.reserveWatts());
        m.put("shortage", s.shortage());
        return m;
    }

    private static @Nullable NodeKey key(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof InlineDeviceBlockEntity device) {
            return device.lineKey();
        }
        if (be instanceof PlantControllerBlockEntity plant) {
            BlockPos terminal = plant.structure().terminal();
            return plant.isFormed() && terminal != null ? NodeKey.block(terminal) : null;
        }
        GridManager grid = GridManager.getIfPresent(level);
        if (grid == null) {
            return null;
        }
        List<NodeKey> keys = grid.keysAt(pos);
        return keys.isEmpty() ? null : keys.getFirst();
    }

    private static void switchgear(InlineDeviceBlockEntity d, Map<String, Object> out) {
        InlineDeviceBlock.Type type = d.type();
        out.put("device", type.name().toLowerCase(Locale.ROOT));
        out.put("voltageClass", d.voltageClass().name());
        out.put("closed", d.isClosed());
        out.put("amps", d.amps());
        out.put("locked", d.isLocked());
        if (d.isLocked()) {
            out.put("lockedBy", d.lockName());
        }
        out.put("remote", remote(type));
        if (type.protective) {
            out.put("ratingAmps", d.spec().amps());
            out.put("curve", d.spec().curve().name());
            out.put("tripProgress", d.tripProgress());
        }
        switch (type) {
            case BREAKER, RCD -> out.put("tripped", d.isTripped());
            case FUSE -> out.put("blown", d.isBlown());
            case FREQUENCY_RELAY -> {
                out.put("setpointHz", d.setpointHz());
                out.put("shed", d.isShed());
            }
            case METER -> {
                out.put("energyWh", d.energyJoules() / 3600);
                out.put("exportWh", d.exportJoules() / 3600);
            }
            default -> { }
        }
    }

    private static void plant(PlantControllerBlockEntity p, Map<String, Object> out) {
        out.put("formed", p.isFormed());
        out.put("tripped", p.isTripped());
        out.put("ratedWatts", p.ratedWatts());
        out.put("availableWatts", p.isFormed() ? p.availableWatts() : 0.0);
        out.put("outputWatts", p.outputWatts());
        out.put("status", p.statusMessage().getString());
    }

    private static boolean remote(InlineDeviceBlock.Type type) {
        return type == InlineDeviceBlock.Type.BREAKER || type == InlineDeviceBlock.Type.FREQUENCY_RELAY;
    }

    // ---- commands ---------------------------------------------------------------------------

    /** Opens (true) or closes (false) a breaker or frequency relay. */
    public static Result setClosed(ServerLevel level, BlockPos pos, boolean close) {
        if (!(level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity d)) {
            return Result.fail("not switchgear");
        }
        if (!remote(d.type())) {
            return Result.fail(d.type() == InlineDeviceBlock.Type.CONTACTOR ? "contactors follow redstone"
                    : "hand-operated only");
        }
        if (!close) {
            d.remoteSwitch(false);
            return Result.OK;
        }
        if (d.isLocked()) {
            return Result.fail("locked out by " + d.lockName());
        }
        if (d.type() == InlineDeviceBlock.Type.BREAKER) {
            Component blocker = d.syncBlocker();
            if (blocker != null) {
                return Result.fail(blocker.getString());
            }
        }
        d.remoteSwitch(true);
        return Result.OK;
    }

    /** Sets a frequency relay's under-frequency setting (one of {@link InlineDeviceBlockEntity#UFLS_SETTINGS}). */
    public static Result setSetpoint(ServerLevel level, BlockPos pos, double hz) {
        if (!(level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity d)
                || d.type() != InlineDeviceBlock.Type.FREQUENCY_RELAY) {
            return Result.fail("not a frequency relay");
        }
        for (double s : InlineDeviceBlockEntity.UFLS_SETTINGS) {
            if (Math.abs(s - hz) < 1e-6) {
                d.setSetpointHz(s);
                return Result.OK;
            }
        }
        return Result.fail("setting must be one of " + settings());
    }

    public static List<Double> settings() {
        List<Double> out = new ArrayList<>();
        for (double s : InlineDeviceBlockEntity.UFLS_SETTINGS) {
            out.add(s);
        }
        return out;
    }

    /** Resets a power station's frequency protection after a trip. */
    public static Result resetPlant(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof PlantControllerBlockEntity p)) {
            return Result.fail("not a power plant controller");
        }
        if (!p.isTripped()) {
            return Result.fail("not tripped");
        }
        p.resetTrip();
        return p.isTripped() ? Result.fail(p.statusMessage().getString()) : Result.OK;
    }

    /** Sets what a grid monitor's comparator output shows: frequency, load, reserve or alarm. */
    public static Result setMonitorMode(ServerLevel level, BlockPos pos, String mode) {
        if (!(level.getBlockEntity(pos) instanceof GridMonitorBlockEntity monitor)) {
            return Result.fail("not a grid monitor");
        }
        for (GridMonitorBlockEntity.Mode m : GridMonitorBlockEntity.Mode.values()) {
            if (m.key().equalsIgnoreCase(mode)) {
                monitor.setMode(m);
                return Result.OK;
            }
        }
        return Result.fail("mode must be frequency, load, reserve or alarm");
    }
}
