package io.github.grumpydrago.kilovolt.sim.lighting;

import java.util.Locale;

/**
 * A lamp (bulb, tube or HID lamp) that fits a light fitting's socket.
 *
 * @param fullLight light level (0–15) at rated voltage
 * @param lifeHours rated life in lit hours; one hour is 1000 ticks of being lit (an in-game hour)
 */
public enum Bulb {
    CARBON_FILAMENT(Socket.E27, LampTechnology.FILAMENT, 60, 10, 600, Glow.WARM),
    INCANDESCENT(Socket.E27, LampTechnology.FILAMENT, 60, 12, 1000, Glow.WARM),
    HALOGEN(Socket.E27, LampTechnology.HALOGEN, 42, 12, 2000, Glow.WARM),
    LED(Socket.E27, LampTechnology.LED, 8, 12, 15000, Glow.COOL),
    FLUORESCENT_TUBE(Socket.T8, LampTechnology.FLUORESCENT, 36, 14, 12000, Glow.COOL),
    LED_TUBE(Socket.T8, LampTechnology.LED, 18, 14, 30000, Glow.COOL),
    HALOGEN_FLOOD(Socket.HID, LampTechnology.HALOGEN, 500, 15, 2000, Glow.WARM),
    SODIUM(Socket.HID, LampTechnology.SODIUM, 150, 15, 24000, Glow.SODIUM),
    LED_MODULE(Socket.HID, LampTechnology.LED, 100, 15, 50000, Glow.COOL);

    /** What a fitting takes. */
    public enum Socket {
        /** Screw bulb: lamps, ceiling and wall lights. */
        E27,
        /** 1200 mm tube: battens. */
        T8,
        /** High-power lamp holder: floodlights and street lights. */
        HID
    }

    /** The colour of its light, for the fitting's look. */
    public enum Glow { WARM, COOL, SODIUM }

    public final Socket socket;
    public final LampTechnology technology;
    public final double ratedWatts;
    public final int fullLight;
    public final int lifeHours;
    public final Glow glow;

    Bulb(Socket socket, LampTechnology technology, double ratedWatts, int fullLight, int lifeHours, Glow glow) {
        this.socket = socket;
        this.technology = technology;
        this.ratedWatts = ratedWatts;
        this.fullLight = fullLight;
        this.lifeHours = lifeHours;
        this.glow = glow;
    }

    /** Ticks of being lit that make one hour of lamp life. */
    public static final double TICKS_PER_HOUR = 1000;

    /** Registry name of its item. */
    public String id() {
        return switch (this) {
            case CARBON_FILAMENT -> "carbon_filament_bulb";
            case INCANDESCENT -> "incandescent_bulb";
            case HALOGEN -> "halogen_bulb";
            case LED -> "led_bulb";
            case FLUORESCENT_TUBE -> "fluorescent_tube";
            case LED_TUBE -> "led_tube";
            case HALOGEN_FLOOD -> "halogen_flood_lamp";
            case SODIUM -> "sodium_lamp";
            case LED_MODULE -> "led_module";
        };
    }

    public String lowerName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
