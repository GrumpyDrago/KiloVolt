package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class CableBlockEntity extends ElectricalBlockEntity {
    public CableBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CABLE.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.cable(((CableBlock) getBlockState().getBlock()).spec());
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.CABLE;
    }
}
