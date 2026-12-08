package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 4: breakers, fuses, switches, contactors, meters, distribution boards, lamps and burn-out. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProtectionGameTests {
    private static final String WIDE = "empty_12x3x3";

    private ProtectionGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block);
    }

    /** An in-line device with power flowing towards +X. */
    private static void inline(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block.defaultBlockState().setValue(InlineDeviceBlock.FACING, Direction.EAST));
    }

    private static void heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
        heater.setPhase(Phase.L1); // one circuit: everything on the same phase
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + pos);
        }
        return reading;
    }

    private static double served(GameTestHelper h, BlockPos pos) {
        return read(h, pos).servedWatts();
    }

    /** 20 kW (≈ 87 A) through a 16 A type B breaker is past its 64 A magnetic threshold: it trips at once. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void breakerTripsInstantlyAndResets(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        inline(h, 2, KVBlocks.CIRCUIT_BREAKER.get());
        place(h, 3, KVBlocks.HEAVY_LV_CABLE.get());
        for (int x = 4; x <= 7; x++) {
            heater(h, at(x), 4);
        }
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        h.assertTrue(breaker.spec().equals(ProtectionSpec.DEFAULT_MCB), "16 A type B by default");

        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(breaker.isTripped(), "breaker should have tripped");
                    h.assertTrue(!read(h, at(4)).energised(), "load dead after the trip");
                    h.assertBlockProperty(at(2), InlineDeviceBlock.ON, false);
                })
                .thenExecute(() -> {
                    for (int x = 5; x <= 7; x++) {
                        place(h, x, Blocks.AIR);
                    }
                    ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(4));
                    heater.setSetting(2); // 2 kW, well within 16 A
                    breaker.reset();
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(served(h, at(4)) > 1999, "power back after reset");
                    h.assertTrue(breaker.isClosed() && !breaker.isTripped(), "breaker on");
                })
                .thenSucceed();
    }

    /** 7 kW (≈ 31 A, 1.9 × In) on a 16 A breaker: not instant, but the thermal element trips within ~15 s. */
    @GameTest(template = WIDE, timeoutTicks = 900)
    public static void breakerThermalTripTakesTime(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        inline(h, 2, KVBlocks.CIRCUIT_BREAKER.get());
        place(h, 3, KVBlocks.HEAVY_LV_CABLE.get());
        heater(h, at(4), 4);
        heater(h, at(5), 2);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(5)) > 1999, "loads powered"))
                .thenIdle(100)
                .thenExecute(() -> {
                    h.assertTrue(breaker.isClosed(), "must not trip within 5 s at 1.9 × In");
                    h.assertTrue(breaker.tripProgress() > 0.1, "but should be heating: " + breaker.tripProgress());
                    CompoundTag snapshot = Readings.snapshot(h.getLevel(), h.absolutePos(at(2)));
                    h.assertTrue(snapshot != null && Readings.lines(snapshot, false).size() >= 3, "breaker readout");
                })
                .thenWaitUntil(() -> h.assertTrue(breaker.isTripped(), "thermal trip"))
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(5)).energised(), "loads dead"))
                .thenSucceed();
    }

    /** A 10 A fuse under 10 kW blows within a second or two, stays blown, and works again once replaced. */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void fuseBlowsAndIsReplaced(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        inline(h, 1, KVBlocks.FUSE.get());
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(3), 4);
        heater(h, at(4), 4);
        InlineDeviceBlockEntity fuse = h.getBlockEntity(at(1));
        fuse.setSpec(new ProtectionSpec(10, TripCurve.GG));

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(fuse.isBlown(), "fuse should blow"))
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(!fuse.isClosed() && !read(h, at(3)).energised(), "stays blown, load dead");
                    place(h, 4, Blocks.AIR);
                    ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(3));
                    heater.setSetting(2); // 2 kW = 8.7 A
                    h.assertTrue(fuse.replaceFuse(new ProtectionSpec(10, TripCurve.GG), null), "replace");
                })
                .thenWaitUntil(() -> h.assertTrue(served(h, at(3)) > 1999, "power back with a new fuse"))
                .thenSucceed();
    }

    /** An isolator switches its load; a block touching its side (not a terminal) never connects. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void isolatorSwitchesAndOnlyUsesItsTerminals(GameTestHelper h) {
        place(h, 1, KVBlocks.CREATIVE_GENERATOR.get());
        inline(h, 2, KVBlocks.ISOLATOR_SWITCH.get());
        heater(h, at(3), 2);
        BlockPos side = new BlockPos(2, 1, 2);
        heater(h, side, 2);
        InlineDeviceBlockEntity isolator = h.getBlockEntity(at(2));

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(3)) > 1999, "load on the front terminal powered"))
                .thenExecute(() -> {
                    h.assertTrue(!read(h, side).energised(), "a heater against the side must not connect");
                    isolator.setClosed(false);
                })
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(3)).energised(), "isolated"))
                .thenSucceed();
    }

    /** A contactor closes while powered by redstone. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void contactorFollowsRedstone(GameTestHelper h) {
        place(h, 1, KVBlocks.CREATIVE_GENERATOR.get());
        inline(h, 2, KVBlocks.CONTACTOR.get());
        heater(h, at(3), 2);
        BlockPos signal = new BlockPos(2, 2, 1);

        h.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(!read(h, at(3)).energised(), "open without a signal");
                    h.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> h.assertTrue(served(h, at(3)) > 1999, "closed by redstone"))
                .thenExecute(() -> h.setBlock(signal, Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(3)).energised(), "opens again"))
                .thenSucceed();
    }

    /** 2 kW for 10 s through an energy meter is 20 kJ (5.6 Wh). */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void energyMeterCounts(GameTestHelper h) {
        place(h, 1, KVBlocks.CREATIVE_GENERATOR.get());
        inline(h, 2, KVBlocks.ENERGY_METER.get());
        heater(h, at(3), 2);
        InlineDeviceBlockEntity meter = h.getBlockEntity(at(2));
        double[] start = new double[1];

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(3)) > 1999 && meter.amps() > 8, "running"))
                .thenExecute(() -> start[0] = meter.energyJoules())
                .thenIdle(200)
                .thenExecute(() -> {
                    double joules = meter.energyJoules() - start[0];
                    h.assertTrue(Math.abs(joules - 20_000) < 1_500, "expected ~20 kJ, got " + joules);
                })
                .thenSucceed();
    }

    /**
     * A distribution board feeds two circuits through a cable tray. Way 2 (6 A) is overloaded by a 3 kW
     * heater and trips; way 1 (16 A) carries on.
     */
    @GameTest(template = WIDE, timeoutTicks = 600)
    public static void boardWaysTripIndependently(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.DISTRIBUTION_BOARD.get().defaultBlockState()
                .setValue(DistributionBoardBlock.FACING, Direction.EAST));
        BlockState tray = CableRouteBlock.straight(KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(CableRouteBlock.SLOTS.get(0), RouteCable.STANDARD)
                .setValue(CableRouteBlock.SLOTS.get(1), RouteCable.STANDARD);
        for (int x = 3; x <= 6; x++) {
            h.setBlock(at(x), tray);
        }
        h.setBlock(at(7), KVBlocks.JUNCTION_BOX.get());
        heater(h, at(8), 2);
        BlockPos junctionB = new BlockPos(6, 2, 1);
        BlockPos heaterB = new BlockPos(6, 2, 0);
        h.setBlock(junctionB, KVBlocks.JUNCTION_BOX.get().defaultBlockState().setValue(JunctionBoxBlock.TAP, 1));
        heater(h, heaterB, 3);
        DistributionBoardBlockEntity board = h.getBlockEntity(at(2));

        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(board.install(0, new ProtectionSpec(16, TripCurve.B), null), "fit way 1");
                    h.assertTrue(board.install(1, new ProtectionSpec(6, TripCurve.B), null), "fit way 2");
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(served(h, at(8)) > 1999, "circuit 1 powered");
                    h.assertBlockProperty(at(2), DistributionBoardBlock.WAY_STATES.get(0), WayState.ON);
                })
                .thenWaitUntil(() -> h.assertTrue(board.wayState(1) == WayState.TRIPPED, "way 2 trips"))
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(!read(h, heaterB).energised(), "circuit 2 dead");
                    h.assertTrue(served(h, at(8)) > 1999, "circuit 1 unaffected");
                    h.assertBlockProperty(at(2), DistributionBoardBlock.WAY_STATES.get(1), WayState.TRIPPED);
                })
                .thenSucceed();
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void lampLightsWhenPowered(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 2, KVBlocks.LAMP.get());
        io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity.fitNew(h.getLevel(), h.absolutePos(at(2)),
                io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT);
        h.succeedWhen(() -> h.assertTrue(h.getBlockState(at(2)).getValue(
                io.github.grumpydrago.kilovolt.block.LightFixtureBlock.LIGHT) > 0, "lamp lit"));
    }

    /** No protection: 20 kW through a 16 A cable (≈ 540 %) burns it out (realism STANDARD). */
    @GameTest(template = WIDE, timeoutTicks = 800)
    public static void unprotectedCableBurnsOut(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        for (int x = 1; x <= 3; x++) {
            place(h, x, KVBlocks.LIGHT_LV_CABLE.get());
        }
        for (int x = 4; x <= 7; x++) {
            heater(h, at(x), 4);
        }
        h.succeedWhen(() -> {
            boolean burnt = false;
            for (int x = 1; x <= 3; x++) {
                burnt |= h.getBlockState(at(x)).isAir();
            }
            h.assertTrue(burnt, "a cable should have burnt out");
            h.assertTrue(!read(h, at(4)).energised(), "loads cut off by the burnt cable");
        });
    }

    /** A breaker whose chunk is unloaded still trips: the grid watches it, and it shows tripped once it's back. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void breakerTripsWhileUnloaded(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        inline(h, 2, KVBlocks.CIRCUIT_BREAKER.get());
        place(h, 3, KVBlocks.HEAVY_LV_CABLE.get());
        for (int x = 4; x <= 7; x++) {
            heater(h, at(x), 0);
        }
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        GridManager grid = GridManager.get(h.getLevel());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(4)).energised(), "light load on"))
                .thenExecute(() -> {
                    breaker.onChunkUnloaded(); // as if its chunk unloaded: its switch stays in the grid, dormant
                    for (int x = 4; x <= 7; x++) {
                        ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(x));
                        heater.setSetting(4); // then a heavy overload behind it
                    }
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(grid.guards().tripped(breaker.loadKey()), "the grid's guard should trip it");
                    h.assertTrue(!read(h, at(4)).energised(), "load dead after the trip");
                })
                .thenExecute(() -> {
                    h.assertTrue(!breaker.isTripped(), "the block entity hasn't been told yet");
                    breaker.clearRemoved(); // ... and the chunk loads again
                    breaker.onLoad();
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(breaker.isTripped(), "tripped once back");
                    h.assertBlockProperty(at(2), InlineDeviceBlock.ON, false);
                    h.assertTrue(!grid.guards().watching(breaker.loadKey()), "guard handed back");
                    h.assertTrue(!read(h, at(4)).energised(), "load still dead");
                })
                .thenSucceed();
    }

    /** Equipment that failed in an unloaded chunk drops out of the grid at once and is destroyed once loaded. */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void failedWhileUnloadedIsDestroyedOnLoad(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        heater(h, at(2), 2);
        GridManager grid = GridManager.get(h.getLevel());
        GridManager.NodeKey cable = GridManager.NodeKey.block(h.absolutePos(at(1)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(2)).energised(), "heater on"))
                .thenExecute(() -> grid.destroyWhenLoaded(cable, false))
                .thenWaitUntil(() -> {
                    h.assertBlockNotPresent(KVBlocks.HEAVY_LV_CABLE.get(), at(1));
                    h.assertTrue(!grid.destroyPending(cable), "done");
                    h.assertTrue(!read(h, at(2)).energised(), "heater dead");
                })
                .thenSucceed();
    }
}
