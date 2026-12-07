package io.github.grumpydrago.kilovolt;

import com.mojang.logging.LogUtils;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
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
        container.registerConfig(ModConfig.Type.CLIENT, KiloVoltClientConfig.SPEC);

        KVBlocks.BLOCKS.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVFluids.init(); // its buckets join the item register
        KVItems.ITEMS.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVFluids.TYPES.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVFluids.FLUIDS.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVArmorMaterials.MATERIALS.register(modBus);
        KVItems.TABS.register(modBus);
        KVBlockEntities.BLOCK_ENTITIES.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVRecipeTypes.TYPES.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVRecipeTypes.SERIALIZERS.register(modBus);
        io.github.grumpydrago.kilovolt.registry.KVRecipeTypes.INGREDIENT_TYPES.register(modBus);
        io.github.grumpydrago.kilovolt.progression.KVTriggers.TRIGGERS.register(modBus);
        KVDataComponents.COMPONENTS.register(modBus);
        io.github.grumpydrago.kilovolt.menu.KVMenus.MENUS.register(modBus);
        modBus.addListener(KVBlockEntities::registerCapabilities);
        modBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Loading.class, KiloVoltConfig::onConfig);
        modBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Reloading.class, KiloVoltConfig::onConfig);
        modBus.addListener(io.github.grumpydrago.kilovolt.registry.KVDataMaps::register);
        modBus.addListener(io.github.grumpydrago.kilovolt.multiblock.PlantChunkLoading::register);
        if (ModList.get().isLoaded("computercraft")) {
            modBus.addListener(io.github.grumpydrago.kilovolt.compat.computercraft.ComputerCraftCompat
                    ::registerCapabilities);
        }
        if (ModList.get().isLoaded("kubejs")) {
            io.github.grumpydrago.kilovolt.compat.kubejs.KiloVoltKubeEvents.listen();
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
