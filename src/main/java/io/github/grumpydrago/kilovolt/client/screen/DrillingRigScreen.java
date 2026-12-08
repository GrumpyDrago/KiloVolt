package io.github.grumpydrago.kilovolt.client.screen;

import io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.menu.DrillingRigMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The drilling rig's screen: status, bit and upgrades, the spoil hopper, area / mode / restart, power. */
public class DrillingRigScreen extends AbstractContainerScreen<DrillingRigMenu> {
    private Button mode;

    public DrillingRigScreen(DrillingRigMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = DrillingRigMenu.INVENTORY_Y + 82;
        inventoryLabelY = DrillingRigMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        int y = topPos + 96;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> press(DrillingRigMenu.BUTTON_SMALLER))
                .bounds(leftPos + 8, y, 14, 14).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("gui.kilovolt.drilling_rig.smaller"))).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> press(DrillingRigMenu.BUTTON_BIGGER))
                .bounds(leftPos + 24, y, 14, 14).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("gui.kilovolt.drilling_rig.bigger"))).build());
        mode = addRenderableWidget(Button.builder(modeLabel(), b -> press(DrillingRigMenu.BUTTON_MODE))
                .bounds(leftPos + 62, y, 60, 14).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("gui.kilovolt.drilling_rig.mode.hint"))).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.kilovolt.drilling_rig.restart"),
                b -> press(DrillingRigMenu.BUTTON_RESTART)).bounds(leftPos + 124, y, 46, 14)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("gui.kilovolt.drilling_rig.restart.hint"))).build());
    }

    private Component modeLabel() {
        return Component.translatable("gui.kilovolt.drilling_rig.mode." + menu.mode().name().toLowerCase(Locale.ROOT));
    }

    private void press(int id) {
        if (Minecraft.getInstance().gameMode != null) {
            Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (mode != null) {
            mode.setMessage(modeLabel());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        Panels.panel(g, x, y, imageWidth, imageHeight);
        Panels.slots(g, menu, x, y);
        // cutting progress on the current block
        Panels.bar(g, x + 8, y + 74, 48, 4, menu.progress(), 0xFFE8B030);
        double rated = menu.ratedWatts();
        double f = rated > 0 ? menu.drawnWatts() / rated : 0;
        Panels.bar(g, x + 8, y + 114, 160, 4, f, f >= 0.9 ? 0xFF4CC24C : 0xFFD0A020);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        DrillingRigBlockEntity.Status status = menu.status();
        g.drawString(font, Component.translatable("gui.kilovolt.drilling_rig.status."
                + status.name().toLowerCase(Locale.ROOT)), 8, 18, status == DrillingRigBlockEntity.Status.DRILLING
                ? Panels.TEXT : 0xFFB05010, false);
        g.drawString(font, Component.translatable("gui.kilovolt.drilling_rig.bit"), 28, 34, Panels.TEXT, false);
        g.drawString(font, Component.translatable("gui.kilovolt.drilling_rig.info", menu.size(), menu.size(),
                menu.depth(), menu.mined()), 8, 86, Panels.TEXT, false);
        Component power = Component.translatable("gui.kilovolt.machine.power", Units.watts(menu.drawnWatts()),
                Units.watts(menu.ratedWatts()));
        g.drawString(font, power, imageWidth - 8 - font.width(power), inventoryLabelY, Panels.TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index >= 1 && hoveredSlot.index <= 2) {
            g.renderComponentTooltip(font, List.of(Component.translatable("gui.kilovolt.machine.upgrade"),
                    Component.translatable("gui.kilovolt.drilling_rig.upgrade.hint")
                            .withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }
}
