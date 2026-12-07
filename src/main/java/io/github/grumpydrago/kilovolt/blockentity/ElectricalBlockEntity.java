package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.sim.Phase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Base for block entities that are a node in the grid. Joins on load, leaves on unload / removal. */
public abstract class ElectricalBlockEntity extends BlockEntity {

    /**
     * The LV phase the player put this block's load on (multimeter, sneak-use), {@link Phase#THREE} for a block
     * wired to all three; null: the grid's choice.
     */
    private @Nullable Phase phaseChoice;

    protected ElectricalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What this block is electrically. */
    protected abstract ElectricalNode describe();

    /** {@link #describe()} with the player's phase choice applied. */
    protected ElectricalNode described() {
        return describe().withPhase(phaseChoice);
    }

    /**
     * Whether this block's single-phase load can also be wired to all three phases (a machine whose upgrades can
     * take it past the single-phase limit). Default: no.
     */
    protected boolean takesThreePhase() {
        return false;
    }

    /**
     * Moves this block's single-phase load to the next phase (L1 → L2 → L3 → L1, or L1 → L2 → L3 → 3φ → L1 for a
     * block that {@link #takesThreePhase() takes three-phase}) and rejoins the grid.
     *
     * @return the new phase, or null if this block has no single-phase LV load to move
     */
    public @Nullable Phase cyclePhase() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        ElectricalNode node = describe();
        if (node.load() == null || node.load().phase() == Phase.THREE || node.nominalVolts() > 1000) {
            return null;
        }
        GridManager grid = GridManager.get(server);
        Phase now = grid.loadPhase(GridManager.NodeKey.block(worldPosition));
        if (now == null) {
            now = phaseChoice != null ? phaseChoice : GridManager.autoPhase(worldPosition);
        }
        Phase next = now == Phase.THREE ? Phase.L1
                : now == Phase.L3 && takesThreePhase() ? Phase.THREE : now.next();
        setPhase(next);
        return phaseChoice;
    }

    /**
     * The phase this block's load is held to by its circuit (a single-pole breaker, two-core cable), or null if it
     * gets the phase it asks for (or phases aren't modelled).
     */
    public @Nullable Phase circuitPhase() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        GridManager grid = GridManager.get(server);
        GridManager.NodeKey key = GridManager.NodeKey.block(worldPosition);
        Phase asked = grid.requestedLoadPhase(key);
        Phase got = grid.loadPhase(key);
        return grid.threePhase() && asked != null && got != null && got != asked && got.single() ? got : null;
    }

    /**
     * Puts this block's load on {@code phase} (null: the grid's choice; three-phase only if it
     * {@link #takesThreePhase() takes it}) and rejoins the grid.
     */
    public void setPhase(@Nullable Phase phase) {
        phaseChoice = phase == Phase.THREE && !takesThreePhase() ? null : phase;
        setChanged();
        rejoinGrid();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (phaseChoice != null) {
            tag.putString("kvPhase", phaseChoice.name());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        phaseChoice = null;
        if (tag.contains("kvPhase")) {
            try {
                Phase p = Phase.valueOf(tag.getString("kvPhase"));
                phaseChoice = p == Phase.THREE && !takesThreePhase() ? null : p;
            } catch (IllegalArgumentException ignored) {
                // unknown value: let the grid choose
            }
        }
    }

    public abstract Reading.Kind readingKind();

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            joinGrid(GridManager.get(server));
        }
    }

    /** Registers this block's node(s). Devices with several nodes override this and {@link #leaveGrid}. */
    protected void joinGrid(GridManager grid) {
        grid.register(worldPosition, described());
    }

    protected void leaveGrid(GridManager grid) {
        grid.unregister(worldPosition);
    }

    /**
     * Re-registers when the block state changes in place (e.g. a junction box switching taps),
     * if the state affects what {@link #describe()} returns.
     */
    @Override
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        if (old != state && level instanceof ServerLevel server && rejoinOnStateChange(old, state)) {
            GridManager grid = GridManager.get(server);
            if (grid.isRegistered(worldPosition)) {
                grid.register(worldPosition, described()); // replaces the old node
            }
        }
    }

    /** Leaves and rejoins the grid, e.g. after being turned to face another way. */
    public void rejoinGrid() {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.get(server);
            leaveGrid(grid);
            joinGrid(grid);
        }
    }

    /** Whether a state change needs a new grid node. Default: no. */
    protected boolean rejoinOnStateChange(BlockState oldState, BlockState newState) {
        return false;
    }

    /** Set when the chunk unloads (setRemoved follows, and must not take the dormant nodes out). */
    private boolean unloaded;

    /** Chunk unloading: passive nodes stay in the grid, dormant (see {@link GridManager#suspend}). */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded = true;
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                grid.suspend(() -> leaveGrid(grid));
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!unloaded) {
            leave();
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        unloaded = false;
    }

    private void leave() {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                leaveGrid(grid);
            }
        }
    }
}
