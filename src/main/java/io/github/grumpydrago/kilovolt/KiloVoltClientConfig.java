package io.github.grumpydrago.kilovolt;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client configuration: what this player sees. */
public final class KiloVoltClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue WIRE_RENDER_DISTANCE = BUILDER
            .comment("How far away overhead wires are drawn, in blocks.")
            .defineInRange("wireRenderDistance", 160, 32, 256);

    public static final ModConfigSpec.BooleanValue MULTIMETER_HUD = BUILDER
            .comment("Show live readings of the block you look at while holding a multimeter.")
            .define("multimeterHud", true);

    public static final ModConfigSpec.BooleanValue WIRE_PREVIEW = BUILDER
            .comment("While stringing a wire, show where it will hang and whether it fits.")
            .define("wirePreview", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private KiloVoltClientConfig() {}
}
