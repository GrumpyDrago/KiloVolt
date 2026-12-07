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
        // Buckets: fill the input tank (water...), or empty the output tank (hydrogen, chlorine).
        if (machine.fluids() != null
                && stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) != null
                && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, machine.fluids())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof io.github.grumpydrago.kilovolt.item.UpgradeItem) {
            if (!level.isClientSide) {
                if (machine.fitUpgrade(stack)) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    if (machine.needsThreePhase()) {
                        player.displayClientMessage(machine.threePhaseWarning(), true);
                    }
                } else {
                    var upgrade = (io.github.grumpydrago.kilovolt.item.UpgradeItem) stack.getItem();
                    player.displayClientMessage(Component.translatable(upgrade.fits(this.machine, level)
                            ? "message.kilovolt.machine.upgrade_no_room"
                            : "message.kilovolt.machine.upgrade_useless." + upgrade.kind().id())
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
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
            // Sneak: take the products (or else the inputs) straight out.
            var items = machine.items();
            ItemStack out = items.extractItem(ElectricMachineBlockEntity.OUTPUT, 64, false);
            if (out.isEmpty()) {
                out = items.extractItem(ElectricMachineBlockEntity.BYPRODUCT, 64, false);
            }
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
            for (int i = 0; i < m.upgrades().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), m.upgrades().getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Big machines have 11 kV terminals: MV cable fits them. */
    @Override
    public io.github.grumpydrago.kilovolt.sim.VoltageClass terminalClass(net.minecraft.world.level.BlockGetter level,
            BlockPos pos, BlockState state, Direction side) {
        return machine.voltageClass;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt." + machine.block + ".0").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(supplyKey(machine),
                io.github.grumpydrago.kilovolt.grid.Units.watts(machine.ratedWatts)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(machine.threePhase() ? "tooltip.kilovolt.machine.pf_three"
                        : machine.canNeedThreePhase() ? "tooltip.kilovolt.machine.pf_single_or_three"
                        : "tooltip.kilovolt.machine.pf_single",
                String.format(java.util.Locale.ROOT, "%.2f", machine.powerFactor())).withStyle(ChatFormatting.GRAY));
        if (machine.inrushMultiple() > 1) {
            tooltip.add(Component.translatable("tooltip.kilovolt.machine.inrush",
                    String.format(java.util.Locale.ROOT, "%.0f", machine.inrushMultiple()))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.kilovolt.machine.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** What feeds it: standard LV cable up to 7.4 kW (32 A), heavy up to 23 kW (100 A), else 11 kV. */
    public static String supplyKey(ElectricRecipe.Machine machine) {
        if (machine.voltageClass != io.github.grumpydrago.kilovolt.sim.VoltageClass.LV) {
            return "tooltip.kilovolt.machine.supply_mv";
        }
        return machine.ratedWatts <= 32 * 230 ? "tooltip.kilovolt.machine.supply_standard"
                : "tooltip.kilovolt.machine.supply_heavy";
    }
}
