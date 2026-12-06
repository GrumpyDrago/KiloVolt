package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.grid.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * Rubber insulating gloves (IEC 60903 classes). Held in either hand they stop a shock up to their rated
 * voltage; each save wears them a little.
 */
public class InsulatingGlovesItem extends Item {
    private final int glovesClass;
    private final double ratedVolts;

    public InsulatingGlovesItem(int glovesClass, double ratedVolts, Properties properties) {
        super(properties);
        this.glovesClass = glovesClass;
        this.ratedVolts = ratedVolts;
    }

    public double ratedVolts() {
        return ratedVolts;
    }

    /** The gloves the entity holds that are rated for {@code volts}, or null. */
    public static @Nullable ItemStack protecting(LivingEntity entity, double volts) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (stack.getItem() instanceof InsulatingGlovesItem g && volts <= g.ratedVolts) {
                return stack;
            }
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.gloves.rating", glovesClass, Units.volts(ratedVolts))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.gloves.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
