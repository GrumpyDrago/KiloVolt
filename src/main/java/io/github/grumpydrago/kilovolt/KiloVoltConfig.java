package io.github.grumpydrago.kilovolt;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server (per-world) configuration. */
public final class KiloVoltConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue FE_PER_JOULE = BUILDER
            .comment("How many FE one joule of KiloVolt energy is worth.",
                    "Default 1.0 means 1 FE/t = 20 W. Lower it if large power stations overpower other mods.")
            .defineInRange("fePerJoule", 1.0, 0.0001, 1000.0);

    public static final ModConfigSpec.IntValue SOLVER_INTERVAL_TICKS = BUILDER
            .comment("Ticks between full electrical solves when nothing changes (topology changes force a solve).")
            .defineInRange("solverIntervalTicks", 10, 1, 200);

    public static final ModConfigSpec.BooleanValue THREADED_SOLVER = BUILDER
            .comment("Run the electrical solver on a background thread (recommended).",
                    "Set to false to run it inline on the server thread, e.g. for debugging.")
            .define("threadedSolver", true);

    public static final ModConfigSpec.EnumValue<RealismPreset> REALISM = BUILDER
            .comment("How punishing faults and hazards are: CASUAL, STANDARD or HARDCORE.")
            .defineEnum("realism", RealismPreset.STANDARD);

    public static final ModConfigSpec.BooleanValue CHUNK_LOAD_POWER_STATIONS = BUILDER
            .comment("Keep formed power stations' chunks loaded, so they keep generating with nobody nearby.",
                    "Cables, lines, switchgear and transformers stay in the grid when their chunks unload either way.")
            .define("chunkLoadPowerStations", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public enum RealismPreset { CASUAL, STANDARD, HARDCORE }

    private KiloVoltConfig() {}
}
