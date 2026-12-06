package io.github.grumpydrago.kilovolt.compat.info;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Client-side drawing shared by the JEI and EMI power-station pages: an isometric view of the structure (front
 * row nearest the viewer, as you'd see it walking up to the controller) and the text beside it.
 */
public final class StructureRenderer {
    private StructureRenderer() {}

    /** Draws the structure fitted into the box (x, y, w, h). */
    public static void render(GuiGraphics g, StructureGuide s, int x, int y, int w, int h) {
        int width = s.width();
        int height = s.height();
        int depth = s.depth();
        double diag = Math.sqrt(width * width + depth * depth);
        double projectedH = height * Math.cos(Math.toRadians(30)) + diag * Math.sin(Math.toRadians(30));
        float scale = (float) Math.min(w / diag, h / projectedH) * 0.95f;

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + w / 2f, y + h / 2f, 200);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(30));
        pose.mulPose(Axis.YP.rotationDegrees(-35));
        pose.translate(-width / 2f, -height / 2f, depth / 2f);
        Lighting.setupFor3DItems();
        var blocks = Minecraft.getInstance().getBlockRenderer();
        for (int ly = 0; ly < height; ly++) {
            for (int lz = 0; lz < depth; lz++) {
                for (int lx = 0; lx < width; lx++) {
                    Block block = s.at(lx, ly, lz);
                    if (block == null) {
                        continue;
                    }
                    pose.pushPose();
                    // Pattern z runs away from the viewer (world -Z, i.e. north).
                    pose.translate(lx, ly, -lz - 1);
                    blocks.renderSingleBlock(state(block), pose, g.bufferSource(), LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                    pose.popPose();
                }
            }
        }
        g.flush();
        pose.popPose();
    }

    /** The controller faces into the structure (north, away from the viewer); everything else as placed. */
    private static BlockState state(Block block) {
        BlockState state = block.defaultBlockState();
        if (block instanceof PlantControllerBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        }
        return state;
    }

    /** What the page says: what it is, its output, and how big. */
    public static List<Component> description(StructureGuide s) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(s.controller().getDescriptionId()));
        for (int i = 0; i < s.tooltips(); i++) {
            lines.add(Component.translatable(s.tooltipKey(i)).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return lines;
    }

    /** "3 × 3 × 5 · 1 MW". */
    public static Component summary(StructureGuide s) {
        return Component.translatable("info.kilovolt.structure.size", s.width(), s.height(), s.depth(),
                io.github.grumpydrago.kilovolt.grid.Units.watts(s.ratedWatts()));
    }
}
