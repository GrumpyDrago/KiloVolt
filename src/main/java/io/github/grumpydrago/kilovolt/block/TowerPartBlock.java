package io.github.grumpydrago.kilovolt.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** Steel lattice for building transmission towers. Decorative: towers carry no current. */
public class TowerPartBlock extends Block {
    public TowerPartBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.tower").withStyle(ChatFormatting.GRAY));
    }
}
