package io.github.grumpydrago.kilovolt.sim.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BatteryStateTest {
    private static final BatteryChemistry LFP = BatteryChemistry.LITHIUM_IRON_PHOSPHATE;

    @Test
    void chargingStoresEnergyMinusLosses() {
        BatteryState b = new BatteryState(LFP);
        double accepted = b.charge(1000, 3600); // 1 kW for an hour, well under 0.5 C (2.5 kW)
        assertEquals(1000, accepted, 1e-9);
        assertEquals(970, b.energyWh(), 1e-9);
    }

    @Test
    void chargeRateIsLimitedAndTapersWhenNearlyFull() {
        BatteryState b = new BatteryState(BatteryChemistry.LEAD_ACID); // 2.4 kWh, 0.15 C = 360 W
        assertEquals(360, b.maxChargeWatts(), 1e-9);
        assertEquals(360, b.charge(5000, 1), 1e-9);
        b.set(0.95 * 2400, 1);
        assertEquals(180, b.maxChargeWatts(), 1e-6); // halfway through the 90..100 % taper
        b.set(2400, 1);
        assertEquals(0, b.maxChargeWatts());
        assertEquals(0, b.charge(100, 1));
    }

    @Test
    void cannotOverfill() {
        BatteryState b = new BatteryState(LFP);
        b.set(4999, 1);
        double accepted = b.charge(2000, 3600);
        assertEquals(5000, b.energyWh(), 1e-9);
        assertEquals(1 / 0.97, accepted, 1e-6); // just enough to store the last Wh
    }

    @Test
    void dischargeDeliversUntilEmpty() {
        BatteryState b = new BatteryState(LFP);
        b.set(98, 1); // 98 Wh stored → 96.04 Wh out at 98 %
        double delivered = b.discharge(200, 3600);
        assertEquals(0, b.energyWh(), 1e-9);
        assertEquals(98 * 0.98, delivered, 1e-6);
        assertEquals(0, b.maxDischargeWatts());
        assertEquals(0, b.discharge(10, 1));
    }

    @Test
    void roundTripEfficiencyMatchesChemistry() {
        for (BatteryChemistry c : BatteryChemistry.values()) {
            BatteryState b = new BatteryState(c);
            double in = 0;
            double out = 0;
            for (int i = 0; i < 100_000 && b.soc() < 0.5; i++) {
                in += b.charge(100, 10) * 10;
            }
            for (int i = 0; i < 100_000 && b.energyWh() > 0; i++) {
                out += b.discharge(100, 10) * 10;
            }
            assertEquals(c.roundTripEfficiency(), out / in, 0.01, c.id());
        }
    }

    @Test
    void healthFallsToEightyPercentAtRatedCycleLife() {
        BatteryState b = new BatteryState(BatteryChemistry.NICKEL_IRON); // no deep-discharge penalty
        for (int cycle = 0; cycle < 8_000; cycle++) {
            b.set(b.capacityWh(), b.health());
            b.discharge(b.maxDischargeWatts(), 1e9); // drain fully
        }
        assertEquals(BatteryState.END_OF_LIFE, b.health(), 0.02);
    }

    @Test
    void leadAcidAgesFasterWhenRunFlat() {
        BatteryState shallow = new BatteryState(BatteryChemistry.LEAD_ACID);
        BatteryState deep = new BatteryState(BatteryChemistry.LEAD_ACID);
        for (int i = 0; i < 100; i++) { // same energy throughput: 100 × 40 % of capacity
            shallow.set(2400, shallow.health());
            shallow.discharge(600, 0.4 * 2400 * 0.92 / 600 * 3600); // 100 % → 60 %
            deep.set(0.4 * 2400, deep.health());
            deep.discharge(600, 0.4 * 2400 * 0.92 / 600 * 3600); // 40 % → 0 %
        }
        assertTrue(deep.health() < shallow.health(), "deep " + deep.health() + " vs shallow " + shallow.health());
        double shallowLoss = 1 - shallow.health();
        double deepLoss = 1 - deep.health();
        assertEquals(3.0, deepLoss / shallowLoss, 0.3);
    }

    @Test
    void setClampsValues() {
        BatteryState b = new BatteryState(LFP);
        b.set(1e9, 2);
        assertEquals(1, b.health());
        assertEquals(5000, b.energyWh());
        b.set(-5, 0);
        assertEquals(BatteryState.MIN_HEALTH, b.health());
        assertEquals(0, b.energyWh());
    }
}
