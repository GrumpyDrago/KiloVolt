package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.item.CableBlockItem;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A block that carries several <em>independent</em> circuits: cable tray, trench, catwalk or conduit.
 * Each slot is its own grid node and only connects to the same slot in neighbouring route blocks
 * (or to a {@link JunctionBoxBlock} tapping that slot).
 *
 * <p>Right-click with a cable to lay it in the next free slot; sneak-right-click with an empty hand to
 * take the last one out; right-click with an empty hand to list the contents.
 */
public class CableRouteBlock extends Block implements EntityBlock {
    public static final int MAX_SLOTS = 4;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final List<EnumProperty<RouteCable>> SLOTS = List.of(
            EnumProperty.create("slot0", RouteCable.class), EnumProperty.create("slot1", RouteCable.class),
            EnumProperty.create("slot2", RouteCable.class), EnumProperty.create("slot3", RouteCable.class));

    /** Route types. Shapes are given for a run along Z; X runs swap x and z. */
    public enum Kind {
        TRAY(4, true, 1, new double[][] {{0, 0, 0, 16, 1, 16}, {0, 0, 0, 1, 4, 16}, {15, 0, 0, 16, 4, 16}}),
        TRENCH(4, false, 0, new double[][] {{0, 0, 0, 16, 15, 16}}),
        CATWALK(4, true, 10, new double[][] {{0, 13, 0, 16, 16, 16}, {1, 9, 0, 15, 10, 16}}),
        CONDUIT(2, false, 0, new double[][] {{5, 5, 0, 11, 11, 16}});

        public final int capacity;
        /** Whether the cables are drawn (open tray) or hidden (trench lid, conduit pipe). */
        public final boolean showsCables;
        /** Height (pixels) the cables lie at, for visible routes. */
        public final double cableFloor;
        final double[][] boxes;

        Kind(int capacity, boolean showsCables, double cableFloor, double[][] boxes) {
            this.capacity = capacity;
            this.showsCables = showsCables;
            this.cableFloor = cableFloor;
            this.boxes = boxes;
        }
    }

    private final Kind kind;
    private final Map<Direction.Axis, VoxelShape> shapes = new HashMap<>();

    public CableRouteBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        BlockState state = stateDefinition.any().setValue(AXIS, Direction.Axis.Z);
        for (EnumProperty<RouteCable> slot : SLOTS) {
            state = state.setValue(slot, RouteCable.NONE);
        }
        registerDefaultState(state);
        for (Direction.Axis axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : kind.boxes) {
                shape = Shapes.or(shape, axis == Direction.Axis.Z
                        ? Block.box(b[0], b[1], b[2], b[3], b[4], b[5])
                        : Block.box(b[2], b[1], b[0], b[5], b[4], b[3]));
            }
            shapes.put(axis, shape.optimize());
        }
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
        SLOTS.forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(AXIS, axis == Direction.Axis.Y ? Direction.Axis.Z : axis);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(AXIS));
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
        for (int slot = 0; slot < kind.capacity; slot++) {
            if (cableIn(state, slot) == RouteCable.NONE) {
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
        }
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.kilovolt.route_full"), true);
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
            for (int slot = kind.capacity - 1; slot >= 0; slot--) {
                RouteCable cable = cableIn(state, slot);
                if (cable != RouteCable.NONE) {
                    level.setBlock(pos, state.setValue(SLOTS.get(slot), RouteCable.NONE), Block.UPDATE_ALL);
                    ItemStack item = itemFor(cable);
                    if (!player.getInventory().add(item)) {
                        player.drop(item, false);
                    }
                    level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1f, 1f);
                    return InteractionResult.CONSUME;
                }
            }
            return InteractionResult.PASS;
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
