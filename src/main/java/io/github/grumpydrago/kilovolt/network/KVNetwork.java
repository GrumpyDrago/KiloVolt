package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Payload registration and the "send the full wire list" triggers. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class KVNetwork {
    private static final String VERSION = "1";

    private KVNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(WiresPayload.TYPE, WiresPayload.STREAM_CODEC, ClientWires::handle);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sendAll(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sendAll(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sendAll(event.getEntity());
    }

    private static void sendAll(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel level) {
            for (WiresPayload part : WiresPayload.full(OverheadWires.get(level).all())) {
                PacketDistributor.sendToPlayer(sp, part);
            }
        }
    }
}
