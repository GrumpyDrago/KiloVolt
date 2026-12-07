package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * A circuit breaker (MCB) or fuse with a rating and curve. Place it in a cable run, or (MCBs) click it into
 * a distribution board way. Right-click in the air to change the rating; sneak-right-click to change the curve.
 */
public class ProtectionItem extends BlockItem {
    private final boolean fuse;
    private final boolean relay;

    public ProtectionItem(Block block, boolean fuse, Properties properties) {
        this(block, fuse, false, properties);
    }

    /** @param relay an MV / HV circuit breaker: relay settings instead of MCB ratings */
    public ProtectionItem(Block block, boolean fuse, boolean relay, Properties properties) {
        super(block, properties.component(KVDataComponents.PROTECTION.get(),
                fuse ? ProtectionSpec.DEFAULT_FUSE : relay ? ProtectionSpec.DEFAULT_RELAY : ProtectionSpec.DEFAULT_MCB));
        this.fuse = fuse;
        this.relay = relay;
    }

    public boolean isFuse() {
        return fuse;
    }

    public boolean isRelay() {
        return relay;
    }

    public static ProtectionSpec spec(ItemStack stack) {
        ProtectionSpec spec = stack.get(KVDataComponents.PROTECTION.get());
        return spec != null ? spec : ProtectionSpec.DEFAULT_MCB;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ProtectionSpec spec = spec(stack);
            ProtectionSpec next = player.isShiftKeyDown() ? spec.nextCurve()
                    : relay ? spec.nextRating(ProtectionSpec.RELAY_RATINGS) : spec.nextRating();
            stack.set(KVDataComponents.PROTECTION.get(), next);
            player.displayClientMessage(Component.translatable("message.kilovolt.protection.set", next.label()), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.kilovolt.protection.named", super.getName(stack), spec(stack).label());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ProtectionSpec spec = spec(stack);
        double magnetic = spec.curve().magneticMultiple();
        if (!Double.isInfinite(magnetic)) {
            tooltip.add(Component.translatable("tooltip.kilovolt.protection.magnetic",
                    Units.amps(magnetic * spec.amps())).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.kilovolt.protection.thermal",
                Units.amps(2 * spec.amps()), Units.seconds(spec.curve().tripSeconds(2))).withStyle(ChatFormatting.GRAY));
        if (!fuse && !relay) {
            tooltip.add(Component.translatable(spec.singlePole() ? "tooltip.kilovolt.protection.single_pole"
                    : "tooltip.kilovolt.protection.three_pole").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(fuse ? "tooltip.kilovolt.protection.use_fuse"
                : relay ? "tooltip.kilovolt.protection.use_relay" : "tooltip.kilovolt.protection.use_mcb")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
