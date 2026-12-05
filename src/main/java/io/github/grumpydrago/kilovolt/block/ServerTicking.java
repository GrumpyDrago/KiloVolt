package io.github.grumpydrago.kilovolt.block;

import net.minecraft.server.level.ServerLevel;

/** Block entities that need a server-side tick. */
public interface ServerTicking {
    void serverTick(ServerLevel level);
}
