package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import io.github.grumpydrago.kilovolt.compat.info.StructureRenderer;
import java.util.Map;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** One power station: the blocks it takes down the left, a 3D view, the controller on the right. */
final class StructureCategory implements IRecipeCategory<StructureGuide> {
    static final int WIDTH = 170;
    static final int HEIGHT = 128;
    private static final int VIEW_X = 22;
    private static final int VIEW_Y = 2;
    private static final int VIEW_W = WIDTH - 44;
    private static final int VIEW_H = HEIGHT - 16;

    private final IDrawable icon;

    StructureCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(KVBlocks.STEAM_PLANT_CONTROLLER.get());
    }

    @Override
    public RecipeType<StructureGuide> getRecipeType() {
        return KiloVoltJeiPlugin.STRUCTURES;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("category.kilovolt.power_station");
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
    public void setRecipe(IRecipeLayoutBuilder builder, StructureGuide s, IFocusGroup focuses) {
        int i = 0;
        for (Map.Entry<Block, Integer> e : s.materials().entrySet()) {
            if (e.getKey() == s.controller()) {
                continue;
            }
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 1 + 18 * i++)
                    .setStandardSlotBackground()
                    .addItemStack(new ItemStack(e.getKey(), e.getValue()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 18, 1)
                .setStandardSlotBackground()
                .addItemLike(s.controller());
    }

    @Override
    public void draw(StructureGuide s, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        StructureRenderer.render(g, s, VIEW_X, VIEW_Y, VIEW_W, VIEW_H);
        g.drawString(Minecraft.getInstance().font, StructureRenderer.summary(s), VIEW_X, HEIGHT - 10, 0xFF404040,
                false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, StructureGuide s, IRecipeSlotsView slots, double mouseX,
            double mouseY) {
        if (mouseX >= VIEW_X && mouseX < VIEW_X + VIEW_W && mouseY >= VIEW_Y && mouseY < VIEW_Y + VIEW_H) {
            tooltip.addAll(StructureRenderer.description(s));
        }
    }
}
