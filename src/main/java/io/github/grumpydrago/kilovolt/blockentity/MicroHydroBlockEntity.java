package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

/** Micro-hydro turbine: the head is the unbroken column of water directly above it (up to 16 m). */
public class MicroHydroBlockEntity extends GeneratorBlockEntity {

    public MicroHydroBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.MICRO_HYDRO.get(), pos, state);
    }

    @Override
    protected Survey survey(ServerLevel level) {
        int head = head(level);
        return head == 0 ? Survey.of(0, "no_head")
                : Survey.of(Hydro.power(head), "hydro", Integer.toString(head));
    }

    int head(ServerLevel level) {
        int head = 0;
        BlockPos.MutableBlockPos p = worldPosition.mutable();
        while (head < Hydro.MAX_HEAD) {
            p.move(0, 1, 0);
            if (!level.isLoaded(p) || !level.getFluidState(p).is(FluidTags.WATER)) {
                break;
            }
            head++;
        }
        return head;
    }
}
