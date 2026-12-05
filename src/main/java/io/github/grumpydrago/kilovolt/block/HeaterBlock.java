package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Test load: draws a fixed power. Right-click cycles the setting. Glows while powered. */
public class HeaterBlock extends DeviceBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public HeaterBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ResistiveHeaterBlockEntity heater) {
            double watts = heater.cycleSetting();
            player.displayClientMessage(Component.translatable("message.kilovolt.heater_setting",
                    Units.watts(watts)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
