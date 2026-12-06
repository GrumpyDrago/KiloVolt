package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
        GlobalPos startAt = stack.get(KVDataComponents.WIRE_START.get());
        if (startAt == null || startAt.pos().equals(pos) || !startAt.dimension().equals(level.dimension())) {
            // A first end in another dimension can't be joined to this one: start again here.
            stack.set(KVDataComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            player.displayClientMessage(Component.translatable(startAt != null && !startAt.pos().equals(pos)
                    ? "message.kilovolt.wire.restarted" : "message.kilovolt.wire.start"), true);
            return InteractionResult.CONSUME;
        }
        BlockPos start = startAt.pos();

        int cost = OverheadLines.cost(start, pos);
        boolean free = player.getAbilities().instabuild;
        if (!free && countInInventory(player) < cost) {
            player.displayClientMessage(Component.translatable("message.kilovolt.wire.not_enough", cost)
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        OverheadLines.Check check = OverheadLines.check(server, start, pos, spec);
        OverheadLines.Result result = check.result() == OverheadLines.Result.OK
                ? OverheadLines.connect(server, start, pos, spec) : check.result();
        if (result != OverheadLines.Result.OK) {
            BlockPos at = check.at();
            String key = "message.kilovolt.wire." + result.name().toLowerCase(Locale.ROOT);
            Component message = switch (result) {
                case TOO_LONG -> Component.translatable(key, (int) OverheadLines.maxSpan(spec.voltageClass()));
                case WRONG_INSULATOR -> Component.translatable(key, spec.voltageClass().name());
                case OBSTRUCTED -> Component.translatable(key, OverheadLines.clearance(spec.voltageClass()),
                        at == null ? "?" : at.toShortString());
                case TOO_LOW -> Component.translatable(key, OverheadLines.groundClearance(spec.voltageClass()),
                        at == null ? "?" : at.toShortString());
                default -> Component.translatable(key);
            };
            player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
            if (result != OverheadLines.Result.CONNECTOR_FULL && result != OverheadLines.Result.OBSTRUCTED
                    && result != OverheadLines.Result.TOO_LOW) {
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
        VoltageClass c = spec.voltageClass();
        tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable",
                String.format(Locale.ROOT, "%.0f", spec.ratedAmps()), (int) OverheadLines.maxSpan(c))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable.class", c.name(),
                Units.volts(c.systemVolts()),
                Units.watts(spec.ratedWatts(c.systemVolts(), CircuitType.SINGLE_PHASE)))
                .withStyle(ChatFormatting.GRAY));
        if (OverheadLines.clearance(c) > 0) {
            tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable.clearance", OverheadLines.clearance(c),
                    OverheadLines.groundClearance(c)).withStyle(ChatFormatting.DARK_GRAY));
        }
        GlobalPos startAt = stack.get(KVDataComponents.WIRE_START.get());
        if (startAt != null) {
            BlockPos start = startAt.pos();
            tooltip.add(Component.translatable("tooltip.kilovolt.aerial_cable.start",
                    start.getX(), start.getY(), start.getZ()).withStyle(ChatFormatting.AQUA));
        }
    }

    /** The coil item for a wire spec. */
    public static Item forSpec(CableSpec spec) {
        for (var item : KVItems.WIRE_COILS) {
            if (item.get().spec() == spec) {
                return item.get();
            }
        }
        return KVItems.LV_AERIAL_CABLE.get();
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
