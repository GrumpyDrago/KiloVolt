package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.DieselGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
 * A small generator: solar inverter, wind turbine, micro-hydro, geothermal, biomass or diesel set. Placed facing
 * away from you. All but the biomass and diesel sets are grid-following: they need something on the island (a hybrid inverter,
 * a generator, the utility) to hold the voltage, and stop the moment it goes (anti-islanding).
 */
public class GeneratorBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Delivering power (biomass: burning). */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public enum Kind {
        /** Panels on the back, 230 V AC out of the front. */
        SOLAR_INVERTER(4_000, true),
        /** A 1.5 kW turbine; mount it high and clear of obstructions. */
        WIND_TURBINE(1_500, false),
        /** Water column above drives the turbine: about 157 W per metre of head. */
        MICRO_HYDRO(2_500, false),
        /** About 800 W per lava source touching it. */
        GEOTHERMAL(4_800, false),
        /** Burns furnace fuel; grid-forming, so it can run an island on its own. */
        BIOMASS(5_000, false),
        /** Burns liquid fuel from any mod (see {@code kilovolt:liquid_fuels}); grid-forming. */
        DIESEL(20_000, false),
        /** Alkaline fuel cell on hydrogen; grid-forming through its own inverter. */
        FUEL_CELL(10_000, false);

        public final double ratedWatts;
        /** AC only on the front face (else on every face). */
        public final boolean frontOnly;

        Kind(double ratedWatts, boolean frontOnly) {
            this.ratedWatts = ratedWatts;
            this.frontOnly = frontOnly;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Holds its own island up (a fuelled engine set) rather than following one. */
        public boolean forming() {
            return this == BIOMASS || this == DIESEL || this == FUEL_CELL;
        }
    }

    private final Kind kind;

    public GeneratorBlock(Kind kind, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    public Kind kind() {
        return kind;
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
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        return !kind.frontOnly || side == state.getValue(FACING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind == Kind.BIOMASS && level.getBlockEntity(pos) instanceof BiomassGeneratorBlockEntity gen
                && BiomassGeneratorBlockEntity.isFuel(stack)) {
            if (!level.isClientSide) {
                ItemStack rest = gen.fuel().insertItem(0, stack.copy(), false);
                if (rest.getCount() != stack.getCount()) {
                    if (!player.getAbilities().instabuild) {
                        stack.setCount(rest.getCount());
                    }
                    gen.setChanged();
                }
                player.displayClientMessage(gen.statusMessage(), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (kind == Kind.FUEL_CELL && level.getBlockEntity(pos)
                instanceof io.github.grumpydrago.kilovolt.blockentity.FuelCellBlockEntity cell
                && stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) != null) {
            // Buckets: hydrogen in, or water out with an empty one.
            if (net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, cell.fluids())) {
                if (!level.isClientSide) {
                    player.displayClientMessage(cell.statusMessage(), true);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.kilovolt.fuel_cell.not_hydrogen")
                        .withStyle(ChatFormatting.RED), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (kind == Kind.DIESEL && level.getBlockEntity(pos) instanceof DieselGeneratorBlockEntity gen
                && stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) != null) {
            // Buckets and cans: fill the tank, or take the fuel back out with an empty one.
            if (net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, gen.tank())) {
                if (!level.isClientSide) {
                    player.displayClientMessage(gen.statusMessage(), true);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.kilovolt.diesel.not_fuel")
                        .withStyle(ChatFormatting.RED), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GeneratorBlockEntity gen) {
            if (player.isShiftKeyDown() && gen instanceof BiomassGeneratorBlockEntity biomass) {
                ItemStack out = biomass.fuel().extractItem(0, 64, false);
                if (!out.isEmpty() && !player.getInventory().add(out)) {
                    player.drop(out, false);
                }
            }
            player.displayClientMessage(gen.statusMessage(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof BiomassGeneratorBlockEntity biomass) {
            popResource(level, pos, biomass.fuel().getStackInSlot(0).copy());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.generator.rating", Units.watts(kind.ratedWatts))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.generator." + kind.key()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(kind.forming() ? "tooltip.kilovolt.generator.forming"
                : "tooltip.kilovolt.generator.following").withStyle(ChatFormatting.DARK_GRAY));
    }
}
