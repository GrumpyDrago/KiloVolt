package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.blockentity.FeLoadBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeOutletBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.Cables;
import io.github.grumpydrago.kilovolt.sim.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * In-world tests of the full chain: blocks → GridManager → threaded solver → results → FE.
 * Circuits are built along X at y = 1, z = 1. Run headless with {@code gradlew runGameTestServer}.
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GridGameTests {
    private static final String WIDE = "empty_12x3x3";
    private static final double V = ElectricalNode.LV_VOLTS;

    private GridGameTests() {}

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(x, 1, 1, block);
    }

    /** Throws an assertion (= "not yet", retried) rather than returning null before the block has joined. */
    private static Reading read(GameTestHelper h, int x) {
        Reading reading = Readings.at(h.getLevel(), h.absolutePos(new BlockPos(x, 1, 1)));
        if (reading == null) {
            throw new GameTestAssertException("no reading yet at x=" + x);
        }
        return reading;
    }

    private static void assertNear(GameTestHelper h, double expected, double actual, double tolerance, String what) {
        h.assertTrue(Math.abs(expected - actual) <= tolerance,
                what + ": expected " + expected + " ± " + tolerance + ", got " + actual);
    }

    /** Voltage at the heater must match the hand calculation for 8 blocks of Light cable (out and back). */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void heaterVoltageDropMatchesCalculation(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        for (int x = 1; x <= 8; x++) {
            place(h, x, KVBlocks.LIGHT_LV_CABLE.get());
        }
        place(h, 9, KVBlocks.RESISTIVE_HEATER.get()); // default 2 kW

        // ½ block + 7 blocks + ½ block of cable, live and neutral: R = 8 m × 2 × 0.0112 Ω/m
        double ohms = 8 * 2 * Cables.LIGHT_LV.ohmsPerMetre();
        double expectedVolts = (V + Math.sqrt(V * V - 4 * ohms * 2000)) / 2;

        h.succeedWhen(() -> {
            Reading heater = read(h, 9);
            h.assertTrue(heater.energised(), "heater should be energised");
            assertNear(h, 2000, heater.servedWatts(), 0.5, "heater power");
            assertNear(h, expectedVolts, heater.volts(), 0.01, "heater voltage");
            h.assertBlockProperty(new BlockPos(9, 1, 1), HeaterBlock.LIT, true);
        });
    }

    /** Generator → cable → FE outlet → FE load bank: the bank must receive the outlet's full rating. */
    @GameTest(template = WIDE, timeoutTicks = 120)
    public static void feOutletDeliversForgeEnergy(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 2, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 3, KVBlocks.FE_OUTLET.get());
        place(h, 4, KVBlocks.FE_LOAD_BANK.get());

        double ratedFe = EnergyUnits.wattsToFePerTick(FeOutletBlockEntity.RATED_WATTS, 1.0); // 368 FE/t
        h.succeedWhen(() -> {
            FeLoadBankBlockEntity bank = h.getBlockEntity(new BlockPos(4, 1, 1));
            assertNear(h, ratedFe, bank.averageFePerTick(), 1.0, "FE/t received by load bank");
            Reading outlet = read(h, 3);
            assertNear(h, FeOutletBlockEntity.RATED_WATTS, outlet.servedWatts(), 1.0, "outlet power");
            assertNear(h, ratedFe, outlet.fePerTick(), 2.0, "outlet FE/t");
        });
    }

    /** Breaking a cable must cut power to everything past the break. */
    @GameTest(template = WIDE, timeoutTicks = 150)
    public static void breakingCableCutsPower(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 2, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 3, KVBlocks.RESISTIVE_HEATER.get());

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, 3).servedWatts() > 1999, "heater powered"))
                .thenExecute(() -> place(h, 2, Blocks.AIR))
                .thenWaitUntil(() -> {
                    Reading heater = read(h, 3);
                    h.assertTrue(!heater.energised(), "heater should be cut off");
                    h.assertTrue(heater.servedWatts() == 0, "no power after the break");
                    h.assertTrue(read(h, 1).energised(), "cable before the break still live");
                })
                .thenSucceed();
    }

    /** 5 kW through a Light cable (16 A) is ~138 % of rating: must be reported as overloaded. */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void overloadIsDetected(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 2, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 3, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(new BlockPos(3, 1, 1));
        heater.setSetting(4); // 5 kW

        h.succeedWhen(() -> {
            Reading cable = read(h, 2);
            h.assertTrue(cable.loadFraction() > 1.3, "cable load should be > 130 %, was " + cable.loadFraction());
            h.assertTrue(!Readings.lines(cable, false).isEmpty(), "readout text");
        });
    }

    /** A grid without a generator is dead; adding a generator later energises it. */
    @GameTest(template = WIDE, timeoutTicks = 150)
    public static void generatorAddedLaterEnergisesGrid(GameTestHelper h) {
        place(h, 1, KVBlocks.LIGHT_LV_CABLE.get());
        place(h, 2, KVBlocks.RESISTIVE_HEATER.get());

        h.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertTrue(!read(h, 2).energised(), "no generator: dead");
                    place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, 2).servedWatts() > 1999, "powered after adding generator"))
                .thenSucceed();
    }
}
