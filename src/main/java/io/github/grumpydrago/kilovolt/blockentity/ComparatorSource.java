package io.github.grumpydrago.kilovolt.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block entity with a redstone comparator output (charge, fill, progress, output...). Ticking ones are
 * refreshed by {@link io.github.grumpydrago.kilovolt.block.TickingEntityBlock} after each tick; others call
 * {@link Tracker#update} when their value changes.
 */
public interface ComparatorSource {
    /** The signal now, 0–15. */
    int comparatorSignal();

    /** Remembers the last signal so neighbours are only told when it changes. */
    Tracker comparatorTracker();

    /** 0 when empty / idle; otherwise 1–15 in proportion, like a container. */
    static int fraction(double f) {
        if (!(f > 0)) {
            return 0;
        }
        return 1 + (int) Math.floor(Math.min(1, f) * 14);
    }

    static int signal(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ComparatorSource s ? s.comparatorSignal() : 0;
    }

    final class Tracker {
        private int last = -1;

        public void update(BlockEntity be) {
            Level level = be.getLevel();
            if (level == null || level.isClientSide || !(be instanceof ComparatorSource source)) {
                return;
            }
            int now = source.comparatorSignal();
            if (now != last) {
                boolean first = last < 0;
                last = now;
                if (!first || now != 0) {
                    level.updateNeighbourForOutputSignal(be.getBlockPos(), be.getBlockState().getBlock());
                }
            }
        }
    }
}
