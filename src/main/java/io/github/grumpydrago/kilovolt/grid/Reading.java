package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import net.minecraft.nbt.CompoundTag;

/**
 * Electrical readout for one block, shared by the multimeter and Jade. Serialisable so Jade can
 * send it from the server to the client.
 */
public record Reading(Kind kind, boolean energised, double volts, double nominalVolts,
                      double amps, double ratedAmps, ThermalStage stage,
                      double demandWatts, double servedWatts, double outputWatts, double fePerTick,
                      int gridNodes, double gridDemandWatts, double gridGenerationWatts, double gridLossWatts,
                      double gridHz) {

    public enum Kind { CABLE, GENERATOR, HEATER, FE_OUTLET, FE_LOAD_BANK, CONNECTOR, JUNCTION, ROUTE_SLOT, DEVICE, LAMP }

    public static Reading feOnly(Kind kind, double fePerTick) {
        return new Reading(kind, false, 0, 0, 0, 0, ThermalStage.NORMAL, 0, 0, 0, fePerTick, 0, 0, 0, 0, 0);
    }

    public Reading withFePerTick(double fe) {
        return new Reading(kind, energised, volts, nominalVolts, amps, ratedAmps, stage, demandWatts, servedWatts,
                outputWatts, fe, gridNodes, gridDemandWatts, gridGenerationWatts, gridLossWatts, gridHz);
    }

    public boolean onGrid() {
        return kind != Kind.FE_LOAD_BANK;
    }

    public double loadFraction() {
        return ratedAmps > 0 ? amps / ratedAmps : 0;
    }

    public double voltsPerUnit() {
        return nominalVolts > 0 ? volts / nominalVolts : 0;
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
        return t;
    }

    public static Reading fromTag(CompoundTag t) {
        Kind[] kinds = Kind.values();
        ThermalStage[] stages = ThermalStage.values();
        return new Reading(kinds[Math.floorMod(t.getByte("kind"), kinds.length)], t.getBoolean("on"),
                t.getDouble("v"), t.getDouble("vn"), t.getDouble("a"), t.getDouble("ar"),
                stages[Math.floorMod(t.getByte("st"), stages.length)],
                t.getDouble("dw"), t.getDouble("sw"), t.getDouble("ow"), t.getDouble("fe"),
                t.getInt("gn"), t.getDouble("gd"), t.getDouble("gg"), t.getDouble("gl"), t.getDouble("hz"));
    }
}
