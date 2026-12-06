package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltClientConfig;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.network.ClientWires;
import io.github.grumpydrago.kilovolt.network.WiresPayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Draws overhead wires as sagging lines (a parabola approximating a catenary), as two crossed thin ribbons so
 * they read from any angle, lit by the world's light. Each wire's shape is worked out once and cached; only
 * wires within the configured distance and inside the view are drawn. Also draws the preview of a wire being
 * strung and highlights the span wire cutters are aimed at. Client only.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT)
public final class WireRenderer {
    private static final int SEGMENTS = WireGeometry.SEGMENTS;
    private static final float HALF_WIDTH = 0.025f;
    /** Light and unresolved ends (connector not loaded yet) are refreshed this often, in ticks. */
    private static final int REFRESH_TICKS = 20;

    /** Coloured quads lit by the lightmap, no culling (the ribbons are single-sided quads). */
    private static final RenderType WIRES = RenderType.create("kilovolt_wires",
            DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, VertexFormat.Mode.QUADS, 4096, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LEASH_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .createCompositeState(false));

    /** A wire's cached shape. */
    private static final class Shape {
        final Vec3[] points = new Vec3[SEGMENTS + 1];
        final int[] light = new int[SEGMENTS + 1];
        AABB box;
        Vec3 mid;
        float ox;
        float oz;
        boolean resolved;
        boolean lit;
        long refreshedAt;
    }

    private static final Map<WiresPayload.WireView, Shape> SHAPES = new HashMap<>();
    private static List<WiresPayload.WireView> shapesFor = List.of();

    private WireRenderer() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        List<WiresPayload.WireView> wires = ClientWires.all();
        WireTools.Preview preview = WireTools.preview();
        if (wires.isEmpty() && preview == null) {
            return;
        }
        if (wires != shapesFor) {
            SHAPES.keySet().retainAll(new java.util.HashSet<>(wires));
            shapesFor = wires;
        }
        Vec3 cam = event.getCamera().getPosition();
        Frustum frustum = event.getFrustum();
        double max = KiloVoltClientConfig.WIRE_RENDER_DISTANCE.get();
        double maxSqr = max * max;
        long now = level.getGameTime();

        // At this stage NeoForge passes no pose stack and the camera rotation is not yet on
        // RenderSystem's model-view stack, so apply it ourselves.
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = pose.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(WIRES);

        WiresPayload.WireView target = WireTools.cutterTarget();
        for (WiresPayload.WireView wire : wires) {
            Shape shape = SHAPES.get(wire);
            if (shape == null) {
                shape = new Shape();
                SHAPES.put(wire, shape);
                build(level, wire.a(), wire.b(), shape);
            }
            if (shape.mid.distanceToSqr(cam) > maxSqr || (frustum != null && !frustum.isVisible(shape.box))) {
                continue;
            }
            if (!shape.lit || now - shape.refreshedAt >= REFRESH_TICKS || now < shape.refreshedAt) {
                if (!shape.resolved) {
                    build(level, wire.a(), wire.b(), shape);
                }
                relight(level, shape);
                shape.refreshedAt = now;
                shape.lit = true;
            }
            boolean aimed = wire.equals(target);
            int[] rgb = aimed ? new int[] {255, 210, 40} : colour(wire.specId());
            float half = halfWidth(wire.specId()) * (aimed ? 1.4f : 1f);
            draw(out, matrix, shape, rgb, half, aimed);
        }

        if (preview != null) {
            Shape shape = new Shape();
            shape(preview.from(), preview.to(), shape);
            relight(level, shape);
            int[] rgb = !preview.onConnector() ? new int[] {220, 220, 220}
                    : preview.ok() ? new int[] {80, 220, 100} : new int[] {235, 60, 50};
            draw(out, matrix, shape, rgb, HALF_WIDTH * 1.4f, true);
        }
        buffers.endBatch(WIRES);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientWires.clear();
        SHAPES.clear();
        shapesFor = List.of();
    }

    private static void build(ClientLevel level, BlockPos a, BlockPos b, Shape shape) {
        shape(WireGeometry.attachPoint(level, a), WireGeometry.attachPoint(level, b), shape);
        shape.resolved = level.getBlockState(a).getBlock() instanceof ConnectorBlock
                && level.getBlockState(b).getBlock() instanceof ConnectorBlock;
    }

    private static void shape(Vec3 a, Vec3 b, Shape shape) {
        double sag = WireGeometry.sag(a, b);
        for (int i = 0; i <= SEGMENTS; i++) {
            shape.points[i] = WireGeometry.point(a, b, i / (double) SEGMENTS, sag);
        }
        shape.mid = a.add(b).scale(0.5);
        shape.box = new AABB(a, b).expandTowards(0, -sag, 0).inflate(0.1);
        // Sideways offset for the flat ribbon: perpendicular to the wire in the horizontal plane.
        double sx = -(b.z - a.z);
        double sz = b.x - a.x;
        double len = Math.sqrt(sx * sx + sz * sz);
        if (len < 1e-6) {
            sx = 1;
            sz = 0;
            len = 1;
        }
        shape.ox = (float) (sx / len);
        shape.oz = (float) (sz / len);
    }

    private static void relight(ClientLevel level, Shape shape) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= SEGMENTS; i++) {
            Vec3 p = shape.points[i];
            cursor.set(p.x, p.y, p.z);
            shape.light[i] = LevelRenderer.getLightColor(level, cursor);
        }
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

    /** {@code fullBright}: highlights and previews stay readable in the dark. */
    private static void draw(VertexConsumer out, Matrix4f m, Shape s, int[] rgb, float half, boolean fullBright) {
        float ox = s.ox * half;
        float oz = s.oz * half;
        for (int i = 1; i <= SEGMENTS; i++) {
            Vec3 p = s.points[i - 1];
            Vec3 q = s.points[i];
            int lp = fullBright ? LightTexture.FULL_BRIGHT : s.light[i - 1];
            int lq = fullBright ? LightTexture.FULL_BRIGHT : s.light[i];
            quad(out, m, p, q, ox, 0, oz, rgb, lp, lq);        // flat ribbon
            quad(out, m, p, q, 0, half, 0, rgb, lp, lq);       // upright ribbon
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vec3 p, Vec3 q, float ox, float oy, float oz,
                             int[] c, int lp, int lq) {
        vertex(out, m, p.x - ox, p.y - oy, p.z - oz, c, lp);
        vertex(out, m, p.x + ox, p.y + oy, p.z + oz, c, lp);
        vertex(out, m, q.x + ox, q.y + oy, q.z + oz, c, lq);
        vertex(out, m, q.x - ox, q.y - oy, q.z - oz, c, lq);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, double x, double y, double z, int[] c, int light) {
        out.addVertex(m, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], 255).setLight(light);
    }
}
