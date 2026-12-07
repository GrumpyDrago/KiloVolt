package io.github.grumpydrago.kilovolt.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.neoforge.NeoForgeEmiIngredient;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.compat.info.ConductorGuide;
import io.github.grumpydrago.kilovolt.compat.info.FuelGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureRenderer;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

/**
 * EMI integration: the same pages as JEI (power stations, cable chart, machines, liquid fuels). Discovered by annotation, so never
 * loaded when EMI is absent.
 */
@EmiEntrypoint
public final class KiloVoltEmiPlugin implements EmiPlugin {
    static final EmiRecipeCategory STRUCTURES = new EmiRecipeCategory(KiloVolt.id("power_station"),
            EmiStack.of(KVBlocks.STEAM_PLANT_CONTROLLER.get()));
    static final EmiRecipeCategory CONDUCTORS = new EmiRecipeCategory(KiloVolt.id("conductors"),
            EmiStack.of(KVItems.STANDARD_LV_CABLE.get()));

    static final EmiRecipeCategory FUELS = new EmiRecipeCategory(KiloVolt.id("liquid_fuels"),
            EmiStack.of(KVItems.DIESEL_GENERATOR.get()));

    @Override
    public void register(EmiRegistry registry) {
        registry.addExclusionArea(io.github.grumpydrago.kilovolt.client.screen.MachineScreen.class, (screen, add) -> {
            var tab = screen.upgradeTab();
            if (tab != null) {
                add.accept(new dev.emi.emi.api.widget.Bounds(tab.getX(), tab.getY(), tab.getWidth(), tab.getHeight()));
            }
        });
        for (Machine m : Machine.values()) {
            EmiRecipeCategory category = new EmiRecipeCategory(KiloVolt.id(m.recipeId), EmiStack.of(m.item()));
            registry.addCategory(category);
            registry.addWorkstation(category, EmiStack.of(m.item()));
            if (m == Machine.ARC_FURNACE) {
                registry.addWorkstation(category, EmiStack.of(KVItems.LARGE_ARC_FURNACE_CONTROLLER.get()));
            }
            for (var holder : registry.getRecipeManager().getAllRecipesFor(m.type())) {
                registry.addRecipe(new MachineRecipe(category, holder.id(), holder.value()));
            }
        }
        registry.addWorkstation(dev.emi.emi.api.recipe.VanillaEmiRecipeCategories.SMELTING,
                EmiStack.of(Machine.INDUCTION_FURNACE.item()));
        registry.addCategory(STRUCTURES);
        registry.addCategory(CONDUCTORS);
        for (StructureGuide s : StructureGuide.all()) {
            registry.addWorkstation(STRUCTURES, EmiStack.of(s.controller()));
            registry.addRecipe(new StructureRecipe(s));
        }
        for (ConductorGuide c : ConductorGuide.all()) {
            registry.addRecipe(new ConductorRecipe(c));
        }
        registry.addCategory(FUELS);
        registry.addWorkstation(FUELS, EmiStack.of(KVItems.DIESEL_GENERATOR.get()));
        registry.addWorkstation(FUELS, EmiStack.of(KVItems.FIREBOX_HATCH.get()));
        for (FuelGuide f : FuelGuide.all()) {
            registry.addRecipe(new FuelRecipe(f));
        }
    }

    private static final class FuelRecipe extends BasicEmiRecipe {
        private final FuelGuide f;

        FuelRecipe(FuelGuide f) {
            super(FUELS, KiloVolt.id("/liquid_fuels/" + f.path()), 170, 36);
            this.f = f;
            inputs.add(EmiStack.of(f.fluid(), 1000));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.getFirst(), 0, 0);
            List<Component> lines = f.lines();
            for (int i = 0; i < lines.size(); i++) {
                widgets.addText(lines.get(i), 22, 1 + 11 * i, 0xFF404040, false);
            }
        }
    }

    private static final class StructureRecipe extends BasicEmiRecipe {
        private static final int W = 170;
        private static final int H = 128;
        private final StructureGuide s;

        StructureRecipe(StructureGuide s) {
            super(STRUCTURES, KiloVolt.id("/power_station/" + s.id()), W, H);
            this.s = s;
            for (Map.Entry<Block, Integer> e : s.materials().entrySet()) {
                if (e.getKey() != s.controller()) {
                    inputs.add(EmiStack.of(e.getKey(), e.getValue()));
                }
            }
            outputs.add(EmiStack.of(s.controller()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            for (int i = 0; i < inputs.size(); i++) {
                widgets.addSlot(inputs.get(i), 0, 18 * i);
            }
            widgets.addSlot(outputs.getFirst(), W - 18, 0).recipeContext(this);
            int vx = 22;
            int vw = W - 44;
            int vh = H - 16;
            widgets.addDrawable(vx, 2, vw, vh, (g, mx, my, delta) -> StructureRenderer.render(g, s, 0, 0, vw, vh));
            widgets.addTooltipText(StructureRenderer.description(s), vx, 2, vw, vh);
            widgets.addText(StructureRenderer.summary(s), vx, H - 10, 0xFF404040, false);
        }
    }

    private static final class MachineRecipe extends BasicEmiRecipe {
        private final ElectricRecipe recipe;
        private final boolean fluidIn;

        MachineRecipe(EmiRecipeCategory category, net.minecraft.resources.ResourceLocation id, ElectricRecipe recipe) {
            super(category, id, 150, 34);
            this.recipe = recipe;
            this.fluidIn = recipe.fluidOrNull() != null;
            if (fluidIn) {
                inputs.add(NeoForgeEmiIngredient.of(recipe.fluidOrNull()));
            }
            for (var in : recipe.ingredients()) {
                inputs.add(NeoForgeEmiIngredient.of(in));
            }
            if (!recipe.result().isEmpty()) {
                outputs.add(EmiStack.of(recipe.result()));
            }
            recipe.byproduct().ifPresent(b -> outputs.add(EmiStack.of(b.item()).setChance(b.chance())));
            if (!recipe.fluidResult().isEmpty()) {
                outputs.add(NeoForgeEmiStack.of(recipe.fluidResult()));
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int i = 0;
            if (fluidIn) {
                widgets.addSlot(inputs.getFirst(), 0, 0);
                i = 1;
            }
            for (int s = 0; i < inputs.size(); i++, s++) {
                widgets.addSlot(inputs.get(i), 20 + 18 * s, 0);
            }
            widgets.addTexture(dev.emi.emi.api.render.EmiTexture.EMPTY_ARROW, 58, 1);
            for (int o = 0; o < outputs.size(); o++) {
                widgets.addSlot(outputs.get(o), 84 + 18 * o, 0).recipeContext(this);
            }
            widgets.addText(recipe.info(), 0, 24, 0xFF404040, false);
        }
    }

    private static final class ConductorRecipe extends BasicEmiRecipe {
        private final ConductorGuide c;

        ConductorRecipe(ConductorGuide c) {
            super(CONDUCTORS, KiloVolt.id("/conductors/" + BuiltInRegistries.ITEM.getKey(c.item()).getPath()),
                    170, 44);
            this.c = c;
            outputs.add(EmiStack.of(c.item()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(outputs.getFirst(), 0, 0).recipeContext(this);
            List<Component> lines = c.lines();
            for (int i = 0; i < lines.size(); i++) {
                widgets.addText(lines.get(i), 22, 1 + 11 * i, 0xFF404040, false);
            }
        }
    }
}
