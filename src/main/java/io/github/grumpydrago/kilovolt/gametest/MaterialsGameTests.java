package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.data.KVWorldGen;
import io.github.grumpydrago.kilovolt.progression.Milestone;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Phase 12: ores and worldgen, the electric machines, and milestone advancements. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MaterialsGameTests {
    private static final String ROW = "empty_12x3x3";

    private MaterialsGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static ElectricMachineBlockEntity furnace(GameTestHelper h, int x) {
        h.setBlock(at(x), KVBlocks.ARC_FURNACE.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return h.getBlockEntity(at(x));
    }

    /** On a stiff supply the arc furnace draws its full 20 kW and makes silicon (360 kJ) in 18 s; it refuses dirt. */
    @GameTest(template = ROW, timeoutTicks = 500)
    public static void arcFurnaceMakesSilicon(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        ElectricMachineBlockEntity f = furnace(h, 2);
        h.assertTrue(f.insert(new ItemStack(Items.DIRT)).getCount() == 1, "dirt refused");
        h.assertTrue(f.insert(new ItemStack(Items.QUARTZ, 2)).isEmpty(), "quartz accepted");
        h.assertTrue(f.insert(new ItemStack(Items.COAL, 2)).isEmpty(), "coal accepted");
        h.assertTrue(f.insert(new ItemStack(Items.IRON_INGOT)).getCount() == 1, "no third input");
        long[] start = new long[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(f.drawnWatts() > 19_800, "full power, got " + f.drawnWatts()))
                .thenExecute(() -> {
                    start[0] = h.getTick();
                    h.assertTrue(h.getBlockState(at(2)).getValue(MachineBlock.ACTIVE), "lit while working");
                })
                .thenWaitUntil(() -> h.assertTrue(
                        f.items().getStackInSlot(ElectricMachineBlockEntity.OUTPUT).is(KVItems.SILICON.get()),
                        "silicon made"))
                .thenExecute(() -> {
                    long ticks = h.getTick() - start[0];
                    h.assertTrue(ticks > 340 && ticks < 400, "≈ 18 s at 20 kW, took " + ticks + " ticks");
                    h.assertTrue(f.items().getStackInSlot(0).getCount() + f.items().getStackInSlot(1).getCount() == 2,
                            "one quartz and one coal used");
                    h.assertTrue(f.io().extractItem(ElectricMachineBlockEntity.OUTPUT, 1, false)
                            .is(KVItems.SILICON.get()), "hoppers take the output");
                    h.assertTrue(f.io().extractItem(0, 1, true).isEmpty(), "but not the inputs");
                })
                .thenSucceed();
    }

    /** A 5 kW biomass set can't give a 20 kW furnace all it wants: it runs, slower, on what it gets. */
    @GameTest(template = ROW, timeoutTicks = 400)
    public static void arcFurnaceSlowsOnWeakSupply(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.BIOMASS_GENERATOR.get().defaultBlockState()
                .setValue(GeneratorBlock.FACING, Direction.EAST));
        BiomassGeneratorBlockEntity gen = h.getBlockEntity(at(0));
        gen.fuel().insertItem(0, new ItemStack(Items.COAL, 16), false);
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        ElectricMachineBlockEntity f = furnace(h, 2);
        f.insert(new ItemStack(Items.IRON_INGOT, 4));
        f.insert(new ItemStack(Items.COAL, 4));
        double[] progress = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(f.drawnWatts() > 500, "running, got " + f.drawnWatts()))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(f.drawnWatts() < 5_100, "no more than the set makes, got " + f.drawnWatts());
                    progress[0] = f.progress();
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    // 240 kJ steel: 1 s at ≤ 5 kW is at most 1/48 of the way, at full power it'd be 1/12.
                    double step = f.progress() - progress[0];
                    h.assertTrue(step > 0.004 && step < 0.025, "slow progress, " + step + " per second");
                })
                .thenSucceed();
    }

    /** Ores generate (placed features and biome modifiers are loaded), and the refining recipes and tags are. */
    @GameTest(template = ROW, timeoutTicks = 20)
    public static void oresAndRecipesRegistered(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        for (KVWorldGen.Ore ore : KVWorldGen.ORES) {
            h.assertTrue(access.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(ore.configured()),
                    "configured " + ore.name());
            h.assertTrue(access.registryOrThrow(Registries.PLACED_FEATURE).containsKey(ore.placed()),
                    "placed " + ore.name());
            h.assertTrue(access.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).containsKey(ore.modifier()),
                    "biome modifier " + ore.name());
        }
        var recipes = h.getLevel().getRecipeManager();
        h.assertTrue(ElectricRecipe.all(recipes, Machine.ARC_FURNACE).size() >= 4, "arc furnace recipes");
        h.assertTrue(ElectricRecipe.all(recipes, Machine.ELECTROLYTIC_CELL).stream()
                .anyMatch(r -> r.result().is(KVItems.ALUMINIUM_INGOT.get())), "aluminium by electrolysis");
        h.assertTrue(new ItemStack(KVItems.STEEL_INGOT.get()).is(KVTags.Items.INGOTS_STEEL), "c:ingots/steel");
        h.assertTrue(KVBlocks.GALENA_ORE.get().defaultBlockState().is(KVTags.Blocks.ORES_LEAD), "c:ores/lead");
        h.succeed();
    }

    /** A milestone grants its advancement. */
    @GameTest(template = ROW, timeoutTicks = 20)
    public static void milestoneGrantsAdvancement(GameTestHelper h) {
        // A player that never logs in: a logged-in mock would have other mods syncing data to it, and a
        // FakePlayer ignores advancements.
        ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "kv_milestone_test"),
                net.minecraft.server.level.ClientInformation.createDefault());
        var holder = h.getLevel().getServer().getAdvancements().get(KiloVolt.id("black_start"));
        h.assertTrue(holder != null, "advancement loaded");
        h.assertTrue(!player.getAdvancements().getOrStartProgress(holder).isDone(), "not yet");
        Milestone.BLACK_START.award(player);
        h.assertTrue(player.getAdvancements().getOrStartProgress(holder).isDone(), "black start awarded");
        h.succeed();
    }
}
