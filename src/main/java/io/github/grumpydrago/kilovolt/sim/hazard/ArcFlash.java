package io.github.grumpydrago.kilovolt.sim.hazard;

import io.github.grumpydrago.kilovolt.sim.VoltageClass;

/**
 * Arc flash: an arcing fault releases its power as heat and light for as long as it takes protection to clear
 * it. Incident energy falls off with the square of distance (a point source radiating into a sphere).
 * Energies are in cal/cm², the unit PPE is rated in: 1.2 cal/cm² is the onset of a second-degree burn.
 */
public final class ArcFlash {
    public static final double JOULES_PER_CAL = 4.184;
    /** Onset of a curable (second-degree) burn on bare skin. */
    public static final double BURN_THRESHOLD = 1.2;
    /** Health points per cal/cm² above what the PPE stops. */
    public static final double DAMAGE_PER_CAL = 6;
    /** Rotating machines feed several times their rating into a fault; part of it ends up in the arc. */
    public static final double ARC_POWER_PER_CAPACITY = 2.0;
    /** Closest a body can be (standing at the gear). */
    public static final double MIN_DISTANCE = 0.3;

    private ArcFlash() {}

    /** Arc power on an island that could give {@code capacityWatts}, capped by the class's fault level. */
    public static double arcWatts(VoltageClass voltageClass, double capacityWatts) {
        double cap = switch (voltageClass) {
            case LV -> 4e6;     // ~20 kA at 400 V, arc ~ half of it
            case MV -> 80e6;    // ~25 kA at 11 kV
            case HV -> 1e9;
        };
        return Math.min(cap, Math.max(0, capacityWatts) * ARC_POWER_PER_CAPACITY);
    }

    /** How long the upstream protection takes to clear an arcing fault. */
    public static double clearingSeconds(VoltageClass voltageClass) {
        return switch (voltageClass) {
            case LV -> 0.1;  // MCB / fuse, instantaneous region
            case MV -> 0.5;  // overcurrent relay + breaker
            case HV -> 0.15; // distance protection
        };
    }

    /** Incident energy in cal/cm² at {@code metres} from an arc of {@code watts} lasting {@code seconds}. */
    public static double incidentEnergy(double watts, double seconds, double metres) {
        double d = Math.max(MIN_DISTANCE, metres) * 100; // cm
        double joulesPerCm2 = Math.max(0, watts) * Math.max(0, seconds) / (4 * Math.PI * d * d);
        return joulesPerCm2 / JOULES_PER_CAL;
    }

    /**
     * @param calPerCm2   incident energy
     * @param ppeRating   arc rating of what is worn (cal/cm²)
     * @return damage in health points before the realism preset's scale
     */
    public static double damage(double calPerCm2, double ppeRating) {
        double through = calPerCm2 - Math.max(0, ppeRating);
        if (through < BURN_THRESHOLD) {
            return 0;
        }
        return through * DAMAGE_PER_CAL;
    }

    /** PPE category needed (NFPA 70E style): 0 below 1.2, 1 to 4, 2 to 8, 3 to 25, 4 to 40, 5 beyond (no PPE is enough). */
    public static int ppeCategory(double calPerCm2) {
        if (calPerCm2 < BURN_THRESHOLD) {
            return 0;
        }
        if (calPerCm2 <= 4) {
            return 1;
        }
        if (calPerCm2 <= 8) {
            return 2;
        }
        if (calPerCm2 <= 25) {
            return 3;
        }
        return calPerCm2 <= 40 ? 4 : 5;
    }
}
