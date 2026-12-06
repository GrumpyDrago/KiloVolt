package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.SolarPanelBlock;
import io.github.grumpydrago.kilovolt.sim.renewables.Solar;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * A solar array as seen from the device it feeds: every panel reachable from {@code start} through touching
 * panels (up to {@link #MAX_PANELS}), and how many of them see the sky.
 */
public record SolarArray(int panels, int lit) {
    public static final int MAX_PANELS = 64;
    public static final SolarArray NONE = new SolarArray(0, 0);

    public static SolarArray scan(ServerLevel level, BlockPos start) {
        if (!(level.getBlockState(start).getBlock() instanceof SolarPanelBlock)) {
            return NONE;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        int panels = 0;
        int lit = 0;
        while (!queue.isEmpty() && panels < MAX_PANELS) {
            BlockPos p = queue.poll();
            panels++;
            if (level.canSeeSky(p.above())) {
                lit++;
            }
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (level.isLoaded(n) && seen.add(n) && level.getBlockState(n).getBlock() instanceof SolarPanelBlock) {
                    queue.add(n);
                }
            }
        }
        return new SolarArray(panels, lit);
    }

    /** Fraction of peak sunlight right here: time of day, weather; 0 in dimensions without a sky. */
    public static double irradiance(ServerLevel level) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime()) {
            return 0;
        }
        return Solar.irradiance(level.getDayTime(), level.getRainLevel(1f), level.getThunderLevel(1f));
    }

    public double watts(double irradiance) {
        return Solar.arrayWatts(lit, irradiance);
    }
}
