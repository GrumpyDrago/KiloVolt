package io.github.grumpydrago.kilovolt.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableGeometry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The cable mesh ({@code "loader": "kilovolt:cable"}): a jacket swept along each arm of {@link CableGeometry}, with
 * printed marks on straight runs. Built per state and neighbour layout (read from the level while the chunk is
 * meshed) and cached. The item draws a straight north-south run on the floor.
 */
public final class CableModel {
    private static final ModelProperty<List<CableGeometry.Neighbour>> NEIGHBOURS = new ModelProperty<>();
    private static final List<CableGeometry.Neighbour> NONE = java.util.Collections.nCopies(6,
            CableGeometry.Neighbour.OTHER);
    private static final Material WHITE = new Material(InventoryMenu.BLOCK_ATLAS, KiloVolt.id("block/kv_white"));

    /** Jacket, print and gland colours per cable (sRGB of the Blender materials). */
    private record Look(int jacket, int mark, int gland) {}

    private record Key(BlockState state, List<CableGeometry.Neighbour> neighbours) {}

    private static Look look(String cable) {
        int grey = 0xBFC1C2;
        int black = 0x38383B;
        int red = 0xBA413B;
        int white = 0xE6E6E3;
        int hazard = 0xF9E02B;
        int paint = 0x2B2B2D;
        return switch (cable) {
            case "light_lv_cable", "light_lv_twin_cable", "standard_lv_twin_cable" -> new Look(grey, paint, paint);
            case "standard_lv_cable" -> new Look(black, white, paint);
            case "heavy_lv_cable" -> new Look(black, hazard, BRASS);
            default -> new Look(red, paint, BRASS);
        };
    }

    private static final int BRASS = 0xC9A24A;
    private static final int RUBBER = 0x1E1E20;

    private CableModel() {}

    @EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void loaders(ModelEvent.RegisterGeometryLoaders event) {
            event.register(KiloVolt.id("cable"), Loader.INSTANCE);
        }
    }

    private enum Loader implements IGeometryLoader<Geometry> {
        INSTANCE;

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) {
            return new Geometry(json.get("cable").getAsString());
        }
    }

    private record Geometry(String cable) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                               Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            Material particle = context.hasMaterial("particle") ? context.getMaterial("particle") : WHITE;
            String id = cable.endsWith("_cable") ? cable.substring(0, cable.length() - "_cable".length()) : cable;
            return new Baked(CableGeometry.section(id), look(cable), sprites.apply(WHITE), sprites.apply(particle),
                    context.getTransforms());
        }
    }

    private static final class Baked implements IDynamicBakedModel {
        private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
        private final CableGeometry.Section section;
        private final Look look;
        private final TextureAtlasSprite white;
        private final TextureAtlasSprite particle;
        private final ItemTransforms transforms;
        private final Map<Key, List<BakedQuad>> cache = new ConcurrentHashMap<>();
        private @Nullable List<BakedQuad> item;

        Baked(CableGeometry.Section section, Look look, TextureAtlasSprite white, TextureAtlasSprite particle,
              ItemTransforms transforms) {
            this.section = section;
            this.look = look;
            this.white = white;
            this.particle = particle;
            this.transforms = transforms;
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            if (!(state.getBlock() instanceof CableBlock)) {
                return data;
            }
            return data.derive().with(NEIGHBOURS, CableBlock.neighbours(level, pos, state)).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                        ModelData data, @Nullable RenderType renderType) {
            if (side != null) {
                return List.of();
            }
            if (state == null || !state.hasProperty(CableBlock.SURFACE)) {
                if (item == null) {
                    int ns = (1 << Direction.NORTH.get3DDataValue()) | (1 << Direction.SOUTH.get3DDataValue());
                    item = build(Direction.DOWN, ns, NONE);
                }
                return item;
            }
            List<CableGeometry.Neighbour> neighbours = data.get(NEIGHBOURS);
            Key key = new Key(state, neighbours == null ? NONE : neighbours);
            return cache.computeIfAbsent(key, k -> build(state.getValue(CableBlock.SURFACE),
                    CableBlock.mask(state), k.neighbours()));
        }

        private List<BakedQuad> build(Direction surface, int mask, List<CableGeometry.Neighbour> neighbours) {
            CableGeometry.Neighbour[] others = neighbours.toArray(CableGeometry.Neighbour[]::new);
            Mesh mesh = new Mesh(white);
            Vector3f core = CableGeometry.core(surface, section.ry());
            Vector3f normal = new Vector3f(-surface.getStepX(), -surface.getStepY(), -surface.getStepZ());
            if (section.flat()) {
                Vector3f half = new Vector3f(section.rx());
                half.setComponent(surface.getAxis().ordinal(), section.ry());
                mesh.box(new Vector3f(core).sub(half), new Vector3f(core).add(half), look.jacket);
            } else {
                mesh.sphere(core, section.rx(), look.jacket);
            }
            for (CableGeometry.Arm arm : CableGeometry.arms(surface, section, mask, others)) {
                mesh.tube(arm.path(), section, normal, look.jacket);
                if (arm.straightInPlane() && arm.gland() == null) {
                    mesh.prints(arm.path(), section, normal, look.mark);
                }
                if (arm.gland() != null) {
                    gland(mesh, arm.gland());
                }
            }
            return List.copyOf(mesh.quads);
        }

        /** Rubber boot over the jacket, hex nut, then the gland body against the device. */
        private void gland(Mesh mesh, CableGeometry.Gland g) {
            float r = Math.max(section.rx(), section.ry());
            Vector3f d = g.dir();
            Vector3f a = new Vector3f(g.start()).sub(new Vector3f(d).mul(0.9f));
            Vector3f b = new Vector3f(g.start()).add(new Vector3f(d).mul(0.3f));
            Vector3f c = new Vector3f(g.start()).add(new Vector3f(d).mul(1.2f));
            Vector3f e = new Vector3f(g.start()).add(new Vector3f(d).mul(g.length()));
            mesh.prism(a, b, section.rx() + 0.12f, section.ry() + 0.12f, r + 0.35f, RUBBER, 16);
            mesh.prism(b, c, r + 0.75f, r + 0.75f, r + 0.75f, look.gland, 6);
            mesh.prism(c, e, r + 0.45f, r + 0.45f, r + 0.45f, look.gland, 16);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public ItemTransforms getTransforms() {
            return transforms;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return SOLID;
        }
    }

    /** Quads in px, written in block units; winding fixed up from the intended normal. */
    private static final class Mesh {
        private static final int SEGMENTS = 12;
        final List<BakedQuad> quads = new ArrayList<>();
        private final TextureAtlasSprite sprite;

        Mesh(TextureAtlasSprite sprite) {
            this.sprite = sprite;
        }

        void quad(Vector3f[] p, Vector3f[] n, int rgb) {
            Vector3f geo = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[2]).sub(p[0]));
            if (geo.lengthSquared() < 1e-10f) {
                geo = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[0]));
            }
            Vector3f avg = new Vector3f(n[0]).add(n[1]).add(n[2]).add(n[3]);
            if (geo.dot(avg) < 0) {
                p = new Vector3f[] {p[3], p[2], p[1], p[0]};
                n = new Vector3f[] {n[3], n[2], n[1], n[0]};
            }
            QuadBakingVertexConsumer baker = new QuadBakingVertexConsumer();
            baker.setSprite(sprite);
            baker.setTintIndex(-1);
            baker.setShade(true);
            baker.setHasAmbientOcclusion(true);
            float r = ((rgb >> 16) & 255) / 255f;
            float g = ((rgb >> 8) & 255) / 255f;
            float b = (rgb & 255) / 255f;
            for (int i = 0; i < 4; i++) {
                Vector3f nn = new Vector3f(n[i]).normalize();
                baker.addVertex(p[i].x / 16f, p[i].y / 16f, p[i].z / 16f);
                baker.setColor(r, g, b, 1f);
                baker.setUv(sprite.getU(0.5f), sprite.getV(0.5f));
                baker.setLight(0);
                baker.setNormal(nn.x, nn.y, nn.z);
                if (i == 0) {
                    baker.setDirection(Direction.getNearest(avg.x, avg.y, avg.z));
                }
            }
            quads.add(baker.bakeQuad());
        }

        void box(Vector3f a, Vector3f b, int rgb) {
            for (Direction d : Direction.values()) {
                int ax = d.getAxis().ordinal();
                boolean pos = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                int u = (ax + 1) % 3;
                int v = (ax + 2) % 3;
                Vector3f[] p = new Vector3f[4];
                float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                for (int i = 0; i < 4; i++) {
                    Vector3f q = new Vector3f();
                    q.setComponent(ax, (pos ? b : a).get(ax));
                    q.setComponent(u, (uv[i][0] == 0 ? a : b).get(u));
                    q.setComponent(v, (uv[i][1] == 0 ? a : b).get(v));
                    p[i] = q;
                }
                Vector3f n = new Vector3f(d.getStepX(), d.getStepY(), d.getStepZ());
                quad(p, new Vector3f[] {n, n, n, n}, rgb);
            }
        }

        void sphere(Vector3f c, float r, int rgb) {
            int rings = 6;
            for (int i = 0; i < rings; i++) {
                double t0 = Math.PI * i / rings;
                double t1 = Math.PI * (i + 1) / rings;
                for (int j = 0; j < SEGMENTS; j++) {
                    double p0 = 2 * Math.PI * j / SEGMENTS;
                    double p1 = 2 * Math.PI * (j + 1) / SEGMENTS;
                    Vector3f[] n = {dir(t0, p0), dir(t0, p1), dir(t1, p1), dir(t1, p0)};
                    Vector3f[] p = new Vector3f[4];
                    for (int k = 0; k < 4; k++) {
                        p[k] = new Vector3f(n[k]).mul(r).add(c);
                    }
                    quad(p, n, rgb);
                }
            }
        }

        private static Vector3f dir(double theta, double phi) {
            return new Vector3f((float) (Math.sin(theta) * Math.cos(phi)), (float) Math.cos(theta),
                    (float) (Math.sin(theta) * Math.sin(phi)));
        }

        /** Section frames along the path: u = thickness axis (starts off the surface), v = across. */
        private static Vector3f[][] frames(List<Vector3f> path, Vector3f surfaceNormal) {
            int n = path.size();
            Vector3f[] us = new Vector3f[n];
            Vector3f[] vs = new Vector3f[n];
            Vector3f prevU = null;
            for (int i = 0; i < n; i++) {
                Vector3f t = tangent(path, i);
                Vector3f u = prevU == null ? new Vector3f(surfaceNormal) : new Vector3f(prevU);
                u.sub(new Vector3f(t).mul(u.dot(t)));
                if (u.lengthSquared() < 1e-6f) { // running straight off the surface: any perpendicular
                    u = Math.abs(t.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
                    u.sub(new Vector3f(t).mul(u.dot(t)));
                }
                u.normalize();
                us[i] = u;
                vs[i] = new Vector3f(t).cross(u).normalize();
                prevU = u;
            }
            return new Vector3f[][] {us, vs};
        }

        private static Vector3f tangent(List<Vector3f> path, int i) {
            Vector3f a = path.get(Math.max(0, i - 1));
            Vector3f b = path.get(Math.min(path.size() - 1, i + 1));
            Vector3f t = new Vector3f(b).sub(a);
            return t.lengthSquared() < 1e-10f ? new Vector3f(0, 0, 1) : t.normalize();
        }

        void tube(List<Vector3f> path, CableGeometry.Section s, Vector3f surfaceNormal, int rgb) {
            List<Vector3f> pts = dedupe(path);
            if (pts.size() < 2) {
                return;
            }
            Vector3f[][] f = frames(pts, surfaceNormal);
            int seg = s.flat() ? 16 : SEGMENTS;
            float power = s.flat() ? 5f : 2f;
            Vector3f[][] ring = new Vector3f[pts.size()][seg];
            Vector3f[][] norm = new Vector3f[pts.size()][seg];
            for (int i = 0; i < pts.size(); i++) {
                for (int j = 0; j < seg; j++) {
                    double a = 2 * Math.PI * j / seg;
                    float cs = (float) Math.cos(a);
                    float sn = (float) Math.sin(a);
                    float x = Math.signum(cs) * (float) Math.pow(Math.abs(cs), 2 / power);
                    float y = Math.signum(sn) * (float) Math.pow(Math.abs(sn), 2 / power);
                    float nx = Math.signum(cs) * (float) Math.pow(Math.abs(cs), 2 * (power - 1) / power) / s.rx();
                    float ny = Math.signum(sn) * (float) Math.pow(Math.abs(sn), 2 * (power - 1) / power) / s.ry();
                    ring[i][j] = new Vector3f(pts.get(i)).add(new Vector3f(f[1][i]).mul(x * s.rx()))
                            .add(new Vector3f(f[0][i]).mul(y * s.ry()));
                    norm[i][j] = new Vector3f(f[1][i]).mul(nx).add(new Vector3f(f[0][i]).mul(ny)).normalize();
                }
            }
            for (int i = 0; i < pts.size() - 1; i++) {
                for (int j = 0; j < seg; j++) {
                    int k = (j + 1) % seg;
                    quad(new Vector3f[] {ring[i][j], ring[i][k], ring[i + 1][k], ring[i + 1][j]},
                            new Vector3f[] {norm[i][j], norm[i][k], norm[i + 1][k], norm[i + 1][j]}, rgb);
                }
            }
            for (int end = 0; end < 2; end++) { // caps (hidden inside the core or the next block's arm)
                int i = end == 0 ? 0 : pts.size() - 1;
                Vector3f t = tangent(pts, i);
                Vector3f n = end == 0 ? new Vector3f(t).negate() : t;
                Vector3f c = pts.get(i);
                for (int j = 0; j < seg; j += 2) {
                    Vector3f a = ring[i][j];
                    Vector3f b = ring[i][(j + 1) % seg];
                    Vector3f d = ring[i][(j + 2) % seg];
                    quad(new Vector3f[] {c, a, b, d}, new Vector3f[] {n, n, n, n}, rgb);
                }
            }
        }

        /**
         * A capped frustum from a to b: the near end an rx by ry section (matching the cable, round or flat), the
         * far end round with radius r1.
         */
        void prism(Vector3f a, Vector3f b, float rx, float ry, float r1, int rgb, int seg) {
            Vector3f t = new Vector3f(b).sub(a).normalize();
            Vector3f u = Math.abs(t.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            u.sub(new Vector3f(t).mul(u.dot(t))).normalize();
            Vector3f v = new Vector3f(t).cross(u).normalize();
            Vector3f[] ra = new Vector3f[seg];
            Vector3f[] rb = new Vector3f[seg];
            Vector3f[] na = new Vector3f[seg];
            for (int j = 0; j < seg; j++) {
                double ang = 2 * Math.PI * (j + 0.5) / seg;
                float cs = (float) Math.cos(ang);
                float sn = (float) Math.sin(ang);
                ra[j] = new Vector3f(a).add(new Vector3f(v).mul(cs * rx)).add(new Vector3f(u).mul(sn * ry));
                rb[j] = new Vector3f(b).add(new Vector3f(v).mul(cs * r1)).add(new Vector3f(u).mul(sn * r1));
                na[j] = new Vector3f(v).mul(cs).add(new Vector3f(u).mul(sn)).normalize();
            }
            for (int j = 0; j < seg; j++) {
                int k = (j + 1) % seg;
                Vector3f[] n = seg <= 8 ? new Vector3f[] {new Vector3f(na[j]).add(na[k]), new Vector3f(na[j]).add(na[k]),
                        new Vector3f(na[j]).add(na[k]), new Vector3f(na[j]).add(na[k])}
                        : new Vector3f[] {na[j], na[k], na[k], na[j]};
                quad(new Vector3f[] {ra[j], ra[k], rb[k], rb[j]}, n, rgb);
            }
            Vector3f back = new Vector3f(t).negate();
            for (int end = 0; end < 2; end++) {
                Vector3f[] ring = end == 0 ? ra : rb;
                Vector3f c = end == 0 ? a : b;
                Vector3f n = end == 0 ? back : t;
                for (int j = 0; j < seg; j += 2) {
                    quad(new Vector3f[] {c, ring[j], ring[(j + 1) % seg], ring[(j + 2) % seg]},
                            new Vector3f[] {n, n, n, n}, rgb);
                }
            }
        }

        /** Two short printed marks on top of a straight run. */
        void prints(List<Vector3f> path, CableGeometry.Section s, Vector3f surfaceNormal, int rgb) {
            Vector3f[][] f = frames(path, surfaceNormal);
            for (int idx : new int[] {path.size() / 3, 2 * path.size() / 3}) {
                Vector3f c = new Vector3f(path.get(idx)).add(new Vector3f(f[0][idx]).mul(s.ry() + 0.01f));
                Vector3f t = tangent(path, idx).mul(1.1f);
                Vector3f w = new Vector3f(f[1][idx]).mul(s.rx() * (s.flat() ? 0.18f : 0.12f));
                Vector3f n = f[0][idx];
                quad(new Vector3f[] {new Vector3f(c).sub(t).sub(w), new Vector3f(c).add(t).sub(w),
                        new Vector3f(c).add(t).add(w), new Vector3f(c).sub(t).add(w)},
                        new Vector3f[] {n, n, n, n}, rgb);
            }
        }

        private static List<Vector3f> dedupe(List<Vector3f> path) {
            List<Vector3f> out = new ArrayList<>();
            for (Vector3f p : path) {
                if (out.isEmpty() || out.get(out.size() - 1).distanceSquared(p) > 1e-6f) {
                    out.add(p);
                }
            }
            return out;
        }
    }
}
