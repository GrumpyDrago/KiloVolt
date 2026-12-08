package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.blockentity.AtsBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.UpsBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 6: batteries, hybrid and grid-tie inverters, UPS and automatic transfer switch. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StorageGameTests {
    private static final String WIDE = "empty_12x3x3";

    private StorageGameTests() {}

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

    private static double served(GameTestHelper h, int x) {
        return read(h, at(x)).servedWatts();
    }

    private static void heater(GameTestHelper h, int x, int setting) {
        h.setBlock(at(x), KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(x));
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
    }

    /** LiFePO₄ battery at x = 0, inverter at x = 1 with its AC side towards +X. */
    private static InverterBlockEntity inverterWithBattery(GameTestHelper h, Block inverter, double energyWh) {
        place(h, 0, KVBlocks.LFP_BATTERY.get());
        BatteryBlockEntity battery = h.getBlockEntity(at(0));
        battery.setCharge(energyWh, 1);
        h.setBlock(at(1), inverter.defaultBlockState().setValue(InverterBlock.FACING, Direction.EAST));
        return h.getBlockEntity(at(1));
    }

    private static double stored(GameTestHelper h) {
        BatteryBlockEntity battery = h.getBlockEntity(at(0));
        return battery.battery().energyWh();
    }

    /**
     * With the generator running the hybrid inverter charges (LFP 0.5 C = 2.5 kW); when the generator goes,
     * it takes over the 2 kW heater from the battery.
     */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void hybridInverterChargesThenBacksUp(GameTestHelper h) {
        InverterBlockEntity inverter = inverterWithBattery(h, KVBlocks.HYBRID_INVERTER.get(), 2500);
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 3, 2);
        place(h, 4, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 5, KVBlocks.CREATIVE_GENERATOR.get());
        double[] mark = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.CHARGING, "charging: " + inverter.mode());
                    h.assertTrue(-inverter.acWatts() > 2500, "≈ 2.6 kW in, got " + inverter.acWatts());
                    h.assertTrue(stored(h) > 2500.3, "battery filling: " + stored(h));
                })
                .thenExecute(() -> place(h, 5, Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.FORMING, "forming: " + inverter.mode());
                    h.assertTrue(served(h, 3) > 1999, "heater on battery power");
                    h.assertTrue(Math.abs(inverter.acWatts() - 2000) < 60, "≈ 2 kW out, got " + inverter.acWatts());
                    mark[0] = stored(h);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    // 2 kW for 2 s through 96 % and 98 %: ≈ 1.18 Wh
                    double used = mark[0] - stored(h);
                    h.assertTrue(used > 1.0 && used < 1.4, "used " + used + " Wh");
                })
                .thenSucceed();
    }

    /** Run flat, the inverter stops and the island goes dark (it can't restart without a grid to charge from). */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void hybridInverterStopsWhenFlat(GameTestHelper h) {
        InverterBlockEntity inverter = inverterWithBattery(h, KVBlocks.HYBRID_INVERTER.get(), 2500);
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 3, 2);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, 3) > 1999, "heater on battery"))
                .thenExecute(() -> {
                    BatteryBlockEntity battery = h.getBlockEntity(at(0));
                    battery.setCharge(0, 1);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.OFF, "standby: " + inverter.mode());
                    h.assertTrue(!read(h, at(3)).energised(), "heater dead");
                })
                .thenSucceed();
    }

    /**
     * The grid-tie inverter carries the heater from its battery while the generator idles; redstone makes it
     * charge; without the generator it must not keep the heater alive (anti-islanding).
     */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void gridTieExportsChargesAndNeverIslands(GameTestHelper h) {
        InverterBlockEntity inverter = inverterWithBattery(h, KVBlocks.GRID_TIE_INVERTER.get(), 2500);
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 3, 2);
        place(h, 4, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 5, KVBlocks.CREATIVE_GENERATOR.get());
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.EXPORTING, "exporting: " + inverter.mode());
                    h.assertTrue(inverter.acWatts() > 1990, "covers the heater, got " + inverter.acWatts());
                    h.assertTrue(stored(h) < 2499.5, "battery draining: " + stored(h));
                })
                .thenExecute(() -> h.setBlock(new BlockPos(1, 2, 1), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.CHARGING, "charging: " + inverter.mode());
                    h.assertTrue(inverter.acWatts() < -2500, "charging hard, got " + inverter.acWatts());
                })
                .thenExecute(() -> {
                    h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
                    place(h, 5, Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(inverter.mode() == InverterBlockEntity.Mode.OFF, "off: " + inverter.mode());
                    h.assertTrue(!read(h, at(3)).energised(), "no islanding: heater dead");
                })
                .thenSucceed();
    }

    /** The UPS keeps a lamp lit through an outage and goes back on line when the supply returns. */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void upsRidesThroughOutage(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.UPS.get().defaultBlockState().setValue(BackupDeviceBlock.FACING, Direction.EAST));
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 4, KVBlocks.LAMP.get());
        io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity.fitNew(h.getLevel(), h.absolutePos(at(4)),
                io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT);
        UpsBlockEntity ups = h.getBlockEntity(at(2));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(ups.mode() == UpsBlockEntity.Mode.ONLINE, "on line");
                    h.assertTrue(served(h, 4) > 50, "lamp lit from the grid");
                })
                .thenExecute(() -> place(h, 0, Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(ups.mode() == UpsBlockEntity.Mode.BATTERY, "on battery: " + ups.mode());
                    h.assertTrue(served(h, 4) > 50, "lamp still lit");
                    h.assertTrue(!read(h, at(1)).energised(), "no back-feed into the dead supply cable");
                })
                .thenExecute(() -> place(h, 0, KVBlocks.CREATIVE_GENERATOR.get()))
                .thenWaitUntil(() -> {
                    h.assertTrue(ups.mode() == UpsBlockEntity.Mode.ONLINE, "back on line: " + ups.mode());
                    h.assertTrue(served(h, 4) > 50, "lamp lit");
                })
                .thenSucceed();
    }

    /** Main at the back, backup generator on the right-hand side; the ATS moves the heater between them. */
    @GameTest(template = WIDE, timeoutTicks = 600)
    public static void atsTransfersToBackupAndBack(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get().defaultBlockState()
                .setValue(BackupDeviceBlock.FACING, Direction.EAST));
        BlockPos backupGen = new BlockPos(2, 1, 2); // right-hand side of an east-facing ATS is south (+Z)
        h.setBlock(backupGen, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, 4, 2);
        AtsBlockEntity ats = h.getBlockEntity(at(2));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(ats.source() == AtsBlockEntity.Source.MAIN, "on main");
                    h.assertTrue(served(h, 4) > 1999, "heater powered");
                    h.assertTrue(read(h, backupGen).outputWatts() < 1, "backup idle");
                })
                .thenExecute(() -> place(h, 0, Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(ats.source() == AtsBlockEntity.Source.BACKUP, "on backup: " + ats.source());
                    h.assertTrue(served(h, 4) > 1999, "heater powered from backup");
                })
                .thenExecute(() -> place(h, 0, KVBlocks.CREATIVE_GENERATOR.get()))
                .thenWaitUntil(() -> {
                    h.assertTrue(ats.source() == AtsBlockEntity.Source.MAIN, "back on main: " + ats.source());
                    h.assertTrue(served(h, 4) > 1999, "heater powered");
                    h.assertTrue(read(h, backupGen).outputWatts() < 1, "backup idle again");
                })
                .thenSucceed();
    }
}
