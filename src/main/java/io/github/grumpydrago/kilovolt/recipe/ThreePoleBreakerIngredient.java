package io.github.grumpydrago.kilovolt.recipe;

import com.mojang.serialization.MapCodec;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.registry.KVRecipeTypes;
import java.util.stream.Stream;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

/**
 * A three-pole LV circuit breaker of any rating and curve (not a cheap single-pole one): for devices built around
 * one, such as the RCD and frequency relay. JSON: {@code {"type": "kilovolt:three_pole_breaker"}}.
 */
public final class ThreePoleBreakerIngredient implements ICustomIngredient {
    public static final ThreePoleBreakerIngredient INSTANCE = new ThreePoleBreakerIngredient();
    public static final MapCodec<ThreePoleBreakerIngredient> CODEC = MapCodec.unit(INSTANCE);

    private ThreePoleBreakerIngredient() {}

    public static Ingredient of() {
        return INSTANCE.toVanilla();
    }

    @Override
    public boolean test(ItemStack stack) {
        return stack.is(KVItems.CIRCUIT_BREAKER.get()) && !ProtectionItem.spec(stack).singlePole();
    }

    @Override
    public Stream<ItemStack> getItems() {
        return Stream.of(new ItemStack(KVItems.CIRCUIT_BREAKER.get()));
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return KVRecipeTypes.THREE_POLE_BREAKER.get();
    }
}
