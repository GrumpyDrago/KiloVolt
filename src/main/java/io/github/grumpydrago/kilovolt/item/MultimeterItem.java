package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Right-click any KiloVolt block to read voltage, current, load and grid totals into chat. */
public class MultimeterItem extends Item {
    public MultimeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel() instanceof ServerLevel level && player != null) {
            Reading reading = Readings.at(level, context.getClickedPos());
            if (reading == null) {
                player.displayClientMessage(Component.translatable("message.kilovolt.multimeter.nothing")
                        .withStyle(ChatFormatting.GRAY), true);
            } else {
                player.sendSystemMessage(level.getBlockState(context.getClickedPos()).getBlock().getName()
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                for (Component line : Readings.lines(reading, true)) {
                    player.sendSystemMessage(line);
                }
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
