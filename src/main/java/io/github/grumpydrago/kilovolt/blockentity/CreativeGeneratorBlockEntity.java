package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Creative-only grid-forming source: holds 230 V and supplies up to 1 MW. */
public class CreativeGeneratorBlockEntity extends ElectricalBlockEntity {
    public static final double MAX_WATTS = 1_000_000;

    public CreativeGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CREATIVE_GENERATOR.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.generator(MAX_WATTS);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.GENERATOR;
    }
}
