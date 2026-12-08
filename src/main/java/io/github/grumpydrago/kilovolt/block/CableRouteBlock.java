package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.item.CableBlockItem;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A block that carries several <em>independent</em> circuits: cable tray, trench, catwalk or conduit.
 * Each slot is its own grid node and only connects to the same slot in neighbouring route blocks
 * (or to a {@link JunctionBoxBlock} tapping that slot).
 *
 * <p>Neighbouring routes join up into corners, T-junctions and crossings (each slot still only meets the same
 * slot). Right-click with a cable to lay it in the lane clicked on (or the next free one); sneak-right-click with
 * an empty hand to take out the cable clicked on (the last one laid, where they can't be seen); right-click with
 * an empty hand to list the contents.
 */
public class CableRouteBlock extends Block implements EntityBlock {
    public static final int MAX_SLOTS = 4;
    public static final List<EnumProperty<RouteCable>> SLOTS = List.of(
            EnumProperty.create("slot0", RouteCable.class), EnumProperty.create("slot1", RouteCable.class),
            EnumProperty.create("slot2", RouteCable.class), EnumProperty.create("slot3", RouteCable.class));
    /** The four sides, clockwise from north: the order arm models and boxes are rotated in. */
    public static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    /**
     * Where each slot's cable lies across the run, in pixels: at x = LANE[s] on the north and south arms and at
     * z = LANE[s] on the east and west ones, so every arm's lane for a slot meets at (LANE[s], LANE[s]).
     */
    public static final double[] LANE = {3.5, 6.5, 9.5, 12.5};

    /** One box of a route's model and shape, in pixels, with its texture. */
    public record Part(String texture, double x0, double y0, double z0, double x1, double y1, double z1) {
        /** Turned clockwise (seen from above) a number of quarter turns about the block's centre. */
        public Part turned(int quarters) {
            Part p = this;
            for (int i = 0; i < (quarters & 3); i++) {
                p = new Part(p.texture, 16 - p.z1, p.y0, p.x0, 16 - p.z0, p.y1, p.x1);
            }
            return p;
        }

        VoxelShape shape() {
            return Block.box(x0, y0, z0, x1, y1, z1);
        }
    }

    /**
     * Route types. The geometry is drawn for the north side and turned for the others: {@code always} is drawn in
     * every state, {@code arm} on each side the route continues to, {@code edge} on each side it doesn't (a tray
     * wall), {@code corner} between two sides it continues to (the post where two tray walls end).
     */
    public enum Kind {
        TRAY(4, true, 1, false, List.of(new Part("cable_tray", 0, 0, 0, 16, 1, 16)),
                new Part("cable_tray", 0.8, 0, 0, 15.2, 1, 8),
                new Part("cable_tray", 0, 1, 0, 16, 4, 1), new Part("cable_tray", 15, 1, 0, 16, 4, 1)),
        TRENCH(4, false, 0, true, List.of(new Part("cable_trench", 0, 0, 0, 16, 15, 16)), null, null, null),
        CATWALK(4, true, 10, true, List.of(new Part("catwalk", 0, 13, 0, 16, 16, 16),
                new Part("cable_tray", 0, 9, 0, 16, 10, 16)), new Part("cable_tray", 0.8, 9, 0, 15.2, 10, 8),
                new Part("cable_tray", 0, 9, 0, 16, 13, 1), new Part("cable_tray", 15, 9, 0, 16, 13, 1)),
        CONDUIT(2, false, 0, true, List.of(new Part("conduit", 5, 5, 5, 11, 11, 11)),
                new Part("conduit", 5, 5, 0, 11, 11, 5), null, null);

        public final int capacity;
        /** Whether the cables are drawn (open tray) or hidden (trench lid, conduit pipe). */
        public final boolean showsCables;
        /** Height (pixels) the cables lie at, for visible routes. */
        public final double cableFloor;
        /**
         * Whether the fixed parts have a model of their own. The tray's floor doesn't: its rungs come with the arms,
         * so they always run across the cables whichever way the tray turns (the floor box is still its shape).
         */
        public final boolean drawsAlways;
        public final List<Part> always;
        public final @Nullable Part arm;
        public final @Nullable Part edge;
        public final @Nullable Part corner;

        Kind(int capacity, boolean showsCables, double cableFloor, boolean drawsAlways, List<Part> always,
             @Nullable Part arm, @Nullable Part edge, @Nullable Part corner) {
            this.capacity = capacity;
            this.showsCables = showsCables;
            this.cableFloor = cableFloor;
            this.drawsAlways = drawsAlways;
            this.always = always;
            this.arm = arm;
            this.edge = edge;
            this.corner = corner;
        }

        /** Every box drawn for a set of arms (bit i set: the route continues to {@code SIDES.get(i)}). */
        public List<Part> parts(int arms) {
            List<Part> out = new ArrayList<>(always);
            for (int i = 0; i < 4; i++) {
                boolean here = (arms & (1 << i)) != 0;
                boolean next = (arms & (1 << ((i + 1) & 3))) != 0;
                if (here && arm != null) {
                    out.add(arm.turned(i));
                }
                if (!here && edge != null) {
                    out.add(edge.turned(i));
                }
                if (here && next && corner != null) {
                    out.add(corner.turned(i));
                }
            }
            return out;
        }
    }

    private final Kind kind;
    private final VoxelShape[] shapes = new VoxelShape[16];

    public CableRouteBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        BlockState state = straight(stateDefinition.any(), Direction.Axis.Z);
        for (EnumProperty<RouteCable> slot : SLOTS) {
            state = state.setValue(slot, RouteCable.NONE);
        }
        registerDefaultState(state);
        for (int arms = 0; arms < 16; arms++) {
            VoxelShape shape = Shapes.empty();
            for (Part part : kind.parts(arms)) {
                shape = Shapes.or(shape, part.shape());
            }
            shapes[arms] = shape.optimize();
        }
    }

    public Kind kind() {
        return kind;
    }

    public static BooleanProperty arm(Direction side) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
    }

    /** The state with arms along one axis only: a straight run. */
    public static BlockState straight(BlockState state, Direction.Axis axis) {
        for (Direction side : SIDES) {
            state = state.setValue(arm(side), side.getAxis() == axis);
        }
        return state;
    }

    /** Bit i set where the route continues to {@code SIDES.get(i)}. */
    public static int arms(BlockState state) {
        int arms = 0;
        for (int i = 0; i < 4; i++) {
            if (state.getValue(arm(SIDES.get(i)))) {
                arms |= 1 << i;
            }
        }
        return arms;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.forEach(side -> builder.add(arm(side)));
        SLOTS.forEach(builder::add);
    }

    /*
     * Joining up. Two routes are joined (and their slots connected) only where each has an arm towards the other,
     * so runs laid side by side or stacked stay separate. A new piece joins the routes ahead of and behind it
     * (along the way the player faces), any route whose arm already points at it, and junction boxes and
     * distribution boards next to it. Its neighbours then turn an arm towards it if it points at them, dropping
     * an arm that leads nowhere (so the end of a run becomes a corner or a T).
     */

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getHorizontalDirection().getAxis();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        int arms = 0;
        for (int i = 0; i < 4; i++) {
            Direction side = SIDES.get(i);
            BlockState next = level.getBlockState(pos.relative(side));
            if (feeds(next, side) || next.getBlock() instanceof CableRouteBlock
                    && (side.getAxis() == axis || next.getValue(arm(side.getOpposite())))) {
                arms |= 1 << i;
            }
        }
        if (arms == 0) {
            return straight(defaultBlockState(), axis);
        }
        return withArms(defaultBlockState(), arms == (arms & -arms) ? arms | opposite(arms) : arms);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis().isVertical()) {
            return state;
        }
        int arms = arms(state);
        if (leadsTo(neighbour, direction)) {
            arms |= 1 << SIDES.indexOf(direction);
        }
        int real = 0;
        for (int i = 0; i < 4; i++) {
            Direction side = SIDES.get(i);
            if ((arms & (1 << i)) != 0 && leadsTo(level.getBlockState(pos.relative(side)), side)) {
                real |= 1 << i;
            }
        }
        if (Integer.bitCount(real) >= 2) {
            arms = real;
        } else if (real != 0) {
            arms = real | opposite(real); // the end of a run: straight on
        } // else nothing joined: a lone piece keeps its shape
        return withArms(state, arms);
    }

    /** Whether an arm from a route towards {@code next} (on its {@code side}) is joined to something. */
    private static boolean leadsTo(BlockState next, Direction side) {
        return feeds(next, side) || next.getBlock() instanceof CableRouteBlock
                && next.getValue(arm(side.getOpposite()));
    }

    /** A junction box, or a distribution board facing this way with anything but its supply side. */
    private static boolean feeds(BlockState next, Direction side) {
        if (next.getBlock() instanceof JunctionBoxBlock) {
            return true;
        }
        return next.getBlock() instanceof DistributionBoardBlock
                && side.getOpposite() != next.getValue(DistributionBoardBlock.FACING).getOpposite();
    }

    /** The arm bit opposite a single arm bit. */
    private static int opposite(int bit) {
        return Integer.numberOfTrailingZeros(bit) < 2 ? bit << 2 : bit >> 2;
    }

    private static BlockState withArms(BlockState state, int arms) {
        for (int i = 0; i < 4; i++) {
            state = state.setValue(arm(SIDES.get(i)), (arms & (1 << i)) != 0);
        }
        return state;
    }

    /** The grid faces a slot connects through: its arms, and up and down (for junction boxes above or below). */
    public static int faces(BlockState state) {
        int faces = io.github.grumpydrago.kilovolt.grid.ElectricalNode.face(Direction.UP)
                | io.github.grumpydrago.kilovolt.grid.ElectricalNode.face(Direction.DOWN);
        for (Direction side : SIDES) {
            if (state.getValue(arm(side))) {
                faces |= io.github.grumpydrago.kilovolt.grid.ElectricalNode.face(side);
            }
        }
        return faces;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        for (Direction side : SIDES) {
            out = out.setValue(arm(rotation.rotate(side)), state.getValue(arm(side)));
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction side : SIDES) {
            out = out.setValue(arm(mirror.mirror(side)), state.getValue(arm(side)));
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[arms(state)];
    }

    /** Cable in each slot (NONE if empty). */
    public static RouteCable cableIn(BlockState state, int slot) {
        return state.getValue(SLOTS.get(slot));
    }

    public static int occupied(BlockState state) {
        int n = 0;
        for (EnumProperty<RouteCable> slot : SLOTS) {
            if (state.getValue(slot) != RouteCable.NONE) {
                n++;
            }
        }
        return n;
    }

    /**
     * How far (pixels, across the floor) a point is from a slot's cable: its lane on each arm runs from that
     * side's edge to the point where the lanes meet.
     */
    public static double laneDistance(BlockState state, int slot, double px, double pz) {
        double c = LANE[slot];
        double best = Double.MAX_VALUE;
        for (Direction side : SIDES) {
            if (!state.getValue(arm(side))) {
                continue;
            }
            double d = switch (side) {
                case NORTH -> Math.hypot(px - c, Math.max(0, pz - c));
                case SOUTH -> Math.hypot(px - c, Math.max(0, c - pz));
                case WEST -> Math.hypot(pz - c, Math.max(0, px - c));
                default -> Math.hypot(pz - c, Math.max(0, c - px));
            };
            best = Math.min(best, d);
        }
        return best;
    }

    /**
     * The slot whose cable is nearest where the block was clicked, among those {@code wanted} accepts; -1 if none
     * does, or the cables aren't visible (they can't be aimed at).
     */
    public int aimedSlot(BlockState state, BlockPos pos, Vec3 hit, java.util.function.IntPredicate wanted) {
        if (!kind.showsCables) {
            return -1;
        }
        double px = (hit.x - pos.getX()) * 16;
        double pz = (hit.z - pos.getZ()) * 16;
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int slot = 0; slot < kind.capacity; slot++) {
            double d = laneDistance(state, slot, px, pz);
            if (wanted.test(slot) && d < bestDistance) {
                best = slot;
                bestDistance = d;
            }
        }
        return best;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof CableBlockItem cableItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        RouteCable cable = RouteCable.of(cableItem.spec());
        if (cable == RouteCable.NONE) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // The lane clicked on if it's free, else the first free one.
        int aimed = aimedSlot(state, pos, hit.getLocation(), s -> true);
        int slot = aimed >= 0 && cableIn(state, aimed) == RouteCable.NONE ? aimed : -1;
        for (int s = 0; s < kind.capacity && slot < 0; s++) {
            if (cableIn(state, s) == RouteCable.NONE) {
                slot = s;
            }
        }
        if (slot < 0) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.kilovolt.route_full"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(SLOTS.get(slot), cable), Block.UPDATE_ALL);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 1f);
            player.displayClientMessage(Component.translatable("message.kilovolt.route_added",
                    slot + 1, kind.capacity), true);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                server.getServer().execute(() -> io.github.grumpydrago.kilovolt.grid.ProtectionCheck
                        .warnAround(server, pos, player));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            // The cable clicked on; in a closed route (can't see them) the last one laid.
            int slot = aimedSlot(state, pos, hit.getLocation(), s -> cableIn(state, s) != RouteCable.NONE);
            for (int s = kind.capacity - 1; s >= 0 && slot < 0; s--) {
                if (cableIn(state, s) != RouteCable.NONE) {
                    slot = s;
                }
            }
            if (slot < 0) {
                return InteractionResult.PASS;
            }
            RouteCable cable = cableIn(state, slot);
            level.setBlock(pos, state.setValue(SLOTS.get(slot), RouteCable.NONE), Block.UPDATE_ALL);
            ItemStack item = itemFor(cable);
            if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1f, 1f);
            player.displayClientMessage(Component.translatable("message.kilovolt.route_removed", slot + 1), true);
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.translatable("message.kilovolt.route_contents",
                occupied(state), kind.capacity), true);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            for (int slot = 0; slot < MAX_SLOTS; slot++) {
                RouteCable cable = cableIn(state, slot);
                if (cable != RouteCable.NONE) {
                    popResource(level, pos, itemFor(cable));
                }
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    private static ItemStack itemFor(RouteCable cable) {
        CableSpec spec = cable.spec();
        return spec == null ? ItemStack.EMPTY : new ItemStack(CableBlockItem.forSpec(spec));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return KVBlockEntities.CABLE_ROUTE.get().create(pos, state);
    }
}
