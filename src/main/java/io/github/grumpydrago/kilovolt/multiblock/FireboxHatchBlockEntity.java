package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A boiler's fuel hatch: one stack of solid fuel, fed by hand, hoppers or pipes. */
public class FireboxHatchBlockEntity extends BlockEntity {
    private final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    public FireboxHatchBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FIREBOX_HATCH.get(), pos, state);
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0 && !stack.hasCraftingRemainingItem();
    }

    public ItemStackHandler fuel() {
        return fuel;
    }

    /** Takes one item. @return its heat in joules, 0 if empty */
    public double takeOne() {
        ItemStack stack = fuel.getStackInSlot(0);
        if (!isFuel(stack)) {
            return 0;
        }
        double heat = FuelBurner.heatOf(stack.getBurnTime(RecipeType.SMELTING));
        fuel.extractItem(0, 1, false);
        return heat;
    }

    /** Heat in the whole stack, J. */
    public double heatInStock() {
        ItemStack stack = fuel.getStackInSlot(0);
        return isFuel(stack) ? stack.getCount() * FuelBurner.heatOf(stack.getBurnTime(RecipeType.SMELTING)) : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel.deserializeNBT(registries, tag.getCompound("fuel"));
    }
}
