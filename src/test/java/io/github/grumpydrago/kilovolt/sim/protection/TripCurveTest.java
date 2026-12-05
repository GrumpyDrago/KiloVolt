package io.github.grumpydrago.kilovolt.sim.protection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TripCurveTest {
    @Test
    void mcbNeverTripsAtRatedOrConventionalNonTrippingCurrent() {
        for (TripCurve c : new TripCurve[] {TripCurve.B, TripCurve.C, TripCurve.D}) {
            assertTrue(Double.isInfinite(c.tripSeconds(1.0)));
            assertTrue(Double.isInfinite(c.tripSeconds(1.13)), "IEC 60898: 1.13 × In must not trip");
        }
    }

    @Test
    void mcbThermalTimesInsideIecBands() {
        // 2.55 × In must trip within 1..60 s (In ≤ 32 A)
        double t = TripCurve.C.tripSeconds(2.55);
        assertTrue(t > 1 && t < 60, "2.55 × In: " + t);
        // 1.45 × In must trip within an hour
        assertTrue(TripCurve.B.tripSeconds(1.45) < 3600);
    }

    @Test
    void magneticThresholdsMatchCurveTypes() {
        assertEquals(0, TripCurve.B.tripSeconds(4.0));
        assertTrue(TripCurve.B.tripSeconds(3.9) > 0);
        assertEquals(0, TripCurve.C.tripSeconds(7.5));
        assertTrue(TripCurve.C.tripSeconds(5.0) > 0, "type C must not trip instantly at 5 × In");
        assertEquals(0, TripCurve.D.tripSeconds(15));
        assertTrue(TripCurve.D.tripSeconds(10) > 0);
    }

    @Test
    void fuseCurveIsInverseAndHasNoMagneticElement() {
        assertTrue(Double.isInfinite(TripCurve.GG.tripSeconds(1.25)));
        assertEquals(100, TripCurve.GG.tripSeconds(2.0), 5);
        assertEquals(0.5, TripCurve.GG.tripSeconds(5.0), 0.05);
        assertTrue(TripCurve.GG.tripSeconds(50) > 0);
    }

    @Test
    void stateIntegratesToTripAtTheCurveTime() {
        ProtectionState s = new ProtectionState();
        double expected = TripCurve.B.tripSeconds(2.0); // 13.3 s
        double dt = 0.05;
        double time = 0;
        while (!s.update(TripCurve.B, 32, 16, dt)) {
            time += dt;
            assertTrue(time < 100, "never tripped");
        }
        assertEquals(expected, time, 0.1);
    }

    @Test
    void stateTripsInstantlyOnShortCircuit() {
        ProtectionState s = new ProtectionState();
        assertTrue(s.update(TripCurve.B, 100, 16, 0.05));
        assertEquals(1, s.progress());
    }

    @Test
    void stateCoolsWhenOverloadEnds() {
        ProtectionState s = new ProtectionState();
        for (int i = 0; i < 100; i++) {
            assertFalse(s.update(TripCurve.B, 32, 16, 0.05)); // 5 s of a 13 s overload
        }
        double warm = s.progress();
        assertTrue(warm > 0.3);
        for (int i = 0; i < 1200; i++) {
            s.update(TripCurve.B, 10, 16, 0.05); // 60 s at normal load
        }
        assertEquals(warm / Math.E, s.progress(), 0.01);
    }

    @Test
    void labelsRoundTrip() {
        for (TripCurve c : TripCurve.values()) {
            assertEquals(c, TripCurve.byLabel(c.label()));
        }
    }
}
