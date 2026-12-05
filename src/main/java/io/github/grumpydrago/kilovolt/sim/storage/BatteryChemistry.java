package io.github.grumpydrago.kilovolt.sim.storage;

/**
 * Battery chemistries. Figures are typical for each technology, scaled to one block (a 48 V module).
 *
 * @param id                 registry-style id
 * @param capacityWh         nominal energy of one module
 * @param chargeRateC        maximum charge power as a fraction of capacity per hour (C-rate)
 * @param dischargeRateC     maximum discharge C-rate
 * @param chargeEfficiency   fraction of the charging energy that is stored
 * @param dischargeEfficiency fraction of the stored energy that comes out
 * @param cycleLife          full equivalent cycles until health falls to {@link BatteryState#END_OF_LIFE}
 * @param deepDischargeWear  wear multiplier while below 50 % charge (lead-acid hates deep discharge)
 */
public enum BatteryChemistry {
    /** Cheap and heavy. ~81 % round trip, ~600 cycles, ages fast when run flat. */
    LEAD_ACID("lead_acid", 2_400, 0.15, 0.25, 0.88, 0.92, 600, 3.0),
    /** Nearly indestructible but inefficient: ~68 % round trip, ~8000 cycles. */
    NICKEL_IRON("nickel_iron", 2_400, 0.2, 0.25, 0.80, 0.85, 8_000, 1.0),
    /** Lithium iron phosphate: ~95 % round trip, high power, ~4000 cycles. */
    LITHIUM_IRON_PHOSPHATE("lithium_iron_phosphate", 5_000, 0.5, 1.0, 0.97, 0.98, 4_000, 1.2);

    private final String id;
    public final double capacityWh;
    public final double chargeRateC;
    public final double dischargeRateC;
    public final double chargeEfficiency;
    public final double dischargeEfficiency;
    public final double cycleLife;
    public final double deepDischargeWear;

    BatteryChemistry(String id, double capacityWh, double chargeRateC, double dischargeRateC,
                     double chargeEfficiency, double dischargeEfficiency, double cycleLife,
                     double deepDischargeWear) {
        this.id = id;
        this.capacityWh = capacityWh;
        this.chargeRateC = chargeRateC;
        this.dischargeRateC = dischargeRateC;
        this.chargeEfficiency = chargeEfficiency;
        this.dischargeEfficiency = dischargeEfficiency;
        this.cycleLife = cycleLife;
        this.deepDischargeWear = deepDischargeWear;
    }

    public String id() {
        return id;
    }

    public double roundTripEfficiency() {
        return chargeEfficiency * dischargeEfficiency;
    }
}
