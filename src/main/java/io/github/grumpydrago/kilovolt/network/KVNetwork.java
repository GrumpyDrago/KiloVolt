package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Payload registration. Which wires each player gets: {@link WireSync}. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class KVNetwork {
    private static final String VERSION = "3";

    private KVNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(WiresPayload.TYPE, WiresPayload.STREAM_CODEC, ClientWires::handle);
        registrar.playToClient(PreviewPayload.TYPE, PreviewPayload.STREAM_CODEC, PreviewPayload::handle);
        registrar.playToServer(ReadingPayloads.Request.TYPE, ReadingPayloads.Request.STREAM_CODEC,
                ReadingPayloads::handleRequest);
        registrar.playToClient(ReadingPayloads.Response.TYPE, ReadingPayloads.Response.STREAM_CODEC,
                ReadingPayloads::handleResponse);
    }
}
