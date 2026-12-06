package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Consumer unit / distribution board with {@value #WAYS} ways. The supply comes in through the back; way N
 * feeds slot N of an adjacent cable route (tray, trench, catwalk, conduit) or a junction box tapping N, on any
 * other face. Each way holds one MCB: click a way's column on the front with an MCB to fit it, with an empty
 * hand to switch it (or reset it after a trip), and sneak-click with an empty hand to take it out.
 */
public class DistributionBoardBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final int WAYS = 4;
    /** The front (where the breakers are); the supply enters through the opposite face. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final List<EnumProperty<WayState>> WAY_STATES = List.of(
            EnumProperty.create("way0", WayState.class), EnumProperty.create("way1", WayState.class),
            EnumProperty.create("way2", WayState.class), EnumProperty.create("way3", WayState.class));

    public DistributionBoardBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH);
        for (EnumProperty<WayState> way : WAY_STATES) {
            state = state.setValue(way, WayState.EMPTY);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        WAY_STATES.forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Only the supply side takes ordinary cable; the ways feed cable routes. */
    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        return side == state.getValue(FACING).getOpposite();
    }

    /**
     * Which way column (0 = leftmost as seen from the front) a click on the front face hit, or -1.
     * The columns sit between pixels 2 and 14, three pixels each.
     */
    public static int wayAt(BlockState state, BlockPos pos, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front) {
            return -1;
        }
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction right = front.getCounterClockWise(); // the viewer's right
        double along = right.getAxis() == Direction.Axis.X ? local.x : local.z;
        double u = right.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : 1 - along;
        int column = (int) Math.floor((u * 16 - 2) / 3);
        return column >= 0 && column < WAYS ? column : -1;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof ProtectionItem item) || item.isFuse() || item.isRelay()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int way = wayAt(state, pos, hit);
        if (way < 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DistributionBoardBlockEntity board
                && board.install(way, ProtectionItem.spec(stack), player)) {
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DistributionBoardBlockEntity board) {
            int way = wayAt(state, pos, hit);
            if (way < 0) {
                player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, p) -> new io.github.grumpydrago.kilovolt.menu.BoardMenu(id, inv, board),
                        state.getBlock().getName()),
                        buf -> io.github.grumpydrago.kilovolt.menu.BoardMenu.writeOpening(buf, pos));
                return InteractionResult.CONSUME;
            }
            board.interact(way, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof DistributionBoardBlockEntity board) {
            board.dropBreakers();
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
