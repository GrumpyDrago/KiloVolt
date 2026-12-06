package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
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
 * An electric machine. Use an item on it to load it; sneak-use with an empty hand to take the product (or, if
 * there is none, the inputs back); plain use to see what it's doing. Hoppers work too.
 */
public class MachineBlock extends DeviceBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final ElectricRecipe.Machine machine;

    public MachineBlock(ElectricRecipe.Machine machine, Properties properties,
            Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.machine = machine;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    public ElectricRecipe.Machine machine() {
        return machine;
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ElectricMachineBlockEntity machine)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!machine.accepts(0, stack) && !machine.accepts(1, stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack rest = machine.insert(stack.copy());
            if (!player.getAbilities().instabuild) {
                stack.setCount(rest.getCount());
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ElectricMachineBlockEntity machine) {
            if (!player.isShiftKeyDown()) {
                player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, p) -> new io.github.grumpydrago.kilovolt.menu.MachineMenu(id, inv, machine),
                        state.getBlock().getName()),
                        buf -> io.github.grumpydrago.kilovolt.menu.MachineMenu.writeOpening(buf, pos));
                return InteractionResult.CONSUME;
            }
            // Sneak: take the output (or the inputs) straight out.
            var items = machine.items();
            ItemStack out = items.extractItem(ElectricMachineBlockEntity.OUTPUT, 64, false);
            for (int slot = 0; out.isEmpty() && slot < ElectricMachineBlockEntity.INPUTS; slot++) {
                out = items.extractItem(slot, 64, false);
            }
            if (!out.isEmpty() && !player.getInventory().add(out)) {
                player.drop(out, false);
            }
            player.displayClientMessage(machine.statusMessage(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ElectricMachineBlockEntity m) {
            for (int i = 0; i < m.items().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), m.items().getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt." + machine.id() + ".0",
                io.github.grumpydrago.kilovolt.grid.Units.watts(machine.ratedWatts)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.machine.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
