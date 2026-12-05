package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Cables;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/** What occupies one slot of a cable route. Stored in the block state so it renders and syncs for free. */
public enum RouteCable implements StringRepresentable {
    NONE("none", null),
    LIGHT("light", Cables.LIGHT_LV),
    STANDARD("standard", Cables.STANDARD_LV),
    HEAVY("heavy", Cables.HEAVY_LV),
    MV("mv", Cables.MV);

    private final String name;
    private final @Nullable CableSpec spec;

    RouteCable(String name, @Nullable CableSpec spec) {
        this.name = name;
        this.spec = spec;
    }

    public @Nullable CableSpec spec() {
        return spec;
    }

    public static RouteCable of(CableSpec spec) {
        for (RouteCable c : values()) {
            if (c.spec == spec) {
                return c;
            }
        }
        return NONE;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
