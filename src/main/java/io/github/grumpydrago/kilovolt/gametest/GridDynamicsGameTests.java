package io.github.grumpydrago.kilovolt.gametest;

import static io.github.grumpydrago.kilovolt.gametest.PowerStationGameTests.BIG;
import static io.github.grumpydrago.kilovolt.gametest.PowerStationGameTests.HYDRO_PARTS;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.multiblock.HydroPlantBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 9: frequency, under-frequency load shedding, sync check, plant trips and the grid monitor. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GridDynamicsGameTests {
    private static final String ROW = "empty_12x3x3";

    private GridDynamicsGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + pos);
        }
        return reading;
    }

    private static ResistiveHeaterBlockEntity heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
        return heater;
    }

    /** A fuelled 5 kW biomass set at {@code pos}, its front (AC) face towards {@code front}. */
    private static void biomass(GameTestHelper h, BlockPos pos, Direction front) {
        h.setBlock(pos, KVBlocks.BIOMASS_GENERATOR.get().defaultBlockState().setValue(GeneratorBlock.FACING, front));
        BiomassGeneratorBlockEntity gen = h.getBlockEntity(pos);
        gen.fuel().insertItem(0, new ItemStack(Items.COAL, 8), false);
    }

    private static double hz(GameTestHelper h, BlockPos pos) {
        return GridManager.get(h.getLevel()).frequency(NodeKey.block(h.absolutePos(pos)));
    }

    /**
     * A 5 kW gen set with 7 kW of heaters: the frequency collapses until the under-frequency relay drops the
     * 5 kW heater; the frequency recovers, and after 10 s at 49.8 Hz or more the relay restores it (and,
     * still overloaded, sheds it again).
     */
    @GameTest(template = ROW, timeoutTicks = 600)
    public static void underFrequencyRelayShedsAndRestores(GameTestHelper h) {
        biomass(h, at(0), Direction.EAST);
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, new BlockPos(2, 1, 0), 2);
        h.setBlock(at(3), KVBlocks.FREQUENCY_RELAY.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        heater(h, at(4), 4);
        InlineDeviceBlockEntity relay = h.getBlockEntity(at(3));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(relay.isShed() && !relay.isClosed(), "shed: hz " + hz(h, at(1)));
                    h.assertTrue(read(h, new BlockPos(2, 1, 0)).servedWatts() > 1999, "essential load kept");
                    h.assertTrue(hz(h, at(1)) > 49.8, "frequency recovered: " + hz(h, at(1)));
                })
                .thenExecute(() -> h.assertTrue(Readings.lines(Readings.snapshot(h.getLevel(), h.absolutePos(at(3))),
                        false).stream().anyMatch(c -> c.getString().contains("SHED")), "relay readout says shed"))
                .thenWaitUntil(() -> h.assertTrue(relay.isClosed(), "restored after the frequency recovered"))
                .thenWaitUntil(() -> h.assertTrue(relay.isShed(), "and shed again: still too much load"))
                .thenSucceed();
    }

    /**
     * A breaker between a creative supply and a gen-set island: closes when they agree, refuses while the gen
     * set is overloaded (out of step), and the two become one island once closed.
     */
    @GameTest(template = ROW, timeoutTicks = 600)
    public static void breakerSyncCheck(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        biomass(h, at(4), Direction.WEST);
        heater(h, new BlockPos(3, 1, 0), 2);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        breaker.setClosed(false);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, new BlockPos(3, 1, 0)).servedWatts() > 1999, "gen set island up");
                    h.assertTrue(Math.abs(hz(h, at(3)) - 50) < 0.1, "gen set at 50 Hz: " + hz(h, at(3)));
                    h.assertTrue(breaker.syncBlocker() == null, "in step");
                })
                .thenExecute(() -> heater(h, new BlockPos(3, 1, 2), 4)) // 7 kW on a 5 kW set
                .thenWaitUntil(() -> h.assertTrue(breaker.syncBlocker() != null, "out of step: " + hz(h, at(3))))
                .thenExecute(() -> {
                    breaker.interact(player);
                    h.assertTrue(!breaker.isClosed(), "sync check refused to close");
                    h.setBlock(new BlockPos(3, 1, 2), Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(breaker.syncBlocker() == null, "back in step: " + hz(h, at(3))))
                .thenExecute(() -> breaker.interact(player))
                .thenWaitUntil(() -> {
                    h.assertTrue(breaker.isClosed(), "closed");
                    h.assertTrue(GridManager.get(h.getLevel()).sameIsland(breaker.lineKey(), breaker.loadKey()),
                            "one island");
                })
                .thenSucceed();
    }

    /**
     * A hydro plant whose frequency protection operates goes off the grid and stays off until its controller is
     * reset.
     */
    @GameTest(template = BIG, timeoutTicks = 400)
    public static void trippedPlantStaysOffUntilReset(GameTestHelper h) {
        PowerStationGameTests.build(h, HydroPlantBlockEntity.PATTERN, PowerStationGameTests.p(1, 2),
                KVBlocks.HYDRO_PLANT_CONTROLLER.get(), HYDRO_PARTS);
        PowerStationGameTests.waterColumn(h, 2, 4, 9, 5);
        PowerStationGameTests.stepDown(h, 4, 2, Direction.EAST);
        h.setBlock(PowerStationGameTests.p(6, 2), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, PowerStationGameTests.p(7, 2), 0);
        HydroPlantBlockEntity plant = h.getBlockEntity(PowerStationGameTests.p(1, 2));
        BlockPos heater = PowerStationGameTests.p(7, 2);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, heater).servedWatts() > 499, "running"))
                .thenExecute(() -> GridManager.get(h.getLevel()).reportTrip(
                        NodeKey.block(h.absolutePos(new BlockPos(3, 2, 5)))))
                .thenWaitUntil(() -> {
                    h.assertTrue(plant.isTripped(), "tripped");
                    h.assertTrue(!read(h, heater).energised(), "heater dead");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(plant.isTripped() && !read(h, heater).energised(), "stays off");
                    h.assertTrue(plant.statusMessage().getString().contains("TRIPPED"), plant.statusMessage().getString());
                    h.assertTrue(plant.resetTrip() != null && !plant.isTripped(), "reset");
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, heater).servedWatts() > 499, "back on"))
                .thenSucceed();
    }

    /** The monitor reads the island it touches and drives its comparator output by mode. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void gridMonitorDrivesComparator(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(2), 2);
        h.setBlock(new BlockPos(1, 1, 0), KVBlocks.GRID_MONITOR.get().defaultBlockState()
                .setValue(GridMonitorBlock.FACING, Direction.NORTH));
        GridMonitorBlockEntity monitor = h.getBlockEntity(new BlockPos(1, 1, 0));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(monitor.mode() == GridMonitorBlockEntity.Mode.FREQUENCY, "frequency mode");
                    h.assertTrue(monitor.signal() == 8, "50 Hz → 8, got " + monitor.signal());
                    h.assertTrue(h.getBlockState(new BlockPos(1, 1, 0)).getValue(GridMonitorBlock.ACTIVE), "active");
                })
                .thenExecute(() -> {
                    monitor.cycleMode(); // load
                    h.assertTrue(monitor.signal() == 0, "2 kW of 1 MW: 0, got " + monitor.signal());
                    monitor.cycleMode(); // reserve
                    h.assertTrue(monitor.signal() == 15, "nearly all spare: 15, got " + monitor.signal());
                    monitor.cycleMode(); // alarm
                    h.assertTrue(monitor.signal() == 0, "no alarm");
                    h.assertTrue(monitor.statusMessages().stream().anyMatch(c -> c.getString().contains("50.00 Hz")),
                            "summary shows the frequency");
                    h.setBlock(at(0), Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(monitor.signal() == 15, "blackout alarm");
                    h.assertTrue(monitor.statusMessages().stream().anyMatch(c -> c.getString().contains("BLACKOUT")),
                            "summary says blackout");
                })
                .thenSucceed();
    }
}
