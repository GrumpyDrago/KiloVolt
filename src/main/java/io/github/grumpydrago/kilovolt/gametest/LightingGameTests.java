package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.DrillingRigBlock;
import io.github.grumpydrago.kilovolt.block.FloodlightBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.LightFixtureBlock;
import io.github.grumpydrago.kilovolt.block.MountedLightBlock;
import io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.lighting.Bulb;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Light fittings, lamps and their controls, and the drilling rig. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LightingGameTests {
    private static final String WIDE = "empty_12x3x3";

    private LightingGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block);
    }

    private static GridManager.NodeKey key(GameTestHelper h, BlockPos pos) {
        return GridManager.NodeKey.block(h.absolutePos(pos));
    }

    private static double served(GameTestHelper h, BlockPos pos) {
        return GridManager.get(h.getLevel()).servedWatts(key(h, pos));
    }

    private static int light(GameTestHelper h, BlockPos pos) {
        return h.getBlockState(pos).getValue(LightFixtureBlock.LIGHT);
    }

    private static void fit(GameTestHelper h, BlockPos pos, Bulb bulb) {
        LightFixtureBlockEntity.fitNew(h.getLevel(), h.absolutePos(pos), bulb);
    }

    private static void supply(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
    }

    /** An empty fitting draws nothing; fit an LED bulb and it takes its 8 W and gives light level 12. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void bulbMakesTheLight(GameTestHelper h) {
        supply(h);
        place(h, 2, KVBlocks.LAMP.get());
        h.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertTrue(served(h, at(2)) == 0, "empty fitting draws nothing");
                    h.assertTrue(light(h, at(2)) == 0, "and is dark");
                    fit(h, at(2), Bulb.LED);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(light(h, at(2)) == 12, "LED lit: " + light(h, at(2)));
                    h.assertTrue(Math.abs(served(h, at(2)) - 8) < 0.5, "8 W: " + served(h, at(2)));
                })
                .thenSucceed();
    }

    /**
     * A fluorescent batten on its magnetic ballast runs at 0.5 power factor (36 W takes about 62 var); a
     * correction capacitor brings that down.
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void battenNeedsCorrection(GameTestHelper h) {
        supply(h);
        h.setBlock(at(2), KVBlocks.FLUORESCENT_BATTEN.get().defaultBlockState()
                .setValue(MountedLightBlock.FACING, Direction.UP));
        fit(h, at(2), Bulb.FLUORESCENT_TUBE);
        GridManager grid = GridManager.get(h.getLevel());
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(light(h, at(2)) > 0, "tube struck");
                    h.assertTrue(grid.servedVars(key(h, at(2))) > 50, "0.5 PF: " + grid.servedVars(key(h, at(2))));
                })
                .thenExecute(() -> {
                    LightFixtureBlockEntity batten = h.getBlockEntity(at(2));
                    h.assertTrue(batten.fitCapacitor(), "capacitor fitted");
                })
                .thenWaitUntil(() -> h.assertTrue(grid.servedVars(key(h, at(2))) < 20,
                        "corrected: " + grid.servedVars(key(h, at(2)))))
                .thenSucceed();
    }

    /** A light switch in the cable switches the light after it. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void lightSwitchSwitches(GameTestHelper h) {
        supply(h);
        h.setBlock(at(2), KVBlocks.LIGHT_SWITCH.get().defaultBlockState().setValue(InlineDeviceBlock.FACING,
                Direction.EAST));
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        place(h, 4, KVBlocks.LAMP.get());
        fit(h, at(4), Bulb.INCANDESCENT);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(light(h, at(4)) > 0, "lit with the switch on"))
                .thenExecute(() -> ((InlineDeviceBlockEntity) h.getBlockEntity(at(2))).setClosed(false))
                .thenWaitUntil(() -> h.assertTrue(light(h, at(4)) == 0, "dark with it off"))
                .thenSucceed();
    }

    /** The emergency light stays dark on a healthy supply and lights from its battery when it fails. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void emergencyLightOnPowerCut(GameTestHelper h) {
        supply(h);
        h.setBlock(at(2), KVBlocks.EMERGENCY_LIGHT.get().defaultBlockState()
                .setValue(MountedLightBlock.FACING, Direction.UP));
        h.startSequence()
                .thenIdle(40)
                .thenExecute(() -> h.assertTrue(light(h, at(2)) == 0, "dark while the supply is on"))
                .thenExecute(() -> place(h, 0, Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(light(h, at(2)) > 0, "lit from its battery"))
                .thenSucceed();
    }

    /** A floodlight throws its light onto the wall it's aimed at, and takes it back when it goes dark. */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void floodlightLightsWhereItAims(GameTestHelper h) {
        supply(h);
        h.setBlock(at(2), KVBlocks.FLOODLIGHT.get().defaultBlockState().setValue(FloodlightBlock.FACING,
                Direction.EAST).setValue(FloodlightBlock.TILT, 0));
        fit(h, at(2), Bulb.HALOGEN_FLOOD);
        h.setBlock(at(11), Blocks.STONE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertBlockPresent(KVBlocks.LIGHT_BEAM.get(), at(10)))
                .thenExecute(() -> {
                    LightFixtureBlockEntity flood = h.getBlockEntity(at(2));
                    flood.removeBulb(null);
                })
                .thenWaitUntil(() -> h.assertBlockNotPresent(KVBlocks.LIGHT_BEAM.get(), at(10)))
                .thenSucceed();
    }

    /**
     * A street light's photocell lights it when its sky goes dark (here: shut in a box, which the photocell
     * can't tell from night).
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void streetLightPhotocell(GameTestHelper h) {
        BlockPos head = new BlockPos(4, 2, 1);
        h.setBlock(new BlockPos(2, 2, 1), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(new BlockPos(3, 2, 1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(head, KVBlocks.STREET_LIGHT.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.StreetLightBlock.FACING, Direction.EAST));
        fit(h, head, Bulb.LED_MODULE);
        h.startSequence()
                .thenIdle(80)
                .thenExecute(() -> h.assertTrue(light(h, head) == 0 || h.getLevel().isNight(),
                        "off in daylight"))
                .thenExecute(() -> {
                    // Shut it in a stone box: no sky light reaches the photocell (a roof alone won't do, the
                    // sky light comes in from the sides).
                    for (int x = 1; x <= 5; x++) {
                        for (int y = 1; y <= 3; y++) {
                            for (int z = 0; z <= 2; z++) {
                                if (h.getBlockState(new BlockPos(x, y, z)).isAir()) {
                                    h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                                }
                            }
                        }
                    }
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(light(h, head) > 0, "lit once dark");
                    h.assertTrue(served(h, head) > 90, "100 W LED module: " + served(h, head));
                })
                .thenSucceed();
    }

    /** The drilling rig cuts out the blocks under it into its hopper, wearing its bit. */
    @GameTest(template = WIDE, timeoutTicks = 400)
    public static void drillingRigCutsDown(GameTestHelper h) {
        BlockPos rig = new BlockPos(2, 2, 1);
        h.setBlock(new BlockPos(0, 2, 1), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(new BlockPos(1, 2, 1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(rig.below(), Blocks.STONE);
        h.setBlock(rig.below(2), Blocks.COBBLESTONE);
        h.setBlock(rig, KVBlocks.DRILLING_RIG.get().defaultBlockState().setValue(DrillingRigBlock.FACING,
                Direction.NORTH));
        DrillingRigBlockEntity d = h.getBlockEntity(rig);
        d.resize(-4); // a single column
        d.items().setStackInSlot(DrillingRigBlockEntity.BIT, new ItemStack(KVItems.STEEL_DRILL_BIT.get()));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertBlockPresent(Blocks.AIR, rig.below());
                    h.assertBlockPresent(Blocks.AIR, rig.below(2));
                    int cobble = 0;
                    for (int i = DrillingRigBlockEntity.BUFFER_0; i < DrillingRigBlockEntity.SLOTS; i++) {
                        ItemStack s = d.items().getStackInSlot(i);
                        if (s.is(Items.COBBLESTONE)) {
                            cobble += s.getCount();
                        }
                    }
                    h.assertTrue(cobble >= 2, "spoil in the hopper: " + cobble);
                    h.assertTrue(d.mined() >= 2, "counted");
                })
                .thenExecute(() -> {
                    h.assertTrue(io.github.grumpydrago.kilovolt.item.DrillBitItem.wear(
                            d.items().getStackInSlot(DrillingRigBlockEntity.BIT)) >= 2, "bit worn");
                    h.setBlock(rig, Blocks.AIR); // stop before it digs out the test floor
                })
                .thenSucceed();
    }
}
