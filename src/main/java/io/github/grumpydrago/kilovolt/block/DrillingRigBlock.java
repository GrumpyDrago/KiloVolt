package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.item.DrillBitItem;
import io.github.grumpydrago.kilovolt.menu.DrillingRigMenu;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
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
 * The drilling rig: a 400 V three-phase, 15 kW machine that drills out the ground beneath it, layer by layer, down
 * to bedrock. Right-click for its screen (bit, upgrades, area, mode, spoil); a redstone signal stops it.
 */
public class DrillingRigBlock extends DeviceBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = MachineBlock.ACTIVE;

    public DrillingRigBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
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
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof DrillBitItem && level.getBlockEntity(pos) instanceof DrillingRigBlockEntity rig) {
            if (!level.isClientSide) {
                ItemStack rest = rig.io().insertItem(DrillingRigBlockEntity.BIT, stack.copyWithCount(1), false);
                if (rest.isEmpty() && !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                player.displayClientMessage(rig.statusMessage(), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DrillingRigBlockEntity rig) {
            if (player.isShiftKeyDown()) {
                player.displayClientMessage(rig.statusMessage(), true);
            } else {
                player.openMenu(new SimpleMenuProvider((id, inv, p) -> new DrillingRigMenu(id, inv, rig),
                        state.getBlock().getName()), buf -> buf.writeBlockPos(pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DrillingRigBlockEntity rig) {
            for (int i = 0; i < rig.items().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rig.items().getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.drilling_rig.0").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.drilling_rig.supply",
                Units.watts(DrillingRigBlockEntity.RATED_WATTS)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.machine.pf_three",
                String.format(java.util.Locale.ROOT, "%.2f", DrillingRigBlockEntity.POWER_FACTOR))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.machine.inrush",
                String.format(java.util.Locale.ROOT, "%.0f", DrillingRigBlockEntity.INRUSH_MULTIPLE))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.drilling_rig.1").withStyle(ChatFormatting.DARK_GRAY));
    }
}
