package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.sim.protection.ProtectionState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Protection for breakers, fuses and board ways whose chunk isn't loaded. Their switch stays in the grid (see
 * {@link GridManager#suspend}) but their block entity doesn't tick, so when it unloads it hands its rating and
 * thermal state over here: the grid keeps heating and cooling it from the current through the switch, and opens
 * the switch if it trips. When the chunk loads again the block entity takes the outcome back (tripped, blown,
 * or just warm). Saved with the grid topology, so it holds over a restart.
 */
public final class DormantGuards {
    private static final double TICK_SECONDS = 0.05;

    /** What a guard was when saved (or when handed back). */
    public record Saved(NodeKey line, NodeKey load, ProtectionSpec spec, @Nullable String device, double progress,
                        boolean tripped) {}

    /** What happened while the device was away. */
    public record Outcome(double progress, boolean tripped) {}

    private static final class Guard {
        final NodeKey line;
        final NodeKey load;
        final ProtectionSpec spec;
        /** The device type for {@link ProtectionOperatedEvent}; null: no event (board ways don't post one). */
        final @Nullable String device;
        final ProtectionState state = new ProtectionState();
        boolean tripped;
        long branchId = -1;

        Guard(NodeKey line, NodeKey load, ProtectionSpec spec, @Nullable String device, double progress) {
            this.line = line;
            this.load = load;
            this.spec = spec;
            this.device = device;
            state.setProgress(progress);
        }
    }

    /** By the load-side node, which is unique to the device (or board way). */
    private final Map<NodeKey, Guard> byLoad = new HashMap<>();

    /** A device in an unloading chunk: watch its (closed) switch between {@code line} and {@code load}. */
    public void watch(NodeKey line, NodeKey load, ProtectionSpec spec, double progress, @Nullable String device) {
        byLoad.put(load, new Guard(line, load, spec, device, progress));
    }

    /** The device is back: what happened while it was away, or null if it wasn't watched. */
    public @Nullable Outcome take(NodeKey load) {
        Guard g = byLoad.remove(load);
        return g == null ? null : new Outcome(g.state.progress(), g.tripped);
    }

    /** Whether the device at {@code load} tripped while away (for tests and readouts). */
    public boolean tripped(NodeKey load) {
        Guard g = byLoad.get(load);
        return g != null && g.tripped;
    }

    /** Whether the device at {@code load} is being watched. */
    public boolean watching(NodeKey load) {
        return byLoad.containsKey(load);
    }

    public boolean isEmpty() {
        return byLoad.isEmpty();
    }

    public int size() {
        return byLoad.size();
    }

    void tick(GridManager grid, ServerLevel level) {
        for (Iterator<Guard> it = byLoad.values().iterator(); it.hasNext(); ) {
            Guard g = it.next();
            if (g.tripped) {
                continue;
            }
            if (!grid.hasBranch(g.branchId)) {
                g.branchId = grid.switchBetween(g.line, g.load);
                if (g.branchId < 0) {
                    it.remove(); // the device is gone (purged after its chunk came back without it)
                    continue;
                }
            }
            double amps = grid.isSwitchClosed(g.branchId) ? grid.branchAmps(g.branchId) : 0;
            if (g.state.update(g.spec.curve(), amps, g.spec.amps(), TICK_SECONDS) && amps != 0) {
                g.tripped = true;
                grid.setSwitch(g.branchId, false);
                grid.markTopologyChanged();
                if (g.device != null) {
                    NeoForge.EVENT_BUS.post(new ProtectionOperatedEvent(level, BlockPos.of(g.load.pos()), g.device,
                            ProtectionOperatedEvent.Cause.OVERCURRENT, amps));
                }
            }
        }
    }

    List<Saved> export() {
        List<Saved> out = new ArrayList<>(byLoad.size());
        for (Guard g : byLoad.values()) {
            out.add(new Saved(g.line, g.load, g.spec, g.device, g.state.progress(), g.tripped));
        }
        return out;
    }

    void restore(List<Saved> saved) {
        for (Saved s : saved) {
            Guard g = new Guard(s.line(), s.load(), s.spec(), s.device(), s.progress());
            g.tripped = s.tripped();
            byLoad.putIfAbsent(s.load(), g);
        }
    }
}
