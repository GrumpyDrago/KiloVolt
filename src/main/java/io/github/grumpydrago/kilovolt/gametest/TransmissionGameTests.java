package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.TransformerBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.Cables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 5: transformers, tap changers, MV / HV equipment, insulation and line clearances. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TransmissionGameTests {
    private static final String WIDE = "empty_12x3x3";

    private TransmissionGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block);
    }

    /** A transformer whose low-voltage side (front) faces {@code front}. */
    private static void transformer(GameTestHelper h, int x, Block block, Direction front) {
        h.setBlock(at(x), block.defaultBlockState().setValue(TransformerBlock.FACING, front));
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

    /**
     * Generator (230 V) → pad-mount transformer fed backwards (steps up to 11 kV) → 6 m of MV cable →
     * pole-mount transformer (back down to 230 V) → 5 kW heater.
     */
    private static void stepUpStepDown(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        transformer(h, 2, KVBlocks.PAD_TRANSFORMER.get(), Direction.WEST);
        for (int x = 3; x <= 8; x++) {
            place(h, x, KVBlocks.MV_CABLE.get());
        }
        transformer(h, 9, KVBlocks.POLE_TRANSFORMER.get(), Direction.EAST);
        heater(h, 10, 4);
    }

    /**
     * Hand calculation: the MV cable sits at 230 V × 11000/230 = 11 kV (its current is only 0.45 A).
     * The pole transformer's winding resistance is 2 % of 230²/100 kVA = 10.6 mΩ; at 5 kW (21.7 A) it drops
     * about 0.23 V, so the heater sees ≈ 229.75 V. With the three phases modelled the single-phase heater loads one
     * phase, a third of the transformer: three times the drop (≈ 229.25 V) and three times the equivalent current.
     */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void stepUpThenDownDeliversPower(GameTestHelper h) {
        stepUpStepDown(h);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(10)).servedWatts() > 4999, "heater powered"))
                .thenExecute(() -> {
                    Reading mv = read(h, at(5));
                    h.assertTrue(mv.nominalVolts() == 11_000, "MV cable is an 11 kV node");
                    h.assertTrue(Math.abs(mv.volts() - 11_000) < 30, "MV at 11 kV, got " + mv.volts());
                    h.assertTrue(Math.abs(mv.amps() - 5000 / 11_000.0) < 0.05, "MV current ≈ 0.45 A, got " + mv.amps());
                    double v = read(h, at(10)).volts();
                    boolean phases = io.github.grumpydrago.kilovolt.grid.GridManager.get(h.getLevel()).threePhase();
                    double expected = phases ? 229.25 : 229.75;
                    h.assertTrue(Math.abs(v - expected) < 0.35, "heater at ≈ " + expected + " V, got " + v);
                    TransformerBlockEntity pole = h.getBlockEntity(at(9));
                    double amps = (phases ? 3 : 1) * 5000 / v;
                    h.assertTrue(Math.abs(pole.amps() - amps) < 0.5, "secondary current " + pole.amps());
                })
                .thenSucceed();
    }

    /**
     * Off-circuit taps: refused while live, then +2 taps (+5 %) once set lifts the heater to about
     * 229.75 × 1.05 ≈ 241 V.
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void tapChangerRaisesSecondary(GameTestHelper h) {
        stepUpStepDown(h);
        TransformerBlockEntity pole = h.getBlockEntity(at(9));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(10)).servedWatts() > 4999, "heater powered"))
                .thenExecute(() -> {
                    Player player = h.makeMockPlayer(GameType.SURVIVAL);
                    pole.interact(player);
                    h.assertTrue(pole.tap() == 0, "tap change must be refused while energised");
                    pole.setTap(2);
                })
                .thenWaitUntil(() -> {
                    double v = read(h, at(10)).volts();
                    h.assertTrue(v > 239.5 && v < 242.5, "heater at ≈ 241 V after +5 %, got " + v);
                })
                .thenSucceed();
    }

    /**
     * Substation: an 11 kV supply 5 % high (pad step-up on tap −2) goes up to 132 kV through one power
     * transformer and back down through a second (fed from the first via an HV insulator). The second one's
     * AVR steps its taps down until 11 kV is within ±1.5 %; the first, running backwards, leaves its taps alone.
     */
    @GameTest(template = WIDE, timeoutTicks = 1200)
    public static void substationAvrHoldsVoltage(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        transformer(h, 1, KVBlocks.PAD_TRANSFORMER.get(), Direction.WEST);
        place(h, 2, KVBlocks.MV_CABLE.get());
        transformer(h, 3, KVBlocks.POWER_TRANSFORMER.get(), Direction.WEST);
        place(h, 4, KVBlocks.HV_INSULATOR.get());
        transformer(h, 5, KVBlocks.POWER_TRANSFORMER.get(), Direction.EAST);
        for (int x = 6; x <= 8; x++) {
            place(h, x, KVBlocks.MV_CABLE.get());
        }
        transformer(h, 9, KVBlocks.POLE_TRANSFORMER.get(), Direction.EAST);
        heater(h, 10, 4);
        TransformerBlockEntity pad = h.getBlockEntity(at(1));
        pad.setTap(-2); // its "secondary" is the generator side: 230 V there means +5.3 % on the 11 kV side
        TransformerBlockEntity up = h.getBlockEntity(at(3));
        TransformerBlockEntity down = h.getBlockEntity(at(5));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, at(10)).servedWatts() > 4999, "heater powered through 132 kV");
                    double hv = GridManager.get(h.getLevel()).nodeVolts(up.primaryKey());
                    h.assertTrue(hv > 130_000, "132 kV side energised, got " + hv);
                })
                .thenWaitUntil(() -> {
                    double pu = read(h, at(7)).volts() / 11_000;
                    h.assertTrue(Math.abs(pu - 1) <= 0.015, "AVR should bring 11 kV within 1.5 %, at " + pu);
                })
                .thenExecute(() -> {
                    h.assertTrue(down.tap() < 0, "the step-down transformer tapped down: " + down.tap());
                    h.assertTrue(up.tap() == 0, "the reverse-fed transformer kept its tap: " + up.tap());
                })
                .thenSucceed();
    }

    /** An LV cable touching an 11 kV cable is overstressed: it arcs, then flashes over (STANDARD preset). */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void lvCableOnMvFlashesOver(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        transformer(h, 2, KVBlocks.PAD_TRANSFORMER.get(), Direction.WEST);
        place(h, 3, KVBlocks.MV_CABLE.get());
        place(h, 4, KVBlocks.LIGHT_LV_CABLE.get());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(GridManager.get(h.getLevel())
                        .isOverstressed(GridManager.NodeKey.block(h.absolutePos(at(4)))), "LV cable overstressed"))
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.AIR, at(4)))
                .thenExecute(() -> h.assertBlockPresent(KVBlocks.MV_CABLE.get(), at(3)))
                .thenSucceed();
    }

    /**
     * Overhead line rules: insulators must match the line's class, and bare MV conductors need clearance
     * (4 blocks below, 1 around). A span strung 10 blocks up (clear of the test's barrier roof) passes;
     * one 1 block above the floor doesn't, nor one with a tree in the way.
     */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void overheadLineClearances(GameTestHelper h) {
        place(h, 0, KVBlocks.LV_WIRE_CONNECTOR.get());
        place(h, 11, KVBlocks.LV_WIRE_CONNECTOR.get());
        BlockPos a = h.absolutePos(at(0));
        BlockPos b = h.absolutePos(at(11));
        h.assertTrue(OverheadLines.check(h.getLevel(), a, b, Cables.MV).result()
                == OverheadLines.Result.WRONG_INSULATOR, "MV line on LV connectors");
        h.assertTrue(OverheadLines.check(h.getLevel(), a, b, Cables.LV_OVERHEAD).result() == OverheadLines.Result.OK,
                "LV aerial cable is insulated: no clearance needed");

        place(h, 0, KVBlocks.MV_INSULATOR.get());
        place(h, 11, KVBlocks.MV_INSULATOR.get());
        OverheadLines.Result low = OverheadLines.check(h.getLevel(), a, b, Cables.MV).result();
        h.assertTrue(low == OverheadLines.Result.TOO_LOW, "MV line 1 block up: " + low);

        BlockPos highA = new BlockPos(0, 10, 1);
        BlockPos highB = new BlockPos(11, 10, 1);
        h.setBlock(highA, KVBlocks.MV_INSULATOR.get());
        h.setBlock(highB, KVBlocks.MV_INSULATOR.get());
        OverheadLines.Check highCheck = OverheadLines.check(h.getLevel(), h.absolutePos(highA), h.absolutePos(highB),
                Cables.MV);
        OverheadLines.Result high = highCheck.result();
        String where = highCheck.at() == null ? "" : " at " + highCheck.at() + " = "
                + h.getLevel().getBlockState(highCheck.at()) + " (test origin " + h.absolutePos(BlockPos.ZERO) + ")";
        h.setBlock(new BlockPos(5, 10, 1), Blocks.OAK_LEAVES);
        OverheadLines.Result tree = OverheadLines.check(h.getLevel(), h.absolutePos(highA), h.absolutePos(highB),
                Cables.MV).result();
        for (BlockPos p : new BlockPos[] {highA, highB, new BlockPos(5, 10, 1)}) {
            h.setBlock(p, Blocks.AIR); // outside the test's volume: clean up
        }
        h.assertTrue(high == OverheadLines.Result.OK, "MV line 10 blocks up should pass, got " + high + where);
        h.assertTrue(tree == OverheadLines.Result.OBSTRUCTED, "a tree in the way should block it, got " + tree);
        h.succeed();
    }
}
