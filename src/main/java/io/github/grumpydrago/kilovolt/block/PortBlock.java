package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.multiblock.FireboxHatchBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.WaterIntakeBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A multiblock part with storage: the firebox hatch (fuel) or the water intake (feed water). */
public class PortBlock extends TickingEntityBlock implements PlantPart {
    private final String key;

    public PortBlock(String key, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.key = key;

        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORMED);
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return PlantPart.renderShape(state);
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getOcclusionShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return PlantPart.occlusion(state, super.getOcclusionShape(state, level, pos));
    }

    @Override
    protected int getLightBlock(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return state.getValue(FORMED) ? 0 : super.getLightBlock(state, level, pos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, net.minecraft.world.level.BlockGetter level,
                                             BlockPos pos) {
        return state.getValue(FORMED) || super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof FireboxHatchBlockEntity hatch && FireboxHatchBlockEntity.isFuel(stack)) {
            if (!level.isClientSide) {
                ItemStack rest = hatch.fuel().insertItem(0, stack.copy(), false);
                if (!player.getAbilities().instabuild) {
                    stack.setCount(rest.getCount());
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // Buckets and cans of liquid fuel (firebox) or water (feed-water intake).
        net.neoforged.neoforge.fluids.capability.IFluidHandler tank =
                level.getBlockEntity(pos) instanceof FireboxHatchBlockEntity hatch ? hatch.tank()
                : level.getBlockEntity(pos) instanceof WaterIntakeBlockEntity intake ? intake.tank()
                : level.getBlockEntity(pos) instanceof io.github.grumpydrago.kilovolt.multiblock.FuelIntakeBlockEntity f
                ? f.tank() : null;
        if (tank != null && stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) != null
                && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, tank)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof FireboxHatchBlockEntity hatch) {
            popResource(level, pos, hatch.fuel().getStackInSlot(0).copy());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt." + key).withStyle(ChatFormatting.GRAY));
    }
}
