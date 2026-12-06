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

        private static TagKey<Item> c(String path) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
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

        private static TagKey<Block> c(String path) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path));
        }
    }
}
