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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import io.github.grumpydrago.kilovolt.registry.KVFluids;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

        // Twin cable: one phase and the neutral, half the copper of the four-core.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LIGHT_LV_TWIN_CABLE.get(), 4)
                .pattern("KCK")
                .define('K', KVTags.Items.INSULATION).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.STANDARD_LV_TWIN_CABLE.get(), 4)
                .pattern("KCK").pattern("KCK")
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
        // Single-pole MCBs are cheap (one phase); three-pole ones switch all three, about 2.7 × the copper.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.singlePoleBreaker(4))
                .pattern("SLS").pattern("CRC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER)
                .define('C', Tags.Items.INGOTS_COPPER).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(out, KiloVolt.id("circuit_breaker_single_pole"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.CIRCUIT_BREAKER.get(), 3)
                .pattern("SLS").pattern("CRC").pattern("CIC")
                .define('S', Items.SMOOTH_STONE_SLAB).define('L', Items.LEVER).define('I', Tags.Items.INGOTS_IRON)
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

        lighting(out);

        // ---- Phase 5: transformers and transmission ----
        // MV cable comes only from the cable extruder (aluminium wire in rubber or PVC).
        // Bare stranded aluminium round a steel core (ACSR).
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_OVERHEAD_LINE.get(), 16)
                .pattern("AAA").pattern(" S ")
                .define('A', KVTags.Items.WIRES_ALUMINUM).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_aluminium_wire", has(KVTags.Items.WIRES_ALUMINUM)).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.HV_OVERHEAD_LINE.get(), 16)
                .pattern("AAA").pattern("ASA").pattern("AAA")
                .define('A', KVTags.Items.WIRES_ALUMINUM).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_aluminium_wire", has(KVTags.Items.WIRES_ALUMINUM)).save(out);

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
                .define('E', KVItems.TRANSFORMER_CORE.get()).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_mv_insulator", has(KVItems.MV_INSULATOR.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.PAD_TRANSFORMER.get())
                .pattern("IMI").pattern("CEC").pattern("III")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', KVItems.COPPER_COIL.get())
                .define('E', KVItems.TRANSFORMER_CORE.get()).define('I', KVTags.Items.PLATES_STEEL)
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
                .define('P', KVTags.Items.CIRCUITS)
                .define('B', io.github.grumpydrago.kilovolt.recipe.ThreePoleBreakerIngredient.of())
                .unlockedBy("has_breaker", has(KVItems.CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_FREQUENCY_RELAY.get())
                .pattern("K").pattern("B")
                .define('K', Items.CLOCK).define('B', KVItems.MV_CIRCUIT_BREAKER.get())
                .unlockedBy("has_mv_breaker", has(KVItems.MV_CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.RCD.get())
                .pattern("IRI").pattern("CBC")
                .define('I', Tags.Items.INGOTS_IRON).define('R', Tags.Items.DUSTS_REDSTONE).define('C', Tags.Items.INGOTS_COPPER)
                .define('B', io.github.grumpydrago.kilovolt.recipe.ThreePoleBreakerIngredient.of())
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
                .define('K', KVTags.Items.RUBBER).define('G', KVItems.CLASS_0_GLOVES.get())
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

        // LFP modules and BESS racks come from the battery assembler (cells from lithium and aluminium sheet).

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
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.SOLAR_PANEL.get(), 4)
                .pattern("GGG").pattern("SSS").pattern("ACA")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('S', KVItems.SOLAR_CELL.get())
                .define('A', KVTags.Items.PLATES_ALUMINUM).define('C', KVTags.Items.WIRES_COPPER)
                .unlockedBy("has_solar_cell", has(KVItems.SOLAR_CELL.get()))
                .save(out, KiloVolt.id("solar_panel_from_cells"));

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
        Ingredient sheet = Ingredient.of(KVTags.Items.PLATES_STEEL);
        casing(out, KVItems.BOILER_CASING.get(), sheet, Items.BRICKS);
        casing(out, KVItems.TURBINE_CASING.get(), sheet, KVItems.COPPER_COIL.get());
        casing(out, KVItems.HYDRO_CASING.get(), sheet, Items.SMOOTH_STONE);
        casing(out, KVItems.WIND_TOWER.get(), sheet, Items.WHITE_CONCRETE);
        // A BESS rack is 32 LFP cells (eight modules' worth) racked by the battery assembler.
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
        controller(out, KVItems.BESS_CONTROLLER.get(), KVItems.HYBRID_INVERTER.get(), KVTags.Items.ADVANCED_CIRCUITS);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.WIND_NACELLE.get())
                .pattern("WWW").pattern("TGT").pattern(" C ")
                .define('W', ItemTags.WOOL).define('T', KVItems.TURBINE_CASING.get())
                .define('G', KVItems.COPPER_COIL.get()).define('C', KVTags.Items.CIRCUITS)
                .unlockedBy("has_turbine_casing", has(KVItems.TURBINE_CASING.get())).save(out);

        materials(out);
        processing(out);
        machines(out);
        upgrades(out);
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
        controller(out, result, casing, KVTags.Items.CIRCUITS);
    }

    private static void controller(RecipeOutput out, net.minecraft.world.level.ItemLike result,
                                   net.minecraft.world.level.ItemLike casing, TagKey<Item> circuits) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern("QRQ").pattern("CKC").pattern("QRQ")
                .define('Q', circuits).define('R', Tags.Items.DUSTS_REDSTONE).define('C', casing)
                .define('K', Items.COMPARATOR)
                .unlockedBy("has_casing", has(casing)).save(out);
    }

    // ---- Processing machines: ore processing, insulation, sheet and wire, electronics, batteries ----
    private static void processing(RecipeOutput out) {
        // Jaw crusher (5 kW): ore to crushed ore (1.5x), then flotation makes it 2.25x.
        crush(out, "iron", Tags.Items.RAW_MATERIALS_IRON, Tags.Items.ORES_IRON, KVItems.CRUSHED_IRON_ORE.get());
        crush(out, "copper", Tags.Items.RAW_MATERIALS_COPPER, Tags.Items.ORES_COPPER, KVItems.CRUSHED_COPPER_ORE.get());
        crush(out, "gold", Tags.Items.RAW_MATERIALS_GOLD, Tags.Items.ORES_GOLD, KVItems.CRUSHED_GOLD_ORE.get());
        crush(out, "lead", KVTags.Items.RAW_LEAD, KVTags.Items.ORES_LEAD, KVItems.CRUSHED_LEAD_ORE.get());
        crush(out, "nickel", KVTags.Items.RAW_NICKEL, KVTags.Items.ORES_NICKEL, KVItems.CRUSHED_NICKEL_ORE.get());
        // Russian dandelion: the latex is in the root.
        m(Machine.JAW_CRUSHER, "latex", 20_000).in(KVTags.Items.LATEX_PLANTS, 4).out(KVItems.LATEX.get(), 1).save(out);
        m(Machine.JAW_CRUSHER, "salt", 30_000).in(KVTags.Items.ORES_SALT, 1).out(KVItems.SALT.get(), 4).save(out);
        m(Machine.JAW_CRUSHER, "gravel", 20_000).in(Tags.Items.COBBLESTONES_NORMAL, 1).out(Items.GRAVEL, 1).save(out);
        m(Machine.JAW_CRUSHER, "sand", 20_000).in(Tags.Items.GRAVELS, 1).out(Items.SAND, 1).save(out);
        m(Machine.JAW_CRUSHER, "bone_meal", 10_000).in(Tags.Items.BONES, 1).out(Items.BONE_MEAL, 5).save(out);

        // Froth flotation (10 kW): crushed ore in water to concentrate, with what floats off with it.
        flotation(out, "iron", KVItems.CRUSHED_IRON_ORE.get(), KVItems.IRON_CONCENTRATE.get(), null, 0);
        flotation(out, "copper", KVItems.CRUSHED_COPPER_ORE.get(), KVItems.COPPER_CONCENTRATE.get(), Items.GOLD_NUGGET, 0.15f);
        flotation(out, "gold", KVItems.CRUSHED_GOLD_ORE.get(), KVItems.GOLD_CONCENTRATE.get(), null, 0);
        flotation(out, "lead", KVItems.CRUSHED_LEAD_ORE.get(), KVItems.LEAD_CONCENTRATE.get(), KVItems.SULFUR.get(), 0.5f);
        flotation(out, "nickel", KVItems.CRUSHED_NICKEL_ORE.get(), KVItems.NICKEL_CONCENTRATE.get(), KVItems.SULFUR.get(), 0.5f);
        // Crushed ore and concentrate smelt like raw ore (the induction furnace runs these too).
        cook(out, Ingredient.of(KVItems.CRUSHED_IRON_ORE.get()), Items.IRON_INGOT, 0.3f, "crushed_iron_ore", KVItems.CRUSHED_IRON_ORE.get());
        cook(out, Ingredient.of(KVItems.CRUSHED_COPPER_ORE.get()), Items.COPPER_INGOT, 0.3f, "crushed_copper_ore", KVItems.CRUSHED_COPPER_ORE.get());
        cook(out, Ingredient.of(KVItems.CRUSHED_GOLD_ORE.get()), Items.GOLD_INGOT, 0.5f, "crushed_gold_ore", KVItems.CRUSHED_GOLD_ORE.get());
        cook(out, Ingredient.of(KVItems.CRUSHED_LEAD_ORE.get()), KVItems.LEAD_INGOT.get(), 0.3f, "crushed_lead_ore", KVItems.CRUSHED_LEAD_ORE.get());
        cook(out, Ingredient.of(KVItems.CRUSHED_NICKEL_ORE.get()), KVItems.NICKEL_INGOT.get(), 0.3f, "crushed_nickel_ore", KVItems.CRUSHED_NICKEL_ORE.get());
        cook(out, Ingredient.of(KVItems.IRON_CONCENTRATE.get()), Items.IRON_INGOT, 0.3f, "iron_concentrate", KVItems.IRON_CONCENTRATE.get());
        cook(out, Ingredient.of(KVItems.COPPER_CONCENTRATE.get()), Items.COPPER_INGOT, 0.3f, "copper_concentrate", KVItems.COPPER_CONCENTRATE.get());
        cook(out, Ingredient.of(KVItems.GOLD_CONCENTRATE.get()), Items.GOLD_INGOT, 0.5f, "gold_concentrate", KVItems.GOLD_CONCENTRATE.get());
        cook(out, Ingredient.of(KVItems.LEAD_CONCENTRATE.get()), KVItems.LEAD_INGOT.get(), 0.3f, "lead_concentrate", KVItems.LEAD_CONCENTRATE.get());
        cook(out, Ingredient.of(KVItems.NICKEL_CONCENTRATE.get()), KVItems.NICKEL_INGOT.get(), 0.3f, "nickel_concentrate", KVItems.NICKEL_CONCENTRATE.get());

        // Induction furnace (10 kW): every furnace recipe, plus these.
        m(Machine.INDUCTION_FURNACE, "rubber", 60_000).in(KVItems.LATEX.get(), 2).in(KVTags.Items.SULFUR, 1)
                .out(KVItems.RUBBER.get(), 3).save(out);
        m(Machine.INDUCTION_FURNACE, "quicklime", 80_000).in(KVTags.Items.LIMESTONE, 1)
                .out(KVItems.QUICKLIME.get(), 1).save(out);
        // Bayer process: half again the alumina of roasting.
        m(Machine.INDUCTION_FURNACE, "alumina", 120_000).in(KVTags.Items.GEMS_BAUXITE, 2)
                .in(KVItems.CAUSTIC_SODA.get(), 1).out(KVItems.ALUMINA.get(), 3).save(out);
        // Arc furnace: lime and coke to calcium carbide (for PVC by the acetylene route).
        m(Machine.ARC_FURNACE, "calcium_carbide", 400_000).in(KVItems.QUICKLIME.get(), 1)
                .in(KVTags.Items.REDUCTANTS, 1).out(KVItems.CALCIUM_CARBIDE.get(), 1).save(out);

        // Wire drawing (5 kW) and rolling (15 kW).
        m(Machine.WIRE_DRAWING_MACHINE, "copper_wire", 25_000).in(Tags.Items.INGOTS_COPPER, 1)
                .out(KVItems.COPPER_WIRE.get(), 2).save(out);
        m(Machine.WIRE_DRAWING_MACHINE, "aluminium_wire", 25_000).in(KVTags.Items.INGOTS_ALUMINUM, 1)
                .out(KVItems.ALUMINIUM_WIRE.get(), 2).save(out);
        m(Machine.ROLLING_MILL, "steel_sheet", 45_000).in(KVTags.Items.INGOTS_STEEL, 1)
                .out(KVItems.STEEL_SHEET.get(), 1).save(out);
        m(Machine.ROLLING_MILL, "copper_sheet", 30_000).in(Tags.Items.INGOTS_COPPER, 1)
                .out(KVItems.COPPER_SHEET.get(), 1).save(out);
        m(Machine.ROLLING_MILL, "aluminium_sheet", 30_000).in(KVTags.Items.INGOTS_ALUMINUM, 1)
                .out(KVItems.ALUMINIUM_SHEET.get(), 1).save(out);
        m(Machine.ROLLING_MILL, "lead_sheet", 20_000).in(KVTags.Items.INGOTS_LEAD, 1)
                .out(KVItems.LEAD_SHEET.get(), 1).save(out);
        m(Machine.ROLLING_MILL, "lamination", 45_000).in(KVTags.Items.INGOTS_ELECTRICAL_STEEL, 1)
                .out(KVItems.LAMINATION.get(), 3).save(out);
        // A stacked core: four laminations, or (wastefully) electrical steel by hand.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, KVItems.TRANSFORMER_CORE.get())
                .pattern("LL").pattern("LL").define('L', KVItems.LAMINATION.get())
                .unlockedBy("has_lamination", has(KVItems.LAMINATION.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, KVItems.TRANSFORMER_CORE.get())
                .pattern("EIE").define('E', KVTags.Items.INGOTS_ELECTRICAL_STEEL).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_electrical_steel", has(KVTags.Items.INGOTS_ELECTRICAL_STEEL))
                .save(out, KiloVolt.id("transformer_core_by_hand"));

        // Coil winder (3 kW): half the copper of a hand-wound coil.
        m(Machine.COIL_WINDER, "copper_coil", 30_000).in(KVTags.Items.WIRES_COPPER, 4)
                .in(KVItems.LAMINATION.get(), 1).out(KVItems.COPPER_COIL.get(), 2).save(out);

        // Cable extruder (10 kW): rubber, or PVC (which goes further).
        extrude(out, "light_lv_cable", KVTags.Items.WIRES_COPPER, 1, 1, 8, 1, 12, KVItems.LIGHT_LV_CABLE.get());
        extrude(out, "standard_lv_cable", KVTags.Items.WIRES_COPPER, 2, 1, 6, 1, 8, KVItems.STANDARD_LV_CABLE.get());
        extrude(out, "light_lv_twin_cable", KVTags.Items.WIRES_COPPER, 1, 1, 16, 1, 24,
                KVItems.LIGHT_LV_TWIN_CABLE.get());
        extrude(out, "standard_lv_twin_cable", KVTags.Items.WIRES_COPPER, 2, 1, 12, 1, 16,
                KVItems.STANDARD_LV_TWIN_CABLE.get());
        extrude(out, "heavy_lv_cable", KVTags.Items.WIRES_COPPER, 6, 2, 4, 1, 6, KVItems.HEAVY_LV_CABLE.get());
        extrude(out, "mv_cable", KVTags.Items.WIRES_ALUMINUM, 3, 2, 4, 1, 6, KVItems.MV_CABLE.get());
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.CONDUIT.get(), 16)
                .pattern("PPP").pattern("   ").pattern("PPP").define('P', KVTags.Items.PVC)
                .unlockedBy("has_pvc", has(KVTags.Items.PVC)).save(out, KiloVolt.id("conduit_from_pvc"));

        // Hydrogen electrolyser (20 kW): water to hydrogen, a fuel for the gas turbine and diesel sets.
        m(Machine.HYDROGEN_ELECTROLYSER, "hydrogen", 900_000).water(100)
                .fluidOut(KVFluids.HYDROGEN.fluid().get(), 100).fuelScaled().save(out);
        // Chlor-alkali (100 kW, MV): brine to caustic soda and chlorine.
        m(Machine.CHLOR_ALKALI_CELL, "caustic_soda", 1_200_000).in(KVTags.Items.DUSTS_SALT, 2).water(1000)
                .out(KVItems.CAUSTIC_SODA.get(), 1).fluidOut(KVFluids.CHLORINE.fluid().get(), 500).save(out);
        // Polymer reactor (50 kW, MV): carbide (acetylene) and chlorine to PVC.
        m(Machine.POLYMER_REACTOR, "pvc", 600_000).in(KVItems.CALCIUM_CARBIDE.get(), 1)
                .fluid(KVTags.Fluids.CHLORINE, 250).out(KVItems.PVC.get(), 2).save(out);

        // Semiconductors: crystal puller (50 kW, MV), wafer saw, PCB etcher.
        m(Machine.CRYSTAL_PULLER, "silicon_boule", 2_400_000).in(KVTags.Items.SILICON, 4)
                .out(KVItems.SILICON_BOULE.get(), 1).save(out);
        m(Machine.WAFER_SAW, "silicon_wafer", 120_000).in(KVItems.SILICON_BOULE.get(), 1)
                .out(KVItems.SILICON_WAFER.get(), 8).save(out);
        m(Machine.PCB_ETCHER, "circuit_board", 100_000).in(KVItems.SILICON_WAFER.get(), 1)
                .in(KVTags.Items.PLATES_COPPER, 1).out(KVItems.CIRCUIT_BOARD.get(), 4).save(out);
        m(Machine.PCB_ETCHER, "advanced_circuit_board", 300_000).in(KVTags.Items.CIRCUITS, 1)
                .in(KVItems.SILICON_WAFER.get(), 2).out(KVItems.ADVANCED_CIRCUIT_BOARD.get(), 1).save(out);
        m(Machine.PCB_ETCHER, "solar_cell", 60_000).in(KVItems.SILICON_WAFER.get(), 1)
                .out(KVItems.SOLAR_CELL.get(), 2).save(out);

        // Battery assembler (20 kW).
        m(Machine.BATTERY_ASSEMBLER, "lead_acid_battery", 200_000).in(KVTags.Items.PLATES_LEAD, 4)
                .in(KVTags.Items.SULFUR, 2).water(1000).out(KVItems.LEAD_ACID_BATTERY.get(), 2).save(out);
        m(Machine.BATTERY_ASSEMBLER, "nickel_iron_battery", 200_000).in(KVTags.Items.INGOTS_NICKEL, 3)
                .in(KVItems.CAUSTIC_SODA.get(), 1).water(1000).out(KVItems.NICKEL_IRON_BATTERY.get(), 2).save(out);
        m(Machine.BATTERY_ASSEMBLER, "lfp_cell", 100_000).in(KVTags.Items.LITHIUM, 1)
                .in(KVTags.Items.PLATES_ALUMINUM, 1).out(KVItems.LFP_CELL.get(), 2).save(out);
        m(Machine.BATTERY_ASSEMBLER, "lfp_battery", 100_000).in(KVItems.LFP_CELL.get(), 4)
                .in(KVTags.Items.CIRCUITS, 1).out(KVItems.LFP_BATTERY.get(), 1).save(out);
        m(Machine.BATTERY_ASSEMBLER, "bess_rack", 800_000).in(KVItems.LFP_CELL.get(), 32)
                .in(KVTags.Items.ADVANCED_CIRCUITS, 1).out(KVItems.BESS_RACK.get(), 1).save(out);
    }

    private static void crush(RecipeOutput out, String metal, TagKey<Item> raw, TagKey<Item> ore, ItemLike crushed) {
        m(Machine.JAW_CRUSHER, "crushed_" + metal + "_ore", 40_000).in(raw, 1).out(crushed, 1).by(crushed, 1, 0.5f)
                .save(out);
        // A whole ore block (silk touch) rewards processing: 3.5 crushed on average, against Fortune III's 2.2 raw.
        m(Machine.JAW_CRUSHER, "crushed_" + metal + "_ore_from_ore", 60_000).in(ore, 1).out(crushed, 3)
                .by(crushed, 1, 0.5f).save(out);
    }

    private static void flotation(RecipeOutput out, String metal, ItemLike crushed, ItemLike concentrate,
                              @org.jetbrains.annotations.Nullable ItemLike byproduct, float chance) {
        M r = m(Machine.FLOTATION_CELL, metal + "_concentrate", 60_000).in(crushed, 2).water(250).out(concentrate, 3);
        if (byproduct != null) {
            r.by(byproduct, 1, chance);
        }
        r.save(out);
    }

    /** A cable from wire in rubber, and (more of it) in PVC. */
    private static void extrude(RecipeOutput out, String name, TagKey<Item> wire, int wires, int rubber, int fromRubber,
                                int pvc, int fromPvc, ItemLike cable) {
        m(Machine.CABLE_EXTRUDER, name, 10_000.0 * wires).in(wire, wires).in(KVTags.Items.RUBBER, rubber)
                .out(cable, fromRubber).save(out);
        m(Machine.CABLE_EXTRUDER, name + "_pvc", 10_000.0 * wires).in(wire, wires).in(KVTags.Items.PVC, pvc)
                .out(cable, fromPvc).save(out);
    }

    // ---- Lighting: lamps, fittings and controls ----
    private static void lighting(RecipeOutput out) {
        var b = KVItems.BULBS;
        var has = has(Items.COPPER_INGOT);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.CARBON_FILAMENT).get(), 2)
                .pattern(" G ").pattern("GCG").pattern(" N ")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('C', ItemTags.COALS)
                .define('N', Tags.Items.INGOTS_COPPER).unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT).get(), 2)
                .pattern(" G ").pattern("GWG").pattern(" N ")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('W', KVTags.Items.WIRES_COPPER)
                .define('N', Tags.Items.INGOTS_COPPER).unlockedBy("has_copper", has).save(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.HALOGEN).get(), 2)
                .requires(b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT).get(), 2)
                .requires(Tags.Items.GEMS_QUARTZ).unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED).get(), 2)
                .pattern(" G ").pattern("SQS").pattern(" N ")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('S', KVItems.SILICON_WAFER.get())
                .define('Q', KVTags.Items.CIRCUITS).define('N', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_wafer", has(KVItems.SILICON_WAFER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.FLUORESCENT_TUBE).get(), 2)
                .pattern("GGG").pattern("WDW")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('D', Tags.Items.DUSTS_GLOWSTONE)
                .define('W', KVTags.Items.WIRES_COPPER).unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_TUBE).get(), 2)
                .pattern("GGG").pattern("SQS")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('S', KVItems.SILICON_WAFER.get())
                .define('Q', KVTags.Items.CIRCUITS).unlockedBy("has_wafer", has(KVItems.SILICON_WAFER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.HALOGEN_FLOOD).get())
                .pattern("QWQ")
                .define('Q', Tags.Items.GEMS_QUARTZ).define('W', KVTags.Items.WIRES_COPPER)
                .unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.SODIUM).get())
                .pattern(" G ").pattern("QSQ").pattern(" I ")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('Q', Tags.Items.GEMS_QUARTZ)
                .define('S', KVTags.Items.DUSTS_SALT).define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_salt", has(KVTags.Items.DUSTS_SALT)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, b.get(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_MODULE).get())
                .pattern("SAS").pattern("AQA")
                .define('S', KVItems.SILICON_WAFER.get()).define('A', KVTags.Items.PLATES_ALUMINUM)
                .define('Q', KVTags.Items.ADVANCED_CIRCUITS)
                .unlockedBy("has_wafer", has(KVItems.SILICON_WAFER.get())).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LAMP.get())
                .pattern("GGG").pattern("G G").pattern(" C ")
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LIGHT_FITTING.get(), 2)
                .pattern("NCN").pattern(" G ")
                .define('N', Tags.Items.NUGGETS_IRON).define('C', Tags.Items.INGOTS_COPPER)
                .define('G', Tags.Items.GLASS_PANES_COLORLESS).unlockedBy("has_copper", has).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FLUORESCENT_BATTEN.get())
                .pattern("III").pattern("WCW")
                .define('I', Tags.Items.INGOTS_IRON).define('W', KVTags.Items.WIRES_COPPER)
                .define('C', KVItems.COPPER_COIL.get()).unlockedBy("has_coil", has(KVItems.COPPER_COIL.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FLOODLIGHT.get())
                .pattern("IGI").pattern("ICI").pattern("I I")
                .define('I', Tags.Items.INGOTS_IRON).define('G', Tags.Items.GLASS_PANES_COLORLESS)
                .define('C', KVItems.COPPER_COIL.get()).unlockedBy("has_coil", has(KVItems.COPPER_COIL.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.STREET_LIGHT.get())
                .pattern("AAA").pattern("ICG")
                .define('A', KVTags.Items.PLATES_ALUMINUM).define('I', Tags.Items.INGOTS_IRON)
                .define('C', KVItems.COPPER_COIL.get()).define('G', Tags.Items.GLASS_PANES_COLORLESS)
                .unlockedBy("has_aluminium", has(KVTags.Items.PLATES_ALUMINUM)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.EMERGENCY_LIGHT.get())
                .pattern("IGI").pattern("NQN")
                .define('I', Tags.Items.INGOTS_IRON).define('G', Tags.Items.GLASS_PANES_COLORLESS)
                .define('N', KVTags.Items.INGOTS_NICKEL).define('Q', KVTags.Items.CIRCUITS)
                .unlockedBy("has_nickel", has(KVTags.Items.INGOTS_NICKEL)).save(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, KVItems.LIGHT_SWITCH.get(), 2)
                .requires(Items.STONE_BUTTON).requires(Tags.Items.INGOTS_COPPER).requires(Tags.Items.NUGGETS_IRON)
                .unlockedBy("has_copper", has).save(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, KVItems.PHOTOCELL_SWITCH.get())
                .requires(Items.DAYLIGHT_DETECTOR).requires(Tags.Items.INGOTS_COPPER).requires(Tags.Items.INGOTS_IRON)
                .unlockedBy("has_copper", has).save(out);
    }

    // ---- The machines themselves, and the gas turbine and large arc furnace parts ----
    private static void machines(RecipeOutput out) {
        // Tier 1: iron and LV cable.
        machine(out, KVItems.JAW_CRUSHER.get(), Machine.JAW_CRUSHER, Tags.Items.INGOTS_IRON,
                "IPI", "FKF", "III", 'P', Items.PISTON, 'F', Items.FLINT);
        machine(out, KVItems.INDUCTION_FURNACE.get(), Machine.INDUCTION_FURNACE, Tags.Items.INGOTS_IRON,
                "CKC", "CFC", "III", 'C', KVItems.COPPER_COIL.get(), 'F', Items.FURNACE);
        machine(out, KVItems.WIRE_DRAWING_MACHINE.get(), Machine.WIRE_DRAWING_MACHINE, Tags.Items.INGOTS_IRON,
                "IKI", "BPB", "III", 'B', Items.IRON_BARS, 'P', Items.PISTON);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FUEL_CELL.get())
                .pattern("SNS").pattern("CQC").pattern("SNS")
                .define('S', KVTags.Items.PLATES_STEEL).define('N', KVTags.Items.INGOTS_NICKEL)
                .define('C', KVItems.CAUSTIC_SODA.get()).define('Q', KVTags.Items.CIRCUITS)
                .unlockedBy("has_nickel", has(KVTags.Items.INGOTS_NICKEL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.POLE_RECLOSER.get())
                .pattern("B B").pattern("SRS").pattern(" Q ")
                .define('B', KVItems.MV_INSULATOR.get()).define('S', KVTags.Items.PLATES_STEEL)
                .define('R', KVItems.MV_CIRCUIT_BREAKER.get()).define('Q', KVTags.Items.CIRCUITS)
                .unlockedBy("has_mv_breaker", has(KVItems.MV_CIRCUIT_BREAKER.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.DROPOUT_FUSE.get())
                .pattern("P").pattern("F").pattern("I")
                .define('P', KVItems.PORCELAIN_INSULATOR.get()).define('F', KVItems.FUSE.get())
                .define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_insulator", has(KVItems.PORCELAIN_INSULATOR.get())).save(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, KVItems.FAULT_INDICATOR.get(), 2)
                .requires(Items.REDSTONE_TORCH).requires(KVItems.COPPER_COIL.get()).requires(Tags.Items.NUGGETS_IRON)
                .unlockedBy("has_coil", has(KVItems.COPPER_COIL.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.DRILLING_RIG.get())
                .pattern("SQS").pattern("PCP").pattern("SKS")
                .define('S', KVTags.Items.INGOTS_STEEL).define('Q', KVTags.Items.CIRCUITS).define('P', Items.PISTON)
                .define('C', KVItems.COPPER_COIL.get()).define('K', KVItems.HEAVY_LV_CABLE.get())
                .unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.STEEL_DRILL_BIT.get())
                .pattern("S S").pattern("SSS").pattern(" S ")
                .define('S', KVTags.Items.INGOTS_STEEL).unlockedBy("has_steel", has(KVTags.Items.INGOTS_STEEL)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KVItems.DIAMOND_DRILL_BIT.get())
                .pattern("D D").pattern("DSD").pattern(" S ")
                .define('D', Tags.Items.GEMS_DIAMOND).define('S', KVTags.Items.INGOTS_STEEL)
                .unlockedBy("has_diamond", has(Tags.Items.GEMS_DIAMOND)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.ELECTRIC_PUMP.get())
                .pattern("IBI").pattern("KPK").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('B', Tags.Items.BUCKETS_EMPTY).define('P', Items.PISTON)
                .define('K', KVItems.STANDARD_LV_CABLE.get())
                .unlockedBy("has_cable", has(KVItems.STANDARD_LV_CABLE.get())).save(out);
        // Tier 2: steel.
        machine(out, KVItems.FLOTATION_CELL.get(), Machine.FLOTATION_CELL, KVTags.Items.INGOTS_STEEL,
                "IPI", "ICI", "IKI", 'P', Items.PISTON, 'C', Items.CAULDRON);
        machine(out, KVItems.ROLLING_MILL.get(), Machine.ROLLING_MILL, KVTags.Items.INGOTS_STEEL,
                "IKI", "BPB", "III", 'B', Tags.Items.STORAGE_BLOCKS_IRON, 'P', Items.PISTON);
        machine(out, KVItems.COIL_WINDER.get(), Machine.COIL_WINDER, KVTags.Items.INGOTS_STEEL,
                "IKI", "CPC", "III", 'C', KVItems.COPPER_COIL.get(), 'P', Items.PISTON);
        machine(out, KVItems.CABLE_EXTRUDER.get(), Machine.CABLE_EXTRUDER, KVTags.Items.INGOTS_STEEL,
                "IKI", "FPF", "III", 'F', Items.FURNACE, 'P', Items.PISTON);
        machine(out, KVItems.HYDROGEN_ELECTROLYSER.get(), Machine.HYDROGEN_ELECTROLYSER, KVTags.Items.INGOTS_STEEL,
                "IKI", "NCN", "IBI", 'N', KVTags.Items.INGOTS_NICKEL, 'C', Items.CAULDRON, 'B', Tags.Items.BUCKETS_EMPTY);
        machine(out, KVItems.WAFER_SAW.get(), Machine.WAFER_SAW, KVTags.Items.INGOTS_STEEL,
                "IKI", "DPD", "IQI", 'D', Tags.Items.GEMS_DIAMOND, 'P', Items.PISTON, 'Q', KVTags.Items.CIRCUITS);
        machine(out, KVItems.PCB_ETCHER.get(), Machine.PCB_ETCHER, KVTags.Items.INGOTS_STEEL,
                "IKI", "GCG", "IQI", 'G', Tags.Items.GLASS_BLOCKS_COLORLESS, 'C', Items.CAULDRON,
                'Q', KVTags.Items.CIRCUITS);
        machine(out, KVItems.BATTERY_ASSEMBLER.get(), Machine.BATTERY_ASSEMBLER, KVTags.Items.INGOTS_STEEL,
                "IKI", "PQP", "III", 'P', Items.PISTON, 'Q', KVTags.Items.CIRCUITS);
        // Tier 3: MV supply, steel sheet, electronics.
        machine(out, KVItems.CHLOR_ALKALI_CELL.get(), Machine.CHLOR_ALKALI_CELL, KVTags.Items.PLATES_STEEL,
                "IKI", "NCN", "IQI", 'N', KVTags.Items.INGOTS_NICKEL, 'C', KVItems.ELECTROLYTIC_CELL.get(),
                'Q', KVTags.Items.CIRCUITS);
        machine(out, KVItems.POLYMER_REACTOR.get(), Machine.POLYMER_REACTOR, KVTags.Items.PLATES_STEEL,
                "IKI", "GCG", "IQI", 'G', Tags.Items.GLASS_BLOCKS_COLORLESS, 'C', Items.CAULDRON,
                'Q', KVTags.Items.CIRCUITS);
        machine(out, KVItems.CRYSTAL_PULLER.get(), Machine.CRYSTAL_PULLER, KVTags.Items.PLATES_STEEL,
                "IKI", "GFG", "IQI", 'G', Tags.Items.GLASS_BLOCKS_COLORLESS, 'F', KVItems.INDUCTION_FURNACE.get(),
                'Q', KVTags.Items.CIRCUITS);

        // Gas turbine station.
        Ingredient sheet = Ingredient.of(KVTags.Items.PLATES_STEEL);
        casing(out, KVItems.COMPRESSOR_CASING.get(), sheet, Items.IRON_BARS);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.COMBUSTION_CHAMBER.get())
                .pattern("NPN").pattern("PBP").pattern("NPN")
                .define('N', KVTags.Items.INGOTS_NICKEL).define('P', KVTags.Items.PLATES_STEEL)
                .define('B', Items.BLAST_FURNACE)
                .unlockedBy("has_compressor_casing", has(KVItems.COMPRESSOR_CASING.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FUEL_INTAKE.get())
                .pattern("C").pattern("B").pattern("H")
                .define('C', KVItems.COMPRESSOR_CASING.get()).define('B', Tags.Items.BUCKETS_EMPTY)
                .define('H', Items.IRON_BARS)
                .unlockedBy("has_compressor_casing", has(KVItems.COMPRESSOR_CASING.get())).save(out);
        controller(out, KVItems.GAS_TURBINE_CONTROLLER.get(), KVItems.COMPRESSOR_CASING.get(),
                KVTags.Items.ADVANCED_CIRCUITS);

        // Large arc furnace: lime-lined refractory, graphite electrodes, its own furnace transformer.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, KVItems.REFRACTORY_CASING.get(), 4)
                .pattern("PBP").pattern("BQB").pattern("PBP")
                .define('P', KVTags.Items.PLATES_STEEL).define('B', Items.BRICKS).define('Q', KVItems.QUICKLIME.get())
                .unlockedBy("has_quicklime", has(KVItems.QUICKLIME.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.GRAPHITE_ELECTRODE.get(), 2)
                .pattern("C").pattern("C").pattern("C").define('C', Tags.Items.STORAGE_BLOCKS_COAL)
                .unlockedBy("has_coal_block", has(Items.COAL_BLOCK)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.FURNACE_TRANSFORMER.get())
                .pattern("MMM").pattern("CTC").pattern("PPP")
                .define('M', KVItems.MV_INSULATOR.get()).define('C', KVItems.COPPER_COIL.get())
                .define('T', KVItems.PAD_TRANSFORMER.get()).define('P', KVTags.Items.PLATES_STEEL)
                .unlockedBy("has_pad_transformer", has(KVItems.PAD_TRANSFORMER.get())).save(out);
        controller(out, KVItems.LARGE_ARC_FURNACE_CONTROLLER.get(), KVItems.REFRACTORY_CASING.get(),
                KVTags.Items.ADVANCED_CIRCUITS);
    }

    /** The cable a machine is fed with: standard LV up to 7 kW, heavy LV above that, MV for MV machines. */
    private static ItemLike supplyCable(Machine machine) {
        if (machine.voltageClass == io.github.grumpydrago.kilovolt.sim.VoltageClass.MV) {
            return KVItems.MV_CABLE.get();
        }
        return machine.ratedWatts > 7_000 ? KVItems.HEAVY_LV_CABLE.get() : KVItems.STANDARD_LV_CABLE.get();
    }

    /** A machine block: 'I' is the frame material, 'K' its supply cable, the rest given as char/ingredient pairs. */
    private static void machine(RecipeOutput out, ItemLike result, Machine machine, TagKey<Item> frame,
                                String row1, String row2, String row3, Object... keys) {
        ShapedRecipeBuilder b = ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern(row1).pattern(row2).pattern(row3)
                .define('I', frame).define('K', supplyCable(machine));
        for (int i = 0; i < keys.length; i += 2) {
            char c = (Character) keys[i];
            Object v = keys[i + 1];
            if (v instanceof TagKey<?> tag) {
                @SuppressWarnings("unchecked") TagKey<Item> t = (TagKey<Item>) tag;
                b.define(c, t);
            } else {
                b.define(c, (ItemLike) v);
            }
        }
        b.unlockedBy("has_frame", has(frame)).save(out);
    }

    private static M m(Machine machine, String name, double joules) {
        return new M(machine, name, joules);
    }

    /** Builds a machine recipe. */
    private static final class M {
        private final Machine machine;
        private final String name;
        private final double joules;
        private final List<SizedIngredient> in = new ArrayList<>();
        private Optional<SizedFluidIngredient> fluid = Optional.empty();
        private ItemStack result = ItemStack.EMPTY;
        private Optional<ElectricRecipe.Byproduct> byproduct = Optional.empty();
        private FluidStack fluidOut = FluidStack.EMPTY;
        private boolean fuelScaled;

        M(Machine machine, String name, double joules) {
            this.machine = machine;
            this.name = name;
            this.joules = joules;
        }

        M in(TagKey<Item> tag, int count) {
            in.add(sized(Ingredient.of(tag), count));
            return this;
        }

        M in(ItemLike item, int count) {
            in.add(sized(Ingredient.of(item), count));
            return this;
        }

        M water(int mb) {
            return fluid(FluidTags.WATER, mb);
        }

        M fluid(TagKey<Fluid> tag, int mb) {
            fluid = Optional.of(SizedFluidIngredient.of(tag, mb));
            return this;
        }

        M out(ItemLike item, int count) {
            result = new ItemStack(item, count);
            return this;
        }

        M by(ItemLike item, int count, float chance) {
            byproduct = Optional.of(new ElectricRecipe.Byproduct(new ItemStack(item, count), chance));
            return this;
        }

        M fluidOut(Fluid f, int mb) {
            fluidOut = new FluidStack(f, mb);
            return this;
        }

        M fuelScaled() {
            fuelScaled = true;
            return this;
        }

        void save(RecipeOutput out) {
            out.accept(KiloVolt.id(machine.id() + "/" + name), new ElectricRecipe(machine, in, fluid, result,
                    byproduct, fluidOut, joules, fuelScaled), null);
        }
    }

    /** Machine upgrades: steel-plate cases with a control board. */
    private void upgrades(RecipeOutput out) {
        upgrade(out, KVItems.SPEED_UPGRADE.get(), "SRS", "CQC", "SRS", 'R', Tags.Items.DUSTS_REDSTONE,
                'C', KVItems.COPPER_COIL.get());
        upgrade(out, KVItems.EFFICIENCY_UPGRADE.get(), "SGS", "LQL", "SGS", 'G', Tags.Items.INGOTS_GOLD,
                'L', KVItems.LAMINATION.get());
        upgrade(out, KVItems.YIELD_UPGRADE.get(), "SDS", "PQP", "SDS", 'D', Tags.Items.GEMS_DIAMOND,
                'P', Items.PISTON);
        upgrade(out, KVItems.SOFT_STARTER.get(), "SKS", "TQT", "SSS", 'K', KVItems.STANDARD_LV_CABLE.get(),
                'T', KVTags.Items.SILICON);
        upgrade(out, KVItems.POWER_FACTOR_CORRECTOR.get(), "SAS", "PQP", "SSS", 'A', KVTags.Items.PLATES_ALUMINUM,
                'P', KVTags.Items.INSULATION);

        // Capacitor banks: aluminium foil wound with an insulating film, in a steel case.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.LV_CAPACITOR_BANK.get())
                .pattern("SPS").pattern("AQA").pattern("SKS")
                .define('S', KVTags.Items.PLATES_STEEL).define('P', KVTags.Items.INSULATION)
                .define('A', KVTags.Items.PLATES_ALUMINUM).define('Q', KVTags.Items.CIRCUITS)
                .define('K', KVItems.STANDARD_LV_CABLE.get())
                .unlockedBy("has_aluminium_sheet", has(KVTags.Items.PLATES_ALUMINUM)).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, KVItems.MV_CAPACITOR_BANK.get())
                .pattern("MVM").pattern("BBB").pattern("SSS")
                .define('M', KVItems.MV_INSULATOR.get()).define('V', KVItems.MV_CABLE.get())
                .define('B', KVItems.LV_CAPACITOR_BANK.get()).define('S', KVTags.Items.PLATES_STEEL)
                .unlockedBy("has_lv_capacitor_bank", has(KVItems.LV_CAPACITOR_BANK.get())).save(out);
    }

    private static void upgrade(RecipeOutput out, net.minecraft.world.item.Item result, String top, String mid,
                                String bottom, char a, Object aItem, char b, Object bItem) {
        var r = ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result).pattern(top).pattern(mid).pattern(bottom)
                .define('S', KVTags.Items.PLATES_STEEL).define('Q', KVTags.Items.CIRCUITS);
        for (Object[] d : new Object[][] {{a, aItem}, {b, bItem}}) {
            char key = (Character) d[0];
            if (d[1] instanceof TagKey<?> tag) {
                @SuppressWarnings("unchecked")
                TagKey<net.minecraft.world.item.Item> itemTag = (TagKey<net.minecraft.world.item.Item>) tag;
                r.define(key, itemTag);
            } else {
                r.define(key, (net.minecraft.world.level.ItemLike) d[1]);
            }
        }
        r.unlockedBy("has_circuit", has(KVTags.Items.CIRCUITS)).save(out);
    }
}
