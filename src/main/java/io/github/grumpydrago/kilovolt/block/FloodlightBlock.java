package io.github.grumpydrago.kilovolt.block;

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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Floodlight on a yoke: aims the way you face when placing it; right-click tilts it down in 22.5° steps. It throws
 * its light up to {@link #REACH} blocks onto whatever it's aimed at.
 */
public class FloodlightBlock extends LightFixtureBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Tilt below horizontal: 0, 22.5 or 45 degrees. */
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, 2);
    /** How far it throws light, blocks. */
    public static final int REACH = 32;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public FloodlightBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(Fixture.FLOODLIGHT, properties, type);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TILT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, TILT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    public static String tiltDegrees(int tilt) {
        return tilt == 0 ? "0" : tilt == 1 ? "22.5" : "45";
    }

    /** Unit vector the beam points along. */
    public static Vec3 aim(BlockState state) {
        Direction f = state.getValue(FACING);
        double down = Math.toRadians(22.5 * state.getValue(TILT));
        return new Vec3(f.getStepX() * Math.cos(down), -Math.sin(down), f.getStepZ() * Math.cos(down));
    }
}
