package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.grid.BranchKind;
import io.github.grumpydrago.kilovolt.sim.grid.GridEdit;
import io.github.grumpydrago.kilovolt.sim.grid.GridSimulator;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import io.github.grumpydrago.kilovolt.sim.grid.SimEvent;
import io.github.grumpydrago.kilovolt.sim.grid.SimResult;
import io.github.grumpydrago.kilovolt.sim.grid.SimSettings;
import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 *   <li>A node is identified by a {@link NodeKey}: a block position plus a slot ({@link #BLOCK_SLOT} for
 *       ordinary blocks, 0..3 for the circuits inside a cable route). Grid ids are allocated here.</li>
 *   <li>Adjacent nodes link automatically when {@link #canLink compatible}: block↔block, same slot↔same slot,
 *       and a junction box ↔ the slot it taps. A link is half a block of each side's cable
 *       (devices touching directly use a tiny contact resistance).</li>
 *   <li>Overhead wires ({@link OverheadWires}) link connectors directly, with the wire's length.</li>
 *   <li>Blocks join on load and leave on unload/removal, so a grid crossing an unloaded chunk is split.
 *       Overhead wires are saved independently and re-link when both ends are loaded again.</li>
 * </ul>
 */
public final class GridManager {
    public static final int BLOCK_SLOT = -1;

    private static final Map<ServerLevel, GridManager> MANAGERS = new IdentityHashMap<>();
    private static final double CONTACT_OHMS = 1e-4;
    private static final CircuitType CIRCUIT = CircuitType.SINGLE_PHASE;

    private final ServerLevel level;
    private final GridSimulator sim;
    private SimResult result = SimResult.EMPTY;

    private final Map<NodeKey, Entry> nodes = new HashMap<>();
    private final Map<Long, List<NodeKey>> keysAtPos = new HashMap<>();
    private final Map<Long, NodeKey> keyById = new HashMap<>();
    private final Map<Link, Long> links = new HashMap<>();
    private final Map<Long, Link> linkById = new HashMap<>();
    private final Map<Long, ThermalStage> hotBranches = new HashMap<>();
    private long nextNodeId = 1;
    private long nextBranchId = 1;
    private boolean closed;

    /** A node: block position + slot. */
    public record NodeKey(long pos, int slot) {
        public static NodeKey block(BlockPos pos) {
            return new NodeKey(pos.asLong(), BLOCK_SLOT);
        }

        public static NodeKey slot(BlockPos pos, int slot) {
            return new NodeKey(pos.asLong(), slot);
        }
    }

    private static final class Entry {
        final long id;
        final ElectricalNode node;
        final Set<Link> links = new HashSet<>();
        double sentDemand = Double.NaN;

        Entry(long id, ElectricalNode node) {
            this.id = id;
            this.node = node;
        }
    }

    /** Unordered pair of node ids; {@code wire} distinguishes an overhead line from adjacency. */
    private record Link(long a, long b, boolean wire) {
        static Link of(long x, long y, boolean wire) {
            return x < y ? new Link(x, y, wire) : new Link(y, x, wire);
        }

        long other(long id) {
            return id == a ? b : a;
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
            m.closed = true;
            m.sim.close();
        }
    }

    static void closeAll() {
        List.copyOf(MANAGERS.keySet()).forEach(GridManager::close);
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

    /** Registers an ordinary block node. */
    public void register(BlockPos pos, ElectricalNode node) {
        register(NodeKey.block(pos), node);
    }

    public void register(NodeKey key, ElectricalNode node) {
        if (closed) {
            return;
        }
        if (nodes.containsKey(key)) {
            unregister(key);
        }
        Entry entry = new Entry(nextNodeId++, node);
        nodes.put(key, entry);
        keyById.put(entry.id, key);
        keysAtPos.computeIfAbsent(key.pos(), p -> new ArrayList<>(1)).add(key);

        sim.queueEdit(new GridEdit.AddNode(entry.id, node.nominalVolts()));
        if (node.source() != null) {
            sim.queueEdit(new GridEdit.AddSource(entry.id, entry.id, node.source().kind(),
                    node.source().maxWatts(), node.source().setpointVolts()));
        }
        if (node.load() != null) {
            sim.queueEdit(new GridEdit.AddLoad(entry.id, entry.id, node.load().priority()));
        }

        BlockPos pos = BlockPos.of(key.pos());
        for (Direction dir : Direction.values()) {
            List<NodeKey> neighbours = keysAtPos.get(pos.relative(dir).asLong());
            if (neighbours == null) {
                continue;
            }
            for (NodeKey otherKey : neighbours) {
                Entry other = nodes.get(otherKey);
                if (canLink(key, node, otherKey, other.node)) {
                    linkAdjacent(entry, other);
                }
            }
        }
        if (node.kind() == ElectricalNode.Kind.CONNECTOR) {
            for (OverheadWires.Wire wire : OverheadWires.get(level).at(pos)) {
                Entry other = nodes.get(NodeKey.block(wire.other(pos)));
                if (other != null && other.node.kind() == ElectricalNode.Kind.CONNECTOR) {
                    linkWire(entry, other, wire);
                }
            }
        }
    }

    public void unregister(BlockPos pos) {
        unregister(NodeKey.block(pos));
    }

    public void unregister(NodeKey key) {
        Entry entry = nodes.remove(key);
        if (closed || entry == null) {
            return;
        }
        keyById.remove(entry.id);
        List<NodeKey> atPos = keysAtPos.get(key.pos());
        if (atPos != null) {
            atPos.remove(key);
            if (atPos.isEmpty()) {
                keysAtPos.remove(key.pos());
            }
        }
        for (Link link : entry.links) {
            Long branch = links.remove(link);
            if (branch != null) {
                linkById.remove(branch);
                hotBranches.remove(branch);
            }
            NodeKey otherKey = keyById.get(link.other(entry.id));
            Entry other = otherKey == null ? null : nodes.get(otherKey);
            if (other != null) {
                other.links.remove(link);
            }
        }
        sim.queueEdit(new GridEdit.RemoveNode(entry.id)); // also removes its branches, load and source
    }

    /**
     * Linking rules: ordinary blocks link to each other; route slots link only to the same slot;
     * a junction box links to the slot it taps.
     */
    static boolean canLink(NodeKey a, ElectricalNode na, NodeKey b, ElectricalNode nb) {
        boolean aSlot = a.slot() != BLOCK_SLOT;
        boolean bSlot = b.slot() != BLOCK_SLOT;
        if (aSlot && bSlot) {
            return a.slot() == b.slot();
        }
        if (!aSlot && !bSlot) {
            return true;
        }
        ElectricalNode blockNode = aSlot ? nb : na;
        int slot = aSlot ? a.slot() : b.slot();
        return blockNode.kind() == ElectricalNode.Kind.JUNCTION && blockNode.tapSlot() == slot;
    }

    private void linkAdjacent(Entry a, Entry b) {
        double ohmsPerMetre = 0.5 * (ohmsPerMetre(a.node) + ohmsPerMetre(b.node)); // half a block of each
        double ohms = ohmsPerMetre > 0 ? ohmsPerMetre * CIRCUIT.nodalOhmsFactor() : CONTACT_OHMS;
        addBranch(a, b, false, ohms, minRating(a.node.ratedAmps(), b.node.ratedAmps()));
    }

    private void linkWire(Entry a, Entry b, OverheadWires.Wire wire) {
        CableSpec spec = wire.spec();
        double ohms = spec.ohmsPerMetre() * wire.length() * CIRCUIT.nodalOhmsFactor();
        addBranch(a, b, true, ohms, spec.ratedAmps());
    }

    private void addBranch(Entry a, Entry b, boolean wire, double ohms, double rated) {
        Link link = Link.of(a.id, b.id, wire);
        if (links.containsKey(link)) {
            return;
        }
        long branchId = nextBranchId++;
        links.put(link, branchId);
        linkById.put(branchId, link);
        a.links.add(link);
        b.links.add(link);
        sim.queueEdit(new GridEdit.AddBranch(branchId, a.id, b.id, BranchKind.CONDUCTOR, CIRCUIT,
                ohms, 1.0, rated, true));
    }

    /** 0 means "no limit"; otherwise the smaller of the two limits. */
    private static double minRating(double a, double b) {
        if (a <= 0) {
            return b;
        }
        if (b <= 0) {
            return a;
        }
        return Math.min(a, b);
    }

    private static double ohmsPerMetre(ElectricalNode n) {
        return n.cable() == null ? 0 : n.cable().ohmsPerMetre();
    }

    // ---- overhead wires ---------------------------------------------------------------------

    /** Links a newly placed wire if both connectors are loaded. */
    void wireAdded(OverheadWires.Wire wire) {
        Entry a = nodes.get(NodeKey.block(wire.a()));
        Entry b = nodes.get(NodeKey.block(wire.b()));
        if (a != null && b != null) {
            linkWire(a, b, wire);
        }
    }

    void wireRemoved(OverheadWires.Wire wire) {
        Entry a = nodes.get(NodeKey.block(wire.a()));
        Entry b = nodes.get(NodeKey.block(wire.b()));
        if (a == null || b == null) {
            return;
        }
        Link link = Link.of(a.id, b.id, true);
        Long branch = links.remove(link);
        if (branch != null) {
            linkById.remove(branch);
            hotBranches.remove(branch);
            a.links.remove(link);
            b.links.remove(link);
            sim.queueEdit(new GridEdit.RemoveBranch(branch));
        }
    }

    // ---- per-tick values --------------------------------------------------------------------

    /** Sets how many watts the load at {@code pos} wants. Only sends real changes to the solver. */
    public void setDemand(BlockPos pos, double watts) {
        Entry entry = nodes.get(NodeKey.block(pos));
        if (closed || entry == null) {
            return;
        }
        if (!(Math.abs(entry.sentDemand - watts) <= 1e-3)) { // also true for the initial NaN
            entry.sentDemand = watts;
            sim.setLoadDemand(entry.id, watts);
        }
    }

    /** Watts the load at {@code pos} is currently receiving (0 if none / not solved yet). */
    public double servedWatts(BlockPos pos) {
        Entry entry = nodes.get(NodeKey.block(pos));
        return entry == null ? 0 : orZero(result.loadServedWatts(entry.id));
    }

    // ---- readings ---------------------------------------------------------------------------

    public @Nullable Reading read(BlockPos pos, Reading.Kind kind) {
        return read(NodeKey.block(pos), kind);
    }

    public @Nullable Reading read(NodeKey key, Reading.Kind kind) {
        Entry entry = nodes.get(key);
        if (entry == null) {
            return null;
        }
        SimResult r = result;
        long id = entry.id;
        double amps = 0;
        ThermalStage worst = ThermalStage.NORMAL;
        for (Link link : entry.links) {
            Long branch = links.get(link);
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
        ElectricalNode node = entry.node;
        return new Reading(kind, on, orZero(r.nodeVolts(id)), node.nominalVolts(),
                amps, node.ratedAmps(), worst,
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
        return nodes.containsKey(NodeKey.block(pos));
    }

    // ---- effects ----------------------------------------------------------------------------

    private void showOverheating() {
        for (Map.Entry<Long, ThermalStage> e : hotBranches.entrySet()) {
            Link link = linkById.get(e.getKey());
            NodeKey ka = link == null ? null : keyById.get(link.a());
            NodeKey kb = link == null ? null : keyById.get(link.b());
            if (ka == null || kb == null) {
                continue;
            }
            BlockPos a = BlockPos.of(ka.pos());
            BlockPos b = BlockPos.of(kb.pos());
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
