package io.github.grumpydrago.kilovolt.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * The fluid handlers around a block, looked up once and kept up to date by NeoForge (a capability lookup every
 * tick on every side is what a block pushing fluid would otherwise pay).
 */
final class FluidNeighbours {
    private static final Direction[] SIDES = Direction.values();

    private final BlockPos pos;
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IFluidHandler, Direction>[] caches = new BlockCapabilityCache[6];

    FluidNeighbours(BlockPos pos) {
        this.pos = pos;
    }

    /**
     * Offers up to {@code mb} from {@code tank} to each neighbour in turn (not below if {@code skipDown}), never to
     * {@code self} (its own handler, which a neighbour lookup can't return, but a multiblock part could).
     */
    void push(ServerLevel level, FluidTank tank, int mb, boolean skipDown, @Nullable IFluidHandler self) {
        for (Direction side : SIDES) {
            if (tank.isEmpty()) {
                return;
            }
            if (skipDown && side == Direction.DOWN) {
                continue;
            }
            BlockCapabilityCache<IFluidHandler, Direction> cache = caches[side.ordinal()];
            if (cache == null) {
                cache = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, pos.relative(side),
                        side.getOpposite());
                caches[side.ordinal()] = cache;
            }
            IFluidHandler target = cache.getCapability(); // null where unloaded
            if (target != null && target != self) {
                FluidUtil.tryFluidTransfer(target, tank, mb, true);
            }
        }
    }
}
