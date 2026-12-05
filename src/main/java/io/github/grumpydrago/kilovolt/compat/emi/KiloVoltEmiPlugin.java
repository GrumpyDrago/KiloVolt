package io.github.grumpydrago.kilovolt.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;

/** EMI integration. Discovered by annotation, so never loaded when EMI is absent. */
@EmiEntrypoint
public final class KiloVoltEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        // Recipe categories and multiblock displays go here.
    }
}
