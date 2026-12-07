package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.MotorStart;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Machine upgrades and motor starting current. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UpgradeGameTests {
    private static final String ROW = "empty_12x3x3";
    /** The crusher's running power, W. */
    private static final double CRUSHER_W = ElectricRecipe.Machine.JAW_CRUSHER.ratedWatts;

    private UpgradeGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    /**
     * Creative generator, heavy cable, a 25 A breaker of the given curve, standard cable, then a jaw crusher at
     * x = 4 (5 kW, 21.7 A running, 6 × that starting: 130 A).
     */
    private static ElectricMachineBlockEntity crusherBehind(GameTestHelper h, TripCurve curve) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        breaker.setSpec(new ProtectionSpec(25, curve));
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        return place(h, at(4), KVBlocks.JAW_CRUSHER.get());
    }

    private static ElectricMachineBlockEntity place(GameTestHelper h, BlockPos pos, Block machine) {
        h.setBlock(pos, machine.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return h.getBlockEntity(pos);
    }

    /** A B25 trips instantly at 100 A: the crusher's 130 A start trips it every time. */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void bTypeBreakerTripsOnMotorStart(GameTestHelper h) {
        ElectricMachineBlockEntity crusher = crusherBehind(h, TripCurve.B);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        h.assertTrue(crusher.inrushMultiple() == 6, "crusher starts at 6×, got " + crusher.inrushMultiple());
        crusher.insert(new ItemStack(Items.RAW_IRON, 2));
        h.succeedWhen(() -> h.assertTrue(breaker.isTripped(), "B25 should trip on the start"));
    }

    /** A C25 (instant only at 187 A) rides through the same start, and the inrush dies away to the running 5 kW. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void cTypeBreakerRidesThroughStart(GameTestHelper h) {
        ElectricMachineBlockEntity crusher = crusherBehind(h, TripCurve.C);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        double[] peak = {0};
        h.onEachTick(() -> peak[0] = Math.max(peak[0], crusher.drawnWatts()));
        crusher.insert(new ItemStack(Items.RAW_IRON, 2));
        h.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    h.assertTrue(!breaker.isTripped() && breaker.isClosed(), "C25 holds");
                    h.assertTrue(peak[0] > 4 * CRUSHER_W, "drew a starting surge, peak " + peak[0]);
                    h.assertTrue(Math.abs(crusher.drawnWatts() - CRUSHER_W) < 0.02 * CRUSHER_W,
                            "back to 5 kW running, got " + crusher.drawnWatts());
                })
                .thenSucceed();
    }

    /** With a soft starter the start is held to 2× (43 A), well under the B25's 100 A: no trip, and it crushes. */
    @GameTest(template = ROW, timeoutTicks = 400)
    public static void softStarterPreventsTrip(GameTestHelper h) {
        ElectricMachineBlockEntity crusher = crusherBehind(h, TripCurve.B);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        h.assertTrue(crusher.fitUpgrade(new ItemStack(KVItems.SOFT_STARTER.get())), "soft starter fits a crusher");
        h.assertTrue(crusher.inrushMultiple() == UpgradeItem.SOFT_START_MULTIPLE, "start held to 2×");
        double[] peak = {0};
        h.onEachTick(() -> peak[0] = Math.max(peak[0], crusher.drawnWatts()));
        crusher.insert(new ItemStack(Items.RAW_IRON, 1));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(crusher.items().getStackInSlot(0).isEmpty()
                        && crusher.progress() == 0, "crushed"))
                .thenExecute(() -> {
                    h.assertTrue(!breaker.isTripped(), "B25 must not trip with a soft starter");
                    h.assertTrue(peak[0] <= 2 * CRUSHER_W + 1, "peak held to 10 kW, got " + peak[0]);
                    h.assertTrue(peak[0] > 1.5 * CRUSHER_W, "but there was a start, peak " + peak[0]);
                })
                .thenSucceed();
    }

    /** The motor model itself: full multiple at rest, decays, stays up through a blip, starts again after a stop. */
    @GameTest(template = "empty_3x3", timeoutTicks = 20)
    public static void motorStartModel(GameTestHelper h) {
        MotorStart m = new MotorStart();
        h.assertTrue(m.factor(6) == 6, "at rest: 6×");
        h.assertTrue(m.factor(1) == 1, "no motor: 1×");
        for (int i = 0; i < 40; i++) {
            m.tick(true, 1);
        }
        h.assertTrue(m.factor(6) < 1.04, "up to speed after 2 s: " + m.factor(6));
        for (int i = 0; i < MotorStart.RUN_DOWN_TICKS; i++) {
            m.tick(true, 0);
        }
        h.assertTrue(m.factor(6) < 1.04, "still turning through a short dip");
        m.tick(true, 0);
        h.assertTrue(m.factor(6) == 6, "run down after a longer outage: starts again at 6×");
        // Idle between items (nothing to do, not a power failure): a short gap doesn't restart the motor.
        for (int i = 0; i < 40; i++) {
            m.tick(true, 1);
        }
        for (int i = 0; i < MotorStart.RUN_DOWN_TICKS; i++) {
            m.tick(false, 0);
        }
        h.assertTrue(m.factor(6) < 1.04, "still turning through a short idle gap: " + m.factor(6));
        m.tick(false, 0);
        h.assertTrue(m.runningTicks() == 0, "stopped after idling longer than the run-down");
        h.succeed();
    }

    /** Upgrade arithmetic, slot rules, and that they survive a save. */
    @GameTest(template = ROW, timeoutTicks = 20)
    public static void upgradesChangeRatingAndEnergy(GameTestHelper h) {
        ElectricMachineBlockEntity crusher = place(h, at(1), KVBlocks.JAW_CRUSHER.get());
        crusher.setPhase(Phase.THREE); // past 7.4 kW the speed upgrades need all three phases
        h.assertTrue(crusher.ratedWatts() == CRUSHER_W && crusher.energyFactor() == 1, "plain");
        h.assertTrue(crusher.fitUpgrade(new ItemStack(KVItems.SPEED_UPGRADE.get())), "speed fits");
        h.assertTrue(crusher.fitUpgrade(new ItemStack(KVItems.SPEED_UPGRADE.get())), "second speed fits");
        h.assertTrue(!crusher.fitUpgrade(new ItemStack(KVItems.YIELD_UPGRADE.get())), "only two slots");
        h.assertTrue(Math.abs(crusher.ratedWatts() - CRUSHER_W * 2.25) < 1e-6, "2 × speed: 2.25× power");
        h.assertTrue(Math.abs(crusher.energyFactor() - 1.21) < 1e-9, "2 × speed: 1.21× energy");
        crusher.upgrades().setStackInSlot(1, new ItemStack(KVItems.EFFICIENCY_UPGRADE.get()));
        h.assertTrue(Math.abs(crusher.ratedWatts() - CRUSHER_W * 1.125) < 1e-6, "speed + efficiency: 1.125×");
        h.assertTrue(Math.abs(crusher.energyFactor() - 0.88) < 1e-9, "speed + efficiency: 0.88× energy");

        CompoundTag saved = crusher.saveWithoutMetadata(h.getLevel().registryAccess());
        ElectricMachineBlockEntity copy = place(h, at(3), KVBlocks.JAW_CRUSHER.get());
        copy.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(copy.count(UpgradeItem.Kind.SPEED) == 1 && copy.count(UpgradeItem.Kind.EFFICIENCY) == 1,
                "upgrades saved and loaded");

        ElectricMachineBlockEntity furnace = place(h, at(5), KVBlocks.INDUCTION_FURNACE.get());
        h.assertTrue(!furnace.fitUpgrade(new ItemStack(KVItems.SOFT_STARTER.get())), "no motor: no soft starter");
        h.assertTrue(furnace.inrushMultiple() == 1, "induction furnace has no inrush");
        h.assertTrue(crusher.fitUpgrade(new ItemStack(Items.DIRT)) == false, "dirt is no upgrade");
        h.succeed();
    }

    /**
     * A speed upgrade takes the 5 kW crusher to 7.5 kW, past the 7.4 kW one phase can give: on a single phase the
     * speed upgrades sit idle (with a warning) until it is wired to 3φ with the multimeter, and idle again if it
     * goes back to one phase. Other upgrades keep working.
     */
    @GameTest(template = ROW, timeoutTicks = 60)
    public static void speedUpgradesNeedAThreePhaseSupply(GameTestHelper h) {
        GridManager grid = GridManager.get(h.getLevel());
        if (!grid.threePhase()) {
            h.succeed(); // phases turned off in this world's config: no single-phase limit
            return;
        }
        h.assertTrue(!io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine.COIL_WINDER.canNeedThreePhase(),
                "a 3 kW coil winder never passes 7.4 kW, so it isn't offered 3φ");
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        ElectricMachineBlockEntity crusher = place(h, at(1), KVBlocks.JAW_CRUSHER.get());
        GridManager.NodeKey key = GridManager.NodeKey.block(h.absolutePos(at(1)));
        crusher.fitUpgrade(new ItemStack(KVItems.SPEED_UPGRADE.get()));
        crusher.fitUpgrade(new ItemStack(KVItems.EFFICIENCY_UPGRADE.get())); // 5.6 kW: fine on one phase
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(grid.loadPhase(key) != null && grid.loadPhase(key).single(),
                        "starts single-phase, got " + grid.loadPhase(key)))
                .thenExecute(() -> {
                    h.assertTrue(!crusher.needsThreePhase(), "speed + efficiency stays under the limit");
                    h.assertTrue(Math.abs(crusher.ratedWatts() - CRUSHER_W * 1.125) < 1e-6, "both work");
                    crusher.upgrades().setStackInSlot(1, new ItemStack(KVItems.SPEED_UPGRADE.get()));
                    h.assertTrue(crusher.needsThreePhase(), "two speed upgrades: 11.25 kW on one phase");
                    h.assertTrue(crusher.ratedWatts() == CRUSHER_W && crusher.energyFactor() == 1,
                            "so they do nothing: " + crusher.ratedWatts());
                    h.assertTrue(crusher.statusMessage().getString().contains("3φ"), "and it says why: "
                            + crusher.statusMessage().getString());
                    h.assertTrue(crusher.snapshot().contains("needs3ph"), "the readouts warn too");
                    Phase phase = null;
                    for (int i = 0; i < 4 && phase != Phase.THREE; i++) {
                        phase = crusher.cyclePhase();
                    }
                    h.assertTrue(phase == Phase.THREE && grid.loadPhase(key) == Phase.THREE,
                            "the multimeter cycle reaches 3φ, got " + phase);
                    h.assertTrue(!crusher.needsThreePhase(), "wired to three phases");
                    h.assertTrue(Math.abs(crusher.ratedWatts() - CRUSHER_W * 2.25) < 1e-6, "speed upgrades work: "
                            + crusher.ratedWatts());
                    CompoundTag saved = crusher.saveWithoutMetadata(h.getLevel().registryAccess());
                    h.assertTrue("THREE".equals(saved.getString("kvPhase")), "3φ is saved, got " + saved);
                    h.assertTrue(crusher.cyclePhase() == Phase.L1 && crusher.needsThreePhase(),
                            "back to L1: idle again");
                })
                .thenSucceed();
    }

    /**
     * Upgrades fitted mid-item keep the item's progress as a fraction: running fast on speed upgrades, then
     * switching to efficiency upgrades for the end, finishes nothing sooner.
     */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void swappingUpgradesKeepsProgressFraction(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        ElectricMachineBlockEntity crusher = place(h, at(2), KVBlocks.JAW_CRUSHER.get());
        crusher.fitUpgrade(new ItemStack(KVItems.SOFT_STARTER.get()));
        crusher.insert(new ItemStack(Items.RAW_IRON, 4));
        double[] before = {0};
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(crusher.progress() > 0.3, "running, " + crusher.progress()))
                .thenExecute(() -> {
                    before[0] = crusher.progress();
                    crusher.upgrades().setStackInSlot(0, new ItemStack(KVItems.EFFICIENCY_UPGRADE.get()));
                    crusher.upgrades().setStackInSlot(1, new ItemStack(KVItems.EFFICIENCY_UPGRADE.get()));
                    double after = crusher.progress();
                    h.assertTrue(Math.abs(after - before[0]) < 1e-9,
                            "progress " + before[0] + " stays put when the energy per item drops, got " + after);
                })
                .thenSucceed();
    }

    /** A yield upgrade lifts the byproduct chance: 1.5× per upgrade, never past certain. */
    @GameTest(template = "empty_3x3", timeoutTicks = 20)
    public static void yieldRaisesByproductChance(GameTestHelper h) {
        var r = new ElectricRecipe(ElectricRecipe.Machine.JAW_CRUSHER,
                java.util.List.of(new net.neoforged.neoforge.common.crafting.SizedIngredient(
                        net.minecraft.world.item.crafting.Ingredient.of(Items.GRAVEL), 1)), java.util.Optional.empty(),
                new ItemStack(Items.GRAVEL), java.util.Optional.of(new ElectricRecipe.Byproduct(
                        new ItemStack(Items.FLINT), 0.5f)), net.neoforged.neoforge.fluids.FluidStack.EMPTY, 1000, false);
        var random = net.minecraft.util.RandomSource.create(1);
        int plain = 0;
        int doubled = 0;
        for (int i = 0; i < 4000; i++) {
            plain += r.rollByproduct(random, 1).isEmpty() ? 0 : 1;
            doubled += r.rollByproduct(random, 2.25).isEmpty() ? 0 : 1;
        }
        h.assertTrue(Math.abs(plain / 4000.0 - 0.5) < 0.04, "50 % plain, got " + plain / 40.0);
        h.assertTrue(doubled == 4000, "capped at certain, got " + doubled);
        h.succeed();
    }

    /**
     * Yield costs energy (1.3 × per item) and only fits machines with a byproduct; the RCD and frequency relay take
     * only a three-pole breaker.
     */
    @GameTest(template = "empty_3x3", timeoutTicks = 20)
    public static void yieldCostsEnergyAndNeedsAByproduct(GameTestHelper h) {
        ElectricMachineBlockEntity crusher = place(h, new BlockPos(0, 1, 0), KVBlocks.JAW_CRUSHER.get());
        h.assertTrue(crusher.fitUpgrade(new ItemStack(KVItems.YIELD_UPGRADE.get())), "fits a crusher");
        h.assertTrue(Math.abs(crusher.energyFactor() - 1.3) < 1e-9, "1.3 × the energy: " + crusher.energyFactor());
        h.assertTrue(crusher.ratedWatts() == CRUSHER_W, "at the same power");
        ElectricMachineBlockEntity extruder = place(h, new BlockPos(2, 1, 0), KVBlocks.CABLE_EXTRUDER.get());
        h.assertTrue(!extruder.fitUpgrade(new ItemStack(KVItems.YIELD_UPGRADE.get())), "no byproduct: refused");
        var threePole = io.github.grumpydrago.kilovolt.recipe.ThreePoleBreakerIngredient.of();
        h.assertTrue(threePole.test(new ItemStack(KVItems.CIRCUIT_BREAKER.get())), "a three-pole breaker counts");
        h.assertTrue(!threePole.test(KVItems.singlePoleBreaker(1)), "a single-pole one doesn't");
        h.succeed();
    }
}
