package io.github.grumpydrago.kilovolt.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.grumpydrago.kilovolt.registry.KVRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * A recipe for an electric machine: one or two inputs (with counts, in any slot), one output, and the electrical
 * energy it takes. The machine draws its rated power from the grid; a weak supply only makes it slower.
 *
 * <pre>
 * { "type": "kilovolt:arc_furnace",
 *   "ingredients": [ { "item": "minecraft:quartz", "count": 2 }, { "tag": "minecraft:coals" } ],
 *   "result": { "id": "kilovolt:silicon" },
 *   "energy": 150000 }                                   (joules)
 * </pre>
 */
public record ElectricRecipe(Machine machine, List<SizedIngredient> ingredients, ItemStack result, double energy)
        implements Recipe<MachineInput> {

    /** The machines and their rated draw. */
    public enum Machine {
        /** Silicon, steel and electrical steel: a small electric arc furnace, 20 kW. */
        ARC_FURNACE(20_000),
        /** Aluminium from alumina (Hall–Héroult): an electrolytic reduction cell, 20 kW. */
        ELECTROLYTIC_CELL(20_000);

        public final double ratedWatts;

        Machine(double ratedWatts) {
            this.ratedWatts = ratedWatts;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public RecipeType<ElectricRecipe> type() {
            return this == ARC_FURNACE ? KVRecipeTypes.ARC_FURNACE.get() : KVRecipeTypes.ELECTROLYSIS.get();
        }

        public RecipeSerializer<ElectricRecipe> serializer() {
            return this == ARC_FURNACE ? KVRecipeTypes.ARC_FURNACE_SERIALIZER.get()
                    : KVRecipeTypes.ELECTROLYSIS_SERIALIZER.get();
        }
    }

    public static final int MAX_INPUTS = 2;

    public ElectricRecipe {
        if (ingredients.isEmpty() || ingredients.size() > MAX_INPUTS) {
            throw new IllegalArgumentException("1 or 2 ingredients");
        }
        ingredients = List.copyOf(ingredients);
    }

    /** Seconds at full power. */
    public double seconds() {
        return energy / machine.ratedWatts;
    }

    /** "200 kJ at 20 kW · 10 s", for recipe viewers and the guide. */
    public net.minecraft.network.chat.Component info() {
        return net.minecraft.network.chat.Component.translatable("info.kilovolt.machine.energy",
                io.github.grumpydrago.kilovolt.grid.Units.energy(energy),
                io.github.grumpydrago.kilovolt.grid.Units.watts(machine.ratedWatts),
                io.github.grumpydrago.kilovolt.grid.Units.seconds(seconds()));
    }

    /** Every loaded recipe of {@code machine}'s type. */
    public static List<ElectricRecipe> all(net.minecraft.world.item.crafting.RecipeManager recipes, Machine machine) {
        return recipes.getAllRecipesFor(machine.type()).stream().map(h -> h.value()).toList();
    }

    /** Every ingredient is met by a different slot (any order). */
    @Override
    public boolean matches(MachineInput input, Level level) {
        return slotsFor(input) != null;
    }

    /** For each ingredient, the slot that supplies it; null if they aren't all there. */
    public int[] slotsFor(MachineInput input) {
        int[] slots = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            slots[i] = -1;
            for (int s = 0; s < input.size(); s++) {
                if (!used[s] && ingredients.get(i).test(input.getItem(s))) {
                    used[s] = true;
                    slots[i] = s;
                    break;
                }
            }
            if (slots[i] < 0) {
                return null;
            }
        }
        // Nothing else may sit in the input (it would never be used up).
        for (int s = 0; s < input.size(); s++) {
            if (!used[s] && !input.getItem(s).isEmpty()) {
                return null;
            }
        }
        return slots;
    }

    /** Whether {@code stack} is part of this recipe (for hoppers and hands putting things in). */
    public boolean uses(ItemStack stack) {
        for (SizedIngredient ing : ingredients) {
            if (ing.ingredient().test(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(MachineInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        ingredients.forEach(i -> list.add(i.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true; // not in the vanilla recipe book
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return machine.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return machine.type();
    }

    /** One serializer per machine (the machine isn't written in the JSON: the recipe type says it). */
    public static final class Serializer implements RecipeSerializer<ElectricRecipe> {
        private final MapCodec<ElectricRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, ElectricRecipe> stream;

        public Serializer(Machine machine) {
            this.codec = RecordCodecBuilder.mapCodec(i -> i.group(
                    SizedIngredient.FLAT_CODEC.listOf(1, MAX_INPUTS).fieldOf("ingredients")
                            .forGetter(ElectricRecipe::ingredients),
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ElectricRecipe::result),
                    Codec.doubleRange(1, 1e9).fieldOf("energy").forGetter(ElectricRecipe::energy)
            ).apply(i, (ings, result, energy) -> new ElectricRecipe(machine, ings, result, energy)));
            this.stream = StreamCodec.composite(
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS)), ElectricRecipe::ingredients,
                    ItemStack.STREAM_CODEC, ElectricRecipe::result,
                    ByteBufCodecs.DOUBLE, ElectricRecipe::energy,
                    (ings, result, energy) -> new ElectricRecipe(machine, new ArrayList<>(ings), result, energy));
        }

        @Override
        public MapCodec<ElectricRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ElectricRecipe> streamCodec() {
            return stream;
        }
    }
}
