package io.github.grumpydrago.kilovolt.client.screen;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * An electric machine's screen: input tank, inputs → progress → output and byproduct, output tank, and the power
 * it draws.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int TANK_Y = 28;
    private static final int TANK_W = 12;
    private static final int TANK_H = 24;
    private static final int IN_TANK_X = 16;
    private static final int OUT_TANK_X = 155;
    /** The upgrade tab, relative to the panel. */
    private static final int TAB_X = 172;
    private static final int TAB_Y = 4;
    private static final int TAB_W = 32;
    private static final int TAB_H = 46;

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        if (menu.hasUpgrades()) {
            Panels.panel(g, x + TAB_X, y + TAB_Y, TAB_W, TAB_H);
        }
        Panels.panel(g, x, y, imageWidth, imageHeight);
        Panels.slots(g, menu, x, y);
        // progress arrow: a bar between the inputs and the output
        Panels.bar(g, x + 80, y + 40, 28, 6, menu.progress(), 0xFFE8B030);
        // power: drawn / rated
        double rated = menu.ratedWatts();
        double f = rated > 0 ? menu.drawnWatts() / rated : 0;
        Panels.bar(g, x + 8, y + 56, 160, 4, f, f >= 0.9 ? 0xFF4CC24C : 0xFFD0A020);
        if (menu.machine().inputTank > 0 && !isLargeFurnace()) {
            tank(g, x + IN_TANK_X, y + TANK_Y, menu.inputFluid(), menu.machine().inputTank);
        }
        if (menu.machine().outputTank > 0 && !isLargeFurnace()) {
            tank(g, x + OUT_TANK_X, y + TANK_Y, menu.outputFluid(), menu.machine().outputTank);
        }
    }

    /** The upgrade tab on screen, or null if there is none (for recipe viewers to keep clear of). */
    public net.minecraft.client.renderer.Rect2i upgradeTab() {
        return menu.hasUpgrades() ? new net.minecraft.client.renderer.Rect2i(leftPos + TAB_X, topPos + TAB_Y, TAB_W,
                TAB_H) : null;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        var tab = upgradeTab();
        if (tab != null && tab.contains((int) mouseX, (int) mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    /** The large arc furnace shares the arc furnace's recipes but has no tanks. */
    private boolean isLargeFurnace() {
        return !(Minecraft.getInstance().level != null && Minecraft.getInstance().level.getBlockState(menu.pos())
                .getBlock() instanceof io.github.grumpydrago.kilovolt.block.MachineBlock);
    }

    /** A vertical tank gauge filled with the fluid's own texture. */
    private static void tank(GuiGraphics g, int x, int y, FluidStack fluid, int capacity) {
        Panels.inset(g, x, y, TANK_W, TANK_H);
        if (fluid.isEmpty()) {
            return;
        }
        int filled = (int) Math.ceil(Math.min(1.0, fluid.getAmount() / (double) capacity) * TANK_H);
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ext.getStillTexture(fluid));
        int tint = ext.getTintColor(fluid);
        g.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1f);
        for (int drawn = 0; drawn < filled; drawn += 16) {
            int h = Math.min(16, filled - drawn);
            g.blit(x, y + TANK_H - drawn - h, 0, TANK_W, h, sprite);
        }
        g.setColor(1f, 1f, 1f, 1f);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, Component.translatable("gui.kilovolt.machine.power", Units.watts(menu.drawnWatts()),
                Units.watts(menu.ratedWatts())), 8, 62, Panels.TEXT, false);
        if (menu.needsThreePhase()) {
            // Takes the status line: the power bar still shows whether it's working.
            g.drawString(font, Component.translatable("gui.kilovolt.machine.needs_three_phase"), 8, 18, 0xFFC03030,
                    false);
        } else {
            Component status = Component.translatable("gui.kilovolt.machine.status."
                    + menu.status().name().toLowerCase(Locale.ROOT));
            g.drawString(font, status, 8, 18, Panels.TEXT, false);
        }
        if (menu.progress() > 0) {
            g.drawString(font, String.format(Locale.ROOT, "%.0f%%", menu.progress() * 100), 82, 28, Panels.TEXT, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index >= MachineMenu.OWN_SLOTS
                && hoveredSlot.index < MachineMenu.OWN_SLOTS + 2 && menu.hasUpgrades()) {
            g.renderComponentTooltip(font, List.of(Component.translatable("gui.kilovolt.machine.upgrade"),
                    Component.translatable("gui.kilovolt.machine.upgrade.hint")
                            .withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        }
        if (menu.needsThreePhase() && mouseX >= leftPos + 8 && mouseX < leftPos + 168 && mouseY >= topPos + 16
                && mouseY < topPos + 28) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.kilovolt.machine.needs_three_phase"),
                    Component.translatable("gui.kilovolt.machine.needs_three_phase.hint")
                            .withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        }
        if (isLargeFurnace()) {
            return;
        }
        if (menu.machine().inputTank > 0 && over(mouseX, mouseY, IN_TANK_X)) {
            tankTooltip(g, mouseX, mouseY, menu.inputFluid(), menu.machine().inputTank);
        } else if (menu.machine().outputTank > 0 && over(mouseX, mouseY, OUT_TANK_X)) {
            tankTooltip(g, mouseX, mouseY, menu.outputFluid(), menu.machine().outputTank);
        }
    }

    private boolean over(int mouseX, int mouseY, int tankX) {
        int x = leftPos + tankX;
        int y = topPos + TANK_Y;
        return mouseX >= x && mouseX < x + TANK_W && mouseY >= y && mouseY < y + TANK_H;
    }

    private void tankTooltip(GuiGraphics g, int mouseX, int mouseY, FluidStack fluid, int capacity) {
        Component name = fluid.isEmpty() ? Component.translatable("gui.kilovolt.machine.tank_empty")
                : fluid.getHoverName();
        g.renderComponentTooltip(font, List.of(name, Component.translatable("gui.kilovolt.machine.tank",
                fluid.getAmount(), capacity)), mouseX, mouseY);
    }
}
