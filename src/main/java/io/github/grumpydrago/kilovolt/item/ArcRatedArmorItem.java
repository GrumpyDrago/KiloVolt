package io.github.grumpydrago.kilovolt.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Arc-rated clothing. The pieces worn add up to the wearer's arc rating (a full set: 8 cal/cm², category 2). */
public class ArcRatedArmorItem extends ArmorItem {
    private final double calPerCm2;

    public ArcRatedArmorItem(Holder<ArmorMaterial> material, Type type, double calPerCm2, Properties properties) {
        super(material, type, properties);
        this.calPerCm2 = calPerCm2;
    }

    public double arcRating() {
        return calPerCm2;
    }

    /** Sum of the arc ratings of everything the entity wears. */
    public static double rating(LivingEntity entity) {
        double total = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            if (entity.getItemBySlot(slot).getItem() instanceof ArcRatedArmorItem a) {
                total += a.calPerCm2;
            }
        }
        return total;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.arc_rated", String.format(java.util.Locale.ROOT, "%.1f",
                calPerCm2)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.arc_rated.set").withStyle(ChatFormatting.DARK_GRAY));
    }
}
