package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.renewables.Wind;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Utility-scale wind turbine: the nacelle (controller) on a tower of at least {@link #MIN_TOWER} Wind Tower
 * Sections, standing on a Generator Terminal (11 kV; the turbine's own transformer is in the tower base).
 * 2 MW at 11 m/s. Anything solid in the rotor disc (radius {@link #ROTOR_RADIUS}, one block in front of the
 * nacelle) shelters it. Grid-following.
 */
public class LargeWindBlockEntity extends PlantControllerBlockEntity {
    public static final double RATED_WATTS = 2_000_000;
    public static final int MIN_TOWER = 8;
    public static final int MAX_TOWER = 96;
    public static final int ROTOR_RADIUS = 5;
    private static final int SURVEY_TICKS = 20;
    private static final int SHELTER_EVERY = 10;

    private int towerHeight;
    private int survey;
    private int shelterAge = SHELTER_EVERY;
    private double shelter = 1;
    private double speed;
    private double available;

    public LargeWindBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.LARGE_WIND.get(), pos, state);
    }

    public double windSpeed() {
        return speed;
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        BlockPos.MutableBlockPos p = worldPosition.mutable();
        int n = 0;
        while (n < MAX_TOWER) {
            p.move(Direction.DOWN);
            if (!level.getBlockState(p).is(KVBlocks.WIND_TOWER.get())) {
                break;
            }
            n++;
        }
        towerHeight = n;
        if (n < MIN_TOWER) {
            return Structure.broken(Line.of("tower_short", Integer.toString(n), Integer.toString(MIN_TOWER)));
        }
        if (!level.getBlockState(p).is(KVBlocks.GENERATOR_TERMINAL.get())) {
            return Structure.broken(Line.of("missing", KVBlocks.GENERATOR_TERMINAL.get().getDescriptionId(),
                    p.getX() + " " + p.getY() + " " + p.getZ()));
        }
        shelterAge = SHELTER_EVERY;
        return Structure.formed(p.immutable(), null);
    }

    @Override
    protected ElectricalNode node() {
        return ElectricalNode.plant(ElectricalNode.ALL_FACES, VoltageClass.MV.systemVolts(), SourceKind.GRID_FOLLOWING,
                RATED_WATTS, false, false);
    }

    @Override
    public double ratedWatts() {
        return RATED_WATTS;
    }

    @Override
    public double availableWatts() {
        return available;
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        outWatts = Math.max(0, grid.sourceWatts(key));
        if (--survey <= 0) {
            survey = SURVEY_TICKS;
            if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) {
                speed = 0;
            } else {
                if (++shelterAge >= SHELTER_EVERY) {
                    shelterAge = 0;
                    shelter = Wind.shelter(obstructions(level));
                }
                double height = worldPosition.getY() - level.getSeaLevel();
                speed = Wind.atHeight(Wind.baseSpeed(level.getRainLevel(1f), level.getThunderLevel(1f)), height)
                        * Wind.gust(level.getGameTime(), worldPosition.asLong() * 0x9E3779B97F4A7C15L) * shelter;
            }
            available = Wind.power(speed, RATED_WATTS);
        }
        grid.setAvailable(key, available);
    }

    /** Solid blocks in the rotor disc, one block upwind of the nacelle. */
    int obstructions(ServerLevel level) {
        Direction facing = facing();
        Direction right = facing.getClockWise();
        BlockPos hub = worldPosition.relative(facing);
        int count = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int a = -ROTOR_RADIUS; a <= ROTOR_RADIUS; a++) {
            for (int b = -ROTOR_RADIUS; b <= ROTOR_RADIUS; b++) {
                if (a * a + b * b > ROTOR_RADIUS * ROTOR_RADIUS) {
                    continue;
                }
                p.set(hub).move(right, a).move(Direction.UP, b);
                if (level.isLoaded(p) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    count++;
                }
            }
        }
        return count;
    }

    @Override
    protected void describe(List<Line> lines) {
        String ms = String.format(Locale.ROOT, "%.1f", speed);
        String exposure = String.format(Locale.ROOT, "%.0f%%", shelter * 100);
        String key = speed >= Wind.CUT_OUT ? "storm" : speed < Wind.CUT_IN ? "calm" : "wind";
        lines.add(Line.of(key, ms, exposure));
        lines.add(Line.of("tower", Integer.toString(towerHeight + 1)));
    }
}
