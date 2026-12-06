package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * SCADA-lite: watches the grid of whatever electrical block it touches. Right-click for the island summary,
 * sneak-right-click to change what the comparator output reports. Not itself on the grid.
 */
public class GridMonitorBlock extends TickingEntityBlock {
    /** The way the screen faces. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Watching a live grid. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public GridMonitorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GridMonitorBlockEntity monitor) {
            if (player.isShiftKeyDown()) {
                monitor.cycleMode();
                player.displayClientMessage(Component.translatable("message.kilovolt.monitor.mode",
                        Component.translatable("readout.kilovolt.monitor.mode." + monitor.mode().key())), true);
            } else {
                monitor.statusMessages().forEach(line -> player.displayClientMessage(line, false));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GridMonitorBlockEntity monitor ? monitor.signal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        for (int i = 0; i < 2; i++) {
            tooltip.add(Component.translatable("tooltip.kilovolt.grid_monitor." + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
