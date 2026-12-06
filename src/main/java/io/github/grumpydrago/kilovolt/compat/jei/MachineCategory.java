package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.Arrays;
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

/** Arc furnace or electrolytic cell recipes: up to two inputs, the output, and the energy it takes. */
final class MachineCategory implements IRecipeCategory<ElectricRecipe> {
    static final int WIDTH = 140;
    static final int HEIGHT = 32;

    private final Machine machine;
    private final IDrawable icon;
    private final IDrawable arrow;

    MachineCategory(IGuiHelper gui, Machine machine) {
        this.machine = machine;
        this.icon = gui.createDrawableItemLike(machine == Machine.ARC_FURNACE ? KVItems.ARC_FURNACE.get()
                : KVItems.ELECTROLYTIC_CELL.get());
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public RecipeType<ElectricRecipe> getRecipeType() {
        return KiloVoltJeiPlugin.type(machine);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("category.kilovolt." + KiloVoltJeiPlugin.type(machine).getUid().getPath());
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
    public void setRecipe(IRecipeLayoutBuilder builder, ElectricRecipe recipe, IFocusGroup focuses) {
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            var in = recipe.ingredients().get(i);
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + 18 * i, 1).setStandardSlotBackground()
                    .addItemStacks(Arrays.asList(in.getItems()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 71, 1).setOutputSlotBackground()
                .addItemStack(recipe.result());
    }

    @Override
    public void draw(ElectricRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, 42, 1);
        g.drawString(Minecraft.getInstance().font, recipe.info(), 1, 22, 0xFF404040, false);
    }
}
