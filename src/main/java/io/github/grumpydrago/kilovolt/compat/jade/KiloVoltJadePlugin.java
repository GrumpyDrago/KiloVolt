package io.github.grumpydrago.kilovolt.compat.jade;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade integration. Jade discovers this class by annotation, so it is never loaded when Jade is absent.
 * Phase 2 adds providers for voltage, current, load % and network id.
 */
@WailaPlugin
public final class KiloVoltJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        // Server-data providers go here.
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // Tooltip component providers go here.
    }
}
