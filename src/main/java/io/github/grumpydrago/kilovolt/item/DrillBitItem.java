package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/**
 * A drilling rig's bit. It wears a little with every block it cuts and is used up at the end of its life; what it
 * can cut is that of the pickaxe of its grade (a steel bit won't cut obsidian), and a diamond bit cuts with less
 * energy.
 */
public class DrillBitItem extends Item {
    public enum Grade {
        STEEL(1536, 1.0),
        DIAMOND(12288, 0.7);

        /** Blocks it cuts before it is worn out. */
        public final int life;
        /** Energy per block as a multiple of a steel bit's. */
        public final double energyFactor;

        Grade(int life, double energyFactor) {
            this.life = life;
            this.energyFactor = energyFactor;
        }

        /** The pickaxe that cuts (and drops) what this bit does. */
        public ItemStack tool() {
            return new ItemStack(this == DIAMOND ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
        }
    }

    private final Grade grade;

    public DrillBitItem(Grade grade, Properties properties) {
        super(properties);
        this.grade = grade;
    }

    public Grade grade() {
        return grade;
    }

    public static int wear(ItemStack stack) {
        Integer w = stack.get(KVDataComponents.BIT_WEAR.get());
        return w == null ? 0 : w;
    }

    /** Adds one block's wear. @return false once the bit is worn out (the caller removes it) */
    public static boolean wearOne(ItemStack stack) {
        if (!(stack.getItem() instanceof DrillBitItem bit)) {
            return false;
        }
        int w = wear(stack) + 1;
        stack.set(KVDataComponents.BIT_WEAR.get(), w);
        return w < bit.grade.life;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return wear(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * (1 - Mth.clamp(wear(stack) / (float) grade.life, 0, 1)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb((1 - Mth.clamp(wear(stack) / (float) grade.life, 0, 1)) / 3f, 1f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.drill_bit." + grade.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.drill_bit.life", grade.life - wear(stack), grade.life)
                .withStyle(ChatFormatting.GRAY));
    }
}
