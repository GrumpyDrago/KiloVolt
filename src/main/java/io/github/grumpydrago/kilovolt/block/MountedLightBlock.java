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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fitting mounted on the face you click: a ceiling light hangs from the ceiling, a wall light sits on the wall.
 * {@link #FACING} points away from what it's mounted on (the way the light shines); {@link #AXIS} is the way a
 * batten runs on a floor or ceiling (on a wall it runs along the wall).
 */
public class MountedLightBlock extends LightFixtureBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    private final Map<Direction, VoxelShape[]> shapes = new EnumMap<>(Direction.class);

    /**
     * @param floorBox the fitting's box (px) when mounted on the floor, shining up; for a batten, running along X
     */
    public MountedLightBlock(Fixture fixture, AABB floorBox, Properties properties,
                             Supplier<? extends BlockEntityType<?>> type) {
        super(fixture, properties, type);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(AXIS, Direction.Axis.X));
        for (Direction facing : Direction.values()) {
            VoxelShape[] byAxis = new VoxelShape[2];
            for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
                byAxis[axis == Direction.Axis.X ? 0 : 1] = shape(floorBox, xRot(facing), yRot(facing, axis));
            }
            shapes.put(facing, byAxis);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(FACING, context.getClickedFace()).setValue(AXIS, axis);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING))[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1];
    }

    /** Model x rotation for a fitting drawn on the floor: up → the facing. */
    public static int xRot(Direction facing) {
        return switch (facing) {
            case UP -> 0;
            case DOWN -> 180;
            default -> 90;
        };
    }

    /** Model y rotation: walls turn to face out; floors and ceilings turn a batten onto its axis. */
    public static int yRot(Direction facing, Direction.Axis axis) {
        return switch (facing) {
            case UP, DOWN -> axis == Direction.Axis.Z ? 90 : 0;
            case NORTH -> 0;
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
        };
    }

    /** A floor box (px) turned the way a blockstate's x then y rotation turns its model. */
    static VoxelShape shape(AABB px, int xRot, int yRot) {
        double[][] corners = {{px.minX, px.minY, px.minZ}, {px.maxX, px.maxY, px.maxZ}};
        double minX = 16, minY = 16, minZ = 16, maxX = 0, maxY = 0, maxZ = 0;
        for (double[] c : corners) {
            double x = c[0] - 8, y = c[1] - 8, z = c[2] - 8;
            for (int i = 0; i < xRot / 90; i++) { // about X: up → north
                double ny = z, nz = -y;
                y = ny;
                z = nz;
            }
            for (int i = 0; i < yRot / 90; i++) { // about Y, clockwise from above: north → east
                double nx = -z, nz = x;
                x = nx;
                z = nz;
            }
            minX = Math.min(minX, x + 8);
            maxX = Math.max(maxX, x + 8);
            minY = Math.min(minY, y + 8);
            maxY = Math.max(maxY, y + 8);
            minZ = Math.min(minZ, z + 8);
            maxZ = Math.max(maxZ, z + 8);
        }
        return Shapes.box(minX / 16, minY / 16, minZ / 16, maxX / 16, maxY / 16, maxZ / 16);
    }
}
