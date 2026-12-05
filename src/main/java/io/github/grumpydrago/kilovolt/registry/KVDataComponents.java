package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, KiloVolt.MOD_ID);

    /** First end of a wire being strung with a coil of aerial cable. */
    public static final Supplier<DataComponentType<BlockPos>> WIRE_START = COMPONENTS.registerComponentType(
            "wire_start", b -> b.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC));

    private KVDataComponents() {}
}
