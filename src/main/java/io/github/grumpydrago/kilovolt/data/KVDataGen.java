package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Run with {@code gradlew runData}; output goes to src/generated/resources. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class KVDataGen {
    private KVDataGen() {}

    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        DataGenerator gen = event.getGenerator();
        PackOutput output = gen.getPackOutput();
        ExistingFileHelper files = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();

        gen.addProvider(event.includeClient(), new KVBlockStates(output, files));
        gen.addProvider(event.includeClient(), new KVLanguage(output));
        gen.addProvider(event.includeClient(), new KVGuideBook(output));

        gen.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(KVBlockLoot::new, LootContextParamSets.BLOCK)), lookup));
        gen.addProvider(event.includeServer(), new KVRecipes(output, lookup));
        KVBlockTags blockTags = gen.addProvider(event.includeServer(), new KVBlockTags(output, lookup, files));
        gen.addProvider(event.includeServer(), new KVItemTags(output, lookup, blockTags.contentsGetter(), files));
        gen.addProvider(event.includeServer(), new KVFluidTags(output, lookup, files));
        gen.addProvider(event.includeServer(), new KVWorldGen(output, lookup));
        gen.addProvider(event.includeServer(), new KVDataMapsProvider(output, lookup));
        gen.addProvider(event.includeServer(), new net.neoforged.neoforge.common.data.AdvancementProvider(output,
                lookup, files, java.util.List.of(new KVAdvancements())));
    }
}
