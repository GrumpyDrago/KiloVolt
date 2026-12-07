package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A gas turbine's fuel intake: a 16 B tank of engine fuel (anything the {@code kilovolt:liquid_fuels} data map
 * lets an engine burn: diesel, kerosene, ethanol, LPG, hydrogen...), filled by pipes or buckets.
 */
public class FuelIntakeBlockEntity extends BlockEntity {
    public static final int TANK_MB = 16_000;
    /** Fuel is metered into the combustors this many millibuckets at a time. */
    static final int MEASURE_MB = 50;

    private final FluidTank tank = new FluidTank(TANK_MB, stack -> LiquidFuel.burns(stack, true)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public FuelIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FUEL_INTAKE.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    /** Takes a measure of fuel. @return its heat in joules, 0 if empty */
    public double takeOne() {
        LiquidFuel fuel = LiquidFuel.of(tank.getFluid());
        if (fuel == null || !fuel.engine()) {
            return 0;
        }
        FluidStack taken = tank.drain(MEASURE_MB, IFluidHandler.FluidAction.EXECUTE);
        return fuel.heatOf(taken.getAmount());
    }

    /** Heat in the tank, J. */
    public double heatInStock() {
        LiquidFuel fuel = LiquidFuel.of(tank.getFluid());
        return fuel == null ? 0 : fuel.heatOf(tank.getFluidAmount());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}
