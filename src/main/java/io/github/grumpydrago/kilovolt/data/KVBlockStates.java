package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.BatteryBlock;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.block.ChargeControllerBlock;
import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import java.util.List;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.CrossarmBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.CapacitorBankBlock;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Block states, block models and item models. */
final class KVBlockStates extends BlockStateProvider {
    private final KVObjModelProvider objModels;

    KVBlockStates(PackOutput output, ExistingFileHelper files) {
        super(output, KiloVolt.MOD_ID, files);
        this.objModels = new KVObjModelProvider(output, files);
    }

    /** Every model goes through the OBJ-aware provider, which swaps in exported Blender meshes by name. */
    @Override
    public KVObjModelProvider models() {
        return objModels;
    }

    @Override
    protected void registerStatesAndModels() {
        for (DeferredBlock<CableBlock> cable : KVBlocks.CABLES) {
            cable(cable.get(), cable.getId().getPath());
        }
        cubeWithItem(KVBlocks.CREATIVE_GENERATOR.get(), "creative_generator");
        cubeWithItem(KVBlocks.FE_OUTLET.get(), "fe_outlet");
        cubeWithItem(KVBlocks.FE_LOAD_BANK.get(), "fe_load_bank");
        for (Block bank : List.of(KVBlocks.LV_CAPACITOR_BANK.get(), KVBlocks.MV_CAPACITOR_BANK.get())) {
            String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(bank).getPath();
            ModelFile off = models().cubeBottomTop(name, tex(name + "_side"), tex("capacitor_bank_bottom"),
                    tex(name + "_top"));
            ModelFile on = models().cubeBottomTop(name + "_on", tex(name + "_side_on"), tex("capacitor_bank_bottom"),
                    tex(name + "_top"));
            getVariantBuilder(bank).forAllStates(state -> ConfiguredModel.builder()
                    .modelFile(state.getValue(CapacitorBankBlock.ACTIVE) ? on : off).build());
            simpleBlockItem(bank, off);
        }

        ModelFile heaterOff = models().cubeAll("resistive_heater", tex("resistive_heater"));
        ModelFile heaterOn = models().cubeAll("resistive_heater_on", tex("resistive_heater_on"));
        getVariantBuilder(KVBlocks.RESISTIVE_HEATER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(HeaterBlock.LIT) ? heaterOn : heaterOff).build());
        simpleBlockItem(KVBlocks.RESISTIVE_HEATER.get(), heaterOff);

        itemModels().basicItem(KVItems.MULTIMETER.get());
        itemModels().handheldItem(KVItems.WIRE_CUTTERS.get());
        for (var item : java.util.List.of(KVItems.PADLOCK, KVItems.CLASS_0_GLOVES, KVItems.CLASS_2_GLOVES,
                KVItems.ARC_FLASH_HOOD, KVItems.ARC_FLASH_JACKET, KVItems.ARC_FLASH_TROUSERS, KVItems.ARC_FLASH_BOOTS)) {
            itemModels().basicItem(item.get());
        }
        ModelFile arrester = models().getBuilder("surge_arrester")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex("surge_arrester")).texture("body", tex("surge_arrester"))
                .texture("cap", tex("surge_arrester_cap"))
                .element().from(5, 0, 5).to(11, 2, 11).allFaces((d, f) -> f.texture("#cap")).end()
                .element().from(6, 2, 6).to(10, 12, 10).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(4.5f, 4, 4.5f).to(11.5f, 5, 11.5f).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(4.5f, 8, 4.5f).to(11.5f, 9, 11.5f).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(5, 12, 5).to(11, 14, 11).allFaces((d, f) -> f.texture("#cap")).end();
        simpleBlock(KVBlocks.SURGE_ARRESTER.get(), arrester);
        simpleBlockItem(KVBlocks.SURGE_ARRESTER.get(), arrester);

        // ---- Phase 3 ----
        route(KVBlocks.CABLE_TRAY.get(), "cable_tray");
        route(KVBlocks.CATWALK.get(), "catwalk");
        route(KVBlocks.CABLE_TRENCH.get(), "cable_trench");
        route(KVBlocks.CONDUIT.get(), "conduit");

        ModelFile junction = models().cubeAll("junction_box", tex("junction_box"));
        getVariantBuilder(KVBlocks.JUNCTION_BOX.get()).forAllStates(state ->
                ConfiguredModel.builder().modelFile(junction).build());
        simpleBlockItem(KVBlocks.JUNCTION_BOX.get(), junction);

        for (var connector : KVBlocks.CONNECTORS) {
            connector(connector.get(), connector.getId().getPath());
        }

        ModelFile pole = models().getBuilder("utility_pole")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", mcLoc("block/stripped_spruce_log"))
                .texture("side", mcLoc("block/stripped_spruce_log"))
                .texture("end", mcLoc("block/stripped_spruce_log_top"))
                .element().from(5, 0, 5).to(11, 16, 11)
                .allFaces((d, f) -> f.texture(d.getAxis() == Direction.Axis.Y ? "#end" : "#side")
                        .cullface(d.getAxis() == Direction.Axis.Y ? d : null))
                .end();
        simpleBlock(KVBlocks.UTILITY_POLE.get(), pole);
        simpleBlockItem(KVBlocks.UTILITY_POLE.get(), pole);

        // ---- Phase 4 ----
        for (var device : KVBlocks.INLINE_DEVICES) {
            inlineDevice(device.get(), device.getId().getPath());
        }
        distributionBoard();
        ModelFile lampOff = models().cubeAll("lamp", tex("lamp"));
        ModelFile lampOn = models().cubeAll("lamp_on", tex("lamp_on"));
        getVariantBuilder(KVBlocks.LAMP.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.LIGHT) > 0
                        ? lampOn : lampOff).build());
        simpleBlockItem(KVBlocks.LAMP.get(), lampOff);
        lighting();

        itemModels().basicItem(KVItems.LV_AERIAL_CABLE.get());
        itemModels().basicItem(KVItems.PORCELAIN_INSULATOR.get());
        // ---- Phase 5 ----
        itemModels().basicItem(KVItems.MV_OVERHEAD_LINE.get());
        itemModels().basicItem(KVItems.HV_OVERHEAD_LINE.get());
        for (var transformer : KVBlocks.TRANSFORMERS) {
            transformer(transformer.get(), transformer.getId().getPath());
        }
        ModelFile mast = models().cubeAll("lattice_mast", tex("lattice_mast")).renderType("cutout");
        simpleBlock(KVBlocks.LATTICE_MAST.get(), mast);
        simpleBlockItem(KVBlocks.LATTICE_MAST.get(), mast);
        ModelFile arm = models().getBuilder("tower_crossarm")
                .parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", tex("lattice_mast")).texture("lattice", tex("lattice_mast"))
                .element().from(0, 10, 4).to(16, 16, 12).allFaces((d, f) -> f.texture("#lattice")).end();
        getVariantBuilder(KVBlocks.TOWER_CROSSARM.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(arm).rotationY(state.getValue(CrossarmBlock.AXIS) == Direction.Axis.Z ? 90 : 0).build());
        simpleBlockItem(KVBlocks.TOWER_CROSSARM.get(), arm);

        // ---- Phase 6 ----
        for (var battery : KVBlocks.BATTERIES) {
            String name = battery.getId().getPath();
            ModelFile[] levels = new ModelFile[5];
            for (int i = 0; i <= 4; i++) {
                levels[i] = models().cubeBottomTop(name + "_" + i, tex(name + "_side_" + i), tex(name + "_top"),
                        tex(name + "_top"));
            }
            getVariantBuilder(battery.get()).forAllStates(state ->
                    ConfiguredModel.builder().modelFile(levels[state.getValue(BatteryBlock.CHARGE)]).build());
            simpleBlockItem(battery.get(), levels[4]);
        }
        for (var inverter : KVBlocks.INVERTERS) {
            String name = inverter.getId().getPath();
            ModelFile idle = models().cube(name, tex(name + "_side"), tex(name + "_top"), tex("terminal_out"),
                    tex("dc_terminal"), tex(name + "_side"), tex(name + "_side")).texture("particle", tex(name + "_side"));
            ModelFile active = models().cube(name + "_active", tex(name + "_side"), tex(name + "_top_active"),
                    tex("terminal_out"), tex("dc_terminal"), tex(name + "_side"), tex(name + "_side"))
                    .texture("particle", tex(name + "_side"));
            getVariantBuilder(inverter.get()).forAllStates(state -> ConfiguredModel.builder()
                    .modelFile(state.getValue(InverterBlock.ACTIVE) ? active : idle)
                    .rotationY(yRot(state.getValue(InverterBlock.FACING))).build());
            simpleBlockItem(inverter.get(), idle);
        }
        backupDevice(KVBlocks.UPS.get(), "ups", "ups_side");
        backupDevice(KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get(), "automatic_transfer_switch", "backup_terminal");

        // ---- Phase 7 ----
        ModelFile panel = models().getBuilder("solar_panel")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex("solar_panel_top")).texture("top", tex("solar_panel_top"))
                .texture("side", tex("solar_panel_side")).texture("bottom", tex("solar_panel_bottom"))
                .element().from(0, 0, 0).to(16, 4, 16)
                .allFaces((d, f) -> f.texture(d == Direction.UP ? "#top" : d == Direction.DOWN ? "#bottom" : "#side")
                        .cullface(d == Direction.UP ? null : d))
                .end();
        simpleBlock(KVBlocks.SOLAR_PANEL.get(), panel);
        simpleBlockItem(KVBlocks.SOLAR_PANEL.get(), panel);

        facingWithActive(KVBlocks.SOLAR_INVERTER.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE,
                models().cube("solar_inverter", tex("solar_inverter_side"), tex("solar_inverter_top"),
                        tex("terminal_out"), tex("dc_terminal"), tex("solar_inverter_side"), tex("solar_inverter_side"))
                        .texture("particle", tex("solar_inverter_side")),
                models().cube("solar_inverter_active", tex("solar_inverter_side"), tex("solar_inverter_top_active"),
                        tex("terminal_out"), tex("dc_terminal"), tex("solar_inverter_side"), tex("solar_inverter_side"))
                        .texture("particle", tex("solar_inverter_side")));
        facingWithActive(KVBlocks.CHARGE_CONTROLLER.get(), ChargeControllerBlock.FACING, ChargeControllerBlock.ACTIVE,
                models().cube("charge_controller", tex("charge_controller_side"), tex("charge_controller_top"),
                        tex("dc_terminal"), tex("dc_terminal"), tex("charge_controller_side"),
                        tex("charge_controller_side")).texture("particle", tex("charge_controller_side")),
                models().cube("charge_controller_active", tex("charge_controller_side"),
                        tex("charge_controller_top_active"), tex("dc_terminal"), tex("dc_terminal"),
                        tex("charge_controller_side"), tex("charge_controller_side"))
                        .texture("particle", tex("charge_controller_side")));

        windTurbine();
        facingWithActive(KVBlocks.GRID_MONITOR.get(), GridMonitorBlock.FACING, GridMonitorBlock.ACTIVE,
                models().cube("grid_monitor", tex("grid_monitor_side"), tex("grid_monitor_side"),
                        tex("grid_monitor_front"), tex("grid_monitor_side"), tex("grid_monitor_side"),
                        tex("grid_monitor_side")).texture("particle", tex("grid_monitor_side")),
                models().cube("grid_monitor_active", tex("grid_monitor_side"), tex("grid_monitor_side"),
                        tex("grid_monitor_front_active"), tex("grid_monitor_side"), tex("grid_monitor_side"),
                        tex("grid_monitor_side")).texture("particle", tex("grid_monitor_side")));

        ModelFile hydro = models().cubeBottomTop("micro_hydro_turbine", tex("micro_hydro_turbine_side"),
                tex("micro_hydro_turbine_bottom"), tex("micro_hydro_turbine_top"));
        facingWithActive(KVBlocks.MICRO_HYDRO_TURBINE.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE, hydro, hydro);
        ModelFile geo = models().cubeBottomTop("geothermal_generator", tex("geothermal_generator_side"),
                tex("geothermal_generator_bottom"), tex("geothermal_generator_top"));
        ModelFile geoOn = models().cubeBottomTop("geothermal_generator_active", tex("geothermal_generator_side_active"),
                tex("geothermal_generator_bottom"), tex("geothermal_generator_top"));
        facingWithActive(KVBlocks.GEOTHERMAL_GENERATOR.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE, geo, geoOn);
        ModelFile biomass = models().orientableWithBottom("biomass_generator", tex("biomass_generator_side"),
                tex("biomass_generator_front"), tex("biomass_generator_bottom"), tex("biomass_generator_top"));
        ModelFile biomassOn = models().orientableWithBottom("biomass_generator_active", tex("biomass_generator_side"),
                tex("biomass_generator_front_active"), tex("biomass_generator_bottom"), tex("biomass_generator_top"));
        facingWithActive(KVBlocks.BIOMASS_GENERATOR.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE,
                biomass, biomassOn);
        ModelFile diesel = models().orientableWithBottom("diesel_generator", tex("diesel_generator_side"),
                tex("diesel_generator_front"), tex("diesel_generator_bottom"), tex("diesel_generator_top"));
        ModelFile dieselOn = models().orientableWithBottom("diesel_generator_active", tex("diesel_generator_side"),
                tex("diesel_generator_front_active"), tex("diesel_generator_bottom"), tex("diesel_generator_top"));
        facingWithActive(KVBlocks.DIESEL_GENERATOR.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE,
                diesel, dieselOn);

        powerStations();
        materials();
        fullItemModels();
    }

    /**
     * Blocks with moving parts draw those parts from a block entity renderer, so their block model leaves them
     * out. Their items point at the full model (static + moving parts at rest) instead, so icons are complete.
     */
    private void fullItemModels() {
        ModelFile block = models().getExistingFile(mcLoc("block/block"));
        for (var entry : KVObjModels.ITEMS.entrySet()) {
            ModelFile full = models().getBuilder(entry.getValue()).parent(block)
                    .texture("particle", modLoc("block/kv_white"));
            var item = itemModels().getBuilder(entry.getKey()).parent(full);
            var anim = io.github.grumpydrago.kilovolt.client.KVAnimations.BLOCKS.get(entry.getKey());
            if (anim != null && anim.reach() > 1.0f) {  // rotors reach past the block: shrink them to fit a slot
                float s = 1.0f / anim.reach();
                item.transforms()
                        .transform(net.minecraft.world.item.ItemDisplayContext.GUI)
                        .rotation(30, 225, 0).scale(0.625f * s).end()
                        .transform(net.minecraft.world.item.ItemDisplayContext.GROUND)
                        .translation(0, 3, 0).scale(0.25f * s).end()
                        .transform(net.minecraft.world.item.ItemDisplayContext.FIXED)
                        .scale(0.5f * s).end()
                        .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                        .rotation(0, 45, 0).scale(0.4f * s).end()
                        .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                        .rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.375f * s).end();
            }
        }
    }

    /**
     * Phase 12. Ores are two layers: the vanilla stone or deepslate texture (referenced, not copied) under a
     * cutout overlay of our mineral, so they match whatever resource pack is in use.
     */
    private void materials() {
        for (var ore : KVBlocks.ORES) {
            String name = ore.getId().getPath();
            boolean deep = name.startsWith("deepslate_");
            String mineral = name.replace("deepslate_", "").replace("_ore", "");
            ResourceLocation base = mcLoc(deep ? "block/deepslate" : "block/stone");
            BlockModelBuilder model = models().getBuilder(name)
                    .parent(models().getExistingFile(mcLoc("block/block")))
                    .renderType("cutout")
                    .texture("particle", base).texture("base", base).texture("overlay", tex(mineral + "_ore_overlay"))
                    .element().allFaces((d, f) -> f.texture("#base").cullface(d)).end()
                    .element().allFaces((d, f) -> f.texture("#overlay").cullface(d)).end();
            simpleBlock(ore.get(), model);
            simpleBlockItem(ore.get(), model);
        }
        for (var metal : KVBlocks.METAL_BLOCKS) {
            cubeWithItem(metal.get(), metal.getId().getPath());
        }
        for (var machine : java.util.List.of(KVBlocks.ARC_FURNACE, KVBlocks.ELECTROLYTIC_CELL)) {
            String name = machine.getId().getPath();
            ModelFile idle = models().orientableWithBottom(name, tex(name + "_side"), tex(name + "_front"),
                    tex(name + "_bottom"), tex(name + "_top"));
            ModelFile active = models().orientableWithBottom(name + "_active", tex(name + "_side"),
                    tex(name + "_front_active"), tex(name + "_bottom"), tex(name + "_top_active"));
            facingWithActive(machine.get(), io.github.grumpydrago.kilovolt.block.MachineBlock.FACING,
                    io.github.grumpydrago.kilovolt.block.MachineBlock.ACTIVE, idle, active);
        }
        for (var item : KVItems.MATERIALS) {
            itemModels().basicItem(item.get());
        }
        processing();
    }

    /**
     * The processing machines (a front that lights up when working, a top, sides and the shared machine base),
     * the pump, rock salt, and the gas turbine and large arc furnace parts.
     */
    private void processing() {
        ResourceLocation stone = mcLoc("block/stone");
        BlockModelBuilder salt = models().getBuilder("rock_salt_ore")
                .parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", stone).texture("base", stone).texture("overlay", tex("rock_salt_ore_overlay"))
                .element().allFaces((d, f) -> f.texture("#base").cullface(d)).end()
                .element().allFaces((d, f) -> f.texture("#overlay").cullface(d)).end();
        simpleBlock(KVBlocks.ROCK_SALT_ORE.get(), salt);
        simpleBlockItem(KVBlocks.ROCK_SALT_ORE.get(), salt);

        for (var machine : KVBlocks.MACHINES) {
            String name = machine.getId().getPath();
            if (machine == KVBlocks.ARC_FURNACE || machine == KVBlocks.ELECTROLYTIC_CELL) {
                continue;
            }
            ModelFile idle = models().orientableWithBottom(name, tex(name + "_side"), tex(name + "_front"),
                    tex("machine_bottom"), tex(name + "_top"));
            ModelFile active = models().orientableWithBottom(name + "_active", tex(name + "_side"),
                    tex(name + "_front_active"), tex("machine_bottom"), tex(name + "_top"));
            facingWithActive(machine.get(), io.github.grumpydrago.kilovolt.block.MachineBlock.FACING,
                    io.github.grumpydrago.kilovolt.block.MachineBlock.ACTIVE, idle, active);
        }
        ModelFile pump = models().cubeBottomTop("electric_pump", tex("electric_pump_side"), tex("machine_bottom"),
                tex("electric_pump_top"));
        simpleBlock(KVBlocks.ELECTRIC_PUMP.get(), pump);
        simpleBlockItem(KVBlocks.ELECTRIC_PUMP.get(), pump);

        for (var casing : java.util.List.of(KVBlocks.COMPRESSOR_CASING, KVBlocks.COMBUSTION_CHAMBER,
                KVBlocks.FUEL_INTAKE, KVBlocks.REFRACTORY_CASING)) {
            cubeWithItem(casing.get(), casing.getId().getPath());
        }
        ModelFile electrode = models().cubeColumn("graphite_electrode", tex("graphite_electrode_side"),
                tex("graphite_electrode_top"));
        simpleBlock(KVBlocks.GRAPHITE_ELECTRODE.get(), electrode);
        simpleBlockItem(KVBlocks.GRAPHITE_ELECTRODE.get(), electrode);
        ModelFile transformer = models().cubeBottomTop("furnace_transformer", tex("furnace_transformer_side"),
                tex("refractory_casing"), tex("furnace_transformer_top"));
        simpleBlock(KVBlocks.FURNACE_TRANSFORMER.get(), transformer);
        simpleBlockItem(KVBlocks.FURNACE_TRANSFORMER.get(), transformer);
        controller(KVBlocks.GAS_TURBINE_CONTROLLER.get(), "gas_turbine_controller", "compressor_casing");
        controller(KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get(), "large_arc_furnace_controller", "refractory_casing");

        for (var item : KVItems.UPGRADES) {
            itemModels().basicItem(item.get());
        }
        for (var item : KVItems.PROCESSED) {
            itemModels().basicItem(item.get());
        }
        for (var gas : io.github.grumpydrago.kilovolt.registry.KVFluids.GASES) {
            itemModels().basicItem(gas.bucket().get());
        }
    }

    /** Phase 8: casings, ports, and controllers (front faces the player, i.e. away from FACING). */
    private void powerStations() {
        for (var casing : java.util.List.of(KVBlocks.BOILER_CASING, KVBlocks.TURBINE_CASING, KVBlocks.HYDRO_CASING,
                KVBlocks.FIREBOX_HATCH, KVBlocks.WATER_INTAKE)) {
            String name = casing.getId().getPath();
            ModelFile model = models().cubeAll(name, tex(name));
            simpleBlock(casing.get(), model);
            simpleBlockItem(casing.get(), model);
        }
        ModelFile intake = models().cubeBottomTop("penstock_intake", tex("hydro_casing"), tex("hydro_casing"),
                tex("penstock_intake_top"));
        simpleBlock(KVBlocks.PENSTOCK_INTAKE.get(), intake);
        simpleBlockItem(KVBlocks.PENSTOCK_INTAKE.get(), intake);
        ModelFile rack = models().cubeBottomTop("bess_rack", tex("bess_rack_side"), tex("bess_rack_top"),
                tex("bess_rack_top"));
        simpleBlock(KVBlocks.BESS_RACK.get(), rack);
        simpleBlockItem(KVBlocks.BESS_RACK.get(), rack);
        ModelFile terminal = models().cubeBottomTop("generator_terminal", tex("generator_terminal_side"),
                tex("turbine_casing"), tex("generator_terminal_top"));
        simpleBlock(KVBlocks.GENERATOR_TERMINAL.get(), terminal);
        simpleBlockItem(KVBlocks.GENERATOR_TERMINAL.get(), terminal);
        ModelFile tower = models().getBuilder("wind_tower")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex("wind_tower")).texture("side", tex("wind_tower"))
                .element().from(3, 0, 3).to(13, 16, 13).allFaces((d, f) -> f.texture("#side")
                        .cullface(d.getAxis() == Direction.Axis.Y ? d : null)).end();
        simpleBlock(KVBlocks.WIND_TOWER.get(), tower);
        simpleBlockItem(KVBlocks.WIND_TOWER.get(), tower);

        controller(KVBlocks.STEAM_PLANT_CONTROLLER.get(), "steam_plant_controller", "boiler_casing");
        controller(KVBlocks.HYDRO_PLANT_CONTROLLER.get(), "hydro_plant_controller", "hydro_casing");
        controller(KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), "pumped_storage_controller", "hydro_casing");
        controller(KVBlocks.BESS_CONTROLLER.get(), "bess_controller", "bess_rack_top");

        // Nacelle drawn facing north (rotor side): yaw bearing, body, tail; the rotor is RotorRenderer's.
        BlockModelBuilder nacelle = models().getBuilder("wind_nacelle")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex("wind_turbine")).texture("body", tex("wind_turbine"))
                .element().from(5, 0, 5).to(11, 3, 11).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(3, 3, 3).to(13, 13, 16).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(4, 4, 16).to(12, 12, 26).allFaces((d, f) -> f.texture("#body")).end();
        getVariantBuilder(KVBlocks.WIND_NACELLE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(nacelle).rotationY(yRot(state.getValue(PlantControllerBlock.FACING))).build());
        simpleBlockItem(KVBlocks.WIND_NACELLE.get(), nacelle);
    }

    private void controller(Block block, String name, String casing) {
        ModelFile idle = models().orientable(name, tex(casing), tex(name + "_front"), tex(casing));
        ModelFile formed = models().orientable(name + "_formed", tex(casing), tex(name + "_front_formed"), tex(casing));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(PlantControllerBlock.FORMED) ? formed : idle)
                .rotationY(yRot(state.getValue(PlantControllerBlock.FACING).getOpposite())).build());
        simpleBlockItem(block, idle);
    }

    private void facingWithActive(Block block, net.minecraft.world.level.block.state.properties.DirectionProperty facing,
                                  net.minecraft.world.level.block.state.properties.BooleanProperty activeProperty,
                                  ModelFile idle, ModelFile active) {
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(activeProperty) ? active : idle)
                .rotationY(yRot(state.getValue(facing))).build());
        simpleBlockItem(block, idle);
    }

    /**
     * Wind turbine drawn facing north: a stub of mast, the nacelle and a tail fin; the blades are a separate
     * model spun by {@code RotorRenderer}. The item model adds two static blades so it reads as a turbine.
     */
    private void windTurbine() {
        BlockModelBuilder body = models().getBuilder("wind_turbine")
                .parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", tex("wind_turbine")).texture("body", tex("wind_turbine"));
        windTurbineBody(body);
        BlockModelBuilder item = models().getBuilder("wind_turbine_item")
                .parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", tex("wind_turbine")).texture("body", tex("wind_turbine"))
                .texture("blade", tex("wind_turbine_blade"));
        windTurbineBody(item);
        item.element().from(7, -8, 1.5f).to(9, 24, 2.5f).allFaces((d, f) -> f.texture("#blade")).end();
        models().getBuilder("wind_turbine_blade")
                .parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", tex("wind_turbine_blade")).texture("blade", tex("wind_turbine_blade"))
                .texture("body", tex("wind_turbine"))
                .element().from(6.5f, 6.5f, 0.5f).to(9.5f, 9.5f, 3).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(7, 9.5f, 1.5f).to(9, 18, 2.5f).allFaces((d, f) -> f.texture("#blade")).end()
                .element().from(7.5f, 18, 1.5f).to(8.5f, 24, 2.5f).allFaces((d, f) -> f.texture("#blade")).end();
        getVariantBuilder(KVBlocks.WIND_TURBINE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(body).rotationY(yRot(state.getValue(GeneratorBlock.FACING))).build());
        simpleBlockItem(KVBlocks.WIND_TURBINE.get(), item);
    }

    private static void windTurbineBody(BlockModelBuilder model) {
        model.element().from(6.5f, 0, 6.5f).to(9.5f, 5, 9.5f).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(5, 5, 3).to(11, 11, 14).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(7.5f, 6, 14).to(8.5f, 13, 19).allFaces((d, f) -> f.texture("#body")).end();
    }

    /** Drawn facing north: load out on the north face, supply in on the south, (ATS) backup in on the east. */
    private void backupDevice(BackupDeviceBlock block, String name, String east) {
        ModelFile normal = models().cube(name, tex(name + "_side"), tex(name + "_top"), tex("terminal_out"),
                tex("terminal_in"), tex(east), tex(name + "_side")).texture("particle", tex(name + "_side"));
        ModelFile backup = models().cube(name + "_backup", tex(name + "_side"), tex(name + "_top_backup"),
                tex("terminal_out"), tex("terminal_in"), tex(east), tex(name + "_side"))
                .texture("particle", tex(name + "_side"));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(BackupDeviceBlock.BACKUP) ? backup : normal)
                .rotationY(yRot(state.getValue(BackupDeviceBlock.FACING))).build());
        simpleBlockItem(block, normal);
    }

    /** Insulator: a stem with one porcelain shed per {@link ConnectorBlock.Style}, rotated to the face. */
    private void connector(ConnectorBlock block, String name) {
        ConnectorBlock.Style style = ConnectorBlock.Style.of(block.voltageClass());
        float lo = 8 - style.stemHalf;
        float hi = 8 + style.stemHalf;
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex(name)).texture("all", tex(name))
                .element().from(lo, 0, lo).to(hi, style.height, hi).allFaces((d, f) -> f.texture("#all")).end();
        for (float y : style.sheds) {
            model.element().from(5, y, 5).to(11, y + 1.5f, 11).allFaces((d, f) -> f.texture("#all")).end();
        }
        getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(ConnectorBlock.FACING);
            int x = facing == Direction.UP ? 0 : facing == Direction.DOWN ? 180 : 90;
            int y = switch (facing) {
                case SOUTH -> 180;
                case EAST -> 90;
                case WEST -> 270;
                default -> 0;
            };
            return ConfiguredModel.builder().modelFile(model).rotationX(x).rotationY(y).build();
        });
        simpleBlockItem(block, model);
    }

    /**
     * Transformer drawn facing north: low-voltage terminals on the north face, high-voltage on the south face,
     * bushings on top.
     */
    private void transformer(TransformerBlock block, String name) {
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex(name + "_side"))
                .texture("side", tex(name + "_side")).texture("top", tex(name + "_top"))
                .texture("front", tex(name + "_front")).texture("back", tex(name + "_back"))
                .texture("bushing", tex("mv_insulator"));
        float[] box = switch (block.kind()) {
            case POLE -> new float[] {3, 0, 3, 13, 13, 13};
            case PAD -> new float[] {0, 0, 0, 16, 14, 16};
            case POWER -> new float[] {2, 0, 2, 14, 13, 14};
        };
        model.element().from(box[0], box[1], box[2]).to(box[3], box[4], box[5]).allFaces((d, f) -> f.texture(
                switch (d) {
                    case NORTH -> "#front";
                    case SOUTH -> "#back";
                    case UP, DOWN -> "#top";
                    default -> "#side";
                })).end();
        if (block.kind() == TransformerBlock.Kind.POWER) {
            model.texture("radiator", tex("power_transformer_radiator"))
                    .texture("hv", tex("hv_insulator"));
            model.element().from(0, 2, 4).to(2, 12, 12).allFaces((d, f) -> f.texture("#radiator")).end();
            model.element().from(14, 2, 4).to(16, 12, 12).allFaces((d, f) -> f.texture("#radiator")).end();
            for (float x : new float[] {3.5f, 7f, 10.5f}) {
                model.element().from(x, 13, 10).to(x + 2, 16, 12).allFaces((d, f) -> f.texture("#hv")).end();
            }
        } else {
            float top = box[4];
            for (float x : block.kind() == TransformerBlock.Kind.POLE ? new float[] {5f, 9.5f}
                    : new float[] {3f, 7f, 11f}) {
                model.element().from(x, top, 11).to(x + 1.5f, top + 2, 12.5f)
                        .allFaces((d, f) -> f.texture("#bushing")).end();
            }
        }
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder().modelFile(model)
                .rotationY(yRot(state.getValue(TransformerBlock.FACING))).build());
        simpleBlockItem(block, model);
    }

    /** Y rotation for a model drawn facing north. */
    private static int yRot(Direction facing) {
        return switch (facing) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    /**
     * In-line device drawn facing north: the load terminal on the north face, the supply terminal on the
     * south face, the device's own face on the sides and its on/off indicator on top.
     */
    private void inlineDevice(InlineDeviceBlock block, String name) {
        ModelFile on = models().cube(name, tex(name), tex(name + "_top_on"), tex("terminal_out"),
                tex("terminal_in"), tex(name), tex(name)).texture("particle", tex(name));
        ModelFile off = models().cube(name + "_off", tex(name), tex(name + "_top_off"), tex("terminal_out"),
                tex("terminal_in"), tex(name), tex(name)).texture("particle", tex(name));
        MultiPartBlockStateBuilder multipart = getMultipartBuilder(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (boolean isOn : new boolean[] {true, false}) {
                multipart.part().modelFile(isOn ? on : off).rotationY(yRot(facing)).addModel()
                        .condition(InlineDeviceBlock.FACING, facing).condition(InlineDeviceBlock.ON, isOn).end();
            }
            multipart.part().modelFile(padlock()).rotationY(yRot(facing)).addModel()
                    .condition(InlineDeviceBlock.FACING, facing).condition(InlineDeviceBlock.LOCKED, true).end();
        }
        simpleBlockItem(block, on);
    }

    private ModelFile padlockModel;

    /** A lockout padlock sitting on top of a device (body and shackle above the top face). */
    private ModelFile padlock() {
        if (padlockModel == null) {
            padlockModel = models().getBuilder("lockout_padlock_on_device")
                    .parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", tex("padlock_body")).texture("body", tex("padlock_body"))
                    .texture("shackle", tex("padlock_shackle"))
                    // Above the block: give explicit UVs (automatic ones would fall outside the texture).
                    .element().from(5.5f, 16, 6.5f).to(10.5f, 20, 9.5f)
                    .allFaces((d, f) -> f.texture("#body").uvs(2, 2, 14, 14)).end()
                    .element().from(6.5f, 20, 7.5f).to(9.5f, 22.5f, 8.5f)
                    .allFaces((d, f) -> f.texture("#shackle").uvs(0, 0, 16, 16)).end();
        }
        return padlockModel;
    }

    /**
     * Board drawn facing north: a cabinet plus one MCB module per fitted way, left to right as seen from the
     * front (way 0 at the east end, x 11..14).
     */
    private void distributionBoard() {
        ModelFile base = models().cube("distribution_board", tex("distribution_board_side"),
                tex("distribution_board_side"), tex("distribution_board_front"), tex("distribution_board_back"),
                tex("distribution_board_side"), tex("distribution_board_side"))
                .texture("particle", tex("distribution_board_side"));
        MultiPartBlockStateBuilder multipart = getMultipartBuilder(KVBlocks.DISTRIBUTION_BOARD.get());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            multipart.part().modelFile(base).rotationY(yRot(facing)).addModel()
                    .condition(DistributionBoardBlock.FACING, facing).end();
            for (int way = 0; way < DistributionBoardBlock.WAYS; way++) {
                for (WayState state : new WayState[] {WayState.ON, WayState.OFF, WayState.TRIPPED}) {
                    multipart.part().modelFile(boardModule(way, state)).rotationY(yRot(facing)).addModel()
                            .condition(DistributionBoardBlock.FACING, facing)
                            .condition(DistributionBoardBlock.WAY_STATES.get(way), state).end();
                }
            }
        }
        simpleBlockItem(KVBlocks.DISTRIBUTION_BOARD.get(), base);
    }

    private ModelFile boardModule(int way, WayState state) {
        float x1 = 14 - 3 * way;
        float x0 = x1 - 3;
        float leverY0 = switch (state) {
            case ON -> 8.5f;
            case TRIPPED -> 7f;
            default -> 5.5f;
        };
        String lever = state == WayState.TRIPPED ? "mcb_lever_tripped" : "mcb_lever";
        return models().getBuilder("distribution_board_way" + way + "_" + state.getSerializedName())
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", tex("mcb_module")).texture("body", tex("mcb_module"))
                .texture("lever", tex(lever))
                .element().from(x0 + 0.25f, 3, -1).to(x1 - 0.25f, 13, 0).allFaces((d, f) -> f.texture("#body")).end()
                .element().from(x0 + 0.75f, leverY0, -2.5f).to(x1 - 0.75f, leverY0 + 2.5f, -1)
                .allFaces((d, f) -> f.texture("#lever")).end();
    }

    /**
     * Multipart route: the fixed parts, then an arm, wall or corner post per side as the route continues there or
     * not, then (open routes) each filled slot's cable along each arm, to where that slot's lanes meet.
     */
    private void route(CableRouteBlock block, String name) {
        CableRouteBlock.Kind kind = block.kind();
        MultiPartBlockStateBuilder multipart = getMultipartBuilder(block);
        if (kind.drawsAlways) {
            multipart.part().modelFile(routeModel(name, kind.always)).addModel().end();
        }
        List<Direction> sides = CableRouteBlock.SIDES;
        ModelFile arm = kind.arm == null ? null : routeModel(name + "_arm", List.of(kind.arm));
        ModelFile edge = kind.edge == null ? null : routeModel(name + "_edge", List.of(kind.edge));
        ModelFile corner = kind.corner == null ? null : routeModel(name + "_corner", List.of(kind.corner));
        for (int i = 0; i < 4; i++) {
            var here = CableRouteBlock.arm(sides.get(i));
            if (arm != null) {
                multipart.part().modelFile(arm).rotationY(90 * i).addModel().condition(here, true).end();
            }
            if (edge != null) {
                multipart.part().modelFile(edge).rotationY(90 * i).addModel().condition(here, false).end();
            }
            if (corner != null) {
                multipart.part().modelFile(corner).rotationY(90 * i).addModel().condition(here, true)
                        .condition(CableRouteBlock.arm(sides.get((i + 1) & 3)), true).end();
            }
        }
        if (kind.showsCables) {
            float floor = (float) kind.cableFloor;
            for (int slot = 0; slot < kind.capacity; slot++) {
                float c = (float) CableRouteBlock.LANE[slot];
                for (RouteCable cable : RouteCable.values()) {
                    if (cable == RouteCable.NONE) {
                        continue;
                    }
                    String cableTex = cable.spec().id() + "_cable";
                    float h = switch (cable) {
                        case LIGHT -> 1f;
                        case STANDARD -> 1.25f;
                        default -> 1.5f;
                    };
                    for (Direction side : sides) {
                        // East-west lanes sit a hair higher, so lanes of different slots crossing at a corner
                        // don't fight over the same surface.
                        float y = side.getAxis() == Direction.Axis.X ? floor + 0.05f : floor;
                        float[] box = switch (side) {
                            case NORTH -> new float[] {c - h, y, 0, c + h, y + 2 * h, c + h};
                            case SOUTH -> new float[] {c - h, y, c - h, c + h, y + 2 * h, 16};
                            case WEST -> new float[] {0, y, c - h, c + h, y + 2 * h, c + h};
                            default -> new float[] {c - h, y, c - h, 16, y + 2 * h, c + h};
                        };
                        ModelFile model = models().getBuilder(name + "_" + cable.getSerializedName() + "_" + slot
                                        + "_" + side.getSerializedName())
                                .parent(models().getExistingFile(mcLoc("block/block")))
                                .texture("particle", tex(cableTex)).texture("cable", tex(cableTex))
                                .element().from(box[0], box[1], box[2]).to(box[3], box[4], box[5])
                                .allFaces((d, f) -> f.texture("#cable")).end();
                        multipart.part().modelFile(model).addModel()
                                .condition(CableRouteBlock.arm(side), true)
                                .condition(CableRouteBlock.SLOTS.get(slot), cable).end();
                    }
                }
            }
        }
        // The item: a straight north-south run.
        simpleBlockItem(block, routeModel(name + "_inventory", kind.parts(0b0101)));
    }

    /** A model of route boxes; the trench's lid takes its top texture and the sides cull against neighbours. */
    private BlockModelBuilder routeModel(String name, List<CableRouteBlock.Part> parts) {
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .renderType("cutout");
        boolean trench = parts.getFirst().texture().equals("cable_trench");
        if (trench) {
            model.texture("particle", tex("cable_trench_side"))
                    .texture("top", tex("cable_trench_top")).texture("side", tex("cable_trench_side"));
        } else {
            model.texture("particle", tex(parts.getFirst().texture()));
        }
        for (CableRouteBlock.Part p : parts) {
            if (!trench) {
                model.texture(p.texture(), tex(p.texture()));
            }
            var element = model.element().from((float) p.x0(), (float) p.y0(), (float) p.z0())
                    .to((float) p.x1(), (float) p.y1(), (float) p.z1());
            if (trench) {
                element.allFaces((d, f) -> f.texture(d == Direction.UP ? "#top" : "#side")
                        .cullface(d == Direction.UP ? null : d));
            } else {
                element.allFaces((d, f) -> f.texture("#" + p.texture()));
            }
            element.end();
        }
        return model;
    }

    private void cubeWithItem(Block block, String name) {
        ModelFile model = models().cubeAll(name, tex(name));
        simpleBlock(block, model);
        simpleBlockItem(block, model);
    }

    /**
     * One model for every state: the {@code kilovolt:cable} loader (client/CableModel) builds the mesh from the
     * state and the neighbouring cables. The item uses it too (a straight run on the floor).
     */
    private void cable(CableBlock block, String name) {
        ResourceLocation texture = tex(name);
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", texture)
                .customLoader((parent, files) -> new CableLoaderBuilder(parent, files, name)).end()
                .transforms()
                .transform(net.minecraft.world.item.ItemDisplayContext.GUI).rotation(30, 225, 0)
                .translation(0, 3, 0).scale(0.8f).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.GROUND).translation(0, 3, 0).scale(0.5f).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIXED).rotation(90, 0, 0)
                .translation(0, 0, -6).scale(0.8f).end()
                .end();
        getVariantBuilder(block).partialState().setModels(new ConfiguredModel(model));
        simpleBlockItem(block, model);
    }

    /** {@code "loader": "kilovolt:cable", "cable": <block name>}. */
    private static final class CableLoaderBuilder
            extends net.neoforged.neoforge.client.model.generators.CustomLoaderBuilder<BlockModelBuilder> {
        private final String cable;

        CableLoaderBuilder(BlockModelBuilder parent, net.neoforged.neoforge.common.data.ExistingFileHelper files,
                           String cable) {
            super(io.github.grumpydrago.kilovolt.KiloVolt.id("cable"), parent, files, false);
            this.cable = cable;
        }

        @Override
        public com.google.gson.JsonObject toJson(com.google.gson.JsonObject json) {
            json = super.toJson(json);
            json.addProperty("cable", cable);
            return json;
        }
    }

    // ---- Lighting and the drilling rig (interim models from vanilla textures, until the Blender batch) ----

    private static final String LENS_OFF = "minecraft:block/white_stained_glass";
    private static final java.util.Map<io.github.grumpydrago.kilovolt.block.Fixture.Glow, String> LENS_ON = java.util.Map.of(
            io.github.grumpydrago.kilovolt.block.Fixture.Glow.WARM, "minecraft:block/redstone_lamp_on",
            io.github.grumpydrago.kilovolt.block.Fixture.Glow.COOL, "minecraft:block/white_concrete",
            io.github.grumpydrago.kilovolt.block.Fixture.Glow.SODIUM, "minecraft:block/ochre_froglight_top");

    /** One box of a model: from/to in px and the texture key its faces use. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, String tex, boolean lens) {
        Box(float x0, float y0, float z0, float x1, float y1, float z1, String tex) {
            this(x0, y0, z0, x1, y1, z1, tex, false);
        }
    }

    /**
     * A model built from boxes; lens boxes take the lens texture, glowing at full brightness when {@code glow} is
     * set. {@code tilt} rotates the boxes flagged as the head about X (floodlight aiming).
     */
    private ModelFile boxes(String name, java.util.Map<String, String> textures, @org.jetbrains.annotations.Nullable String lens,
                            boolean glow, java.util.List<Box> parts, java.util.List<Box> head, float tilt) {
        BlockModelBuilder b = models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .renderType("cutout");
        textures.forEach((k, v) -> b.texture(k, v));
        b.texture("particle", textures.values().iterator().next());
        if (lens != null) {
            b.texture("lens", lens);
        }
        for (Box box : parts) {
            addBox(b, box, glow, 0);
        }
        for (Box box : head) {
            addBox(b, box, glow, tilt);
        }
        return b;
    }

    private static void addBox(BlockModelBuilder b, Box box, boolean glow, float tilt) {
        var e = b.element().from(box.x0(), box.y0(), box.z0()).to(box.x1(), box.y1(), box.z1());
        if (tilt != 0) {
            e.rotation().origin(8, 8, 8).axis(Direction.Axis.X).angle(tilt).end();
        }
        e.allFaces((d, f) -> {
            f.texture(box.lens() ? "#lens" : "#" + box.tex());
            if (box.lens() && glow) {
                f.emissivity(15, 15);
            }
        });
        e.end();
    }

    private void lighting() {
        var glows = io.github.grumpydrago.kilovolt.block.Fixture.Glow.values();
        var white = java.util.Map.of("body", "minecraft:block/white_concrete");
        var grey = java.util.Map.of("body", "minecraft:block/gray_concrete", "metal", "minecraft:block/iron_block");

        // Ceiling / wall / floor light, drawn on the floor shining up.
        java.util.List<Box> fitting = java.util.List.of(new Box(4, 0, 4, 12, 2, 12, "body"),
                new Box(5, 2, 5, 11, 6, 11, "body", true));
        mounted(KVBlocks.LIGHT_FITTING.get(), "light_fitting", white, fitting, glows);
        java.util.List<Box> batten = java.util.List.of(new Box(0, 0, 5, 16, 2, 11, "body"),
                new Box(0.5f, 2, 6.5f, 15.5f, 4, 9.5f, "body", true));
        mounted(KVBlocks.FLUORESCENT_BATTEN.get(), "fluorescent_batten", white, batten, glows);
        java.util.List<Box> emergency = java.util.List.of(new Box(3, 0, 5, 13, 3, 11, "body"),
                new Box(4, 3, 6, 12, 4, 10, "body", true));
        mounted(KVBlocks.EMERGENCY_LIGHT.get(), "emergency_light", white, emergency, glows);

        // Floodlight on its yoke, aimed north; the head tilts.
        java.util.List<Box> yoke = java.util.List.of(new Box(4, 0, 4, 12, 2, 12, "body"),
                new Box(3, 2, 7, 4, 9, 9, "metal"), new Box(12, 2, 7, 13, 9, 9, "metal"));
        java.util.List<Box> head = java.util.List.of(new Box(4, 4, 4, 12, 12, 11, "body"),
                new Box(4.5f, 4.5f, 3.5f, 11.5f, 11.5f, 4, "body", true));
        ModelFile[][] flood = new ModelFile[3][glows.length + 1];
        for (int t = 0; t < 3; t++) {
            flood[t][0] = boxes("floodlight_" + t, grey, LENS_OFF, false, yoke, head, 22.5f * t);
            for (var g : glows) {
                flood[t][g.ordinal() + 1] = boxes("floodlight_" + t + "_" + g.getSerializedName(), grey,
                        LENS_ON.get(g), true, yoke, head, 22.5f * t);
            }
        }
        getVariantBuilder(KVBlocks.FLOODLIGHT.get()).forAllStates(state -> {
            int light = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.LIGHT);
            var g = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.GLOW);
            return ConfiguredModel.builder().modelFile(flood[state.getValue(
                    io.github.grumpydrago.kilovolt.block.FloodlightBlock.TILT)][light > 0 ? g.ordinal() + 1 : 0])
                    .rotationY(yRot(state.getValue(io.github.grumpydrago.kilovolt.block.FloodlightBlock.FACING)))
                    .build();
        });
        simpleBlockItem(KVBlocks.FLOODLIGHT.get(), flood[1][0]);

        // Street light: bracket arm from the pole (south) out to the lantern, lens underneath.
        java.util.List<Box> street = java.util.List.of(new Box(7, 10, 8, 9, 12, 16, "metal"),
                new Box(4, 9, 1, 12, 13, 10, "body"), new Box(5, 8.5f, 2, 11, 9, 9, "body", true));
        ModelFile[] streetModels = new ModelFile[glows.length + 1];
        streetModels[0] = boxes("street_light", grey, LENS_OFF, false, street, java.util.List.of(), 0);
        for (var g : glows) {
            streetModels[g.ordinal() + 1] = boxes("street_light_" + g.getSerializedName(), grey, LENS_ON.get(g),
                    true, street, java.util.List.of(), 0);
        }
        getVariantBuilder(KVBlocks.STREET_LIGHT.get()).forAllStates(state -> {
            int light = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.LIGHT);
            var g = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.GLOW);
            return ConfiguredModel.builder().modelFile(streetModels[light > 0 ? g.ordinal() + 1 : 0])
                    .rotationY(yRot(state.getValue(io.github.grumpydrago.kilovolt.block.StreetLightBlock.FACING)))
                    .build();
        });
        simpleBlockItem(KVBlocks.STREET_LIGHT.get(), streetModels[0]);

        // Light switch: a white switch box, rocker up (on) or down (off), on top.
        var plate = java.util.Map.of("body", "minecraft:block/white_concrete", "metal", "minecraft:block/quartz_block_side");
        ModelFile switchOn = boxes("light_switch", plate, null, false, java.util.List.of(
                new Box(3, 0, 4, 13, 10, 12, "body"), new Box(6, 10, 6, 10, 11.5f, 8, "metal"),
                new Box(6, 10, 8, 10, 10.5f, 10, "metal")), java.util.List.of(), 0);
        ModelFile switchOff = boxes("light_switch_off", plate, null, false, java.util.List.of(
                new Box(3, 0, 4, 13, 10, 12, "body"), new Box(6, 10, 6, 10, 10.5f, 8, "metal"),
                new Box(6, 10, 8, 10, 11.5f, 10, "metal")), java.util.List.of(), 0);
        simpleInline(KVBlocks.LIGHT_SWITCH.get(), switchOn, switchOff);
        // Photocell: a grey box with the sensor window on top.
        ModelFile cellDay = boxes("photocell_switch", java.util.Map.of("body", "minecraft:block/light_gray_concrete",
                "metal", "minecraft:block/daylight_detector_top"), null, false, java.util.List.of(
                new Box(4, 0, 4, 12, 8, 12, "body"), new Box(5, 8, 5, 11, 9, 11, "metal")), java.util.List.of(), 0);
        ModelFile cellNight = boxes("photocell_switch_on", java.util.Map.of("body", "minecraft:block/light_gray_concrete",
                "metal", "minecraft:block/daylight_detector_inverted_top"), null, false, java.util.List.of(
                new Box(4, 0, 4, 12, 8, 12, "body"), new Box(5, 8, 5, 11, 9, 11, "metal")), java.util.List.of(), 0);
        simpleInline(KVBlocks.PHOTOCELL_SWITCH.get(), cellNight, cellDay);

        // Drilling rig: skid, motor, mast and control box (front = north).
        var rigTex = java.util.Map.of("body", "minecraft:block/yellow_concrete", "metal", "minecraft:block/iron_block",
                "motor", "minecraft:block/gray_concrete", "panel", "minecraft:block/black_concrete");
        java.util.List<Box> rig = java.util.List.of(new Box(0, 0, 0, 16, 3, 16, "body"),
                new Box(3, 3, 3, 13, 11, 13, "motor"), new Box(6, 11, 6, 10, 16, 10, "metal"),
                new Box(5, 3, 0.5f, 11, 9, 3, "panel"), new Box(0, 3, 0, 2, 14, 2, "body"),
                new Box(14, 3, 0, 16, 14, 2, "body"), new Box(0, 3, 14, 2, 14, 16, "body"),
                new Box(14, 3, 14, 16, 14, 16, "body"), new Box(0, 14, 0, 16, 16, 2, "body"),
                new Box(0, 14, 14, 16, 16, 16, "body"));
        ModelFile rigModel = boxes("drilling_rig", rigTex, null, false, rig, java.util.List.of(), 0);
        getVariantBuilder(KVBlocks.DRILLING_RIG.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(rigModel).rotationY(yRot(state.getValue(
                        io.github.grumpydrago.kilovolt.block.DrillingRigBlock.FACING))).build());
        simpleBlockItem(KVBlocks.DRILLING_RIG.get(), rigModel);

        poleGear();
        // The beam has no model (invisible).
        getVariantBuilder(KVBlocks.LIGHT_BEAM.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(models().getExistingFile(mcLoc("block/air"))).build());

        for (var bulb : KVItems.BULBS.values()) {
            itemModels().basicItem(bulb.get());
        }
        itemModels().basicItem(KVItems.STEEL_DRILL_BIT.get());
        itemModels().basicItem(KVItems.DIAMOND_DRILL_BIT.get());
    }

    /** Fuel cell, recloser, drop-out fuse and fault indicator (interim models, until the Blender batch). */
    private void poleGear() {
        var cellTex = java.util.Map.of("body", "minecraft:block/white_concrete", "metal", "minecraft:block/iron_block",
                "stack", "minecraft:block/blue_concrete", "panel", "minecraft:block/black_concrete");
        java.util.List<Box> cell = java.util.List.of(new Box(1, 0, 1, 15, 2, 15, "metal"),
                new Box(2, 2, 2, 14, 13, 14, "body"), new Box(3, 3, 1.5f, 13, 6, 2, "stack"),
                new Box(4, 8, 1.5f, 12, 11, 2, "panel"), new Box(6, 13, 6, 10, 15, 10, "metal"));
        ModelFile cellOff = boxes("fuel_cell", cellTex, "minecraft:block/gray_concrete", false, cell,
                java.util.List.of(new Box(5, 9, 1.2f, 7, 10, 1.6f, "body", true)), 0);
        ModelFile cellOn = boxes("fuel_cell_active", cellTex, "minecraft:block/lime_concrete", true, cell,
                java.util.List.of(new Box(5, 9, 1.2f, 7, 10, 1.6f, "body", true)), 0);
        facingWithActive(KVBlocks.FUEL_CELL.get(), GeneratorBlock.FACING, GeneratorBlock.ACTIVE, cellOff, cellOn);

        var rTex = java.util.Map.of("body", "minecraft:block/gray_concrete", "metal", "minecraft:block/iron_block",
                "bushing", "minecraft:block/brown_terracotta");
        java.util.List<Box> recloser = java.util.List.of(new Box(2, 0, 4, 14, 2, 12, "metal"),
                new Box(3, 2, 4.5f, 13, 11, 11.5f, "body"), new Box(4, 11, 7, 6, 16, 9, "bushing"),
                new Box(10, 11, 7, 12, 16, 9, "bushing"));
        ModelFile rOn = boxes("pole_recloser", rTex, "minecraft:block/red_concrete", false, recloser,
                java.util.List.of(new Box(6, 6, 4, 10, 8, 4.6f, "body", true)), 0);
        ModelFile rOff = boxes("pole_recloser_off", rTex, "minecraft:block/lime_concrete", false, recloser,
                java.util.List.of(new Box(6, 6, 4, 10, 8, 4.6f, "body", true)), 0);
        padlockedInline(KVBlocks.POLE_RECLOSER.get(), rOn, rOff);

        var fTex = java.util.Map.of("body", "minecraft:block/brown_terracotta", "metal", "minecraft:block/iron_block",
                "tube", "minecraft:block/dark_oak_planks");
        java.util.List<Box> cutout = java.util.List.of(new Box(6, 0, 6, 10, 2, 10, "metal"),
                new Box(7, 2, 9, 9, 15, 11, "body"), new Box(6.5f, 13, 5, 9.5f, 14, 10, "metal"),
                new Box(6.5f, 2, 5, 9.5f, 3, 10, "metal"));
        ModelFile fOn = boxes("dropout_fuse", fTex, null, false, cutout,
                java.util.List.of(new Box(7, 3, 5.5f, 9, 13, 7.5f, "tube")), 0);
        ModelFile fOff = boxes("dropout_fuse_off", fTex, null, false, cutout,
                java.util.List.of(new Box(7, 3, 5.5f, 9, 13, 7.5f, "tube")), -45f);
        padlockedInline(KVBlocks.DROPOUT_FUSE.get(), fOn, fOff);

        var iTex = java.util.Map.of("body", "minecraft:block/black_concrete");
        java.util.List<Box> fpi = java.util.List.of(new Box(5, 0, 5, 11, 4, 11, "body"));
        ModelFile iOk = boxes("fault_indicator", iTex, "minecraft:block/gray_concrete", false, fpi,
                java.util.List.of(new Box(6, 4, 6, 10, 7, 10, "body", true)), 0);
        ModelFile iFault = boxes("fault_indicator_fault", iTex, "minecraft:block/red_concrete", true, fpi,
                java.util.List.of(new Box(6, 4, 6, 10, 7, 10, "body", true)), 0);
        getVariantBuilder(KVBlocks.FAULT_INDICATOR.get()).forAllStates(state -> {
            Direction facing = state.getValue(io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock.FACING);
            return ConfiguredModel.builder().modelFile(state.getValue(
                            io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock.FAULT) ? iFault : iOk)
                    .rotationX(io.github.grumpydrago.kilovolt.block.MountedLightBlock.xRot(facing))
                    .rotationY(io.github.grumpydrago.kilovolt.block.MountedLightBlock.yRot(facing, Direction.Axis.X))
                    .build();
        });
        simpleBlockItem(KVBlocks.FAULT_INDICATOR.get(), iOk);
    }

    /** An in-line device from its own on / off models, with the lockout padlock when locked. */
    private void padlockedInline(InlineDeviceBlock block, ModelFile on, ModelFile off) {
        MultiPartBlockStateBuilder multipart = getMultipartBuilder(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (boolean isOn : new boolean[] {true, false}) {
                multipart.part().modelFile(isOn ? on : off).rotationY(yRot(facing)).addModel()
                        .condition(InlineDeviceBlock.FACING, facing).condition(InlineDeviceBlock.ON, isOn).end();
            }
            multipart.part().modelFile(padlock()).rotationY(yRot(facing)).addModel()
                    .condition(InlineDeviceBlock.FACING, facing).condition(InlineDeviceBlock.LOCKED, true).end();
        }
        simpleBlockItem(block, on);
    }

    /** A fitting mounted on any face: off, and lit in each glow colour; turned by facing and axis. */
    private void mounted(Block block, String name, java.util.Map<String, String> textures, java.util.List<Box> parts,
                         io.github.grumpydrago.kilovolt.block.Fixture.Glow[] glows) {
        ModelFile[] models = new ModelFile[glows.length + 1];
        models[0] = boxes(name, textures, LENS_OFF, false, parts, java.util.List.of(), 0);
        for (var g : glows) {
            models[g.ordinal() + 1] = boxes(name + "_" + g.getSerializedName(), textures, LENS_ON.get(g), true, parts,
                    java.util.List.of(), 0);
        }
        getVariantBuilder(block).forAllStates(state -> {
            int light = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.LIGHT);
            var g = state.getValue(io.github.grumpydrago.kilovolt.block.LightFixtureBlock.GLOW);
            Direction facing = state.getValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING);
            Direction.Axis axis = state.getValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.AXIS);
            return ConfiguredModel.builder().modelFile(models[light > 0 ? g.ordinal() + 1 : 0])
                    .rotationX(io.github.grumpydrago.kilovolt.block.MountedLightBlock.xRot(facing))
                    .rotationY(io.github.grumpydrago.kilovolt.block.MountedLightBlock.yRot(facing, axis)).build();
        });
        simpleBlockItem(block, models[0]);
    }

    /** An in-line device drawn from its own on / off models (no padlock: these don't take one). */
    private void simpleInline(InlineDeviceBlock block, ModelFile on, ModelFile off) {
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(InlineDeviceBlock.ON) ? on : off)
                .rotationY(yRot(state.getValue(InlineDeviceBlock.FACING))).build());
        simpleBlockItem(block, on);
    }

    private ResourceLocation tex(String name) {
        return modLoc("block/" + name);
    }
}
