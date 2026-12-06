package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.item.MultimeterItem;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Live multimeter readout: while a player holds a multimeter, their client asks a few times a second for the
 * reading of the block they look at ({@link Request}) and the server answers with the same data the Jade
 * tooltip uses ({@link Response}).
 */
public final class ReadingPayloads {
    /** Farthest block (from the eyes) the server will read for a client. */
    public static final double MAX_DISTANCE = 16;
    /** Fewest ticks between two answers to one player. */
    static final int MIN_INTERVAL_TICKS = 4;

    private static final Map<UUID, Long> LAST = new HashMap<>();

    private ReadingPayloads() {}

    /** Client → server: "what does the multimeter read at {@code pos}?". */
    public record Request(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(KiloVolt.id("reading_request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC =
                BlockPos.STREAM_CODEC.map(Request::new, Request::pos);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server → client: the reading at {@code pos}, empty if there is nothing electrical there. */
    public record Response(BlockPos pos, Optional<CompoundTag> reading) implements CustomPacketPayload {
        public static final Type<Response> TYPE = new Type<>(KiloVolt.id("reading"));
        public static final StreamCodec<ByteBuf, Response> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Response::pos,
                ByteBufCodecs.optional(ByteBufCodecs.COMPOUND_TAG), Response::reading,
                Response::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Where the client side puts answers; set by the client readout (no client classes referenced here). */
    public static volatile Consumer<Response> clientHandler = r -> {};

    static void handleRequest(Request request, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            BlockPos pos = request.pos();
            boolean holding = player.getMainHandItem().getItem() instanceof MultimeterItem
                    || player.getOffhandItem().getItem() instanceof MultimeterItem;
            long now = level.getGameTime();
            Long last = LAST.get(player.getUUID());
            if (!holding || (last != null && now - last < MIN_INTERVAL_TICKS && now >= last)
                    || !level.isLoaded(pos)
                    || player.getEyePosition().distanceToSqr(pos.getCenter()) > MAX_DISTANCE * MAX_DISTANCE) {
                return;
            }
            LAST.put(player.getUUID(), now);
            PacketDistributor.sendToPlayer(player,
                    new Response(pos.immutable(), Optional.ofNullable(Readings.snapshot(level, pos))));
        });
    }

    static void handleResponse(Response response, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(response));
    }

    static void forget(UUID player) {
        LAST.remove(player);
    }
}
