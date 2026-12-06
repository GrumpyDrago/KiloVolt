package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.sim.renewables.Wind;
import java.util.Locale;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Small wind turbine. Wind gets stronger with height above sea level and in bad weather, gusts over time, and
 * is blocked by anything solid near the rotor (within 3 blocks sideways, 1 below to 2 above).
 */
public class WindTurbineBlockEntity extends GeneratorBlockEntity {
    static final int SHELTER_RADIUS = 3;
    private static final int SHELTER_EVERY = 10; // surveys

    private int shelterAge = SHELTER_EVERY;
    private double shelter = 1.0;

    public WindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.WIND_TURBINE.get(), pos, state);
    }

    @Override
    protected Survey survey(ServerLevel level) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) {
            return Survey.of(0, "no_wind");
        }
        if (++shelterAge >= SHELTER_EVERY) {
            shelterAge = 0;
            shelter = Wind.shelter(obstructions(level));
        }
        double height = worldPosition.getY() - level.getSeaLevel();
        double speed = Wind.atHeight(Wind.baseSpeed(level.getRainLevel(1f), level.getThunderLevel(1f)), height)
                * Wind.gust(level.getGameTime(), worldPosition.asLong() * 0x9E3779B97F4A7C15L)
                * shelter;
        String ms = String.format(Locale.ROOT, "%.1f", speed);
        String condition = speed >= Wind.CUT_OUT ? "storm" : speed < Wind.CUT_IN ? "calm" : "wind";
        return Survey.of(Wind.power(speed, kind().ratedWatts), condition, ms,
                String.format(Locale.ROOT, "%.0f%%", shelter * 100));
    }

    /** Solid blocks around the rotor, not counting the mast directly below. */
    int obstructions(ServerLevel level) {
        int count = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -SHELTER_RADIUS; dx <= SHELTER_RADIUS; dx++) {
            for (int dz = -SHELTER_RADIUS; dz <= SHELTER_RADIUS; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    if (dx == 0 && dz == 0 && dy <= 0) {
                        continue;
                    }
                    p.setWithOffset(worldPosition, dx, dy, dz);
                    if (level.isLoaded(p) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
