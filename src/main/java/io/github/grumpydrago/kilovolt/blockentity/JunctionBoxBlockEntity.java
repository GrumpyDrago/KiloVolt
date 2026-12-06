package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Joins ordinary cables to one slot of the cable routes next to it. It takes the class of the cable in that slot,
 * so an MV slot breaks out to MV cable only.
 */
public class JunctionBoxBlockEntity extends ElectricalBlockEntity {
    /** Last class seen, kept for when a neighbouring route's chunk isn't loaded yet. */
    private VoltageClass tapClass = VoltageClass.LV;

    public JunctionBoxBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.JUNCTION_BOX.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        if (level != null) {
            VoltageClass seen = JunctionBoxBlock.tapClass(level, worldPosition, tap());
            if (seen != null) {
                tapClass = seen;
            }
        }
        return ElectricalNode.junction(tap(), tapClass);
    }

    private int tap() {
        return getBlockState().getValue(JunctionBoxBlock.TAP);
    }

    /**
     * Looks again at the tapped slot's class; if it changed, rejoins the grid as the new class.
     *
     * @return whether it changed
     */
    public boolean reclassify() {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        VoltageClass seen = JunctionBoxBlock.tapClass(level, worldPosition, tap());
        if (seen == null || seen == tapClass) {
            return false;
        }
        tapClass = seen;
        setChanged();
        GridManager grid = GridManager.get(server);
        if (grid.isRegistered(worldPosition)) {
            grid.register(worldPosition, describe());
        }
        return true;
    }

    @Override
    protected boolean rejoinOnStateChange(BlockState oldState, BlockState newState) {
        return !oldState.hasProperty(JunctionBoxBlock.TAP)
                || !oldState.getValue(JunctionBoxBlock.TAP).equals(newState.getValue(JunctionBoxBlock.TAP));
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.JUNCTION;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("class", tapClass.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            tapClass = VoltageClass.valueOf(tag.getString("class"));
        } catch (IllegalArgumentException e) {
            tapClass = VoltageClass.LV;
        }
    }
}
