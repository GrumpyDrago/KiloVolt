package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBank;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wiring rules and fixes: cables only fit terminals of their own class or higher, junction boxes take the class of
 * the slot they tap, board ways report trips, banks shared by several devices split their rates, and meters count
 * export separately.
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WiringRulesGameTests {
    private static final String WIDE = "empty_12x3x3";
    /** Where board ways have tripped by themselves (absolute positions), as the protection event reported. */
    private static final Set<BlockPos> BOARD_TRIPS = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    private WiringRulesGameTests() {}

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

    private static void heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting);
    }

    private static boolean arm(GameTestHelper h, BlockPos cable, Direction dir) {
        return h.getBlockState(cable).getValue(CableBlock.PROPERTIES.get(dir));
    }

    /**
     * An 11 kV cable won't go into LV equipment: between an LV generator and a heater it neither draws an arm nor
     * carries power. It does fit the 11 kV side of a transformer, and not the 230 V side.
     */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void mvCableDoesNotFitLvTerminals(GameTestHelper h) {
        h.setBlock(at(1), KVBlocks.MV_CABLE.get());
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        heater(h, at(2), 2);
        // Pad transformer facing west: its 230 V front faces x=4, its 11 kV back faces x=6.
        h.setBlock(at(4), KVBlocks.MV_CABLE.get());
        h.setBlock(at(6), KVBlocks.MV_CABLE.get());
        h.setBlock(at(5), KVBlocks.PAD_TRANSFORMER.get().defaultBlockState()
                .setValue(TransformerBlock.FACING, Direction.WEST));
        h.assertTrue(!arm(h, at(1), Direction.WEST) && !arm(h, at(1), Direction.EAST),
                "MV cable draws no arm to LV equipment");
        h.assertTrue(!arm(h, at(4), Direction.EAST), "MV cable doesn't fit the 230 V side");
        h.assertTrue(arm(h, at(6), Direction.WEST), "MV cable fits the 11 kV side");
        h.startSequence()
                .thenIdle(20)
                .thenExecute(() -> h.assertTrue(!read(h, at(2)).energised(), "no power through the MV cable"))
                .thenExecute(() -> {
                    // An LV cable in its place carries it.
                    h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, at(2)).servedWatts() > 1999, "LV cable carries it"))
                .thenSucceed();
    }

    /** A junction box on an MV slot is an MV box: MV cable fits it, until the slot goes back to LV cable. */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void junctionBoxTakesTheSlotsClass(GameTestHelper h) {
        BlockState tray = CableRouteBlock.straight(KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X);
        h.setBlock(at(2), tray.setValue(CableRouteBlock.SLOTS.get(0), RouteCable.MV));
        h.setBlock(at(4), KVBlocks.MV_CABLE.get());
        h.setBlock(at(3), KVBlocks.JUNCTION_BOX.get());
        h.assertTrue(JunctionBoxBlock.tapClass(h.getLevel(), h.absolutePos(at(3)), 0) == VoltageClass.MV,
                "taps an MV slot");
        h.assertTrue(arm(h, at(4), Direction.WEST), "MV cable fits an MV box");
        h.setBlock(at(2), tray.setValue(CableRouteBlock.SLOTS.get(0), RouteCable.STANDARD));
        h.assertTrue(!arm(h, at(4), Direction.WEST), "and not once the slot holds LV cable");
        h.succeed();
    }

    /** A board's MCBs trip on a surge like any breaker, and say so through the protection event. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void boardWaysReportTrips(GameTestHelper h) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ProtectionOperatedEvent.class, e -> {
                if (e.getDevice().equals("board_way")) {
                    BOARD_TRIPS.add(e.getPos());
                }
            });
        }
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.DISTRIBUTION_BOARD.get().defaultBlockState()
                .setValue(DistributionBoardBlock.FACING, Direction.EAST));
        DistributionBoardBlockEntity board = h.getBlockEntity(at(2));
        board.install(0, ProtectionSpec.DEFAULT_MCB, null);
        h.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertTrue(board.wayState(0) == WayState.ON, "way 1 on");
                    board.surgeTrip();
                    h.assertTrue(board.wayState(0) == WayState.TRIPPED, "tripped by the surge");
                    h.assertTrue(BOARD_TRIPS.contains(h.absolutePos(at(2))), "protection event posted");
                    h.assertTrue(board.wayBlocker(0) == null, "nothing live on the way side: it may close");
                })
                .thenSucceed();
    }

    /** Two devices on one battery bank share its rate limits instead of each having all of them. */
    @GameTest(template = WIDE)
    public static void sharedBankSplitsItsRates(GameTestHelper h) {
        h.setBlock(at(5), KVBlocks.LFP_BATTERY.get());
        io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity module = h.getBlockEntity(at(5));
        module.setCharge(module.battery().capacityWh() / 2, 1.0); // half full: it can charge and discharge
        BatteryBank alone = BatteryBank.scan(h.getLevel(), h.absolutePos(at(5)));
        double full = alone.maxDischargeWatts();
        h.assertTrue(full > 0, "the module can discharge");
        long now = h.getLevel().getGameTime();
        alone.claim(h.absolutePos(at(4)), now);
        h.assertTrue(Math.abs(alone.maxDischargeWatts() - full) < 1e-6, "one user has it all");
        BatteryBank other = BatteryBank.scan(h.getLevel(), h.absolutePos(at(5)));
        other.claim(h.absolutePos(at(6)), now);
        h.assertTrue(Math.abs(alone.maxDischargeWatts() - full / 2) < 1e-6
                && Math.abs(other.maxDischargeWatts() - full / 2) < 1e-6, "two users get half each");
        double fullCharge = BatteryBank.scan(h.getLevel(), h.absolutePos(at(5))).maxChargeWatts();
        h.assertTrue(Math.abs(other.maxChargeWatts() - fullCharge / 2) < 1e-6, "charging too");
        h.succeed();
    }

    /** Power flowing back through a meter (load side to line side) counts as export, not as energy used. */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void meterCountsExportSeparately(GameTestHelper h) {
        heater(h, at(1), 2);
        h.setBlock(at(2), KVBlocks.ENERGY_METER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST)); // line side west, load side east
        h.setBlock(at(3), KVBlocks.CREATIVE_GENERATOR.get());
        InlineDeviceBlockEntity meter = h.getBlockEntity(at(2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(1)).servedWatts() > 1999, "heater fed backwards"))
                .thenIdle(100)
                .thenExecute(() -> {
                    h.assertTrue(meter.exportJoules() > 5_000, "export counted: " + meter.exportJoules());
                    h.assertTrue(meter.energyJoules() < 100, "nothing imported: " + meter.energyJoules());
                })
                .thenSucceed();
    }
}
