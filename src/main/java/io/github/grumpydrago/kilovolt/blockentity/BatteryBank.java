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
 * so mixed and unevenly charged racks behave sensibly. Several devices on one bank {@linkplain #claim claim} it
 * and split each module's rate limits between them, so two inverters can't draw a module at twice its rating.
 */
public final class BatteryBank {
    public static final int MAX_MODULES = 64;
    public static final BatteryBank EMPTY = new BatteryBank(List.of());

    private final List<BatteryBlockEntity> modules;
    /** Game tick of the last {@link #claim}, or -1 if never claimed (then this device has the bank alone). */
    private long now = -1;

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

    /** The device at {@code user} is using this bank this tick: call before charging or discharging. */
    public void claim(BlockPos user, long gameTime) {
        now = gameTime;
        for (BatteryBlockEntity m : modules) {
            m.claim(user, gameTime);
        }
    }

    /** This device's share of a module's rates. */
    private double part(BatteryBlockEntity m) {
        return now < 0 ? 1 : 1.0 / m.users(now);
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
                    case 2 -> m.battery().maxChargeWatts() * part(m);
                    default -> m.battery().maxDischargeWatts() * part(m);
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
                accepted += m.battery().charge(m.battery().maxChargeWatts() * part(m) * share, seconds);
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
                delivered += m.battery().discharge(m.battery().maxDischargeWatts() * part(m) * share, seconds);
                m.changed();
            }
        }
        return delivered;
    }
}
