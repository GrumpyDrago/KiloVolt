package io.github.grumpydrago.kilovolt.client.dev;

import com.mojang.logging.LogUtils;
import io.github.grumpydrago.kilovolt.KiloVolt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Development aid for machines without a GPU (run with Mesa's software OpenGL): {@code gradlew runScreenshots}
 * creates a fresh superflat world, builds {@link ScreenshotScene}, photographs it from fixed cameras into
 * {@code run-screenshots/screenshots/kv_*.png} and quits. Does nothing unless {@code -Dkilovolt.autoshot=true}.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class AutoShot {
    static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("kilovolt.autoshot");
    private static final String WORLD = "kilovolt_screenshots";
    /** Minimum ticks to wait at each camera position; then until the terrain has finished meshing. */
    private static final int SETTLE_TICKS = 60;
    private static final int MAX_WAIT_TICKS = 1200;

    /** A camera position (eye), what it looks at, and whether the HUD (crosshair, Jade) is shown. */
    private record Shot(String name, Vec3 eye, Vec3 target, boolean gui, @Nullable Runnable screen,
                        @Nullable BiConsumer<ServerPlayer, BlockPos> setup) {
        Shot(String name, Vec3 eye, Vec3 target, boolean gui) {
            this(name, eye, target, gui, null, null);
        }

        /** A GUI screen (recipe viewer, guide book) over the overview. */
        static Shot screen(String name, Runnable open) {
            return new Shot(name, new Vec3(14, 18, -78), new Vec3(14, 5, -48), true, open, null);
        }

        /** With something set up first on the server thread (held item, time of day), given the scene origin. */
        static Shot with(String name, Vec3 eye, Vec3 target, BiConsumer<ServerPlayer, BlockPos> setup) {
            return new Shot(name, eye, target, true, null, setup);
        }
    }

    /** Opens the screen of the block at {@code block} (relative to the scene), as a right-click would. */
    static Shot menu(String name, Vec3 eye, Vec3 target, BlockPos block) {
        return new Shot(name, eye, target, true, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.getSingleplayerServer().execute(() -> {
                ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                BlockPos pos = origin.offset(block);
                player.serverLevel().getBlockState(pos).useWithoutItem(player.serverLevel(), player,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP,
                                pos, false));
            });
        }, null);
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** Cameras, relative to the scene origin. */
    private static final List<Shot> SHOTS = List.of(
            new Shot("overview", new Vec3(-8, 9, -14), new Vec3(6, 0, 6), false),
            new Shot("tray_catwalk", new Vec3(5.5, 3.2, -2.5), new Vec3(5.5, 0, 2.5), false),
            new Shot("route_corners", new Vec3(-4.5, 3.6, -2.2), new Vec3(-4.5, 0, 1.8), false),
            new Shot("trench_conduit", new Vec3(11.5, 2.6, 12), new Vec3(5, 0, 6.5), false),
            new Shot("cables", new Vec3(5, 3.5, -13), new Vec3(3, 0, -6), false),
            new Shot("cables_walls", new Vec3(-12.5, 2.6, -1.5), new Vec3(-16.5, 1.6, -8), false),
            new Shot("cable_entries", new Vec3(3.2, 1.5, -11.6), new Vec3(4.6, 0.3, -9), false),
            new Shot("cable_entries_gen", new Vec3(2.6, 1.3, -11.2), new Vec3(1.0, 0.3, -9), false),
            new Shot("controllers", new Vec3(-15.5, 2.2, -19.5), new Vec3(-15.5, 0.5, -13.5), false),
            new Shot("cables_walls_close", new Vec3(-16.2, 1.4, -5.2), new Vec3(-17.5, 1.2, -8), false),
            new Shot("overhead", new Vec3(6, 2.5, 6), new Vec3(6, 4.5, 16), false),
            new Shot("overhead_side", new Vec3(-6, 3, 20), new Vec3(8, 4, 18), false),
            new Shot("jade_tray", new Vec3(5.5, 2.0, -1.6), new Vec3(5.5, 0.15, 0.5), true),
            new Shot("jade_connector", new Vec3(2.5, 5.5, 14.5), new Vec3(0.5, 4.3, 14.5), true),
            new Shot("capacitor_banks", new Vec3(4, 2.2, -13.5), new Vec3(4, 0.4, -10), false),
            new Shot("jade_capacitor", new Vec3(3.5, 1.1, -12.2), new Vec3(3.5, 0.5, -10), true),
            new Shot("devices", new Vec3(6.5, 3.5, -19.5), new Vec3(6.5, 0.3, -13.5), false),
            new Shot("jade_breaker", new Vec3(2.5, 2.2, -16.2), new Vec3(2.5, 0.4, -13.5), true),
            new Shot("board", new Vec3(21.5, 2.4, 3.8), new Vec3(18.7, 0.6, 0.5), false),
            new Shot("jade_board", new Vec3(20.4, 1.0, 0.5), new Vec3(19.0, 0.55, 0.5), true),
            new Shot("transmission", new Vec3(54, 9, -22), new Vec3(54, 5, 2), false),
            new Shot("substation", new Vec3(33, 4.5, -6), new Vec3(36, 1, 0.5), false),
            new Shot("tower", new Vec3(46, 8, -9), new Vec3(54.5, 10, 0.5), false),
            new Shot("pole_transformer", new Vec3(82, 7, 1), new Vec3(87.5, 5.5, 8.5), false),
            new Shot("jade_transformer", new Vec3(69.5, 1.1, -1.7), new Vec3(69.5, 0.5, 0.5), true),
            new Shot("jade_stepup", new Vec3(36.5, 1.1, -1.7), new Vec3(36.5, 0.5, 0.5), true),
            new Shot("storage", new Vec3(9.5, 4.5, -27), new Vec3(9.5, 0.5, -19.5), false),
            new Shot("jade_battery", new Vec3(0.5, 1.6, -21.7), new Vec3(0.5, 1.5, -19.5), true),
            new Shot("jade_inverter", new Vec3(2.5, 1.1, -21.7), new Vec3(2.5, 0.5, -19.5), true),
            new Shot("jade_grid_tie", new Vec3(7.5, 1.1, -21.7), new Vec3(7.5, 0.5, -19.5), true),
            new Shot("jade_ups", new Vec3(14.5, 1.1, -21.7), new Vec3(14.5, 0.5, -19.5), true),
            new Shot("jade_ats", new Vec3(18.5, 1.1, -21.7), new Vec3(18.5, 0.5, -19.5), true),
            new Shot("renewables", new Vec3(12, 10, -45), new Vec3(11.5, 1, -29.5), false),
            new Shot("wind_turbine", new Vec3(5, 8, -34), new Vec3(8.5, 6.5, -29.5), false),
            new Shot("jade_hybrid_coupled", new Vec3(5.5, 1.1, -31.7), new Vec3(5.5, 0.5, -29.5), true),
            new Shot("jade_solar", new Vec3(3.5, 1.1, -31.7), new Vec3(3.5, 0.5, -29.5), true),
            new Shot("jade_hydro", new Vec3(11.5, 0.9, -31.0), new Vec3(11.5, 0.5, -29.5), true),
            new Shot("jade_geothermal", new Vec3(14.5, 1.1, -31.7), new Vec3(14.5, 0.5, -29.5), true),
            new Shot("jade_biomass", new Vec3(17.5, 1.1, -31.7), new Vec3(17.5, 0.5, -29.5), true),
            new Shot("jade_mppt", new Vec3(22.5, 1.1, -31.7), new Vec3(22.5, 0.5, -29.5), true),
            new Shot("power_stations", new Vec3(14, 18, -78), new Vec3(14, 5, -48), false),
            new Shot("steam_plant", new Vec3(-5, 6, -57), new Vec3(1.5, 1.5, -48), false),
            new Shot("wind_large", new Vec3(18, 10, -70), new Vec3(22.5, 11, -50), false),
            new Shot("jade_steam", new Vec3(0.5, 1.7, -51.7), new Vec3(0.5, 1.5, -49.5), true),
            new Shot("jade_hydro", new Vec3(8.5, 1.7, -51.7), new Vec3(8.5, 1.5, -49.5), true),
            new Shot("jade_pumped", new Vec3(14.5, 1.7, -51.7), new Vec3(14.5, 1.5, -49.5), true),
            new Shot("jade_bess", new Vec3(26.5, 1.1, -51.7), new Vec3(26.5, 0.5, -49.5), true),
            new Shot("jade_nacelle", new Vec3(22.5, 12.4, -52.5), new Vec3(22.5, 13.4, -50.5), true),
            new Shot("grid_dynamics", new Vec3(45.5, 6, -41), new Vec3(45.5, 0.5, -30), false),
            new Shot("jade_relay", new Vec3(43.5, 1.1, -31.7), new Vec3(43.5, 0.5, -29.5), true),
            new Shot("jade_monitor", new Vec3(41.5, 1.1, -32.7), new Vec3(41.5, 0.5, -30.5), true),
            new Shot("jade_breaker", new Vec3(49.5, 1.1, -31.7), new Vec3(49.5, 0.5, -29.5), true),
            new Shot("hazards", new Vec3(45.5, 4, -47), new Vec3(45.5, 0.5, -37.5), false),
            new Shot("jade_lockout", new Vec3(44.5, 1.3, -39.7), new Vec3(44.5, 0.6, -37.5), true),
            new Shot("jade_rcd", new Vec3(42.5, 1.1, -39.7), new Vec3(42.5, 0.5, -37.5), true),
            new Shot("materials", new Vec3(65, 4, -37), new Vec3(64, 0.3, -28.5), false),
            new Shot("jade_arc_furnace", new Vec3(62.5, 1.1, -32.2), new Vec3(62.5, 0.5, -29.5), true),
            new Shot("jade_electrolytic_cell", new Vec3(65.5, 1.1, -32.2), new Vec3(65.5, 0.5, -29.5), true),
            new Shot("processing_lv", new Vec3(72, 5, -52), new Vec3(72, 0.5, -43), false),
            new Shot("processing_mv", new Vec3(91, 4, -50), new Vec3(91, 0.5, -43), false),
            new Shot("gas_turbine_furnace", new Vec3(66, 7, -66), new Vec3(66.5, 1.5, -57), false),
            Shot.with("wires_night", new Vec3(-6, 3, 20), new Vec3(8, 4, 18),
                    (p, o) -> p.serverLevel().setDayTime(18000)),
            new Shot("lighting_day", new Vec3(-38, 4.5, -5), new Vec3(-37, 0.5, 3), false),
            Shot.with("lighting_night", new Vec3(-38, 4.5, -5), new Vec3(-37, 0.5, 3), (p, o) -> {
                p.serverLevel().setDayTime(18000);
                // Log the block light beside each fitting, for checking the lighting without looking.
                for (int[] c : new int[][] {{2, 1, 2}, {4, 1, 2}, {6, 1, 2}, {8, 1, 2}, {10, 1, 2}, {12, 0, 3},
                        {10, 0, 13}, {4, 0, 5}}) {
                    net.minecraft.core.BlockPos q = o.offset(-45 + c[0], c[1], c[2]);
                    LOG.info("[AutoShot] block light at lighting {}: {}", java.util.Arrays.toString(c),
                            p.serverLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q));
                }
            }),
            Shot.with("lighting_night_close", new Vec3(-39.5, 2.2, -1.8), new Vec3(-39.5, 0.3, 1.5),
                    (p, o) -> p.serverLevel().setDayTime(18000)),
            new Shot("lighting_close", new Vec3(-39.5, 2.2, -1.8), new Vec3(-39.5, 0.3, 1.5), false),
            new Shot("drilling_rig", new Vec3(-41.5, 4, -13), new Vec3(-41, -1, -8), false),
            Shot.with("multimeter_hud", new Vec3(2.5, 2.2, -16.2), new Vec3(2.5, 0.4, -13.5),
                    (p, o) -> hold(p, new ItemStack(KVItems.MULTIMETER.get()))),
            Shot.with("wire_preview", new Vec3(2.5, 5.5, 11.5), new Vec3(0.5, 4.35, 14.5), (p, o) -> {
                ItemStack coil = new ItemStack(KVItems.LV_AERIAL_CABLE.get(), 64);
                coil.set(KVDataComponents.WIRE_START.get(), GlobalPos.of(p.serverLevel().dimension(), o.offset(12, 4, 26)));
                hold(p, coil);
            }),
            Shot.with("cutters_target", new Vec3(6, 3.5, 11.5), new Vec3(6, 2.25, 14.5),
                    (p, o) -> hold(p, new ItemStack(KVItems.WIRE_CUTTERS.get()))),
            menu("build_preview", new Vec3(36, 6, -66), new Vec3(40.5, 1.5, -57), new BlockPos(40, 1, -60)),
            menu("gui_board", new Vec3(20.4, 1.0, 0.5), new Vec3(19.0, 0.55, 0.5), new BlockPos(18, 0, 0)),
            menu("gui_arc_furnace", new Vec3(62.5, 1.1, -32.2), new Vec3(62.5, 0.5, -29.5),
                    new BlockPos(62, 0, -30)),
            Shot.screen("jei_arc_furnace", () -> DevScreens.jei("arc_furnace")),
            Shot.screen("jei_electrolysis", () -> DevScreens.jei("electrolysis")),
            menu("gui_flotation", new Vec3(68.5, 1.1, -45.2), new Vec3(68.5, 0.5, -42.5), new BlockPos(68, 0, -43)),
            Shot.screen("jei_flotation", () -> DevScreens.jei("flotation")),
            Shot.screen("jei_cable_extrusion", () -> DevScreens.jei("cable_extrusion")),
            Shot.screen("jei_chlor_alkali", () -> DevScreens.jei("chlor_alkali")),
            Shot.screen("guide_ore_processing", () -> DevScreens.guide("materials/ore_processing")),
            Shot.screen("guide_tech_tree", () -> DevScreens.guide("materials/tech_tree")),
            Shot.screen("guide_upgrades", () -> DevScreens.guide("materials/upgrades")),
            Shot.screen("jei_power_station", () -> DevScreens.jei("power_station")),
            Shot.screen("jei_conductors", () -> DevScreens.jei("conductors")),
            Shot.screen("guide_landing", () -> DevScreens.guide(null)),
            Shot.screen("guide_steam_plant", () -> DevScreens.guide("power_stations/steam_plant")),
            Shot.screen("guide_large_wind", () -> DevScreens.guide("power_stations/large_wind")),
            Shot.screen("guide_frequency", () -> DevScreens.guide("grid/frequency")));

    private enum Stage { WAIT_MENU, LOADING, BUILDING, SHOOTING, FINISHING, DONE }

    private static Stage stage = Stage.WAIT_MENU;
    private static final AtomicBoolean BUILT = new AtomicBoolean();
    private static BlockPos origin = BlockPos.ZERO;
    private static int shot;
    private static int waited;
    private static boolean positioned;

    private AutoShot() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == Stage.DONE) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null); // focus loss over remote desktop
        }
        switch (stage) {
            case WAIT_MENU -> {
                if (mc.getOverlay() == null && mc.screen != null && mc.level == null) {
                    createWorld(mc);
                    stage = Stage.LOADING;
                }
            }
            case LOADING -> {
                ServerLevel level = serverLevel(mc);
                if (level != null && mc.player != null && mc.screen == null) {
                    stage = Stage.BUILDING;
                    mc.getSingleplayerServer().execute(() -> buildScene(mc));
                }
            }
            case BUILDING -> {
                if (BUILT.get()) {
                    stage = Stage.SHOOTING;
                }
            }
            case SHOOTING -> {
                hover(mc);
                shoot(mc);
            }
            case FINISHING -> {
                if (++waited > 40) { // let the last PNG finish writing
                    LOG.info("[AutoShot] done, {} screenshots in {}", SHOTS.size(),
                            mc.gameDirectory.toPath().resolve("screenshots"));
                    stage = Stage.DONE;
                    mc.stop();
                }
            }
            default -> { }
        }
    }

    private static void createWorld(Minecraft mc) {
        mc.options.onboardAccessibility = false;
        mc.options.pauseOnLostFocus = false;
        mc.options.tutorialStep = TutorialSteps.NONE;
        mc.options.renderDistance().set(8);
        mc.options.save();
        deleteWorld(mc.gameDirectory.toPath().resolve("saves").resolve(WORLD));

        LOG.info("[AutoShot] creating superflat world '{}'", WORLD);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    /** Server thread. */
    private static void buildScene(Minecraft mc) {
        ServerLevel level = serverLevel(mc);
        if (level == null) {
            return;
        }
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime(6000);
        level.setWeatherParameters(1_000_000, 0, false, false);
        origin = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
        LOG.info("[AutoShot] building scene at {}", origin);
        ScreenshotScene.build(level, origin);
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        BUILT.set(true);
    }

    /** Creative flight switches off whenever the player touches the ground; keep the camera still. */
    private static void hover(Minecraft mc) {
        if (mc.player != null) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void shoot(Minecraft mc) {
        if (shot >= SHOTS.size()) {
            stage = Stage.FINISHING;
            waited = 0;
            return;
        }
        Shot s = SHOTS.get(shot);
        if (!positioned) {
            if (mc.screen != null) {
                mc.setScreen(null);
            }
            mc.options.hideGui = !s.gui();
            mc.getToasts().clear();
            Vec3 eye = Vec3.atLowerCornerOf(origin).add(s.eye());
            Vec3 target = Vec3.atLowerCornerOf(origin).add(s.target());
            Vec3 d = target.subtract(eye);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            mc.getSingleplayerServer().execute(() -> {
                ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                player.teleportTo(player.serverLevel(), eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
                hold(player, ItemStack.EMPTY);
                player.serverLevel().setDayTime(6000);
                if (s.setup() != null) {
                    s.setup().accept(player, origin);
                }
            });
            positioned = true;
            waited = 0;
            return;
        }
        if (s.screen() != null && waited == SETTLE_TICKS / 2 && mc.screen == null) {
            s.screen().run();
        }
        waited++;
        boolean meshed = mc.levelRenderer.hasRenderedAllSections();
        if ((waited >= SETTLE_TICKS && meshed) || waited >= MAX_WAIT_TICKS) {
            String file = String.format("kv_%02d_%s.png", shot + 1, s.name());
            Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), msg -> { });
            LOG.info("[AutoShot] {} ({} ticks{})", file, waited, meshed ? "" : ", terrain still meshing");
            shot++;
            positioned = false;
        }
    }

    private static ServerLevel serverLevel(Minecraft mc) {
        return mc.getSingleplayerServer() == null ? null : mc.getSingleplayerServer().overworld();
    }

    private static void deleteWorld(Path dir) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            LOG.warn("[AutoShot] could not delete old world {}", dir, e);
        }
    }
}
