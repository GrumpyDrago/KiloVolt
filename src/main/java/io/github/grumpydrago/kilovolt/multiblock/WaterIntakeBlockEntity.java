package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Boiler feed-water intake: a 16 B tank that pipes and buckets can fill with any water ({@code c:water}), and that draws {@link #MB_PER_SOURCE_TICK} per tick
 * from every water source block touching it (a river or lake intake).
 */
public class WaterIntakeBlockEntity extends BlockEntity implements ServerTicking {
    public static final int CAPACITY_MB = 16_000;
    public static final int MB_PER_SOURCE_TICK = 100;

    private final FluidTank tank = new FluidTank(CAPACITY_MB, stack -> stack.is(net.neoforged.neoforge.common.Tags.Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private int sources;
    private int rescan;

    public WaterIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.WATER_INTAKE.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    public int sources() {
        return sources;
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (--rescan <= 0) {
            rescan = 20;
            sources = 0;
            for (Direction d : Direction.values()) {
                FluidState fluid = level.getFluidState(worldPosition.relative(d));
                if (fluid.is(FluidTags.WATER) && fluid.isSource()) {
                    sources++;
                }
            }
        }
        if (sources > 0) {
            tank.fill(new FluidStack(Fluids.WATER, sources * MB_PER_SOURCE_TICK), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Draws {@code mb} of water. @return true if it was all there */
    public boolean draw(int mb) {
        if (mb <= 0) {
            return true;
        }
        FluidStack got = tank.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        return got.getAmount() >= mb;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}
