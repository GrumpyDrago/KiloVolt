package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Joins ordinary cables to one slot of the cable routes next to it. */
public class JunctionBoxBlockEntity extends ElectricalBlockEntity {
    public JunctionBoxBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.JUNCTION_BOX.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.junction(getBlockState().getValue(JunctionBoxBlock.TAP));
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
}
