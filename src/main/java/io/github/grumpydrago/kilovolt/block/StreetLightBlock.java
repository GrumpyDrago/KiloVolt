package io.github.grumpydrago.kilovolt.block;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Street light head on its bracket arm: put it on the side of a pole or wall and it reaches out over the road
 * ({@link #FACING}). Its photocell lights it at dusk and puts it out at dawn, each head at a slightly different
 * moment, as real ones do. The light falls on the ground below it.
 */
public class StreetLightBlock extends LightFixtureBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** How far down it throws its light, blocks. */
    public static final int REACH = 20;
    /** Drawn facing north: arm from the south face out to the lantern. */
    static final AABB NORTH_BOX = new AABB(5, 8, 0, 11, 14, 16);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            SHAPES.put(d, MountedLightBlock.shape(NORTH_BOX, 0, MountedLightBlock.yRot(d, Direction.Axis.X)));
        }
    }

    public StreetLightBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(Fixture.STREET_LIGHT, properties, type);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face
                : context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}
