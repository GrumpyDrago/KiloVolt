package io.github.grumpydrago.kilovolt.sim.hazard;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import org.junit.jupiter.api.Test;

class HazardModelTest {
    @Test
    void lowVoltageShockHurtsAndAnRcdMakesItHarmless() {
        double plain = ShockModel.damage(230, false, ShockModel.CONTACT_SECONDS);
        assertEquals(30 * 0.23 * 0.5 + 4, plain, 1e-9, "230 V, 230 mA for half a second: burns and fibrillation");
        double rcd = ShockModel.damage(230, false, ShockModel.RCD_SECONDS);
        assertTrue(rcd < 0.5, "an RCD cuts it to a jolt: " + rcd);
        assertTrue(ShockModel.damage(230, true, ShockModel.CONTACT_SECONDS) > plain, "wet is worse");
        assertEquals(0, ShockModel.damage(9, false, 10), "below the let-go threshold");
    }

    @Test
    void mediumVoltageIsLethal() {
        assertTrue(ShockModel.damage(11_000, false, ShockModel.CONTACT_SECONDS) > 100);
        assertTrue(ShockModel.glovesProtect(17_000, 11_000));
        assertFalse(ShockModel.glovesProtect(1_000, 11_000));
        assertFalse(ShockModel.glovesProtect(0, 230), "no gloves");
    }

    @Test
    void incidentEnergyFallsWithDistanceSquared() {
        double near = ArcFlash.incidentEnergy(1e6, 0.5, 0.5);
        double far = ArcFlash.incidentEnergy(1e6, 0.5, 1.0);
        assertEquals(4, near / far, 1e-9);
        // 0.5 MJ into a sphere of 50 cm radius: 15.9 J/cm² = 3.8 cal/cm²
        assertEquals(5e5 / (4 * Math.PI * 2500) / 4.184, near, 1e-9);
        assertEquals(ArcFlash.incidentEnergy(1e6, 0.5, 0.3), ArcFlash.incidentEnergy(1e6, 0.5, 0.01), 1e-12,
                "no closer than standing at the gear");
    }

    @Test
    void ppeStopsWhatItIsRatedFor() {
        assertEquals(0, ArcFlash.damage(1.0, 0), "below the burn threshold");
        assertEquals(10 * 6, ArcFlash.damage(10, 0), 1e-9);
        assertEquals(0, ArcFlash.damage(8.5, 8), "category 2 suit");
        assertEquals((40 - 8) * 6, ArcFlash.damage(40, 8), 1e-9);
        assertEquals(2, ArcFlash.ppeCategory(6));
        assertEquals(5, ArcFlash.ppeCategory(60));
    }

    @Test
    void arcPowerFollowsCapacityUpToTheFaultLevel() {
        assertEquals(2e6, ArcFlash.arcWatts(VoltageClass.MV, 1e6));
        assertEquals(4e6, ArcFlash.arcWatts(VoltageClass.LV, 1e9), "LV fault level");
        assertTrue(ArcFlash.clearingSeconds(VoltageClass.MV) > ArcFlash.clearingSeconds(VoltageClass.LV));
    }
}
