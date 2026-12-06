package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.network.PreviewPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Ghost blocks for a power station that isn't built yet: what each missing part is and where it goes (red where
 * something else is in the way). Shown after right-clicking an unformed controller; parts disappear as they are
 * placed, and the whole preview when the station forms, after a minute, or when another is asked for.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class StructurePreview {
    static final int SHOW_TICKS = 1200;
    private static final float ALPHA = 0.6f;

    private static @Nullable BlockPos controller;
    private static List<PreviewPayload.Ghost> ghosts = List.of();
    private static int ticksLeft;

    static {
        PreviewPayload.clientHandler = StructurePreview::show;
    }

    private StructurePreview() {}

    static void show(PreviewPayload payload) {
        controller = payload.controller();
        ghosts = new ArrayList<>(payload.ghosts());
        ticksLeft = SHOW_TICKS;
    }

    /** Whether a preview is up (for tests / screenshots). */
    public static int ghostCount() {
        return ghosts.size();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (controller == null) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        BlockState here = level == null ? null : level.getBlockState(controller);
        if (--ticksLeft <= 0 || here == null || !(here.getBlock() instanceof PlantControllerBlock)
                || here.getValue(PlantControllerBlock.FORMED)) {
            clear();
            return;
        }
        if (ticksLeft % 10 == 0) {
            ghosts.removeIf(g -> level.getBlockState(g.pos()).is(g.state().getBlock()));
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        controller = null;
        ghosts = List.of();
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS || ghosts.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = Sheets.translucentCullBlockSheet();
        for (PreviewPayload.Ghost ghost : ghosts) {
            BlockPos p = ghost.pos();
            if (mc.level != null && !mc.level.getBlockState(p).canBeReplaced() && !ghost.blocked()) {
                continue; // placed since: the next tick drops it
            }
            pose.pushPose();
            pose.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z);
            // Slightly smaller so ghosts don't z-fight with their neighbours; a blocked cell's ghost slightly
            // bigger, so the red shows round whatever is in the way.
            float scale = ghost.blocked() ? 1.03f : 0.98f;
            pose.translate(0.5, 0.5, 0.5);
            pose.scale(scale, scale, scale);
            pose.translate(-0.5, -0.5, -0.5);
            VertexConsumer tinted = new Tinted(buffers.getBuffer(type), ghost.blocked());
            mc.getBlockRenderer().renderSingleBlock(ghost.state(), pose, rt -> tinted,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        buffers.endBatch(type);
    }

    /** Passes vertices through, making them see-through (and red if the spot is taken). */
    private record Tinted(VertexConsumer out, boolean red) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            if (red) {
                g = g * 2 / 5;
                b = b * 2 / 5;
                r = Math.min(255, r + 60);
            }
            out.setColor(r, g, b, (int) (a * ALPHA));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }
}
