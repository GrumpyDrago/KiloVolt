package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Units;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Base for power-station controllers. Every {@link #CHECK_TICKS} it re-checks its structure; while formed it
 * owns one grid node at the plant's terminal (usually an 11 kV {@code Generator Terminal}) and runs the plant
 * every tick. Breaking any part takes the plant off the grid at the next check.
 */
public abstract class PlantControllerBlockEntity extends BlockEntity implements ServerTicking {
    public static final int CHECK_TICKS = 40;
    protected static final double TICK_SECONDS = 0.05;

    /** One status line: a translation key under {@code readout.kilovolt.plant.} and its arguments. */
    public record Line(String key, List<String> args) {
        public static Line of(String key, String... args) {
            return new Line(key, List.of(args));
        }

        public MutableComponent component() {
            return component(key, args);
        }

        /** Arguments that are block / item translation keys are translated. */
        public static MutableComponent component(String key, List<String> args) {
            Object[] a = new Object[args.size()];
            for (int i = 0; i < a.length; i++) {
                String arg = args.get(i);
                a[i] = arg.startsWith("block.") || arg.startsWith("item.") ? Component.translatable(arg) : arg;
            }
            return Component.translatable("readout.kilovolt.plant." + key, a);
        }
    }

    /** Result of a structure check: the terminal and the parts, or why it isn't formed. */
    public record Structure(@Nullable BlockPos terminal, @Nullable MultiblockPattern.Match match,
                            @Nullable Line problem) {
        public static Structure formed(BlockPos terminal, @Nullable MultiblockPattern.Match match) {
            return new Structure(terminal, match, null);
        }

        public static Structure broken(Line problem) {
            return new Structure(null, null, problem);
        }

        public boolean ok() {
            return problem == null;
        }
    }

    private int countdown;
    private Structure structure = Structure.broken(Line.of("checking"));
    private @Nullable NodeKey registered;
    private @Nullable ElectricalNode registeredNode;
    protected double outWatts; // + delivered, - absorbed / drawn (last tick)

    protected PlantControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected Direction facing() {
        return getBlockState().getValue(PlantControllerBlock.FACING);
    }

    /** Checks the world for the structure. */
    protected abstract Structure checkStructure(ServerLevel level);

    /** The node to put at the terminal in the plant's current role. */
    protected abstract ElectricalNode node();

    /** Runs the plant for one tick (only while formed). The node is registered at {@code key}. */
    protected abstract void run(ServerLevel level, GridManager grid, NodeKey key);

    /** Plant-specific readout lines. */
    protected abstract void describe(List<Line> lines);

    public abstract double ratedWatts();

    /** What the plant could deliver now (for the readout). */
    public abstract double availableWatts();

    public String nameKey() {
        return getBlockState().getBlock().getDescriptionId();
    }

    public Structure structure() {
        return structure;
    }

    public boolean isFormed() {
        return structure.ok();
    }

    public double outputWatts() {
        return outWatts;
    }

    /** Re-checks the structure at the next tick. */
    public void recheck() {
        countdown = 0;
        if (level instanceof ServerLevel server) {
            check(server);
        }
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (--countdown <= 0) {
            check(level);
        }
        if (structure.ok() && registered != null) {
            GridManager grid = GridManager.get(level);
            run(level, grid, registered);
            refreshNode(grid);
        } else {
            outWatts = 0;
        }
    }

    private void check(ServerLevel level) {
        countdown = CHECK_TICKS;
        Structure next = checkStructure(level);
        boolean wasFormed = structure.ok();
        structure = next;
        GridManager grid = GridManager.get(level);
        NodeKey key = next.ok() ? NodeKey.block(Objects.requireNonNull(next.terminal())) : null;
        if (!Objects.equals(key, registered)) {
            leave(grid);
            if (key != null) {
                registeredNode = node();
                grid.register(key, registeredNode);
                registered = key;
            }
        }
        if (wasFormed != next.ok()) {
            onFormedChanged(level, next.ok());
            BlockState state = getBlockState();
            if (state.getValue(PlantControllerBlock.FORMED) != next.ok()) {
                level.setBlock(worldPosition, state.setValue(PlantControllerBlock.FORMED, next.ok()),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Hook for subclasses (e.g. to reset state when a plant is broken). */
    protected void onFormedChanged(ServerLevel level, boolean formed) {}

    /** Re-registers the terminal when the plant's role ({@link #node()}) changes. */
    protected void refreshNode(GridManager grid) {
        ElectricalNode now = node();
        if (registered != null && !now.equals(registeredNode)) {
            registeredNode = now;
            grid.register(registered, now);
        }
    }

    private void leave(GridManager grid) {
        if (registered != null) {
            grid.unregister(registered);
            registered = null;
            registeredNode = null;
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        leaveLevel();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        leaveLevel();
    }

    private void leaveLevel() {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                leave(grid);
            }
        }
    }

    // ---- readouts ---------------------------------------------------------------------------

    public Component statusMessage() {
        MutableComponent msg = Component.translatable(nameKey()).append(": ");
        if (!structure.ok()) {
            return msg.append(Objects.requireNonNull(structure.problem()).component());
        }
        msg.append(Component.translatable("readout.kilovolt.plant.output", Units.watts(outWatts),
                Units.watts(availableWatts()), Units.watts(ratedWatts())));
        List<Line> lines = new ArrayList<>();
        describe(lines);
        for (Line line : lines) {
            msg.append("; ").append(line.component());
        }
        return msg;
    }

    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("formed", structure.ok());
        List<Line> lines = new ArrayList<>();
        if (structure.ok()) {
            t.putDouble("out", outWatts);
            t.putDouble("avail", availableWatts());
            t.putDouble("rated", ratedWatts());
            if (grid != null && registered != null) {
                t.putDouble("volts", grid.nodeVolts(registered));
                t.putBoolean("live", grid.isEnergised(registered));
            }
            describe(lines);
        } else {
            lines.add(Objects.requireNonNull(structure.problem()));
        }
        ListTag list = new ListTag();
        for (Line line : lines) {
            CompoundTag l = new CompoundTag();
            l.putString("k", line.key());
            ListTag args = new ListTag();
            line.args().forEach(a -> args.add(StringTag.valueOf(a)));
            l.put("a", args);
            list.add(l);
        }
        t.put("lines", list);
        return t;
    }

    /** "Missing <block> at x y z". */
    protected static Line missing(MultiblockPattern.Mismatch m) {
        return Line.of("missing", m.expected().description(),
                m.pos().getX() + " " + m.pos().getY() + " " + m.pos().getZ());
    }
}
