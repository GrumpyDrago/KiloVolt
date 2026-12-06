package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.compat.info.ConductorGuide;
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

/** The cable chart: one cable or overhead line per page row, with its rating. */
final class ConductorCategory implements IRecipeCategory<ConductorGuide> {
    static final int WIDTH = 170;
    static final int HEIGHT = 44;

    private final IDrawable icon;

    ConductorCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(KVItems.STANDARD_LV_CABLE.get());
    }

    @Override
    public RecipeType<ConductorGuide> getRecipeType() {
        return KiloVoltJeiPlugin.CONDUCTORS;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("category.kilovolt.conductors");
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
    public void setRecipe(IRecipeLayoutBuilder builder, ConductorGuide c, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.OUTPUT, 1, 1).setStandardSlotBackground().addItemLike(c.item());
    }

    @Override
    public void draw(ConductorGuide c, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        List<Component> lines = c.lines();
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(Minecraft.getInstance().font, lines.get(i), 22, 1 + 11 * i, 0xFF404040, false);
        }
    }
}
