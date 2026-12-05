package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.KiloVolt;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import net.minecraft.resources.ResourceLocation;

/** JEI integration. Discovered by annotation, so never loaded when JEI is absent. */
@JeiPlugin
public final class KiloVoltJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = KiloVolt.id("jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }
}
