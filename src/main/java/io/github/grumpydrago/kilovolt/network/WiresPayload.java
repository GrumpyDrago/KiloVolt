package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import io.netty.buffer.ByteBuf;

/**
 * Server → client: overhead wires near the player (see {@link WireSync}), for rendering.
 * {@code replace = true} sends the full list (login / dimension change); otherwise it's a delta.
 */
public record WiresPayload(boolean replace, List<WireView> added, List<WireView> removed)
        implements CustomPacketPayload {

    public static final Type<WiresPayload> TYPE = new Type<>(KiloVolt.id("wires"));

    /** What the client needs to draw a wire. */
    public record WireView(BlockPos a, BlockPos b, String specId) {
        public static final StreamCodec<ByteBuf, WireView> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, WireView::a,
                BlockPos.STREAM_CODEC, WireView::b,
                ByteBufCodecs.STRING_UTF8, WireView::specId,
                WireView::new);

        static WireView of(OverheadWires.Wire wire) {
            return new WireView(wire.a(), wire.b(), wire.specId());
        }
    }

    private static final StreamCodec<ByteBuf, List<WireView>> LIST =
            WireView.STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final StreamCodec<ByteBuf, WiresPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, WiresPayload::replace,
            LIST, WiresPayload::added,
            LIST, WiresPayload::removed,
            WiresPayload::new);

    /** Wires per packet: keeps every packet far below the client's 1 MiB limit however big the network. */
    public static final int BATCH = 2048;

    /** The full list as one or more packets: the first replaces the client's list, the rest add to it. */
    public static List<WiresPayload> full(Collection<OverheadWires.Wire> wires) {
        List<WireView> views = wires.stream().map(WireView::of).toList();
        List<WiresPayload> out = new java.util.ArrayList<>();
        for (int from = 0; from == 0 || from < views.size(); from += BATCH) {
            List<WireView> part = views.subList(from, Math.min(views.size(), from + BATCH));
            out.add(new WiresPayload(from == 0, List.copyOf(part), List.of()));
        }
        return out;
    }

    /** Additions and removals as one or more packets (none if both are empty). */
    public static List<WiresPayload> delta(Collection<OverheadWires.Wire> added,
                                           Collection<OverheadWires.Wire> removed) {
        List<WiresPayload> out = new java.util.ArrayList<>();
        List<WireView> gone = removed.stream().map(WireView::of).toList();
        for (int from = 0; from < gone.size(); from += BATCH) {
            out.add(new WiresPayload(false, List.of(), List.copyOf(gone.subList(from, Math.min(gone.size(), from + BATCH)))));
        }
        List<WireView> views = added.stream().map(WireView::of).toList();
        for (int from = 0; from < views.size(); from += BATCH) {
            out.add(new WiresPayload(false, List.copyOf(views.subList(from, Math.min(views.size(), from + BATCH))), List.of()));
        }
        return out;
    }

    public static WiresPayload added(OverheadWires.Wire wire) {
        return new WiresPayload(false, List.of(WireView.of(wire)), List.of());
    }

    public static WiresPayload removed(Collection<OverheadWires.Wire> wires) {
        return new WiresPayload(false, List.of(), wires.stream().map(WireView::of).toList());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
