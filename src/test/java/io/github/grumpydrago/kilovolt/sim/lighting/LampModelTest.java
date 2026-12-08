package io.github.grumpydrago.kilovolt.sim.lighting;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LampModelTest {
    @Test
    void filamentFollowsTheLampLaws() {
        LampTechnology f = LampTechnology.FILAMENT;
        assertEquals(1.0, f.power(1.0), 1e-9);
        assertEquals(Math.pow(0.9, 1.6), f.power(0.9), 1e-9);
        assertEquals(Math.pow(0.9, 3.4), f.flux(0.9), 1e-9);
        // 5 % over voltage: about half the life (1.05^13 ≈ 1.89 × the wear)
        assertEquals(1.886, f.wearRate(1.05), 0.01);
        assertTrue(f.wearRate(0.95) < 0.52);
    }

    @Test
    void lightLevelDimsOnLowVoltage() {
        assertEquals(12, LampTechnology.lightLevel(12, 1.0));
        // half the light looks about four levels dimmer
        assertEquals(8, LampTechnology.lightLevel(12, 0.5));
        assertEquals(0, LampTechnology.lightLevel(12, 0));
        int sagged = LampTechnology.lightLevel(12, LampTechnology.FILAMENT.flux(0.85));
        assertTrue(sagged < 12 && sagged > 6, "a 15 % sag visibly dims a filament lamp: " + sagged);
    }

    @Test
    void ledHoldsItsPowerAndDropsOut() {
        LampState s = new LampState();
        s.tick(LampTechnology.LED, 1.0, true, 0.5);
        assertTrue(s.lit());
        assertEquals(1.0, s.demand(), 1e-9);
        s.tick(LampTechnology.LED, 0.8, true, 0.5);
        assertTrue(s.lit(), "still lit at 80 %");
        assertEquals(1.0, s.flux(), 1e-9);
        s.tick(LampTechnology.LED, 0.7, true, 0.5);
        assertFalse(s.lit(), "the driver drops out below 75 %");
        s.tick(LampTechnology.LED, 0.78, true, 0.5);
        assertFalse(s.lit(), "and only comes back above 80 %");
    }

    @Test
    void fluorescentFlickersBeforeItStrikes() {
        LampState s = new LampState();
        int ticks = 0;
        boolean struck = false;
        while (ticks < 100 && !struck) {
            s.tick(LampTechnology.FLUORESCENT, 1.0, true, 0.99);
            struck = s.started();
            ticks++;
        }
        assertTrue(struck, "struck");
        assertTrue(ticks >= LampState.STARTER_TICKS, "after the starter's tries: " + ticks);
        assertTrue(s.lit());
    }

    @Test
    void sodiumWarmsUpAndMustCoolAfterADip() {
        LampState s = new LampState();
        s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        assertTrue(s.lit() && s.started());
        assertTrue(s.flux() < 0.1, "dim when just struck: " + s.flux());
        for (int i = 0; i < LampState.SODIUM_WARMUP_TICKS; i++) {
            s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        }
        assertEquals(1.0, s.flux(), 1e-6);
        // A dip below 80 % for a few ticks puts it out ...
        for (int i = 0; i < LampState.DROPOUT_TICKS; i++) {
            s.tick(LampTechnology.SODIUM, 0.7, true, 0.5);
        }
        assertFalse(s.lit(), "out after the dip");
        // ... and with the voltage back it stays dark until it has cooled.
        for (int i = 0; i < LampState.SODIUM_RESTRIKE_TICKS - 10; i++) {
            s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        }
        assertFalse(s.lit(), "still cooling");
        for (int i = 0; i < 20; i++) {
            s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        }
        assertTrue(s.lit(), "restruck once cool");
    }

    @Test
    void aOneTickFlickerRidesThrough() {
        LampState s = new LampState();
        s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        s.tick(LampTechnology.SODIUM, 0.5, true, 0.5);
        s.tick(LampTechnology.SODIUM, 1.0, true, 0.5);
        assertTrue(s.lit());
    }

    @Test
    void magneticBallastPowerFactor() {
        assertEquals(0.5, LampTechnology.FLUORESCENT.powerFactor, 1e-9);
        assertTrue(LampTechnology.FLUORESCENT.correctedPowerFactor > 0.9);
    }
}
