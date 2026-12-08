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
    /** Shapes by state and neighbours (see {@link #neighbours}); read-only values, safe from any thread. */
    private final Map<ShapeKey, VoxelShape> shapes = new ConcurrentHashMap<>();

    private record ShapeKey(BlockState state, List<CableGeometry.Neighbour> neighbours) {}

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
     * What lies beyond each side (indexed by {@code Direction.get3DDataValue()}): for connected sides, the cable
     * there and the surface it lies on, or the device there with where its surface is and where cables enter it.
     * Values are rounded to half pixels so equal layouts share a cached mesh and shape.
     */
    public static List<CableGeometry.Neighbour> neighbours(BlockGetter level, BlockPos pos, BlockState state) {
        CableGeometry.Neighbour[] out = new CableGeometry.Neighbour[6];
        Direction surface = state.hasProperty(SURFACE) ? state.getValue(SURFACE) : Direction.DOWN;
        for (Direction d : Direction.values()) {
            out[d.get3DDataValue()] = CableGeometry.Neighbour.OTHER;
            if (!state.hasProperty(PROPERTIES.get(d)) || !state.getValue(PROPERTIES.get(d))) {
                continue;
            }
            BlockPos at = pos.relative(d);
            BlockState next = level.getBlockState(at);
            if (next.getBlock() instanceof CableBlock other && next.hasProperty(SURFACE)) {
                out[d.get3DDataValue()] = CableGeometry.Neighbour.cable(next.getValue(SURFACE), other.section.ry());
            } else if (next.getBlock() instanceof ElectricalBlock device) {
                out[d.get3DDataValue()] = deviceEntry(level, at, next, device, d, surface, state);
            }
        }
        return List.of(out);
    }

    /** Where a cable on {@code surface} running out through {@code side} enters the device there. */
    private static CableGeometry.Neighbour deviceEntry(BlockGetter level, BlockPos at, BlockState next,
                                                       ElectricalBlock device, Direction side, Direction surface,
                                                       BlockState cable) {
        VoxelShape shape = next.getShape(level, at);
        if (shape.isEmpty()) {
            shape = Shapes.block();
        }
        Direction.Axis axis = side.getAxis();
        float inset = side.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? (float) shape.min(axis) * 16 : 16 - (float) shape.max(axis) * 16;
        inset = half(Math.max(0, Math.min(8, inset)));
        float ry = cable.getBlock() instanceof CableBlock c ? c.section.ry() : 1;
        Vector3f entry = new Vector3f(8, 8, 8);
        for (Direction.Axis a : Direction.Axis.values()) {
            if (a == axis) {
                continue;
            }
            float lo = (float) shape.min(a) * 16;
            float hi = (float) shape.max(a) * 16;
            float v;
            if (a == Direction.Axis.Y) {
                v = device.cableEntryHeight(next, side.getOpposite());
                if (Float.isNaN(v)) { // low on the face (high for a ceiling cable), clear of the bottom edge
                    float in = Math.min(4.5f, (hi - lo) / 2);
                    v = surface == Direction.UP ? hi - in : lo + in;
                }
            } else {
                v = (lo + hi) / 2;
            }
            entry.setComponent(a.ordinal(), half(Math.max(ry + 0.2f, Math.min(16 - ry - 0.2f, v))));
        }
        return CableGeometry.Neighbour.device(inset, entry, device.hasCableEntries(next));
    }

    private static float half(float px) {
        return Math.round(px * 2) / 2f;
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
        ShapeKey key = new ShapeKey(state, neighbours(level, pos, state));
        VoxelShape shape = shapes.get(key);
        if (shape == null) {
            shape = buildShape(state, key.neighbours());
            shapes.put(key, shape);
        }
        return shape;
    }

    /** Boxes along the core and each arm's path (each leg of a bend boxed on its own). */
    private VoxelShape buildShape(BlockState state, List<CableGeometry.Neighbour> neighbours) {
        Direction surface = state.getValue(SURFACE);
        float r = Math.max(section.rx(), section.ry());
        Vector3f k = CableGeometry.core(surface, section.ry());
        VoxelShape shape = box(k, k, r);
        for (CableGeometry.Arm arm : CableGeometry.arms(surface, section, mask(state),
                neighbours.toArray(CableGeometry.Neighbour[]::new))) {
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
        double x0 = clamp(Math.min(a.x, b.x) - r), x1 = clamp(Math.max(a.x, b.x) + r);
        double y0 = clamp(Math.min(a.y, b.y) - r), y1 = clamp(Math.max(a.y, b.y) + r);
        double z0 = clamp(Math.min(a.z, b.z) - r), z1 = clamp(Math.max(a.z, b.z) + r);
        if (x1 - x0 < 1e-4 || y1 - y0 < 1e-4 || z1 - z0 < 1e-4) {
            return Shapes.empty(); // wholly in the next block (the run into a device)
        }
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
