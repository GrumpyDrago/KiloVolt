package io.github.grumpydrago.kilovolt.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * A power station's output: 11 kV bushings. Part of a plant's structure; the plant's controller puts the
 * generator on the grid here. Connect MV cable (and a transformer to step down).
 */
public class GeneratorTerminalBlock extends Block implements ElectricalBlock {
    private final String tooltip;

    public GeneratorTerminalBlock(Properties properties) {
        this(properties, "generator_terminal");
    }

    /** @param tooltip tooltip key suffix ({@code tooltip.kilovolt.<tooltip>}): the furnace transformer is one too */
    public GeneratorTerminalBlock(Properties properties, String tooltip) {
        super(properties);
        this.tooltip = tooltip;
    }

    /** 11 kV bushings. */
    @Override
    public io.github.grumpydrago.kilovolt.sim.VoltageClass terminalClass(net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.core.Direction side) {
        return io.github.grumpydrago.kilovolt.sim.VoltageClass.MV;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt." + tooltip).withStyle(ChatFormatting.GRAY));
    }
}
