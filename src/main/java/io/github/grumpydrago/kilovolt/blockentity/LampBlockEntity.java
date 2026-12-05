package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A 60 W light. Lit while it gets at least 80 % of its power (i.e. not browned out). */
public class LampBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    public static final double WATTS = 60;

    public LampBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.LAMP.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 1); // lighting is shed after other loads
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.LAMP;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        grid.setDemand(worldPosition, WATTS);
        if (level.getGameTime() % 5 == 0) {
            boolean lit = grid.servedWatts(worldPosition) >= 0.8 * WATTS;
            BlockState state = getBlockState();
            if (state.getValue(HeaterBlock.LIT) != lit) {
                level.setBlock(worldPosition, state.setValue(HeaterBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }
}
