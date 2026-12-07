package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A recipe type and serializer for each electric machine, named by {@link Machine#recipeId}
 * ({@code kilovolt:arc_furnace}, {@code kilovolt:electrolysis}, {@code kilovolt:crushing}...).
 */
public final class KVRecipeTypes {
    private KVRecipeTypes() {}

    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, KiloVolt.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, KiloVolt.MOD_ID);

    public static final DeferredRegister<net.neoforged.neoforge.common.crafting.IngredientType<?>> INGREDIENT_TYPES =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.INGREDIENT_TYPES,
                    KiloVolt.MOD_ID);
    public static final Supplier<net.neoforged.neoforge.common.crafting.IngredientType<
            io.github.grumpydrago.kilovolt.recipe.ThreePoleBreakerIngredient>> THREE_POLE_BREAKER =
            INGREDIENT_TYPES.register("three_pole_breaker", () -> new net.neoforged.neoforge.common.crafting.IngredientType<>(
                    io.github.grumpydrago.kilovolt.recipe.ThreePoleBreakerIngredient.CODEC));

    private static final Map<Machine, Supplier<RecipeType<ElectricRecipe>>> RECIPE_TYPES = new EnumMap<>(Machine.class);
    private static final Map<Machine, Supplier<RecipeSerializer<ElectricRecipe>>> RECIPE_SERIALIZERS =
            new EnumMap<>(Machine.class);

    static {
        for (Machine m : Machine.values()) {
            RECIPE_TYPES.put(m, TYPES.register(m.recipeId, () -> RecipeType.simple(KiloVolt.id(m.recipeId))));
            RECIPE_SERIALIZERS.put(m, SERIALIZERS.register(m.recipeId, () -> new ElectricRecipe.Serializer(m)));
        }
    }

    public static RecipeType<ElectricRecipe> type(Machine machine) {
        return RECIPE_TYPES.get(machine).get();
    }

    public static RecipeSerializer<ElectricRecipe> serializer(Machine machine) {
        return RECIPE_SERIALIZERS.get(machine).get();
    }
}
