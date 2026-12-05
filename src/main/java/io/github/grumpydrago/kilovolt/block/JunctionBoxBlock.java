package io.github.grumpydrago.kilovolt.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Breaks one circuit out of a cable route: connects the chosen slot of any adjacent tray / trench /
 * catwalk / conduit to ordinary cables and devices. Right-click to choose the slot.
 */
public class JunctionBoxBlock extends DeviceBlock {
    public static final IntegerProperty TAP = IntegerProperty.create("tap", 0, CableRouteBlock.MAX_SLOTS - 1);

    public JunctionBoxBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(TAP, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TAP);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            int next = (state.getValue(TAP) + 1) % CableRouteBlock.MAX_SLOTS;
            level.setBlock(pos, state.setValue(TAP, next), Block.UPDATE_ALL);
            player.displayClientMessage(Component.translatable("message.kilovolt.junction_tap", next + 1), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
