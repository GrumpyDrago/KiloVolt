package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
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

    /**
     * Insulation class of the terminal on {@code side}. A conductor of a higher class doesn't fit it (an MV cable
     * won't go into an LV outlet or breaker); see {@link #fits}.
     */
    default VoltageClass terminalClass(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        return VoltageClass.LV;
    }

    /**
     * Where a cable led into {@code side} of this block enters it, in pixels up from the block's bottom; NaN (the
     * default) lets the cable pick a spot low on the face from the block's shape.
     */
    default float cableEntryHeight(BlockState state, Direction side) {
        return Float.NaN;
    }

    /** Whether the model already has glands or sockets where cables enter, so a cable draws none of its own. */
    default boolean hasCableEntries(BlockState state) {
        return false;
    }

    /**
     * A bare or insulated conductor (cable, insulator) rather than a device terminal. Conductors join each other
     * whatever their class: an LV cable touching an energised MV one is a fault, and flashes over.
     */
    default boolean isConductor() {
        return false;
    }

    /**
     * Whether a conductor of class {@code conductor} connects to {@code side} of the electrical block at
     * {@code pos}: it must accept that face, and be a conductor too or have a terminal of at least that class.
     * Mirrors the grid's link rule (GridManager.canLink), so what a cable draws is what it is joined to.
     */
    static boolean fits(VoltageClass conductor, BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        if (!(state.getBlock() instanceof ElectricalBlock e) || !e.connectsOn(state, side)) {
            return false;
        }
        return e.isConductor() || conductor.ordinal() <= e.terminalClass(level, pos, state, side).ordinal();
    }
}
