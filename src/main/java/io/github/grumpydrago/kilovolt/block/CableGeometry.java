package io.github.grumpydrago.kilovolt.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where a cable lies in its block, in pixels (0..16): shared by the collision shape and the client mesh so the two
 * always match. A cable lies against one surface of its block (floor, a wall or the ceiling; see
 * {@link CableBlock#SURFACE}) and runs an arm to each connected side. Where an arm meets a cable lying on another
 * surface (floor meeting a wall, say) it bends into the corner and follows the other cable's surface, so runs can
 * climb walls and cross ceilings without gaps.
 *
 * <p>Both cables compute the same crossing point on their shared face (see {@link #crossing}), so the two halves of a
 * joint always meet. An arm into a device runs up to the device's own surface (past any gap at the block edge),
 * turns in at the device's entry point and ends in a cable gland there.
 */
public final class CableGeometry {
    /** Cross-section: half width across the run, half thickness off the surface; flat = twin-and-earth. */
    public record Section(float rx, float ry, boolean flat) {}

    /** A cable gland: from {@code start} along {@code dir} to the device's surface. */
    public record Gland(Vector3f start, Vector3f dir, float length) {}

    /** One arm: a polyline (px) from the core to the side it connects through, and its gland if it has one. */
    public record Arm(Direction side, List<Vector3f> path, boolean straightInPlane, @Nullable Gland gland) {}

    /**
     * What lies beyond a connected side: a cable on some surface; a device, with how far its surface sits back
     * from the block edge ({@code inset}, px), where cables enter it ({@code entry}, px in this block's frame; the
     * coordinate along the side's axis is unused) and whether it has its own glands; or nothing known.
     */
    public record Neighbour(@Nullable Direction surface, float ry, boolean device, float inset,
                            @Nullable Vector3f entry, boolean ownGland) {
        public static final Neighbour OTHER = new Neighbour(null, 0, false, 0, null, false);

        public static Neighbour cable(Direction surface, float ry) {
            return new Neighbour(surface, ry, false, 0, null, false);
        }

        public static Neighbour device(float inset, Vector3f entry, boolean ownGland) {
            return new Neighbour(null, 0, true, inset, entry, ownGland);
        }
    }

    /** Nut, body and boot of a gland, px. */
    public static final float GLAND_LENGTH = 2.2f;
    private static final float APPROACH = 3.0f;

    private static final float LIFT = 0.02f;
    private static final float FILLET = 2.0f;

    private CableGeometry() {}

    /** The look of each cable (matches the reviewed Blender models in blender/batch7_cables.py). */
    public static Section section(String specId) {
        return switch (specId) {
            case "light_lv" -> new Section(0.9f, 0.9f, false);
            case "standard_lv" -> new Section(1.25f, 1.25f, false);
            case "heavy_lv" -> new Section(1.7f, 1.7f, false);
            case "light_lv_twin" -> new Section(1.1f, 0.45f, true);
            case "standard_lv_twin" -> new Section(1.5f, 0.6f, true);
            default -> new Section(2.1f, 2.1f, false); // mv
        };
    }

    private static int axis(Direction d) {
        return d.getAxis().ordinal(); // X=0, Y=1, Z=2
    }

    private static float surfaceCoord(Direction surface, float ry) {
        return surface.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 - ry - LIFT : ry + LIFT;
    }

    /** The centre of the cable's core, resting on its surface. */
    public static Vector3f core(Direction surface, float ry) {
        float[] c = {8, 8, 8};
        c[axis(surface)] = surfaceCoord(surface, ry);
        return new Vector3f(c[0], c[1], c[2]);
    }

    /**
     * Where an arm through {@code side} crosses that face. Along each axis of the face, a cable lying on a surface
     * across that axis sits at its surface; when both cables constrain the same axis, they meet halfway.
     */
    public static Vector3f crossing(Direction surface, float ry, Direction side, Neighbour other) {
        float[] x = {8, 8, 8};
        x[axis(side)] = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
        for (int a = 0; a < 3; a++) {
            if (a == axis(side)) {
                continue;
            }
            Float mine = axis(surface) == a ? surfaceCoord(surface, ry) : null;
            Float theirs = other.surface() != null && axis(other.surface()) == a
                    ? surfaceCoord(other.surface(), other.ry()) : null;
            if (mine != null && theirs != null) {
                x[a] = (mine + theirs) / 2;
            } else if (mine != null) {
                x[a] = mine;
            } else if (theirs != null) {
                x[a] = theirs;
            }
        }
        return new Vector3f(x[0], x[1], x[2]);
    }

    /**
     * The arms for a cable on {@code surface} connected on the sides in {@code mask} (bit = {@code Direction.get3DDataValue()}).
     *
     * @param others what is beyond each side, indexed by {@code Direction.get3DDataValue()}
     */
    public static List<Arm> arms(Direction surface, Section section, int mask, Neighbour[] others) {
        List<Arm> out = new ArrayList<>();
        Vector3f k = core(surface, section.ry());
        for (Direction side : Direction.values()) {
            if ((mask & (1 << side.get3DDataValue())) == 0) {
                continue;
            }
            Neighbour other = others[side.get3DDataValue()];
            if (other.device() && other.entry() != null) {
                out.add(deviceArm(k, surface, side, other));
                continue;
            }
            Vector3f x = crossing(surface, section.ry(), side, other);
            // Legs: across the run first (towards a wall the neighbour lies on), then along it, then off the surface.
            List<Vector3f> corners = new ArrayList<>();
            corners.add(new Vector3f(k));
            Vector3f p = new Vector3f(k);
            int sideAxis = axis(side);
            int surfAxis = axis(surface);
            for (int a = 0; a < 3; a++) {
                if (a != sideAxis && a != surfAxis) {
                    p = step(corners, p, a, x);
                }
            }
            p = step(corners, p, sideAxis, x);
            if (surfAxis != sideAxis) {
                step(corners, p, surfAxis, x);
            }
            boolean straight = corners.size() == 2 && side.getAxis() != surface.getAxis();
            out.add(new Arm(side, straight ? laid(corners.get(0), corners.get(1), surface, side) : fillet(corners),
                    straight, null));
        }
        return out;
    }

    /**
     * An arm into a device: along the surface towards it, across to the entry point (along the device's face
     * first, then off the cable's surface), and straight in to a gland on the device's own surface.
     */
    private static Arm deviceArm(Vector3f k, Direction surface, Direction side, Neighbour other) {
        int da = axis(side);
        int sa = axis(surface);
        float sgn = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1;
        float face = sgn > 0 ? 16 + other.inset() : -other.inset();
        float glandStart = other.ownGland() ? face : face - sgn * GLAND_LENGTH;
        float approach = glandStart - sgn * APPROACH;
        if (sgn * (approach - k.get(da)) < 0.5f) {
            approach = k.get(da) + sgn * Math.min(0.5f, Math.abs(glandStart - k.get(da)) / 2);
        }
        Vector3f target = new Vector3f(other.entry());
        target.setComponent(da, glandStart);
        List<Vector3f> corners = new ArrayList<>();
        corners.add(new Vector3f(k));
        Vector3f p = new Vector3f(k);
        Vector3f ap = new Vector3f(target);
        ap.setComponent(da, approach);
        p = step(corners, p, da, ap);
        for (int a = 0; a < 3; a++) {
            if (a != da && a != sa) {
                p = step(corners, p, a, ap);
            }
        }
        if (sa != da) {
            p = step(corners, p, sa, ap);
        }
        step(corners, p, da, target);
        Vector3f dir = new Vector3f(side.getStepX(), side.getStepY(), side.getStepZ());
        Gland gland = other.ownGland() ? null : new Gland(target, dir, GLAND_LENGTH);
        boolean straight = corners.size() == 2 && side.getAxis() != surface.getAxis();
        return new Arm(side, fillet(corners), straight, gland);
    }

    private static Vector3f step(List<Vector3f> corners, Vector3f p, int a, Vector3f target) {
        float t = target.get(a);
        if (Math.abs(p.get(a) - t) < 1e-4f) {
            return p;
        }
        Vector3f q = new Vector3f(p);
        q.setComponent(a, t);
        corners.add(q);
        return q;
    }

    /** A straight run along the surface with a slight sideways lie (sin^2 keeps both ends on the centre line). */
    private static List<Vector3f> laid(Vector3f a, Vector3f b, Direction surface, Direction side) {
        Vector3f n = new Vector3f(-surface.getStepX(), -surface.getStepY(), -surface.getStepZ());
        Vector3f d = new Vector3f(side.getStepX(), side.getStepY(), side.getStepZ());
        Vector3f lateral = n.cross(d, new Vector3f());
        float lay = (((surface.ordinal() * 7 + side.ordinal() * 3) % 5) - 2) * 0.2f; // -0.4..0.4 px
        int steps = 8;
        List<Vector3f> pts = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float s = (float) Math.sin(Math.PI * t);
            pts.add(new Vector3f(a).lerp(b, t).add(new Vector3f(lateral).mul(lay * s * s)));
        }
        return pts;
    }

    /** A polyline with each corner rounded off. */
    private static List<Vector3f> fillet(List<Vector3f> corners) {
        if (corners.size() <= 2) {
            return corners;
        }
        List<Vector3f> out = new ArrayList<>();
        out.add(corners.get(0));
        for (int i = 1; i < corners.size() - 1; i++) {
            Vector3f prev = corners.get(i - 1);
            Vector3f at = corners.get(i);
            Vector3f next = corners.get(i + 1);
            Vector3f in = new Vector3f(at).sub(prev);
            Vector3f outDir = new Vector3f(next).sub(at);
            float f = Math.min(FILLET, Math.min(in.length(), outDir.length()) * 0.5f);
            Vector3f q1 = new Vector3f(at).sub(in.normalize().mul(f));
            Vector3f q2 = new Vector3f(at).add(outDir.normalize().mul(f));
            int steps = 4;
            for (int s = 0; s <= steps; s++) {
                float t = s / (float) steps;
                float u = 1 - t;
                out.add(new Vector3f(q1).mul(u * u).add(new Vector3f(at).mul(2 * u * t)).add(new Vector3f(q2).mul(t * t)));
            }
        }
        out.add(corners.get(corners.size() - 1));
        return out;
    }
}
