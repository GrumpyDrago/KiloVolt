package io.github.grumpydrago.kilovolt.compat.jade;

import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.TickingEntityBlock;
import io.github.grumpydrago.kilovolt.blockentity.CableRouteBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricalBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeLoadBankBlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade integration. Jade discovers this class by annotation, so it is never loaded when Jade is absent.
 * Shows voltage, current / load %, temperature band and power; sneak for the whole-grid summary.
 */
@WailaPlugin
public final class KiloVoltJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE, ElectricalBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE, FeLoadBankBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE, CableRouteBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE,
                io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE,
                io.github.grumpydrago.kilovolt.blockentity.ChargeControllerBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE,
                io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity.class);
        registration.registerBlockDataProvider(ElectricalJadeProvider.INSTANCE,
                io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // DeviceBlock and HeaterBlock extend TickingEntityBlock.
        registration.registerBlockComponent(ElectricalJadeProvider.INSTANCE, CableBlock.class);
        registration.registerBlockComponent(ElectricalJadeProvider.INSTANCE, TickingEntityBlock.class);
        registration.registerBlockComponent(ElectricalJadeProvider.INSTANCE, CableRouteBlock.class);
    }
}
