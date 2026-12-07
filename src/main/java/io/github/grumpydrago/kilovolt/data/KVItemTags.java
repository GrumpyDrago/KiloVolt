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

    private static net.minecraft.resources.ResourceLocation c(String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", path);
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
        tag(KVTags.Items.INGOTS_ELECTRICAL_STEEL).add(KVItems.ELECTRICAL_STEEL.get());
        tag(KVTags.Items.DUSTS_LITHIUM_CARBONATE).add(KVItems.LITHIUM_CARBONATE.get());

        // Accepted in recipes: ours or vanilla's, plus other mods' equivalents (optional: fine if absent).
        tag(KVTags.Items.INSULATION).add(net.minecraft.world.item.Items.DRIED_KELP)
                .add(KVItems.RUBBER.get(), KVItems.PVC.get()).addOptionalTag(c("rubbers")).addOptionalTag(c("rubber")).addOptionalTag(c("plastics"))
                .addOptionalTag(c("plastic")).addOptionalTag(c("plates/plastic")).addOptionalTag(c("sheets/plastic"));
        tag(KVTags.Items.REDUCTANTS).addTag(ItemTags.COALS)
                .addOptionalTag(c("coal_coke")).addOptionalTag(c("gems/coal_coke")).addOptionalTag(c("dusts/coal_coke"))
                .addOptionalTag(c("dusts/coal")).addOptionalTag(c("dusts/charcoal"));
        tag(KVTags.Items.SILICA).addTag(Tags.Items.GEMS_QUARTZ).addOptionalTag(c("dusts/quartz"));
        tag(KVTags.Items.LITHIUM).addTag(KVTags.Items.DUSTS_LITHIUM_CARBONATE)
                .addOptionalTag(c("dusts/lithium")).addOptionalTag(c("ingots/lithium"));
        tag(KVTags.Items.CIRCUITS).add(KVItems.CIRCUIT_BOARD.get()).addOptionalTag(c("circuits/basic"));
        tag(KVTags.Items.ADVANCED_CIRCUITS).add(KVItems.ADVANCED_CIRCUIT_BOARD.get())
                .addOptionalTag(c("circuits/advanced"));
        tag(KVTags.Items.RUBBER).add(KVItems.RUBBER.get()).addOptionalTag(c("rubbers")).addOptionalTag(c("rubber"));
        tag(KVTags.Items.PVC).add(KVItems.PVC.get()).addOptionalTag(c("plastics/pvc")).addOptionalTag(c("plastics"))
                .addOptionalTag(c("plastic")).addOptionalTag(c("plates/plastic")).addOptionalTag(c("sheets/plastic"));
        tag(KVTags.Items.DUSTS_SULFUR).add(KVItems.SULFUR.get());
        tag(KVTags.Items.SULFUR).addTag(KVTags.Items.DUSTS_SULFUR).add(net.minecraft.world.item.Items.GUNPOWDER)
                .addOptionalTag(c("gems/sulfur"));
        tag(KVTags.Items.LIMESTONE).add(net.minecraft.world.item.Items.CALCITE,
                net.minecraft.world.item.Items.DRIPSTONE_BLOCK).addOptionalTag(c("stones/limestone"))
                .addOptionalTag(c("limestone"));
        tag(KVTags.Items.LATEX_PLANTS).add(net.minecraft.world.item.Items.DANDELION);
        tag(KVTags.Items.DUSTS_SALT).add(KVItems.SALT.get());
        tag(KVTags.Items.WIRES_COPPER).add(KVItems.COPPER_WIRE.get());
        tag(KVTags.Items.WIRES_ALUMINUM).add(KVItems.ALUMINIUM_WIRE.get());
        tag(KVTags.Items.PLATES_STEEL).add(KVItems.STEEL_SHEET.get());
        tag(KVTags.Items.PLATES_COPPER).add(KVItems.COPPER_SHEET.get());
        tag(KVTags.Items.PLATES_ALUMINUM).add(KVItems.ALUMINIUM_SHEET.get());
        tag(KVTags.Items.PLATES_LEAD).add(KVItems.LEAD_SHEET.get());
        tag(Tags.Items.DUSTS).addTags(KVTags.Items.DUSTS_SALT, KVTags.Items.DUSTS_SULFUR);
        copy(KVTags.Blocks.ORES_SALT, KVTags.Items.ORES_SALT);

        tag(ItemTags.BEACON_PAYMENT_ITEMS).add(KVItems.ALUMINIUM_INGOT.get(), KVItems.LEAD_INGOT.get(),
                KVItems.NICKEL_INGOT.get(), KVItems.STEEL_INGOT.get());
    }
}
