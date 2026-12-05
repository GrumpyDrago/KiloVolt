package io.github.grumpydrago.kilovolt.sim;

import java.util.List;

/** The KiloVolt cable chart. See PLAN.md, "Cable chart". */
public final class Cables {
    public static final CableSpec LIGHT_LV =
            new CableSpec("light_lv", VoltageClass.LV, 16, Conductor.COPPER, 1.5);
    public static final CableSpec STANDARD_LV =
            new CableSpec("standard_lv", VoltageClass.LV, 32, Conductor.COPPER, 6);
    public static final CableSpec HEAVY_LV =
            new CableSpec("heavy_lv", VoltageClass.LV, 100, Conductor.COPPER, 25);
    public static final CableSpec MV =
            new CableSpec("mv", VoltageClass.MV, 200, Conductor.ALUMINIUM, 95);
    public static final CableSpec HV =
            new CableSpec("hv", VoltageClass.HV, 800, Conductor.ALUMINIUM, 400);
    public static final CableSpec BUSBAR =
            new CableSpec("busbar", VoltageClass.LV, 2000, Conductor.COPPER, 1000);

    public static final List<CableSpec> ALL = List.of(LIGHT_LV, STANDARD_LV, HEAVY_LV, MV, HV, BUSBAR);

    private Cables() {}
}
