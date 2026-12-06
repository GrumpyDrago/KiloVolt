package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.hazard.Hazards;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Wire cutters: right-click the overhead wire you're aiming at to take that one span down and get its cable
 * back, without breaking the connectors or their other wires. Cutting a live wire hurts.
 */
public class WireCuttersItem extends Item {
    /** How close (blocks) the aim must pass to a wire to pick it. */
    public static final double TOLERANCE = 0.3;

    public WireCuttersItem(Properties properties) {
        super(properties);
    }

    /**
     * The wire the player is aiming at: the nearest one their look passes within {@link #TOLERANCE} of, inside
     * their reach and not behind a block. Shared by the server (cutting) and the client (highlight).
     */
    public static <T> @Nullable T aimedWire(BlockGetter level, Player player, Iterable<T> wires,
                                            Function<T, BlockPos> endA, Function<T, BlockPos> endB) {
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        double reach = player.blockInteractionRange();
        double blocked = reach;
        if (level instanceof Level l) {
            var hit = l.clip(new ClipContext(eye, eye.add(dir.scale(reach)), ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                // A wire right in front of its own insulator still counts.
                blocked = hit.getLocation().distanceTo(eye) + 0.25;
            }
        }
        T best = null;
        double bestAlong = Double.MAX_VALUE;
        for (T wire : wires) {
            BlockPos a = endA.apply(wire);
            BlockPos b = endB.apply(wire);
            // Cheap reject: the wire's box (with sag) must come within reach of the eye.
            double minX = Math.min(a.getX(), b.getX()) - reach - 1;
            double maxX = Math.max(a.getX(), b.getX()) + reach + 2;
            double minZ = Math.min(a.getZ(), b.getZ()) - reach - 1;
            double maxZ = Math.max(a.getZ(), b.getZ()) + reach + 2;
            if (eye.x < minX || eye.x > maxX || eye.z < minZ || eye.z > maxZ) {
                continue;
            }
            double along = WireGeometry.rayHit(eye, dir, Math.min(reach, blocked),
                    WireGeometry.attachPoint(level, a), WireGeometry.attachPoint(level, b), TOLERANCE);
            if (along >= 0 && along < bestAlong) {
                bestAlong = along;
                best = wire;
            }
        }
        return best;
    }

    /** Server: the wire this player is aiming at, from the wires in the regions around them. */
    public static @Nullable OverheadWires.Wire aimedWire(ServerLevel level, Player player) {
        OverheadWires data = OverheadWires.get(level);
        List<OverheadWires.Wire> near = new ArrayList<>();
        int bx = player.getBlockX();
        int bz = player.getBlockZ();
        int r = 1 << OverheadWires.REGION_SHIFT;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                near.addAll(data.inRegion(OverheadWires.region(bx + dx * r, bz + dz * r)));
            }
        }
        return aimedWire(level, player, near, OverheadWires.Wire::a, OverheadWires.Wire::b);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return cut(level, player, hand) ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
                : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // Aiming at a block: the wire may still be in front of it (e.g. right by its insulator).
        Player player = context.getPlayer();
        if (player != null && cut(context.getLevel(), player, context.getHand())) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    private static boolean cut(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server)) {
            return true; // the server decides; the client only swings
        }
        OverheadWires.Wire wire = aimedWire(server, player);
        if (wire == null) {
            player.displayClientMessage(Component.translatable("message.kilovolt.cutters.nothing")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        Hazards.cuttingLive(server, player, wire);
        OverheadLines.disconnect(server, wire);
        int refund = OverheadLines.cost(wire.a(), wire.b());
        if (!player.getAbilities().instabuild) {
            ItemStack cable = new ItemStack(WireCoilItem.forSpec(wire.spec()), refund);
            if (!player.getInventory().add(cable)) {
                player.drop(cable, false);
            }
            player.getItemInHand(hand).hurtAndBreak(1, player,
                    hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        Vec3 mid = WireGeometry.attachPoint(server, wire.a()).add(WireGeometry.attachPoint(server, wire.b()))
                .scale(0.5);
        server.playSound(null, mid.x, mid.y, mid.z, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1f, 1.3f);
        player.displayClientMessage(Component.translatable("message.kilovolt.cutters.cut", refund,
                WireCoilItem.forSpec(wire.spec()).getDescription()), true);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.wire_cutters").withStyle(ChatFormatting.GRAY));
    }
}
