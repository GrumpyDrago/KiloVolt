package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The drilling rig's drill string: a steel pipe from the rig down to the layer it's working, with the bit at the
 * bottom.
 */
public class DrillStringRenderer implements BlockEntityRenderer<DrillingRigBlockEntity> {
    private static final ResourceLocation PIPE = ResourceLocation.withDefaultNamespace("block/iron_block");
    private static final ResourceLocation BIT = ResourceLocation.withDefaultNamespace("block/anvil");
    /** The rig's own moving parts (the kelly turning in the rotary table). */
    private final AnimatedPartsRenderer<DrillingRigBlockEntity> parts = new AnimatedPartsRenderer<>();

    @Override
    public void render(DrillingRigBlockEntity rig, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (rig.getLevel() == null) {
            return;
        }
        parts.render(rig, partialTick, pose, buffers, light, overlay);
        BlockPos pos = rig.getBlockPos();
        int depth = pos.getY() - rig.clientDepth();
        if (depth <= 1) {
            return;
        }
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite pipe = atlas.apply(PIPE);
        TextureAtlasSprite bit = atlas.apply(BIT);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        float spin = rig.getBlockState().getValue(io.github.grumpydrago.kilovolt.block.DrillingRigBlock.ACTIVE)
                ? (rig.getLevel().getGameTime() + partialTick) * 18f : 0f;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spin));
        // The pipe runs from the rig's floor to the top of the layer being drilled; the bit fills that block's top.
        for (int i = 0; i < depth - 1; i++) {
            int l = LevelRenderer.getLightColor(rig.getLevel(), pos.below(i + 1));
            box(vc, pose, -2 / 16f, -(i + 1), -2 / 16f, 2 / 16f, -i, 2 / 16f, pipe, l);
        }
        int l = LevelRenderer.getLightColor(rig.getLevel(), pos.below(depth));
        box(vc, pose, -4 / 16f, -depth + 0.6f, -4 / 16f, 4 / 16f, -depth + 1, 4 / 16f, bit, l);
        pose.popPose();
    }

    private static void box(VertexConsumer vc, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1,
                            TextureAtlasSprite s, int light) {
        PoseStack.Pose p = pose.last();
        float u0 = s.getU0(), u1 = s.getU(0.25f), v0 = s.getV0(), v1 = s.getV1();
        // sides
        quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, u0, u1, v0, v1, light);
        quad(vc, p, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, u0, u1, v0, v1, light);
        quad(vc, p, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, u0, u1, v0, v1, light);
        quad(vc, p, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, u0, u1, v0, v1, light);
        quad(vc, p, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, u0, u1, v0, s.getV(0.25f), light);
        quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, u0, u1, v0, s.getV(0.25f), light);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by,
                             float bz, float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny,
                             float nz, float u0, float u1, float v0, float v1, int light) {
        vertex(vc, p, ax, ay, az, u0, v1, nx, ny, nz, light);
        vertex(vc, p, bx, by, bz, u1, v1, nx, ny, nz, light);
        vertex(vc, p, cx, cy, cz, u1, v0, nx, ny, nz, light);
        vertex(vc, p, dx, dy, dz, u0, v0, nx, ny, nz, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light) {
        vc.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p, nx, ny, nz);
    }

    @Override
    public boolean shouldRenderOffScreen(DrillingRigBlockEntity rig) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(DrillingRigBlockEntity rig) {
        BlockPos pos = rig.getBlockPos();
        return new AABB(pos.getX(), rig.clientDepth(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
    }

    @EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(KVBlockEntities.DRILLING_RIG.get(), c -> new DrillStringRenderer());
        }
    }
}
