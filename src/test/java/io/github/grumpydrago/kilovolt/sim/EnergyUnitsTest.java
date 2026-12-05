package io.github.grumpydrago.kilovolt.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EnergyUnitsTest {
    @Test
    void defaultRatioIsTwentyWattsPerFePerTick() {
        assertEquals(1.0, EnergyUnits.wattsToFePerTick(20, 1.0), 1e-9);
        // A 1 MW plant at the default ratio
        assertEquals(50_000, EnergyUnits.wattsToFePerTick(1e6, 1.0), 1e-9);
    }

    @Test
    void ratioScalesOutput() {
        assertEquals(0.1, EnergyUnits.wattsToFePerTick(20, 0.1), 1e-9);
    }

    @Test
    void roundTrip() {
        double watts = 12_345.6;
        double fe = EnergyUnits.wattsToFePerTick(watts, 0.37);
        assertEquals(watts, EnergyUnits.fePerTickToWatts(fe, 0.37), 1e-6);
    }
}
