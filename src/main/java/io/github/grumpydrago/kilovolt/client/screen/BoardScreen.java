package io.github.grumpydrago.kilovolt.client.screen;

import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import io.github.grumpydrago.kilovolt.menu.BoardMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Distribution board screen: per way, the MCB slot, its load and state, and an on / off / reset button. */
public class BoardScreen extends AbstractContainerScreen<BoardMenu> {
    private final List<Button> buttons = new ArrayList<>();

    public BoardScreen(BoardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = BoardMenu.INVENTORY_Y + 82;
        inventoryLabelY = BoardMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        buttons.clear();
        for (int way = 0; way < BoardMenu.WAYS; way++) {
            int id = way;
            Button b = Button.builder(Component.empty(), btn -> {
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
                }
            }).bounds(leftPos + imageWidth - 50, topPos + BoardMenu.ROW_Y + 1 + way * BoardMenu.ROW_H, 42, 18).build();
            buttons.add(addRenderableWidget(b));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (int way = 0; way < buttons.size(); way++) {
            WayState state = menu.state(way);
            Button b = buttons.get(way);
            b.visible = state != WayState.EMPTY;
            b.setMessage(Component.translatable(switch (state) {
                case ON -> "gui.kilovolt.board.switch_off";
                case TRIPPED -> "gui.kilovolt.board.reset";
                default -> "gui.kilovolt.board.switch_on";
            }));
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        Panels.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Panels.slots(g, menu, leftPos, topPos);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        for (int way = 0; way < BoardMenu.WAYS; way++) {
            int y = BoardMenu.ROW_Y + 2 + way * BoardMenu.ROW_H;
            ItemStack mcb = menu.slots.get(way).getItem();
            WayState state = menu.state(way);
            if (state == WayState.EMPTY || mcb.isEmpty()) {
                g.drawString(font, Component.translatable("gui.kilovolt.board.way_empty", way + 1), 30, y + 4,
                        0xFF707070, false);
                continue;
            }
            ProtectionSpec spec = ProtectionItem.spec(mcb);
            double f = menu.amps(way) / spec.amps();
            Component status = switch (state) {
                case ON -> Component.translatable("gui.kilovolt.board.on", Units.amps(menu.amps(way)),
                        Units.percent(f)).withStyle(f > 1 ? ChatFormatting.RED : f > 0.8 ? ChatFormatting.GOLD
                        : ChatFormatting.DARK_GREEN);
                case TRIPPED -> Component.translatable("readout.kilovolt.state.tripped").withStyle(ChatFormatting.RED);
                default -> Component.translatable("readout.kilovolt.state.off").withStyle(ChatFormatting.DARK_GRAY);
            };
            g.drawString(font, Component.translatable("gui.kilovolt.board.way", way + 1, spec.label()), 30, y,
                    Panels.TEXT, false);
            g.drawString(font, status, 30, y + 9, Panels.TEXT, false);
            if (Readings.oversized(spec, menu.cableAmps(way)) != null) {
                g.drawString(font, "⚠", 112, y + 4, 0xFFD08000, false);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        for (int way = 0; way < BoardMenu.WAYS; way++) {
            int y = topPos + BoardMenu.ROW_Y + 2 + way * BoardMenu.ROW_H;
            if (mouseX >= leftPos + 110 && mouseX < leftPos + 122 && mouseY >= y + 2 && mouseY < y + 14) {
                ItemStack mcb = menu.slots.get(way).getItem();
                if (!mcb.isEmpty()) {
                    Component warning = Readings.oversized(ProtectionItem.spec(mcb), menu.cableAmps(way));
                    if (warning != null) {
                        g.renderTooltip(font, font.split(warning, 200), mouseX, mouseY);
                    }
                }
            }
        }
    }
}
