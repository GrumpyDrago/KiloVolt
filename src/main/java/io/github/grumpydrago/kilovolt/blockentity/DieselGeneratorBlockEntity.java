package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Diesel generator set: an engine burning any liquid fuel that the {@code kilovolt:liquid_fuels} data map marks as
 * engine fuel (diesel, biodiesel, gasoline, ethanol... from any mod). A 10 B tank, filled by hand with a bucket or
 * by pipes. Grid-forming like the biomass set, but bigger and more efficient; a redstone signal stops it.
 */
public class DieselGeneratorBlockEntity extends GeneratorBlockEntity {
    static final double TICK_SECONDS = 0.05;
    public static final double RATED_WATTS = 20_000;
    /** A diesel engine turns about 38 % of its fuel's heat into electricity. */
    public static final double EFFICIENCY = 0.38;
    public static final int CAPACITY_MB = 10_000;
    /** Fuel is metered into the engine this many millibuckets at a time. */
    static final int MEASURE_MB = 10;

    private final FuelBurner burner = new FuelBurner(RATED_WATTS, EFFICIENCY);
    private final FluidTank tank = new FluidTank(CAPACITY_MB, stack -> LiquidFuel.burns(stack, true)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private boolean running;

    public DieselGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.DIESEL_GENERATOR.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    public FuelBurner burner() {
        return burner;
    }

    @Override
    protected SourceKind sourceKind() {
        return SourceKind.GRID_FORMING;
    }

    @Override
    protected int surveyTicks() {
        return 10;
    }

    @Override
    protected Survey survey(ServerLevel level) {
        if (level.hasNeighborSignal(worldPosition)) {
            return Survey.of(0, "stopped");
        }
        LiquidFuel fuel = LiquidFuel.of(tank.getFluid());
        if (!burner.hasHeat() && fuel == null) {
            return Survey.of(0, "no_fuel");
        }
        double out = Math.max(outputWatts(), 0);
        double stock = burner.heatJoules() + (fuel == null ? 0 : fuel.heatOf(tank.getFluidAmount()));
        return Survey.of(burner.ratedWatts(), "liquid_fuel",
                String.format(Locale.ROOT, "%.1f", tank.getFluidAmount() / 1000.0),
                Units.seconds(stock / burner.heatRate(out)));
    }

    @Override
    protected double offer(ServerLevel level) {
        running = lastSurvey().watts() > 0 && (burner.hasHeat() || refuel());
        return running ? burner.ratedWatts() : 0;
    }

    @Override
    protected void delivered(ServerLevel level, double watts) {
        if (!running) {
            return;
        }
        double owed = burner.burn(watts, TICK_SECONDS);
        while (owed > 0 && refuel()) {
            owed = burner.draw(owed);
        }
        setChanged();
    }

    /** Meters a measure of fuel from the tank into the engine. */
    private boolean refuel() {
        LiquidFuel fuel = LiquidFuel.of(tank.getFluid());
        if (fuel == null || !fuel.engine()) {
            return false;
        }
        FluidStack taken = tank.drain(MEASURE_MB, IFluidHandler.FluidAction.EXECUTE);
        if (taken.isEmpty()) {
            return false;
        }
        burner.addHeat(fuel.heatOf(taken.getAmount()));
        return true;
    }

    @Override
    protected boolean isActive() {
        return running;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SimpleFluidContent fuel = input.get(KVDataComponents.FUEL.get());
        if (fuel != null) {
            tank.setFluid(fuel.copy());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) {
            components.set(KVDataComponents.FUEL.get(), SimpleFluidContent.copyOf(tank.getFluid()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("heat", burner.heatJoules());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
        burner.setHeatJoules(tag.getDouble("heat"));
    }
}
