package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shape of an overhead wire: a parabola (close to a catenary for these sags) hanging between the tips of two
 * insulators. Shared by the renderer and the server's clearance check, so what you see is what is checked.
 */
public final class WireGeometry {
    private WireGeometry() {}

    /** The tip of the insulator, or the block centre if it isn't a connector (e.g. not loaded). */
    public static Vec3 attachPoint(BlockGetter level, BlockPos pos) {
        Vec3 centre = Vec3.atCenterOf(pos);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ConnectorBlock connector) {
            Direction facing = state.getValue(ConnectorBlock.FACING);
            double k = connector.attachOffset();
            return centre.add(facing.getStepX() * k, facing.getStepY() * k, facing.getStepZ() * k);
        }
        return centre;
    }

    /** Mid-span sag in blocks: 5 cm plus 2.5 % of the horizontal span. */
    public static double sag(Vec3 a, Vec3 b) {
        double horizontal = Math.sqrt((b.x - a.x) * (b.x - a.x) + (b.z - a.z) * (b.z - a.z));
        return 0.05 + 0.025 * horizontal;
    }

    /** Point at fraction {@code t} (0..1) along the wire. */
    public static Vec3 point(Vec3 a, Vec3 b, double t, double sag) {
        return new Vec3(a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t - sag * 4 * t * (1 - t),
                a.z + (b.z - a.z) * t);
    }

    /** Segments used to draw a wire and to pick one with the cursor. */
    public static final int SEGMENTS = 16;

    /**
     * How far along a ray ({@code dir} normalised) it passes within {@code tolerance} of the wire from {@code a}
     * to {@code b}, or -1 if it doesn't within {@code reach}. Used to aim wire cutters at one span.
     */
    public static double rayHit(Vec3 eye, Vec3 dir, double reach, Vec3 a, Vec3 b, double tolerance) {
        double sag = sag(a, b);
        int samples = Math.max(SEGMENTS, (int) Math.ceil(a.distanceTo(b) * 4));
        double best = -1;
        double bestGap = tolerance;
        for (int i = 0; i <= samples; i++) {
            Vec3 p = point(a, b, i / (double) samples, sag);
            Vec3 rel = p.subtract(eye);
            double along = rel.dot(dir);
            if (along < 0 || along > reach) {
                continue;
            }
            double gap = rel.subtract(dir.scale(along)).length();
            if (gap <= bestGap) {
                bestGap = gap;
                best = along;
            }
        }
        return best;
    }
}
