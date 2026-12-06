package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryChemistry;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryState;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Line-interactive UPS: line node (back) and load node (front) joined by a transfer switch. Online, the
 * load node also charges the internal battery. When the line goes dead the switch opens (no back-feeding the
 * grid) and the load node becomes a battery-backed grid-forming source; when the line has been back for 2 s
 * it transfers back.
 */
public class UpsBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    static final int LINE_SLOT = 10;
    static final int LOAD_SLOT = 11;
    public static final double RATED_WATTS = 1_000;
    public static final double BATTERY_WH = 1_200;
    static final double EFFICIENCY = 0.95;
    static final double TICK_SECONDS = 0.05;
    static final int RETRANSFER_TICKS = 40;

    public enum Mode {
        ONLINE, BATTERY, OFF;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final BatteryState battery = new BatteryState(BatteryChemistry.LEAD_ACID, BATTERY_WH);
    private Mode mode = Mode.ONLINE;
    private long switchId = -1;
    private int lineHealthy;
    private double loadWatts;

    public UpsBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.UPS.get(), pos, state);
        battery.set(BATTERY_WH, 1);
    }

    public NodeKey lineKey() {
        return NodeKey.slot(worldPosition, LINE_SLOT);
    }

    public NodeKey loadKey() {
        return NodeKey.slot(worldPosition, LOAD_SLOT);
    }

    private Direction facing() {
        return getBlockState().getValue(BackupDeviceBlock.FACING);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.terminal(0); // unused: two nodes
    }

    private ElectricalNode loadNode() {
        int faces = ElectricalNode.face(facing());
        return switch (mode) {
            case ONLINE -> ElectricalNode.storage(faces, null, RATED_WATTS, true);
            case BATTERY -> ElectricalNode.storage(faces, SourceKind.GRID_FORMING, RATED_WATTS, false);
            case OFF -> ElectricalNode.storage(faces, null, RATED_WATTS, false);
        };
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    @Override
    protected void joinGrid(GridManager grid) {
        grid.register(lineKey(), ElectricalNode.terminal(ElectricalNode.face(facing().getOpposite())));
        grid.register(loadKey(), loadNode());
        switchId = grid.addSwitch(lineKey(), loadKey(), mode == Mode.ONLINE);
    }

    @Override
    protected void leaveGrid(GridManager grid) {
        grid.unregister(lineKey());
        grid.unregister(loadKey());
        switchId = -1;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        // settle last tick's energy
        if (mode == Mode.BATTERY) {
            loadWatts = grid.sourceWatts(loadKey());
            battery.discharge(loadWatts / EFFICIENCY, TICK_SECONDS);
        } else if (mode == Mode.ONLINE) {
            double charging = grid.servedWatts(loadKey());
            battery.charge(charging * EFFICIENCY, TICK_SECONDS);
            // What comes through the switch feeds both the load and our own charger: report only the load.
            loadWatts = Math.max(0, Math.abs(grid.branchAmps(switchId)) * grid.nodeVolts(loadKey()) - charging);
        } else {
            loadWatts = 0;
        }
        if (level.getGameTime() % 20 == 0) {
            setChanged();
        }

        boolean lineLive = grid.hasGridSupply(lineKey(), true);
        lineHealthy = lineLive ? lineHealthy + 1 : 0;
        switch (mode) {
            case ONLINE -> {
                if (!lineLive && grid.isSolved(lineKey())) {
                    setMode(level, grid, battery.maxDischargeWatts() > 0 ? Mode.BATTERY : Mode.OFF);
                }
            }
            case BATTERY -> {
                if (lineHealthy >= RETRANSFER_TICKS) {
                    setMode(level, grid, Mode.ONLINE);
                } else if (battery.maxDischargeWatts() <= 0) {
                    setMode(level, grid, Mode.OFF);
                }
            }
            case OFF -> {
                if (lineHealthy >= RETRANSFER_TICKS) {
                    setMode(level, grid, Mode.ONLINE);
                }
            }
        }
        if (mode == Mode.BATTERY) {
            grid.setAvailable(loadKey(), Math.min(RATED_WATTS, battery.maxDischargeWatts() * EFFICIENCY));
        } else if (mode == Mode.ONLINE) {
            grid.setDemand(loadKey(), battery.maxChargeWatts() / EFFICIENCY);
        }
    }

    private void setMode(ServerLevel level, GridManager grid, Mode next) {
        mode = next;
        grid.register(loadKey(), loadNode()); // drops the old switch: add it again
        switchId = grid.addSwitch(lineKey(), loadKey(), next == Mode.ONLINE);
        boolean backup = next != Mode.ONLINE;
        BlockState state = getBlockState();
        if (state.getValue(BackupDeviceBlock.BACKUP) != backup) {
            level.setBlock(worldPosition, state.setValue(BackupDeviceBlock.BACKUP, backup), Block.UPDATE_CLIENTS);
        }
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6f,
                next == Mode.ONLINE ? 1.4f : 0.7f);
        setChanged();
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(battery.soc());
    }

    public Mode mode() {
        return mode;
    }

    public BatteryState battery() {
        return battery;
    }

    public Component statusMessage() {
        return Component.translatable("message.kilovolt.ups.status",
                Component.translatable("readout.kilovolt.ups." + mode.key()), Units.percent(battery.soc()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("mode", mode.name());
        tag.putDouble("energy", battery.energyWh());
        tag.putDouble("health", battery.health());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            mode = Mode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.ONLINE;
        }
        if (tag.contains("energy")) {
            battery.set(tag.getDouble("energy"), tag.getDouble("health"));
        }
    }

    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putString("mode", mode.key());
        t.putDouble("energy", battery.energyWh());
        t.putDouble("cap", battery.capacityWh());
        t.putDouble("load", loadWatts);
        return t;
    }
}
