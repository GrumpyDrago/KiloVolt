package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.grid.LightBeams;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where a floodlight or street light's beam lands: an invisible, intangible light source that anything can be
 * placed over. It belongs to the fitting that put it there (see {@link LightBeams}) and checks every few seconds that
 * the fitting still wants it, removing itself if not (fitting gone, dark or unloaded, or after a restart).
 */
public class LightBeamBlock extends Block {
    public static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    /** Ticks between checks that its fitting still wants it. */
    public static final int CHECK_TICKS = 60;

    public LightBeamBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(LEVEL)));
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 15));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState old,
                           boolean moved) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, CHECK_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (LightBeams.wanted(level, pos)) {
            level.scheduleTick(pos, this, CHECK_TICKS);
        } else {
            level.removeBlock(pos, false);
        }
    }
}
