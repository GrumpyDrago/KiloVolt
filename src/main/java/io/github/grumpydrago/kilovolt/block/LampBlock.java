package io.github.grumpydrago.kilovolt.block;

import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Electric lamp: glows while powered. */
public class LampBlock extends DeviceBlock {
    public LampBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(HeaterBlock.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HeaterBlock.LIT);
    }
}
