package io.github.grumpydrago.kilovolt.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marker for blocks that join the KiloVolt grid. Cables visually connect to any neighbouring block
 * implementing this, on the faces it {@linkplain #connectsOn accepts}.
 */
public interface ElectricalBlock {
    /** Whether a cable touching {@code side} of this block connects. Devices with terminals restrict this. */
    default boolean connectsOn(BlockState state, Direction side) {
        return true;
    }
}
