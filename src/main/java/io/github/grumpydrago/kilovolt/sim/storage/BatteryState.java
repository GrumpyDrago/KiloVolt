package io.github.grumpydrago.kilovolt.sim.storage;

/**
 * Charge and health of one battery. Powers are at the battery terminals; efficiency losses happen inside.
 * Not thread-safe (server thread only).
 *
 * <ul>
 *   <li>Charging tapers linearly above 90 % (constant-voltage phase); discharging tapers below 5 %.</li>
 *   <li>Ageing: every full equivalent discharge cycle costs {@code 0.2 / cycleLife} of health (so 80 % at
 *       the rated cycle life), times {@link BatteryChemistry#deepDischargeWear} while below 50 % charge.
 *       Capacity is the nominal capacity times health; health never drops below {@link #MIN_HEALTH}.</li>
 * </ul>
 */
public final class BatteryState {
    public static final double END_OF_LIFE = 0.8;
    public static final double MIN_HEALTH = 0.3;
    private static final double CHARGE_TAPER_FROM = 0.9;
    private static final double DISCHARGE_TAPER_BELOW = 0.05;

    private final BatteryChemistry chemistry;
    private final double nominalWh;
    private double energyWh;
    private double health = 1.0;

    public BatteryState(BatteryChemistry chemistry) {
        this(chemistry, chemistry.capacityWh);
    }

    /** A battery of a chemistry with a non-standard size (e.g. inside a UPS). */
    public BatteryState(BatteryChemistry chemistry, double nominalWh) {
        this.chemistry = chemistry;
        this.nominalWh = nominalWh;
    }

    public BatteryChemistry chemistry() {
        return chemistry;
    }

    public double nominalWh() {
        return nominalWh;
    }

    /** Usable capacity now (nominal × health). */
    public double capacityWh() {
        return nominalWh * health;
    }

    public double energyWh() {
        return energyWh;
    }

    public double health() {
        return health;
    }

    /** State of charge, 0..1. */
    public double soc() {
        double cap = capacityWh();
        return cap > 0 ? energyWh / cap : 0;
    }

    public void set(double energyWh, double health) {
        this.health = clamp(health, MIN_HEALTH, 1.0);
        this.energyWh = clamp(energyWh, 0, capacityWh());
    }

    /** Most power the battery accepts right now, watts. */
    public double maxChargeWatts() {
        double soc = soc();
        if (soc >= 1) {
            return 0;
        }
        double max = chemistry.chargeRateC * capacityWh();
        return soc <= CHARGE_TAPER_FROM ? max : max * (1 - soc) / (1 - CHARGE_TAPER_FROM);
    }

    /** Most power the battery can deliver right now, watts. */
    public double maxDischargeWatts() {
        if (energyWh <= 0) {
            return 0;
        }
        double max = chemistry.dischargeRateC * capacityWh();
        double soc = soc();
        return soc >= DISCHARGE_TAPER_BELOW ? max : max * Math.max(0.05, soc / DISCHARGE_TAPER_BELOW);
    }

    /**
     * Charges with {@code watts} for {@code seconds}.
     *
     * @return the power actually accepted (limited by {@link #maxChargeWatts} and the space left)
     */
    public double charge(double watts, double seconds) {
        if (!(watts > 0) || seconds <= 0) {
            return 0;
        }
        double accepted = Math.min(watts, maxChargeWatts());
        double stored = accepted * chemistry.chargeEfficiency * seconds / 3600;
        double space = capacityWh() - energyWh;
        if (stored > space) {
            stored = space;
            accepted = stored * 3600 / seconds / chemistry.chargeEfficiency;
        }
        energyWh += stored;
        return accepted;
    }

    /**
     * Discharges {@code watts} for {@code seconds}, ageing the battery.
     *
     * @return the power actually delivered
     */
    public double discharge(double watts, double seconds) {
        if (!(watts > 0) || seconds <= 0) {
            return 0;
        }
        double delivered = Math.min(watts, maxDischargeWatts());
        double drawn = delivered / chemistry.dischargeEfficiency * seconds / 3600;
        if (drawn > energyWh) {
            drawn = energyWh;
            delivered = drawn * chemistry.dischargeEfficiency * 3600 / seconds;
        }
        double stress = soc() < 0.5 ? chemistry.deepDischargeWear : 1.0;
        energyWh -= drawn;
        wear(drawn / nominalWh * stress);
        return delivered;
    }

    /** @param cycles full equivalent cycles of wear */
    private void wear(double cycles) {
        double before = capacityWh();
        health = Math.max(MIN_HEALTH, health - cycles * (1 - END_OF_LIFE) / chemistry.cycleLife);
        if (energyWh > capacityWh() && before > 0) {
            energyWh = capacityWh();
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
    }
}
