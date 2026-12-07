package io.github.grumpydrago.kilovolt.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.api.Scada;
import io.github.grumpydrago.kilovolt.api.event.ElectricShockEvent;
import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.compat.info.ConductorGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import io.github.grumpydrago.kilovolt.data.KVGuideBook;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.hazard.Hazards;
import io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 11: the SCADA API, CC: Tweaked peripherals, API events and the guide book's multiblocks. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IntegrationGameTests {
    private static final String ROW = "empty_12x3x3";
    private static final String IMMUNE = "kilovolt_test_immune";

    /** Events seen, for the event tests (listeners are registered once, for the whole run). */
    private static final List<ProtectionOperatedEvent> OPERATED = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean LISTENING = new AtomicBoolean();

    private IntegrationGameTests() {}

    private static void listen() {
        if (LISTENING.compareAndSet(false, true)) {
            NeoForge.EVENT_BUS.addListener(ProtectionOperatedEvent.class, OPERATED::add);
            NeoForge.EVENT_BUS.addListener(ElectricShockEvent.class, e -> {
                if (e.getEntity().getTags().contains(IMMUNE)) {
                    e.setCanceled(true);
                }
            });
        }
    }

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

    private static InlineDeviceBlockEntity device(GameTestHelper h, BlockPos pos, net.minecraft.world.level.block.Block b) {
        h.setBlock(pos, b.defaultBlockState().setValue(InlineDeviceBlock.FACING, Direction.EAST));
        return h.getBlockEntity(pos);
    }

    private static void heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting);
        heater.setPhase(Phase.L1); // one circuit: everything on the same phase
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }

    /**
     * SCADA reads a breaker (state, current, island) and switches it remotely; a padlock stops it closing; a
     * hand-operated isolator refuses remote commands.
     */
    @GameTest(template = ROW, timeoutTicks = 300)
    public static void scadaReadsAndSwitchesBreaker(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        InlineDeviceBlockEntity isolator = device(h, at(2), KVBlocks.ISOLATOR_SWITCH.get());
        InlineDeviceBlockEntity breaker = device(h, at(3), KVBlocks.CIRCUIT_BREAKER.get());
        h.setBlock(at(4), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(5), 2);
        Player electrician = h.makeMockPlayer(GameType.SURVIVAL);
        var level = h.getLevel();
        BlockPos cb = h.absolutePos(at(3));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "live"))
                .thenExecute(() -> {
                    Map<String, Object> r = Scada.read(level, cb);
                    h.assertTrue(r != null && "switchgear".equals(r.get("point")), "a switchgear point: " + r);
                    h.assertTrue("breaker".equals(r.get("device")) && Boolean.TRUE.equals(r.get("closed")),
                            "closed breaker: " + r);
                    h.assertTrue((double) r.get("amps") > 8, "≈ 8.7 A: " + r.get("amps"));
                    Map<String, Object> island = map(r.get("island"));
                    h.assertTrue(Boolean.TRUE.equals(island.get("energised"))
                            && Math.abs((double) island.get("frequencyHz") - 50) < 0.1, "live 50 Hz island");
                    h.assertTrue(Scada.setClosed(level, cb, false).ok(), "remote open");
                })
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(5)).energised(), "load dead"))
                .thenExecute(() -> {
                    h.assertTrue(breaker.lock(electrician), "padlocked");
                    Scada.Result r = Scada.setClosed(level, cb, true);
                    h.assertTrue(!r.ok() && r.reason().startsWith("locked out"), "lockout holds: " + r);
                    electrician.setShiftKeyDown(true);
                    breaker.interact(electrician);
                    h.assertTrue(!breaker.isLocked(), "padlock off");
                    Scada.Result manual = Scada.setClosed(level, h.absolutePos(at(2)), false);
                    h.assertTrue(!manual.ok() && isolator.isClosed(), "isolator is hand-operated: " + manual);
                    h.assertTrue(Scada.setClosed(level, cb, true).ok(), "remote close");
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "back on"))
                .thenSucceed();
    }

    /** A breaker tripping on overcurrent posts {@link ProtectionOperatedEvent}; switching it by hand doesn't. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void protectionEventOnTrip(GameTestHelper h) {
        listen();
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        InlineDeviceBlockEntity breaker = device(h, at(2), KVBlocks.CIRCUIT_BREAKER.get());
        h.setBlock(at(3), KVBlocks.HEAVY_LV_CABLE.get());
        for (int x = 4; x <= 7; x++) {
            heater(h, at(x), 4); // 20 kW on a 16 A breaker
        }
        BlockPos abs = h.absolutePos(at(2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(breaker.isTripped(), "tripped"))
                .thenExecute(() -> {
                    ProtectionOperatedEvent e = OPERATED.stream().filter(x -> x.getPos().equals(abs)).findFirst()
                            .orElseThrow(() -> new GameTestAssertException("no event for the trip"));
                    h.assertTrue(e.getCause() == ProtectionOperatedEvent.Cause.OVERCURRENT
                            && e.getDevice().equals("breaker") && e.getAmps() > 50, "overcurrent, " + e.getAmps());
                    long before = OPERATED.stream().filter(x -> x.getPos().equals(abs)).count();
                    Scada.setClosed(h.getLevel(), abs, false); // already open; and not a trip
                    h.assertTrue(OPERATED.stream().filter(x -> x.getPos().equals(abs)).count() == before,
                            "switching isn't an operation");
                })
                .thenSucceed();
    }

    /** A listener cancelling {@link ElectricShockEvent} stops the damage. */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void shockEventCancels(GameTestHelper h) {
        listen();
        Pig spared = h.spawn(EntityType.PIG, at(2).above());
        Pig hurt = h.spawn(EntityType.PIG, at(6).above());
        spared.addTag(IMMUNE);
        h.runAfterDelay(2, () -> {
            float a = Hazards.shock(h.getLevel(), spared, 230, null);
            float b = Hazards.shock(h.getLevel(), hurt, 230, null);
            h.assertTrue(a == 0 && spared.getHealth() == spared.getMaxHealth(), "cancelled: no damage");
            h.assertTrue(b > 0 && hurt.getHealth() < hurt.getMaxHealth(), "the other pig is shocked");
            h.succeed();
        });
    }

    /** Grid monitor and plant points: read, change the monitor's mode, refuse to reset a healthy plant. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void scadaMonitorAndPlant(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(2), 2);
        BlockPos monitorPos = new BlockPos(1, 1, 0);
        h.setBlock(monitorPos, KVBlocks.GRID_MONITOR.get().defaultBlockState()
                .setValue(GridMonitorBlock.FACING, Direction.NORTH));
        h.setBlock(at(8), KVBlocks.HYDRO_PLANT_CONTROLLER.get());
        GridMonitorBlockEntity monitor = h.getBlockEntity(monitorPos);
        var level = h.getLevel();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(monitor.island() != null, "sampled"))
                .thenExecute(() -> {
                    Map<String, Object> r = Scada.read(level, h.absolutePos(monitorPos));
                    h.assertTrue(r != null && "grid_monitor".equals(r.get("point")) && "frequency".equals(r.get("mode")),
                            "monitor point: " + r);
                    h.assertTrue((double) map(r.get("island")).get("demandWatts") > 1999, "sees the load");
                    h.assertTrue(Scada.setMonitorMode(level, h.absolutePos(monitorPos), "RESERVE").ok(), "mode set");
                    h.assertTrue(monitor.mode() == GridMonitorBlockEntity.Mode.RESERVE, "reserve");
                    h.assertTrue(!Scada.setMonitorMode(level, h.absolutePos(monitorPos), "volts").ok(), "bad mode");

                    Map<String, Object> plant = Scada.read(level, h.absolutePos(at(8)));
                    h.assertTrue(plant != null && "power_plant".equals(plant.get("point"))
                            && Boolean.FALSE.equals(plant.get("formed")), "unformed plant: " + plant);
                    h.assertTrue(!Scada.resetPlant(level, h.absolutePos(at(8))).ok(), "nothing to reset");
                    h.assertTrue(Scada.read(level, h.absolutePos(new BlockPos(5, 1, 1))) == null, "air: no point");
                })
                .thenSucceed();
    }

    /** With CC: Tweaked installed, a breaker is a "switchgear" peripheral that switches it. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void computerCraftPeripheral(GameTestHelper h) {
        if (!ModList.get().isLoaded("computercraft")) {
            h.succeed(); // nothing to test without CC: Tweaked
            return;
        }
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        device(h, at(2), KVBlocks.CIRCUIT_BREAKER.get());
        heater(h, at(3), 2);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(3)).servedWatts() > 1999, "live"))
                .thenExecute(() -> CcProbe.openViaPeripheral(h, h.absolutePos(at(2))))
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(3)).energised(), "opened by the computer"))
                .thenSucceed();
    }

    /** Kept apart so CC: Tweaked classes load only when it is installed. */
    private static final class CcProbe {
        static void openViaPeripheral(GameTestHelper h, BlockPos pos) {
            var p = h.getLevel().getCapability(dan200.computercraft.api.peripheral.PeripheralCapability.get(), pos,
                    Direction.WEST);
            h.assertTrue(p instanceof io.github.grumpydrago.kilovolt.compat.computercraft.KiloVoltPeripheral,
                    "KiloVolt peripheral: " + p);
            h.assertTrue("switchgear".equals(p.getType()) && p.getAdditionalTypes().contains("kilovolt"), "types");
            var sw = (io.github.grumpydrago.kilovolt.compat.computercraft.KiloVoltPeripheral.Switchgear) p;
            try {
                h.assertTrue(sw.getFrequency() > 49.9, "frequency through the peripheral");
                Object[] r = sw.open();
                h.assertTrue(Boolean.TRUE.equals(r[0]), "open() → true");
                Object[] refused = sw.setSetpoint(49.0);
                h.assertTrue(Boolean.FALSE.equals(refused[0]) && refused.length == 2, "a breaker has no setpoint");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                throw new GameTestAssertException(e.getMessage());
            }
        }
    }

    /**
     * With KubeJS installed, the test script (src/gametest/kubejs) sees every shock through
     * {@code KiloVoltEvents.electricShock}, halves or cancels them by tag, and marks a tripped breaker it reads
     * through {@code KiloVoltScada} with a redstone block.
     */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void kubeJsScript(GameTestHelper h) {
        if (!ModList.get().isLoaded("kubejs")) {
            h.succeed();
            return;
        }
        Pig plain = h.spawn(EntityType.PIG, at(1).above());
        Pig halved = h.spawn(EntityType.PIG, at(4).above());
        Pig spared = h.spawn(EntityType.PIG, at(7).above());
        halved.addTag("kilovolt_js_half");
        spared.addTag("kilovolt_js_cancel");
        h.runAfterDelay(2, () -> {
            float full = Hazards.shock(h.getLevel(), plain, 230, null);
            float half = Hazards.shock(h.getLevel(), halved, 230, null);
            float none = Hazards.shock(h.getLevel(), spared, 230, null);
            h.assertTrue(plain.getTags().contains("kilovolt_js_seen"),
                    "the script saw the shock (is run/kubejs/server_scripts/kilovolt_gametest.js installed?)");
            h.assertTrue(full > 0 && Math.abs(half - full / 2) < 1e-3, "halved by the script: " + full + " → " + half);
            h.assertTrue(none == 0 && spared.getHealth() == spared.getMaxHealth(), "cancelled by the script");
            for (Pig pig : new Pig[] {plain, halved, spared}) {
                pig.discard();
            }
            // A breaker trip: the script reads it through KiloVoltScada and marks it.
            h.setBlock(new BlockPos(0, 1, 2), KVBlocks.CREATIVE_GENERATOR.get());
            h.setBlock(new BlockPos(1, 1, 2), KVBlocks.HEAVY_LV_CABLE.get());
            device(h, new BlockPos(2, 1, 2), KVBlocks.CIRCUIT_BREAKER.get());
            h.setBlock(new BlockPos(3, 1, 2), KVBlocks.HEAVY_LV_CABLE.get());
            for (int x = 4; x <= 7; x++) {
                heater(h, new BlockPos(x, 1, 2), 4);
            }
        });
        h.runAfterDelay(4, () -> h.succeedWhen(() -> h.assertBlockPresent(
                net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK, new BlockPos(2, 2, 2))));
    }

    /** Recipes a KubeJS script adds through our schemas load as machine recipes with every field in place. */
    @GameTest(template = "empty_3x3", timeoutTicks = 20)
    public static void kubeJsRecipes(GameTestHelper h) {
        if (!ModList.get().isLoaded("kubejs")) {
            h.succeed();
            return;
        }
        var recipes = h.getLevel().getRecipeManager();
        var diamond = recipes.byKey(KiloVolt.id("kubejs_test/diamond"));
        h.assertTrue(diamond.isPresent() && diamond.get().value()
                instanceof io.github.grumpydrago.kilovolt.recipe.ElectricRecipe, "crushing recipe from the script");
        var d = (io.github.grumpydrago.kilovolt.recipe.ElectricRecipe) diamond.get().value();
        h.assertTrue(d.machine() == io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine.JAW_CRUSHER,
                "a crusher recipe");
        h.assertTrue(d.result().is(net.minecraft.world.item.Items.DIAMOND), "makes a diamond");
        h.assertTrue(d.ingredients().size() == 1 && d.ingredients().getFirst().count() == 2
                && d.ingredients().getFirst().ingredient().test(new net.minecraft.world.item.ItemStack(
                        net.minecraft.world.item.Items.COAL_BLOCK)), "from 2 coal blocks");
        h.assertTrue(d.energy() == 10000, "10 kJ, got " + d.energy());
        h.assertTrue(d.byproduct().isPresent() && d.byproduct().get().item().is(net.minecraft.world.item.Items.EMERALD)
                && Math.abs(d.byproduct().get().chance() - 0.25f) < 1e-6, "emerald byproduct at 25 %");

        var hydrogen = recipes.byKey(KiloVolt.id("kubejs_test/hydrogen"));
        h.assertTrue(hydrogen.isPresent(), "fluid-only electrolysis recipe from the script");
        var e = (io.github.grumpydrago.kilovolt.recipe.ElectricRecipe) hydrogen.get().value();
        h.assertTrue(e.result().isEmpty() && e.ingredients().isEmpty(), "no items in or out");
        h.assertTrue(e.fluidOrNull() != null && e.fluidAmount() == 100, "100 mB of fluid in");
        h.assertTrue(e.fluidResult().getAmount() == 100
                && e.fluidResult().is(io.github.grumpydrago.kilovolt.registry.KVFluids.HYDROGEN.fluid().get()),
                "100 mB of hydrogen out");
        h.succeed();
    }

    /**
     * The guide book's multiblock (Patchouli's layout: top layer first, rows north to south, '0' the controller)
     * built as Patchouli would preview it forms a working steam plant.
     */
    @GameTest(template = PowerStationGameTests.BIG, timeoutTicks = 100)
    public static void guideBookStructureForms(GameTestHelper h) {
        StructureGuide steam = StructureGuide.all().getFirst();
        JsonObject mb = KVGuideBook.multiblock(steam);
        JsonArray layers = mb.getAsJsonArray("pattern");
        JsonObject mapping = mb.getAsJsonObject("mapping");
        int[] anchor = null;
        for (int l = 0; l < layers.size(); l++) {
            JsonArray rows = layers.get(l).getAsJsonArray();
            for (int z = 0; z < rows.size(); z++) {
                int x = rows.get(z).getAsString().indexOf('0');
                if (x >= 0) {
                    anchor = new int[] {x, layers.size() - 1 - l, z};
                }
            }
        }
        h.assertTrue(anchor != null, "an anchor");
        BlockPos controller = new BlockPos(7, 2, 7);
        var blocks = h.getLevel().holderLookup(Registries.BLOCK);
        for (int l = 0; l < layers.size(); l++) {
            JsonArray rows = layers.get(l).getAsJsonArray();
            int y = layers.size() - 1 - l;
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                for (int x = 0; x < row.length(); x++) {
                    char ch = row.charAt(x);
                    if (ch == '_' || ch == ' ') {
                        continue;
                    }
                    try {
                        BlockState state = BlockStateParser.parseForBlock(blocks,
                                mapping.get(String.valueOf(ch)).getAsString(), false).blockState();
                        h.setBlock(controller.offset(x - anchor[0], y - anchor[1], z - anchor[2]), state);
                    } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                        throw new GameTestAssertException(e.getMessage());
                    }
                }
            }
        }
        PlantControllerBlockEntity plant = h.getBlockEntity(controller);
        h.runAfterDelay(2, () -> {
            plant.recheck();
            h.assertTrue(plant.isFormed(), "the book's structure forms: " + plant.statusMessage().getString());
            h.assertTrue(ConductorGuide.all().size() == 9,
                    "the cable chart lists 6 cables (2 of them twin) and 3 lines");
            h.succeed();
        });
    }
}
