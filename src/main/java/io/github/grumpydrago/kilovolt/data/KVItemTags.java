package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Item tags: the {@code c:} material tags, and block tags copied over. */
final class KVItemTags extends ItemTagsProvider {
    KVItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
            CompletableFuture<TagLookup<Block>> blockTags, ExistingFileHelper files) {
        super(output, lookup, blockTags, KiloVolt.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        copy(Tags.Blocks.ORES, Tags.Items.ORES);
        copy(Tags.Blocks.ORES_IN_GROUND_STONE, Tags.Items.ORES_IN_GROUND_STONE);
        copy(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, Tags.Items.ORES_IN_GROUND_DEEPSLATE);
        copy(Tags.Blocks.STORAGE_BLOCKS, Tags.Items.STORAGE_BLOCKS);
        copy(io.github.grumpydrago.kilovolt.registry.KVTags.Blocks.ORES_BAUXITE, KVTags.Items.ORES_BAUXITE);
        copy(KVTags.Blocks.ORES_LEAD, KVTags.Items.ORES_LEAD);
        copy(KVTags.Blocks.ORES_NICKEL, KVTags.Items.ORES_NICKEL);
        copy(KVTags.Blocks.ORES_LITHIUM, KVTags.Items.ORES_LITHIUM);
        copy(KVTags.Blocks.STORAGE_ALUMINUM, KVTags.Items.STORAGE_ALUMINUM);
        copy(KVTags.Blocks.STORAGE_LEAD, KVTags.Items.STORAGE_LEAD);
        copy(KVTags.Blocks.STORAGE_NICKEL, KVTags.Items.STORAGE_NICKEL);
        copy(KVTags.Blocks.STORAGE_STEEL, KVTags.Items.STORAGE_STEEL);

        tag(KVTags.Items.INGOTS_ALUMINUM).add(KVItems.ALUMINIUM_INGOT.get());
        tag(KVTags.Items.INGOTS_LEAD).add(KVItems.LEAD_INGOT.get());
        tag(KVTags.Items.INGOTS_NICKEL).add(KVItems.NICKEL_INGOT.get());
        tag(KVTags.Items.INGOTS_STEEL).add(KVItems.STEEL_INGOT.get());
        tag(Tags.Items.INGOTS).addTags(KVTags.Items.INGOTS_ALUMINUM, KVTags.Items.INGOTS_LEAD,
                KVTags.Items.INGOTS_NICKEL, KVTags.Items.INGOTS_STEEL);
        tag(KVTags.Items.RAW_LEAD).add(KVItems.RAW_LEAD.get());
        tag(KVTags.Items.RAW_NICKEL).add(KVItems.RAW_NICKEL.get());
        tag(Tags.Items.RAW_MATERIALS).addTags(KVTags.Items.RAW_LEAD, KVTags.Items.RAW_NICKEL);
        tag(KVTags.Items.GEMS_BAUXITE).add(KVItems.BAUXITE.get());
        tag(KVTags.Items.GEMS_SPODUMENE).add(KVItems.SPODUMENE.get());
        tag(KVTags.Items.DUSTS_ALUMINA).add(KVItems.ALUMINA.get());
        tag(KVTags.Items.SILICON).add(KVItems.SILICON.get());
        tag(ItemTags.BEACON_PAYMENT_ITEMS).add(KVItems.ALUMINIUM_INGOT.get(), KVItems.LEAD_INGOT.get(),
                KVItems.NICKEL_INGOT.get(), KVItems.STEEL_INGOT.get());
    }
}
