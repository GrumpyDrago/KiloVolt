package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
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
    }
}
