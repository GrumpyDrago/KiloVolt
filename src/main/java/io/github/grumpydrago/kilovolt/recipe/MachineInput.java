package io.github.grumpydrago.kilovolt.recipe;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

/** A machine's input slots and input tank, as a recipe sees them. */
public record MachineInput(List<ItemStack> stacks, FluidStack fluid) implements RecipeInput {
    public MachineInput(List<ItemStack> stacks) {
        this(stacks, FluidStack.EMPTY);
    }

    @Override
    public ItemStack getItem(int index) {
        return stacks.get(index);
    }

    @Override
    public int size() {
        return stacks.size();
    }

    /** Water alone is something to work on (vanilla's recipe lookup skips "empty" inputs). */
    @Override
    public boolean isEmpty() {
        return fluid.isEmpty() && RecipeInput.super.isEmpty();
    }
}
