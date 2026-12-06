package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Biomass (solid fuel) generator set: burns anything a furnace burns, one stack of fuel inside (hoppers and
 * pipes can fill it). Grid-forming, so it starts and holds an island on its own; a redstone signal stops it.
 * While running it burns {@link FuelBurner#IDLE_FRACTION} of full-load fuel even with nothing connected.
 */
public class BiomassGeneratorBlockEntity extends GeneratorBlockEntity {
    static final double TICK_SECONDS = 0.05;

    private final FuelBurner burner = new FuelBurner(5_000);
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
    private boolean running;

    public BiomassGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.BIOMASS_GENERATOR.get(), pos, state);
    }

    /** Burnable, and leaves nothing behind (no lava buckets). */
    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0 && !stack.hasCraftingRemainingItem();
    }

    public ItemStackHandler fuel() {
        return fuel;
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
        ItemStack stack = fuel.getStackInSlot(0);
        if (!burner.hasHeat() && stack.isEmpty()) {
            return Survey.of(0, "no_fuel");
        }
        double out = Math.max(outputWatts(), 0);
        double seconds = burner.secondsLeft(out)
                + stack.getCount() * stack.getBurnTime(RecipeType.SMELTING) * FuelBurner.JOULES_PER_BURN_TICK
                / burner.heatRate(out);
        return Survey.of(burner.ratedWatts(), "fuel", Integer.toString(stack.getCount()), Units.seconds(seconds));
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

    /** Takes one piece of fuel into the firebox. */
    private boolean refuel() {
        ItemStack stack = fuel.getStackInSlot(0);
        if (!isFuel(stack)) {
            return false;
        }
        burner.addFuel(stack.getBurnTime(RecipeType.SMELTING));
        fuel.extractItem(0, 1, false);
        return true;
    }

    @Override
    protected boolean isActive() {
        return running;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.serializeNBT(registries));
        tag.putDouble("heat", burner.heatJoules());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel.deserializeNBT(registries, tag.getCompound("fuel"));
        burner.setHeatJoules(tag.getDouble("heat"));
    }
}
