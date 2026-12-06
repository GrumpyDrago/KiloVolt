package io.github.grumpydrago.kilovolt.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Draws KiloVolt's screens from flat fills: a bevelled panel, inset slots and bars. No textures needed. */
final class Panels {
    static final int FACE = 0xFFC6C6C6;
    static final int LIGHT = 0xFFFFFFFF;
    static final int SHADOW = 0xFF555555;
    static final int DARK = 0xFF373737;
    static final int SLOT = 0xFF8B8B8B;
    static final int TEXT = 0xFF404040;

    private Panels() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, FACE);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, LIGHT);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, LIGHT);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, SHADOW);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, SHADOW);
    }

    /** An inset box (slot, bar trough) with the inside at ({@code x}, {@code y}), {@code w} × {@code h}. */
    static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LIGHT);
        g.fill(x - 1, y - 1, x + w, y + h, DARK);
        g.fill(x, y, x + w, y + h, SLOT);
    }

    static void slots(GuiGraphics g, AbstractContainerMenu menu, int left, int top) {
        for (Slot slot : menu.slots) {
            inset(g, left + slot.x, top + slot.y, 16, 16);
        }
    }

    /** A horizontal bar {@code fraction} full. */
    static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int colour) {
        inset(g, x, y, w, h);
        int filled = (int) Math.round(Math.max(0, Math.min(1, fraction)) * w);
        if (filled > 0) {
            g.fill(x, y, x + filled, y + h, colour);
        }
    }
}
