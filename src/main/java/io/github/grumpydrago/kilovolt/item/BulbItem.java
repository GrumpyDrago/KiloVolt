package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.lighting.Bulb;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * A lamp for a light fitting: right-click a fitting with the matching socket to fit it (the old lamp comes back).
 * It wears while lit (see {@link Bulb#lifeHours}); a used one shows how much life it has left and a burnt-out one
 * gives no light.
 */
public class BulbItem extends Item {
    private final Bulb bulb;

    public BulbItem(Bulb bulb, Properties properties) {
        super(properties);
        this.bulb = bulb;
    }

    public Bulb bulb() {
        return bulb;
    }

    public static @Nullable Bulb bulbOf(ItemStack stack) {
        return stack.getItem() instanceof BulbItem b ? b.bulb : null;
    }

    /** Lit hours it has run. */
    public static float hours(ItemStack stack) {
        Float h = stack.get(KVDataComponents.BULB_HOURS.get());
        return h == null ? 0 : h;
    }

    public static void setHours(ItemStack stack, float hours) {
        if (hours <= 0) {
            stack.remove(KVDataComponents.BULB_HOURS.get());
        } else {
            stack.set(KVDataComponents.BULB_HOURS.get(), hours);
        }
    }

    public static boolean burntOut(ItemStack stack) {
        Bulb b = bulbOf(stack);
        return b != null && hours(stack) >= b.lifeHours;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        return burntOut(stack) ? Component.translatable("item.kilovolt.bulb.burnt_out", name) : name;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return hours(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * (1 - Mth.clamp(hours(stack) / bulb.lifeHours, 0, 1)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float left = 1 - Mth.clamp(hours(stack) / bulb.lifeHours, 0, 1);
        return Mth.hsvToRgb(left / 3f, 1f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.bulb.rating", Units.watts(bulb.ratedWatts),
                bulb.fullLight).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.bulb.socket." + bulb.socket.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.bulb.tech." + bulb.technology.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.DARK_GRAY));
        float hours = hours(stack);
        if (hours >= bulb.lifeHours) {
            tooltip.add(Component.translatable("tooltip.kilovolt.bulb.burnt_out").withStyle(ChatFormatting.RED));
        } else if (hours > 0) {
            tooltip.add(Component.translatable("tooltip.kilovolt.bulb.life_left",
                    String.format(Locale.ROOT, "%,.0f", bulb.lifeHours - hours), String.format(Locale.ROOT, "%,d",
                            bulb.lifeHours)).withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.kilovolt.bulb.life", String.format(Locale.ROOT, "%,d",
                    bulb.lifeHours)).withStyle(ChatFormatting.GRAY));
        }
    }
}
