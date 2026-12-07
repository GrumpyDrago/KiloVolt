package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Ore generation, roughly where the real minerals turn up: bauxite (a weathering deposit) high and common;
 * galena in mid-depth veins; nickel deep; spodumene (pegmatite) small, deep and scarce; rock salt (an evaporite)
 * in big beds in the stone layers.
 */
public final class KVWorldGen extends DatapackBuiltinEntriesProvider {
    /** One ore: its configured and placed features and the biome modifier that adds it. */
    public record Ore(String name, ResourceKey<ConfiguredFeature<?, ?>> configured, ResourceKey<PlacedFeature> placed,
                      ResourceKey<BiomeModifier> modifier) {
        static Ore of(String name) {
            return new Ore(name, ResourceKey.create(Registries.CONFIGURED_FEATURE, KiloVolt.id("ore_" + name)),
                    ResourceKey.create(Registries.PLACED_FEATURE, KiloVolt.id("ore_" + name)),
                    ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KiloVolt.id("add_ore_" + name)));
        }
    }

    public static final Ore BAUXITE = Ore.of("bauxite");
    public static final Ore GALENA = Ore.of("galena");
    public static final Ore NICKEL = Ore.of("nickel");
    public static final Ore SPODUMENE = Ore.of("spodumene");
    public static final Ore ROCK_SALT = Ore.of("rock_salt");
    public static final List<Ore> ORES = List.of(BAUXITE, GALENA, NICKEL, SPODUMENE, ROCK_SALT);

    static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.CONFIGURED_FEATURE, KVWorldGen::configured)
            .add(Registries.PLACED_FEATURE, KVWorldGen::placed)
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KVWorldGen::modifiers);

    KVWorldGen(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup, BUILDER, Set.of(KiloVolt.MOD_ID));
    }

    private static void configured(BootstrapContext<ConfiguredFeature<?, ?>> ctx) {
        ore(ctx, BAUXITE, KVBlocks.BAUXITE_ORE.get(), KVBlocks.DEEPSLATE_BAUXITE_ORE.get(), 10, 0);
        ore(ctx, GALENA, KVBlocks.GALENA_ORE.get(), KVBlocks.DEEPSLATE_GALENA_ORE.get(), 9, 0);
        ore(ctx, NICKEL, KVBlocks.NICKEL_ORE.get(), KVBlocks.DEEPSLATE_NICKEL_ORE.get(), 7, 0);
        ore(ctx, SPODUMENE, KVBlocks.SPODUMENE_ORE.get(), KVBlocks.DEEPSLATE_SPODUMENE_ORE.get(), 5, 0.3f);
        ctx.register(ROCK_SALT.configured(), new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(
                List.of(OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES),
                        KVBlocks.ROCK_SALT_ORE.get().defaultBlockState())), 12, 0)));
    }

    private static void ore(BootstrapContext<ConfiguredFeature<?, ?>> ctx, Ore ore, Block stone, Block deepslate,
            int size, float discardOnAir) {
        List<OreConfiguration.TargetBlockState> targets = List.of(
                OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), stone.defaultBlockState()),
                OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES),
                        deepslate.defaultBlockState()));
        ctx.register(ore.configured(), new ConfiguredFeature<>(Feature.ORE,
                new OreConfiguration(targets, size, discardOnAir)));
    }

    private static void placed(BootstrapContext<PlacedFeature> ctx) {
        place(ctx, BAUXITE, 8, HeightRangePlacement.triangle(VerticalAnchor.absolute(16), VerticalAnchor.absolute(112)));
        place(ctx, GALENA, 8, HeightRangePlacement.triangle(VerticalAnchor.absolute(-24), VerticalAnchor.absolute(56)));
        place(ctx, NICKEL, 5, HeightRangePlacement.triangle(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(24)));
        place(ctx, ROCK_SALT, 4, HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.absolute(64)));
        place(ctx, SPODUMENE, 3, HeightRangePlacement.uniform(VerticalAnchor.absolute(-48), VerticalAnchor.absolute(32)));
    }

    private static void place(BootstrapContext<PlacedFeature> ctx, Ore ore, int count, PlacementModifier height) {
        HolderGetter<ConfiguredFeature<?, ?>> features = ctx.lookup(Registries.CONFIGURED_FEATURE);
        ctx.register(ore.placed(), new PlacedFeature(features.getOrThrow(ore.configured()),
                List.of(CountPlacement.of(count), InSquarePlacement.spread(), height, BiomeFilter.biome())));
    }

    private static void modifiers(BootstrapContext<BiomeModifier> ctx) {
        var biomes = ctx.lookup(Registries.BIOME);
        var placed = ctx.lookup(Registries.PLACED_FEATURE);
        for (Ore ore : ORES) {
            ctx.register(ore.modifier(), new BiomeModifiers.AddFeaturesBiomeModifier(
                    biomes.getOrThrow(BiomeTags.IS_OVERWORLD), HolderSet.direct(placed.getOrThrow(ore.placed())),
                    GenerationStep.Decoration.UNDERGROUND_ORES));
        }
    }
}
