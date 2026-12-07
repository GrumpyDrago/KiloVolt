package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVFluids;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Our gases in the shared {@code c:} fluid tags, so other mods' machines take them (and the fuel map finds them). */
final class KVFluidTags extends FluidTagsProvider {
    KVFluidTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, KiloVolt.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(KVTags.Fluids.HYDROGEN).add(KVFluids.HYDROGEN.fluid().get());
        tag(KVTags.Fluids.CHLORINE).add(KVFluids.CHLORINE.fluid().get());
    }
}
