package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import io.github.grumpydrago.kilovolt.item.WireCoilItem;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An insulator that overhead wires attach to. Place it on any face (e.g. the top of a utility pole or the
 * end of a tower cross-arm); it also joins the grid like any device, so cables touching it connect.
 * Each voltage class has its own insulator (LV spool, MV pin insulator, HV insulator string) and only takes
 * wire of that class. Breaking it removes its wires and drops the cable they used.
 */
public class ConnectorBlock extends DeviceBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    /** Geometry per class, for an up-facing insulator, in pixels: stem half-width, height, shed y positions. */
    public enum Style {
        LV(2, 8, new float[] {5}),
        MV(1.5f, 12, new float[] {4, 7, 10}),
        HV(1, 16, new float[] {3, 6, 9, 12, 15});

        public final float stemHalf;
        public final float height;
        public final float[] sheds;

        Style(float stemHalf, float height, float[] sheds) {
            this.stemHalf = stemHalf;
            this.height = height;
            this.sheds = sheds;
        }

        public static Style of(VoltageClass c) {
            return values()[c.ordinal()];
        }
    }

    private final VoltageClass voltageClass;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    @Override
    public boolean isConductor() {
        return true;
    }

    @Override
    public VoltageClass terminalClass(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos,
                                      BlockState state, Direction side) {
        return voltageClass;
    }

    public ConnectorBlock(VoltageClass voltageClass, Properties properties,
                          Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.voltageClass = voltageClass;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
        Style style = Style.of(voltageClass);
        for (Direction d : Direction.values()) {
            float lo = 8 - style.stemHalf;
            float hi = 8 + style.stemHalf;
            VoxelShape shape = box(d, lo, 0, lo, hi, style.height, hi);
            for (float y : style.sheds) {
                shape = Shapes.or(shape, box(d, 5, y, 5, 11, y + 1.5f, 11));
            }
            shapes.put(d, shape.optimize());
        }
    }

    public VoltageClass voltageClass() {
        return voltageClass;
    }

    /** How far beyond the block centre (in blocks) wires attach, along {@link #FACING}. */
    public double attachOffset() {
        return Math.max(0.3, Style.of(voltageClass).height / 16.0 - 0.55);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    /** A creative player breaking it gets no cable back: take its wires down first, without a refund. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state,
                                       net.minecraft.world.entity.player.Player player) {
        if (player.getAbilities().instabuild && level instanceof ServerLevel server) {
            OverheadLines.disconnectAll(server, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            for (OverheadWires.Wire wire : OverheadLines.disconnectAll(server, pos)) {
                int refund = OverheadLines.cost(wire.a(), wire.b());
                while (refund > 0) {
                    int n = Math.min(refund, 64);
                    popResource(level, pos, new ItemStack(WireCoilItem.forSpec(wire.spec()), n));
                    refund -= n;
                }
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** A box defined for an "up"-facing connector, rotated to face {@code d}. Coordinates in pixels. */
    private static VoxelShape box(Direction d, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (d) {
            case UP -> Block.box(x0, y0, z0, x1, y1, z1);
            case DOWN -> Block.box(x0, 16 - y1, z0, x1, 16 - y0, z1);
            case NORTH -> Block.box(x0, z0, 16 - y1, x1, z1, 16 - y0);
            case SOUTH -> Block.box(x0, z0, y0, x1, z1, y1);
            case WEST -> Block.box(16 - y1, x0, z0, 16 - y0, x1, z1);
            case EAST -> Block.box(y0, x0, z0, y1, x1, z1);
        };
    }
}
