package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVTags;
import net.neoforged.neoforge.common.Tags;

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
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(KVBlocks.RESISTIVE_HEATER.get(),
                KVBlocks.LV_CAPACITOR_BANK.get(), KVBlocks.MV_CAPACITOR_BANK.get(), KVBlocks.FE_OUTLET.get(),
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
                KVBlocks.GEOTHERMAL_GENERATOR.get(), KVBlocks.BIOMASS_GENERATOR.get(), KVBlocks.DIESEL_GENERATOR.get(),
                KVBlocks.BOILER_CASING.get(),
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

        // Phase 12: ores, metal blocks, machines
        var pickaxe = tag(BlockTags.MINEABLE_WITH_PICKAXE);
        KVBlocks.ORES.forEach(b -> pickaxe.add(b.get()));
        KVBlocks.METAL_BLOCKS.forEach(b -> pickaxe.add(b.get()));
        KVBlocks.MACHINES.forEach(b -> pickaxe.add(b.get()));
        pickaxe.add(KVBlocks.ROCK_SALT_ORE.get(), KVBlocks.ELECTRIC_PUMP.get(), KVBlocks.COMPRESSOR_CASING.get(),
                KVBlocks.COMBUSTION_CHAMBER.get(), KVBlocks.FUEL_INTAKE.get(), KVBlocks.GAS_TURBINE_CONTROLLER.get(),
                KVBlocks.REFRACTORY_CASING.get(), KVBlocks.GRAPHITE_ELECTRODE.get(), KVBlocks.FURNACE_TRANSFORMER.get(),
                KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get());
        pickaxe.add(KVBlocks.LAMP.get(), KVBlocks.LIGHT_FITTING.get(), KVBlocks.FLUORESCENT_BATTEN.get(),
                KVBlocks.FLOODLIGHT.get(), KVBlocks.STREET_LIGHT.get(), KVBlocks.EMERGENCY_LIGHT.get(),
                KVBlocks.LIGHT_SWITCH.get(), KVBlocks.PHOTOCELL_SWITCH.get(), KVBlocks.DRILLING_RIG.get(),
                KVBlocks.FUEL_CELL.get(), KVBlocks.POLE_RECLOSER.get(), KVBlocks.DROPOUT_FUSE.get(),
                KVBlocks.FAULT_INDICATOR.get());
        var stoneTool = tag(BlockTags.NEEDS_STONE_TOOL);
        stoneTool.add(KVBlocks.DRILLING_RIG.get());
        KVBlocks.MACHINES.forEach(b -> stoneTool.add(b.get()));
        stoneTool.add(KVBlocks.ELECTRIC_PUMP.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(KVBlocks.COMPRESSOR_CASING.get(), KVBlocks.COMBUSTION_CHAMBER.get(),
                KVBlocks.FUEL_INTAKE.get(), KVBlocks.GAS_TURBINE_CONTROLLER.get(), KVBlocks.REFRACTORY_CASING.get(),
                KVBlocks.GRAPHITE_ELECTRODE.get(), KVBlocks.FURNACE_TRANSFORMER.get(),
                KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get());
        tag(KVTags.Blocks.ORES_SALT).add(KVBlocks.ROCK_SALT_ORE.get());
        tag(Tags.Blocks.ORES).addTag(KVTags.Blocks.ORES_SALT);
        tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(KVBlocks.ROCK_SALT_ORE.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(KVBlocks.BAUXITE_ORE.get(), KVBlocks.DEEPSLATE_BAUXITE_ORE.get(),
                KVBlocks.GALENA_ORE.get(), KVBlocks.DEEPSLATE_GALENA_ORE.get(), KVBlocks.LEAD_BLOCK.get(),
                KVBlocks.ALUMINIUM_BLOCK.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(KVBlocks.NICKEL_ORE.get(), KVBlocks.DEEPSLATE_NICKEL_ORE.get(),
                KVBlocks.SPODUMENE_ORE.get(), KVBlocks.DEEPSLATE_SPODUMENE_ORE.get(), KVBlocks.NICKEL_BLOCK.get(),
                KVBlocks.STEEL_BLOCK.get());
        tag(KVTags.Blocks.ORES_BAUXITE).add(KVBlocks.BAUXITE_ORE.get(), KVBlocks.DEEPSLATE_BAUXITE_ORE.get());
        tag(KVTags.Blocks.ORES_LEAD).add(KVBlocks.GALENA_ORE.get(), KVBlocks.DEEPSLATE_GALENA_ORE.get());
        tag(KVTags.Blocks.ORES_NICKEL).add(KVBlocks.NICKEL_ORE.get(), KVBlocks.DEEPSLATE_NICKEL_ORE.get());
        tag(KVTags.Blocks.ORES_LITHIUM).add(KVBlocks.SPODUMENE_ORE.get(), KVBlocks.DEEPSLATE_SPODUMENE_ORE.get());
        tag(Tags.Blocks.ORES).addTags(KVTags.Blocks.ORES_BAUXITE, KVTags.Blocks.ORES_LEAD, KVTags.Blocks.ORES_NICKEL,
                KVTags.Blocks.ORES_LITHIUM);
        tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(KVBlocks.BAUXITE_ORE.get(), KVBlocks.GALENA_ORE.get(),
                KVBlocks.NICKEL_ORE.get(), KVBlocks.SPODUMENE_ORE.get());
        tag(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE).add(KVBlocks.DEEPSLATE_BAUXITE_ORE.get(),
                KVBlocks.DEEPSLATE_GALENA_ORE.get(), KVBlocks.DEEPSLATE_NICKEL_ORE.get(),
                KVBlocks.DEEPSLATE_SPODUMENE_ORE.get());
        tag(KVTags.Blocks.STORAGE_ALUMINUM).add(KVBlocks.ALUMINIUM_BLOCK.get());
        tag(KVTags.Blocks.STORAGE_LEAD).add(KVBlocks.LEAD_BLOCK.get());
        tag(KVTags.Blocks.STORAGE_NICKEL).add(KVBlocks.NICKEL_BLOCK.get());
        tag(KVTags.Blocks.STORAGE_STEEL).add(KVBlocks.STEEL_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTags(KVTags.Blocks.STORAGE_ALUMINUM, KVTags.Blocks.STORAGE_LEAD,
                KVTags.Blocks.STORAGE_NICKEL, KVTags.Blocks.STORAGE_STEEL);
        tag(BlockTags.BEACON_BASE_BLOCKS).add(KVBlocks.ALUMINIUM_BLOCK.get(), KVBlocks.LEAD_BLOCK.get(),
                KVBlocks.NICKEL_BLOCK.get(), KVBlocks.STEEL_BLOCK.get());
    }
}
