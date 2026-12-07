package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.blockentity.CapacitorBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.Phase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Power factor, capacitor banks and the three phases. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PowerFactorGameTests {
    private static final String ROW = "empty_12x3x3";
    /** The arc furnace: 20 kW at 0.75 power factor, 17.6 kvar. */
    private static final double ARC_VARS = 20_000 * Math.sqrt(1 - 0.75 * 0.75) / 0.75;

    private PowerFactorGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading r = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (r == null) {
            throw new GameTestAssertException("no reading at " + pos);
        }
        return r;
    }

    private static ResistiveHeaterBlockEntity heater(GameTestHelper h, BlockPos pos, Phase phase) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(4); // 5 kW, 21.7 A
        heater.setPhase(phase);
        return heater;
    }

    /** Creative supply, heavy cable at x = 1..2, a working arc furnace at x = 3. */
    private static ElectricMachineBlockEntity arcFurnace(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(3), KVBlocks.ARC_FURNACE.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ElectricMachineBlockEntity furnace = h.getBlockEntity(at(3));
        furnace.insert(new ItemStack(Items.QUARTZ, 16));
        furnace.insert(new ItemStack(Items.COAL, 16));
        return furnace;
    }

    /**
     * Three 5 kW heaters on one standard cable (32 A): spread over L1, L2, L3 each phase carries 21.7 A and the
     * neutral nothing; moved onto L1 that phase carries 65 A, twice the rating, and so does the neutral.
     */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void imbalanceOverloadsOnePhaseAndTheNeutral(GameTestHelper h) {
        GridManager grid = GridManager.get(h.getLevel());
        if (!grid.threePhase()) {
            h.succeed(); // phases turned off in this world's config
            return;
        }
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        ResistiveHeaterBlockEntity a = heater(h, at(4), Phase.L1);
        ResistiveHeaterBlockEntity b = heater(h, new BlockPos(3, 1, 0), Phase.L2);
        ResistiveHeaterBlockEntity c = heater(h, new BlockPos(3, 1, 2), Phase.L3);
        h.startSequence()
                .thenWaitUntil(() -> {
                    Reading r = read(h, at(2));
                    h.assertTrue(r.phaseAmps().length == 3, "per-phase amps shown");
                    for (int p = 0; p < 3; p++) {
                        h.assertTrue(Math.abs(r.phaseAmps()[p] - 21.7) < 1.5, "L" + (p + 1) + " ≈ 21.7 A, got "
                                + r.phaseAmps()[p]);
                    }
                    h.assertTrue(r.neutralAmps() < 1, "balanced: no neutral current, got " + r.neutralAmps());
                    h.assertTrue(r.loadFraction() < 0.8, "well within the cable's rating");
                    h.assertTrue(read(h, new BlockPos(3, 1, 0)).phase() == Phase.L2.ordinal(), "heater on L2");
                })
                .thenExecute(() -> {
                    b.setPhase(Phase.L1);
                    c.setPhase(Phase.L1);
                })
                .thenWaitUntil(() -> {
                    Reading r = read(h, at(2));
                    h.assertTrue(r.phaseAmps()[0] > 60, "all on L1: ≈65 A, got " + r.phaseAmps()[0]);
                    h.assertTrue(r.phaseAmps()[1] < 0.5 && r.phaseAmps()[2] < 0.5, "L2, L3 idle");
                    h.assertTrue(r.neutralAmps() > 60, "the neutral carries it back, got " + r.neutralAmps());
                    h.assertTrue(r.loadFraction() > 1.8, "twice the cable's rating, got " + r.loadFraction());
                    h.assertTrue(a.getLevel() != null, "still there");
                })
                .thenSucceed();
    }

    /** Sneak-using a multimeter moves a consumer L1 → L2 → L3 → L1; the choice is saved with the block. */
    @GameTest(template = ROW, timeoutTicks = 40)
    public static void phaseChoiceCyclesAndIsSaved(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        ResistiveHeaterBlockEntity heater = heater(h, at(1), Phase.L1);
        GridManager grid = GridManager.get(h.getLevel());
        GridManager.NodeKey key = GridManager.NodeKey.block(h.absolutePos(at(1)));
        h.assertTrue(grid.loadPhase(key) == Phase.L1, "on L1");
        h.assertTrue(heater.cyclePhase() == Phase.L2 && grid.loadPhase(key) == Phase.L2, "then L2");
        h.assertTrue(heater.cyclePhase() == Phase.L3 && grid.loadPhase(key) == Phase.L3, "then L3");
        h.assertTrue(heater.cyclePhase() == Phase.L1 && grid.loadPhase(key) == Phase.L1, "back to L1");
        heater.cyclePhase();
        CompoundTag saved = heater.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue("L2".equals(saved.getString("kvPhase")), "saved, got " + saved);

        h.setBlock(at(3), KVBlocks.ARC_FURNACE.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ElectricMachineBlockEntity furnace = h.getBlockEntity(at(3));
        h.succeedWhen(() -> { // it joins the grid on its first tick
            h.assertTrue(grid.loadPhase(GridManager.NodeKey.block(h.absolutePos(at(3)))) == Phase.THREE,
                    "the 20 kW arc furnace is three-phase");
            h.assertTrue(furnace.cyclePhase() == null, "a three-phase machine has no phase to choose");
        });
    }

    /**
     * The arc furnace draws 17.6 kvar on top of its 20 kW. An automatic LV capacitor bank next to it switches in
     * two 10 kvar steps, and the current in the supply cable falls by about a quarter.
     */
    @GameTest(template = ROW, timeoutTicks = 300)
    public static void capacitorBankCorrectsPowerFactor(GameTestHelper h) {
        ElectricMachineBlockEntity furnace = arcFurnace(h);
        h.setBlock(new BlockPos(2, 1, 0), KVBlocks.LV_CAPACITOR_BANK.get());
        CapacitorBankBlockEntity bank = h.getBlockEntity(new BlockPos(2, 1, 0));
        bank.setSetting(0);
        double[] before = {0};
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(furnace.drawnWatts() > 19_500, "furnace running, " + furnace.drawnWatts());
                    Reading r = read(h, at(3));
                    h.assertTrue(Math.abs(r.vars() - ARC_VARS) < 0.05 * ARC_VARS,
                            "furnace takes ≈17.6 kvar, got " + r.vars());
                })
                .thenExecute(() -> {
                    before[0] = read(h, at(1)).amps();
                    bank.setSetting(-1); // automatic
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(bank.steps() == 2, "two steps in, got " + bank.steps());
                    double after = read(h, at(1)).amps();
                    h.assertTrue(after < 0.8 * before[0], "supply current down from " + before[0] + " to " + after);
                    Reading r = read(h, new BlockPos(2, 1, 0));
                    h.assertTrue(r.vars() < -15_000, "bank supplying ≈20 kvar, got " + r.vars());
                })
                .thenExecute(() -> h.setBlock(new BlockPos(2, 2, 0), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertTrue(bank.steps() == 0, "redstone switches it out"))
                .thenSucceed();
    }

    /**
     * Two automatic banks on one island take turns: between them they switch in the two steps the arc furnace
     * needs, then hold still (rather than both switching in on the same picture, overcorrecting, and both
     * switching out again, every second).
     */
    @GameTest(template = ROW, timeoutTicks = 400)
    public static void twoAutomaticBanksSettleTogether(GameTestHelper h) {
        ElectricMachineBlockEntity furnace = arcFurnace(h);
        h.setBlock(new BlockPos(2, 1, 0), KVBlocks.LV_CAPACITOR_BANK.get());
        h.setBlock(new BlockPos(2, 1, 2), KVBlocks.LV_CAPACITOR_BANK.get());
        CapacitorBankBlockEntity a = h.getBlockEntity(new BlockPos(2, 1, 0));
        CapacitorBankBlockEntity b = h.getBlockEntity(new BlockPos(2, 1, 2));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(furnace.drawnWatts() > 19_500, "furnace running");
                    h.assertTrue(a.steps() + b.steps() == 2, "two steps in between them, got "
                            + a.steps() + " + " + b.steps());
                })
                .thenExecuteFor(80, () -> h.assertTrue(a.steps() + b.steps() == 2,
                        "and they stay in, got " + a.steps() + " + " + b.steps()))
                .thenSucceed();
    }

    /** Only one automatic switch per island until a solution shows it. */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void reactiveSwitchClaimsAreOnePerSolve(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.STANDARD_LV_CABLE.get());
        GridManager grid = GridManager.get(h.getLevel());
        GridManager.NodeKey one = GridManager.NodeKey.block(h.absolutePos(at(1)));
        GridManager.NodeKey two = GridManager.NodeKey.block(h.absolutePos(at(2)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(grid.isEnergised(one), "solved"))
                .thenExecute(() -> {
                    h.assertTrue(grid.claimReactiveSwitch(one), "first claim granted");
                    h.assertTrue(!grid.claimReactiveSwitch(two), "second on the same island refused this tick");
                })
                .thenWaitUntil(() -> h.assertTrue(grid.claimReactiveSwitch(two),
                        "granted once a solution includes the first"))
                .thenSucceed();
    }

    /** A power factor corrector in the arc furnace brings it to 0.95: 6.6 kvar instead of 17.6. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void correctorUpgradeRaisesPowerFactor(GameTestHelper h) {
        ElectricMachineBlockEntity furnace = arcFurnace(h);
        h.assertTrue(furnace.fitUpgrade(new ItemStack(KVItems.POWER_FACTOR_CORRECTOR.get())), "corrector fits");
        h.assertTrue(Math.abs(furnace.powerFactor() - 0.95) < 1e-9, "0.95 with it");
        double corrected = 20_000 * Math.sqrt(1 - 0.95 * 0.95) / 0.95;
        h.succeedWhen(() -> {
            h.assertTrue(furnace.drawnWatts() > 19_500, "running");
            Reading r = read(h, at(3));
            h.assertTrue(Math.abs(r.vars() - corrected) < 0.05 * corrected, "≈6.6 kvar, got " + r.vars());
        });
    }
}
