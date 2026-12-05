package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.grid.BranchKind;
import io.github.grumpydrago.kilovolt.sim.grid.GridEdit;
import io.github.grumpydrago.kilovolt.sim.grid.GridSimulator;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import io.github.grumpydrago.kilovolt.sim.grid.SimEvent;
import io.github.grumpydrago.kilovolt.sim.grid.SimResult;
import io.github.grumpydrago.kilovolt.sim.grid.SimSettings;
import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * One per {@link ServerLevel}: maps blocks to grid nodes and drives the background {@link GridSimulator}.
 * Server thread only.
 *
 * <ul>
 *   <li>Node / load / source id = {@link BlockPos#asLong()} of the block.</li>
 *   <li>Adjacent electrical blocks are linked by a branch: half a metre of each block's cable
 *       (devices touching directly use a tiny contact resistance).</li>
 *   <li>Blocks join on load and leave on unload/removal, so a grid crossing an unloaded chunk is split
 *       (Phase 2 policy; overhead lines in Phase 3 are stored independently of chunks).</li>
 * </ul>
 */
public final class GridManager {
    private static final Map<ServerLevel, GridManager> MANAGERS = new IdentityHashMap<>();
    private static final double CONTACT_OHMS = 1e-4;
    private static final CircuitType CIRCUIT = CircuitType.SINGLE_PHASE;

    private final ServerLevel level;
    private final GridSimulator sim;
    private SimResult result = SimResult.EMPTY;

    private final Map<Long, ElectricalNode> nodes = new HashMap<>();
    private final Map<Link, Long> links = new HashMap<>();
    private final Map<Long, Link> linkById = new HashMap<>();
    private final Map<Long, ThermalStage> hotBranches = new HashMap<>();
    private final Map<Long, Double> sentDemand = new HashMap<>();
    private long nextBranchId = 1;
    private boolean closed;

    /** Unordered pair of node ids. */
    private record Link(long a, long b) {
        static Link of(long x, long y) {
            return x < y ? new Link(x, y) : new Link(y, x);
        }
    }

    private GridManager(ServerLevel level) {
        this.level = level;
        SimSettings settings = SimSettings.defaults()
                .withSolveIntervalTicks(KiloVoltConfig.SOLVER_INTERVAL_TICKS.get());
        this.sim = new GridSimulator(settings, KiloVoltConfig.THREADED_SOLVER.get(),
                "KiloVolt-Grid-" + level.dimension().location());
    }

    // ---- lifecycle --------------------------------------------------------------------------

    public static GridManager get(ServerLevel level) {
        return MANAGERS.computeIfAbsent(level, GridManager::new);
    }

    public static @Nullable GridManager getIfPresent(ServerLevel level) {
        return MANAGERS.get(level);
    }

    static void close(ServerLevel level) {
        GridManager m = MANAGERS.remove(level);
        if (m != null) {
            m.shutdown();
        }
    }

    static void closeAll() {
        List.copyOf(MANAGERS.keySet()).forEach(GridManager::close);
    }

    private void shutdown() {
        closed = true;
        sim.close();
    }

    /** Start of the level tick: pick up the newest solve and react to its events. */
    void beginTick() {
        result = sim.collect();
        for (SimEvent event : result.events()) {
            if (event instanceof SimEvent.BranchThermalChanged t) {
                if (t.current() == ThermalStage.NORMAL || t.current() == ThermalStage.WARM) {
                    hotBranches.remove(t.branchId());
                } else if (linkById.containsKey(t.branchId())) {
                    hotBranches.put(t.branchId(), t.current());
                }
            }
        }
        if (level.getGameTime() % 10 == 0 && !hotBranches.isEmpty()) {
            showOverheating();
        }
    }

    /** End of the level tick: hand this tick's changes to the solver. */
    void endTick() {
        sim.endTick(level.getGameTime());
    }

    // ---- topology ---------------------------------------------------------------------------

    public void register(BlockPos pos, ElectricalNode node) {
        if (closed) {
            return;
        }
        long id = pos.asLong();
        if (nodes.containsKey(id)) {
            unregister(pos);
        }
        nodes.put(id, node);
        sim.queueEdit(new GridEdit.AddNode(id, node.nominalVolts()));
        if (node.source() != null) {
            sim.queueEdit(new GridEdit.AddSource(id, id, node.source().kind(), node.source().maxWatts(),
                    node.source().setpointVolts()));
        }
        if (node.load() != null) {
            sim.queueEdit(new GridEdit.AddLoad(id, id, node.load().priority()));
        }
        for (Direction dir : Direction.values()) {
            long otherId = pos.relative(dir).asLong();
            ElectricalNode other = nodes.get(otherId);
            if (other != null) {
                link(id, node, otherId, other);
            }
        }
    }

    public void unregister(BlockPos pos) {
        long id = pos.asLong();
        if (closed || nodes.remove(id) == null) {
            return;
        }
        for (Direction dir : Direction.values()) {
            Long branch = links.remove(Link.of(id, pos.relative(dir).asLong()));
            if (branch != null) {
                linkById.remove(branch);
                hotBranches.remove(branch);
            }
        }
        sentDemand.remove(id);
        sim.queueEdit(new GridEdit.RemoveNode(id)); // also removes its branches, load and source
    }

    private void link(long aId, ElectricalNode a, long bId, ElectricalNode b) {
        double ohmsPerMetre = 0.5 * (ohmsPerMetre(a) + ohmsPerMetre(b)); // half a block of each
        double ohms = ohmsPerMetre > 0 ? ohmsPerMetre * CIRCUIT.nodalOhmsFactor() : CONTACT_OHMS;
        double rated = Math.min(rated(a), rated(b));
        if (rated == Double.MAX_VALUE) {
            rated = 0; // device to device: no thermal limit
        }
        long branchId = nextBranchId++;
        Link link = Link.of(aId, bId);
        links.put(link, branchId);
        linkById.put(branchId, link);
        sim.queueEdit(new GridEdit.AddBranch(branchId, aId, bId, BranchKind.CONDUCTOR, CIRCUIT,
                ohms, 1.0, rated, true));
    }

    private static double ohmsPerMetre(ElectricalNode n) {
        return n.cable() == null ? 0 : n.cable().ohmsPerMetre();
    }

    private static double rated(ElectricalNode n) {
        return n.cable() == null ? Double.MAX_VALUE : n.cable().ratedAmps();
    }

    // ---- per-tick values --------------------------------------------------------------------

    /** Sets how many watts the load at {@code pos} wants. Only sends real changes to the solver. */
    public void setDemand(BlockPos pos, double watts) {
        long id = pos.asLong();
        if (closed || !nodes.containsKey(id)) {
            return;
        }
        Double previous = sentDemand.get(id);
        if (previous == null || Math.abs(previous - watts) > 1e-3) {
            sentDemand.put(id, watts);
            sim.setLoadDemand(id, watts);
        }
    }

    /** Watts the load at {@code pos} is currently receiving (0 if none / not solved yet). */
    public double servedWatts(BlockPos pos) {
        return orZero(result.loadServedWatts(pos.asLong()));
    }

    // ---- readings ---------------------------------------------------------------------------

    public @Nullable Reading read(BlockPos pos, Reading.Kind kind) {
        long id = pos.asLong();
        ElectricalNode node = nodes.get(id);
        if (node == null) {
            return null;
        }
        SimResult r = result;
        double amps = 0;
        ThermalStage worst = ThermalStage.NORMAL;
        for (Direction dir : Direction.values()) {
            Long branch = links.get(Link.of(id, pos.relative(dir).asLong()));
            if (branch == null) {
                continue;
            }
            amps = Math.max(amps, Math.abs(orZero(r.branchAmps(branch))));
            ThermalStage s = r.branchStage(branch);
            if (s != null && s.ordinal() > worst.ordinal()) {
                worst = s;
            }
        }
        IslandSummary island = r.islandOfNode(id);
        boolean on = island != null && island.energised();
        return new Reading(kind, on, orZero(r.nodeVolts(id)), node.nominalVolts(),
                amps, node.cable() == null ? 0 : node.cable().ratedAmps(), worst,
                node.load() != null ? orZero(r.loadDemandWatts(id)) : 0,
                node.load() != null ? orZero(r.loadServedWatts(id)) : 0,
                node.source() != null ? orZero(r.sourceOutputWatts(id)) : 0,
                0,
                island == null ? 0 : island.nodeCount(),
                island == null ? 0 : island.demandWatts(),
                island == null ? 0 : island.generationWatts(),
                island == null ? 0 : island.lossesWatts());
    }

    public boolean isRegistered(BlockPos pos) {
        return nodes.containsKey(pos.asLong());
    }

    // ---- effects ----------------------------------------------------------------------------

    private void showOverheating() {
        for (Map.Entry<Long, ThermalStage> e : hotBranches.entrySet()) {
            Link link = linkById.get(e.getKey());
            if (link == null) {
                continue;
            }
            BlockPos a = BlockPos.of(link.a());
            BlockPos b = BlockPos.of(link.b());
            if (!level.isLoaded(a) || !level.isLoaded(b)) {
                continue;
            }
            double x = (a.getX() + b.getX()) / 2.0 + 0.5;
            double y = (a.getY() + b.getY()) / 2.0 + 0.5;
            double z = (a.getZ() + b.getZ()) / 2.0 + 0.5;
            if (e.getValue() == ThermalStage.CRITICAL) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 2, 0.1, 0.1, 0.1, 0.01);
                level.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
                if (level.random.nextInt(4) == 0) {
                    level.playSound(null, x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.2f);
                }
            } else {
                level.sendParticles(ParticleTypes.SMOKE, x, y, z, 2, 0.1, 0.1, 0.1, 0.01);
            }
        }
    }

    private static double orZero(double v) {
        return Double.isNaN(v) ? 0 : v;
    }

    @Override
    public String toString() {
        return "GridManager[" + level.dimension().location() + ", " + nodes.size() + " nodes]";
    }
}
