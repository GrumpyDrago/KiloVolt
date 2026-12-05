package io.github.grumpydrago.kilovolt.network;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side copy of the overhead wires in the current dimension. Contains no client-only classes,
 * so it is safe to reference from common code; the renderer lives in {@code client/}.
 */
public final class ClientWires {
    private static final Set<WiresPayload.WireView> WIRES = new LinkedHashSet<>();
    private static volatile List<WiresPayload.WireView> snapshot = List.of();

    private ClientWires() {}

    /** Wires to draw. Immutable snapshot, safe to iterate while rendering. */
    public static List<WiresPayload.WireView> all() {
        return snapshot;
    }

    public static void clear() {
        synchronized (WIRES) {
            WIRES.clear();
            snapshot = List.of();
        }
    }

    static void handle(WiresPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            synchronized (WIRES) {
                if (payload.replace()) {
                    WIRES.clear();
                }
                payload.removed().forEach(WIRES::remove);
                WIRES.addAll(payload.added());
                snapshot = List.copyOf(WIRES);
            }
        });
    }
}
