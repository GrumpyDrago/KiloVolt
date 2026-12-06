package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A cable segment. Connects on any side that touches another {@link ElectricalBlock}. */
public class CableBlock extends Block implements EntityBlock, ElectricalBlock {
    public static final Map<Direction, BooleanProperty> PROPERTIES = PipeBlock.PROPERTY_BY_DIRECTION;

    private final CableSpec spec;
    /** Half the cable thickness in pixels (1/16 block). */
    private final int radius;
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public CableBlock(CableSpec spec, int radius, Properties properties) {
        super(properties);
        this.spec = spec;
        this.radius = radius;
        BlockState state = stateDefinition.any();
        for (BooleanProperty p : PROPERTIES.values()) {
            state = state.setValue(p, false);
        }
        registerDefaultState(state);
        // All 64 connection states, computed once; read-only afterwards so safe from any thread.
        for (BlockState s : stateDefinition.getPossibleStates()) {
            shapes.put(s, buildShape(s));
        }
    }

    public CableSpec spec() {
        return spec;
    }

    public int radius() {
        return radius;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        PROPERTIES.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction dir : Direction.values()) {
            BlockPos neighbour = context.getClickedPos().relative(dir);
            state = state.setValue(PROPERTIES.get(dir),
                    connectsTo(context.getLevel(), neighbour, context.getLevel().getBlockState(neighbour), dir));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(PROPERTIES.get(dir), connectsTo(level, neighbourPos, neighbour, dir));
    }

    /** @param dir from this cable towards the neighbour */
    private boolean connectsTo(BlockGetter level, BlockPos neighbourPos, BlockState neighbour, Direction dir) {
        return ElectricalBlock.fits(spec.voltageClass(), level, neighbourPos, neighbour, dir.getOpposite());
    }

    @Override
    public boolean isConductor() {
        return true;
    }

    @Override
    public io.github.grumpydrago.kilovolt.sim.VoltageClass terminalClass(BlockGetter level, BlockPos pos,
                                                                       BlockState state, Direction side) {
        return spec.voltageClass();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = shapes.get(state);
        return shape != null ? shape : buildShape(state);
    }

    private VoxelShape buildShape(BlockState state) {
        double lo = (8 - radius) / 16.0;
        double hi = (8 + radius) / 16.0;
        VoxelShape shape = Shapes.box(lo, lo, lo, hi, hi, hi);
        for (Direction dir : Direction.values()) {
            if (!state.getValue(PROPERTIES.get(dir))) {
                continue;
            }
            double x0 = lo, y0 = lo, z0 = lo, x1 = hi, y1 = hi, z1 = hi;
            switch (dir) {
                case DOWN -> y0 = 0;
                case UP -> y1 = 1;
                case NORTH -> z0 = 0;
                case SOUTH -> z1 = 1;
                case WEST -> x0 = 0;
                case EAST -> x1 = 1;
            }
            shape = Shapes.or(shape, Shapes.box(x0, y0, z0, x1, y1, z1));
        }
        return shape.optimize();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return KVBlockEntities.CABLE.get().create(pos, state);
    }
}
