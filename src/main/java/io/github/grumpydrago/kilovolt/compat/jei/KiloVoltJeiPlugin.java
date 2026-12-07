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

    private static final java.util.Map<Machine, RecipeType<ElectricRecipe>> MACHINES =
            new java.util.EnumMap<>(Machine.class);

    static {
        for (Machine m : Machine.values()) {
            MACHINES.put(m, RecipeType.create(KiloVolt.MOD_ID, m.recipeId, ElectricRecipe.class));
        }
    }

    static RecipeType<ElectricRecipe> type(Machine machine) {
        return MACHINES.get(machine);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    /** Keeps JEI's item list off the machine screen's upgrade tab. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(io.github.grumpydrago.kilovolt.client.screen.MachineScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<>() {
                    @Override
                    public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(
                            io.github.grumpydrago.kilovolt.client.screen.MachineScreen screen) {
                        var tab = screen.upgradeTab();
                        return tab == null ? List.of() : List.of(tab);
                    }
                });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new StructureCategory(gui), new ConductorCategory(gui), new FuelCategory(gui));
        for (Machine m : Machine.values()) {
            registration.addRecipeCategories(new MachineCategory(gui, m));
        }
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
                case "liquid_fuels" -> FUELS;
                default -> MACHINES.values().stream().filter(t -> t.getUid().getPath().equals(path))
                        .findFirst().<RecipeType<?>>map(t -> t).orElse(STRUCTURES);
            };
            runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(type));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (StructureGuide s : StructureGuide.all()) {
            registration.addRecipeCatalyst(s.controller(), STRUCTURES);
        }
        for (Machine m : Machine.values()) {
            registration.addRecipeCatalyst(m.item(), type(m));
        }
        registration.addRecipeCatalyst(KVItems.LARGE_ARC_FURNACE_CONTROLLER.get(), type(Machine.ARC_FURNACE));
        registration.addRecipeCatalyst(Machine.INDUCTION_FURNACE.item(), mezz.jei.api.constants.RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(KVItems.DIESEL_GENERATOR.get(), FUELS);
        registration.addRecipeCatalyst(KVItems.FIREBOX_HATCH.get(), FUELS);
    }
}
