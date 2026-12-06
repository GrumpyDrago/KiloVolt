package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

final class KVBlockTags extends BlockTagsProvider {
    KVBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, KiloVolt.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(KVBlocks.RESISTIVE_HEATER.get(), KVBlocks.FE_OUTLET.get(),
                KVBlocks.FE_LOAD_BANK.get(), KVBlocks.CABLE_TRAY.get(), KVBlocks.CABLE_TRENCH.get(),
                KVBlocks.CATWALK.get(), KVBlocks.CONDUIT.get(), KVBlocks.JUNCTION_BOX.get(),
                KVBlocks.LV_WIRE_CONNECTOR.get(), KVBlocks.CIRCUIT_BREAKER.get(), KVBlocks.FUSE.get(),
                KVBlocks.ISOLATOR_SWITCH.get(), KVBlocks.CONTACTOR.get(), KVBlocks.ENERGY_METER.get(),
                KVBlocks.DISTRIBUTION_BOARD.get(), KVBlocks.MV_INSULATOR.get(), KVBlocks.HV_INSULATOR.get(),
                KVBlocks.POLE_TRANSFORMER.get(), KVBlocks.PAD_TRANSFORMER.get(), KVBlocks.POWER_TRANSFORMER.get(),
                KVBlocks.MV_CIRCUIT_BREAKER.get(), KVBlocks.MV_DISCONNECTOR.get(), KVBlocks.HV_CIRCUIT_BREAKER.get(),
                KVBlocks.HV_DISCONNECTOR.get(), KVBlocks.LATTICE_MAST.get(), KVBlocks.TOWER_CROSSARM.get(),
                KVBlocks.LEAD_ACID_BATTERY.get(), KVBlocks.NICKEL_IRON_BATTERY.get(), KVBlocks.LFP_BATTERY.get(),
                KVBlocks.HYBRID_INVERTER.get(), KVBlocks.GRID_TIE_INVERTER.get(), KVBlocks.UPS.get(),
                KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get(), KVBlocks.SOLAR_PANEL.get(), KVBlocks.SOLAR_INVERTER.get(),
                KVBlocks.CHARGE_CONTROLLER.get(), KVBlocks.WIND_TURBINE.get(), KVBlocks.MICRO_HYDRO_TURBINE.get(),
                KVBlocks.GEOTHERMAL_GENERATOR.get(), KVBlocks.BIOMASS_GENERATOR.get(), KVBlocks.BOILER_CASING.get(),
                KVBlocks.TURBINE_CASING.get(), KVBlocks.HYDRO_CASING.get(), KVBlocks.BESS_RACK.get(),
                KVBlocks.PENSTOCK_INTAKE.get(), KVBlocks.FIREBOX_HATCH.get(), KVBlocks.WATER_INTAKE.get(),
                KVBlocks.GENERATOR_TERMINAL.get(), KVBlocks.WIND_TOWER.get(), KVBlocks.STEAM_PLANT_CONTROLLER.get(),
                KVBlocks.HYDRO_PLANT_CONTROLLER.get(), KVBlocks.PUMPED_STORAGE_CONTROLLER.get(),
                KVBlocks.WIND_NACELLE.get(), KVBlocks.BESS_CONTROLLER.get(), KVBlocks.FREQUENCY_RELAY.get(),
                KVBlocks.MV_FREQUENCY_RELAY.get(), KVBlocks.GRID_MONITOR.get(), KVBlocks.RCD.get(),
                KVBlocks.SURGE_ARRESTER.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(KVBlocks.BOILER_CASING.get(), KVBlocks.TURBINE_CASING.get(),
                KVBlocks.HYDRO_CASING.get(), KVBlocks.BESS_RACK.get(), KVBlocks.PENSTOCK_INTAKE.get(),
                KVBlocks.FIREBOX_HATCH.get(), KVBlocks.WATER_INTAKE.get(), KVBlocks.GENERATOR_TERMINAL.get(),
                KVBlocks.WIND_TOWER.get(), KVBlocks.STEAM_PLANT_CONTROLLER.get(), KVBlocks.HYDRO_PLANT_CONTROLLER.get(),
                KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), KVBlocks.WIND_NACELLE.get(), KVBlocks.BESS_CONTROLLER.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(KVBlocks.UTILITY_POLE.get());
    }
}
