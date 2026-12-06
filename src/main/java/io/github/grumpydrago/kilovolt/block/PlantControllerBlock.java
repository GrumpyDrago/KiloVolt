package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity;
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
 * The controller of a power-station multiblock. Placed facing away from you (into the structure). It checks the
 * structure every two seconds; right-click to see what's missing or how the plant is running.
 */
public class PlantControllerBlock extends TickingEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    private final String key;
    private final int tooltipLines;

    /**
     * @param key          tooltip key suffix ({@code tooltip.kilovolt.<key>.N})
     * @param tooltipLines number of tooltip lines
     */
    public PlantControllerBlock(String key, int tooltipLines, Properties properties,
                                Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.key = key;
        this.tooltipLines = tooltipLines;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false));
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PlantControllerBlockEntity plant) {
            Component reset = plant.resetTrip();
            plant.recheck();
            player.displayClientMessage(reset != null ? reset : plant.statusMessage(), false);
            if (!plant.isFormed() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                // Show what's still missing as ghost blocks.
                io.github.grumpydrago.kilovolt.network.PreviewPayload.send(sp, pos, state.getValue(FACING));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        for (int i = 0; i < tooltipLines; i++) {
            tooltip.add(Component.translatable("tooltip.kilovolt." + key + "." + i)
                    .withStyle(i == 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        }
    }
}
