package io.github.grumpydrago.kilovolt.client;

import io.github.grumpydrago.kilovolt.KiloVolt;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client entry point: the in-game config screen (Mods → KiloVolt → Config). */
@Mod(value = KiloVolt.MOD_ID, dist = Dist.CLIENT)
public final class KiloVoltClient {
    public KiloVoltClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
