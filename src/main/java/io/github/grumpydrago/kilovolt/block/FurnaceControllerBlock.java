package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The large arc furnace's controller: a plant controller that is also the furnace's charging door. Use an item on
 * it to load it, an empty hand to open its screen (or, while it isn't built yet, to see what's missing), and
 * sneak-use for the status.
 */
public class FurnaceControllerBlock extends PlantControllerBlock {
    public FurnaceControllerBlock(String key, int tooltipLines, Properties properties,
                                  Supplier<? extends BlockEntityType<?>> type) {
        super(key, tooltipLines, properties, type);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LargeArcFurnaceBlockEntity furnace)
                || (!furnace.accepts(0, stack) && !furnace.accepts(1, stack))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack rest = furnace.insert(stack.copy());
            if (!player.getAbilities().instabuild) {
                stack.setCount(rest.getCount());
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof LargeArcFurnaceBlockEntity furnace && furnace.isFormed()
                && !player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, p) -> new io.github.grumpydrago.kilovolt.menu.MachineMenu(id, inv, furnace),
                        state.getBlock().getName()),
                        buf -> io.github.grumpydrago.kilovolt.menu.MachineMenu.writeOpening(buf, pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LargeArcFurnaceBlockEntity f) {
            for (int i = 0; i < f.items().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), f.items().getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
