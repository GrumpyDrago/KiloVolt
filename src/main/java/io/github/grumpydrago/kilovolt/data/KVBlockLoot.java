package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;

/** Every KiloVolt block drops itself. */
final class KVBlockLoot extends BlockLootSubProvider {
    KVBlockLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        Set<Block> keepsRating = Set.of(KVBlocks.CIRCUIT_BREAKER.get(), KVBlocks.FUSE.get(),
                KVBlocks.MV_CIRCUIT_BREAKER.get(), KVBlocks.HV_CIRCUIT_BREAKER.get());
        for (var entry : KVBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block == KVBlocks.LIGHT_BEAM.get()) {
                continue; // no drops (and no loot table)
            }
            if (block instanceof io.github.grumpydrago.kilovolt.block.BatteryBlock) {
                // Batteries keep their charge and health.
                add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(block).apply(CopyComponentsFunction
                                .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(KVDataComponents.BATTERY.get()))))));
            } else if (block == KVBlocks.DIESEL_GENERATOR.get()) {
                // A diesel set keeps the fuel in its tank.
                add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(block).apply(CopyComponentsFunction
                                .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(KVDataComponents.FUEL.get()))))));
            } else if (keepsRating.contains(block)) {
                // The dropped breaker / fuse keeps its rating and curve.
                add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(block).apply(CopyComponentsFunction
                                .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(KVDataComponents.PROTECTION.get()))))));
            } else if (ORE_DROPS.containsKey(entry.getId().getPath())) {
                var drop = ORE_DROPS.get(entry.getId().getPath());
                add(block, ore(block, drop.item().get(), drop.min(), drop.max()));
            } else {
                dropSelf(block);
            }
        }
    }

    private record OreDrop(java.util.function.Supplier<? extends net.minecraft.world.item.Item> item, float min,
                           float max) {}

    /** What each ore drops (Silk Touch gives the ore; Fortune adds more). */
    private static final java.util.Map<String, OreDrop> ORE_DROPS = java.util.Map.of(
            "bauxite_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.BAUXITE, 1, 3),
            "deepslate_bauxite_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.BAUXITE, 1, 3),
            "galena_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.RAW_LEAD, 1, 1),
            "deepslate_galena_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.RAW_LEAD, 1, 1),
            "nickel_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.RAW_NICKEL, 1, 1),
            "deepslate_nickel_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.RAW_NICKEL, 1, 1),
            "spodumene_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.SPODUMENE, 1, 2),
            "deepslate_spodumene_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.SPODUMENE, 1, 2),
            "rock_salt_ore", new OreDrop(io.github.grumpydrago.kilovolt.registry.KVItems.SALT, 2, 4));

    private LootTable.Builder ore(Block block, net.minecraft.world.item.Item item, float min, float max) {
        var enchantments = registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        return createSilkTouchDispatchTable(block, applyExplosionDecay(block, LootItem.lootTableItem(item)
                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                        net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(min, max)))
                .apply(net.minecraft.world.level.storage.loot.functions.ApplyBonusCount.addOreBonusCount(
                        enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE)))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return KVBlocks.BLOCKS.getEntries().stream().map(e -> (Block) e.get()).toList();
    }
}
