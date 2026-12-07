package io.github.grumpydrago.kilovolt.sim;

import java.util.List;
import java.util.Optional;

/** The KiloVolt cable chart. See PLAN.md, "Cable chart". */
public final class Cables {
    public static final CableSpec LIGHT_LV =
            new CableSpec("light_lv", VoltageClass.LV, 16, Conductor.COPPER, 1.5);
    public static final CableSpec STANDARD_LV =
            new CableSpec("standard_lv", VoltageClass.LV, 32, Conductor.COPPER, 6);
    /** Twin (two-core) versions: one phase and the neutral, for single-phase circuits; half the copper. */
    public static final CableSpec LIGHT_LV_TWIN =
            new CableSpec("light_lv_twin", VoltageClass.LV, 16, Conductor.COPPER, 1.5, 2);
    public static final CableSpec STANDARD_LV_TWIN =
            new CableSpec("standard_lv_twin", VoltageClass.LV, 32, Conductor.COPPER, 6, 2);
    public static final CableSpec HEAVY_LV =
            new CableSpec("heavy_lv", VoltageClass.LV, 100, Conductor.COPPER, 25);
    /** LV aerial bundled cable for overhead runs between poles. */
    public static final CableSpec LV_OVERHEAD =
            new CableSpec("lv_overhead", VoltageClass.LV, 140, Conductor.ALUMINIUM, 50);
    public static final CableSpec MV =
            new CableSpec("mv", VoltageClass.MV, 200, Conductor.ALUMINIUM, 95);
    public static final CableSpec HV =
            new CableSpec("hv", VoltageClass.HV, 800, Conductor.ALUMINIUM, 400);
    public static final CableSpec BUSBAR =
            new CableSpec("busbar", VoltageClass.LV, 2000, Conductor.COPPER, 1000);

    public static final List<CableSpec> ALL =
            List.of(LIGHT_LV, LIGHT_LV_TWIN, STANDARD_LV, STANDARD_LV_TWIN, HEAVY_LV, LV_OVERHEAD, MV, HV, BUSBAR);

    public static Optional<CableSpec> byId(String id) {
        return ALL.stream().filter(c -> c.id().equals(id)).findFirst();
    }

    private Cables() {}
}
