package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A machine upgrade, fitted in one of an electric machine's two upgrade slots. Two of a kind stack their effect.
 */
public class UpgradeItem extends Item {
    public enum Kind {
        /** Bigger drive: 1.5 × the power, 1.1 × the energy per item, so about 0.73 × the time. */
        SPEED(1.5, 1.1),
        /** Better drive and heat recovery: 0.75 × the power, 0.8 × the energy per item. */
        EFFICIENCY(0.75, 0.8),
        /**
         * Finer grinding and separation: 1.5 × the byproduct's chance, for 1.3 × the energy per item (grinding finer
         * costs disproportionately more energy).
         */
        YIELD(1, 1.3),
        /** Soft starter: the motor's starting current is held to 2 × its running current. */
        SOFT_STARTER(1, 1),
        /** Power factor correction capacitors: the machine draws at 0.95 PF. */
        POWER_FACTOR(1, 1);

        public final double power;
        public final double energy;

        Kind(double power, double energy) {
            this.power = power;
            this.energy = energy;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Byproduct chance multiplier for one yield upgrade. */
    public static final double YIELD_FACTOR = 1.5;
    /** Start multiple with a soft starter fitted. */
    public static final double SOFT_START_MULTIPLE = 2;
    /** Power factor with a correction upgrade fitted. */
    public static final double CORRECTED_POWER_FACTOR = 0.95;

    private final Kind kind;

    public UpgradeItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /**
     * Whether it does anything in {@code machine}: a soft starter needs a motor, and the yield upgrade a recipe
     * with a byproduct ({@code level} null: don't check recipes).
     */
    public boolean fits(ElectricRecipe.Machine machine, @Nullable Level level) {
        return switch (kind) {
            case SOFT_STARTER -> machine.inrushMultiple() > 1;
            case POWER_FACTOR -> machine.powerFactor() < CORRECTED_POWER_FACTOR;
            case YIELD -> level == null || level.getRecipeManager().getAllRecipesFor(machine.type()).stream()
                    .anyMatch(r -> r.value().byproduct().isPresent());
            default -> true;
        };
    }

    public static @Nullable Kind kindOf(ItemStack stack) {
        return stack.getItem() instanceof UpgradeItem u ? u.kind : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.upgrade." + kind.id()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.upgrade.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
