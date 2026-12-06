package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.compat.info.FuelGuide;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Liquid fuels: a bucket of each, with its heat and what it runs. */
final class FuelCategory implements IRecipeCategory<FuelGuide> {
    static final int WIDTH = 170;
    static final int HEIGHT = 36;

    private final IDrawable icon;

    FuelCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(KVItems.DIESEL_GENERATOR.get());
    }

    @Override
    public RecipeType<FuelGuide> getRecipeType() {
        return KiloVoltJeiPlugin.FUELS;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("category.kilovolt.liquid_fuels");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FuelGuide f, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 1, 1).setStandardSlotBackground()
                .addFluidStack(f.fluid(), 1000);
    }

    @Override
    public void draw(FuelGuide f, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        List<Component> lines = f.lines();
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(Minecraft.getInstance().font, lines.get(i), 22, 1 + 11 * i, 0xFF404040, false);
        }
    }
}
