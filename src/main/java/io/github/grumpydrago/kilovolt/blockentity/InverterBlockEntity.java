package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Battery inverter. One AC grid node (front face) whose role changes with the {@link Mode}: a charging load,
 * a battery-backed grid-forming source, a grid-following source, or nothing. Energy moves between the grid
 * and the battery rack every tick from the last solve's actual flows. While forming, surplus from solar or
 * wind on the island flows back in and charges the rack (AC coupling) instead of being curtailed.
 */
public class InverterBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    static final double TICK_SECONDS = 0.05;
    /** Minimum ticks between mode changes, so a flickering supply can't make it flap. */
    static final int MODE_HOLD_TICKS = 10;
    static final int RESCAN_TICKS = 20;

    public enum Mode {
        /** No batteries, empty, or (grid-tie) no grid to follow. */
        OFF,
        /** Grid up: charging the batteries. */
        CHARGING,
        /** No other supply: forming the grid from the batteries. */
        FORMING,
        /** Grid-tie: exporting battery power into the grid. */
        EXPORTING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Mode mode = Mode.OFF;
    private BatteryBank bank = BatteryBank.EMPTY;
    private int modeAge;
    private int rescan;
    private double acWatts; // + delivering, - charging (last tick)

    public InverterBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.INVERTER.get(), pos, state);
    }

    public InverterBlock.Kind kind() {
        return getBlockState().getBlock() instanceof InverterBlock b ? b.kind() : InverterBlock.Kind.HYBRID;
    }

    public NodeKey key() {
        return NodeKey.block(worldPosition);
    }

    private Direction front() {
        return getBlockState().getValue(InverterBlock.FACING);
    }

    @Override
    protected ElectricalNode describe() {
        double rated = kind().ratedWatts;
        int faces = ElectricalNode.face(front());
        return switch (mode) {
            case CHARGING -> ElectricalNode.storage(faces, null, rated, true);
            case FORMING -> ElectricalNode.storage(faces, SourceKind.GRID_FORMING, rated, false);
            case EXPORTING -> ElectricalNode.storage(faces, SourceKind.GRID_FOLLOWING, rated, false);
            case OFF -> ElectricalNode.storage(faces, null, rated, false);
        };
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    // ---- behaviour --------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        if (--rescan <= 0) {
            rescan = RESCAN_TICKS;
            bank = BatteryBank.scan(level, worldPosition.relative(front().getOpposite()));
        }
        bank.claim(worldPosition, level.getGameTime());
        GridManager grid = GridManager.get(level);
        settle(grid);
        modeAge++;
        Mode next = decide(level, grid);
        if (next != mode && modeAge >= MODE_HOLD_TICKS) {
            setMode(level, grid, next);
        }
        drive(grid);
    }

    /** Moves last tick's AC energy into or out of the batteries. */
    private void settle(GridManager grid) {
        switch (mode) {
            case FORMING, EXPORTING -> {
                double out = grid.sourceWatts(key());
                if (out >= 0) {
                    bank.discharge(out / InverterBlock.EFFICIENCY, TICK_SECONDS);
                } else {
                    bank.charge(-out * InverterBlock.EFFICIENCY, TICK_SECONDS); // soaking up surplus renewables
                }
                acWatts = out;
            }
            case CHARGING -> {
                double in = grid.servedWatts(key());
                bank.charge(in * InverterBlock.EFFICIENCY, TICK_SECONDS);
                acWatts = -in;
            }
            default -> acWatts = 0;
        }
    }

    private Mode decide(ServerLevel level, GridManager grid) {
        boolean hasBattery = bank.size() > 0;
        if (kind() == InverterBlock.Kind.HYBRID) {
            if (grid.hasGridSupply(key(), true)) {
                return hasBattery ? Mode.CHARGING : Mode.OFF;
            }
            boolean charged = mode == Mode.FORMING ? bank.maxDischargeWatts() > 0 : bank.energyWh() > 1.0;
            return hasBattery && charged ? Mode.FORMING : Mode.OFF;
        }
        if (!hasBattery || !grid.hasGridSupply(key(), false)) {
            return Mode.OFF; // anti-islanding: never energise a dead grid
        }
        return level.hasNeighborSignal(worldPosition) ? Mode.CHARGING : Mode.EXPORTING;
    }

    /** Tells the solver what this tick's battery allows. */
    private void drive(GridManager grid) {
        double rated = kind().ratedWatts;
        switch (mode) {
            case FORMING, EXPORTING -> {
                grid.setAvailable(key(), Math.min(rated, bank.maxDischargeWatts() * InverterBlock.EFFICIENCY));
                if (mode == Mode.FORMING) {
                    grid.setSink(key(), Math.min(rated, bank.maxChargeWatts() / InverterBlock.EFFICIENCY));
                }
            }
            case CHARGING -> grid.setDemand(key(), Math.min(rated, bank.maxChargeWatts() / InverterBlock.EFFICIENCY));
            default -> { }
        }
    }

    private void setMode(ServerLevel level, GridManager grid, Mode next) {
        mode = next;
        modeAge = 0;
        if (grid.isRegistered(worldPosition)) {
            grid.register(worldPosition, described()); // replaces the node: new role (keeps the phase choice)
        }
        boolean active = next == Mode.FORMING || next == Mode.EXPORTING;
        BlockState state = getBlockState();
        if (state.getValue(InverterBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(InverterBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        setChanged();
    }

    public Mode mode() {
        return mode;
    }

    public BatteryBank bank() {
        return bank;
    }

    /** AC power last tick: positive delivered to the grid, negative taken to charge. */
    public double acWatts() {
        return acWatts;
    }

    public Component statusMessage() {
        return Component.translatable("message.kilovolt.inverter.status",
                Component.translatable("readout.kilovolt.inverter." + mode.key()),
                bank.size(), Units.percent(bank.soc()));
    }

    // ---- persistence ------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("mode", mode.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            mode = Mode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.OFF;
        }
    }

    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putString("mode", mode.key());
        t.putDouble("ac", acWatts);
        t.putInt("modules", bank.size());
        t.putDouble("energy", bank.energyWh());
        t.putDouble("cap", bank.capacityWh());
        if (grid != null) {
            t.putDouble("volts", grid.nodeVolts(key()));
        }
        return t;
    }
}
