package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Grid-tie solar inverter: the array touching its back face, converted at {@link #EFFICIENCY}. */
public class SolarInverterBlockEntity extends GeneratorBlockEntity {
    public static final double EFFICIENCY = 0.96;

    public SolarInverterBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.SOLAR_INVERTER.get(), pos, state);
    }

    @Override
    protected Survey survey(ServerLevel level) {
        SolarArray array = SolarArray.scan(level, worldPosition.relative(front().getOpposite()));
        if (array.panels() == 0) {
            return Survey.of(0, "no_panels");
        }
        double sun = SolarArray.irradiance(level);
        String panels = array.lit() + "/" + array.panels();
        return Survey.of(array.watts(sun) * EFFICIENCY, sun > 0 ? "solar" : "night", panels, Units.percent(sun));
    }
}
