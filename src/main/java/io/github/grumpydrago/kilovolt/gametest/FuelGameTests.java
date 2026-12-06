package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.blockentity.DieselGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.multiblock.FireboxHatchBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Other mods' fuels and materials: liquid fuels through the {@code kilovolt:liquid_fuels} data map, and recipes
 * that take {@code c:} tags. The GameTest KubeJS script puts lava into {@code c:diesel}, standing in for another
 * mod's diesel (no dev-runtime mod adds one); without KubeJS the liquid-fuel tests have nothing to burn and pass.
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FuelGameTests {
    private static final String WIDE = "empty_12x3x3";

    private FuelGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static boolean fixture(GameTestHelper h) {
        if (!ModList.get().isLoaded("kubejs")) {
            h.succeed(); // nothing stands in for a modded diesel without the test script
            return false;
        }
        h.assertTrue(LiquidFuel.of(Fluids.LAVA) != null,
                "lava should be in c:diesel (is run/kubejs/server_scripts/kilovolt_gametest.js installed?)");
        return true;
    }

    private static IFluidHandler pipe(GameTestHelper h, BlockPos pos) {
        IFluidHandler handler = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(pos),
                Direction.UP);
        if (handler == null) {
            throw new GameTestAssertException("no fluid handler at " + pos);
        }
        return handler;
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + pos);
        }
        return reading;
    }

    private static DieselGeneratorBlockEntity diesel(GameTestHelper h, int x) {
        h.setBlock(at(x), KVBlocks.DIESEL_GENERATOR.get().defaultBlockState()
                .setValue(GeneratorBlock.FACING, Direction.EAST));
        return h.getBlockEntity(at(x));
    }

    /** A pipe fills the diesel set with a modded engine fuel (not water); it forms an island and burns it. */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void dieselGeneratorRunsOnModdedFuel(GameTestHelper h) {
        if (!fixture(h)) {
            return;
        }
        DieselGeneratorBlockEntity gen = diesel(h, 0);
        IFluidHandler pipe = pipe(h, at(0));
        h.assertTrue(pipe.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0,
                "water is not a fuel");
        h.assertTrue(pipe.fill(new FluidStack(Fluids.LAVA, 2000), IFluidHandler.FluidAction.EXECUTE) == 2000,
                "fuel goes in");
        h.assertTrue(pipe.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "pipes can't drain the tank");
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(2));
        heater.setSetting(2); // 2 kW
        double[] heat = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, at(2)).servedWatts() > 1999, "heater on the diesel set");
                    h.assertTrue(gen.tank().getFluidAmount() < 2000, "fuel metered into the engine");
                    heat[0] = gen.burner().heatJoules();
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    // 1 s at ~2 kW electric: (2000 + 5 % of 20 kW) / 0.38 ≈ 7.9 kJ of heat
                    double used = heat[0] - gen.burner().heatJoules();
                    h.assertTrue(used > 6500 && used < 9500, "heat used " + used);
                })
                .thenSucceed();
    }

    /** Broken, the diesel set drops with its fuel, and placing it back brings the fuel with it. */
    @GameTest(template = WIDE)
    public static void dieselGeneratorKeepsItsFuel(GameTestHelper h) {
        if (!fixture(h)) {
            return;
        }
        DieselGeneratorBlockEntity gen = diesel(h, 0);
        pipe(h, at(0)).fill(new FluidStack(Fluids.LAVA, 3000), IFluidHandler.FluidAction.EXECUTE);
        List<ItemStack> drops = Block.getDrops(h.getBlockState(at(0)), h.getLevel(), h.absolutePos(at(0)), gen);
        h.assertTrue(drops.size() == 1, "one drop");
        SimpleFluidContent fuel = drops.get(0).get(KVDataComponents.FUEL.get());
        h.assertTrue(fuel != null && fuel.getAmount() == 3000, "the item keeps 3 B of fuel");

        h.setBlock(at(4), KVBlocks.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity placed = h.getBlockEntity(at(4));
        placed.applyComponentsFromItemStack(drops.get(0));
        h.assertTrue(placed.tank().getFluidAmount() == 3000, "placed back with its fuel");
        h.succeed();
    }

    /** The steam plant's firebox takes liquid fuel by pipe, and burns solid fuel first. */
    @GameTest(template = WIDE)
    public static void fireboxBurnsLiquidFuel(GameTestHelper h) {
        if (!fixture(h)) {
            return;
        }
        h.setBlock(at(0), KVBlocks.FIREBOX_HATCH.get());
        FireboxHatchBlockEntity hatch = h.getBlockEntity(at(0));
        IFluidHandler pipe = pipe(h, at(0));
        h.assertTrue(pipe.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000,
                "liquid fuel goes in");
        h.assertTrue(pipe.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "pipes can't drain it");
        hatch.fuel().insertItem(0, new ItemStack(Items.COAL), false);

        LiquidFuel lava = LiquidFuel.of(Fluids.LAVA);
        double stock = hatch.heatInStock();
        double expected = FuelBurner.heatOf(1600) + lava.heatOf(1000);
        h.assertTrue(Math.abs(stock - expected) < 1, "stock " + stock + " vs " + expected);
        double coal = hatch.takeOne();
        h.assertTrue(Math.abs(coal - FuelBurner.heatOf(1600)) < 1 && hatch.tank().getFluidAmount() == 1000,
                "coal burnt first");
        double liquid = hatch.takeOne();
        h.assertTrue(Math.abs(liquid - lava.heatOf(50)) < 1 && hatch.tank().getFluidAmount() == 950,
                "then a 50 mB measure of liquid fuel: " + liquid);
        h.succeed();
    }

    /** The server's fuel energy scale reaches the burners: a coal is 24 MJ times the scale (1.2 MJ by default). */
    @GameTest(template = WIDE)
    public static void fuelEnergyScaleApplies(GameTestHelper h) {
        double scale = io.github.grumpydrago.kilovolt.KiloVoltConfig.FUEL_ENERGY_SCALE.get();
        h.assertTrue(FuelBurner.scale() == scale, "burner scale " + FuelBurner.scale() + " vs config " + scale);
        h.assertTrue(Math.abs(FuelBurner.heatOf(1600) - 24e6 * scale) < 1, "coal heat " + FuelBurner.heatOf(1600));
        LiquidFuel diesel = new LiquidFuel(360e6, true);
        h.assertTrue(Math.abs(diesel.heatOf(1000) - 360e6 * scale) < 1, "liquid fuel scaled too");
        h.succeed();
    }

    /**
     * Recipes take common tags: insulation is kelp or any mod's rubber or plastic, and recipes for other mods' dusts
     * only load if some mod has such dusts.
     */
    @GameTest(template = WIDE)
    public static void recipesTakeCommonTags(GameTestHelper h) {
        h.assertTrue(new ItemStack(Items.DRIED_KELP).is(KVTags.Items.INSULATION), "kelp insulates");
        h.assertTrue(new ItemStack(Items.COAL).is(KVTags.Items.REDUCTANTS)
                && new ItemStack(Items.CHARCOAL).is(KVTags.Items.REDUCTANTS), "coal and charcoal reduce");
        h.assertTrue(new ItemStack(Items.QUARTZ).is(KVTags.Items.SILICA), "quartz is silica");
        var recipes = h.getLevel().getRecipeManager();
        h.assertTrue(recipes.byKey(KiloVolt.id("diesel_generator")).isPresent(), "diesel generator recipe");
        h.assertTrue(recipes.byKey(KiloVolt.id("light_lv_cable")).isPresent(), "cable recipe");
        boolean leadDust = BuiltInRegistries.ITEM.getTag(KVTags.Items.DUSTS_LEAD).map(t -> t.size() > 0)
                .orElse(false);
        h.assertTrue(recipes.byKey(KiloVolt.id("smelting/lead_ingot_from_lead_dust")).isPresent() == leadDust,
                "lead dust smelting loads only when some mod has lead dust (has: " + leadDust + ")");
        h.succeed();
    }
}
