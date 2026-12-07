package io.github.grumpydrago.kilovolt.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Tags. Metals and ores use the shared {@code c:} convention, so other mods' lead, nickel, aluminium, steel and
 * silicon work in KiloVolt recipes (and ours in theirs).
 */
public final class KVTags {
    private KVTags() {}

    public static final class Items {
        private Items() {}

        public static final TagKey<Item> INGOTS_ALUMINUM = c("ingots/aluminum");
        public static final TagKey<Item> INGOTS_LEAD = c("ingots/lead");
        public static final TagKey<Item> INGOTS_NICKEL = c("ingots/nickel");
        public static final TagKey<Item> INGOTS_STEEL = c("ingots/steel");
        public static final TagKey<Item> RAW_LEAD = c("raw_materials/lead");
        public static final TagKey<Item> RAW_NICKEL = c("raw_materials/nickel");
        public static final TagKey<Item> SILICON = c("silicon");
        public static final TagKey<Item> GEMS_BAUXITE = c("gems/bauxite");
        public static final TagKey<Item> GEMS_SPODUMENE = c("gems/spodumene");
        public static final TagKey<Item> DUSTS_ALUMINA = c("dusts/alumina");
        public static final TagKey<Item> ORES_BAUXITE = c("ores/bauxite");
        public static final TagKey<Item> ORES_LEAD = c("ores/lead");
        public static final TagKey<Item> ORES_NICKEL = c("ores/nickel");
        public static final TagKey<Item> ORES_LITHIUM = c("ores/lithium");
        public static final TagKey<Item> STORAGE_ALUMINUM = c("storage_blocks/aluminum");
        public static final TagKey<Item> STORAGE_LEAD = c("storage_blocks/lead");
        public static final TagKey<Item> STORAGE_NICKEL = c("storage_blocks/nickel");
        public static final TagKey<Item> STORAGE_STEEL = c("storage_blocks/steel");
        public static final TagKey<Item> INGOTS_ELECTRICAL_STEEL = c("ingots/electrical_steel");
        // Other mods' dusts (from ore-doubling machines), smelted into our ingots.
        public static final TagKey<Item> DUSTS_IRON = c("dusts/iron");
        public static final TagKey<Item> DUSTS_LEAD = c("dusts/lead");
        public static final TagKey<Item> DUSTS_NICKEL = c("dusts/nickel");
        public static final TagKey<Item> DUSTS_ALUMINUM = c("dusts/aluminum");
        public static final TagKey<Item> DUSTS_STEEL = c("dusts/steel");
        public static final TagKey<Item> DUSTS_LITHIUM_CARBONATE = c("dusts/lithium_carbonate");

        // What KiloVolt recipes accept, so other mods' materials work too (each lists ours or vanilla's first).
        /** Cable insulation: dried kelp, or any mod's rubber or plastic. */
        public static final TagKey<Item> INSULATION = kv("insulation");
        /** Carbon for smelting reductions and steelmaking: coal, charcoal, coke, coal dust. */
        public static final TagKey<Item> REDUCTANTS = kv("reductants");
        /** Quartz (gems or dust) for silicon. */
        public static final TagKey<Item> SILICA = kv("silica");
        /** Lithium for LFP cells: our lithium carbonate, or other mods' lithium. */
        public static final TagKey<Item> LITHIUM = kv("lithium");
        /** Control electronics: our circuit board, or another mod's basic circuit. */
        public static final TagKey<Item> CIRCUITS = kv("circuits");
        /** Advanced electronics: our advanced circuit board, or another mod's advanced circuit. */
        public static final TagKey<Item> ADVANCED_CIRCUITS = kv("advanced_circuits");
        /** Vulcanised rubber: ours or any mod's. */
        public static final TagKey<Item> RUBBER = kv("rubber");
        /** PVC: ours or any mod's plastic. */
        public static final TagKey<Item> PVC = kv("pvc");
        /** Sulfur for vulcanising and batteries: ours, other mods' sulfur dust, or gunpowder. */
        public static final TagKey<Item> SULFUR = kv("sulfur");
        /** Limestone for quicklime: calcite or dripstone, or other mods' limestone. */
        public static final TagKey<Item> LIMESTONE = kv("limestone");
        /** Plants the jaw crusher presses for latex. */
        public static final TagKey<Item> LATEX_PLANTS = kv("latex_plants");

        public static final TagKey<Item> DUSTS_SALT = c("dusts/salt");
        public static final TagKey<Item> DUSTS_SULFUR = c("dusts/sulfur");
        public static final TagKey<Item> ORES_SALT = c("ores/salt");
        public static final TagKey<Item> WIRES_COPPER = c("wires/copper");
        public static final TagKey<Item> WIRES_ALUMINUM = c("wires/aluminum");
        public static final TagKey<Item> PLATES_STEEL = c("plates/steel");
        public static final TagKey<Item> PLATES_COPPER = c("plates/copper");
        public static final TagKey<Item> PLATES_ALUMINUM = c("plates/aluminum");
        public static final TagKey<Item> PLATES_LEAD = c("plates/lead");

        private static TagKey<Item> c(String path) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        }

        private static TagKey<Item> kv(String path) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("kilovolt", path));
        }
    }

    public static final class Fluids {
        private Fluids() {}

        public static final TagKey<net.minecraft.world.level.material.Fluid> HYDROGEN = c("hydrogen");
        public static final TagKey<net.minecraft.world.level.material.Fluid> CHLORINE = c("chlorine");

        private static TagKey<net.minecraft.world.level.material.Fluid> c(String path) {
            return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", path));
        }
    }

    public static final class Blocks {
        private Blocks() {}

        public static final TagKey<Block> ORES_BAUXITE = c("ores/bauxite");
        public static final TagKey<Block> ORES_LEAD = c("ores/lead");
        public static final TagKey<Block> ORES_NICKEL = c("ores/nickel");
        public static final TagKey<Block> ORES_LITHIUM = c("ores/lithium");
        public static final TagKey<Block> STORAGE_ALUMINUM = c("storage_blocks/aluminum");
        public static final TagKey<Block> STORAGE_LEAD = c("storage_blocks/lead");
        public static final TagKey<Block> STORAGE_NICKEL = c("storage_blocks/nickel");
        public static final TagKey<Block> STORAGE_STEEL = c("storage_blocks/steel");
        public static final TagKey<Block> ORES_SALT = c("ores/salt");

        private static TagKey<Block> c(String path) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path));
        }
    }
}
