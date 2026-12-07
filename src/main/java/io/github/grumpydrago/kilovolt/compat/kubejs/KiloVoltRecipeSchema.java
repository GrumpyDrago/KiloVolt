package io.github.grumpydrago.kilovolt.compat.kubejs;

import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.BooleanComponent;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.component.ItemStackComponent;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponentType;
import dev.latvian.mods.kubejs.recipe.component.SimpleRecipeComponent;
import dev.latvian.mods.kubejs.recipe.component.SizedFluidIngredientComponent;
import dev.latvian.mods.kubejs.recipe.component.SizedIngredientComponent;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.util.IntBounds;
import dev.latvian.mods.rhino.type.TypeInfo;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * The KubeJS schema shared by every machine's recipe type ({@code kilovolt:crushing}, {@code kilovolt:rolling} ...),
 * mirroring the recipe JSON:
 *
 * <pre>
 * event.recipes.kilovolt.crushing('2x kilovolt:crushed_iron_ore', ['minecraft:raw_iron'], 120000)
 *   .byproduct({item: 'minecraft:flint', chance: 0.25})
 * event.recipes.kilovolt.water_electrolysis('', [], 400000)
 *   .fluid('minecraft:water', 500).fluidResult('kilovolt:hydrogen 500')
 * </pre>
 *
 * Arguments: result (an item, or {@code ''} when it only makes a fluid), ingredients (up to two, {@code '2x ...'} for
 * counts), energy in joules. Then optional {@code fluid(...)}, {@code fluidResult(...)}, {@code byproduct(...)}.
 */
final class KiloVoltRecipeSchema {
    private KiloVoltRecipeSchema() {}

    /** A byproduct: {@code {item: '...', chance: 0.25}}, or just an item for a sure one. */
    static final RecipeComponentType<ElectricRecipe.Byproduct> BYPRODUCT = RecipeComponentType.unit(
            KiloVolt.id("byproduct"), type -> new SimpleRecipeComponent<>(type, ElectricRecipe.Byproduct.CODEC,
                    TypeInfo.of(ElectricRecipe.Byproduct.class)) {
                @Override
                public ElectricRecipe.Byproduct wrap(RecipeScriptContext cx, Object from) {
                    if (from instanceof ElectricRecipe.Byproduct b) {
                        return b;
                    }
                    if (from instanceof Map<?, ?> map) {
                        ItemStack item = ItemStackComponent.ITEM_STACK.instance().wrap(cx, map.get("item"));
                        float chance = map.get("chance") instanceof Number n ? n.floatValue() : 1;
                        return new ElectricRecipe.Byproduct(item, chance);
                    }
                    return new ElectricRecipe.Byproduct(ItemStackComponent.ITEM_STACK.instance().wrap(cx, from), 1);
                }
            });

    static final RecipeKey<ItemStack> RESULT = ItemStackComponent.OPTIONAL_ITEM_STACK.outputKey("result")
            .optional(ItemStack.EMPTY);
    static final RecipeKey<List<SizedIngredient>> INGREDIENTS = SizedIngredientComponent.FLAT.instance().asList()
            .withBounds(IntBounds.of(0, ElectricRecipe.MAX_INPUTS)).inputKey("ingredients").optional(List.of());
    static final RecipeKey<Double> ENERGY = NumberComponent.POSITIVE_DOUBLE.otherKey("energy");
    static final RecipeKey<SizedFluidIngredient> FLUID = SizedFluidIngredientComponent.FLAT.inputKey("fluid")
            .defaultOptional();
    static final RecipeKey<FluidStack> FLUID_RESULT = FluidStackComponent.FLUID_STACK.outputKey("fluid_result")
            .functionNames("fluidResult").defaultOptional();
    static final RecipeKey<ElectricRecipe.Byproduct> BYPRODUCT_KEY = BYPRODUCT.outputKey("byproduct")
            .defaultOptional();
    static final RecipeKey<Boolean> FUEL_SCALED = BooleanComponent.BOOLEAN.otherKey("fuel_scaled")
            .functionNames("fuelScaled").optional(false);

    /** KubeJS wants the required key first; the constructor still reads (result, ingredients, energy). */
    static final RecipeSchema SCHEMA = new RecipeSchema(ENERGY, RESULT, INGREDIENTS, FLUID, FLUID_RESULT,
            BYPRODUCT_KEY, FUEL_SCALED).constructor(RESULT, INGREDIENTS, ENERGY);

}
