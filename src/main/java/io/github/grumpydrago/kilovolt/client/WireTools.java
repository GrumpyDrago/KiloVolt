package io.github.grumpydrago.kilovolt.client;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltClientConfig;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.item.WireCoilItem;
import io.github.grumpydrago.kilovolt.item.WireCuttersItem;
import io.github.grumpydrago.kilovolt.network.ClientWires;
import io.github.grumpydrago.kilovolt.network.WiresPayload;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Client state for the wire tools, updated each tick: the preview of a wire being strung with a coil (where it
 * will hang and whether it fits, checked the way the server will) and the span wire cutters are aimed at.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class WireTools {
    /** A wire being strung: from the first end to the target, and whether it would go up. */
    public record Preview(Vec3 from, Vec3 to, boolean onConnector, boolean ok, Component status) {}

    private static @Nullable Preview preview;
    private static WiresPayload.@Nullable WireView cutterTarget;
    /** The clearance check is costly: only redo it when the target changes. */
    private static @Nullable BlockPos checkedFrom;
    private static @Nullable BlockPos checkedTo;
    private static OverheadLines.Check checked = new OverheadLines.Check(OverheadLines.Result.OK, null);

    private WireTools() {}

    public static @Nullable Preview preview() {
        return preview;
    }

    public static WiresPayload.@Nullable WireView cutterTarget() {
        return cutterTarget;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        preview = null;
        cutterTarget = null;
        if (player == null || mc.level == null) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof WireCuttersItem || player.getOffhandItem().getItem() instanceof WireCuttersItem) {
            cutterTarget = WireCuttersItem.aimedWire(mc.level, player, ClientWires.all(),
                    WiresPayload.WireView::a, WiresPayload.WireView::b);
        }
        if (!(held.getItem() instanceof WireCoilItem coil) || !KiloVoltClientConfig.WIRE_PREVIEW.get()) {
            return;
        }
        GlobalPos start = held.get(KVDataComponents.WIRE_START.get());
        if (start == null || !start.dimension().equals(mc.level.dimension())) {
            return;
        }
        BlockPos from = start.pos();
        Vec3 a = WireGeometry.attachPoint(mc.level, from);
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            Vec3 aim = player.getEyePosition().add(player.getLookAngle().scale(player.blockInteractionRange()));
            preview = new Preview(a, aim, false, false, Component.translatable("hud.kilovolt.wire.aim"));
            return;
        }
        BlockPos to = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(to);
        if (!(state.getBlock() instanceof ConnectorBlock connector)) {
            preview = new Preview(a, hit.getLocation(), false, false, Component.translatable("hud.kilovolt.wire.aim"));
            return;
        }
        Vec3 b = WireGeometry.attachPoint(mc.level, to);
        if (to.equals(from)) {
            preview = new Preview(a, b, true, false, Component.translatable("hud.kilovolt.wire.aim"));
            return;
        }
        VoltageClass vc = coil.spec().voltageClass();
        int cost = OverheadLines.cost(from, to);
        double span = OverheadLines.maxSpan(vc);
        Component status;
        boolean ok = false;
        if (from.distSqr(to) > span * span) {
            status = Component.translatable("message.kilovolt.wire.too_long", (int) span);
        } else if (connector.voltageClass() != vc || !(mc.level.getBlockState(from).getBlock() instanceof ConnectorBlock c0)
                || c0.voltageClass() != vc) {
            status = Component.translatable("message.kilovolt.wire.wrong_insulator", vc.name());
        } else if (wiresAt(to) >= OverheadLines.MAX_PER_CONNECTOR || wiresAt(from) >= OverheadLines.MAX_PER_CONNECTOR) {
            status = Component.translatable("message.kilovolt.wire.connector_full");
        } else {
            if (!from.equals(checkedFrom) || !to.equals(checkedTo)) {
                checked = OverheadLines.checkClearance(mc.level, from, to, vc);
                checkedFrom = from;
                checkedTo = to;
            }
            BlockPos at = checked.at();
            String where = at == null ? "?" : at.toShortString();
            status = switch (checked.result()) {
                case OBSTRUCTED -> Component.translatable("message.kilovolt.wire.obstructed",
                        OverheadLines.clearance(vc), where);
                case TOO_LOW -> Component.translatable("message.kilovolt.wire.too_low",
                        OverheadLines.groundClearance(vc), where);
                default -> null;
            };
            if (status == null) {
                int have = player.getAbilities().instabuild ? Integer.MAX_VALUE : count(player, coil);
                ok = have >= cost;
                status = ok ? Component.translatable("hud.kilovolt.wire.ok", String.format(Locale.ROOT, "%.1f",
                        Math.sqrt(from.distSqr(to))), cost)
                        : Component.translatable("message.kilovolt.wire.not_enough", cost);
            }
        }
        preview = new Preview(a, b, true, ok, status.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static int wiresAt(BlockPos pos) {
        int n = 0;
        for (WiresPayload.WireView w : ClientWires.all()) {
            if (w.a().equals(pos) || w.b().equals(pos)) {
                n++;
            }
        }
        return n;
    }

    private static int count(LocalPlayer player, WireCoilItem coil) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(coil)) {
                n += s.getCount();
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(coil)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Lines for the on-screen readout. */
    static List<Component> hudLines() {
        List<Component> out = new ArrayList<>();
        Preview p = preview;
        if (p != null) {
            out.add(p.status());
        }
        WiresPayload.WireView target = cutterTarget;
        if (target != null) {
            out.add(Component.translatable("hud.kilovolt.cutters.target",
                    WireCoilItem.forSpec(io.github.grumpydrago.kilovolt.sim.Cables.byId(target.specId())
                            .orElse(io.github.grumpydrago.kilovolt.sim.Cables.LV_OVERHEAD)).getDescription(),
                    OverheadLines.cost(target.a(), target.b())).withStyle(ChatFormatting.YELLOW));
        }
        return out;
    }
}
