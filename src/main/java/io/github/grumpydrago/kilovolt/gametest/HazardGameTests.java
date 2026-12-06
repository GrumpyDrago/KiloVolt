package io.github.grumpydrago.kilovolt.gametest;

import static io.github.grumpydrago.kilovolt.gametest.PowerStationGameTests.BIG;
import static io.github.grumpydrago.kilovolt.gametest.PowerStationGameTests.p;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.hazard.Hazards;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 10: shock, RCDs, gloves, arc flash, lockout and lightning (STANDARD realism). */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HazardGameTests {
    private static final String ROW = "empty_12x3x3";

    private HazardGameTests() {}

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
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
    }

    private static InlineDeviceBlockEntity device(GameTestHelper h, BlockPos pos,
                                                  net.minecraft.world.level.block.Block block, Direction facing) {
        h.setBlock(pos, block.defaultBlockState().setValue(InlineDeviceBlock.FACING, facing));
        return h.getBlockEntity(pos);
    }

    private static Pig penned(GameTestHelper h, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            h.setBlock(pos.relative(d), Blocks.GLASS);
        }
        return h.spawn(EntityType.PIG, pos);
    }

    private static boolean hurt(Pig pig) {
        return !pig.isAlive() || pig.getHealth() < pig.getMaxHealth();
    }

    /** An animal on a live 11 kV pin insulator is electrocuted. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void liveInsulatorElectrocutes(GameTestHelper h) {
        h.setBlock(p(3, 2), KVBlocks.MV_INSULATOR.get().defaultBlockState().setValue(ConnectorBlock.FACING, Direction.UP));
        PowerStationGameTests.stepDown(h, 4, 2, Direction.EAST); // MV cable (4), transformer (5)
        h.setBlock(p(6, 2), KVBlocks.CREATIVE_GENERATOR.get());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, p(3, 2)).volts() > 10_000, "insulator live"))
                .thenExecute(() -> {
                    Pig pig = penned(h, p(3, 3));
                    h.assertTrue(pig.isAlive(), "pig placed");
                })
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getEntitiesOfClass(Pig.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(p(3, 3))).inflate(1)).stream()
                        .allMatch(HazardGameTests::hurt), "pig electrocuted"))
                .thenSucceed();
    }

    /** Cutting a live 230 V cable hurts; Class 0 gloves stop it. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void cuttingLiveCableShocks(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(3), 2);
        Player bare = h.makeMockPlayer(GameType.SURVIVAL);
        Player gloved = h.makeMockPlayer(GameType.SURVIVAL);
        gloved.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(KVItems.CLASS_0_GLOVES.get()));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(3)).servedWatts() > 1999, "live"))
                .thenExecute(() -> {
                    double v = Hazards.breakingLive(h.getLevel(), bare, h.absolutePos(at(2)));
                    h.assertTrue(v > 200, "live at " + v + " V");
                    h.assertTrue(bare.getHealth() < 15, "shocked: " + bare.getHealth());
                    Hazards.breakingLive(h.getLevel(), gloved, h.absolutePos(at(2)));
                    h.assertTrue(gloved.getHealth() == gloved.getMaxHealth(), "gloves protect: " + gloved.getHealth());
                    h.assertTrue(gloved.getOffhandItem().getDamageValue() == 1, "gloves wear");
                })
                .thenSucceed();
    }

    /** With an RCD upstream the same shock is a jolt, and the RCD trips; on its line side it doesn't help. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void rcdCutsTheShock(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        InlineDeviceBlockEntity rcd = device(h, at(2), KVBlocks.RCD.get(), Direction.EAST);
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(4), 2);
        Player lineSide = h.makeMockPlayer(GameType.SURVIVAL);
        Player loadSide = h.makeMockPlayer(GameType.SURVIVAL);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(4)).servedWatts() > 1999, "live"))
                .thenExecute(() -> {
                    Hazards.breakingLive(h.getLevel(), lineSide, h.absolutePos(at(1)));
                    h.assertTrue(lineSide.getHealth() < 15, "line side: full shock " + lineSide.getHealth());
                    h.assertTrue(rcd.isClosed(), "line-side fault isn't the RCD's");
                    Hazards.breakingLive(h.getLevel(), loadSide, h.absolutePos(at(3)));
                    h.assertTrue(loadSide.getHealth() > 19, "load side: a jolt " + loadSide.getHealth());
                    h.assertTrue(!rcd.isClosed() && rcd.isTripped(), "RCD tripped");
                })
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(4)).energised(), "load side dead"))
                .thenSucceed();
    }

    /** A padlocked isolator stays open for everyone but the lock's owner. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void lockoutHoldsIsolatorOpen(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        InlineDeviceBlockEntity isolator = device(h, at(2), KVBlocks.ISOLATOR_SWITCH.get(), Direction.EAST);
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(4), 2);
        Player owner = h.makeMockPlayer(GameType.SURVIVAL);
        Player other = h.makeMockPlayer(GameType.SURVIVAL);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(4)).servedWatts() > 1999, "live"))
                .thenExecute(() -> {
                    h.assertTrue(!isolator.lock(owner), "must be open first");
                    isolator.interact(owner);
                    h.assertTrue(!isolator.isClosed(), "opened");
                    h.assertTrue(isolator.lock(owner), "locked");
                    h.assertTrue(h.getBlockState(at(2)).getValue(InlineDeviceBlock.LOCKED), "padlock shows");
                    isolator.interact(other);
                    isolator.setClosed(true);
                    other.setShiftKeyDown(true);
                    isolator.interact(other);
                    h.assertTrue(!isolator.isClosed() && isolator.isLocked(), "nobody else closes or unlocks it");
                    owner.setShiftKeyDown(true);
                    isolator.interact(owner);
                    h.assertTrue(!isolator.isLocked(), "owner took the lock off");
                    h.assertTrue(owner.getInventory().countItem(KVItems.PADLOCK.get()) == 1, "and got it back");
                    owner.setShiftKeyDown(false);
                    isolator.interact(owner);
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, at(4)).servedWatts() > 1999, "back on"))
                .thenSucceed();
    }

    /**
     * Opening an 11 kV disconnector on 20 kW of load draws an arc (fed by 2 MW of generation) that burns a pig
     * standing on it.
     */
    @GameTest(template = BIG, timeoutTicks = 300)
    public static void disconnectorOpenedOnLoadArcs(GameTestHelper h) {
        h.setBlock(p(8, 2), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(new BlockPos(8, 2, 4), KVBlocks.CREATIVE_GENERATOR.get());
        PowerStationGameTests.stepDown(h, 6, 2, Direction.EAST); // MV cable (6), transformer (7)
        InlineDeviceBlockEntity disconnector = device(h, p(5, 2), KVBlocks.MV_DISCONNECTOR.get(), Direction.WEST);
        PowerStationGameTests.stepDown(h, 4, 2, Direction.WEST); // MV cable (4), transformer (3)
        h.setBlock(p(2, 2), KVBlocks.HEAVY_LV_CABLE.get());
        for (BlockPos pos : new BlockPos[] {p(1, 2), new BlockPos(2, 2, 4), new BlockPos(2, 2, 6), p(2, 3)}) {
            heater(h, pos, 4);
        }
        Player operator = h.makeMockPlayer(GameType.SURVIVAL);
        Pig[] pig = new Pig[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(read(h, p(1, 2)).servedWatts() > 4999, "on load");
                    h.assertTrue(disconnector.amps() > InlineDeviceBlockEntity.NEGLIGIBLE_AMPS,
                            "more than negligible current: " + disconnector.amps());
                })
                .thenExecute(() -> pig[0] = penned(h, p(5, 3)))
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertTrue(!hurt(pig[0]), "pig fine so far");
                    disconnector.interact(operator);
                    h.assertTrue(!disconnector.isClosed(), "opened");
                    h.assertTrue(hurt(pig[0]), "arc flash burnt the pig: " + pig[0].getHealth());
                })
                .thenSucceed();
    }

    /**
     * Lightning near a line attaches to its insulator (the tallest thing about) and the surge trips the
     * breaker feeding it; with a surge arrester on the insulator, nothing trips.
     */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void lightningSurgeTripsUnlessArrested(GameTestHelper h) {
        lightning(h, false);
    }

    @GameTest(template = BIG, timeoutTicks = 200)
    public static void surgeArresterClampsLightning(GameTestHelper h) {
        lightning(h, true);
    }

    private static void lightning(GameTestHelper h, boolean arrester) {
        h.setBlock(p(10, 2), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(p(9, 2), KVBlocks.STANDARD_LV_CABLE.get());
        InlineDeviceBlockEntity breaker = device(h, p(8, 2), KVBlocks.CIRCUIT_BREAKER.get(), Direction.WEST);
        h.setBlock(p(7, 2), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, p(6, 2), 2);
        for (int y = 3; y <= 9; y++) {
            h.setBlock(p(7, y), KVBlocks.STANDARD_LV_CABLE.get());
        }
        BlockPos insulator = p(7, 10);
        h.setBlock(insulator, KVBlocks.LV_WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(ConnectorBlock.FACING, Direction.UP));
        if (arrester) {
            h.setBlock(new BlockPos(7, 10, 4), KVBlocks.SURGE_ARRESTER.get());
        }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, p(6, 2)).servedWatts() > 1999, "live"))
                .thenExecute(() -> {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(h.getLevel());
                    Vec3 strike = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 5)));
                    bolt.moveTo(strike);
                    h.getLevel().addFreshEntity(bolt);
                    h.assertTrue(bolt.blockPosition().equals(h.absolutePos(insulator).above()),
                            "attached to the insulator: " + bolt.blockPosition());
                    if (arrester) {
                        h.assertTrue(breaker.isClosed(), "arrester clamped the surge");
                    } else {
                        h.assertTrue(breaker.isTripped(), "surge tripped the breaker");
                    }
                    bolt.discard();
                })
                .thenSucceed();
    }
}
