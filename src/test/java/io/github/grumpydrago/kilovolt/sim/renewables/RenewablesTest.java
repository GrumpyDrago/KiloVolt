package io.github.grumpydrago.kilovolt.sim.renewables;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RenewablesTest {

    @Test
    void solarPeaksAtNoonAndIsDarkAtNight() {
        assertEquals(1.0, Solar.irradiance(6000, 0, 0), 1e-9);
        assertEquals(0.0, Solar.irradiance(18000, 0, 0));
        assertEquals(0.0, Solar.irradiance(12500, 0, 0));
        double morning = Solar.irradiance(1500, 0, 0);
        assertTrue(morning > 0.2 && morning < 0.7, "morning " + morning);
        assertEquals(Solar.irradiance(4000, 0, 0), Solar.irradiance(8000, 0, 0), 1e-9, "symmetric about noon");
        assertEquals(Solar.irradiance(6000, 0, 0), Solar.irradiance(6000 + 24000 * 7, 0, 0), 1e-9, "every day");
    }

    @Test
    void cloudsCutSolar() {
        assertEquals(0.3, Solar.irradiance(6000, 1, 0), 1e-9);
        assertEquals(0.15, Solar.irradiance(6000, 1, 1), 1e-9);
        assertEquals(10 * 250 * 0.3, Solar.arrayWatts(10, 0.3), 1e-9);
    }

    @Test
    void windPowerCurve() {
        assertEquals(0, Wind.power(2.9, 1500));
        assertEquals(0, Wind.power(3.0, 1500), 1e-9);
        assertEquals(1500, Wind.power(11, 1500));
        assertEquals(1500, Wind.power(20, 1500));
        assertEquals(0, Wind.power(25, 1500), "cut-out in a storm");
        assertEquals(0, Wind.power(Double.NaN, 1500));
        double mid = Wind.power(7, 1500);
        assertTrue(mid > 300 && mid < 500, "cubic between cut-in and rated: " + mid);
    }

    @Test
    void windRisesWithHeightAndWeather() {
        double base = Wind.baseSpeed(0, 0);
        assertEquals(base, Wind.atHeight(base, Wind.REFERENCE_HEIGHT), 1e-9);
        assertTrue(Wind.atHeight(base, 80) > base * 1.3);
        assertTrue(Wind.atHeight(base, 0) < base);
        assertTrue(Wind.baseSpeed(1, 1) > Wind.baseSpeed(1, 0));
        assertTrue(Wind.baseSpeed(1, 0) > base);
        for (long t = 0; t < 100_000; t += 37) {
            double g = Wind.gust(t, 0x1234_5678L);
            assertTrue(g >= 0.69 && g <= 1.31, "gust " + g);
        }
        assertEquals(1.0, Wind.shelter(0));
        assertEquals(0.1, Wind.shelter(100));
    }

    @Test
    void hydroIsRhoGQHEta() {
        assertEquals(0, Hydro.power(0));
        assertEquals(1000 * 9.81 * 0.02 * 10 * 0.8, Hydro.power(10), 1e-9);
        assertEquals(Hydro.power(Hydro.MAX_HEAD), Hydro.power(100), "head is capped");
    }

    @Test
    void fuelBurnerUsesHeatAtEfficiency() {
        FuelBurner b = new FuelBurner(5000);
        b.addFuel(1600); // coal: 24 MJ of heat, ~1 kg
        assertEquals(24_000_000, b.heatJoules(), 1e-9);
        // Full load: 5000 / 0.3 + 5 % idle
        double rate = 5000 / 0.3 + 0.05 * 5000 / 0.3;
        assertEquals(rate, b.heatRate(5000), 1e-9);
        assertEquals(24_000_000 / rate, b.secondsLeft(5000), 1e-9);
        assertEquals(0, b.burn(5000, 10), 1e-9);
        assertEquals(24_000_000 - rate * 10, b.heatJoules(), 1e-6);
        // Overrun: owes the remainder.
        double owed = b.burn(5000, 10_000);
        assertEquals(rate * 10_000 - (24_000_000 - rate * 10), owed, 1e-6);
        assertFalse(b.hasHeat());
        // Idle burn is small but not zero.
        assertTrue(b.heatRate(0) > 0 && b.heatRate(0) < b.heatRate(5000) / 10);
    }
}
