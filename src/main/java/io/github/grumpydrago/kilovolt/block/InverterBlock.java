package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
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
 * A battery inverter: DC battery rack on the back, 230 V AC on the front. Placed facing away from you, so
 * place it while looking from the rack towards the grid.
 */
public class InverterBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Delivering power (forming the grid or exporting). */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public enum Kind {
        /**
         * Off-grid / hybrid: charges its batteries while the grid is up; when no other supply is left it forms
         * the grid itself (backup power, island systems).
         */
        HYBRID(5_000),
        /**
         * Grid-tie: follows an existing grid and exports battery power into it (with a redstone signal it charges
         * instead). Shuts down when the grid fails (anti-islanding).
         */
        GRID_TIE(5_000);

        public final double ratedWatts;

        Kind(double ratedWatts) {
            this.ratedWatts = ratedWatts;
        }
    }

    /** Conversion efficiency each way. */
    public static final double EFFICIENCY = 0.96;

    private final Kind kind;

    public InverterBlock(Kind kind, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    public Kind kind() {
        return kind;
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
        return side == state.getValue(FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof InverterBlockEntity inverter) {
            player.displayClientMessage(inverter.statusMessage(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        String key = kind == Kind.HYBRID ? "hybrid" : "grid_tie";
        tooltip.add(Component.translatable("tooltip.kilovolt.inverter.rating", Units.watts(kind.ratedWatts))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.inverter." + key).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.inverter.faces").withStyle(ChatFormatting.DARK_GRAY));
    }
}
