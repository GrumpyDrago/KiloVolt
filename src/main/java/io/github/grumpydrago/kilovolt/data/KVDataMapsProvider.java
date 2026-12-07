package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVDataMaps;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.data.DataMapProvider;

/**
 * Default liquid fuels, by the {@code c:} fluid tags other mods put their fuels in (a tag nobody defines is simply
 * empty). Heat is the real heating value with a bucket counted as 10 litres. Pack makers can override any entry
 * or add their own fluids in {@code data/<namespace>/data_maps/fluid/liquid_fuels.json}.
 */
final class KVDataMapsProvider extends DataMapProvider {
    static final double LITRES_PER_BUCKET = 10;

    KVDataMapsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        var fuels = builder(KVDataMaps.LIQUID_FUELS);
        // Engine fuels: run a diesel generator or fire a boiler.
        engine(fuels, "diesel", 36);
        engine(fuels, "biodiesel", 33);
        engine(fuels, "gasoline", 34);
        engine(fuels, "kerosene", 35);
        engine(fuels, "fuel", 34);
        engine(fuels, "refined_fuel", 36);
        engine(fuels, "lpg", 25);
        engine(fuels, "ethanol", 24);
        engine(fuels, "biofuel", 24);
        engine(fuels, "plantoil", 34);
        engine(fuels, "plant_oil", 34);
        // Gases, counted as if compressed to a liquid. Hydrogen from the electrolyser comes back at about a
        // fifth of the electricity it took (70 % electrolysis, 33 % turbine): storage, not a source.
        engine(fuels, "hydrogen", 12);
        engine(fuels, "natural_gas", 22);
        engine(fuels, "methane", 22);
        // Boiler fuels: too heavy or dirty for an engine, fine under a boiler.
        boiler(fuels, "oil", 38);
        boiler(fuels, "crude_oil", 38);
        boiler(fuels, "heavy_oil", 39);
        boiler(fuels, "creosote", 30);
        boiler(fuels, "tree_oil", 30);
    }

    private static void engine(Builder<LiquidFuel, Fluid> fuels, String tag, double megajoulesPerLitre) {
        fuels.add(c(tag), new LiquidFuel(megajoulesPerLitre * 1e6 * LITRES_PER_BUCKET, true), false);
    }

    private static void boiler(Builder<LiquidFuel, Fluid> fuels, String tag, double megajoulesPerLitre) {
        fuels.add(c(tag), new LiquidFuel(megajoulesPerLitre * 1e6 * LITRES_PER_BUCKET, false), false);
    }

    private static TagKey<Fluid> c(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
