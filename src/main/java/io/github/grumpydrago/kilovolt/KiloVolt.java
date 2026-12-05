package io.github.grumpydrago.kilovolt;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(KiloVolt.MOD_ID)
public final class KiloVolt {
    public static final String MOD_ID = "kilovolt";
    public static final Logger LOGGER = LogUtils.getLogger();

    public KiloVolt(IEventBus modBus, ModContainer container) {
        // SERVER config: stored per world, synced to clients.
        container.registerConfig(ModConfig.Type.SERVER, KiloVoltConfig.SPEC);
        LOGGER.info("KiloVolt initialising");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
