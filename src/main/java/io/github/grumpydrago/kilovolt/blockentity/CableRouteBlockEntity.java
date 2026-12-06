package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Registers one grid node per occupied slot of a cable route. The contents live in the block state;
 * whenever they change every slot is re-registered, since the derating depends on how full it is.
 */
public class CableRouteBlockEntity extends BlockEntity {
    /** Grouping derating by number of loaded circuits (1..4), after IEC 60364-5-52 table B.52.17. */
    private static final double[] DERATING = {1.0, 1.0, 0.88, 0.82, 0.77};

    private boolean joined;

    public CableRouteBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CABLE_ROUTE.get(), pos, state);
    }

    public static double derating(int occupied) {
        return DERATING[Math.max(0, Math.min(occupied, DERATING.length - 1))];
    }

    @Override
    public void onLoad() {
        super.onLoad();
        join();
    }

    @Override
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        if (joined && !slotsEqual(old, state)) {
            leave();
            join();
        }
    }

    private boolean unloaded;

    /** Chunk unloading: route slots are passive, so they stay in the grid, dormant. */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded = true;
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                grid.suspend(this::leave);
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!unloaded) {
            leave();
        }
    }

    private void join() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BlockState state = getBlockState();
        GridManager grid = GridManager.get(server);
        double factor = derating(CableRouteBlock.occupied(state));
        for (int slot = 0; slot < CableRouteBlock.MAX_SLOTS; slot++) {
            CableSpec spec = CableRouteBlock.cableIn(state, slot).spec();
            if (spec != null) {
                grid.register(GridManager.NodeKey.slot(worldPosition, slot), ElectricalNode.routeSlot(spec, factor, slot,
                        CableRouteBlock.faces(state)));
            }
        }
        joined = true;
    }

    private void leave() {
        if (joined && level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                for (int slot = 0; slot < CableRouteBlock.MAX_SLOTS; slot++) {
                    grid.unregister(GridManager.NodeKey.slot(worldPosition, slot));
                }
            }
        }
        joined = false;
    }

    private static boolean slotsEqual(BlockState a, BlockState b) {
        if (!a.hasProperty(CableRouteBlock.SLOTS.getFirst()) || !b.hasProperty(CableRouteBlock.SLOTS.getFirst())) {
            return false;
        }
        for (int slot = 0; slot < CableRouteBlock.MAX_SLOTS; slot++) {
            if (CableRouteBlock.cableIn(a, slot) != CableRouteBlock.cableIn(b, slot)) {
                return false;
            }
        }
        return CableRouteBlock.arms(a) == CableRouteBlock.arms(b); // the arms are the faces it connects through
    }

    /** Contents of a slot (for readouts). */
    public RouteCable cableIn(int slot) {
        return CableRouteBlock.cableIn(getBlockState(), slot);
    }
}
