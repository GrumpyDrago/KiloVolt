package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import net.minecraft.nbt.CompoundTag;

/**
 * Electrical readout for one block, shared by the multimeter and Jade. Serialisable so Jade can
 * send it from the server to the client.
 *
 * @param vars        reactive power the block's load takes (+ lagging, − a capacitor supplying it) or its
 *                    generator gives
 * @param phase       the phase of its load: -1 none, 0..2 L1..L3, 3 three-phase
 * @param phaseAmps   L1, L2, L3 current in the busiest conductor at the block (empty when phases aren't modelled)
 * @param neutralAmps neutral current in that conductor
 * @param gridVars    reactive power the island's generators supply
 * @param gridReactiveLimited the island's generators are out of reactive capability (voltage sagging)
 */
public record Reading(Kind kind, boolean energised, double volts, double nominalVolts,
                      double amps, double ratedAmps, ThermalStage stage,
                      double demandWatts, double servedWatts, double outputWatts, double fePerTick,
                      int gridNodes, double gridDemandWatts, double gridGenerationWatts, double gridLossWatts,
                      double gridHz, double vars, int phase, double[] phaseAmps, double neutralAmps,
                      double gridVars, boolean gridReactiveLimited) {

    public enum Kind { CABLE, GENERATOR, HEATER, FE_OUTLET, FE_LOAD_BANK, CONNECTOR, JUNCTION, ROUTE_SLOT, DEVICE, LAMP,
        CAPACITOR }

    private static final double[] NO_PHASES = new double[0];

    public Reading(Kind kind, boolean energised, double volts, double nominalVolts, double amps, double ratedAmps,
                   ThermalStage stage, double demandWatts, double servedWatts, double outputWatts, double fePerTick,
                   int gridNodes, double gridDemandWatts, double gridGenerationWatts, double gridLossWatts,
                   double gridHz) {
        this(kind, energised, volts, nominalVolts, amps, ratedAmps, stage, demandWatts, servedWatts, outputWatts,
                fePerTick, gridNodes, gridDemandWatts, gridGenerationWatts, gridLossWatts, gridHz, 0, -1, NO_PHASES,
                0, 0, false);
    }

    public static Reading feOnly(Kind kind, double fePerTick) {
        return new Reading(kind, false, 0, 0, 0, 0, ThermalStage.NORMAL, 0, 0, 0, fePerTick, 0, 0, 0, 0, 0);
    }

    public Reading withFePerTick(double fe) {
        return new Reading(kind, energised, volts, nominalVolts, amps, ratedAmps, stage, demandWatts, servedWatts,
                outputWatts, fe, gridNodes, gridDemandWatts, gridGenerationWatts, gridLossWatts, gridHz, vars, phase,
                phaseAmps, neutralAmps, gridVars, gridReactiveLimited);
    }

    public boolean onGrid() {
        return kind != Kind.FE_LOAD_BANK;
    }

    public double loadFraction() {
        return ratedAmps > 0 ? Math.max(amps, neutralAmps) / ratedAmps : 0;
    }

    public double voltsPerUnit() {
        return nominalVolts > 0 ? volts / nominalVolts : 0;
    }

    /** Power factor of {@code watts} with {@code vars}: 1 when there is no power. */
    public static double powerFactor(double watts, double vars) {
        double s = Math.hypot(watts, vars);
        return s < 1e-9 ? 1 : Math.abs(watts) / s;
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putByte("kind", (byte) kind.ordinal());
        t.putBoolean("on", energised);
        t.putDouble("v", volts);
        t.putDouble("vn", nominalVolts);
        t.putDouble("a", amps);
        t.putDouble("ar", ratedAmps);
        t.putByte("st", (byte) stage.ordinal());
        t.putDouble("dw", demandWatts);
        t.putDouble("sw", servedWatts);
        t.putDouble("ow", outputWatts);
        t.putDouble("fe", fePerTick);
        t.putInt("gn", gridNodes);
        t.putDouble("gd", gridDemandWatts);
        t.putDouble("gg", gridGenerationWatts);
        t.putDouble("gl", gridLossWatts);
        t.putDouble("hz", gridHz);
        t.putDouble("q", vars);
        t.putByte("ph", (byte) phase);
        if (phaseAmps.length == 3) {
            t.putLongArray("pa", new long[] {Double.doubleToLongBits(phaseAmps[0]),
                    Double.doubleToLongBits(phaseAmps[1]), Double.doubleToLongBits(phaseAmps[2])});
        }
        t.putDouble("na", neutralAmps);
        t.putDouble("gq", gridVars);
        t.putBoolean("gql", gridReactiveLimited);
        return t;
    }

    public static Reading fromTag(CompoundTag t) {
        Kind[] kinds = Kind.values();
        ThermalStage[] stages = ThermalStage.values();
        double[] pa = NO_PHASES;
        long[] bits = t.getLongArray("pa");
        if (bits.length == 3) {
            pa = new double[] {Double.longBitsToDouble(bits[0]), Double.longBitsToDouble(bits[1]),
                    Double.longBitsToDouble(bits[2])};
        }
        return new Reading(kinds[Math.floorMod(t.getByte("kind"), kinds.length)], t.getBoolean("on"),
                t.getDouble("v"), t.getDouble("vn"), t.getDouble("a"), t.getDouble("ar"),
                stages[Math.floorMod(t.getByte("st"), stages.length)],
                t.getDouble("dw"), t.getDouble("sw"), t.getDouble("ow"), t.getDouble("fe"),
                t.getInt("gn"), t.getDouble("gd"), t.getDouble("gg"), t.getDouble("gl"), t.getDouble("hz"),
                t.getDouble("q"), t.contains("ph") ? t.getByte("ph") : -1, pa, t.getDouble("na"), t.getDouble("gq"),
                t.getBoolean("gql"));
    }
}
