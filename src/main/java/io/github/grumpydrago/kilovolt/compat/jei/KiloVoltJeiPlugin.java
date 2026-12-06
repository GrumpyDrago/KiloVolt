package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.compat.info.ConductorGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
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
 * "Cables &amp; Lines" chart. Discovered by annotation, so never loaded when JEI is absent.
 */
@JeiPlugin
public final class KiloVoltJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = KiloVolt.id("jei_plugin");
    private static @Nullable IJeiRuntime runtime;
    public static final RecipeType<StructureGuide> STRUCTURES =
            RecipeType.create(KiloVolt.MOD_ID, "power_station", StructureGuide.class);
    public static final RecipeType<ConductorGuide> CONDUCTORS =
            RecipeType.create(KiloVolt.MOD_ID, "conductors", ConductorGuide.class);

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new StructureCategory(gui), new ConductorCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(STRUCTURES, StructureGuide.all());
        registration.addRecipes(CONDUCTORS, ConductorGuide.all());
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
            runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(path.equals(CONDUCTORS.getUid().getPath()) ? CONDUCTORS
                    : STRUCTURES));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (StructureGuide s : StructureGuide.all()) {
            registration.addRecipeCatalyst(s.controller(), STRUCTURES);
        }
    }
}
