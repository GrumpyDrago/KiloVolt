package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Single-pole and three-pole breakers: what a single-pole one does to the phases of what it feeds. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoleGameTests {
    private static final String WIDE = "empty_12x3x3";

    private PoleGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static ResistiveHeaterBlockEntity heater(GameTestHelper h, BlockPos pos, Phase phase) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(1); // 1 kW
        heater.setPhase(phase);
        return heater;
    }

    private static Phase phaseAt(GameTestHelper h, BlockPos pos) {
        return GridManager.get(h.getLevel()).loadPhase(GridManager.NodeKey.block(h.absolutePos(pos)));
    }

    private static double served(GameTestHelper h, BlockPos pos) {
        var r = Readings.at(h.getLevel(), h.absolutePos(pos));
        return r == null ? 0 : r.servedWatts();
    }

    private static boolean phases(GameTestHelper h) {
        return GridManager.get(h.getLevel()).threePhase();
    }

    /** Breakers made before poles existed, and the plain item, are three-pole; the spec survives a round trip. */
    @GameTest(template = WIDE)
    public static void polesDefaultToThreeAndRoundTrip(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putInt("amps", 20);
        old.putString("curve", "C");
        h.assertTrue(ProtectionSpec.fromTag(old, null).poles() == 3, "an old save is three-pole");
        ProtectionSpec single = new ProtectionSpec(20, TripCurve.C, 1);
        h.assertTrue(ProtectionSpec.fromTag(single.toTag(), null).equals(single), "1P survives NBT");
        h.assertTrue(single.nextRating().singlePole() && single.nextCurve().singlePole(), "and re-rating");
        h.assertTrue(single.label().equals("20 A C 1P"), single.label());
        h.assertTrue(!new ProtectionSpec(20, TripCurve.GG, 1).singlePole(), "a fuse is never single-pole");
        h.assertTrue(!ProtectionSpec.DEFAULT_MCB.singlePole(), "the plain breaker is three-pole");
        var item = KVItems.singlePoleBreaker(4);
        h.assertTrue(item.get(KVDataComponents.PROTECTION.get()).singlePole() && item.getCount() == 4,
                "the cheap recipe's result");
        h.succeed();
    }

    /**
     * A single-pole way puts its whole circuit on its phase: a heater asking for L1 runs on L2 behind a way moved
     * to L2, and a three-phase machine there gets nothing (and says why).
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void singlePoleWayPutsItsCircuitOnOnePhase(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.DISTRIBUTION_BOARD.get().defaultBlockState()
                .setValue(DistributionBoardBlock.FACING, Direction.EAST));
        BlockState tray = CableRouteBlock.straight(KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(CableRouteBlock.SLOTS.get(0), RouteCable.STANDARD);
        for (int x = 3; x <= 5; x++) {
            h.setBlock(at(x), tray);
        }
        h.setBlock(at(6), KVBlocks.JUNCTION_BOX.get());
        heater(h, at(7), Phase.L1);
        BlockPos furnacePos = new BlockPos(6, 1, 0);
        h.setBlock(furnacePos, KVBlocks.ARC_FURNACE.get());
        ElectricMachineBlockEntity furnace = h.getBlockEntity(furnacePos);
        DistributionBoardBlockEntity board = h.getBlockEntity(at(2));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(board.install(0, ProtectionSpec.DEFAULT_SINGLE_POLE, null), "fit way 1");
                    h.assertTrue(board.wayPhase(0) == Phase.L1, "way 1 starts on L1");
                    h.assertTrue(board.cycleWayPhase(0) == Phase.L2, "moved to L2");
                })
                .thenWaitUntil(() -> h.assertTrue(served(h, at(7)) > 999, "the heater runs"))
                .thenExecute(() -> {
                    if (!phases(h)) {
                        return; // phases off in this world's config: one circuit, nothing to check
                    }
                    h.assertTrue(phaseAt(h, at(7)) == Phase.L2, "on L2, the way's phase: " + phaseAt(h, at(7)));
                    GridManager grid = GridManager.get(h.getLevel());
                    h.assertTrue(!grid.loadServable(GridManager.NodeKey.block(h.absolutePos(furnacePos))),
                            "a three-phase furnace can't run on one phase");
                    h.assertTrue(furnace.snapshot().getBoolean("noPhase"), "and its readout says so");
                    ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(7));
                    h.assertTrue(heater.circuitPhase() == Phase.L2, "the multimeter can't move the heater");
                    CompoundTag ways = board.snapshot(grid).getList("ways", 10).getCompound(0);
                    h.assertTrue(ways.getByte("phase") == Phase.L2.ordinal(), "the readout shows the way's phase");
                })
                .thenSucceed();
    }

    /** A single-pole breaker in a cable run carries one phase; moving it moves everything behind it. */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void inlineSinglePoleBreakerMovesWhatItFeeds(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST).setValue(InlineDeviceBlock.ON, true));
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(4), Phase.L1);
        heater(h, at(5), Phase.L2);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        breaker.setSpec(ProtectionSpec.DEFAULT_SINGLE_POLE);
        breaker.rejoinGrid();
        Phase[] first = new Phase[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(4)) > 999 && served(h, at(5)) > 999, "both run"))
                .thenExecute(() -> {
                    h.assertTrue(breaker.singlePole(), "single-pole");
                    if (!phases(h)) {
                        return;
                    }
                    first[0] = breaker.polePhase();
                    h.assertTrue(phaseAt(h, at(4)) == first[0] && phaseAt(h, at(5)) == first[0],
                            "both on the breaker's phase " + first[0] + ": " + phaseAt(h, at(4)) + ", "
                                    + phaseAt(h, at(5)));
                    h.assertTrue(breaker.cyclePolePhase() == first[0].next(), "moved on");
                })
                .thenWaitUntil(() -> {
                    if (phases(h)) {
                        h.assertTrue(phaseAt(h, at(4)) == first[0].next() && phaseAt(h, at(5)) == first[0].next(),
                                "both followed it: " + phaseAt(h, at(4)) + ", " + phaseAt(h, at(5)));
                    }
                })
                .thenExecute(() -> {
                    CompoundTag saved = breaker.saveWithoutMetadata(h.getLevel().registryAccess());
                    h.assertTrue(saved.contains("polePhase"), "its phase is saved");
                })
                .thenSucceed();
    }

    /**
     * Twin cable carries one phase: two heaters asking for different phases both run on the run's phase, and a
     * three-phase furnace on it gets nothing.
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void twinCableCarriesOnePhase(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        for (int x = 2; x <= 4; x++) {
            h.setBlock(at(x), KVBlocks.STANDARD_LV_TWIN_CABLE.get());
        }
        heater(h, at(5), Phase.L1);
        heater(h, new BlockPos(4, 1, 0), Phase.L3);
        BlockPos furnacePos = new BlockPos(4, 1, 2);
        h.setBlock(furnacePos, KVBlocks.ARC_FURNACE.get());
        BlockPos crusherPos = new BlockPos(3, 1, 2);
        h.setBlock(crusherPos, KVBlocks.JAW_CRUSHER.get());
        ElectricMachineBlockEntity crusher = h.getBlockEntity(crusherPos);
        crusher.fitUpgrade(new net.minecraft.world.item.ItemStack(KVItems.SPEED_UPGRADE.get()));
        crusher.fitUpgrade(new net.minecraft.world.item.ItemStack(KVItems.SPEED_UPGRADE.get()));
        crusher.setPhase(Phase.THREE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(5)) > 999 && served(h, new BlockPos(4, 1, 0)) > 999,
                        "both heaters run"))
                .thenExecute(() -> {
                    if (!phases(h)) {
                        return;
                    }
                    Phase a = phaseAt(h, at(5));
                    Phase b = phaseAt(h, new BlockPos(4, 1, 0));
                    h.assertTrue(a == b && a.single(), "one phase for the run: " + a + ", " + b);
                    h.assertTrue(!GridManager.get(h.getLevel())
                            .loadServable(GridManager.NodeKey.block(h.absolutePos(furnacePos))), "no 3φ on twin");
                    h.assertTrue(crusher.needsThreePhase(), "speed upgrades idle on one phase");
                    String why = crusher.statusMessage().getString();
                    h.assertTrue(why.contains("three-pole"), "and it says to feed it three-phase, not to use a "
                            + "multimeter: " + why);
                })
                .thenSucceed();
    }
}
