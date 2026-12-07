package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.grid.GridEngine;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Grid monitor: samples the island of the first electrical block touching it, a few times a second, and
 * drives a comparator signal from it.
 */
public class GridMonitorBlockEntity extends BlockEntity implements ServerTicking {
    private static final int SAMPLE_TICKS = 2;

    public enum Mode {
        /** 48 Hz → 0 ... 50 Hz → 8 ... 52 Hz → 15. */
        FREQUENCY,
        /** Generation as a share of what the island could give. */
        LOAD,
        /** Spare capacity as a share of what the island could give. */
        RESERVE,
        /** 15 when the island is dead, short of supply or more than 0.5 Hz off nominal. */
        ALARM;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Mode mode = Mode.FREQUENCY;
    private int signal;
    private @Nullable IslandSummary island;
    private boolean watching; // touching something on the grid

    public GridMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.GRID_MONITOR.get(), pos, state);
    }

    public Mode mode() {
        return mode;
    }

    public void cycleMode() {
        setMode(Mode.values()[(mode.ordinal() + 1) % Mode.values().length]);
    }

    public void setMode(Mode mode) {
        this.mode = mode;
        setChanged();
        if (level instanceof ServerLevel server) {
            sample(server);
        }
    }

    public int signal() {
        return signal;
    }

    public @Nullable IslandSummary island() {
        return island;
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (level.getGameTime() % SAMPLE_TICKS == 0) {
            sample(level);
        }
    }

    private void sample(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        IslandSummary found = null;
        boolean any = false;
        for (Direction d : Direction.values()) {
            for (NodeKey key : grid.keysAt(worldPosition.relative(d))) {
                any = true;
                IslandSummary s = grid.island(key);
                if (s != null && (found == null || (s.energised() && !found.energised()))) {
                    found = s;
                }
            }
        }
        island = found;
        watching = any;
        if (found != null && found.generationWatts() >= 1e6 && level.getGameTime() % 100 == 0) {
            io.github.grumpydrago.kilovolt.progression.Milestone.MEGAWATT.awardNear(level, worldPosition);
        }
        int next = signalFor(mode, found);
        if (next != signal) {
            signal = next;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        boolean live = found != null && found.energised();
        BlockState state = getBlockState();
        if (state.getValue(GridMonitorBlock.ACTIVE) != live) {
            level.setBlock(worldPosition, state.setValue(GridMonitorBlock.ACTIVE, live), Block.UPDATE_CLIENTS);
        }
    }

    /** Comparator strength for a mode (pure, for tests). */
    public static int signalFor(Mode mode, @Nullable IslandSummary s) {
        boolean live = s != null && s.energised();
        return switch (mode) {
            case FREQUENCY -> live ? clamp((s.frequencyHz() - (GridEngine.NOMINAL_HZ - 2)) / 4 * 15) : 0;
            case LOAD -> live && s.capacityWatts() > 0 ? clamp(s.generationWatts() / s.capacityWatts() * 15) : 0;
            case RESERVE -> live && s.capacityWatts() > 0 ? clamp(s.reserveWatts() / s.capacityWatts() * 15) : 0;
            case ALARM -> !live || s.shortage() || Math.abs(s.frequencyHz() - GridEngine.NOMINAL_HZ) > 0.5 ? 15 : 0;
        };
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(15, Math.round(v)));
    }

    // ---- readouts ---------------------------------------------------------------------------

    public List<Component> statusMessages() {
        return Readings.lines(wrap(snapshot()), false);
    }

    private static CompoundTag wrap(CompoundTag mon) {
        CompoundTag t = new CompoundTag();
        t.put("mon", mon);
        return t;
    }

    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("watching", watching);
        t.putString("mode", mode.key());
        t.putInt("signal", signal);
        IslandSummary s = island;
        if (s != null) {
            t.putBoolean("live", s.energised());
            t.putInt("nodes", s.nodeCount());
            t.putDouble("hz", s.energised() ? s.frequencyHz() : 0);
            t.putDouble("gen", s.generationWatts());
            t.putDouble("cap", s.capacityWatts());
            t.putDouble("reserve", s.reserveWatts());
            t.putDouble("demand", s.demandWatts());
            t.putDouble("served", s.servedWatts());
            t.putDouble("losses", s.lossesWatts());
            t.putBoolean("short", s.shortage());
            t.putDouble("vars", s.generationVars());
            t.putBoolean("qlim", s.reactiveLimited());
        }
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("mode", mode.key());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (Mode m : Mode.values()) {
            if (m.key().equals(tag.getString("mode"))) {
                mode = m;
            }
        }
    }
}
