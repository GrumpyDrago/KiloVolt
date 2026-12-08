package io.github.grumpydrago.kilovolt.compat.computercraft;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import io.github.grumpydrago.kilovolt.api.Scada;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** CC: Tweaked peripherals. Only loaded when CC: Tweaked is installed. */
public final class ComputerCraftCompat {
    private ComputerCraftCompat() {}

    /** Plain grid nodes: a reading and the island, no commands. */
    private static final List<Supplier<? extends BlockEntityType<?>>> NODES = List.of(
            KVBlockEntities.CREATIVE_GENERATOR, KVBlockEntities.FE_OUTLET, KVBlockEntities.JUNCTION_BOX,
            KVBlockEntities.CONNECTOR, KVBlockEntities.DISTRIBUTION_BOARD, KVBlockEntities.TRANSFORMER,
            KVBlockEntities.INVERTER, KVBlockEntities.UPS, KVBlockEntities.ATS, KVBlockEntities.SOLAR_INVERTER,
            KVBlockEntities.CHARGE_CONTROLLER, KVBlockEntities.WIND_TURBINE, KVBlockEntities.MICRO_HYDRO,
            KVBlockEntities.GEOTHERMAL, KVBlockEntities.BIOMASS_GENERATOR, KVBlockEntities.DIESEL_GENERATOR,
            KVBlockEntities.RESISTIVE_HEATER, KVBlockEntities.FUEL_CELL,
            KVBlockEntities.LAMP, KVBlockEntities.DRILLING_RIG);

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        register(event, KVBlockEntities.GRID_MONITOR, Scada.PointType.GRID_MONITOR);
        register(event, KVBlockEntities.INLINE_DEVICE, Scada.PointType.SWITCHGEAR);
        register(event, KVBlockEntities.BATTERY, Scada.PointType.BATTERY);
        for (var plant : List.of(KVBlockEntities.STEAM_PLANT, KVBlockEntities.HYDRO_PLANT,
                KVBlockEntities.LARGE_WIND, KVBlockEntities.BESS)) {
            register(event, plant, Scada.PointType.POWER_PLANT);
        }
        for (var node : NODES) {
            register(event, node, Scada.PointType.NODE);
        }
    }

    private static void register(RegisterCapabilitiesEvent event, Supplier<? extends BlockEntityType<?>> type,
            Scada.PointType point) {
        register(event, type.get(), point);
    }

    private static <B extends BlockEntity> void register(RegisterCapabilitiesEvent event, BlockEntityType<B> type,
            Scada.PointType point) {
        event.registerBlockEntity(PeripheralCapability.get(), type, (be, side) -> KiloVoltPeripheral.of(be, point));
    }
}
