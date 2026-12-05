package io.github.grumpydrago.kilovolt.block;

import net.minecraft.util.StringRepresentable;

/** What one way of a distribution board shows. */
public enum WayState implements StringRepresentable {
    EMPTY, ON, OFF, TRIPPED;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
