package io.github.grumpydrago.kilovolt.client;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltClientConfig;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.item.MultimeterItem;
import io.github.grumpydrago.kilovolt.network.ReadingPayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Live multimeter readout: while a multimeter is held, the reading of the block under the crosshair is asked
 * for every {@link #POLL_TICKS} ticks and shown next to the crosshair (sneak for the detailed view).
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class MultimeterHud {
    static final int POLL_TICKS = 5;
    /** A reading older than this (ticks) is not shown: the server stopped answering. */
    static final int STALE_TICKS = 40;

    private static @Nullable BlockPos looking;
    private static ReadingPayloads.@Nullable Response latest;
    private static long latestAt;
    private static long ticks;

    static {
        ReadingPayloads.clientHandler = response -> {
            latest = response;
            latestAt = ticks;
        };
    }

    private MultimeterHud() {}

    private static boolean holding(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof MultimeterItem
                || player.getOffhandItem().getItem() instanceof MultimeterItem;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        looking = null;
        if (player == null || mc.level == null || !KiloVoltClientConfig.MULTIMETER_HUD.get() || !holding(player)) {
            return;
        }
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            looking = hit.getBlockPos();
            boolean fresh = latest != null && latest.pos().equals(looking);
            if (ticks % POLL_TICKS == 0 || !fresh && ticks - latestAt >= 2) {
                PacketDistributor.sendToServer(new ReadingPayloads.Request(looking));
            }
        }
    }

    /** Lines for the on-screen readout: block name, then the reading. */
    static List<Component> hudLines() {
        Minecraft mc = Minecraft.getInstance();
        ReadingPayloads.Response r = latest;
        if (looking == null || r == null || !r.pos().equals(looking) || ticks - latestAt > STALE_TICKS
                || mc.level == null || mc.player == null) {
            return List.of();
        }
        List<Component> out = new ArrayList<>();
        out.add(mc.level.getBlockState(looking).getBlock().getName().copy()
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        if (r.reading().isEmpty()) {
            out.add(Component.translatable("message.kilovolt.multimeter.nothing").withStyle(ChatFormatting.GRAY));
        } else {
            out.addAll(Readings.lines(r.reading().get(), mc.player.isShiftKeyDown()));
        }
        return out;
    }
}
