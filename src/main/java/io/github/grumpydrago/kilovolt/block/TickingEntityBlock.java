package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.ComparatorSource;
import io.github.grumpydrago.kilovolt.grid.GridEvents;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A block with a block entity that ticks on the server if it implements {@link ServerTicking}. */
public class TickingEntityBlock extends Block implements EntityBlock {
    private final Supplier<? extends BlockEntityType<?>> type;

    public TickingEntityBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    /** Whether this block gives a comparator signal (its block entity is a {@link ComparatorSource}). */
    protected boolean comparatorOutput() {
        return false;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return comparatorOutput();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return ComparatorSource.signal(level, pos);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                          BlockEntityType<T> blockEntityType) {
        if (level.isClientSide || blockEntityType != type.get()) {
            return null;
        }
        return (l, pos, s, be) -> {
            if (be instanceof ServerTicking ticking) {
                long t0 = System.nanoTime();
                ticking.serverTick((ServerLevel) l);
                GridEvents.timeMachine(System.nanoTime() - t0);
            }
            if (be instanceof ComparatorSource source) {
                source.comparatorTracker().update(be);
            }
        };
    }

    /** Turned with the structure it's part of (structure blocks, schematics): a facing turns with it. */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            var p = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
            return state.setValue(p, rotation.rotate(state.getValue(p)));
        }
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)) {
            var p = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
            return state.setValue(p, rotation.rotate(state.getValue(p)));
        }
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            return state.rotate(mirror.getRotation(state.getValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)));
        }
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)) {
            return state.rotate(mirror.getRotation(state.getValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)));
        }
        return state;
    }
}
