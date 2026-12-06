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
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import io.github.grumpydrago.kilovolt.registry.KVTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Crafting, smelting and machine recipes, laid out as a tech tree. LV gear needs only vanilla metals (dried kelp
 * stands in for insulation). Refining in the electric arc furnace and electrolytic cell then opens the rest:
 * silicon for electronics and solar, steel for masts and casings, electrical steel and copper coils for
 * transformers and generators, aluminium for MV/HV conductors, and lead, nickel and lithium for batteries.
 * Metals are matched by {@code c:} tag, so other mods' ingots work too.
 */
final class KVRecipes extends RecipeProvider {
    KVRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void buildRecipes(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LIGHT_LV_CABLE.get(), 8)
                .pattern("KKK").pattern("CCC").pattern("KKK")
                .define('K', KVTags.Items.INSULATION).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.STANDARD_LV_CABLE.get(), 4)
                .pattern("KCK").pattern("KCK").pattern("KCK")
                .define('K', KVTags.Items.INSULATION).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HEAVY_LV_CABLE.get(), 2)
                .pattern("KKK").pattern("KBK").pattern("KKK")
                .define('K', KVTags.Items.INSULATION).define('B', Tags.Items.STORAGE_BLOCKS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.WIRE_CUTTERS.get())
                .pattern("I I").pattern(" N ").pattern("K K")
                .define('I', Tags.Items.INGOTS_IRON).define('N', Tags.Items.NUGGETS_IRON).define('K', KVTags.Items.INSULATION)
                .unlockedBy("has_aerial_cable", has(KVItems.LV_AERIAL_CABLE.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.MULTIMETER.get())
                .pattern(" G ").pattern("IRI").pattern("ICI")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('I', Tags.Items.INGOTS_IRON)
                .define('R', Tags.Items.DUSTS_REDSTONE).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.RESISTIVE_HEATER.get())
                .pattern("III").pattern("RCR").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FE_OUTLET.get())
                .pattern("ICI").pattern("RSR").pattern("ICI")
                .define('I', Tags.Items.INGOTS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .define('R', Tags.Items.DUSTS_REDSTONE).define('S', KVItems.STANDARD_LV_CABLE.get())
                .unlockedBy("has_cable", has(KVItems.STANDARD_LV_CABLE.get())).save(out);

        // ---- Phase 3: routes and overhead lines ----
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, KVItems.PORCELAIN_INSULATOR.get(), 2)
                .requires(Items.CLAY_BALL).requires(Items.CLAY_BALL).requires(Items.BONE_MEAL).requires(Items.FLINT)
                .unlockedBy("has_clay", has(Items.CLAY_BALL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LV_WIRE_CONNECTOR.get(), 2)
                .pattern("P").pattern("I")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LV_AERIAL_CABLE.get(), 16)
                .pattern("III").pattern("KKK")
                .define('I', Tags.Items.INGOTS_IRON).define('K', KVTags.Items.INSULATION)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.UTILITY_POLE.get(), 3)
                .pattern("L").pattern("L").pattern("L")
                .define('L', Tags.Items.STRIPPED_LOGS)
                .unlockedBy("has_log", has(Items.STRIPPED_SPRUCE_LOG)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CABLE_TRAY.get(), 8)
                .pattern("I I").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON)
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
                .define('I', Tags.Items.NUGGETS_IRON)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.JUNCTION_BOX.get(), 2)
                .pattern("III").pattern("CTC").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .define('T', KVItems.CABLE_TRAY.get())
                .unlockedBy("has_tray", has(KVItems.CABLE_TRAY.get())).save(out);

        // ---- Phase 4: distribution and protection ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CIRCUIT_BREAKER.get(), 2)
                .pattern("SLS").pattern("CRC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER)
                .define('C', Tags.Items.INGOTS_COPPER).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FUSE.get(), 4)
                .pattern("P").pattern("C").pattern("P")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ISOLATOR_SWITCH.get())
                .pattern("SLS").pattern("CIC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER)
                .define('C', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CONTACTOR.get())
                .pattern("IRI").pattern("CPC")
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE)
                .define('C', Tags.Items.INGOTS_COPPER).define('P', Items.PISTON)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ENERGY_METER.get())
                .pattern("IGI").pattern("CKC")
                .define('I', Tags.Items.INGOTS_IRON).define('G', Tags.Items.GLASS_PANES_COLORLESS)
                .define('C', Tags.Items.INGOTS_COPPER).define('K', Items.CLOCK)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.DISTRIBUTION_BOARD.get())
                .pattern("III").pattern("C C").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LAMP.get(), 2)
                .pattern("GTG").pattern(" C ")
                .define('G', Tags.Items.GLASS_BLOCKS_COLORLESS).define('T', Tags.Items.DUSTS_GLOWSTONE).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);

        // ---- Phase 5: transformers and transmission ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_CABLE.get(), 4)
                .pattern("KDK").pattern("AAA").pattern("KDK")
                .define('K', KVTags.Items.INSULATION).define('D', Tags.Items.DYES_RED).define('A', KVTags.Items.INGOTS_ALUMINUM)
                .unlockedBy("has_aluminium", has(KVTags.Items.INGOTS_ALUMINUM)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_OVERHEAD_LINE.get(), 16)
                .pattern("AAA").pattern(" S ")
                .define('A', KVTags.Items.INGOTS_ALUMINUM).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_aluminium", has(KVTags.Items.INGOTS_ALUMINUM)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_OVERHEAD_LINE.get(), 16)
                .pattern("AAA").pattern("ASA").pattern("AAA")
                .define('A', KVTags.Items.INGOTS_ALUMINUM).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_aluminium", has(KVTags.Items.INGOTS_ALUMINUM)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_INSULATOR.get(), 2)
                .pattern("P").pattern("P").pattern("I")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_porcelain", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_INSULATOR.get())
                .pattern("M").pattern("M").pattern("I")
                .define('M', KVItems.MV_INSULATOR.get()).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.POLE_TRANSFORMER.get())
                .pattern(" M ").pattern("CEC").pattern("III")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', KVItems.COPPER_COIL.get())
                .define('E', KVTags.Items.INGOTS_ELECTRICAL_STEEL).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.PAD_TRANSFORMER.get())
                .pattern("IMI").pattern("CEC").pattern("CEC")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', KVItems.COPPER_COIL.get())
                .define('E', KVTags.Items.INGOTS_ELECTRICAL_STEEL).define('I', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.POWER_TRANSFORMER.get())
                .pattern("HHH").pattern("CPC").pattern("BBB")
                .define('H', KVItems.HV_INSULATOR.get()).define('C', KVItems.COPPER_COIL.get())
                .define('P', KVItems.PAD_TRANSFORMER.get()).define('B', KVTags.Items.STORAGE_STEEL)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_CIRCUIT_BREAKER.get())
                .pattern("MLM").pattern("IRI")
                .define('M', KVItems.MV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FREQUENCY_RELAY.get())
                .pattern("IKI").pattern("PBP")
                .define('I', Tags.Items.INGOTS_IRON).define('K', Items.CLOCK)
                .define('P', KVTags.Items.CIRCUITS).define('B', KVItems.CIRCUIT_BREAKER.get())
                .unlockedBy("has_breaker", has(KVItems.CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_FREQUENCY_RELAY.get())
                .pattern("K").pattern("B")
                .define('K', Items.CLOCK).define('B', KVItems.MV_CIRCUIT_BREAKER.get())
                .unlockedBy("has_mv_breaker", has(KVItems.MV_CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.RCD.get())
                .pattern("IRI").pattern("CBC")
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE).define('C', Tags.Items.INGOTS_COPPER)
                .define('B', KVItems.CIRCUIT_BREAKER.get())
                .unlockedBy("has_breaker", has(KVItems.CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SURGE_ARRESTER.get())
                .pattern("P").pattern("Z").pattern("C")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('Z', KVTags.Items.SILICA)
                .define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_insulator", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.PADLOCK.get(), 2)
                .pattern(" I ").pattern("I I").pattern("RRR")
                .define('I', Tags.Items.NUGGETS_IRON).define('R', Tags.Items.DYES_RED)
                .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.CLASS_0_GLOVES.get())
                .pattern("K K").pattern("K K")
                .define('K', KVTags.Items.INSULATION)
                .unlockedBy("has_kelp", has(Items.DRIED_KELP)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.CLASS_2_GLOVES.get())
                .pattern("KGK").pattern("K K")
                .define('K', Items.DRIED_KELP_BLOCK).define('G', KVItems.CLASS_0_GLOVES.get())
                .unlockedBy("has_gloves", has(KVItems.CLASS_0_GLOVES.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_HOOD.get())
                .pattern("WWW").pattern("WGW")
                .define('W', ItemTags.WOOL).define('G', Tags.Items.GLASS_BLOCKS_TINTED)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_JACKET.get())
                .pattern("W W").pattern("WWW").pattern("WWW")
                .define('W', ItemTags.WOOL)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_TROUSERS.get())
                .pattern("WWW").pattern("W W").pattern("W W")
                .define('W', ItemTags.WOOL)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, KVItems.ARC_FLASH_BOOTS.get())
                .pattern("W W").pattern("L L")
                .define('W', ItemTags.WOOL).define('L', Tags.Items.LEATHERS)
                .unlockedBy("has_wool", has(Items.WHITE_WOOL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GRID_MONITOR.get())
                .pattern("IGI").pattern("RKR").pattern("ICI")
                .define('I', Tags.Items.INGOTS_IRON).define('G', Tags.Items.GLASS_PANES_COLORLESS).define('R', Tags.Items.DUSTS_REDSTONE)
                .define('K', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_circuit_board", has(KVItems.CIRCUIT_BOARD.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_DISCONNECTOR.get())
                .pattern("MLM").pattern("ICI")
                .define('M', KVItems.MV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Tags.Items.INGOTS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_CIRCUIT_BREAKER.get())
                .pattern("HLH").pattern("IRI")
                .define('H', KVItems.HV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_DISCONNECTOR.get())
                .pattern("HLH").pattern("ICI")
                .define('H', KVItems.HV_INSULATOR.get()).define('L', Items.LEVER)
                .define('I', Tags.Items.INGOTS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_hv_insulator", has(KVItems.HV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.LATTICE_MAST.get(), 8)
                .pattern("S S").pattern("SBS").pattern("S S")
                .define('B', Items.IRON_BARS).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.TOWER_CROSSARM.get(), 4)
                .pattern("SSS").pattern("B B")
                .define('B', Items.IRON_BARS).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);

        // ---- Phase 6: storage and power electronics ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LEAD_ACID_BATTERY.get())
                .pattern("CIC").pattern("LWL").pattern("LWL")
                .define('C', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .define('L', KVTags.Items.INGOTS_LEAD).define('W', Tags.Items.BUCKETS_WATER)
                .unlockedBy("has_lead", has(KVTags.Items.INGOTS_LEAD)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.NICKEL_IRON_BATTERY.get())
                .pattern("CIC").pattern("NWN").pattern("INI")
                .define('C', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .define('W', Tags.Items.BUCKETS_WATER).define('N', KVTags.Items.INGOTS_NICKEL)
                .unlockedBy("has_nickel", has(KVTags.Items.INGOTS_NICKEL)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LFP_BATTERY.get())
                .pattern("CIC").pattern("LBL").pattern("APA")
                .define('C', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .define('L', KVTags.Items.LITHIUM).define('B', KVTags.Items.CIRCUITS)
                .define('A', KVTags.Items.INGOTS_ALUMINUM).define('P', Items.BONE_MEAL)
                .unlockedBy("has_lithium", has(KVItems.LITHIUM_CARBONATE.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HYBRID_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IHI")
                .define('I', Tags.Items.INGOTS_IRON).define('Q', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .define('R', Items.REPEATER).define('H', Items.HOPPER)
                .unlockedBy("has_circuit_board", has(KVItems.CIRCUIT_BOARD.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GRID_TIE_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IKI")
                .define('I', Tags.Items.INGOTS_IRON).define('Q', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .define('R', Items.REPEATER).define('K', Items.COMPARATOR)
                .unlockedBy("has_circuit_board", has(KVItems.CIRCUIT_BOARD.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.UPS.get())
                .pattern("IQI").pattern("CBC").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('Q', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .define('B', KVItems.LEAD_ACID_BATTERY.get())
                .unlockedBy("has_battery", has(KVItems.LEAD_ACID_BATTERY.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.AUTOMATIC_TRANSFER_SWITCH.get())
                .pattern("IRI").pattern("KCK").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('R', Items.REPEATER).define('C', Items.COMPARATOR)
                .define('K', KVItems.CONTACTOR.get())
                .unlockedBy("has_contactor", has(KVItems.CONTACTOR.get())).save(out);

        // ---- Phase 7 ----
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SOLAR_PANEL.get(), 2)
                .pattern("GGG").pattern("SSS").pattern("ACA")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('S', KVTags.Items.SILICON)
                .define('A', KVTags.Items.INGOTS_ALUMINUM).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_silicon", has(KVTags.Items.SILICON)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SOLAR_INVERTER.get())
                .pattern("IQI").pattern("CRC").pattern("IPI")
                .define('I', Tags.Items.INGOTS_IRON).define('Q', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .define('R', Items.REPEATER).define('P', KVItems.SOLAR_PANEL.get())
                .unlockedBy("has_solar_panel", has(KVItems.SOLAR_PANEL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CHARGE_CONTROLLER.get())
                .pattern("IQI").pattern("CKC").pattern("IPI")
                .define('I', Tags.Items.INGOTS_IRON).define('Q', KVTags.Items.CIRCUITS).define('C', Tags.Items.INGOTS_COPPER)
                .define('K', Items.COMPARATOR).define('P', KVItems.SOLAR_PANEL.get())
                .unlockedBy("has_solar_panel", has(KVItems.SOLAR_PANEL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WIND_TURBINE.get())
                .pattern(" W ").pattern("WGW").pattern(" I ")
                .define('W', ItemTags.WOOL).define('G', KVItems.COPPER_COIL.get()).define('I', Items.IRON_BARS)
                .unlockedBy("has_copper_coil", has(KVItems.COPPER_COIL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MICRO_HYDRO_TURBINE.get())
                .pattern("IBI").pattern("CGC").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('B', Items.IRON_BARS).define('C', Tags.Items.INGOTS_COPPER)
                .define('G', KVItems.COPPER_COIL.get())
                .unlockedBy("has_copper_coil", has(KVItems.COPPER_COIL.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GEOTHERMAL_GENERATOR.get())
                .pattern("NBN").pattern("CGC").pattern("NON")
                .define('N', Items.NETHER_BRICKS).define('B', Tags.Items.BUCKETS_EMPTY).define('C', Tags.Items.INGOTS_COPPER)
                .define('G', KVItems.COPPER_COIL.get()).define('O', Tags.Items.OBSIDIANS)
                .unlockedBy("has_obsidian", has(Items.OBSIDIAN)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.BIOMASS_GENERATOR.get())
                .pattern("IPI").pattern("CFC").pattern("IGI")
                .define('I', Tags.Items.INGOTS_IRON).define('P', Items.PISTON).define('C', Tags.Items.INGOTS_COPPER)
                .define('F', Items.BLAST_FURNACE).define('G', KVItems.COPPER_COIL.get())
                .unlockedBy("has_blast_furnace", has(Items.BLAST_FURNACE)).save(out);
        // Engine (pistons in a steel block), alternator coil, fuel tank, governor electronics.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.DIESEL_GENERATOR.get())
                .pattern("SPS").pattern("CGK").pattern("SBS")
                .define('S', KVTags.Items.INGOTS_STEEL).define('P', Items.PISTON)
                .define('C', Tags.Items.INGOTS_COPPER).define('G', KVItems.COPPER_COIL.get())
                .define('K', KVTags.Items.CIRCUITS).define('B', Tags.Items.BUCKETS_EMPTY)
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);

        // ---- Phase 8 ----
        casing(out, KVItems.BOILER_CASING.get(), Ingredient.of(KVTags.Items.INGOTS_STEEL), Items.BRICKS);
        casing(out, KVItems.TURBINE_CASING.get(), Ingredient.of(KVTags.Items.INGOTS_STEEL), KVItems.COPPER_COIL.get());
        casing(out, KVItems.HYDRO_CASING.get(), Ingredient.of(KVTags.Items.INGOTS_STEEL), Items.SMOOTH_STONE);
        casing(out, KVItems.WIND_TOWER.get(), Ingredient.of(KVTags.Items.INGOTS_STEEL), Items.WHITE_CONCRETE);
        // Eight 5 kWh LFP modules make a 40 kWh rack: storage isn't created by crafting.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.BESS_RACK.get())
                .pattern("LLL").pattern("LKL").pattern("LLL")
                .define('K', KVTags.Items.CIRCUITS).define('L', KVItems.LFP_BATTERY.get())
                .unlockedBy("has_lfp", has(KVItems.LFP_BATTERY.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FIREBOX_HATCH.get())
                .pattern("B").pattern("F").pattern("H")
                .define('B', KVItems.BOILER_CASING.get()).define('F', Items.BLAST_FURNACE).define('H', Items.HOPPER)
                .unlockedBy("has_boiler_casing", has(KVItems.BOILER_CASING.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WATER_INTAKE.get())
                .pattern("B").pattern("W").pattern("H")
                .define('B', KVItems.BOILER_CASING.get()).define('W', Tags.Items.BUCKETS_EMPTY).define('H', Items.IRON_BARS)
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
                .define('W', ItemTags.WOOL).define('T', KVItems.TURBINE_CASING.get())
                .define('G', KVItems.COPPER_COIL.get()).define('C', KVTags.Items.CIRCUITS)
                .unlockedBy("has_turbine_casing", has(KVItems.TURBINE_CASING.get())).save(out);

        materials(out);
    }

    // ---- Phase 12: refining ----
    private static void materials(RecipeOutput out) {
        cook(out, Ingredient.of(KVTags.Items.GEMS_BAUXITE), KVItems.ALUMINA.get(), 0.3f, "bauxite",
                KVItems.BAUXITE.get());
        cook(out, Ingredient.of(KVTags.Items.ORES_BAUXITE), KVItems.ALUMINA.get(), 0.3f, "bauxite_ore",
                KVItems.BAUXITE_ORE.get());
        cook(out, Ingredient.of(KVTags.Items.RAW_LEAD), KVItems.LEAD_INGOT.get(), 0.7f, "raw_lead",
                KVItems.RAW_LEAD.get());
        cook(out, Ingredient.of(KVTags.Items.ORES_LEAD), KVItems.LEAD_INGOT.get(), 0.7f, "galena_ore",
                KVItems.GALENA_ORE.get());
        cook(out, Ingredient.of(KVTags.Items.RAW_NICKEL), KVItems.NICKEL_INGOT.get(), 0.7f, "raw_nickel",
                KVItems.RAW_NICKEL.get());
        cook(out, Ingredient.of(KVTags.Items.ORES_NICKEL), KVItems.NICKEL_INGOT.get(), 0.7f, "nickel_ore",
                KVItems.NICKEL_ORE.get());
        cook(out, Ingredient.of(KVTags.Items.GEMS_SPODUMENE), KVItems.LITHIUM_CARBONATE.get(), 0.5f, "spodumene",
                KVItems.SPODUMENE.get());
        cook(out, Ingredient.of(KVTags.Items.ORES_LITHIUM), KVItems.LITHIUM_CARBONATE.get(), 0.5f, "spodumene_ore",
                KVItems.SPODUMENE_ORE.get());
        // Other mods' dusts (ore doubling) smelt into our ingots, like theirs do.
        cook(ifAny(out, KVTags.Items.DUSTS_LEAD), Ingredient.of(KVTags.Items.DUSTS_LEAD), KVItems.LEAD_INGOT.get(), 0.1f,
                "lead_dust", KVItems.LEAD_INGOT.get());
        cook(ifAny(out, KVTags.Items.DUSTS_NICKEL), Ingredient.of(KVTags.Items.DUSTS_NICKEL), KVItems.NICKEL_INGOT.get(), 0.1f,
                "nickel_dust", KVItems.NICKEL_INGOT.get());
        cook(ifAny(out, KVTags.Items.DUSTS_ALUMINUM), Ingredient.of(KVTags.Items.DUSTS_ALUMINUM), KVItems.ALUMINIUM_INGOT.get(), 0.1f,
                "aluminium_dust", KVItems.ALUMINIUM_INGOT.get());
        cook(ifAny(out, KVTags.Items.DUSTS_STEEL), Ingredient.of(KVTags.Items.DUSTS_STEEL), KVItems.STEEL_INGOT.get(), 0.1f,
                "steel_dust", KVItems.STEEL_INGOT.get());

        storage(out, KVItems.ALUMINIUM_INGOT.get(), KVItems.ALUMINIUM_BLOCK.get());
        storage(out, KVItems.LEAD_INGOT.get(), KVItems.LEAD_BLOCK.get());
        storage(out, KVItems.NICKEL_INGOT.get(), KVItems.NICKEL_BLOCK.get());
        storage(out, KVItems.STEEL_INGOT.get(), KVItems.STEEL_BLOCK.get());

        // Bootstrapped from vanilla: an arc furnace needs only iron, bricks, a blast furnace and heavy cable.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ARC_FURNACE.get())
                .pattern("IKI").pattern("BFB").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('K', KVItems.HEAVY_LV_CABLE.get())
                .define('B', Items.BRICKS).define('F', Items.BLAST_FURNACE)
                .unlockedBy("has_heavy_cable", has(KVItems.HEAVY_LV_CABLE.get())).save(out);
        // Steel shell, carbon anodes.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ELECTROLYTIC_CELL.get())
                .pattern("SKS").pattern("ACA").pattern("SSS")
                .define('S', KVTags.Items.INGOTS_STEEL).define('K', KVItems.HEAVY_LV_CABLE.get())
                .define('A', Tags.Items.STORAGE_BLOCKS_COAL).define('C', Items.CAULDRON)
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, KVItems.COPPER_COIL.get(), 2)
                .pattern("CCC").pattern("CIC").pattern("CCC")
                .define('C', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, KVItems.CIRCUIT_BOARD.get(), 2)
                .pattern("RGR").pattern("SPS").pattern("CCC")
                .define('R', Tags.Items.DUSTS_REDSTONE).define('G', Tags.Items.NUGGETS_GOLD).define('S', KVTags.Items.SILICON)
                .define('P', Tags.Items.DYES_GREEN).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_silicon", has(KVTags.Items.SILICON)).save(out);

        // Arc furnace (20 kW): carbothermic reduction and steelmaking.
        machine(out, "silicon", Machine.ARC_FURNACE, 360_000, new ItemStack(KVItems.SILICON.get()),
                sized(Ingredient.of(KVTags.Items.SILICA), 1), sized(Ingredient.of(KVTags.Items.REDUCTANTS), 1));
        machine(out, "steel_ingot", Machine.ARC_FURNACE, 240_000, new ItemStack(KVItems.STEEL_INGOT.get()),
                sized(Ingredient.of(Tags.Items.INGOTS_IRON), 1), sized(Ingredient.of(KVTags.Items.REDUCTANTS), 1));
        machine(out, "steel_ingot_from_scrap", Machine.ARC_FURNACE, 180_000, new ItemStack(KVItems.STEEL_INGOT.get()),
                sized(Ingredient.of(Tags.Items.NUGGETS_IRON), 9), sized(Ingredient.of(KVTags.Items.REDUCTANTS), 1));
        machine(ifAny(out, KVTags.Items.DUSTS_IRON), "steel_ingot_from_dust", Machine.ARC_FURNACE, 210_000,
                new ItemStack(KVItems.STEEL_INGOT.get()),
                sized(Ingredient.of(KVTags.Items.DUSTS_IRON), 1), sized(Ingredient.of(KVTags.Items.REDUCTANTS), 1));
        machine(out, "electrical_steel", Machine.ARC_FURNACE, 180_000, new ItemStack(KVItems.ELECTRICAL_STEEL.get(), 2),
                sized(Ingredient.of(KVTags.Items.INGOTS_STEEL), 2), sized(Ingredient.of(KVTags.Items.SILICON), 1));
        // Electrolysis (20 kW): Hall–Héroult aluminium, and copper electrowinning (a better yield than smelting).
        machine(out, "aluminium_ingot", Machine.ELECTROLYTIC_CELL, 800_000,
                new ItemStack(KVItems.ALUMINIUM_INGOT.get()),
                sized(Ingredient.of(KVTags.Items.DUSTS_ALUMINA), 2), sized(Ingredient.of(KVTags.Items.REDUCTANTS), 1));
        machine(out, "copper_ingot", Machine.ELECTROLYTIC_CELL, 300_000, new ItemStack(Items.COPPER_INGOT, 4),
                sized(Ingredient.of(Tags.Items.RAW_MATERIALS_COPPER), 3));
        machine(out, "nickel_ingot", Machine.ELECTROLYTIC_CELL, 300_000,
                new ItemStack(KVItems.NICKEL_INGOT.get(), 4), sized(Ingredient.of(KVTags.Items.RAW_NICKEL), 3));
    }

    /** Only loads the recipe if some mod puts something in {@code tag} (e.g. another mod's dusts). */
    private static RecipeOutput ifAny(RecipeOutput out, net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag) {
        return out.withConditions(new net.neoforged.neoforge.common.conditions.NotCondition(
                new net.neoforged.neoforge.common.conditions.TagEmptyCondition(tag)));
    }

    private static SizedIngredient sized(Ingredient ingredient, int count) {
        return new SizedIngredient(ingredient, count);
    }

    private static void machine(RecipeOutput out, String name, Machine machine, double joules, ItemStack result,
                                SizedIngredient... inputs) {
        out.accept(KiloVolt.id(machine.id() + "/" + name),
                new ElectricRecipe(machine, java.util.List.of(inputs), result, joules), null);
    }

    /** Smelting and (twice as fast) blasting. */
    private static void cook(RecipeOutput out, Ingredient input, ItemLike result, float xp, String from,
                             ItemLike unlock) {
        String name = BuiltInRegistries.ITEM.getKey(result.asItem()).getPath() + "_from_" + from;
        SimpleCookingRecipeBuilder.smelting(input, RecipeCategory.MISC, result, xp, 200)
                .unlockedBy("has_input", has(unlock))
                .save(out, KiloVolt.id("smelting/" + name));
        SimpleCookingRecipeBuilder.blasting(input, RecipeCategory.MISC, result, xp, 100)
                .unlockedBy("has_input", has(unlock))
                .save(out, KiloVolt.id("blasting/" + name));
    }

    private static void storage(RecipeOutput out, ItemLike ingot, ItemLike block) {
        String ingotName = BuiltInRegistries.ITEM.getKey(ingot.asItem()).getPath();
        String blockName = BuiltInRegistries.ITEM.getKey(block.asItem()).getPath();
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block)
                .pattern("###").pattern("###").pattern("###").define('#', ingot)
                .unlockedBy("has_ingot", has(ingot)).save(out, KiloVolt.id(blockName));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ingot, 9).requires(block)
                .unlockedBy("has_block", has(block)).save(out, KiloVolt.id(ingotName + "_from_" + blockName));
    }

    /** Four casings from a frame of {@code frame} around {@code core}. */
    private static void casing(RecipeOutput out, net.minecraft.world.level.ItemLike result, Ingredient frame,
                               net.minecraft.world.level.ItemLike core) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, result, 4)
                .pattern("FCF").pattern("C C").pattern("FCF")
                .define('F', frame).define('C', core)
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);
    }

    private static void controller(RecipeOutput out, net.minecraft.world.level.ItemLike result,
                                   net.minecraft.world.level.ItemLike casing) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern("QRQ").pattern("CKC").pattern("QRQ")
                .define('Q', KVTags.Items.CIRCUITS).define('R', Tags.Items.DUSTS_REDSTONE).define('C', casing)
                .define('K', Items.COMPARATOR)
                .unlockedBy("has_casing", has(casing)).save(out);
    }
}
