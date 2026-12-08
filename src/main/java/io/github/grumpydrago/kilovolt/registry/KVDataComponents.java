package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.BatteryCharge;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, KiloVolt.MOD_ID);

    /** First end of a wire being strung with a coil of aerial cable, with its dimension. */
    public static final Supplier<DataComponentType<GlobalPos>> WIRE_START = COMPONENTS.registerComponentType(
            "wire_start", b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /** Rating and curve of a circuit breaker or fuse item. */
    public static final Supplier<DataComponentType<ProtectionSpec>> PROTECTION = COMPONENTS.registerComponentType(
            "protection", b -> b.persistent(ProtectionSpec.CODEC).networkSynchronized(ProtectionSpec.STREAM_CODEC));

    /** Stored energy and health of a battery item. */
    public static final Supplier<DataComponentType<BatteryCharge>> BATTERY = COMPONENTS.registerComponentType(
            "battery", b -> b.persistent(BatteryCharge.CODEC).networkSynchronized(BatteryCharge.STREAM_CODEC));

    /** Fuel in a diesel generator's tank, kept when it is broken. */
    public static final Supplier<DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> FUEL =
            COMPONENTS.registerComponentType("fuel", b -> b.persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
                    .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC));

    /** Lit hours a used lamp has run (a new one has none, so new lamps stack). */
    public static final Supplier<DataComponentType<Float>> BULB_HOURS = COMPONENTS.registerComponentType(
            "bulb_hours", b -> b.persistent(com.mojang.serialization.Codec.FLOAT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.FLOAT));

    /** A drilling rig's bit wear: blocks drilled. */
    public static final Supplier<DataComponentType<Integer>> BIT_WEAR = COMPONENTS.registerComponentType(
            "bit_wear", b -> b.persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    private KVDataComponents() {}
}
