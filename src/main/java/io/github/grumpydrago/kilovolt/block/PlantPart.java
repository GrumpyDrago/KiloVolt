package io.github.grumpydrago.kilovolt.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block that is part of a power station's structure (casing, port, terminal). While the station is formed and has
 * a whole-machine model, its controller draws the machine and sets {@link #FORMED} on every part: the part is then
 * not drawn and lets light and neighbouring faces through, but stays solid to walk on and keeps working (ports
 * still take fuel, the terminal still connects).
 */
public interface PlantPart {
    BooleanProperty FORMED = PlantControllerBlock.FORMED;

    static RenderShape renderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    static VoxelShape occlusion(BlockState state, VoxelShape normal) {
        return state.getValue(FORMED) ? Shapes.empty() : normal;
    }

    /** Shows or hides a part (does nothing to blocks that aren't parts). */
    static void setFormed(Level level, BlockPos pos, boolean formed) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof PlantPart && state.getValue(FORMED) != formed) {
            level.setBlock(pos, state.setValue(FORMED, formed), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
