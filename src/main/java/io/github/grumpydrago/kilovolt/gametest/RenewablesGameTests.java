package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.ChargeControllerBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ChargeControllerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 7: small renewables, AC coupling into a forming hybrid inverter, MPPT charge controller. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RenewablesGameTests {
    private static final String WIDE = "empty_12x3x3";

    private RenewablesGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block);
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + pos);
        }
        return reading;
    }

    private static void heater(GameTestHelper h, int x, int setting) {
        h.setBlock(at(x), KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(x));
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
    }

    private static GeneratorBlockEntity generator(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block.defaultBlockState().setValue(GeneratorBlock.FACING, Direction.EAST));
        return h.getBlockEntity(at(x));
    }

    /** Geothermal generator at x with lava sources on both z sides, walled in so the lava stays put. */
    private static GeneratorBlockEntity geothermal(GameTestHelper h, int x) {
        for (int z : new int[] {0, 2}) {
            h.setBlock(new BlockPos(x - 1, 1, z), Blocks.STONE);
            h.setBlock(new BlockPos(x + 1, 1, z), Blocks.STONE);
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            h.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
        }
        return generator(h, x, KVBlocks.GEOTHERMAL_GENERATOR.get());
    }

    private static void noon(GameTestHelper h) {
        h.getLevel().setDayTime(6000);
        h.getLevel().setWeatherParameters(12000, 0, false, false);
    }

    /** Two lava sources: 1.6 kW, all of it used by a 2 kW heater alongside the generator. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void geothermalFollowsTheGrid(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 2, 2);
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        GeneratorBlockEntity geo = geothermal(h, 4);
        h.succeedWhen(() -> {
            h.assertTrue(Math.abs(geo.outputWatts() - 1600) < 1, "1.6 kW from two sources, got " + geo.outputWatts());
            h.assertTrue(read(h, at(2)).servedWatts() > 1999, "heater fully served");
        });
    }

    /** No grid-forming source: a grid-following generator must not energise anything. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void followingGeneratorNeverIslands(GameTestHelper h) {
        heater(h, 2, 0);
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        GeneratorBlockEntity geo = geothermal(h, 4);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(geo.lastSurvey().watts() > 0, "lava seen"))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(geo.outputWatts() == 0, "no output, got " + geo.outputWatts());
                    h.assertTrue(!read(h, at(2)).energised(), "heater dead");
                })
                .thenSucceed();
    }

    /** Two metres of water above the turbine: ρgQHη ≈ 314 W. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void microHydroUsesItsHead(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 2, 0);
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        GeneratorBlockEntity hydro = generator(h, 4, KVBlocks.MICRO_HYDRO_TURBINE.get());
        for (int y = 2; y <= 3; y++) {
            for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                h.setBlock(new BlockPos(4 + d[0], y, 1 + d[1]), Blocks.GLASS);
            }
            h.setBlock(new BlockPos(4, y, 1), Blocks.WATER);
        }
        h.succeedWhen(() -> h.assertTrue(Math.abs(hydro.outputWatts() - Hydro.power(2)) < 1,
                "≈ " + Hydro.power(2) + " W, got " + hydro.outputWatts()));
    }

    /** The biomass set forms its own island from coal, burns fuel, and stops on a redstone signal. */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void biomassGeneratorRunsAnIsland(GameTestHelper h) {
        GeneratorBlockEntity gen = generator(h, 0, KVBlocks.BIOMASS_GENERATOR.get());
        BiomassGeneratorBlockEntity biomass = (BiomassGeneratorBlockEntity) gen;
        biomass.fuel().insertItem(0, new ItemStack(Items.COAL, 4), false);
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 2, 2);
        double[] heat = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, at(2)).servedWatts() > 1999, "heater on the biomass set");
                    h.assertTrue(biomass.fuel().getStackInSlot(0).getCount() == 3, "one coal in the firebox");
                    heat[0] = biomass.burner().heatJoules();
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    // 1 s at ~2 kW electric: (2000 + 250) / 0.3 ≈ 7.5 kJ of heat
                    double used = heat[0] - biomass.burner().heatJoules();
                    h.assertTrue(used > 6000 && used < 9000, "heat used " + used);
                })
                .thenExecute(() -> h.setBlock(new BlockPos(0, 1, 0), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(2)).energised(), "stopped by redstone"))
                .thenSucceed();
    }

    /**
     * AC coupling: with the grid gone the hybrid inverter forms the island, and the geothermal surplus
     * (1.6 kW against a 0.5 kW heater) flows back into its battery instead of being curtailed.
     */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void surplusChargesFormingInverter(GameTestHelper h) {
        place(h, 0, KVBlocks.LFP_BATTERY.get());
        BatteryBlockEntity battery = h.getBlockEntity(at(0));
        battery.setCharge(2500, 1);
        h.setBlock(at(1), KVBlocks.HYBRID_INVERTER.get().defaultBlockState()
                .setValue(InverterBlock.FACING, Direction.EAST));
        InverterBlockEntity inverter = h.getBlockEntity(at(1));
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 3, 0);
        place(h, 4, KVBlocks.STANDARD_LV_CABLE.get());
        GeneratorBlockEntity geo = geothermal(h, 5);
        double[] mark = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.FORMING, "forming: " + inverter.mode());
                    h.assertTrue(geo.outputWatts() > 1590, "geothermal not curtailed, got " + geo.outputWatts());
                    h.assertTrue(Math.abs(inverter.acWatts() + 1100) < 30,
                            "≈ 1.1 kW back into the inverter, got " + inverter.acWatts());
                    h.assertTrue(read(h, at(3)).servedWatts() > 499, "heater served");
                    mark[0] = battery.battery().energyWh();
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    // 1.1 kW for 2 s through 96 % and 97 %: ≈ 0.57 Wh
                    double gained = battery.battery().energyWh() - mark[0];
                    h.assertTrue(gained > 0.45 && gained < 0.65, "gained " + gained + " Wh");
                })
                .thenSucceed();
    }

    /** Four panels at noon through the solar inverter: 4 × 250 W × 96 % into the grid. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void solarInverterExportsAtNoon(GameTestHelper h) {
        noon(h);
        // An L of four panels behind the inverter: (0,0) (0,1) (0,2) (1,0).
        for (int z = 0; z <= 2; z++) {
            h.setBlock(new BlockPos(0, 1, z), KVBlocks.SOLAR_PANEL.get());
        }
        h.setBlock(new BlockPos(1, 1, 0), KVBlocks.SOLAR_PANEL.get());
        GeneratorBlockEntity inverter = generator(h, 1, KVBlocks.SOLAR_INVERTER.get());
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 3, 2);
        place(h, 4, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 5, KVBlocks.CREATIVE_GENERATOR.get());
        h.succeedWhen(() -> h.assertTrue(Math.abs(inverter.outputWatts() - 960) < 1,
                "960 W, got " + inverter.outputWatts() + " (" + inverter.lastSurvey() + ")"));
    }

    /** MPPT: three panels straight into a battery, no grid anywhere. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void chargeControllerChargesFromPanels(GameTestHelper h) {
        noon(h);
        for (int x = 0; x <= 2; x++) {
            place(h, x, KVBlocks.SOLAR_PANEL.get());
        }
        h.setBlock(at(3), KVBlocks.CHARGE_CONTROLLER.get().defaultBlockState()
                .setValue(ChargeControllerBlock.FACING, Direction.EAST));
        ChargeControllerBlockEntity controller = h.getBlockEntity(at(3));
        place(h, 4, KVBlocks.LFP_BATTERY.get());
        BatteryBlockEntity battery = h.getBlockEntity(at(4));
        battery.setCharge(1000, 1);
        h.succeedWhen(() -> {
            h.assertTrue(Math.abs(controller.chargingWatts() - 750 * ChargeControllerBlock.EFFICIENCY) < 1,
                    "727.5 W, got " + controller.chargingWatts() + " W from " + controller.array());
            h.assertTrue(battery.battery().energyWh() > 1000, "battery gaining");
        });
    }
}
