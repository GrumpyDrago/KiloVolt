package io.github.grumpydrago.kilovolt.client.screen;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Arc furnace / electrolytic cell screen: inputs → progress → output, and the power it draws. */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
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
        Panels.panel(g, x, y, imageWidth, imageHeight);
        Panels.slots(g, menu, x, y);
        // progress arrow: a bar between the inputs and the output
        Panels.bar(g, x + 80, y + 40, 28, 6, menu.progress(), 0xFFE8B030);
        // power: drawn / rated
        double rated = menu.ratedWatts();
        double f = rated > 0 ? menu.drawnWatts() / rated : 0;
        Panels.bar(g, x + 8, y + 56, 160, 4, f, f >= 0.9 ? 0xFF4CC24C : 0xFFD0A020);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, Component.translatable("gui.kilovolt.machine.power", Units.watts(menu.drawnWatts()),
                Units.watts(menu.ratedWatts())), 8, 62, Panels.TEXT, false);
        Component status = Component.translatable("gui.kilovolt.machine.status."
                + menu.status().name().toLowerCase(Locale.ROOT));
        g.drawString(font, status, 8, 18, Panels.TEXT, false);
        if (menu.progress() > 0) {
            g.drawString(font, String.format(Locale.ROOT, "%.0f%%", menu.progress() * 100), 82, 28, Panels.TEXT, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
