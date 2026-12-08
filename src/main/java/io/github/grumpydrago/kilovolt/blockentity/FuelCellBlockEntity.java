package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import io.github.grumpydrago.kilovolt.sim.grid.SourceDynamics;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Alkaline fuel cell: hydrogen and the oxygen in the air react on nickel electrodes in caustic soda, giving
 * electricity directly, with water as the only exhaust. No engine, so it's quiet and efficient: about 60 % of the
 * hydrogen's energy at light load, falling to 45 % at full load (more current, more losses in the stack). With the
 * electrolyser that is a hydrogen store returning about 37 % of what went in, against about 22 % through a turbine.
 * Its inverter holds an island up on its own (grid-forming); a cold stack gives a fifth of its rating and warms up to
 * full power over {@link #WARMUP_TICKS}. It takes hydrogen ({@code c:hydrogen}) by bucket or pipe, and pushes its
 * water into any tank or pipe beside it (an electrolyser closes the loop). A redstone signal stops it.
 */
public class FuelCellBlockEntity extends GeneratorBlockEntity {
    static final double TICK_SECONDS = 0.05;
    public static final double RATED_WATTS = 10_000;
    public static final double EFFICIENCY_LIGHT = 0.60;
    public static final double EFFICIENCY_FULL = 0.45;
    /** Pumps, fans and controls while it runs, as a fraction of its rating. */
    public static final double PARASITIC_FRACTION = 0.02;
    /** A cold stack's share of its rating. */
    public static final double COLD_FRACTION = 0.2;
    public static final int WARMUP_TICKS = 600;
    public static final int HYDROGEN_MB = 8_000;
    public static final int WATER_MB = 4_000;
    /** Hydrogen is metered into the stack this many mB at a time; each gives back as much water. */
    static final int MEASURE_MB = 10;
    static final int PUSH_MB = 250;

    private final FluidTank hydrogen = new FluidTank(HYDROGEN_MB, FuelCellBlockEntity::isHydrogen) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank water = new FluidTank(WATER_MB, s -> s.getFluid() == Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler fluids = new ElectricMachineBlockEntity.MachineFluids(hydrogen, water);
    private @Nullable FluidNeighbours neighbours;
    /** Hydrogen energy fed into the stack and not yet used, J. */
    private double store;
    /** 0 cold … 1 at working temperature. */
    private double warmth;
    private boolean running;

    public FuelCellBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FUEL_CELL.get(), pos, state);
    }

    public static boolean isHydrogen(FluidStack stack) {
        return stack.is(KVTags.Fluids.HYDROGEN) && LiquidFuel.of(stack) != null;
    }

    public FluidTank hydrogen() {
        return hydrogen;
    }

    public FluidTank water() {
        return water;
    }

    /** Pipes and buckets: fill with hydrogen, drain water. */
    public IFluidHandler fluids() {
        return fluids;
    }

    public double warmth() {
        return warmth;
    }

    /** Electrical efficiency at {@code watts} out (of the hydrogen's heating value). */
    public static double efficiency(double watts) {
        double f = Math.max(0, Math.min(1, watts / RATED_WATTS));
        return EFFICIENCY_LIGHT - (EFFICIENCY_LIGHT - EFFICIENCY_FULL) * f;
    }

    /** Hydrogen energy used per second delivering {@code watts}, W. */
    public static double hydrogenWatts(double watts) {
        return Math.max(0, watts) / efficiency(watts) + PARASITIC_FRACTION * RATED_WATTS / EFFICIENCY_LIGHT;
    }

    @Override
    protected ElectricalNode describe() {
        return super.describe().withDynamics(SourceDynamics.INVERTER);
    }

    @Override
    protected SourceKind sourceKind() {
        return SourceKind.GRID_FORMING;
    }

    @Override
    protected int surveyTicks() {
        return 10;
    }

    private double available() {
        return RATED_WATTS * (COLD_FRACTION + (1 - COLD_FRACTION) * warmth);
    }

    @Override
    protected Survey survey(ServerLevel level) {
        if (level.hasNeighborSignal(worldPosition)) {
            return Survey.of(0, "stopped");
        }
        LiquidFuel fuel = LiquidFuel.of(hydrogen.getFluid());
        if (store <= 0 && fuel == null) {
            return Survey.of(0, "no_hydrogen");
        }
        double out = Math.max(outputWatts(), 0);
        double stock = store + (fuel == null ? 0 : fuel.heatOf(hydrogen.getFluidAmount()));
        return Survey.of(available(), "fuel_cell", Units.percent(efficiency(out)),
                String.format(Locale.ROOT, "%.1f", hydrogen.getFluidAmount() / 1000.0),
                Units.seconds(stock / hydrogenWatts(out)), Units.percent(warmth));
    }

    @Override
    protected double offer(ServerLevel level) {
        running = lastSurvey().watts() > 0 && (store > 0 || meter());
        return running ? available() : 0;
    }

    @Override
    protected void delivered(ServerLevel level, double watts) {
        warmth = running ? Math.min(1, warmth + 1.0 / WARMUP_TICKS)
                : Math.max(0, warmth - 0.25 / WARMUP_TICKS);
        if (running) {
            double need = hydrogenWatts(watts) * TICK_SECONDS;
            while (store < need && meter()) {
                // keep metering until this tick's hydrogen is in
            }
            store = Math.max(0, store - need);
            setChanged();
        }
        if (!water.isEmpty()) {
            if (neighbours == null) {
                neighbours = new FluidNeighbours(worldPosition);
            }
            neighbours.push(level, water, PUSH_MB, true, null);
        }
    }

    /** Feeds a measure of hydrogen into the stack; its water goes to the water tank (the excess is vented). */
    private boolean meter() {
        LiquidFuel fuel = LiquidFuel.of(hydrogen.getFluid());
        if (fuel == null) {
            return false;
        }
        FluidStack taken = hydrogen.drain(MEASURE_MB, IFluidHandler.FluidAction.EXECUTE);
        if (taken.isEmpty()) {
            return false;
        }
        store += fuel.heatOf(taken.getAmount());
        water.fill(new FluidStack(Fluids.WATER, taken.getAmount()), IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    @Override
    protected boolean isActive() {
        return running && outputWatts() > 1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("hydrogen", hydrogen.writeToNBT(registries, new CompoundTag()));
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("store", store);
        tag.putDouble("warmth", warmth);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hydrogen.readFromNBT(registries, tag.getCompound("hydrogen"));
        water.readFromNBT(registries, tag.getCompound("water"));
        store = tag.getDouble("store");
        warmth = tag.getDouble("warmth");
    }
}
