package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.blockentity.CableRouteBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 3: shared cable routes (independent circuits in one block) and overhead lines. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RouteGameTests {
    private static final String WIDE = "empty_12x3x3";
    private static final double V = ElectricalNode.LV_VOLTS;

    private RouteGameTests() {}

    private static Reading read(GameTestHelper h, BlockPos rel) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(rel));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at " + rel);
        }
        return reading;
    }

    private static Reading readSlot(GameTestHelper h, BlockPos rel, int slot) {
        GridManager grid = GridManager.get(h.getLevel());
        Reading reading = grid.read(GridManager.NodeKey.slot(h.absolutePos(rel), slot), Reading.Kind.ROUTE_SLOT);
        if (reading == null) {
            throw new GameTestAssertException("no reading yet for slot " + slot + " at " + rel);
        }
        return reading;
    }

    private static BlockState tray(RouteCable... slots) {
        BlockState state = KVBlocks.CABLE_TRAY.get().defaultBlockState()
                .setValue(CableRouteBlock.AXIS, Direction.Axis.X);
        for (int i = 0; i < slots.length; i++) {
            state = state.setValue(CableRouteBlock.SLOTS.get(i), slots[i]);
        }
        return state;
    }

    private static BlockState junction(int tap) {
        return KVBlocks.JUNCTION_BOX.get().defaultBlockState().setValue(JunctionBoxBlock.TAP, tap);
    }

    private static void assertNear(GameTestHelper h, double expected, double actual, double tolerance, String what) {
        h.assertTrue(Math.abs(expected - actual) <= tolerance,
                what + ": expected " + expected + " ± " + tolerance + ", got " + actual);
    }

    /**
     * Two circuits share a run of tray. Only slot 0 is fed; a junction box tapping slot 1 must stay dead
     * until it is switched to slot 0.
     */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void trayKeepsCircuitsSeparate(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 1), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(new BlockPos(1, 1, 1), junction(0));
        for (int x = 2; x <= 6; x++) {
            h.setBlock(new BlockPos(x, 1, 1), tray(RouteCable.LIGHT, RouteCable.LIGHT));
        }
        h.setBlock(new BlockPos(7, 1, 1), junction(0));
        h.setBlock(new BlockPos(8, 1, 1), KVBlocks.RESISTIVE_HEATER.get());
        BlockPos junctionB = new BlockPos(6, 2, 1);
        BlockPos heaterB = new BlockPos(6, 2, 0);
        h.setBlock(junctionB, junction(1));
        h.setBlock(heaterB, KVBlocks.RESISTIVE_HEATER.get());

        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, new BlockPos(8, 1, 1)).servedWatts() > 1999, "heater A powered via slot 0");
                    h.assertTrue(readSlot(h, new BlockPos(4, 1, 1), 0).energised(), "slot 0 live");
                    h.assertTrue(!readSlot(h, new BlockPos(4, 1, 1), 1).energised(), "slot 1 dead");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertTrue(!read(h, heaterB).energised(), "heater B on slot 1 must stay dead");
                    h.setBlock(junctionB, junction(0));
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, heaterB).servedWatts() > 1999,
                        "heater B powered after switching its junction to slot 0"))
                .thenSucceed();
    }

    /** Grouping derating: 2 circuits → 88 %, 4 circuits → 77 % of the cable rating. */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void trayDeratesWhenFull(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 1);
        h.setBlock(pos, tray(RouteCable.LIGHT, RouteCable.STANDARD));
        h.startSequence()
                .thenWaitUntil(() -> {
                    assertNear(h, Cables.LIGHT_LV.ratedAmps() * 0.88, readSlot(h, pos, 0).ratedAmps(), 1e-9, "slot 0");
                    assertNear(h, Cables.STANDARD_LV.ratedAmps() * 0.88, readSlot(h, pos, 1).ratedAmps(), 1e-9,
                            "slot 1");
                    CompoundTag snapshot = Readings.snapshot(h.getLevel(), h.absolutePos(pos));
                    h.assertTrue(snapshot != null && Readings.lines(snapshot, true).size() >= 3, "route readout");
                })
                .thenExecute(() -> h.setBlock(pos, tray(RouteCable.LIGHT, RouteCable.STANDARD, RouteCable.HEAVY,
                        RouteCable.LIGHT)))
                .thenWaitUntil(() -> {
                    assertNear(h, Cables.LIGHT_LV.ratedAmps() * 0.77, readSlot(h, pos, 0).ratedAmps(), 1e-9, "slot 0");
                    assertNear(h, Cables.HEAVY_LV.ratedAmps() * 0.77, readSlot(h, pos, 2).ratedAmps(), 1e-9, "slot 2");
                    h.assertTrue(CableRouteBlockEntity.derating(4) == 0.77, "derating table");
                })
                .thenSucceed();
    }

    /** Generator → connector ~9 m of overhead line~ connector → heater, checked against the hand calculation. */
    @GameTest(template = WIDE, timeoutTicks = 150)
    public static void overheadWireCarriesPower(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(10, 1, 1);
        h.setBlock(new BlockPos(0, 1, 1), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(a, KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(b, KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(11, 1, 1), KVBlocks.RESISTIVE_HEATER.get()); // 2 kW

        double ohms = 9 * Cables.LV_OVERHEAD.ohmsPerMetre() * 2 + 2e-4; // out and back, plus two contacts
        double expectedVolts = (V + Math.sqrt(V * V - 4 * ohms * 2000)) / 2;

        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    OverheadLines.Result result = OverheadLines.connect(h.getLevel(), h.absolutePos(a),
                            h.absolutePos(b), Cables.LV_OVERHEAD);
                    h.assertTrue(result == OverheadLines.Result.OK, "connect: " + result);
                    h.assertTrue(OverheadLines.connect(h.getLevel(), h.absolutePos(a), h.absolutePos(b),
                            Cables.LV_OVERHEAD) == OverheadLines.Result.ALREADY_CONNECTED, "duplicate rejected");
                })
                .thenWaitUntil(() -> {
                    Reading heater = read(h, new BlockPos(11, 1, 1));
                    h.assertTrue(heater.energised(), "heater energised over the wire");
                    assertNear(h, 2000, heater.servedWatts(), 0.5, "heater power");
                    assertNear(h, expectedVolts, heater.volts(), 0.02, "heater voltage");
                })
                .thenSucceed();
    }

    /** Breaking a connector removes its wires, cuts the power and refunds the aerial cable. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void breakingConnectorRemovesWires(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(10, 1, 1);
        h.setBlock(new BlockPos(0, 1, 1), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(a, KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(b, KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(11, 1, 1), KVBlocks.RESISTIVE_HEATER.get());

        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> OverheadLines.connect(h.getLevel(), h.absolutePos(a), h.absolutePos(b),
                        Cables.LV_OVERHEAD))
                .thenWaitUntil(() -> h.assertTrue(read(h, new BlockPos(11, 1, 1)).servedWatts() > 1999, "powered"))
                .thenExecute(() -> h.setBlock(b, Blocks.AIR))
                .thenWaitUntil(() -> {
                    h.assertTrue(OverheadWires.get(h.getLevel()).at(h.absolutePos(a)).isEmpty(), "wire removed");
                    h.assertTrue(!read(h, new BlockPos(11, 1, 1)).energised(), "heater cut off");
                    h.assertItemEntityCountIs(KVItems.LV_AERIAL_CABLE.get(), b, 2.0, 9);
                })
                .thenSucceed();
    }

    /** Wires survive a save / load of the level data. */
    @GameTest(template = "empty_3x3", timeoutTicks = 40)
    public static void overheadWiresSaveAndLoad(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(0, 1, 0));
        BlockPos b = h.absolutePos(new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(0, 1, 0), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(2, 2, 2), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.assertTrue(OverheadLines.connect(h.getLevel(), a, b, Cables.LV_OVERHEAD) == OverheadLines.Result.OK,
                "connect");

        CompoundTag tag = OverheadWires.get(h.getLevel()).save(new CompoundTag(), h.getLevel().registryAccess());
        OverheadWires loaded = OverheadWires.load(tag, h.getLevel().registryAccess());
        List<OverheadWires.Wire> at = loaded.at(b);
        h.assertTrue(at.size() == 1, "one wire at b, got " + at.size());
        h.assertTrue(at.getFirst().other(b).equals(a), "other end");
        h.assertTrue(at.getFirst().spec() == Cables.LV_OVERHEAD, "spec");
        h.assertTrue(at.getFirst().length() == Math.sqrt(9), "length");
        h.succeed();
    }
}
