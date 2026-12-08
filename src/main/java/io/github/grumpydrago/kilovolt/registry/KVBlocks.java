package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.BatteryBlock;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.ChargeControllerBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorTerminalBlock;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.PortBlock;
import io.github.grumpydrago.kilovolt.block.ShapedBlock;
import net.minecraft.world.level.block.Block;
import io.github.grumpydrago.kilovolt.block.SolarPanelBlock;
import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.CrossarmBlock;
import io.github.grumpydrago.kilovolt.block.TowerPartBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.LampBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.UtilityPoleBlock;
import io.github.grumpydrago.kilovolt.block.DeviceBlock;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.CapacitorBankBlock;
import io.github.grumpydrago.kilovolt.block.TickingEntityBlock;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Cables;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryChemistry;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.block.FurnaceControllerBlock;
import io.github.grumpydrago.kilovolt.block.PumpBlock;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(KiloVolt.MOD_ID);

    public static final DeferredBlock<CableBlock> LIGHT_LV_CABLE = cable(Cables.LIGHT_LV, 2, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<CableBlock> STANDARD_LV_CABLE = cable(Cables.STANDARD_LV, 3, MapColor.COLOR_BLACK);
    public static final DeferredBlock<CableBlock> LIGHT_LV_TWIN_CABLE =
            cable(Cables.LIGHT_LV_TWIN, 2, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<CableBlock> STANDARD_LV_TWIN_CABLE =
            cable(Cables.STANDARD_LV_TWIN, 3, MapColor.COLOR_GRAY);
    public static final DeferredBlock<CableBlock> HEAVY_LV_CABLE = cable(Cables.HEAVY_LV, 4, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<CableBlock> MV_CABLE = cable(Cables.MV, 4, MapColor.COLOR_RED);

    public static final DeferredBlock<DeviceBlock> CREATIVE_GENERATOR = BLOCKS.register("creative_generator",
            () -> new DeviceBlock(device().mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3_600_000f),
                    KVBlockEntities.CREATIVE_GENERATOR));

    public static final DeferredBlock<HeaterBlock> RESISTIVE_HEATER = BLOCKS.register("resistive_heater",
            () -> new HeaterBlock(device().mapColor(MapColor.COLOR_RED)
                    .lightLevel(s -> s.getValue(HeaterBlock.LIT) ? 9 : 0), KVBlockEntities.RESISTIVE_HEATER));

    public static final DeferredBlock<CapacitorBankBlock> LV_CAPACITOR_BANK = BLOCKS.register("lv_capacitor_bank",
            () -> new CapacitorBankBlock(device().mapColor(MapColor.COLOR_LIGHT_GRAY), KVBlockEntities.CAPACITOR_BANK));
    public static final DeferredBlock<CapacitorBankBlock> MV_CAPACITOR_BANK = BLOCKS.register("mv_capacitor_bank",
            () -> new CapacitorBankBlock(device().mapColor(MapColor.COLOR_GRAY), KVBlockEntities.CAPACITOR_BANK));

    public static final DeferredBlock<DeviceBlock> FE_OUTLET = BLOCKS.register("fe_outlet",
            () -> new DeviceBlock(device().mapColor(MapColor.METAL), KVBlockEntities.FE_OUTLET));

    public static final DeferredBlock<TickingEntityBlock> FE_LOAD_BANK = BLOCKS.register("fe_load_bank",
            () -> new TickingEntityBlock(device().mapColor(MapColor.COLOR_CYAN), KVBlockEntities.FE_LOAD_BANK));

    // ---- Phase 3: routes and overhead lines ----
    public static final DeferredBlock<CableRouteBlock> CABLE_TRAY = route("cable_tray", CableRouteBlock.Kind.TRAY,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final DeferredBlock<CableRouteBlock> CABLE_TRENCH = route("cable_trench",
            CableRouteBlock.Kind.TRENCH, BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<CableRouteBlock> CATWALK = route("catwalk", CableRouteBlock.Kind.CATWALK,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final DeferredBlock<CableRouteBlock> CONDUIT = route("conduit", CableRouteBlock.Kind.CONDUIT,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final List<DeferredBlock<CableRouteBlock>> ROUTES =
            List.of(CABLE_TRAY, CABLE_TRENCH, CATWALK, CONDUIT);

    public static final DeferredBlock<JunctionBoxBlock> JUNCTION_BOX = BLOCKS.register("junction_box",
            () -> new JunctionBoxBlock(device().mapColor(MapColor.COLOR_GRAY), KVBlockEntities.JUNCTION_BOX));

    public static final DeferredBlock<ConnectorBlock> LV_WIRE_CONNECTOR = connector("lv_wire_connector",
            VoltageClass.LV, MapColor.TERRACOTTA_WHITE);

    public static final DeferredBlock<UtilityPoleBlock> UTILITY_POLE = BLOCKS.register("utility_pole",
            () -> new UtilityPoleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f)
                    .sound(SoundType.WOOD).ignitedByLava()));

    // ---- Phase 4: distribution and protection ----
    public static final DeferredBlock<InlineDeviceBlock> CIRCUIT_BREAKER = inline("circuit_breaker",
            InlineDeviceBlock.Type.BREAKER, MapColor.QUARTZ);
    public static final DeferredBlock<InlineDeviceBlock> FUSE = inline("fuse", InlineDeviceBlock.Type.FUSE,
            MapColor.TERRACOTTA_WHITE);
    public static final DeferredBlock<InlineDeviceBlock> ISOLATOR_SWITCH = inline("isolator_switch",
            InlineDeviceBlock.Type.ISOLATOR, MapColor.COLOR_RED);
    public static final DeferredBlock<InlineDeviceBlock> CONTACTOR = inline("contactor",
            InlineDeviceBlock.Type.CONTACTOR, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> ENERGY_METER = inline("energy_meter",
            InlineDeviceBlock.Type.METER, MapColor.COLOR_LIGHT_GRAY);

    public static final DeferredBlock<DistributionBoardBlock> DISTRIBUTION_BOARD = BLOCKS.register(
            "distribution_board", () -> new DistributionBoardBlock(device().mapColor(MapColor.QUARTZ),
                    KVBlockEntities.DISTRIBUTION_BOARD));

    public static final DeferredBlock<LampBlock> LAMP = BLOCKS.register("lamp", () -> new LampBlock(
            light(MapColor.SAND), KVBlockEntities.LAMP));

    // ---- Lighting ----
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.MountedLightBlock> LIGHT_FITTING =
            BLOCKS.register("light_fitting", () -> new io.github.grumpydrago.kilovolt.block.MountedLightBlock(
                    io.github.grumpydrago.kilovolt.block.Fixture.LIGHT_FITTING,
                    new net.minecraft.world.phys.AABB(3.3, 0, 3.3, 12.7, 8, 12.7), light(MapColor.QUARTZ), KVBlockEntities.LAMP));
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.MountedLightBlock> FLUORESCENT_BATTEN =
            BLOCKS.register("fluorescent_batten", () -> new io.github.grumpydrago.kilovolt.block.MountedLightBlock(
                    io.github.grumpydrago.kilovolt.block.Fixture.BATTEN,
                    new net.minecraft.world.phys.AABB(0, 0, 4.8, 16, 4.6, 11.2), light(MapColor.QUARTZ), KVBlockEntities.LAMP));
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.FloodlightBlock> FLOODLIGHT =
            BLOCKS.register("floodlight", () -> new io.github.grumpydrago.kilovolt.block.FloodlightBlock(
                    light(MapColor.COLOR_GRAY).strength(1.5f, 6f).sound(SoundType.METAL), KVBlockEntities.LAMP));
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.StreetLightBlock> STREET_LIGHT =
            BLOCKS.register("street_light", () -> new io.github.grumpydrago.kilovolt.block.StreetLightBlock(
                    light(MapColor.COLOR_GRAY).strength(1.5f, 6f).sound(SoundType.METAL), KVBlockEntities.LAMP));
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.MountedLightBlock> EMERGENCY_LIGHT =
            BLOCKS.register("emergency_light", () -> new io.github.grumpydrago.kilovolt.block.MountedLightBlock(
                    io.github.grumpydrago.kilovolt.block.Fixture.EMERGENCY_LIGHT,
                    new net.minecraft.world.phys.AABB(3, 0, 4.8, 13, 3.8, 11.2), light(MapColor.SNOW),
                    KVBlockEntities.EMERGENCY_LIGHT));
    /** Fittings that hold a lamp (the emergency light has its own LEDs). */
    public static final List<DeferredBlock<? extends io.github.grumpydrago.kilovolt.block.LightFixtureBlock>> LIGHT_FITTINGS =
            List.of(LAMP, LIGHT_FITTING, FLUORESCENT_BATTEN, FLOODLIGHT, STREET_LIGHT);
    /** Where a floodlight or street light's beam lands (no item). */
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.LightBeamBlock> LIGHT_BEAM =
            BLOCKS.register("light_beam", () -> new io.github.grumpydrago.kilovolt.block.LightBeamBlock(
                    BlockBehaviour.Properties.of().replaceable().strength(-1f, 3_600_000f).noLootTable().noOcclusion()
                            .noCollission().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                            .isValidSpawn((s, l, p, e) -> false)));
    public static final DeferredBlock<InlineDeviceBlock> LIGHT_SWITCH = inline("light_switch",
            InlineDeviceBlock.Type.LIGHT_SWITCH, MapColor.SNOW);
    public static final DeferredBlock<InlineDeviceBlock> PHOTOCELL_SWITCH = inline("photocell_switch",
            InlineDeviceBlock.Type.PHOTOCELL, MapColor.COLOR_GRAY);

    // ---- Pole gear ----
    /** Auto-recloser: an MV breaker that closes again by itself after a trip, up to three times. */
    public static final DeferredBlock<InlineDeviceBlock> POLE_RECLOSER = inline("pole_recloser",
            InlineDeviceBlock.Type.RECLOSER, VoltageClass.MV, MapColor.COLOR_GRAY);
    /** Drop-out (expulsion) fuse: an MV fuse whose carrier swings down when it blows. */
    public static final DeferredBlock<InlineDeviceBlock> DROPOUT_FUSE = inline("dropout_fuse",
            InlineDeviceBlock.Type.FUSE, VoltageClass.MV, MapColor.TERRACOTTA_BROWN);
    /** Fault passage indicator: clipped to a line or cable, it flags a fault that passed through it. */
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock> FAULT_INDICATOR =
            BLOCKS.register("fault_indicator", () -> new io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.8f, 3f)
                            .sound(SoundType.METAL).noOcclusion()
                            .lightLevel(s -> s.getValue(io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock.FAULT)
                                    ? 6 : 0), KVBlockEntities.FAULT_INDICATOR));

    // ---- Phase 5: transformers and transmission ----
    public static final DeferredBlock<ConnectorBlock> MV_INSULATOR = connector("mv_insulator", VoltageClass.MV,
            MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<ConnectorBlock> HV_INSULATOR = connector("hv_insulator", VoltageClass.HV,
            MapColor.COLOR_LIGHT_GRAY);
    public static final List<DeferredBlock<ConnectorBlock>> CONNECTORS =
            List.of(LV_WIRE_CONNECTOR, MV_INSULATOR, HV_INSULATOR);

    public static final DeferredBlock<TransformerBlock> POLE_TRANSFORMER = transformer("pole_transformer",
            TransformerBlock.Kind.POLE);
    public static final DeferredBlock<TransformerBlock> PAD_TRANSFORMER = transformer("pad_transformer",
            TransformerBlock.Kind.PAD);
    public static final DeferredBlock<TransformerBlock> POWER_TRANSFORMER = transformer("power_transformer",
            TransformerBlock.Kind.POWER);
    public static final List<DeferredBlock<TransformerBlock>> TRANSFORMERS =
            List.of(POLE_TRANSFORMER, PAD_TRANSFORMER, POWER_TRANSFORMER);

    public static final DeferredBlock<InlineDeviceBlock> MV_CIRCUIT_BREAKER = inline("mv_circuit_breaker",
            InlineDeviceBlock.Type.BREAKER, VoltageClass.MV, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> MV_DISCONNECTOR = inline("mv_disconnector",
            InlineDeviceBlock.Type.ISOLATOR, VoltageClass.MV, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> HV_CIRCUIT_BREAKER = inline("hv_circuit_breaker",
            InlineDeviceBlock.Type.BREAKER, VoltageClass.HV, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> HV_DISCONNECTOR = inline("hv_disconnector",
            InlineDeviceBlock.Type.ISOLATOR, VoltageClass.HV, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> FREQUENCY_RELAY = inline("frequency_relay",
            InlineDeviceBlock.Type.FREQUENCY_RELAY, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<InlineDeviceBlock> MV_FREQUENCY_RELAY = inline("mv_frequency_relay",
            InlineDeviceBlock.Type.FREQUENCY_RELAY, VoltageClass.MV, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<InlineDeviceBlock> RCD = inline("rcd", InlineDeviceBlock.Type.RCD,
            MapColor.QUARTZ);
    /** Every in-line device, LV and MV / HV (declared after all of them: static init order). */
    public static final List<DeferredBlock<InlineDeviceBlock>> INLINE_DEVICES = List.of(CIRCUIT_BREAKER, FUSE,
            ISOLATOR_SWITCH, CONTACTOR, ENERGY_METER, MV_CIRCUIT_BREAKER, MV_DISCONNECTOR, HV_CIRCUIT_BREAKER,
            HV_DISCONNECTOR, FREQUENCY_RELAY, MV_FREQUENCY_RELAY, RCD);
    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.SurgeArresterBlock> SURGE_ARRESTER =
            BLOCKS.register("surge_arrester", () -> new io.github.grumpydrago.kilovolt.block.SurgeArresterBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5f, 6f)
                            .sound(SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<GridMonitorBlock> GRID_MONITOR = BLOCKS.register("grid_monitor",
            () -> new GridMonitorBlock(device().mapColor(MapColor.COLOR_GREEN), KVBlockEntities.GRID_MONITOR));

    public static final DeferredBlock<TowerPartBlock> LATTICE_MAST = BLOCKS.register("lattice_mast",
            () -> new TowerPartBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 6f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredBlock<CrossarmBlock> TOWER_CROSSARM = BLOCKS.register("tower_crossarm",
            () -> new CrossarmBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 6f)
                    .sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()));

    // ---- Phase 6: storage and power electronics ----
    public static final DeferredBlock<BatteryBlock> LEAD_ACID_BATTERY = battery("lead_acid_battery",
            BatteryChemistry.LEAD_ACID, MapColor.COLOR_GRAY);
    public static final DeferredBlock<BatteryBlock> NICKEL_IRON_BATTERY = battery("nickel_iron_battery",
            BatteryChemistry.NICKEL_IRON, MapColor.COLOR_BROWN);
    public static final DeferredBlock<BatteryBlock> LFP_BATTERY = battery("lfp_battery",
            BatteryChemistry.LITHIUM_IRON_PHOSPHATE, MapColor.COLOR_LIGHT_BLUE);
    public static final List<DeferredBlock<BatteryBlock>> BATTERIES =
            List.of(LEAD_ACID_BATTERY, NICKEL_IRON_BATTERY, LFP_BATTERY);
    public static final DeferredBlock<InverterBlock> HYBRID_INVERTER = BLOCKS.register("hybrid_inverter",
            () -> new InverterBlock(InverterBlock.Kind.HYBRID, device().mapColor(MapColor.SNOW), KVBlockEntities.INVERTER));
    public static final DeferredBlock<InverterBlock> GRID_TIE_INVERTER = BLOCKS.register("grid_tie_inverter",
            () -> new InverterBlock(InverterBlock.Kind.GRID_TIE, device().mapColor(MapColor.SNOW),
                    KVBlockEntities.INVERTER));
    public static final List<DeferredBlock<InverterBlock>> INVERTERS = List.of(HYBRID_INVERTER, GRID_TIE_INVERTER);
    public static final DeferredBlock<BackupDeviceBlock> UPS = BLOCKS.register("ups",
            () -> new BackupDeviceBlock(BackupDeviceBlock.Kind.UPS, device().mapColor(MapColor.COLOR_BLACK),
                    KVBlockEntities.UPS));
    public static final DeferredBlock<BackupDeviceBlock> AUTOMATIC_TRANSFER_SWITCH = BLOCKS.register(
            "automatic_transfer_switch", () -> new BackupDeviceBlock(BackupDeviceBlock.Kind.ATS,
                    device().mapColor(MapColor.COLOR_GRAY), KVBlockEntities.ATS));

    // ---- Phase 7: small renewables ----
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.register("solar_panel",
            () -> new SolarPanelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5f, 3f)
                    .sound(SoundType.GLASS)));
    public static final DeferredBlock<GeneratorBlock> SOLAR_INVERTER = generator("solar_inverter",
            GeneratorBlock.Kind.SOLAR_INVERTER, device().mapColor(MapColor.SNOW), KVBlockEntities.SOLAR_INVERTER);
    public static final DeferredBlock<ChargeControllerBlock> CHARGE_CONTROLLER = BLOCKS.register("charge_controller",
            () -> new ChargeControllerBlock(device().mapColor(MapColor.COLOR_BLUE), KVBlockEntities.CHARGE_CONTROLLER));
    public static final DeferredBlock<GeneratorBlock> WIND_TURBINE = generator("wind_turbine",
            GeneratorBlock.Kind.WIND_TURBINE, device().mapColor(MapColor.SNOW).noOcclusion(),
            KVBlockEntities.WIND_TURBINE);
    public static final DeferredBlock<GeneratorBlock> MICRO_HYDRO_TURBINE = generator("micro_hydro_turbine",
            GeneratorBlock.Kind.MICRO_HYDRO, device().mapColor(MapColor.COLOR_CYAN), KVBlockEntities.MICRO_HYDRO);
    public static final DeferredBlock<GeneratorBlock> GEOTHERMAL_GENERATOR = generator("geothermal_generator",
            GeneratorBlock.Kind.GEOTHERMAL, device().mapColor(MapColor.COLOR_ORANGE).strength(3f, 1200f),
            KVBlockEntities.GEOTHERMAL);
    public static final DeferredBlock<GeneratorBlock> BIOMASS_GENERATOR = generator("biomass_generator",
            GeneratorBlock.Kind.BIOMASS, device().mapColor(MapColor.COLOR_GREEN)
                    .lightLevel(s -> s.getValue(GeneratorBlock.ACTIVE) ? 11 : 0), KVBlockEntities.BIOMASS_GENERATOR);
    public static final DeferredBlock<GeneratorBlock> DIESEL_GENERATOR = generator("diesel_generator",
            GeneratorBlock.Kind.DIESEL, device().mapColor(MapColor.COLOR_YELLOW), KVBlockEntities.DIESEL_GENERATOR);
    public static final DeferredBlock<GeneratorBlock> FUEL_CELL = generator("fuel_cell",
            GeneratorBlock.Kind.FUEL_CELL, device().mapColor(MapColor.COLOR_LIGHT_BLUE), KVBlockEntities.FUEL_CELL);
    public static final List<DeferredBlock<GeneratorBlock>> GENERATORS = List.of(SOLAR_INVERTER, WIND_TURBINE,
            MICRO_HYDRO_TURBINE, GEOTHERMAL_GENERATOR, BIOMASS_GENERATOR, DIESEL_GENERATOR, FUEL_CELL);

    // ---- Phase 8: multiblock power stations ----
    public static final DeferredBlock<Block> BOILER_CASING = casing("boiler_casing", MapColor.COLOR_GRAY);
    public static final DeferredBlock<Block> TURBINE_CASING = casing("turbine_casing", MapColor.METAL);
    public static final DeferredBlock<Block> HYDRO_CASING = casing("hydro_casing", MapColor.STONE);
    public static final DeferredBlock<Block> BESS_RACK = casing("bess_rack", MapColor.SNOW);
    public static final DeferredBlock<Block> PENSTOCK_INTAKE = casing("penstock_intake", MapColor.COLOR_CYAN);
    public static final DeferredBlock<PortBlock> FIREBOX_HATCH = BLOCKS.register("firebox_hatch",
            () -> new PortBlock("firebox_hatch", heavy(MapColor.COLOR_BLACK), KVBlockEntities.FIREBOX_HATCH));
    public static final DeferredBlock<PortBlock> WATER_INTAKE = BLOCKS.register("water_intake",
            () -> new PortBlock("water_intake", heavy(MapColor.WATER), KVBlockEntities.WATER_INTAKE));
    public static final DeferredBlock<GeneratorTerminalBlock> GENERATOR_TERMINAL = BLOCKS.register(
            "generator_terminal", () -> new GeneratorTerminalBlock(heavy(MapColor.COLOR_RED)));
    public static final DeferredBlock<ShapedBlock> WIND_TOWER = BLOCKS.register("wind_tower",
            () -> new ShapedBlock(Block.box(3, 0, 3, 13, 16, 13), heavy(MapColor.SNOW).noOcclusion()));
    public static final DeferredBlock<PlantControllerBlock> STEAM_PLANT_CONTROLLER = controller(
            "steam_plant_controller", 3, MapColor.COLOR_GRAY, KVBlockEntities.STEAM_PLANT);
    public static final DeferredBlock<PlantControllerBlock> HYDRO_PLANT_CONTROLLER = controller(
            "hydro_plant_controller", 3, MapColor.STONE, KVBlockEntities.HYDRO_PLANT);
    public static final DeferredBlock<PlantControllerBlock> PUMPED_STORAGE_CONTROLLER = controller(
            "pumped_storage_controller", 3, MapColor.STONE, KVBlockEntities.HYDRO_PLANT);
    public static final DeferredBlock<PlantControllerBlock> WIND_NACELLE = BLOCKS.register("wind_nacelle",
            () -> new PlantControllerBlock("wind_nacelle", 3, heavy(MapColor.SNOW).noOcclusion(),
                    KVBlockEntities.LARGE_WIND));
    public static final DeferredBlock<PlantControllerBlock> BESS_CONTROLLER = controller(
            "bess_controller", 3, MapColor.SNOW, KVBlockEntities.BESS);

    // ---- Phase 12: ores, metals and machines ----
    public static final DeferredBlock<Block> BAUXITE_ORE = ore("bauxite_ore", false, 0, 0);
    public static final DeferredBlock<Block> DEEPSLATE_BAUXITE_ORE = ore("deepslate_bauxite_ore", true, 0, 0);
    public static final DeferredBlock<Block> GALENA_ORE = ore("galena_ore", false, 0, 0);
    public static final DeferredBlock<Block> DEEPSLATE_GALENA_ORE = ore("deepslate_galena_ore", true, 0, 0);
    public static final DeferredBlock<Block> NICKEL_ORE = ore("nickel_ore", false, 0, 0);
    public static final DeferredBlock<Block> DEEPSLATE_NICKEL_ORE = ore("deepslate_nickel_ore", true, 0, 0);
    public static final DeferredBlock<Block> SPODUMENE_ORE = ore("spodumene_ore", false, 2, 5);
    public static final DeferredBlock<Block> DEEPSLATE_SPODUMENE_ORE = ore("deepslate_spodumene_ore", true, 2, 5);
    public static final List<DeferredBlock<Block>> ORES = List.of(BAUXITE_ORE, DEEPSLATE_BAUXITE_ORE, GALENA_ORE,
            DEEPSLATE_GALENA_ORE, NICKEL_ORE, DEEPSLATE_NICKEL_ORE, SPODUMENE_ORE, DEEPSLATE_SPODUMENE_ORE);

    public static final DeferredBlock<Block> ALUMINIUM_BLOCK = metal("aluminium_block", MapColor.SNOW);
    public static final DeferredBlock<Block> LEAD_BLOCK = metal("lead_block", MapColor.COLOR_BLUE);
    public static final DeferredBlock<Block> NICKEL_BLOCK = metal("nickel_block", MapColor.SAND);
    public static final DeferredBlock<Block> STEEL_BLOCK = metal("steel_block", MapColor.METAL);
    public static final List<DeferredBlock<Block>> METAL_BLOCKS =
            List.of(ALUMINIUM_BLOCK, LEAD_BLOCK, NICKEL_BLOCK, STEEL_BLOCK);

    public static final DeferredBlock<MachineBlock> ARC_FURNACE = machine(Machine.ARC_FURNACE, MapColor.COLOR_GRAY, 9);
    public static final DeferredBlock<MachineBlock> ELECTROLYTIC_CELL = machine(Machine.ELECTROLYTIC_CELL,
            MapColor.COLOR_LIGHT_GRAY, 0);

    // ---- Processing machines ----
    public static final DeferredBlock<Block> ROCK_SALT_ORE = ore("rock_salt_ore", false, 0, 1);
    public static final DeferredBlock<MachineBlock> JAW_CRUSHER = machine(Machine.JAW_CRUSHER, MapColor.COLOR_YELLOW, 0);
    public static final DeferredBlock<MachineBlock> INDUCTION_FURNACE = machine(Machine.INDUCTION_FURNACE,
            MapColor.COLOR_GRAY, 11);
    public static final DeferredBlock<MachineBlock> WIRE_DRAWING_MACHINE = machine(Machine.WIRE_DRAWING_MACHINE,
            MapColor.COLOR_ORANGE, 0);
    public static final DeferredBlock<PumpBlock> ELECTRIC_PUMP = BLOCKS.register("electric_pump",
            () -> new PumpBlock(heavy(MapColor.COLOR_BLUE).noOcclusion(), KVBlockEntities.ELECTRIC_PUMP));
    public static final DeferredBlock<MachineBlock> FLOTATION_CELL = machine(Machine.FLOTATION_CELL,
            MapColor.COLOR_CYAN, 0);
    public static final DeferredBlock<MachineBlock> ROLLING_MILL = machine(Machine.ROLLING_MILL, MapColor.METAL, 0);
    public static final DeferredBlock<MachineBlock> COIL_WINDER = machine(Machine.COIL_WINDER, MapColor.COLOR_ORANGE, 0);
    public static final DeferredBlock<MachineBlock> CABLE_EXTRUDER = machine(Machine.CABLE_EXTRUDER,
            MapColor.COLOR_BLACK, 0);
    public static final DeferredBlock<MachineBlock> HYDROGEN_ELECTROLYSER = machine(Machine.HYDROGEN_ELECTROLYSER,
            MapColor.SNOW, 0);
    public static final DeferredBlock<MachineBlock> CHLOR_ALKALI_CELL = machine(Machine.CHLOR_ALKALI_CELL,
            MapColor.COLOR_LIGHT_GREEN, 0);
    public static final DeferredBlock<MachineBlock> POLYMER_REACTOR = machine(Machine.POLYMER_REACTOR,
            MapColor.COLOR_LIGHT_GRAY, 0);
    public static final DeferredBlock<MachineBlock> CRYSTAL_PULLER = machine(Machine.CRYSTAL_PULLER,
            MapColor.COLOR_LIGHT_GRAY, 7);
    public static final DeferredBlock<MachineBlock> WAFER_SAW = machine(Machine.WAFER_SAW, MapColor.METAL, 0);
    public static final DeferredBlock<MachineBlock> PCB_ETCHER = machine(Machine.PCB_ETCHER, MapColor.COLOR_GREEN, 0);
    public static final DeferredBlock<MachineBlock> BATTERY_ASSEMBLER = machine(Machine.BATTERY_ASSEMBLER,
            MapColor.COLOR_LIGHT_BLUE, 0);
    /** Every single-block electric machine, in tier order. */
    public static final List<DeferredBlock<MachineBlock>> MACHINES = List.of(ARC_FURNACE, ELECTROLYTIC_CELL,
            JAW_CRUSHER, INDUCTION_FURNACE, WIRE_DRAWING_MACHINE, FLOTATION_CELL, ROLLING_MILL, COIL_WINDER,
            CABLE_EXTRUDER, HYDROGEN_ELECTROLYSER, CHLOR_ALKALI_CELL, POLYMER_REACTOR, CRYSTAL_PULLER, WAFER_SAW,
            PCB_ETCHER, BATTERY_ASSEMBLER);

    // ---- Gas turbine station and large arc furnace ----
    public static final DeferredBlock<Block> COMPRESSOR_CASING = casing("compressor_casing", MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<Block> COMBUSTION_CHAMBER = casing("combustion_chamber", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<PortBlock> FUEL_INTAKE = BLOCKS.register("fuel_intake",
            () -> new PortBlock("fuel_intake", heavy(MapColor.COLOR_YELLOW), KVBlockEntities.FUEL_INTAKE));
    public static final DeferredBlock<PlantControllerBlock> GAS_TURBINE_CONTROLLER = controller(
            "gas_turbine_controller", 3, MapColor.COLOR_LIGHT_GRAY, KVBlockEntities.GAS_TURBINE);
    public static final DeferredBlock<Block> REFRACTORY_CASING = casing("refractory_casing", MapColor.TERRACOTTA_WHITE);
    public static final DeferredBlock<Block> GRAPHITE_ELECTRODE = casing("graphite_electrode", MapColor.COLOR_BLACK);
    public static final DeferredBlock<GeneratorTerminalBlock> FURNACE_TRANSFORMER = BLOCKS.register(
            "furnace_transformer", () -> new GeneratorTerminalBlock(heavy(MapColor.COLOR_GRAY).noOcclusion(),
                    "furnace_transformer"));
    public static final DeferredBlock<FurnaceControllerBlock> LARGE_ARC_FURNACE_CONTROLLER = BLOCKS.register(
            "large_arc_furnace_controller", () -> new FurnaceControllerBlock("large_arc_furnace_controller", 3,
                    heavy(MapColor.COLOR_GRAY).lightLevel(s -> s.getValue(PlantControllerBlock.FORMED) ? 4 : 0),
                    KVBlockEntities.LARGE_ARC_FURNACE));

    public static final DeferredBlock<io.github.grumpydrago.kilovolt.block.DrillingRigBlock> DRILLING_RIG =
            BLOCKS.register("drilling_rig", () -> new io.github.grumpydrago.kilovolt.block.DrillingRigBlock(
                    heavy(MapColor.COLOR_YELLOW).noOcclusion(), KVBlockEntities.DRILLING_RIG));

    public static final List<DeferredBlock<CableBlock>> CABLES =
            List.of(LIGHT_LV_CABLE, LIGHT_LV_TWIN_CABLE, STANDARD_LV_CABLE, STANDARD_LV_TWIN_CABLE, HEAVY_LV_CABLE,
                    MV_CABLE);

    private static DeferredBlock<InlineDeviceBlock> inline(String name, InlineDeviceBlock.Type type, MapColor color) {
        return inline(name, type, VoltageClass.LV, color);
    }

    private static DeferredBlock<InlineDeviceBlock> inline(String name, InlineDeviceBlock.Type type,
                                                           VoltageClass voltageClass, MapColor color) {
        return BLOCKS.register(name, () -> new InlineDeviceBlock(type, voltageClass, device().mapColor(color),
                KVBlockEntities.INLINE_DEVICE));
    }

    /** An ore: stone or deepslate hardness; experience dropped when mined without Silk Touch. */
    private static DeferredBlock<Block> ore(String name, boolean deepslate, int minXp, int maxXp) {
        return BLOCKS.register(name, () -> new net.minecraft.world.level.block.DropExperienceBlock(
                net.minecraft.util.valueproviders.UniformInt.of(minXp, maxXp), BlockBehaviour.Properties.of()
                .mapColor(deepslate ? MapColor.DEEPSLATE : MapColor.STONE)
                .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(deepslate ? 4.5f : 3f, 3f)
                .sound(deepslate ? SoundType.DEEPSLATE : SoundType.STONE)));
    }

    private static DeferredBlock<MachineBlock> machine(Machine machine, MapColor color, int light) {
        return BLOCKS.register(machine.block, () -> new MachineBlock(machine, heavy(color).noOcclusion()
                .lightLevel(s -> s.getValue(MachineBlock.ACTIVE) ? light : 0), KVBlockEntities.ELECTRIC_MACHINE));
    }

    private static DeferredBlock<Block> metal(String name, MapColor color) {
        return BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.of().mapColor(color)
                .strength(5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    }

    private static DeferredBlock<Block> casing(String name, MapColor color) {
        return BLOCKS.register(name, () -> new io.github.grumpydrago.kilovolt.block.PlantPartBlock(heavy(color)));
    }

    private static DeferredBlock<PlantControllerBlock> controller(String name, int lines, MapColor color,
                                                                  Supplier<? extends BlockEntityType<?>> type) {
        return BLOCKS.register(name, () -> new PlantControllerBlock(name, lines, heavy(color), type));
    }

    private static BlockBehaviour.Properties heavy(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(4f, 8f).sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    private static DeferredBlock<GeneratorBlock> generator(String name, GeneratorBlock.Kind kind,
                                                           BlockBehaviour.Properties properties,
                                                           Supplier<? extends BlockEntityType<?>> type) {
        return BLOCKS.register(name, () -> new GeneratorBlock(kind, properties, type));
    }

    private static DeferredBlock<BatteryBlock> battery(String name, BatteryChemistry chemistry, MapColor color) {
        return BLOCKS.register(name, () -> new BatteryBlock(chemistry, device().mapColor(color),
                KVBlockEntities.BATTERY));
    }

    private static DeferredBlock<ConnectorBlock> connector(String name, VoltageClass voltageClass, MapColor color) {
        return BLOCKS.register(name, () -> new ConnectorBlock(voltageClass, BlockBehaviour.Properties.of()
                .mapColor(color).strength(1f, 3f).sound(SoundType.STONE).noOcclusion(), KVBlockEntities.CONNECTOR));
    }

    private static DeferredBlock<TransformerBlock> transformer(String name, TransformerBlock.Kind kind) {
        return BLOCKS.register(name, () -> new TransformerBlock(kind, device().mapColor(MapColor.COLOR_GRAY)
                .strength(kind == TransformerBlock.Kind.POWER ? 5f : 3f, 6f).noOcclusion()
                .requiresCorrectToolForDrops(), KVBlockEntities.TRANSFORMER));
    }

    private static DeferredBlock<CableRouteBlock> route(String name, CableRouteBlock.Kind kind,
                                                       BlockBehaviour.Properties properties) {
        return BLOCKS.register(name, () -> new CableRouteBlock(kind, properties));
    }

    private static DeferredBlock<CableBlock> cable(CableSpec spec, int radius, MapColor color) {
        return BLOCKS.register(spec.id() + "_cable", () -> new CableBlock(spec, radius,
                BlockBehaviour.Properties.of().mapColor(color).strength(0.3f).sound(SoundType.WOOL).noOcclusion()
                        .dynamicShape()));
    }

    /** Light fittings: small, glassy, quick to take down. */
    private static BlockBehaviour.Properties light(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.5f).sound(SoundType.GLASS).noOcclusion();
    }

    /** Devices have modelled (not full-cube) shapes, so they must not hide their neighbours' faces. */
    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion();
    }

    private KVBlocks() {}
}
