package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.BatteryBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * The battery modules connected to a device: every battery reachable from {@code start} through touching
 * batteries (up to {@link #MAX_MODULES}). Power is shared in proportion to what each module can take or give,
 * so mixed and unevenly charged racks behave sensibly.
 */
public final class BatteryBank {
    public static final int MAX_MODULES = 64;
    public static final BatteryBank EMPTY = new BatteryBank(List.of());

    private final List<BatteryBlockEntity> modules;

    private BatteryBank(List<BatteryBlockEntity> modules) {
        this.modules = modules;
    }

    public static BatteryBank scan(Level level, BlockPos start) {
        if (!(level.getBlockState(start).getBlock() instanceof BatteryBlock)) {
            return EMPTY;
        }
        List<BatteryBlockEntity> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && found.size() < MAX_MODULES) {
            BlockPos p = queue.poll();
            if (!(level.getBlockEntity(p) instanceof BatteryBlockEntity be)) {
                continue;
            }
            found.add(be);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (level.isLoaded(n) && seen.add(n) && level.getBlockState(n).getBlock() instanceof BatteryBlock) {
                    queue.add(n);
                }
            }
        }
        return new BatteryBank(found);
    }

    public int size() {
        return modules.size();
    }

    public double energyWh() {
        return sum(0);
    }

    public double capacityWh() {
        return sum(1);
    }

    public double maxChargeWatts() {
        return sum(2);
    }

    public double maxDischargeWatts() {
        return sum(3);
    }

    public double soc() {
        double cap = capacityWh();
        return cap > 0 ? energyWh() / cap : 0;
    }

    private double sum(int what) {
        double total = 0;
        for (BatteryBlockEntity m : modules) {
            if (!m.isRemoved()) {
                total += switch (what) {
                    case 0 -> m.battery().energyWh();
                    case 1 -> m.battery().capacityWh();
                    case 2 -> m.battery().maxChargeWatts();
                    default -> m.battery().maxDischargeWatts();
                };
            }
        }
        return total;
    }

    /** @return watts accepted */
    public double charge(double watts, double seconds) {
        double max = maxChargeWatts();
        if (!(watts > 0) || max <= 0) {
            return 0;
        }
        double share = Math.min(1, watts / max);
        double accepted = 0;
        for (BatteryBlockEntity m : modules) {
            if (!m.isRemoved()) {
                accepted += m.battery().charge(m.battery().maxChargeWatts() * share, seconds);
                m.changed();
            }
        }
        return accepted;
    }

    /** @return watts delivered */
    public double discharge(double watts, double seconds) {
        double max = maxDischargeWatts();
        if (!(watts > 0) || max <= 0) {
            return 0;
        }
        double share = Math.min(1, watts / max);
        double delivered = 0;
        for (BatteryBlockEntity m : modules) {
            if (!m.isRemoved()) {
                delivered += m.battery().discharge(m.battery().maxDischargeWatts() * share, seconds);
                m.changed();
            }
        }
        return delivered;
    }
}
