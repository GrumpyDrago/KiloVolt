package io.github.grumpydrago.kilovolt.compat.jei;

import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe.Machine;
import java.util.Arrays;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * One electric machine's recipes: an optional fluid in, up to two items in, the product, an optional chance
 * byproduct and an optional fluid out, and the energy it takes.
 */
final class MachineCategory implements IRecipeCategory<ElectricRecipe> {
    static final int WIDTH = 150;
    static final int HEIGHT = 38;
    /** Slots sit this far down, so the big output slot's frame fits above. */
    static final int Y = 5;
    static final int FLUID_IN_X = 0;
    static final int ITEMS_X = 20;
    static final int ARROW_X = 58;
    static final int OUT_X = 84;

    private final Machine machine;
    private final IDrawable icon;
    private final IDrawable arrow;

    MachineCategory(IGuiHelper gui, Machine machine) {
        this.machine = machine;
        this.icon = gui.createDrawableItemLike(machine.item());
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public RecipeType<ElectricRecipe> getRecipeType() {
        return KiloVoltJeiPlugin.type(machine);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("category.kilovolt." + machine.recipeId);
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
        var fluid = recipe.fluidOrNull();
        if (fluid != null) {
            builder.addSlot(RecipeIngredientRole.INPUT, FLUID_IN_X + 1, Y).setStandardSlotBackground()
                    .setFluidRenderer(fluid.amount(), false, 16, 16)
                    .addIngredients(NeoForgeTypes.FLUID_STACK, Arrays.asList(fluid.getFluids()));
        }
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            var in = recipe.ingredients().get(i);
            builder.addSlot(RecipeIngredientRole.INPUT, ITEMS_X + 1 + 18 * i, Y).setStandardSlotBackground()
                    .addItemStacks(Arrays.asList(in.getItems()));
        }
        int x = OUT_X;
        if (!recipe.result().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, x + 5, Y).setOutputSlotBackground()
                    .addItemStack(recipe.result());
            x += 28;
        }
        if (recipe.byproduct().isPresent()) {
            var by = recipe.byproduct().get();
            Component chance = Component.translatable("gui.kilovolt.machine.chance",
                    Math.round(by.chance() * 100)).withStyle(ChatFormatting.GOLD);
            builder.addSlot(RecipeIngredientRole.OUTPUT, x + 1, Y).setStandardSlotBackground()
                    .addItemStack(by.item())
                    .addRichTooltipCallback((view, tooltip) -> tooltip.add(chance));
            x += 18;
        }
        if (!recipe.fluidResult().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, x + 1, Y).setStandardSlotBackground()
                    .setFluidRenderer(recipe.fluidResult().getAmount(), false, 16, 16)
                    .addIngredients(NeoForgeTypes.FLUID_STACK, List.of(recipe.fluidResult()));
        }
    }

    @Override
    public void draw(ElectricRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, ARROW_X, Y);
        g.drawString(Minecraft.getInstance().font, recipe.info(), 1, 28, 0xFF404040, false);
    }
}
