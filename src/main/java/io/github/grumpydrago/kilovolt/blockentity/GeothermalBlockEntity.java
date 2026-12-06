package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Geothermal generator: {@link #WATTS_PER_SOURCE} for every lava source block touching it. */
public class GeothermalBlockEntity extends GeneratorBlockEntity {
    public static final double WATTS_PER_SOURCE = 800;

    public GeothermalBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.GEOTHERMAL.get(), pos, state);
    }

    @Override
    protected int surveyTicks() {
        return 40;
    }

    @Override
    protected Survey survey(ServerLevel level) {
        int sources = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = worldPosition.relative(d);
            FluidState fluid = level.isLoaded(n) ? level.getFluidState(n) : null;
            if (fluid != null && fluid.is(FluidTags.LAVA) && fluid.isSource()) {
                sources++;
            }
        }
        return sources == 0 ? Survey.of(0, "no_lava")
                : Survey.of(sources * WATTS_PER_SOURCE, "geothermal", Integer.toString(sources));
    }
}
