package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Recipe types and serializers for the electric machines. */
public final class KVRecipeTypes {
    private KVRecipeTypes() {}

    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, KiloVolt.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, KiloVolt.MOD_ID);

    public static final Supplier<RecipeType<ElectricRecipe>> ARC_FURNACE =
            TYPES.register("arc_furnace", () -> RecipeType.simple(KiloVolt.id("arc_furnace")));
    public static final Supplier<RecipeType<ElectricRecipe>> ELECTROLYSIS =
            TYPES.register("electrolysis", () -> RecipeType.simple(KiloVolt.id("electrolysis")));

    public static final Supplier<RecipeSerializer<ElectricRecipe>> ARC_FURNACE_SERIALIZER = SERIALIZERS.register(
            "arc_furnace", () -> new ElectricRecipe.Serializer(ElectricRecipe.Machine.ARC_FURNACE));
    public static final Supplier<RecipeSerializer<ElectricRecipe>> ELECTROLYSIS_SERIALIZER = SERIALIZERS.register(
            "electrolysis", () -> new ElectricRecipe.Serializer(ElectricRecipe.Machine.ELECTROLYTIC_CELL));
}
