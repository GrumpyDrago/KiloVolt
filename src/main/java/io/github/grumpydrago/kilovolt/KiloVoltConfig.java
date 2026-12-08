package io.github.grumpydrago.kilovolt;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server (per-world) configuration. */
public final class KiloVoltConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue FE_PER_JOULE = BUILDER
            .comment("How many FE one joule of KiloVolt energy is worth.",
                    "Default 1.0 means 1 FE/t = 20 W. Lower it if large power stations overpower other mods.")
            .defineInRange("fePerJoule", 1.0, 0.0001, 1000.0);

    public static final ModConfigSpec.DoubleValue FUEL_ENERGY_SCALE = BUILDER
            .comment("Scales the heat every fuel gives (furnace fuels in generators and boilers, and liquid fuels).",
                    "1.0 is the real heating value: a piece of coal is 24 MJ, millions of FE, far more than other",
                    "mods give for it. The default 0.05 makes a coal about 1.2 MJ of heat (~360 kJ, 360k FE, from a",
                    "biomass set). Renewables, batteries and storage are not affected.")
            .defineInRange("fuelEnergyScale", io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner.DEFAULT_SCALE,
                    0.001, 1.0);

    public static final ModConfigSpec.IntValue SOLVER_INTERVAL_TICKS = BUILDER
            .comment("Ticks between full electrical solves when nothing changes (topology changes force a solve).")
            .defineInRange("solverIntervalTicks", 10, 1, 200);

    public static final ModConfigSpec.BooleanValue THREADED_SOLVER = BUILDER
            .comment("Run the electrical solver on a background thread (recommended).",
                    "Set to false to run it inline on the server thread, e.g. for debugging.")
            .define("threadedSolver", true);

    public static final ModConfigSpec.BooleanValue POWER_FACTOR = BUILDER
            .comment("Model reactive power: motors and arc furnaces draw more current than their watts alone need,",
                    "generators can run out of vars (their voltage sags), and capacitor banks correct it.",
                    "Set to false for every load at unity power factor.")
            .define("powerFactor", true);

    public static final ModConfigSpec.BooleanValue THREE_PHASE = BUILDER
            .comment("Model the three LV phases (L1, L2, L3): single-phase loads sit on one phase, big machines draw",
                    "from all three, and an unbalanced load puts current in the neutral and loads one phase of a",
                    "transformer harder. Set to false for the simple single-phase model. Takes effect on restart.")
            .define("threePhase", true);

    public static final ModConfigSpec.EnumValue<RealismPreset> REALISM = BUILDER
            .comment("How punishing faults and hazards are: CASUAL, STANDARD or HARDCORE.")
            .defineEnum("realism", RealismPreset.STANDARD);

    public static final ModConfigSpec.BooleanValue CHUNK_LOAD_POWER_STATIONS = BUILDER
            .comment("Keep formed power stations' chunks loaded, so they keep generating with nobody nearby.",
                    "Cables, lines, switchgear and transformers stay in the grid when their chunks unload either way.")
            .define("chunkLoadPowerStations", true);

    public static final ModConfigSpec.DoubleValue BULB_LIFE_SCALE = BUILDER
            .comment("Multiplies how long lamps last. A lamp's rated life is in lit in-game hours (1000 ticks each):",
                    "an incandescent bulb lasts 1000 hours, about 14 hours of real time lit. 0 = lamps never wear out.")
            .defineInRange("bulbLifeScale", 1.0, 0.0, 1000.0);

    public static final ModConfigSpec.IntValue DRILL_MAX_SIZE = BUILDER
            .comment("Largest square a drilling rig may work, blocks a side (odd).")
            .defineInRange("drillMaxSize", 9, 1, 15);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public enum RealismPreset { CASUAL, STANDARD, HARDCORE }

    private KiloVoltConfig() {}

    /** Pushes config values that the pure simulation reads into it (on load, reload and client sync). */
    public static void onConfig(net.neoforged.fml.event.config.ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC && SPEC.isLoaded()) {
            io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner.setScale(FUEL_ENERGY_SCALE.get());
        }
    }
}
