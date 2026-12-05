package io.github.grumpydrago.kilovolt.sim;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CableSpecTest {
    private static final double EPS = 1e-6;

    @Test
    void copperResistanceMatchesHandCalculation() {
        // 1.68e-8 Ω·m / 1.5e-6 m² = 0.0112 Ω/m
        assertEquals(0.0112, Cables.LIGHT_LV.ohmsPerMetre(), EPS);
        assertEquals(0.0028, Cables.STANDARD_LV.ohmsPerMetre(), EPS);
    }

    @Test
    void singlePhaseVoltageDrop() {
        // 2 × 16 A × 0.0112 Ω/m × 20 m = 7.168 V
        assertEquals(7.168, Cables.LIGHT_LV.voltageDrop(16, 20, CircuitType.SINGLE_PHASE), EPS);
    }

    @Test
    void threePhaseDropUsesRootThree() {
        double single = Cables.HEAVY_LV.voltageDrop(100, 50, CircuitType.SINGLE_PHASE);
        double three = Cables.HEAVY_LV.voltageDrop(100, 50, CircuitType.THREE_PHASE);
        assertEquals(single * Math.sqrt(3) / 2, three, EPS);
    }

    @Test
    void maxRunAtFivePercentDrop() {
        // 0.05 × 230 V / (2 × 16 A × 0.0112 Ω/m) ≈ 32.09 m
        assertEquals(32.09, Cables.LIGHT_LV.maxRunMetres(230, 0.05, CircuitType.SINGLE_PHASE), 0.01);
        // Running exactly that far at rated current gives exactly a 5 % drop.
        double run = Cables.STANDARD_LV.maxRunMetres(230, 0.05, CircuitType.SINGLE_PHASE);
        assertEquals(11.5, Cables.STANDARD_LV.voltageDrop(32, run, CircuitType.SINGLE_PHASE), EPS);
    }

    @Test
    void ratedPowerMatchesChart() {
        assertEquals(3_680, Cables.LIGHT_LV.ratedWatts(230, CircuitType.SINGLE_PHASE), EPS);
        // 200 A at 33 kV three-phase ≈ 11.4 MW
        assertEquals(11.43e6, Cables.MV.ratedWatts(33_000, CircuitType.THREE_PHASE), 0.01e6);
    }

    @Test
    void lvSizesIncreaseInCapacityAndDecreaseInResistance() {
        CableSpec[] lv = {Cables.LIGHT_LV, Cables.STANDARD_LV, Cables.HEAVY_LV};
        for (int i = 1; i < lv.length; i++) {
            assertTrue(lv[i].ratedAmps() > lv[i - 1].ratedAmps());
            assertTrue(lv[i].ohmsPerMetre() < lv[i - 1].ohmsPerMetre());
        }
    }

    @Test
    void idsAreUniqueAndLowercase() {
        long distinct = Cables.ALL.stream().map(CableSpec::id).distinct().count();
        assertEquals(Cables.ALL.size(), distinct);
        Cables.ALL.forEach(c -> assertTrue(c.id().matches("[a-z0-9_]+"), c.id()));
    }

    @Test
    void equivalentSizeLabel() {
        assertEquals("6 mm² Cu", Cables.STANDARD_LV.equivalentSize());
        assertEquals("95 mm² Al", Cables.MV.equivalentSize());
        assertEquals("1.5 mm² Cu", Cables.LIGHT_LV.equivalentSize());
    }

    @Test
    void voltageClassLimits() {
        assertTrue(VoltageClass.LV.canCarry(400));
        assertFalse(VoltageClass.LV.canCarry(11_000));
        assertTrue(VoltageClass.MV.canCarry(33_000));
        assertTrue(VoltageClass.HV.canCarry(132_000));
    }

    @Test
    void rejectsNonPositiveRatings() {
        assertThrows(IllegalArgumentException.class,
                () -> new CableSpec("bad", VoltageClass.LV, 0, Conductor.COPPER, 1));
    }
}
