package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.CapacitorBankBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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

/**
 * A power factor correction capacitor bank: supplies reactive power (vars) to the grid so generators, cables and
 * transformers don't have to carry it. Right-click cycles automatic / fixed steps; a redstone signal switches it
 * out. {@link #ACTIVE} while any step is in.
 */
public class CapacitorBankBlock extends DeviceBlock {
    public static final BooleanProperty ACTIVE = BlockStateProperties.POWERED;

    public CapacitorBankBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        String name = BuiltInRegistries.BLOCK.getKey(this).getPath();
        tooltip.add(Component.translatable("tooltip.kilovolt." + name + ".0").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.capacitor_bank.1").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CapacitorBankBlockEntity bank) {
            bank.cycleSetting();
            player.displayClientMessage(Component.translatable("message.kilovolt.capacitor_setting",
                    bank.settingName()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
