package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base for block entities that are a node in the grid. Joins on load, leaves on unload / removal. */
public abstract class ElectricalBlockEntity extends BlockEntity {

    protected ElectricalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What this block is electrically. */
    protected abstract ElectricalNode describe();

    public abstract Reading.Kind readingKind();

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            GridManager.get(server).register(worldPosition, describe());
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        leaveGrid();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        leaveGrid();
    }

    private void leaveGrid() {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.getIfPresent(server);
            if (grid != null) {
                grid.unregister(worldPosition);
            }
        }
    }
}
