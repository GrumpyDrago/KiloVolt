package io.github.grumpydrago.kilovolt.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.grumpydrago.kilovolt.KiloVolt;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Data maps. {@code kilovolt:liquid_fuels} (in {@code data/<ns>/data_maps/fluid/liquid_fuels.json}) says which
 * fluids burn and how much heat a bucket gives, so any mod's fuels work and pack makers can tune or add them:
 * <pre>
 * { "values": { "#c:diesel": { "energy": 3.6e8 }, "#c:crude_oil": { "energy": 3.8e8, "engine": false } } }
 * </pre>
 */
public final class KVDataMaps {
    private KVDataMaps() {}

    /**
     * A burnable fluid.
     *
     * @param joulesPerBucket real heat in 1000 mB (a bucket is counted as 10 litres: diesel, 36 MJ/L, is 360 MJ);
     *                        what burning it gives is scaled by the {@code fuelEnergyScale} config
     * @param engine          whether a diesel engine runs on it; false: boilers only (crude oil, creosote...)
     */
    public record LiquidFuel(double joulesPerBucket, boolean engine) {
        public static final Codec<LiquidFuel> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(1, 1e13).fieldOf("energy").forGetter(LiquidFuel::joulesPerBucket),
                Codec.BOOL.optionalFieldOf("engine", true).forGetter(LiquidFuel::engine)
        ).apply(i, LiquidFuel::new));

        /** Heat in {@code mb} millibuckets, J, after the server's fuel energy scale. */
        public double heatOf(int mb) {
            return joulesPerBucket * mb / 1000.0 * io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner.scale();
        }

        /** The fuel entry for a fluid, or null if it doesn't burn. */
        @SuppressWarnings("deprecation")
        public static @Nullable LiquidFuel of(Fluid fluid) {
            return fluid.builtInRegistryHolder().getData(LIQUID_FUELS);
        }

        public static @Nullable LiquidFuel of(FluidStack stack) {
            return stack.isEmpty() ? null : of(stack.getFluid());
        }

        /** Whether {@code stack} burns (in a boiler; with {@code engine}, also in a diesel engine). */
        public static boolean burns(FluidStack stack, boolean engine) {
            LiquidFuel fuel = of(stack);
            return fuel != null && (!engine || fuel.engine());
        }
    }

    public static final DataMapType<Fluid, LiquidFuel> LIQUID_FUELS = DataMapType
            .builder(KiloVolt.id("liquid_fuels"), Registries.FLUID, LiquidFuel.CODEC)
            .synced(LiquidFuel.CODEC, false)
            .build();

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(LIQUID_FUELS);
    }
}
