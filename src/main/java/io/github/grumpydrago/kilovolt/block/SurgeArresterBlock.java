package io.github.grumpydrago.kilovolt.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Metal-oxide surge arrester: placed next to a connector, insulator, transformer or any grid block, it clamps
 * lightning surges to earth there, so they go no further down the line.
 */
public class SurgeArresterBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 14, 11);

    public SurgeArresterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.surge_arrester").withStyle(ChatFormatting.GRAY));
    }
}
