package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.Items;

/**
 * Placeholder recipes using vanilla items. Phase 12 replaces dried kelp "insulation" with rubber/PVC
 * and adds wire drawing.
 */
final class KVRecipes extends RecipeProvider {
    KVRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void buildRecipes(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LIGHT_LV_CABLE.get(), 8)
                .pattern("KKK").pattern("CCC").pattern("KKK")
                .define('K', Items.DRIED_KELP).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.STANDARD_LV_CABLE.get(), 4)
                .pattern("KCK").pattern("KCK").pattern("KCK")
                .define('K', Items.DRIED_KELP).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HEAVY_LV_CABLE.get(), 2)
                .pattern("KKK").pattern("KBK").pattern("KKK")
                .define('K', Items.DRIED_KELP).define('B', Items.COPPER_BLOCK)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.MULTIMETER.get())
                .pattern(" G ").pattern("IRI").pattern("ICI")
                .define('G', Items.GLASS_PANE).define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.RESISTIVE_HEATER.get())
                .pattern("III").pattern("RCR").pattern("III")
                .define('I', Items.IRON_INGOT).define('R', Items.REDSTONE).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FE_OUTLET.get())
                .pattern("ICI").pattern("RSR").pattern("ICI")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .define('R', Items.REDSTONE).define('S', KVItems.STANDARD_LV_CABLE.get())
                .unlockedBy("has_cable", has(KVItems.STANDARD_LV_CABLE.get())).save(out);

        // ---- Phase 3: routes and overhead lines ----
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, KVItems.PORCELAIN_INSULATOR.get(), 2)
                .requires(Items.CLAY_BALL).requires(Items.CLAY_BALL).requires(Items.BONE_MEAL).requires(Items.FLINT)
                .unlockedBy("has_clay", has(Items.CLAY_BALL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LV_WIRE_CONNECTOR.get(), 2)
                .pattern("P").pattern("I")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('I', Items.IRON_INGOT)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LV_AERIAL_CABLE.get(), 16)
                .pattern("III").pattern("KKK")
                .define('I', Items.IRON_INGOT).define('K', Items.DRIED_KELP)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.UTILITY_POLE.get(), 3)
                .pattern("L").pattern("L").pattern("L")
                .define('L', Items.STRIPPED_SPRUCE_LOG)
                .unlockedBy("has_log", has(Items.STRIPPED_SPRUCE_LOG)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CABLE_TRAY.get(), 8)
                .pattern("I I").pattern("III")
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CATWALK.get(), 4)
                .pattern("BBB").pattern("TTT")
                .define('B', Items.IRON_BARS).define('T', KVItems.CABLE_TRAY.get())
                .unlockedBy("has_tray", has(KVItems.CABLE_TRAY.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CABLE_TRENCH.get(), 4)
                .pattern("S S").pattern("SSS")
                .define('S', Items.SMOOTH_STONE)
                .unlockedBy("has_stone", has(Items.SMOOTH_STONE)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CONDUIT.get(), 8)
                .pattern("III").pattern("   ").pattern("III")
                .define('I', Items.IRON_NUGGET)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.JUNCTION_BOX.get(), 2)
                .pattern("III").pattern("CTC").pattern("III")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .define('T', KVItems.CABLE_TRAY.get())
                .unlockedBy("has_tray", has(KVItems.CABLE_TRAY.get())).save(out);

        // ---- Phase 4: distribution and protection ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CIRCUIT_BREAKER.get(), 2)
                .pattern("SLS").pattern("CRC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER)
                .define('C', Items.COPPER_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FUSE.get(), 4)
                .pattern("P").pattern("C").pattern("P")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ISOLATOR_SWITCH.get())
                .pattern("SLS").pattern("CIC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER)
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CONTACTOR.get())
                .pattern("IRI").pattern("CPC")
                .define('I', Items.IRON_INGOT).define('R', Items.REDSTONE)
                .define('C', Items.COPPER_INGOT).define('P', Items.PISTON)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ENERGY_METER.get())
                .pattern("IGI").pattern("CKC")
                .define('I', Items.IRON_INGOT).define('G', Items.GLASS_PANE)
                .define('C', Items.COPPER_INGOT).define('K', Items.CLOCK)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.DISTRIBUTION_BOARD.get())
                .pattern("III").pattern("C C").pattern("III")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LAMP.get(), 2)
                .pattern("GTG").pattern(" C ")
                .define('G', Items.GLASS).define('T', Items.GLOWSTONE_DUST).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        // ---- Phase 5: transformers and transmission ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_CABLE.get(), 4)
                .pattern("KDK").pattern("CIC").pattern("KDK")
                .define('K', Items.DRIED_KELP).define('D', Items.RED_DYE)
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_OVERHEAD_LINE.get(), 16)
                .pattern("III").pattern("CCC")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_OVERHEAD_LINE.get(), 16)
                .pattern("III").pattern("III").pattern("CCC")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_INSULATOR.get(), 2)
                .pattern("P").pattern("P").pattern("I")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('I', Items.IRON_INGOT)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_INSULATOR.get())
                .pattern("M").pattern("M").pattern("I")
                .define('M', KVItems.MV_INSULATOR.get()).define('I', Items.IRON_INGOT)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.POLE_TRANSFORMER.get())
                .pattern(" M ").pattern("CBC").pattern("III")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', Items.COPPER_INGOT)
                .define('B', Items.IRON_BLOCK).define('I', Items.IRON_INGOT)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.PAD_TRANSFORMER.get())
                .pattern("IMI").pattern("CBC").pattern("III")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', Items.COPPER_BLOCK)
                .define('B', Items.IRON_BLOCK).define('I', Items.IRON_INGOT)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.POWER_TRANSFORMER.get())
                .pattern("HHH").pattern("CPC").pattern("BBB")
                .define('H', KVItems.HV_INSULATOR.get()).define('C', Items.COPPER_BLOCK)
                .define('P', KVItems.PAD_TRANSFORMER.get()).define('B', Items.IRON_BLOCK)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_CIRCUIT_BREAKER.get())
                .pattern("MLM").pattern("IRI")
                .define('M', KVItems.MV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Items.IRON_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FREQUENCY_RELAY.get())
                .pattern("IKI").pattern("CBC")
                .define('I', Items.IRON_INGOT).define('K', Items.CLOCK)
                .define('C', Items.COPPER_INGOT).define('B', KVItems.CIRCUIT_BREAKER.get())
                .unlockedBy("has_breaker", has(KVItems.CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_FREQUENCY_RELAY.get())
                .pattern("K").pattern("B")
                .define('K', Items.CLOCK).define('B', KVItems.MV_CIRCUIT_BREAKER.get())
                .unlockedBy("has_mv_breaker", has(KVItems.MV_CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.RCD.get())
                .pattern("IRI").pattern("CBC")
                .define('I', Items.IRON_INGOT).define('R', Items.REDSTONE).define('C', Items.COPPER_INGOT)
                .define('B', KVItems.CIRCUIT_BREAKER.get())
                .unlockedBy("has_breaker", has(KVItems.CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SURGE_ARRESTER.get())
                .pattern("P").pattern("Z").pattern("C")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('Z', Items.QUARTZ)
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_insulator", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.PADLOCK.get(), 2)
                .pattern(" I ").pattern("I I").pattern("RRR")
                .define('I', Items.IRON_NUGGET).define('R', Items.RED_DYE)
                .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.CLASS_0_GLOVES.get())
                .pattern("K K").pattern("K K")
                .define('K', Items.DRIED_KELP)
                .unlockedBy("has_kelp", has(Items.DRIED_KELP)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.CLASS_2_GLOVES.get())
                .pattern("KGK").pattern("K K")
                .define('K', Items.DRIED_KELP_BLOCK).define('G', KVItems.CLASS_0_GLOVES.get())
                .unlockedBy("has_gloves", has(KVItems.CLASS_0_GLOVES.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_HOOD.get())
                .pattern("WWW").pattern("WGW")
                .define('W', Items.WHITE_WOOL).define('G', Items.TINTED_GLASS)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_JACKET.get())
                .pattern("W W").pattern("WWW").pattern("WWW")
                .define('W', Items.WHITE_WOOL)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_TROUSERS.get())
                .pattern("WWW").pattern("W W").pattern("W W")
                .define('W', Items.WHITE_WOOL)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_BOOTS.get())
                .pattern("W W").pattern("L L")
                .define('W', Items.WHITE_WOOL).define('L', Items.LEATHER)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GRID_MONITOR.get())
                .pattern("IGI").pattern("RKR").pattern("ICI")
                .define('I', Items.IRON_INGOT).define('G', Items.GLASS_PANE).define('R', Items.REDSTONE)
                .define('K', Items.COMPARATOR).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_comparator", has(Items.COMPARATOR)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_DISCONNECTOR.get())
                .pattern("MLM").pattern("ICI")
                .define('M', KVItems.MV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_CIRCUIT_BREAKER.get())
                .pattern("HLH").pattern("IRI")
                .define('H', KVItems.HV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Items.IRON_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_DISCONNECTOR.get())
                .pattern("HLH").pattern("ICI")
                .define('H', KVItems.HV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.LATTICE_MAST.get(), 8)
                .pattern("B B").pattern("BIB").pattern("B B")
                .define('B', Items.IRON_BARS).define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.TOWER_CROSSARM.get(), 4)
                .pattern("BBB").pattern("I I")
                .define('B', Items.IRON_BARS).define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        // ---- Phase 6: storage and power electronics ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LEAD_ACID_BATTERY.get())
                .pattern("CIC").pattern("LWL").pattern("LWL")
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .define('L', Items.RAW_IRON).define('W', Items.WATER_BUCKET)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.NICKEL_IRON_BATTERY.get())
                .pattern("CIC").pattern("IWI").pattern("IRI")
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .define('W', Items.WATER_BUCKET).define('R', Items.REDSTONE)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LFP_BATTERY.get())
                .pattern("CIC").pattern("RLR").pattern("CIC")
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE_BLOCK).define('L', Items.LAPIS_BLOCK)
                .unlockedBy("has_redstone", has(Items.REDSTONE)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HYBRID_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IHI")
                .define('I', Items.IRON_INGOT).define('Q', Items.QUARTZ).define('C', Items.COPPER_INGOT)
                .define('R', Items.REPEATER).define('H', Items.HOPPER)
                .unlockedBy("has_quartz", has(Items.QUARTZ)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GRID_TIE_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IKI")
                .define('I', Items.IRON_INGOT).define('Q', Items.QUARTZ).define('C', Items.COPPER_INGOT)
                .define('R', Items.REPEATER).define('K', Items.COMPARATOR)
                .unlockedBy("has_quartz", has(Items.QUARTZ)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.UPS.get())
                .pattern("IQI").pattern("CBC").pattern("III")
                .define('I', Items.IRON_INGOT).define('Q', Items.QUARTZ).define('C', Items.COPPER_INGOT)
                .define('B', KVItems.LEAD_ACID_BATTERY.get())
                .unlockedBy("has_battery", has(KVItems.LEAD_ACID_BATTERY.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.AUTOMATIC_TRANSFER_SWITCH.get())
                .pattern("IRI").pattern("KCK").pattern("III")
                .define('I', Items.IRON_INGOT).define('R', Items.REPEATER).define('C', Items.COMPARATOR)
                .define('K', KVItems.CONTACTOR.get())
                .unlockedBy("has_contactor", has(KVItems.CONTACTOR.get())).save(out);

        // ---- Phase 7 ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SOLAR_PANEL.get(), 2)
                .pattern("GGG").pattern("QLQ").pattern("ICI")
                .define('G', Items.GLASS_PANE).define('Q', Items.QUARTZ).define('L', Items.LAPIS_LAZULI)
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_quartz", has(Items.QUARTZ)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SOLAR_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IPI")
                .define('I', Items.IRON_INGOT).define('Q', Items.QUARTZ).define('C', Items.COPPER_INGOT)
                .define('R', Items.REPEATER).define('P', KVItems.SOLAR_PANEL.get())
                .unlockedBy("has_solar_panel", has(KVItems.SOLAR_PANEL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CHARGE_CONTROLLER.get())
                .pattern("IQI").pattern("CKC").pattern("IPI")
                .define('I', Items.IRON_INGOT).define('Q', Items.QUARTZ).define('C', Items.COPPER_INGOT)
                .define('K', Items.COMPARATOR).define('P', KVItems.SOLAR_PANEL.get())
                .unlockedBy("has_solar_panel", has(KVItems.SOLAR_PANEL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WIND_TURBINE.get())
                .pattern(" W ").pattern("WGW").pattern(" I ")
                .define('W', Items.WHITE_WOOL).define('G', Items.COPPER_BLOCK).define('I', Items.IRON_BARS)
                .unlockedBy("has_copper_block", has(Items.COPPER_BLOCK)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MICRO_HYDRO_TURBINE.get())
                .pattern("IBI").pattern("CGC").pattern("III")
                .define('I', Items.IRON_INGOT).define('B', Items.IRON_BARS).define('C', Items.COPPER_INGOT)
                .define('G', Items.COPPER_BLOCK)
                .unlockedBy("has_copper_block", has(Items.COPPER_BLOCK)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GEOTHERMAL_GENERATOR.get())
                .pattern("NBN").pattern("CGC").pattern("NON")
                .define('N', Items.NETHER_BRICKS).define('B', Items.BUCKET).define('C', Items.COPPER_INGOT)
                .define('G', Items.COPPER_BLOCK).define('O', Items.OBSIDIAN)
                .unlockedBy("has_obsidian", has(Items.OBSIDIAN)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.BIOMASS_GENERATOR.get())
                .pattern("IPI").pattern("CFC").pattern("IGI")
                .define('I', Items.IRON_INGOT).define('P', Items.PISTON).define('C', Items.COPPER_INGOT)
                .define('F', Items.BLAST_FURNACE).define('G', Items.COPPER_BLOCK)
                .unlockedBy("has_blast_furnace", has(Items.BLAST_FURNACE)).save(out);

        // ---- Phase 8 ----
        casing(out, KVItems.BOILER_CASING.get(), Items.IRON_INGOT, Items.BRICKS);
        casing(out, KVItems.TURBINE_CASING.get(), Items.IRON_INGOT, Items.COPPER_INGOT);
        casing(out, KVItems.HYDRO_CASING.get(), Items.IRON_INGOT, Items.SMOOTH_STONE);
        casing(out, KVItems.WIND_TOWER.get(), Items.IRON_INGOT, Items.WHITE_CONCRETE);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.BESS_RACK.get())
                .pattern("ILI").pattern("LIL").pattern("ILI")
                .define('I', Items.IRON_INGOT).define('L', KVItems.LFP_BATTERY.get())
                .unlockedBy("has_lfp", has(KVItems.LFP_BATTERY.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FIREBOX_HATCH.get())
                .pattern("B").pattern("F").pattern("H")
                .define('B', KVItems.BOILER_CASING.get()).define('F', Items.BLAST_FURNACE).define('H', Items.HOPPER)
                .unlockedBy("has_boiler_casing", has(KVItems.BOILER_CASING.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WATER_INTAKE.get())
                .pattern("B").pattern("W").pattern("H")
                .define('B', KVItems.BOILER_CASING.get()).define('W', Items.BUCKET).define('H', Items.IRON_BARS)
                .unlockedBy("has_boiler_casing", has(KVItems.BOILER_CASING.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.PENSTOCK_INTAKE.get())
                .pattern("BBB").pattern(" H ")
                .define('B', Items.IRON_BARS).define('H', KVItems.HYDRO_CASING.get())
                .unlockedBy("has_hydro_casing", has(KVItems.HYDRO_CASING.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GENERATOR_TERMINAL.get())
                .pattern("I I").pattern("CTC")
                .define('I', KVItems.MV_INSULATOR.get()).define('C', KVItems.MV_CABLE.get())
                .define('T', KVItems.TURBINE_CASING.get())
                .unlockedBy("has_turbine_casing", has(KVItems.TURBINE_CASING.get())).save(out);
        controller(out, KVItems.STEAM_PLANT_CONTROLLER.get(), KVItems.BOILER_CASING.get());
        controller(out, KVItems.HYDRO_PLANT_CONTROLLER.get(), KVItems.HYDRO_CASING.get());
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.PUMPED_STORAGE_CONTROLLER.get())
                .pattern("P").pattern("H")
                .define('P', Items.PISTON).define('H', KVItems.HYDRO_PLANT_CONTROLLER.get())
                .unlockedBy("has_hydro_controller", has(KVItems.HYDRO_PLANT_CONTROLLER.get())).save(out);
        controller(out, KVItems.BESS_CONTROLLER.get(), KVItems.HYBRID_INVERTER.get());
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WIND_NACELLE.get())
                .pattern("WWW").pattern("TGT").pattern(" C ")
                .define('W', Items.WHITE_WOOL).define('T', KVItems.TURBINE_CASING.get())
                .define('G', Items.COPPER_BLOCK).define('C', Items.COMPARATOR)
                .unlockedBy("has_turbine_casing", has(KVItems.TURBINE_CASING.get())).save(out);
    }

    /** Four casings from a frame of {@code frame} around {@code core}. */
    private static void casing(RecipeOutput out, net.minecraft.world.level.ItemLike result,
                               net.minecraft.world.level.ItemLike frame, net.minecraft.world.level.ItemLike core) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, result, 4)
                .pattern("FCF").pattern("C C").pattern("FCF")
                .define('F', frame).define('C', core)
                .unlockedBy("has_frame", has(frame)).save(out);
    }

    private static void controller(RecipeOutput out, net.minecraft.world.level.ItemLike result,
                                   net.minecraft.world.level.ItemLike casing) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern("QRQ").pattern("CKC").pattern("QRQ")
                .define('Q', Items.QUARTZ).define('R', Items.REDSTONE).define('C', casing)
                .define('K', Items.COMPARATOR)
                .unlockedBy("has_casing", has(casing)).save(out);
    }
}
