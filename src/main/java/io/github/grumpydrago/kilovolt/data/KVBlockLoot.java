package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVBlocks;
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
        KVBlocks.BLOCKS.getEntries().forEach(b -> dropSelf(b.get()));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return KVBlocks.BLOCKS.getEntries().stream().map(e -> (Block) e.get()).toList();
    }
}
