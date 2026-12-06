package io.github.grumpydrago.kilovolt.client;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** KiloVolt's on-screen readout next to the crosshair: wire preview / cutter target and the multimeter. */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class KVHud {
    private KVHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KiloVolt.id("readout"), KVHud::render);
    }

    /** Everything the readout would show now. */
    public static List<Component> lines() {
        List<Component> lines = new ArrayList<>(WireTools.hudLines());
        lines.addAll(MultimeterHud.hudLines());
        return lines;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.player == null) {
            return;
        }
        List<Component> lines = lines();
        if (lines.isEmpty()) {
            return;
        }
        Font font = mc.font;
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        int lineHeight = font.lineHeight + 1;
        int x = g.guiWidth() / 2 + 14;
        int y = g.guiHeight() / 2 - lines.size() * lineHeight / 2;
        width = Math.min(width, g.guiWidth() - x - 6);
        g.fill(x - 3, y - 3, x + width + 3, y + lines.size() * lineHeight + 2, 0x90101418);
        for (Component line : lines) {
            g.drawString(font, line, x, y, 0xFFFFFF, true);
            y += lineHeight;
        }
    }
}
