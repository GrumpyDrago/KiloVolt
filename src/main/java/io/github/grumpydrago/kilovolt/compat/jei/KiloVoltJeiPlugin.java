package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.compat.info.ConductorGuide;
import io.github.grumpydrago.kilovolt.compat.info.FuelGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import java.util.List;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import org.jetbrains.annotations.Nullable;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;

/**
 * JEI integration: a "Power Station" page for each multiblock (3D view, blocks needed, what it does) and a
 * "Cables &amp; Lines" chart, the electric machines' recipes and the liquid fuels (from any mod). Discovered by annotation, so never loaded when JEI is absent.
 */
@JeiPlugin
public final class KiloVoltJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = KiloVolt.id("jei_plugin");
    private static @Nullable IJeiRuntime runtime;
    public static final RecipeType<StructureGuide> STRUCTURES =
            RecipeType.create(KiloVolt.MOD_ID, "power_station", StructureGuide.class);
    public static final RecipeType<ConductorGuide> CONDUCTORS =
            RecipeType.create(KiloVolt.MOD_ID, "conductors", ConductorGuide.class);

    public static final RecipeType<FuelGuide> FUELS =
            RecipeType.create(KiloVolt.MOD_ID, "liquid_fuels", FuelGuide.class);

    public static final RecipeType<ElectricRecipe> ARC_FURNACE =
            RecipeType.create(KiloVolt.MOD_ID, "arc_furnace", ElectricRecipe.class);
    public static final RecipeType<ElectricRecipe> ELECTROLYSIS =
            RecipeType.create(KiloVolt.MOD_ID, "electrolysis", ElectricRecipe.class);

    static RecipeType<ElectricRecipe> type(Machine machine) {
        return machine == Machine.ARC_FURNACE ? ARC_FURNACE : ELECTROLYSIS;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new StructureCategory(gui), new ConductorCategory(gui),
                new MachineCategory(gui, Machine.ARC_FURNACE), new MachineCategory(gui, Machine.ELECTROLYTIC_CELL), new FuelCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(STRUCTURES, StructureGuide.all());
        registration.addRecipes(CONDUCTORS, ConductorGuide.all());
        registration.addRecipes(FUELS, FuelGuide.all());
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null) {
            for (Machine m : Machine.values()) {
                registration.addRecipes(type(m), ElectricRecipe.all(level.getRecipeManager(), m));
            }
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    /** Opens one of our categories (dev screenshots). */
    public static void showCategory(String path) {
        if (runtime != null) {
            RecipeType<?> type = switch (path) {
                case "conductors" -> CONDUCTORS;
                case "arc_furnace" -> ARC_FURNACE;
                case "electrolysis" -> ELECTROLYSIS;
                case "liquid_fuels" -> FUELS;
                default -> STRUCTURES;
            };
            runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(type));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (StructureGuide s : StructureGuide.all()) {
            registration.addRecipeCatalyst(s.controller(), STRUCTURES);
        }
        registration.addRecipeCatalyst(KVItems.ARC_FURNACE.get(), ARC_FURNACE);
        registration.addRecipeCatalyst(KVItems.ELECTROLYTIC_CELL.get(), ELECTROLYSIS);
        registration.addRecipeCatalyst(KVItems.DIESEL_GENERATOR.get(), FUELS);
        registration.addRecipeCatalyst(KVItems.FIREBOX_HATCH.get(), FUELS);
    }
}
