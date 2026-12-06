package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.multiblock.BessBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.FireboxHatchBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.HydroPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.LargeWindBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.MultiblockPattern;
import io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.SteamPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.WaterIntakeBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.plant.Reservoir;
import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;
import java.util.Map;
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

/** Phase 8: multiblock power stations. Each plant faces east with its controller at x = 1 (or 3), z = 5. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PowerStationGameTests {
    static final String BIG = "empty_16x12x16";

    private PowerStationGameTests() {}

    static BlockPos p(int x, int y) {
        return new BlockPos(x, y, 5);
    }

    static Reading read(GameTestHelper h, BlockPos pos) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + pos);
        }
        return reading;
    }

    static void heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
    }

    /** Builds {@code pattern} for a controller at {@code controller} (relative) facing east. */
    static void build(GameTestHelper h, MultiblockPattern pattern, BlockPos controller, Block controllerBlock,
                              Map<Character, Block> blocks) {
        BlockPos abs = h.absolutePos(controller);
        pattern.forEachCell(abs, Direction.EAST,
                (pos, ch) -> h.getLevel().setBlockAndUpdate(pos, blocks.get(ch).defaultBlockState()));
        h.setBlock(controller, controllerBlock.defaultBlockState().setValue(PlantControllerBlock.FACING, Direction.EAST));
    }

    /** MV cable → pad transformer (LV side facing {@code lvSide}) at x, x+1. */
    static void stepDown(GameTestHelper h, int x, int y, Direction lvSide) {
        h.setBlock(p(x, y), KVBlocks.MV_CABLE.get());
        h.setBlock(p(x + (lvSide == Direction.EAST ? 1 : -1), y),
                KVBlocks.PAD_TRANSFORMER.get().defaultBlockState().setValue(TransformerBlock.FACING, lvSide));
    }

    static void waterColumn(GameTestHelper h, int x, int y0, int y1, int z) {
        for (int y = y0; y <= y1; y++) {
            for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                h.setBlock(new BlockPos(x + d[0], y, z + d[1]), Blocks.GLASS);
            }
            h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        }
    }

    // ---- steam ------------------------------------------------------------------------------

    /**
     * Steam plant from cold: forms, but can't fire without station supply; a temporary supply (creative
     * generator) black-starts it; once it makes steam it supplies itself and carries a 2 kW heater through a pad
     * transformer, burning coal and feed water; breaking a casing takes it off the grid.
     */
    @GameTest(template = BIG, timeoutTicks = 900)
    public static void steamPlantRaisesSteamAndRuns(GameTestHelper h) {
        build(h, SteamPlantBlockEntity.PATTERN, p(1, 2), KVBlocks.STEAM_PLANT_CONTROLLER.get(), Map.of(
                'B', KVBlocks.BOILER_CASING.get(), 'T', KVBlocks.TURBINE_CASING.get(),
                'F', KVBlocks.FIREBOX_HATCH.get(), 'W', KVBlocks.WATER_INTAKE.get(),
                'G', KVBlocks.GENERATOR_TERMINAL.get()));
        // Firebox at (1,1,5); water intake at (3,1,4) with a contained water source beside it at (3,1,3).
        FireboxHatchBlockEntity hatch = h.getBlockEntity(p(1, 1));
        // A stack of coal blocks: at the default fuel scale, raising steam alone burns ~170 MJ (a dozen blocks).
        hatch.fuel().insertItem(0, new ItemStack(Items.COAL_BLOCK, 64), false);
        for (BlockPos g : new BlockPos[] {new BlockPos(2, 1, 3), new BlockPos(4, 1, 3), new BlockPos(3, 1, 2),
                new BlockPos(3, 2, 3), new BlockPos(3, 0, 3)}) {
            h.setBlock(g, Blocks.GLASS);
        }
        h.setBlock(new BlockPos(3, 1, 3), Blocks.WATER);
        stepDown(h, 6, 2, Direction.EAST); // terminal at (5,2,5)
        h.setBlock(p(8, 2), KVBlocks.HEAVY_LV_CABLE.get());
        heater(h, p(9, 2), 2);
        SteamPlantBlockEntity plant = h.getBlockEntity(p(1, 2));
        WaterIntakeBlockEntity intake = h.getBlockEntity(new BlockPos(3, 1, 4));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(plant.isFormed(), "formed: " + plant.structure().problem()))
                .thenExecute(() -> h.assertTrue(plant.availableWatts() < 1000, "cold boiler"))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(plant.boiler().pressure() < 0.01, "no station supply, no firing: "
                            + plant.boiler().pressure());
                    h.assertTrue(plant.statusMessage().getString().contains("station supply"),
                            plant.statusMessage().getString());
                    h.setBlock(new BlockPos(8, 2, 4), KVBlocks.CREATIVE_GENERATOR.get()); // black-start supply
                })
                .thenWaitUntil(() -> h.assertTrue(plant.availableWatts() > 150_000, "raising steam on station supply: "
                        + plant.boiler().pressure()))
                .thenExecute(() -> h.setBlock(new BlockPos(8, 2, 4), Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, p(9, 2)).servedWatts() > 1999, "heater on steam power");
                    h.assertTrue(Math.abs(plant.outputWatts() - 2000) < 100, "≈ 2 kW out, got " + plant.outputWatts());
                })
                .thenExecute(() -> {
                    h.assertTrue(hatch.fuel().getStackInSlot(0).getCount() < 64, "coal burnt");
                    h.assertTrue(intake.sources() == 1, "intake sees the water");
                    h.assertTrue(read(h, p(6, 2)).volts() > 10_000, "11 kV side");
                })
                .thenExecute(() -> h.setBlock(new BlockPos(2, 3, 6), Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(!plant.isFormed(), "broken");
                    h.assertTrue(!read(h, p(9, 2)).energised(), "heater dead");
                })
                .thenSucceed();
    }

    // ---- hydro ------------------------------------------------------------------------------

    static final Map<Character, Block> HYDRO_PARTS = Map.of(
            'H', KVBlocks.HYDRO_CASING.get(), 'I', KVBlocks.PENSTOCK_INTAKE.get(),
            'G', KVBlocks.GENERATOR_TERMINAL.get());

    /** Six metres of head and six blocks of reservoir: ρ g (2 × 6/1000) 6 × 0.9 ≈ 636 W, enough for 0.5 kW. */
    @GameTest(template = BIG, timeoutTicks = 300)
    public static void hydroPlantRunsOnItsHead(GameTestHelper h) {
        build(h, HydroPlantBlockEntity.PATTERN, p(1, 2), KVBlocks.HYDRO_PLANT_CONTROLLER.get(), HYDRO_PARTS);
        waterColumn(h, 2, 4, 9, 5); // intake at (2,3,5)
        stepDown(h, 4, 2, Direction.EAST); // terminal at (3,2,5)
        h.setBlock(p(6, 2), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, p(7, 2), 0);
        HydroPlantBlockEntity plant = h.getBlockEntity(p(1, 2));
        double expected = Hydro.power(6, HydroPlantBlockEntity.MAX_FLOW * 6 / HydroPlantBlockEntity.FULL_FLOW_VOLUME,
                HydroPlantBlockEntity.EFFICIENCY);
        h.succeedWhen(() -> {
            h.assertTrue(plant.head() == 6 && plant.volume() == 6, "head " + plant.head() + ", volume " + plant.volume());
            h.assertTrue(Math.abs(plant.availableWatts() - expected) < 1, "≈ " + expected + " W, got "
                    + plant.availableWatts());
            h.assertTrue(read(h, p(7, 2)).servedWatts() > 499, "heater on hydro power");
        });
    }

    /** A formed plant holds its chunks loaded (all the chunks its parts are in) and lets go when broken. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void formedPlantHoldsItsChunks(GameTestHelper h) {
        build(h, HydroPlantBlockEntity.PATTERN, p(1, 2), KVBlocks.HYDRO_PLANT_CONTROLLER.get(), HYDRO_PARTS);
        waterColumn(h, 2, 4, 9, 5);
        HydroPlantBlockEntity plant = h.getBlockEntity(p(1, 2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(plant.isFormed(), "formed"))
                .thenExecute(() -> {
                    long own = net.minecraft.world.level.ChunkPos.asLong(h.absolutePos(p(1, 2)));
                    h.assertTrue(plant.forcedChunks().contains(own), "its own chunk is held: " + plant.forcedChunks());
                    h.getLevel().setBlockAndUpdate(java.util.Objects.requireNonNull(plant.structure().terminal()),
                            net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); // break the terminal
                    plant.recheck();
                })
                .thenWaitUntil(() -> h.assertTrue(!plant.isFormed() && plant.forcedChunks().isEmpty(),
                        "broken: tickets released"))
                .thenSucceed();
    }

    /**
     * Pumped storage: with redstone it pumps from the grid until the basin is full, then (grid gone) generates
     * for the heater from what it pumped.
     */
    @GameTest(template = BIG, timeoutTicks = 400)
    public static void pumpedStoragePumpsThenGenerates(GameTestHelper h) {
        build(h, HydroPlantBlockEntity.PATTERN, p(1, 2), KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), HYDRO_PARTS);
        waterColumn(h, 2, 4, 9, 5);
        h.setBlock(p(0, 2), Blocks.REDSTONE_BLOCK);
        stepDown(h, 4, 2, Direction.EAST);
        h.setBlock(p(6, 2), KVBlocks.HEAVY_LV_CABLE.get());
        heater(h, p(7, 2), 2);
        h.setBlock(p(8, 2), KVBlocks.CREATIVE_GENERATOR.get());
        HydroPlantBlockEntity plant = h.getBlockEntity(p(1, 2));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(plant.mode() == HydroPlantBlockEntity.Mode.PUMPING, "pumping: " + plant.mode());
                    h.assertTrue(plant.outputWatts() < -100_000, "drawing ~130 kW, got " + plant.outputWatts());
                })
                .thenWaitUntil(() -> h.assertTrue(plant.reservoir().fill() > 0.999, "basin full: "
                        + plant.reservoir().fill()))
                .thenExecute(() -> {
                    double full = 6 * 1000 * 9.81 * 6 * Reservoir.EFFICIENCY;
                    h.assertTrue(Math.abs(plant.reservoir().energyJoules() - full) < 1000, "stored "
                            + plant.reservoir().energyJoules());
                    h.setBlock(p(0, 2), Blocks.AIR);
                    h.setBlock(p(8, 2), Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(plant.mode() == HydroPlantBlockEntity.Mode.GENERATING, "generating");
                    h.assertTrue(read(h, p(7, 2)).servedWatts() > 1999, "heater on stored water");
                    h.assertTrue(plant.reservoir().fill() < 0.999, "basin draining");
                })
                .thenSucceed();
    }

    // ---- wind -------------------------------------------------------------------------------

    /** A nacelle on eight tower sections over a terminal forms; removing a section breaks it. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void largeWindTurbineForms(GameTestHelper h) {
        h.setBlock(p(5, 1), KVBlocks.GENERATOR_TERMINAL.get());
        for (int y = 2; y <= 8; y++) {
            h.setBlock(p(5, y), KVBlocks.WIND_TOWER.get());
        }
        h.setBlock(p(5, 10), KVBlocks.WIND_NACELLE.get().defaultBlockState()
                .setValue(PlantControllerBlock.FACING, Direction.EAST));
        LargeWindBlockEntity wind = h.getBlockEntity(p(5, 10));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!wind.isFormed() && wind.structure().problem() != null
                        && wind.structure().problem().key().equals("tower_short"), "7 sections are too few"))
                .thenExecute(() -> {
                    h.setBlock(p(5, 9), KVBlocks.WIND_TOWER.get());
                    wind.recheck();
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(wind.isFormed(), "formed: " + wind.structure().problem());
                    h.assertTrue(wind.getBlockState().getValue(PlantControllerBlock.FORMED), "FORMED state");
                    h.assertTrue(wind.availableWatts() >= 0 && wind.availableWatts() <= LargeWindBlockEntity.RATED_WATTS,
                            "available " + wind.availableWatts());
                })
                .thenExecute(() -> {
                    h.setBlock(p(5, 4), Blocks.AIR);
                    wind.recheck();
                    h.assertTrue(!wind.isFormed(), "broken tower");
                })
                .thenSucceed();
    }

    // ---- BESS -------------------------------------------------------------------------------

    /** 2×2 racks (160 kWh): forms an island for a heater, then charges once a generator appears. */
    @GameTest(template = BIG, timeoutTicks = 400)
    public static void bessFormsThenCharges(GameTestHelper h) {
        for (int x = 4; x <= 5; x++) {
            for (int z = 5; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 2, z), KVBlocks.BESS_RACK.get());
            }
        }
        h.setBlock(p(3, 2), KVBlocks.BESS_CONTROLLER.get().defaultBlockState()
                .setValue(PlantControllerBlock.FACING, Direction.EAST));
        BessBlockEntity bess = h.getBlockEntity(p(3, 2));
        bess.setEnergy(80_000); // half full
        stepDown(h, 2, 2, Direction.WEST); // MV cable (2), transformer (1), LV side facing west
        heater(h, p(0, 2), 2);
        double[] mark = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(bess.racks() == 4, "4 racks, got " + bess.racks());
                    h.assertTrue(Math.abs(bess.battery().capacityWh() - 4 * BessBlockEntity.RACK_WH) < 1, "160 kWh");
                    h.assertTrue(bess.mode() == BessBlockEntity.Mode.FORMING, "forming: " + bess.mode());
                    h.assertTrue(read(h, p(0, 2)).servedWatts() > 1999, "heater on the BESS");
                })
                .thenExecute(() -> h.setBlock(new BlockPos(0, 2, 4), KVBlocks.CREATIVE_GENERATOR.get()))
                .thenWaitUntil(() -> {
                    h.assertTrue(bess.mode() == BessBlockEntity.Mode.CHARGING, "charging: " + bess.mode());
                    h.assertTrue(bess.outputWatts() < -60_000, "≈ 80 kW in (0.5 C), got " + bess.outputWatts());
                    mark[0] = bess.battery().energyWh();
                })
                .thenIdle(20)
                .thenExecute(() -> h.assertTrue(bess.battery().energyWh() > mark[0] + 15, "filling: "
                        + (bess.battery().energyWh() - mark[0]) + " Wh"))
                .thenSucceed();
    }

    /** Readouts: an unformed controller says what's missing. */
    @GameTest(template = BIG, timeoutTicks = 100)
    public static void unformedControllerSaysWhatIsMissing(GameTestHelper h) {
        h.setBlock(p(1, 2), KVBlocks.STEAM_PLANT_CONTROLLER.get().defaultBlockState()
                .setValue(PlantControllerBlock.FACING, Direction.EAST));
        PlantControllerBlockEntity plant = h.getBlockEntity(p(1, 2));
        h.succeedWhen(() -> {
            h.assertTrue(plant.structure().problem() != null && plant.structure().problem().key().equals("missing"),
                    "missing part reported");
            h.assertTrue(plant.structure().problem().args().get(0).equals(KVBlocks.BOILER_CASING.get().getDescriptionId()),
                    "first missing: boiler casing, got " + plant.structure().problem().args());
        });
    }
}
