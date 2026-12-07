package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.registry.KVFluids;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Can a survival player actually make everything? Starting from vanilla items and what our ores drop, this
 * applies every loaded recipe (crafting, furnaces, stonecutter, and each machine's, a machine's only once the
 * machine itself is made, an 11 kV machine's only once there is MV cable and a transformer to feed it) until
 * nothing new turns up, then lists any KiloVolt item still out of reach.
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProgressionGameTests {
    private ProgressionGameTests() {}

    /** Creative / debug blocks with no survival recipe on purpose. */
    private static final Set<String> CREATIVE_ONLY = Set.of("creative_generator", "fe_load_bank");

    /** Reachable items and fluids. */
    record Reach(Set<Item> items, Set<Fluid> fluids) {}

    static Reach reach(GameTestHelper h, Predicate<ElectricRecipe.Machine> machineAllowed) {
        Set<Item> have = new HashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")) {
                have.add(item);
            }
        }
        // What mining our ores gives (silk touch gives the ore block itself).
        for (var drop : List.of(KVItems.BAUXITE, KVItems.RAW_LEAD, KVItems.RAW_NICKEL, KVItems.SPODUMENE, KVItems.SALT)) {
            have.add(drop.get());
        }
        for (var ore : List.of(KVItems.BAUXITE_ORE, KVItems.DEEPSLATE_BAUXITE_ORE, KVItems.GALENA_ORE,
                KVItems.DEEPSLATE_GALENA_ORE, KVItems.NICKEL_ORE, KVItems.DEEPSLATE_NICKEL_ORE, KVItems.SPODUMENE_ORE,
                KVItems.DEEPSLATE_SPODUMENE_ORE, KVItems.ROCK_SALT_ORE)) {
            have.add(ore.get());
        }
        Set<Fluid> fluids = new HashSet<>(List.of(Fluids.WATER, Fluids.LAVA));
        RegistryAccess access = h.getLevel().registryAccess();
        List<RecipeHolder<?>> recipes = new ArrayList<>(h.getLevel().getRecipeManager().getRecipes());
        boolean changed = true;
        while (changed) {
            changed = false;
            boolean mv = have.contains(KVItems.MV_CABLE.get()) && (have.contains(KVItems.PAD_TRANSFORMER.get())
                    || have.contains(KVItems.POLE_TRANSFORMER.get()));
            for (RecipeHolder<?> holder : recipes) {
                Recipe<?> r = holder.value();
                if (r instanceof ElectricRecipe e) {
                    ElectricRecipe.Machine m = e.machine();
                    boolean powered = m.voltageClass != VoltageClass.MV || mv;
                    if (!machineAllowed.test(m) || !have.contains(m.item()) || !powered) {
                        continue;
                    }
                    boolean itemsOk = e.ingredients().stream().allMatch(s -> any(s.ingredient(), have));
                    boolean fluidOk = e.fluidOrNull() == null
                            || Arrays.stream(e.fluidOrNull().getFluids()).anyMatch(f -> fluids.contains(f.getFluid()));
                    if (itemsOk && fluidOk) {
                        changed |= add(have, e.result());
                        if (e.byproduct().isPresent()) {
                            changed |= add(have, e.byproduct().get().item());
                        }
                        if (!e.fluidResult().isEmpty()) {
                            changed |= fluids.add(e.fluidResult().getFluid());
                        }
                    }
                } else if (r instanceof CraftingRecipe || r instanceof AbstractCookingRecipe
                        || r instanceof SingleItemRecipe) {
                    var ingredients = r.getIngredients();
                    if (ingredients.isEmpty() || r.isSpecial()) {
                        continue;
                    }
                    if (ingredients.stream().allMatch(i -> i.isEmpty() || any(i, have))) {
                        changed |= add(have, r.getResultItem(access));
                    }
                }
            }
            // Gases come out of a machine into a bucket.
            for (var gas : KVFluids.GASES) {
                if (fluids.contains(gas.fluid().get())) {
                    changed |= have.add(gas.bucket().get());
                }
            }
        }
        return new Reach(have, fluids);
    }

    private static boolean any(Ingredient ingredient, Set<Item> have) {
        for (ItemStack s : ingredient.getItems()) {
            if (have.contains(s.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static boolean add(Set<Item> have, ItemStack stack) {
        return !stack.isEmpty() && have.add(stack.getItem());
    }

    private static Set<String> missing(Reach reach, Iterable<? extends Item> wanted) {
        Set<String> missing = new TreeSet<>();
        for (Item item : wanted) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (!reach.items().contains(item) && !CREATIVE_ONLY.contains(path)) {
                missing.add(path);
            }
        }
        return missing;
    }

    /** Every KiloVolt item can be made in survival. */
    @GameTest(template = "empty_3x3", timeoutTicks = 40)
    public static void everythingIsReachable(GameTestHelper h) {
        Reach reach = reach(h, m -> true);
        List<Item> ours = KVItems.ITEMS.getEntries().stream().map(e -> (Item) e.get()).toList();
        Set<String> missing = missing(reach, ours);
        h.assertTrue(missing.isEmpty(), "unreachable in survival: " + missing);
        h.assertTrue(reach.fluids().contains(KVFluids.HYDROGEN.fluid().get())
                && reach.fluids().contains(KVFluids.CHLORINE.fluid().get()), "both gases made");
        h.succeed();
    }

    /**
     * No deadlock at 11 kV: the gear an MV supply needs (MV cable, transformers, a power station) comes from LV
     * machines alone, so the 11 kV machines are never needed to power themselves.
     */
    @GameTest(template = "empty_3x3", timeoutTicks = 40)
    public static void mvSupplyNeedsNoMvMachine(GameTestHelper h) {
        Reach reach = reach(h, m -> m.voltageClass != VoltageClass.MV);
        Set<String> missing = missing(reach, List.of(KVItems.MV_CABLE.get(), KVItems.PAD_TRANSFORMER.get(),
                KVItems.POLE_TRANSFORMER.get(), KVItems.MV_INSULATOR.get(), KVItems.MV_CIRCUIT_BREAKER.get(),
                KVItems.MV_OVERHEAD_LINE.get(), KVItems.GENERATOR_TERMINAL.get(), KVItems.STEAM_PLANT_CONTROLLER.get(),
                KVItems.BOILER_CASING.get(), KVItems.TURBINE_CASING.get(), KVItems.FIREBOX_HATCH.get(),
                KVItems.WATER_INTAKE.get(), KVItems.CHLOR_ALKALI_CELL.get(), KVItems.POLYMER_REACTOR.get(),
                KVItems.CRYSTAL_PULLER.get(), KVItems.RUBBER.get()));
        h.assertTrue(missing.isEmpty(), "needs an MV machine first: " + missing);
        h.succeed();
    }
}
