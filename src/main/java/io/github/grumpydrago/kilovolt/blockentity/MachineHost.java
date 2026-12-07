package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Something with a machine screen: an electric machine, or the large arc furnace's controller. Slots 0 and 1 are
 * inputs, {@link #OUTPUT} the product and {@link #BYPRODUCT} the second product.
 */
public interface MachineHost {
    int INPUTS = ElectricRecipe.MAX_INPUTS;
    int OUTPUT = INPUTS;
    int BYPRODUCT = INPUTS + 1;
    int SLOTS = INPUTS + 2;
    /** Upgrade slots, for machines that take upgrades. */
    int UPGRADE_SLOTS = 2;

    /** Which machine's recipes it runs. */
    ElectricRecipe.Machine machine();

    ItemStackHandler items();

    /** Whether {@code stack} may go into input {@code slot}. */
    boolean accepts(int slot, ItemStack stack);

    /** 0–1 through the current batch. */
    double progress();

    double drawnWatts();

    double ratedWatts();

    MachineMenu.Status status();

    @Nullable FluidTank inputTank();

    @Nullable FluidTank outputTank();

    BlockPos getBlockPos();

    /** Whether fitted upgrades are idle because they need a three-phase supply the machine isn't wired to. */
    default boolean needsThreePhase() {
        return false;
    }

    /** Its {@link #UPGRADE_SLOTS} upgrades, or null if it takes none. */
    default @Nullable ItemStackHandler upgrades() {
        return null;
    }
}
