package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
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

/**
 * A boiler's fuel hatch: one stack of solid fuel (fed by hand, hoppers or pipes) and a 16 B tank of liquid fuel
 * (buckets or pipes; anything in {@code kilovolt:liquid_fuels}, boiler-only fuels such as crude oil included).
 * Solid fuel is burnt first.
 */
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

    public static final int TANK_MB = 16_000;
    /** Liquid fuel is fed to the burners this many millibuckets at a time. */
    static final int MEASURE_MB = 50;

    private final FluidTank tank = new FluidTank(TANK_MB, stack -> LiquidFuel.burns(stack, false)) {
        @Override
        protected void onContentsChanged() {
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

    public FluidTank tank() {
        return tank;
    }

    /** Takes one item, or else a measure of liquid fuel. @return its heat in joules, 0 if empty */
    public double takeOne() {
        ItemStack stack = fuel.getStackInSlot(0);
        if (isFuel(stack)) {
            double heat = FuelBurner.heatOf(stack.getBurnTime(RecipeType.SMELTING));
            fuel.extractItem(0, 1, false);
            return heat;
        }
        LiquidFuel liquid = LiquidFuel.of(tank.getFluid());
        if (liquid == null) {
            return 0;
        }
        FluidStack taken = tank.drain(MEASURE_MB, IFluidHandler.FluidAction.EXECUTE);
        return liquid.heatOf(taken.getAmount());
    }

    /** Heat in the whole stack and tank, J. */
    public double heatInStock() {
        ItemStack stack = fuel.getStackInSlot(0);
        double solid = isFuel(stack) ? stack.getCount() * FuelBurner.heatOf(stack.getBurnTime(RecipeType.SMELTING)) : 0;
        LiquidFuel liquid = LiquidFuel.of(tank.getFluid());
        return solid + (liquid == null ? 0 : liquid.heatOf(tank.getFluidAmount()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.serializeNBT(registries));
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel.deserializeNBT(registries, tag.getCompound("fuel"));
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}
