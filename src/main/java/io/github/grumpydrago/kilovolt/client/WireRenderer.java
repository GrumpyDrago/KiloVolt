package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.network.ClientWires;
import io.github.grumpydrago.kilovolt.network.WiresPayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Draws overhead wires as sagging lines (a parabola approximating a catenary), as two crossed thin
 * ribbons so they read from any angle. Client only.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class WireRenderer {
    private static final int SEGMENTS = 16;
    private static final float HALF_WIDTH = 0.025f;
    private static final double MAX_DISTANCE_SQR = 160 * 160;

    private WireRenderer() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            return;
        }
        List<WiresPayload.WireView> wires = ClientWires.all();
        Minecraft mc = Minecraft.getInstance();
        if (wires.isEmpty() || mc.level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        // At this stage NeoForge passes no pose stack and the camera rotation is not yet on
        // RenderSystem's model-view stack, so apply it ourselves.
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = pose.last().pose();
        for (WiresPayload.WireView wire : wires) {
            Vec3 a = WireGeometry.attachPoint(mc.level, wire.a());
            Vec3 b = WireGeometry.attachPoint(mc.level, wire.b());
            Vec3 mid = a.add(b).scale(0.5);
            if (mid.distanceToSqr(cam) > MAX_DISTANCE_SQR) {
                continue;
            }
            drawWire(out, matrix, a, b, colour(wire.specId()), halfWidth(wire.specId()));
        }
        pose.popPose();
        buffers.endBatch(RenderType.debugQuads());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientWires.clear();
    }

    /** Insulated LV aerial cable is black; bare MV / HV aluminium conductors are dull silver. */
    private static int[] colour(String specId) {
        return switch (specId) {
            case "mv" -> new int[] {150, 152, 156};
            case "hv" -> new int[] {170, 172, 176};
            default -> new int[] {38, 38, 42};
        };
    }

    private static float halfWidth(String specId) {
        return "hv".equals(specId) ? HALF_WIDTH * 1.6f : HALF_WIDTH;
    }

    private static void drawWire(VertexConsumer out, Matrix4f m, Vec3 a, Vec3 b, int[] rgb, float halfWidth) {
        double sag = WireGeometry.sag(a, b);
        // Sideways offset for the vertical ribbon: perpendicular to the wire in the horizontal plane.
        double sx = -(b.z - a.z);
        double sz = b.x - a.x;
        double len = Math.sqrt(sx * sx + sz * sz);
        if (len < 1e-6) {
            sx = 1;
            sz = 0;
            len = 1;
        }
        float ox = (float) (sx / len * halfWidth);
        float oz = (float) (sz / len * halfWidth);

        Vec3 prev = WireGeometry.point(a, b, 0, sag);
        for (int i = 1; i <= SEGMENTS; i++) {
            Vec3 next = WireGeometry.point(a, b, i / (double) SEGMENTS, sag);
            quad(out, m, prev, next, ox, 0, oz, rgb);          // flat ribbon
            quad(out, m, prev, next, 0, halfWidth, 0, rgb);    // upright ribbon
            prev = next;
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vec3 p, Vec3 q, float ox, float oy, float oz, int[] c) {
        vertex(out, m, p.x - ox, p.y - oy, p.z - oz, c);
        vertex(out, m, p.x + ox, p.y + oy, p.z + oz, c);
        vertex(out, m, q.x + ox, q.y + oy, q.z + oz, c);
        vertex(out, m, q.x - ox, q.y - oy, q.z - oz, c);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, double x, double y, double z, int[] c) {
        out.addVertex(m, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], 255);
    }
}
