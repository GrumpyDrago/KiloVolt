package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A cable segment. Connects on any side that touches another {@link ElectricalBlock}. The cable lies against one
 * surface of its block ({@link #SURFACE}: the floor, a wall or the ceiling, from the face clicked when placing it)
 * and bends round corners to meet cables lying on other surfaces (see {@link CableGeometry}).
 */
public class CableBlock extends Block implements EntityBlock, ElectricalBlock {
    public static final Map<Direction, BooleanProperty> PROPERTIES = PipeBlock.PROPERTY_BY_DIRECTION;
    /** The side of the block the cable lies against (DOWN = on the floor). */
    public static final DirectionProperty SURFACE = DirectionProperty.create("surface");

    private final CableSpec spec;
    /** Half the cable thickness in pixels (1/16 block), for the old centred shape; see {@link #section()}. */
    private final int radius;
    private final CableGeometry.Section section;
    /** Shapes by state and neighbour key (see {@link #neighbourKey}); read-only values, safe from any thread. */
    private final Map<Long, VoxelShape> shapes = new ConcurrentHashMap<>();

    public CableBlock(CableSpec spec, int radius, Properties properties) {
        super(properties);
        this.spec = spec;
        this.radius = radius;
        this.section = CableGeometry.section(spec.id());
        BlockState state = stateDefinition.any().setValue(SURFACE, Direction.DOWN);
        for (BooleanProperty p : PROPERTIES.values()) {
            state = state.setValue(p, false);
        }
        registerDefaultState(state);
    }

    public CableGeometry.Section section() {
        return section;
    }

    /** Bit {@code d.get3DDataValue()} set for each connected side. */
    public static int mask(BlockState state) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            if (state.getValue(PROPERTIES.get(d))) {
                mask |= 1 << d.get3DDataValue();
            }
        }
        return mask;
    }

    /**
     * What lies beyond each connected side, packed 6 bits a side: 0 = not a cable, else 1 + surface * 6 + cable
     * type. Enough to rebuild {@link #neighbours} without the level.
     */
    public static long neighbourKey(BlockGetter level, BlockPos pos, BlockState state) {
        long key = 0;
        for (Direction d : Direction.values()) {
            if (!state.getValue(PROPERTIES.get(d))) {
                continue;
            }
            BlockState next = level.getBlockState(pos.relative(d));
            if (next.getBlock() instanceof CableBlock other && next.hasProperty(SURFACE)) {
                int type = other.typeIndex();
                long code = 1 + next.getValue(SURFACE).get3DDataValue() * 6L + type;
                key |= code << (6 * d.get3DDataValue());
            }
        }
        return key;
    }

    private int typeIndex = -1;

    /** This cable's place in {@code KVBlocks.CABLES} (0..5). */
    public int typeIndex() {
        if (typeIndex < 0) {
            List<?> all = io.github.grumpydrago.kilovolt.registry.KVBlocks.CABLES.stream().map(b -> b.get()).toList();
            typeIndex = Math.max(0, all.indexOf(this));
        }
        return typeIndex;
    }

    public static CableGeometry.Neighbour[] neighbours(long key) {
        CableGeometry.Neighbour[] out = new CableGeometry.Neighbour[6];
        List<CableBlock> types = io.github.grumpydrago.kilovolt.registry.KVBlocks.CABLES.stream().map(b -> b.get())
                .toList();
        for (int i = 0; i < 6; i++) {
            int code = (int) ((key >>> (6 * i)) & 63);
            if (code == 0) {
                out[i] = CableGeometry.Neighbour.OTHER;
            } else {
                int surface = (code - 1) / 6;
                int type = (code - 1) % 6;
                float ry = type < types.size() ? types.get(type).section.ry() : 1f;
                out[i] = new CableGeometry.Neighbour(Direction.from3DDataValue(surface), ry);
            }
        }
        return out;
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
        builder.add(SURFACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Lie against the block clicked; clicking another cable carries on along its surface.
        Direction surface = context.getClickedFace().getOpposite();
        BlockState clicked = context.getLevel().getBlockState(context.getClickedPos().relative(surface));
        if (clicked.getBlock() instanceof CableBlock && clicked.hasProperty(SURFACE)) {
            surface = clicked.getValue(SURFACE);
        }
        BlockState state = defaultBlockState().setValue(SURFACE, surface);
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
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state.setValue(SURFACE, rotation.rotate(state.getValue(SURFACE)));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            out = out.setValue(PROPERTIES.get(rotation.rotate(d)), state.getValue(PROPERTIES.get(d)));
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state.setValue(SURFACE, mirror.mirror(state.getValue(SURFACE)));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            out = out.setValue(PROPERTIES.get(mirror.mirror(d)), state.getValue(PROPERTIES.get(d)));
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        long key = neighbourKey(level, pos, state);
        long cacheKey = ((long) Block.getId(state) << 36) ^ key;
        VoxelShape shape = shapes.get(cacheKey);
        if (shape == null) {
            shape = buildShape(state, key);
            shapes.put(cacheKey, shape);
        }
        return shape;
    }

    /** Boxes along the core and each arm's path (each leg of a bend boxed on its own). */
    private VoxelShape buildShape(BlockState state, long key) {
        Direction surface = state.getValue(SURFACE);
        float r = Math.max(section.rx(), section.ry());
        Vector3f k = CableGeometry.core(surface, section.ry());
        VoxelShape shape = box(k, k, r);
        for (CableGeometry.Arm arm : CableGeometry.arms(surface, section, mask(state), neighbours(key))) {
            List<Vector3f> path = arm.path();
            // a box per few samples keeps bends tight without hundreds of boxes
            int stride = Math.max(1, path.size() / 4);
            for (int i = 0; i < path.size() - 1; i += stride) {
                shape = Shapes.or(shape, box(path.get(i), path.get(Math.min(path.size() - 1, i + stride)), r));
            }
        }
        return shape.optimize();
    }

    private static VoxelShape box(Vector3f a, Vector3f b, float r) {
        return Shapes.box(clamp(Math.min(a.x, b.x) - r), clamp(Math.min(a.y, b.y) - r), clamp(Math.min(a.z, b.z) - r),
                clamp(Math.max(a.x, b.x) + r), clamp(Math.max(a.y, b.y) + r), clamp(Math.max(a.z, b.z) + r));
    }

    private static double clamp(float px) {
        return Math.max(0, Math.min(16, px)) / 16.0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return KVBlockEntities.CABLE.get().create(pos, state);
    }
}
