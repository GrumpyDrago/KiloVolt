package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.sim.lighting.Bulb;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/** A kind of light fitting: what lamp it takes and whether it has a ballast. */
public enum Fixture {
    /** The standing lamp: comes with an incandescent bulb. */
    LAMP(Bulb.Socket.E27, false),
    /** Ceiling, wall or floor light (mounted on the face you click). */
    LIGHT_FITTING(Bulb.Socket.E27, false),
    /** Fluorescent batten: a T8 tube on a magnetic ballast. */
    BATTEN(Bulb.Socket.T8, true),
    /** Floodlight: an HID lamp holder aimed where it faces, tilted down in steps. */
    FLOODLIGHT(Bulb.Socket.HID, true),
    /** Street light head: an HID lamp over the road, switched by its own photocell. */
    STREET_LIGHT(Bulb.Socket.HID, true),
    /** Maintained-battery emergency light: built-in LEDs that light from its battery when the supply fails. */
    EMERGENCY_LIGHT(null, false);

    /** The socket it takes, or null for one with built-in lamps. */
    public final @Nullable Bulb.Socket socket;
    /** Has a ballast a power-factor correction capacitor can be fitted to. */
    public final boolean ballast;

    Fixture(@Nullable Bulb.Socket socket, boolean ballast) {
        this.socket = socket;
        this.ballast = ballast;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The colour of the light a fitting gives, for its model. */
    public enum Glow implements StringRepresentable {
        WARM, COOL, SODIUM;

        public static Glow of(Bulb.Glow glow) {
            return switch (glow) {
                case WARM -> WARM;
                case COOL -> COOL;
                case SODIUM -> SODIUM;
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
