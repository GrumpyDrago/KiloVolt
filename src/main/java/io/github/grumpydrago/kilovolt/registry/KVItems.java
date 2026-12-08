package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.item.CableBlockItem;
import io.github.grumpydrago.kilovolt.item.MultimeterItem;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import io.github.grumpydrago.kilovolt.item.WireCoilItem;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(KiloVolt.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KiloVolt.MOD_ID);

    public static final DeferredItem<CableBlockItem> LIGHT_LV_CABLE = ITEMS.register("light_lv_cable",
            () -> new CableBlockItem(KVBlocks.LIGHT_LV_CABLE.get(), new Item.Properties()));
    public static final DeferredItem<CableBlockItem> STANDARD_LV_CABLE = ITEMS.register("standard_lv_cable",
            () -> new CableBlockItem(KVBlocks.STANDARD_LV_CABLE.get(), new Item.Properties()));
    public static final DeferredItem<CableBlockItem> LIGHT_LV_TWIN_CABLE = ITEMS.register("light_lv_twin_cable",
            () -> new CableBlockItem(KVBlocks.LIGHT_LV_TWIN_CABLE.get(), new Item.Properties()));

    public static final DeferredItem<CableBlockItem> STANDARD_LV_TWIN_CABLE = ITEMS.register("standard_lv_twin_cable",
            () -> new CableBlockItem(KVBlocks.STANDARD_LV_TWIN_CABLE.get(), new Item.Properties()));

    public static final DeferredItem<CableBlockItem> HEAVY_LV_CABLE = ITEMS.register("heavy_lv_cable",
            () -> new CableBlockItem(KVBlocks.HEAVY_LV_CABLE.get(), new Item.Properties()));

    public static final DeferredItem<CableBlockItem> MV_CABLE = ITEMS.register("mv_cable",
            () -> new CableBlockItem(KVBlocks.MV_CABLE.get(), new Item.Properties()));

    public static final List<DeferredItem<CableBlockItem>> CABLE_ITEMS =
            List.of(LIGHT_LV_CABLE, LIGHT_LV_TWIN_CABLE, STANDARD_LV_CABLE, STANDARD_LV_TWIN_CABLE, HEAVY_LV_CABLE,
                    MV_CABLE);

    public static final DeferredItem<?> CREATIVE_GENERATOR = ITEMS.registerSimpleBlockItem(
            KVBlocks.CREATIVE_GENERATOR, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<?> RESISTIVE_HEATER = ITEMS.registerSimpleBlockItem(KVBlocks.RESISTIVE_HEATER);
    public static final DeferredItem<?> LV_CAPACITOR_BANK = ITEMS.registerSimpleBlockItem(KVBlocks.LV_CAPACITOR_BANK);
    public static final DeferredItem<?> MV_CAPACITOR_BANK = ITEMS.registerSimpleBlockItem(KVBlocks.MV_CAPACITOR_BANK);
    public static final DeferredItem<?> FE_OUTLET = ITEMS.registerSimpleBlockItem(KVBlocks.FE_OUTLET);
    public static final DeferredItem<?> FE_LOAD_BANK = ITEMS.registerSimpleBlockItem(
            KVBlocks.FE_LOAD_BANK, new Item.Properties().rarity(Rarity.EPIC));

    public static final DeferredItem<?> CABLE_TRAY = ITEMS.registerSimpleBlockItem(KVBlocks.CABLE_TRAY);
    public static final DeferredItem<?> CABLE_TRENCH = ITEMS.registerSimpleBlockItem(KVBlocks.CABLE_TRENCH);
    public static final DeferredItem<?> CATWALK = ITEMS.registerSimpleBlockItem(KVBlocks.CATWALK);
    public static final DeferredItem<?> CONDUIT = ITEMS.registerSimpleBlockItem(KVBlocks.CONDUIT);
    public static final DeferredItem<?> JUNCTION_BOX = ITEMS.registerSimpleBlockItem(KVBlocks.JUNCTION_BOX);
    public static final DeferredItem<?> UTILITY_POLE = ITEMS.registerSimpleBlockItem(KVBlocks.UTILITY_POLE);
    public static final DeferredItem<?> LV_WIRE_CONNECTOR = ITEMS.registerSimpleBlockItem(KVBlocks.LV_WIRE_CONNECTOR);
    public static final DeferredItem<WireCoilItem> LV_AERIAL_CABLE = ITEMS.register("lv_aerial_cable",
            () -> new WireCoilItem(Cables.LV_OVERHEAD, new Item.Properties()));
    public static final DeferredItem<Item> PORCELAIN_INSULATOR = ITEMS.registerSimpleItem("porcelain_insulator");

    public static final DeferredItem<ProtectionItem> CIRCUIT_BREAKER = ITEMS.register("circuit_breaker",
            () -> new ProtectionItem(KVBlocks.CIRCUIT_BREAKER.get(), false, new Item.Properties()));
    public static final DeferredItem<ProtectionItem> FUSE = ITEMS.register("fuse",
            () -> new ProtectionItem(KVBlocks.FUSE.get(), true, new Item.Properties()));
    public static final DeferredItem<?> ISOLATOR_SWITCH = ITEMS.registerSimpleBlockItem(KVBlocks.ISOLATOR_SWITCH);
    public static final DeferredItem<?> CONTACTOR = ITEMS.registerSimpleBlockItem(KVBlocks.CONTACTOR);
    public static final DeferredItem<?> ENERGY_METER = ITEMS.registerSimpleBlockItem(KVBlocks.ENERGY_METER);
    public static final DeferredItem<?> DISTRIBUTION_BOARD = ITEMS.registerSimpleBlockItem(KVBlocks.DISTRIBUTION_BOARD);
    public static final DeferredItem<?> LAMP = ITEMS.registerSimpleBlockItem(KVBlocks.LAMP);
    public static final DeferredItem<?> LIGHT_FITTING = ITEMS.registerSimpleBlockItem(KVBlocks.LIGHT_FITTING);
    public static final DeferredItem<?> FLUORESCENT_BATTEN = ITEMS.registerSimpleBlockItem(KVBlocks.FLUORESCENT_BATTEN);
    public static final DeferredItem<?> FLOODLIGHT = ITEMS.registerSimpleBlockItem(KVBlocks.FLOODLIGHT);
    public static final DeferredItem<?> STREET_LIGHT = ITEMS.registerSimpleBlockItem(KVBlocks.STREET_LIGHT);
    public static final DeferredItem<?> EMERGENCY_LIGHT = ITEMS.registerSimpleBlockItem(KVBlocks.EMERGENCY_LIGHT);
    public static final DeferredItem<?> LIGHT_SWITCH = ITEMS.registerSimpleBlockItem(KVBlocks.LIGHT_SWITCH);
    public static final DeferredItem<?> PHOTOCELL_SWITCH = ITEMS.registerSimpleBlockItem(KVBlocks.PHOTOCELL_SWITCH);
    public static final DeferredItem<?> POLE_RECLOSER = ITEMS.registerSimpleBlockItem(KVBlocks.POLE_RECLOSER);
    public static final DeferredItem<?> DROPOUT_FUSE = ITEMS.registerSimpleBlockItem(KVBlocks.DROPOUT_FUSE);
    public static final DeferredItem<?> FAULT_INDICATOR = ITEMS.registerSimpleBlockItem(KVBlocks.FAULT_INDICATOR);
    /** One item per lamp type. */
    public static final java.util.Map<io.github.grumpydrago.kilovolt.sim.lighting.Bulb,
            DeferredItem<io.github.grumpydrago.kilovolt.item.BulbItem>> BULBS = bulbs();

    private static java.util.Map<io.github.grumpydrago.kilovolt.sim.lighting.Bulb,
            DeferredItem<io.github.grumpydrago.kilovolt.item.BulbItem>> bulbs() {
        var map = new java.util.EnumMap<io.github.grumpydrago.kilovolt.sim.lighting.Bulb,
                DeferredItem<io.github.grumpydrago.kilovolt.item.BulbItem>>(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.class);
        for (var b : io.github.grumpydrago.kilovolt.sim.lighting.Bulb.values()) {
            map.put(b, ITEMS.register(b.id(), () -> new io.github.grumpydrago.kilovolt.item.BulbItem(b,
                    new Item.Properties().stacksTo(16))));
        }
        return java.util.Collections.unmodifiableMap(map);
    }

    public static io.github.grumpydrago.kilovolt.item.BulbItem bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb b) {
        return BULBS.get(b).get();
    }

    // ---- Phase 5 ----
    public static final DeferredItem<?> MV_INSULATOR = ITEMS.registerSimpleBlockItem(KVBlocks.MV_INSULATOR);
    public static final DeferredItem<?> HV_INSULATOR = ITEMS.registerSimpleBlockItem(KVBlocks.HV_INSULATOR);
    public static final DeferredItem<WireCoilItem> MV_OVERHEAD_LINE = ITEMS.register("mv_overhead_line",
            () -> new WireCoilItem(Cables.MV, new Item.Properties()));
    public static final DeferredItem<WireCoilItem> HV_OVERHEAD_LINE = ITEMS.register("hv_overhead_line",
            () -> new WireCoilItem(Cables.HV, new Item.Properties()));
    public static final List<DeferredItem<WireCoilItem>> WIRE_COILS =
            List.of(LV_AERIAL_CABLE, MV_OVERHEAD_LINE, HV_OVERHEAD_LINE);
    public static final DeferredItem<?> POLE_TRANSFORMER = ITEMS.registerSimpleBlockItem(KVBlocks.POLE_TRANSFORMER);
    public static final DeferredItem<?> PAD_TRANSFORMER = ITEMS.registerSimpleBlockItem(KVBlocks.PAD_TRANSFORMER);
    public static final DeferredItem<?> POWER_TRANSFORMER = ITEMS.registerSimpleBlockItem(
            KVBlocks.POWER_TRANSFORMER, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<ProtectionItem> MV_CIRCUIT_BREAKER = ITEMS.register("mv_circuit_breaker",
            () -> new ProtectionItem(KVBlocks.MV_CIRCUIT_BREAKER.get(), false, true, new Item.Properties()));
    public static final DeferredItem<?> MV_DISCONNECTOR = ITEMS.registerSimpleBlockItem(KVBlocks.MV_DISCONNECTOR);
    public static final DeferredItem<?> FREQUENCY_RELAY = ITEMS.registerSimpleBlockItem(KVBlocks.FREQUENCY_RELAY);
    public static final DeferredItem<?> MV_FREQUENCY_RELAY = ITEMS.registerSimpleBlockItem(KVBlocks.MV_FREQUENCY_RELAY);
    public static final DeferredItem<?> GRID_MONITOR = ITEMS.registerSimpleBlockItem(KVBlocks.GRID_MONITOR);
    public static final DeferredItem<?> RCD = ITEMS.registerSimpleBlockItem(KVBlocks.RCD);
    public static final DeferredItem<?> SURGE_ARRESTER = ITEMS.registerSimpleBlockItem(KVBlocks.SURGE_ARRESTER);
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.PadlockItem> PADLOCK = ITEMS.register(
            "lockout_padlock", () -> new io.github.grumpydrago.kilovolt.item.PadlockItem(new Item.Properties()
                    .stacksTo(16)));
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem> CLASS_0_GLOVES =
            ITEMS.register("class_0_gloves", () -> new io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem(0,
                    1_000, new Item.Properties().durability(64)));
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem> CLASS_2_GLOVES =
            ITEMS.register("class_2_gloves", () -> new io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem(2,
                    17_000, new Item.Properties().durability(64)));
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem> ARC_FLASH_HOOD =
            arcRated("arc_flash_hood", net.minecraft.world.item.ArmorItem.Type.HELMET, 3);
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem> ARC_FLASH_JACKET =
            arcRated("arc_flash_jacket", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 3);
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem> ARC_FLASH_TROUSERS =
            arcRated("arc_flash_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 1.5);
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem> ARC_FLASH_BOOTS =
            arcRated("arc_flash_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS, 0.5);

    private static DeferredItem<io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem> arcRated(String name,
            net.minecraft.world.item.ArmorItem.Type type, double cal) {
        return ITEMS.register(name, () -> new io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem(
                KVArmorMaterials.ARC_FLASH, type, cal, new Item.Properties().durability(type.getDurability(12))));
    }
    public static final DeferredItem<ProtectionItem> HV_CIRCUIT_BREAKER = ITEMS.register("hv_circuit_breaker",
            () -> new ProtectionItem(KVBlocks.HV_CIRCUIT_BREAKER.get(), false, true, new Item.Properties()));
    public static final DeferredItem<?> HV_DISCONNECTOR = ITEMS.registerSimpleBlockItem(KVBlocks.HV_DISCONNECTOR);
    public static final DeferredItem<?> LATTICE_MAST = ITEMS.registerSimpleBlockItem(KVBlocks.LATTICE_MAST);
    public static final DeferredItem<?> TOWER_CROSSARM = ITEMS.registerSimpleBlockItem(KVBlocks.TOWER_CROSSARM);

    // ---- Phase 6 ----
    public static final DeferredItem<?> LEAD_ACID_BATTERY = ITEMS.registerSimpleBlockItem(KVBlocks.LEAD_ACID_BATTERY);
    public static final DeferredItem<?> NICKEL_IRON_BATTERY = ITEMS.registerSimpleBlockItem(KVBlocks.NICKEL_IRON_BATTERY);
    public static final DeferredItem<?> LFP_BATTERY = ITEMS.registerSimpleBlockItem(KVBlocks.LFP_BATTERY);
    public static final DeferredItem<?> HYBRID_INVERTER = ITEMS.registerSimpleBlockItem(KVBlocks.HYBRID_INVERTER);
    public static final DeferredItem<?> GRID_TIE_INVERTER = ITEMS.registerSimpleBlockItem(KVBlocks.GRID_TIE_INVERTER);
    public static final DeferredItem<?> UPS = ITEMS.registerSimpleBlockItem(KVBlocks.UPS);
    public static final DeferredItem<?> AUTOMATIC_TRANSFER_SWITCH =
            ITEMS.registerSimpleBlockItem(KVBlocks.AUTOMATIC_TRANSFER_SWITCH);

    // ---- Phase 7 ----
    public static final DeferredItem<?> SOLAR_PANEL = ITEMS.registerSimpleBlockItem(KVBlocks.SOLAR_PANEL);
    public static final DeferredItem<?> SOLAR_INVERTER = ITEMS.registerSimpleBlockItem(KVBlocks.SOLAR_INVERTER);
    public static final DeferredItem<?> CHARGE_CONTROLLER = ITEMS.registerSimpleBlockItem(KVBlocks.CHARGE_CONTROLLER);
    public static final DeferredItem<?> WIND_TURBINE = ITEMS.registerSimpleBlockItem(KVBlocks.WIND_TURBINE);
    public static final DeferredItem<?> MICRO_HYDRO_TURBINE = ITEMS.registerSimpleBlockItem(KVBlocks.MICRO_HYDRO_TURBINE);
    public static final DeferredItem<?> GEOTHERMAL_GENERATOR = ITEMS.registerSimpleBlockItem(KVBlocks.GEOTHERMAL_GENERATOR);
    public static final DeferredItem<?> BIOMASS_GENERATOR = ITEMS.registerSimpleBlockItem(KVBlocks.BIOMASS_GENERATOR);
    public static final DeferredItem<?> DIESEL_GENERATOR = ITEMS.registerSimpleBlockItem(KVBlocks.DIESEL_GENERATOR);
    public static final DeferredItem<?> FUEL_CELL = ITEMS.registerSimpleBlockItem(KVBlocks.FUEL_CELL);

    // ---- Phase 8 ----
    public static final DeferredItem<?> BOILER_CASING = ITEMS.registerSimpleBlockItem(KVBlocks.BOILER_CASING);
    public static final DeferredItem<?> TURBINE_CASING = ITEMS.registerSimpleBlockItem(KVBlocks.TURBINE_CASING);
    public static final DeferredItem<?> FIREBOX_HATCH = ITEMS.registerSimpleBlockItem(KVBlocks.FIREBOX_HATCH);
    public static final DeferredItem<?> WATER_INTAKE = ITEMS.registerSimpleBlockItem(KVBlocks.WATER_INTAKE);
    public static final DeferredItem<?> GENERATOR_TERMINAL = ITEMS.registerSimpleBlockItem(KVBlocks.GENERATOR_TERMINAL);
    public static final DeferredItem<?> STEAM_PLANT_CONTROLLER = ITEMS.registerSimpleBlockItem(KVBlocks.STEAM_PLANT_CONTROLLER);
    public static final DeferredItem<?> HYDRO_CASING = ITEMS.registerSimpleBlockItem(KVBlocks.HYDRO_CASING);
    public static final DeferredItem<?> PENSTOCK_INTAKE = ITEMS.registerSimpleBlockItem(KVBlocks.PENSTOCK_INTAKE);
    public static final DeferredItem<?> HYDRO_PLANT_CONTROLLER = ITEMS.registerSimpleBlockItem(KVBlocks.HYDRO_PLANT_CONTROLLER);
    public static final DeferredItem<?> PUMPED_STORAGE_CONTROLLER = ITEMS.registerSimpleBlockItem(KVBlocks.PUMPED_STORAGE_CONTROLLER);
    public static final DeferredItem<?> WIND_TOWER = ITEMS.registerSimpleBlockItem(KVBlocks.WIND_TOWER);
    public static final DeferredItem<?> WIND_NACELLE = ITEMS.registerSimpleBlockItem(KVBlocks.WIND_NACELLE);
    public static final DeferredItem<?> BESS_RACK = ITEMS.registerSimpleBlockItem(KVBlocks.BESS_RACK);
    public static final DeferredItem<?> BESS_CONTROLLER = ITEMS.registerSimpleBlockItem(KVBlocks.BESS_CONTROLLER);

    // ---- Phase 12: materials ----
    public static final DeferredItem<Item> BAUXITE = ITEMS.registerSimpleItem("bauxite");
    public static final DeferredItem<Item> RAW_LEAD = ITEMS.registerSimpleItem("raw_lead");
    public static final DeferredItem<Item> RAW_NICKEL = ITEMS.registerSimpleItem("raw_nickel");
    public static final DeferredItem<Item> SPODUMENE = ITEMS.registerSimpleItem("spodumene");
    public static final DeferredItem<Item> ALUMINA = ITEMS.registerSimpleItem("alumina");
    public static final DeferredItem<Item> ALUMINIUM_INGOT = ITEMS.registerSimpleItem("aluminium_ingot");
    public static final DeferredItem<Item> LEAD_INGOT = ITEMS.registerSimpleItem("lead_ingot");
    public static final DeferredItem<Item> NICKEL_INGOT = ITEMS.registerSimpleItem("nickel_ingot");
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");
    public static final DeferredItem<Item> LITHIUM_CARBONATE = ITEMS.registerSimpleItem("lithium_carbonate");
    public static final DeferredItem<Item> SILICON = ITEMS.registerSimpleItem("silicon");
    public static final DeferredItem<Item> ELECTRICAL_STEEL = ITEMS.registerSimpleItem("electrical_steel");
    public static final DeferredItem<Item> COPPER_COIL = ITEMS.registerSimpleItem("copper_coil");
    public static final DeferredItem<Item> CIRCUIT_BOARD = ITEMS.registerSimpleItem("circuit_board");
    public static final List<DeferredItem<Item>> MATERIALS = List.of(BAUXITE, RAW_LEAD, RAW_NICKEL, SPODUMENE,
            ALUMINA, ALUMINIUM_INGOT, LEAD_INGOT, NICKEL_INGOT, STEEL_INGOT, LITHIUM_CARBONATE, SILICON,
            ELECTRICAL_STEEL, COPPER_COIL, CIRCUIT_BOARD);

    public static final DeferredItem<?> BAUXITE_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.BAUXITE_ORE);
    public static final DeferredItem<?> DEEPSLATE_BAUXITE_ORE =
            ITEMS.registerSimpleBlockItem(KVBlocks.DEEPSLATE_BAUXITE_ORE);
    public static final DeferredItem<?> GALENA_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.GALENA_ORE);
    public static final DeferredItem<?> DEEPSLATE_GALENA_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.DEEPSLATE_GALENA_ORE);
    public static final DeferredItem<?> NICKEL_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.NICKEL_ORE);
    public static final DeferredItem<?> DEEPSLATE_NICKEL_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.DEEPSLATE_NICKEL_ORE);
    public static final DeferredItem<?> SPODUMENE_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.SPODUMENE_ORE);
    public static final DeferredItem<?> DEEPSLATE_SPODUMENE_ORE =
            ITEMS.registerSimpleBlockItem(KVBlocks.DEEPSLATE_SPODUMENE_ORE);
    public static final DeferredItem<?> ALUMINIUM_BLOCK = ITEMS.registerSimpleBlockItem(KVBlocks.ALUMINIUM_BLOCK);
    public static final DeferredItem<?> LEAD_BLOCK = ITEMS.registerSimpleBlockItem(KVBlocks.LEAD_BLOCK);
    public static final DeferredItem<?> NICKEL_BLOCK = ITEMS.registerSimpleBlockItem(KVBlocks.NICKEL_BLOCK);
    public static final DeferredItem<?> STEEL_BLOCK = ITEMS.registerSimpleBlockItem(KVBlocks.STEEL_BLOCK);
    public static final DeferredItem<?> ARC_FURNACE = ITEMS.registerSimpleBlockItem(KVBlocks.ARC_FURNACE);
    public static final DeferredItem<?> ELECTROLYTIC_CELL = ITEMS.registerSimpleBlockItem(KVBlocks.ELECTROLYTIC_CELL);

    // ---- Processing machines and their materials ----
    public static final DeferredItem<?> JAW_CRUSHER = ITEMS.registerSimpleBlockItem(KVBlocks.JAW_CRUSHER);
    public static final DeferredItem<?> INDUCTION_FURNACE = ITEMS.registerSimpleBlockItem(KVBlocks.INDUCTION_FURNACE);
    public static final DeferredItem<?> WIRE_DRAWING_MACHINE =
            ITEMS.registerSimpleBlockItem(KVBlocks.WIRE_DRAWING_MACHINE);
    public static final DeferredItem<?> ELECTRIC_PUMP = ITEMS.registerSimpleBlockItem(KVBlocks.ELECTRIC_PUMP);
    public static final DeferredItem<?> DRILLING_RIG = ITEMS.registerSimpleBlockItem(KVBlocks.DRILLING_RIG,
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.DrillBitItem> STEEL_DRILL_BIT = ITEMS.register(
            "steel_drill_bit", () -> new io.github.grumpydrago.kilovolt.item.DrillBitItem(
                    io.github.grumpydrago.kilovolt.item.DrillBitItem.Grade.STEEL, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.DrillBitItem> DIAMOND_DRILL_BIT = ITEMS.register(
            "diamond_drill_bit", () -> new io.github.grumpydrago.kilovolt.item.DrillBitItem(
                    io.github.grumpydrago.kilovolt.item.DrillBitItem.Grade.DIAMOND, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<?> FLOTATION_CELL = ITEMS.registerSimpleBlockItem(KVBlocks.FLOTATION_CELL);
    public static final DeferredItem<?> ROLLING_MILL = ITEMS.registerSimpleBlockItem(KVBlocks.ROLLING_MILL);
    public static final DeferredItem<?> COIL_WINDER = ITEMS.registerSimpleBlockItem(KVBlocks.COIL_WINDER);
    public static final DeferredItem<?> CABLE_EXTRUDER = ITEMS.registerSimpleBlockItem(KVBlocks.CABLE_EXTRUDER);
    public static final DeferredItem<?> HYDROGEN_ELECTROLYSER =
            ITEMS.registerSimpleBlockItem(KVBlocks.HYDROGEN_ELECTROLYSER);
    public static final DeferredItem<?> CHLOR_ALKALI_CELL = ITEMS.registerSimpleBlockItem(KVBlocks.CHLOR_ALKALI_CELL);
    public static final DeferredItem<?> POLYMER_REACTOR = ITEMS.registerSimpleBlockItem(KVBlocks.POLYMER_REACTOR);
    public static final DeferredItem<?> CRYSTAL_PULLER = ITEMS.registerSimpleBlockItem(KVBlocks.CRYSTAL_PULLER);
    public static final DeferredItem<?> WAFER_SAW = ITEMS.registerSimpleBlockItem(KVBlocks.WAFER_SAW);
    public static final DeferredItem<?> PCB_ETCHER = ITEMS.registerSimpleBlockItem(KVBlocks.PCB_ETCHER);
    public static final DeferredItem<?> BATTERY_ASSEMBLER = ITEMS.registerSimpleBlockItem(KVBlocks.BATTERY_ASSEMBLER);
    public static final DeferredItem<?> ROCK_SALT_ORE = ITEMS.registerSimpleBlockItem(KVBlocks.ROCK_SALT_ORE);
    public static final DeferredItem<?> COMPRESSOR_CASING = ITEMS.registerSimpleBlockItem(KVBlocks.COMPRESSOR_CASING);
    public static final DeferredItem<?> COMBUSTION_CHAMBER = ITEMS.registerSimpleBlockItem(KVBlocks.COMBUSTION_CHAMBER);
    public static final DeferredItem<?> FUEL_INTAKE = ITEMS.registerSimpleBlockItem(KVBlocks.FUEL_INTAKE);
    public static final DeferredItem<?> GAS_TURBINE_CONTROLLER =
            ITEMS.registerSimpleBlockItem(KVBlocks.GAS_TURBINE_CONTROLLER);
    public static final DeferredItem<?> REFRACTORY_CASING = ITEMS.registerSimpleBlockItem(KVBlocks.REFRACTORY_CASING);
    public static final DeferredItem<?> GRAPHITE_ELECTRODE = ITEMS.registerSimpleBlockItem(KVBlocks.GRAPHITE_ELECTRODE);
    public static final DeferredItem<?> FURNACE_TRANSFORMER =
            ITEMS.registerSimpleBlockItem(KVBlocks.FURNACE_TRANSFORMER);
    public static final DeferredItem<?> LARGE_ARC_FURNACE_CONTROLLER =
            ITEMS.registerSimpleBlockItem(KVBlocks.LARGE_ARC_FURNACE_CONTROLLER, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<Item> CRUSHED_IRON_ORE = ITEMS.registerSimpleItem("crushed_iron_ore");
    public static final DeferredItem<Item> CRUSHED_COPPER_ORE = ITEMS.registerSimpleItem("crushed_copper_ore");
    public static final DeferredItem<Item> CRUSHED_GOLD_ORE = ITEMS.registerSimpleItem("crushed_gold_ore");
    public static final DeferredItem<Item> CRUSHED_LEAD_ORE = ITEMS.registerSimpleItem("crushed_lead_ore");
    public static final DeferredItem<Item> CRUSHED_NICKEL_ORE = ITEMS.registerSimpleItem("crushed_nickel_ore");
    public static final DeferredItem<Item> IRON_CONCENTRATE = ITEMS.registerSimpleItem("iron_concentrate");
    public static final DeferredItem<Item> COPPER_CONCENTRATE = ITEMS.registerSimpleItem("copper_concentrate");
    public static final DeferredItem<Item> GOLD_CONCENTRATE = ITEMS.registerSimpleItem("gold_concentrate");
    public static final DeferredItem<Item> LEAD_CONCENTRATE = ITEMS.registerSimpleItem("lead_concentrate");
    public static final DeferredItem<Item> NICKEL_CONCENTRATE = ITEMS.registerSimpleItem("nickel_concentrate");
    public static final DeferredItem<Item> SULFUR = ITEMS.registerSimpleItem("sulfur");
    public static final DeferredItem<Item> SALT = ITEMS.registerSimpleItem("salt");
    public static final DeferredItem<Item> QUICKLIME = ITEMS.registerSimpleItem("quicklime");
    public static final DeferredItem<Item> CALCIUM_CARBIDE = ITEMS.registerSimpleItem("calcium_carbide");
    public static final DeferredItem<Item> CAUSTIC_SODA = ITEMS.registerSimpleItem("caustic_soda");
    public static final DeferredItem<Item> LATEX = ITEMS.registerSimpleItem("latex");
    public static final DeferredItem<Item> RUBBER = ITEMS.registerSimpleItem("rubber");
    public static final DeferredItem<Item> PVC = ITEMS.registerSimpleItem("pvc");
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire");
    public static final DeferredItem<Item> ALUMINIUM_WIRE = ITEMS.registerSimpleItem("aluminium_wire");
    public static final DeferredItem<Item> STEEL_SHEET = ITEMS.registerSimpleItem("steel_sheet");
    public static final DeferredItem<Item> COPPER_SHEET = ITEMS.registerSimpleItem("copper_sheet");
    public static final DeferredItem<Item> ALUMINIUM_SHEET = ITEMS.registerSimpleItem("aluminium_sheet");
    public static final DeferredItem<Item> LEAD_SHEET = ITEMS.registerSimpleItem("lead_sheet");
    public static final DeferredItem<Item> LAMINATION = ITEMS.registerSimpleItem("lamination");
    public static final DeferredItem<Item> TRANSFORMER_CORE = ITEMS.registerSimpleItem("transformer_core");
    public static final DeferredItem<Item> SILICON_BOULE = ITEMS.registerSimpleItem("silicon_boule");
    public static final DeferredItem<Item> SILICON_WAFER = ITEMS.registerSimpleItem("silicon_wafer");
    public static final DeferredItem<Item> SOLAR_CELL = ITEMS.registerSimpleItem("solar_cell");
    public static final DeferredItem<Item> ADVANCED_CIRCUIT_BOARD = ITEMS.registerSimpleItem("advanced_circuit_board",
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> LFP_CELL = ITEMS.registerSimpleItem("lfp_cell");
    public static final List<DeferredItem<Item>> PROCESSED = List.of(CRUSHED_IRON_ORE, CRUSHED_COPPER_ORE,
            CRUSHED_GOLD_ORE, CRUSHED_LEAD_ORE, CRUSHED_NICKEL_ORE, IRON_CONCENTRATE, COPPER_CONCENTRATE,
            GOLD_CONCENTRATE, LEAD_CONCENTRATE, NICKEL_CONCENTRATE, SULFUR, SALT, QUICKLIME, CALCIUM_CARBIDE,
            CAUSTIC_SODA, LATEX, RUBBER, PVC, COPPER_WIRE, ALUMINIUM_WIRE, STEEL_SHEET, COPPER_SHEET, ALUMINIUM_SHEET,
            LEAD_SHEET, LAMINATION, TRANSFORMER_CORE, SILICON_BOULE, SILICON_WAFER, SOLAR_CELL,
            ADVANCED_CIRCUIT_BOARD, LFP_CELL);

    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE = upgrade(UpgradeItem.Kind.SPEED);
    public static final DeferredItem<UpgradeItem> EFFICIENCY_UPGRADE = upgrade(UpgradeItem.Kind.EFFICIENCY);
    public static final DeferredItem<UpgradeItem> YIELD_UPGRADE = upgrade(UpgradeItem.Kind.YIELD);
    public static final DeferredItem<UpgradeItem> SOFT_STARTER = ITEMS.register("soft_starter",
            () -> new UpgradeItem(UpgradeItem.Kind.SOFT_STARTER, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<UpgradeItem> POWER_FACTOR_CORRECTOR = ITEMS.register("power_factor_corrector",
            () -> new UpgradeItem(UpgradeItem.Kind.POWER_FACTOR, new Item.Properties().stacksTo(16)));
    public static final List<DeferredItem<UpgradeItem>> UPGRADES = List.of(SPEED_UPGRADE, EFFICIENCY_UPGRADE,
            YIELD_UPGRADE, SOFT_STARTER, POWER_FACTOR_CORRECTOR);

    private static DeferredItem<UpgradeItem> upgrade(UpgradeItem.Kind kind) {
        return ITEMS.register(kind.id() + "_upgrade", () -> new UpgradeItem(kind, new Item.Properties().stacksTo(16)));
    }

    public static final DeferredItem<io.github.grumpydrago.kilovolt.item.WireCuttersItem> WIRE_CUTTERS =
            ITEMS.register("wire_cutters", () -> new io.github.grumpydrago.kilovolt.item.WireCuttersItem(
                    new Item.Properties().durability(238)));

    public static final DeferredItem<MultimeterItem> MULTIMETER = ITEMS.register("multimeter",
            () -> new MultimeterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.kilovolt"))
                    .icon(() -> new ItemStack(MULTIMETER.get()))
                    .displayItems((params, output) -> ITEMS.getEntries().forEach(e -> {
                        output.accept(e.get());
                        if (e.get() == CIRCUIT_BREAKER.get()) { // and its single-pole version
                            output.accept(singlePoleBreaker(1));
                        }
                    }))
                    .build());

    /** {@code count} single-pole circuit breakers (16 A B). */
    public static ItemStack singlePoleBreaker(int count) {
        ItemStack stack = new ItemStack(CIRCUIT_BREAKER.get(), count);
        stack.set(KVDataComponents.PROTECTION.get(), io.github.grumpydrago.kilovolt.grid.ProtectionSpec.DEFAULT_SINGLE_POLE);
        return stack;
    }

    private KVItems() {}
}
