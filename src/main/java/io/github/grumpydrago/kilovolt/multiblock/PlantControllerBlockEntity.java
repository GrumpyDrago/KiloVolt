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
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Base for power-station controllers. Every {@link #CHECK_TICKS} it re-checks its structure; while formed it
 * owns one grid node at the plant's terminal (usually an 11 kV {@code Generator Terminal}) and runs the plant
 * every tick. Breaking any part takes the plant off the grid at the next check.
 *
 * <p>Plants with frequency protection ({@link io.github.grumpydrago.kilovolt.sim.grid.SourceDynamics#frequencyTrip()})
 * trip off the grid when the frequency runs outside 47.5–52.5 Hz; they stay off until reset by right-clicking the
 * controller.
 */
public abstract class PlantControllerBlockEntity extends BlockEntity implements ServerTicking,
        io.github.grumpydrago.kilovolt.blockentity.ComparatorSource {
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
    private boolean tripped;
    /** Chunks this plant holds loaded (see {@link PlantChunkLoading}). */
    private Set<Long> forcedChunks = Set.of();
    private boolean unloaded;
    /** Structure blocks this controller has hidden (see {@link io.github.grumpydrago.kilovolt.block.PlantPart}). */
    private Set<BlockPos> hiddenParts = Set.of();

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

    private final io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.Tracker comparator = new io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.Tracker();

    @Override
    public io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return structure.ok() ? comparatorLevel() : 0;
    }

    /** Comparator signal while formed: by default how hard it runs (output / rating). */
    protected int comparatorLevel() {
        double rated = ratedWatts();
        return tripped ? 0 : io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.fraction(rated > 0 ? outputWatts() / rated : 0);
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

    /** Taken off the grid by its frequency protection, waiting for a reset. */
    public boolean isTripped() {
        return tripped;
    }

    /** Why the plant can't be reset right now (null = it can). */
    protected @Nullable Line resetBlocker(GridManager grid, NodeKey key) {
        return null;
    }

    /**
     * Resets the protection after a trip.
     *
     * @return the message for the player, or null if it was not tripped
     */
    public @Nullable Component resetTrip() {
        if (!tripped) {
            return null;
        }
        Line blocker = level instanceof ServerLevel server && registered != null
                ? resetBlocker(GridManager.get(server), registered) : null;
        if (blocker != null) {
            return Component.translatable(nameKey()).append(": ").append(blocker.component());
        }
        tripped = false;
        setChanged();
        return Component.translatable(nameKey()).append(": ")
                .append(Component.translatable("readout.kilovolt.plant.reset"));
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
            if (grid.takeTrip(registered)) {
                tripped = true;
                setChanged();
                level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.5f, 0.6f);
                level.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2,
                        worldPosition.getZ() + 0.5, 12, 0.4, 0.2, 0.4, 0.05);
                io.github.grumpydrago.kilovolt.progression.Milestone.PLANT_TRIPPED.awardNear(level, worldPosition);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                        new io.github.grumpydrago.kilovolt.api.event.PlantTrippedEvent(level, worldPosition,
                                grid.frequency(registered)));
            }
            run(level, grid, registered);
            refreshNode(grid);
            if (tripped) {
                grid.setAvailable(registered, 0); // protection holds it off
            }
        } else {
            outWatts = 0;
        }
    }

    private void check(ServerLevel level) {
        countdown = CHECK_TICKS;
        Structure next = checkStructure(level);
        boolean wasFormed = structure.ok();
        structure = next;
        Set<Long> held = PlantChunkLoading.update(level, worldPosition, forcedChunks,
                next.ok() ? PlantChunkLoading.chunksOf(worldPosition, next) : Set.of());
        if (!held.equals(forcedChunks)) {
            forcedChunks = held;
            setChanged();
        }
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
        syncParts(level, next);
        if (wasFormed != next.ok()) {
            if (next.ok()) {
                io.github.grumpydrago.kilovolt.progression.Milestone.PLANT_FORMED.awardNear(level, worldPosition);
            }
            onFormedChanged(level, next.ok());
            BlockState state = getBlockState();
            if (state.getValue(PlantControllerBlock.FORMED) != next.ok()) {
                level.setBlock(worldPosition, state.setValue(PlantControllerBlock.FORMED, next.ok()),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Hides every structure block while formed (for stations drawn as one machine) and shows them again once they
     * are no longer part of it. Applied on every check, so a part swapped out and back is hidden again.
     */
    private void syncParts(ServerLevel level, Structure next) {
        Set<BlockPos> want = new java.util.HashSet<>();
        if (next.ok() && next.match() != null
                && getBlockState().getBlock() instanceof PlantControllerBlock block && block.drawsWholeMachine()) {
            next.match().parts().values().forEach(want::addAll);
        }
        for (BlockPos pos : hiddenParts) {
            if (!want.contains(pos)) {
                io.github.grumpydrago.kilovolt.block.PlantPart.setFormed(level, pos, false);
            }
        }
        for (BlockPos pos : want) {
            io.github.grumpydrago.kilovolt.block.PlantPart.setFormed(level, pos, true);
        }
        if (!want.equals(hiddenParts)) {
            hiddenParts = Set.copyOf(want);
            setChanged();
        }
    }

    /** Shows every part this controller hid (the controller is being removed). */
    public void showParts() {
        if (level != null && !level.isClientSide) {
            for (BlockPos pos : hiddenParts) {
                io.github.grumpydrago.kilovolt.block.PlantPart.setFormed(level, pos, false);
            }
        }
        hiddenParts = Set.of();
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
        if (!unloaded && level instanceof ServerLevel server && !forcedChunks.isEmpty()) {
            forcedChunks = PlantChunkLoading.update(server, worldPosition, forcedChunks, Set.of()); // broken
        }
    }

    /** Unloading (the server stopping, or chunk loading turned off): the tickets stay for next time. */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded = true;
        leaveLevel();
    }

    /** Chunks held loaded (for tests and readouts). */
    public Set<Long> forcedChunks() {
        return forcedChunks;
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
        if (tripped) {
            lines.add(Line.of("tripped"));
        }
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
                t.putDouble("hz", grid.frequency(registered));
            }
            if (tripped) {
                lines.add(Line.of("tripped"));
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("tripped", tripped);
        tag.putLongArray("forcedChunks", forcedChunks.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("hiddenParts", hiddenParts.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tripped = tag.getBoolean("tripped");
        Set<Long> chunks = new java.util.HashSet<>();
        for (long c : tag.getLongArray("forcedChunks")) {
            chunks.add(c);
        }
        forcedChunks = Set.copyOf(chunks);
        Set<BlockPos> hidden = new java.util.HashSet<>();
        for (long p : tag.getLongArray("hiddenParts")) {
            hidden.add(BlockPos.of(p));
        }
        hiddenParts = Set.copyOf(hidden);
    }

    /** "Missing <block> at x y z". */
    protected static Line missing(MultiblockPattern.Mismatch m) {
        return Line.of("missing", m.expected().description(),
                m.pos().getX() + " " + m.pos().getY() + " " + m.pos().getZ());
    }
}
