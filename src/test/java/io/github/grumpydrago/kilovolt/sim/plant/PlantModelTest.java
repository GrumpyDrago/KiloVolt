package io.github.grumpydrago.kilovolt.sim.plant;

import static org.junit.jupiter.api.Assertions.*;

import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;
import org.junit.jupiter.api.Test;

class PlantModelTest {
    private static final double DT = 0.05;

    /** Runs the boiler with firing as asked (unlimited fuel) for {@code seconds}. */
    private static void run(Boiler b, double electric, double seconds) {
        for (double t = 0; t < seconds; t += DT) {
            double out = Math.min(electric, b.availableWatts());
            b.step(DT, b.firingWatts(out) * DT, out);
        }
    }

    @Test
    void boilerWarmsUpThenHoldsPressureUnderLoad() {
        Boiler b = new Boiler(1e6, 0.35, 60);
        assertEquals(0, b.availableWatts(), "cold: nothing");
        run(b, 0, 10);
        assertTrue(b.pressure() > 0.1 && b.pressure() < 0.3, "warming: " + b.pressure());
        run(b, 0, 120);
        assertTrue(b.pressure() > 0.97, "warm: " + b.pressure());
        run(b, 1e6, 120);
        assertTrue(b.pressure() > 0.95, "holds at full load: " + b.pressure());
        assertTrue(b.availableWatts() > 0.95e6);
    }

    @Test
    void boilerSagsWithoutFuel() {
        Boiler b = new Boiler(1e6, 0.35, 60);
        b.setPressure(1);
        double t = 0;
        while (b.availableWatts() > 0 && t < 600) {
            double out = Math.min(5e5, b.availableWatts());
            b.step(DT, 0, out);
            t += DT;
        }
        // Stored heat ≈ C × 0.9 ≈ 123 MJ, drawn at ≈ 1.43 MW until the pressure falls below half, then less
        assertTrue(t > 80 && t < 150, "rode through on stored steam for " + t + " s");
        assertEquals(0, b.availableWatts());
    }

    @Test
    void boilerFiringFollowsLoad() {
        Boiler b = new Boiler(1e6, 0.35, 60);
        b.setPressure(1);
        double full = b.firingWatts(1e6);
        assertEquals(1e6 / 0.35 * 1.02, full, 1.0, "load plus standing loss at full pressure");
        assertTrue(b.firingWatts(0) < full / 10, "idle firing is small");
        assertEquals(1e6 / 0.35 / 2.6e6, b.waterKg(1e6, 1), 1e-9, "≈ 1.1 kg/s of steam at full load");
    }

    @Test
    void reservoirRoundTrip() {
        Reservoir r = new Reservoir(1000, 30);
        assertEquals(0, r.energyJoules());
        double used = 0;
        for (int i = 0; i < 100_000 && r.fill() < 1; i++) {
            used += r.pump(200_000, 1);
        }
        assertEquals(1, r.fill(), 1e-9);
        double stored = r.energyJoules();
        // 1000 m³ × 1000 kg × 9.81 × 30 m = 294 MJ potential; 90 % each way
        assertEquals(1000 * 1000 * 9.81 * 30 * 0.9, stored, 1.0);
        assertEquals(1000 * 1000 * 9.81 * 30 / 0.9, used, 1e3, "pumping energy");
        double got = 0;
        while (r.fill() > 0) {
            got += r.generate(200_000, 1);
        }
        assertEquals(0.81, got / used, 1e-3, "round trip");
        assertEquals(0, r.generate(1000, 1), "empty");
    }

    @Test
    void reservoirResizeKeepsWater() {
        Reservoir r = new Reservoir(1000, 30);
        r.setFill(0.5);
        r.resize(2000, 30);
        assertEquals(0.25, r.fill(), 1e-9);
        r.resize(100, 30);
        assertEquals(1, r.fill(), 1e-9, "the rest spilled");
        assertEquals(Hydro.power(30, 1, 0.9), r.turbineWatts(1), 1e-9);
    }
}
