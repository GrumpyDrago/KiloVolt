package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Aerial cable, sold by the metre. Right-click one connector, then another, to string a wire between
 * them; it uses one item per block of distance. Sneak-right-click in the air to cancel.
 */
public class WireCoilItem extends Item {
    private final CableSpec spec;

    public WireCoilItem(CableSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
    }

    public CableSpec spec() {
        return spec;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (player == null || !(level.getBlockState(pos).getBlock() instanceof ConnectorBlock)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos start = stack.get(KVDataComponents.WIRE_START.get());
        if (start == null || start.equals(pos)) {
            stack.set(KVDataComponents.WIRE_START.get(), pos);
            player.displayClientMessage(Component.translatable("message.kilovolt.wire.start"), true);
            return InteractionResult.CONSUME;
        }

        int cost = OverheadLines.cost(start, pos);
        boolean free = player.getAbilities().instabuild;
        if (!free && countInInventory(player) < cost) {
            player.displayClientMessage(Component.translatable("message.kilovolt.wire.not_enough", cost)
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        OverheadLines.Result result = OverheadLines.connect(server, start, pos, spec);
        if (result != OverheadLines.Result.OK) {
            player.displayClientMessage(Component.translatable(
                    "message.kilovolt.wire." + result.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED),
                    true);
            if (result != OverheadLines.Result.CONNECTOR_FULL) {
                stack.remove(KVDataComponents.WIRE_START.get());
            }
            return InteractionResult.FAIL;
        }
        stack.remove(KVDataComponents.WIRE_START.get());
        if (!free) {
            consume(player, stack, cost);
        }
        player.displayClientMessage(Component.translatable("message.kilovolt.wire.connected", cost), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(KVDataComponents.WIRE_START.get())) {
            if (!level.isClientSide) {
                stack.remove(KVDataComponents.WIRE_START.get());
                player.displayClientMessage(Component.translatable("message.kilovolt.wire.cancelled"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(KVDataComponents.WIRE_START.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable",
                String.format(Locale.ROOT, "%.0f", spec.ratedAmps()), (int) OverheadLines.MAX_SPAN)
                .withStyle(ChatFormatting.GRAY));
        BlockPos start = stack.get(KVDataComponents.WIRE_START.get());
        if (start != null) {
            tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable.start",
                    start.getX(), start.getY(), start.getZ()).withStyle(ChatFormatting.AQUA));
        }
    }

    private int countInInventory(Player player) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(this)) {
                n += s.getCount();
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(this)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Takes {@code amount} from the held stack first, then the rest of the inventory. */
    private void consume(Player player, ItemStack held, int amount) {
        int take = Math.min(amount, held.getCount());
        held.shrink(take);
        amount -= take;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && amount > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(this)) {
                int t = Math.min(amount, s.getCount());
                s.shrink(t);
                amount -= t;
            }
        }
    }
}
