package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.grid.BranchKind;
import io.github.grumpydrago.kilovolt.sim.grid.GridEdit;
import io.github.grumpydrago.kilovolt.sim.grid.GridSimulator;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import io.github.grumpydrago.kilovolt.sim.grid.SimEvent;
import io.github.grumpydrago.kilovolt.sim.grid.SimResult;
import io.github.grumpydrago.kilovolt.sim.grid.SimSettings;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import java.util.ArrayList;
import java.util.Collections;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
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
    /** Insulation tolerates this much above its class's maximum before it starts to break down. */
    private static final double OVERSTRESS_MARGIN = 1.1;

    private final ServerLevel level;
    private final GridSimulator sim;
    private SimResult result = SimResult.EMPTY;

    private final Map<NodeKey, Entry> nodes = new HashMap<>();
    private final Map<Long, List<NodeKey>> keysAtPos = new HashMap<>();
    private final Map<Long, NodeKey> keyById = new HashMap<>();
    private final Map<Link, Long> links = new HashMap<>();
    private final Map<Long, Link> linkById = new HashMap<>();
    private final Map<Long, ThermalStage> hotBranches = new HashMap<>();
    /** Game tick at which each branch became CRITICAL (for burn-out). */
    private final Map<Long, Long> criticalSince = new HashMap<>();
    /** Transformer branches as last sent, so a tap change can resend them with a new ratio. */
    private final Map<Long, GridEdit.AddBranch> transformers = new HashMap<>();
    /** Nodes energised above their insulation class, and the game tick it started (for flashover). */
    private final Map<NodeKey, Long> overstressedSince = new HashMap<>();
    /** Nodes with a grid-forming source. */
    private final Set<Entry> formers = new HashSet<>();
    /** Switch branches that are open (all others closed). */
    private final Set<Long> openSwitches = new HashSet<>();
    /** Switches carrying fewer than all three phases (single-pole breakers), by branch id: their phase mask. */
    private final Map<Long, Integer> switchPhases = new HashMap<>();
    /** Sources whose frequency protection tripped, waiting for their block entity to notice. */
    private final Set<NodeKey> trips = new HashSet<>();
    private long nextNodeId = 1;
    private long nextBranchId = 1;
    private boolean closed;

    // ---- dormancy: passive equipment in unloaded chunks stays in the grid ----
    /** Set while a block entity in an unloading chunk leaves the grid (see {@link #suspend}). */
    private boolean suspending;
    /** Passive nodes whose chunk is unloaded (or that were restored from the save), and since when. */
    private final Map<NodeKey, Long> dormant = new HashMap<>();
    /** When each chunk holding dormant nodes was first seen loaded again. */
    private final Map<Long, Long> chunkSeenLoaded = new HashMap<>();
    /** Ticks a reloaded chunk gets for its block entities to take their nodes back before leftovers go. */
    static final int DORMANT_GRACE_TICKS = 40;
    private boolean topologyChanged;
    /** MV / HV insulators (bare conductors you can touch), for the shock checks. */
    private final Set<NodeKey> bareConnectors = new HashSet<>();
    /** Protective devices in unloaded chunks, still watching their switch. */
    private final DormantGuards guards = new DormantGuards();
    /**
     * Equipment that burnt out or flashed over while its chunk was unloaded: already out of the grid, destroyed
     * once the chunk loads (true: flashover, false: burnout).
     */
    private final Map<NodeKey, Boolean> destroyLater = new HashMap<>();
    // ---- load statistics (/kilovolt stats) ----
    /** Server-thread time per tick: grid upkeep (incl. hazards, and the solve itself when inline). */
    private final TickWindow gridTime = new TickWindow();
    /** Server-thread time per tick in KiloVolt block entities (generators, machines, outlets...). */
    private final TickWindow machineTime = new TickWindow();
    /** Both of the above together, for the peak. */
    private final TickWindow mainTime = new TickWindow();
    /** Longest solve seen each tick. */
    private final TickWindow solvePeaks = new TickWindow();
    /** One sample per tick of the simulator's running totals and the clock, over the window. */
    private final long[] solveNanosAt = new long[TickWindow.SIZE + 1];
    private final long[] solvesAt = new long[TickWindow.SIZE + 1];
    private final long[] wallAt = new long[TickWindow.SIZE + 1];
    private int sampleHead;
    private int samples;
    private int machinesTicked;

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
        double sentVars = Double.NaN;
        /** The phase the load was put on (null without a load). */
        @Nullable Phase phase;
        double sentAvailable = Double.NaN;
        double sentSink = Double.NaN;

        Entry(long id, ElectricalNode node) {
            this.id = id;
            this.node = node;
        }
    }

    /** How two nodes are joined. */
    private enum LinkType {
        /** Neighbouring blocks (half a block of each side's conductor). */
        ADJACENT,
        /** An overhead wire between connectors. */
        WIRE,
        /** A switchable branch inside one device (breaker, fuse, switch, board way). */
        SWITCH,
        /** A transformer's windings, primary to secondary. */
        TRANSFORMER
    }

    /** Unordered pair of node ids plus how they are joined. */
    private record Link(long a, long b, LinkType type) {
        static Link of(long x, long y, LinkType type) {
            return x < y ? new Link(x, y, type) : new Link(y, x, type);
        }

        long other(long id) {
            return id == a ? b : a;
        }
    }

    private final boolean threePhase;

    private GridManager(ServerLevel level) {
        this.level = level;
        SimSettings settings = SimSettings.defaults()
                .withSolveIntervalTicks(KiloVoltConfig.SOLVER_INTERVAL_TICKS.get())
                .withThreePhase(KiloVoltConfig.THREE_PHASE.get());
        this.threePhase = settings.threePhase();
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
            if (event instanceof SimEvent.SourceTripped t) {
                NodeKey key = keyById.get(t.sourceId());
                if (key != null) {
                    trips.add(key);
                }
            } else if (event instanceof SimEvent.BranchThermalChanged t) {
                if (t.current() == ThermalStage.NORMAL || t.current() == ThermalStage.WARM) {
                    hotBranches.remove(t.branchId());
                } else if (linkById.containsKey(t.branchId())) {
                    hotBranches.put(t.branchId(), t.current());
                }
                if (t.current() == ThermalStage.CRITICAL && linkById.containsKey(t.branchId())) {
                    criticalSince.putIfAbsent(t.branchId(), level.getGameTime());
                } else {
                    criticalSince.remove(t.branchId());
                }
            }
        }
        if (level.getGameTime() % 10 == 0 && !hotBranches.isEmpty()) {
            showOverheating();
        }
        if (!criticalSince.isEmpty()) {
            Burnout.check(this, level, criticalSince);
        }
        if (level.getGameTime() % 10 == 0) {
            checkInsulation();
        }
        if (!dormant.isEmpty() && level.getGameTime() % 20 == 0) {
            purgeStaleDormant();
        }
        if (!guards.isEmpty()) {
            guards.tick(this, level);
        }
        if (!destroyLater.isEmpty()) {
            destroyArrived();
        }
    }

    /**
     * Statistics for {@code /kilovolt stats}, over the last {@link TickWindow#SIZE} ticks.
     *
     * @param gridMillis      server thread, per tick: grid upkeep (and the solve itself when not threaded)
     * @param machineMillis   server thread, per tick: KiloVolt block entities
     * @param mainPeakMillis  server thread, the worst tick (grid + machines)
     * @param solveMillis     average solve; on the solver thread when {@code threaded}
     * @param solverBusy      fraction of wall time spent solving (0..1)
     */
    public record Stats(int nodes, int dormant, int islands, int energisedIslands, int machines,
                        double gridMillis, double machineMillis, double mainPeakMillis, boolean threaded,
                        double solveMillis, double solvePeakMillis, double solvesPerSecond, double solverBusy,
                        @Nullable Throwable lastError) {
        /** Server-thread time per tick, the part that costs TPS. */
        public double mainMillis() {
            return gridMillis + machineMillis;
        }
    }

    public Stats stats() {
        int energised = 0;
        for (IslandSummary s : result.islands()) {
            if (s.energised()) {
                energised++;
            }
        }
        double solveMillis = 0;
        double perSecond = 0;
        double busy = 0;
        if (samples > 1) {
            int newest = Math.floorMod(sampleHead - 1, wallAt.length);
            int oldest = Math.floorMod(sampleHead - samples, wallAt.length);
            long dNanos = solveNanosAt[newest] - solveNanosAt[oldest];
            long dSolves = solvesAt[newest] - solvesAt[oldest];
            long dWall = Math.max(1, wallAt[newest] - wallAt[oldest]);
            solveMillis = dSolves > 0 ? dNanos / (double) dSolves / 1e6 : 0;
            perSecond = dSolves * 1e9 / dWall;
            busy = Math.min(1, dNanos / (double) dWall);
        }
        return new Stats(nodes.size(), dormant.size(), result.islands().size(), energised, machinesTicked,
                gridTime.averageMillis(), machineTime.averageMillis(), mainTime.peakMillis(), sim.isThreaded(),
                solveMillis, solvePeaks.peakMillis(), perSecond, busy, sim.lastError());
    }

    /** Records one tick's server-thread cost (from {@link GridEvents}) and samples the solver. */
    void recordLoad(long gridNanos, long machineNanos, int machines) {
        gridTime.add(gridNanos);
        machineTime.add(machineNanos);
        mainTime.add(gridNanos + machineNanos);
        machinesTicked = machines;
        solvePeaks.add(sim.takePeakSolveNanos());
        solveNanosAt[sampleHead] = sim.totalSolveNanos();
        solvesAt[sampleHead] = sim.totalSolves();
        wallAt[sampleHead] = System.nanoTime();
        sampleHead = (sampleHead + 1) % wallAt.length;
        if (samples < wallAt.length) {
            samples++;
        }
    }

    // ---- dormancy ---------------------------------------------------------------------------

    /**
     * Runs {@code leave} (a block entity leaving the grid because its chunk is unloading) so that passive
     * nodes (cables, connectors, switchgear and transformer terminals: no source, no load) stay in the grid as
     * dormant nodes instead of being removed. A line through chunks nobody is near keeps carrying power.
     * Generators and loads still leave: they can't run while unloaded.
     */
    public void suspend(Runnable leave) {
        suspending = true;
        try {
            leave.run();
        } finally {
            suspending = false;
        }
    }

    /** Whether a block entity is leaving because its chunk is unloading (it may hand over its protection). */
    public boolean isSuspending() {
        return suspending;
    }

    public DormantGuards guards() {
        return guards;
    }

    void markTopologyChanged() {
        topologyChanged = true;
    }

    /**
     * Equipment that failed in an unloaded chunk: cut it out of the grid now (every node at the block, or just
     * the one route slot), and destroy it once the chunk loads.
     */
    public void destroyWhenLoaded(NodeKey key, boolean flashover) {
        if (key.slot() == BLOCK_SLOT) {
            List<NodeKey> atPos = keysAtPos.get(key.pos());
            if (atPos != null) {
                List.copyOf(atPos).forEach(this::unregister);
            }
        } else {
            unregister(key);
        }
        destroyLater.put(key, flashover);
        topologyChanged = true;
    }

    /** Pending destruction (for tests). */
    public boolean destroyPending(NodeKey key) {
        return destroyLater.containsKey(key);
    }

    private void destroyArrived() {
        List<Map.Entry<NodeKey, Boolean>> ready = new ArrayList<>();
        for (Map.Entry<NodeKey, Boolean> e : destroyLater.entrySet()) {
            if (level.isLoaded(BlockPos.of(e.getKey().pos()))) {
                ready.add(e);
            }
        }
        for (Map.Entry<NodeKey, Boolean> e : ready) {
            destroyLater.remove(e.getKey());
            topologyChanged = true;
            Burnout.destroyArrived(level, e.getKey(), e.getValue());
        }
    }

    /** The switch branch between two nodes, or -1. */
    long switchBetween(NodeKey a, NodeKey b) {
        Entry ea = nodes.get(a);
        Entry eb = nodes.get(b);
        if (ea == null || eb == null) {
            return -1;
        }
        Long id = links.get(Link.of(ea.id, eb.id, LinkType.SWITCH));
        return id == null ? -1 : id;
    }

    boolean hasBranch(long branchId) {
        return branchId >= 0 && linkById.containsKey(branchId);
    }

    public boolean isSwitchClosed(long branchId) {
        return hasBranch(branchId) && !openSwitches.contains(branchId);
    }

    static boolean passive(ElectricalNode node) {
        return node.source() == null && node.load() == null;
    }

    public boolean isDormant(NodeKey key) {
        return dormant.containsKey(key);
    }

    public int dormantCount() {
        return dormant.size();
    }

    public int nodeCount() {
        return nodes.size();
    }

    /**
     * Dormant nodes in a chunk that has been loaded for a while but whose block entity never took them back:
     * the block is gone (edited outside the game, or the save was rolled back). Remove them.
     */
    private void purgeStaleDormant() {
        long now = level.getGameTime();
        Set<Long> loadedChunks = new HashSet<>();
        List<NodeKey> stale = new ArrayList<>();
        for (NodeKey key : dormant.keySet()) {
            int cx = BlockPos.getX(key.pos()) >> 4;
            int cz = BlockPos.getZ(key.pos()) >> 4;
            long chunk = net.minecraft.world.level.ChunkPos.asLong(cx, cz);
            if (!level.hasChunk(cx, cz)) {
                chunkSeenLoaded.remove(chunk);
                continue;
            }
            loadedChunks.add(chunk);
            long since = chunkSeenLoaded.computeIfAbsent(chunk, c -> now);
            if (now - since >= DORMANT_GRACE_TICKS) {
                stale.add(key);
            }
        }
        chunkSeenLoaded.keySet().retainAll(loadedChunks);
        stale.forEach(this::unregister);
    }

    // ---- persistence ------------------------------------------------------------------------

    /** Whether the topology changed since the last call (so the saved copy needs rewriting). */
    boolean takeTopologyChanged() {
        boolean c = topologyChanged;
        topologyChanged = false;
        return c;
    }

    /** Passive nodes and the switches / transformers between them, for {@link GridTopology}. */
    public GridTopology.Snapshot exportPassive() {
        List<GridTopology.SavedNode> out = new ArrayList<>();
        Map<Long, NodeKey> passiveIds = new HashMap<>();
        for (Map.Entry<NodeKey, Entry> e : nodes.entrySet()) {
            if (passive(e.getValue().node)) {
                out.add(new GridTopology.SavedNode(e.getKey(), e.getValue().node));
                passiveIds.put(e.getValue().id, e.getKey());
            }
        }
        List<GridTopology.SavedBranch> branches = new ArrayList<>();
        for (Map.Entry<Link, Long> e : links.entrySet()) {
            Link link = e.getKey();
            if (link.type() != LinkType.SWITCH && link.type() != LinkType.TRANSFORMER) {
                continue; // adjacency and wires are rebuilt from the blocks and OverheadWires
            }
            NodeKey a = passiveIds.get(link.a());
            NodeKey b = passiveIds.get(link.b());
            if (a == null || b == null) {
                continue;
            }
            long id = e.getValue();
            if (link.type() == LinkType.SWITCH) {
                branches.add(GridTopology.SavedBranch.ofSwitch(a, b, !openSwitches.contains(id),
                        switchPhases.getOrDefault(id, Phase.ALL)));
            } else {
                GridEdit.AddBranch t = transformers.get(id);
                if (t != null) {
                    NodeKey primary = passiveIds.get(t.from());
                    NodeKey secondary = passiveIds.get(t.to());
                    branches.add(GridTopology.SavedBranch.ofTransformer(primary, secondary, t.ratio(), t.ohms(),
                            t.reactance(), t.ratedAmps()));
                }
            }
        }
        return new GridTopology.Snapshot(out, branches, guards.export(), Map.copyOf(destroyLater));
    }

    /**
     * Restores a saved passive topology as dormant nodes. Blocks in chunks that load replace theirs with
     * live ones; anything left over in a loaded chunk is purged after {@link #DORMANT_GRACE_TICKS}.
     */
    public void restore(GridTopology.Snapshot snapshot) {
        long now = level.getGameTime();
        for (GridTopology.SavedNode n : snapshot.nodes()) {
            if (!nodes.containsKey(n.key())) {
                register(n.key(), n.node());
                dormant.put(n.key(), now);
            }
        }
        for (GridTopology.SavedBranch b : snapshot.branches()) {
            if (!dormant.containsKey(b.a()) || !dormant.containsKey(b.b())) {
                continue; // a live block entity already owns one end and adds its own
            }
            if (b.transformer()) {
                addTransformer(b.a(), b.b(), b.ratio(), b.ohms(), b.reactance(), b.ratedAmps());
            } else {
                addSwitch(b.a(), b.b(), b.closed(), b.phases());
            }
        }
        guards.restore(snapshot.guards());
        destroyLater.putAll(snapshot.destroyLater());
        topologyChanged = false;
    }

    /**
     * Finds nodes energised beyond what their insulation is rated for (an LV cable touching an 11 kV
     * line, a transformer wired backwards...). They arc, and after a while flash over (see {@link Burnout}).
     */
    private void checkInsulation() {
        long now = level.getGameTime();
        Set<NodeKey> seen = new HashSet<>();
        for (Map.Entry<NodeKey, Entry> e : nodes.entrySet()) {
            ElectricalNode node = e.getValue().node;
            double volts = Math.abs(orZero(result.nodeVolts(e.getValue().id)));
            if (volts > node.insulation().maxVolts() * OVERSTRESS_MARGIN) {
                seen.add(e.getKey());
                overstressedSince.putIfAbsent(e.getKey(), now);
            }
        }
        overstressedSince.keySet().retainAll(seen);
        if (overstressedSince.isEmpty()) {
            return;
        }
        for (NodeKey key : overstressedSince.keySet()) {
            BlockPos pos = BlockPos.of(key.pos());
            if (level.isLoaded(pos)) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.2);
                if (level.random.nextInt(3) == 0) {
                    level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.8f, 1.8f);
                }
            }
        }
        Burnout.checkFlashover(this, level, overstressedSince);
    }

    /** Whether a node is energised above its insulation class (for readouts and tests). */
    public boolean isOverstressed(NodeKey key) {
        return overstressedSince.containsKey(key);
    }

    /** End of the level tick: hand this tick's changes to the solver. */
    void endTick() {
        if (takeTopologyChanged()) {
            GridTopology.get(level).setDirty();
        }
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
        topologyChanged = true;
        Entry entry = new Entry(nextNodeId++, node);
        nodes.put(key, entry);
        keyById.put(entry.id, key);
        keysAtPos.computeIfAbsent(key.pos(), p -> new ArrayList<>(1)).add(key);

        sim.queueEdit(new GridEdit.AddNode(entry.id, node.nominalVolts()));
        if (node.source() != null && node.source().kind() == SourceKind.GRID_FORMING) {
            formers.add(entry);
        }
        if (bareLive(node)) {
            bareConnectors.add(key);
        }
        if (node.source() != null) {
            sim.queueEdit(new GridEdit.AddSource(entry.id, entry.id, node.source().kind(),
                    node.source().maxWatts(), node.source().setpointVolts()));
            if (node.source().kind() == SourceKind.GRID_FORMING) {
                sim.queueEdit(new GridEdit.SetSourceDynamics(entry.id, node.source().dynamics()));
            }
        }
        if (node.load() != null) {
            entry.phase = phaseFor(key, node);
            sim.queueEdit(new GridEdit.AddLoad(entry.id, entry.id, node.load().priority(), entry.phase,
                    node.load().singleFallback()));
        }

        BlockPos pos = BlockPos.of(key.pos());
        for (Direction dir : Direction.values()) {
            List<NodeKey> neighbours = keysAtPos.get(pos.relative(dir).asLong());
            if (neighbours == null) {
                continue;
            }
            for (NodeKey otherKey : neighbours) {
                Entry other = nodes.get(otherKey);
                if (canLink(node, dir, other.node)) {
                    linkAdjacent(entry, other, pos, pos.relative(dir));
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
        if (suspending && !closed) {
            Entry e = nodes.get(key);
            if (e != null && passive(e.node)) {
                dormant.put(key, level.getGameTime()); // stays in the grid until its chunk is back
                return;
            }
        }
        Entry entry = nodes.remove(key);
        if (closed || entry == null) {
            return;
        }
        dormant.remove(key);
        topologyChanged = true;
        keyById.remove(entry.id);
        overstressedSince.remove(key);
        formers.remove(entry);
        bareConnectors.remove(key);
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
                openSwitches.remove(branch);
                switchPhases.remove(branch);
                hotBranches.remove(branch);
                criticalSince.remove(branch);
                transformers.remove(branch);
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
     * Linking rules for {@code a} and its neighbour {@code b} in direction {@code toB}:
     * both must accept that face; channel nodes (route slots, board ways) only meet the same channel
     * or a junction box tapping it; everything else links freely.
     */
    static boolean canLink(ElectricalNode a, Direction toB, ElectricalNode b) {
        if (!a.connectsThrough(toB) || !b.connectsThrough(toB.getOpposite())) {
            return false;
        }
        if (a.isConductor() != b.isConductor()) {
            // A cable only fits a terminal of its own class or higher: an 11 kV cable won't go into an LV breaker.
            // Conductors of different classes still touch (and an LV one flashes over).
            ElectricalNode conductor = a.isConductor() ? a : b;
            ElectricalNode device = a.isConductor() ? b : a;
            if (conductor.insulation().ordinal() > device.insulation().ordinal()) {
                return false;
            }
        }
        boolean ac = a.isChannel();
        boolean bc = b.isChannel();
        if (a.kind() == ElectricalNode.Kind.ROUTE_SLOT && b.kind() == ElectricalNode.Kind.ROUTE_SLOT
                && toB.getAxis().isVertical()) {
            return false; // stacked routes are separate runs
        }
        if (ac && bc) {
            return a.channel() == b.channel()
                    && !(a.kind() == ElectricalNode.Kind.BOARD_WAY && b.kind() == ElectricalNode.Kind.BOARD_WAY);
        }
        if (ac) {
            return b.kind() == ElectricalNode.Kind.JUNCTION && b.tapSlot() == a.channel();
        }
        if (bc) {
            return a.kind() == ElectricalNode.Kind.JUNCTION && a.tapSlot() == b.channel();
        }
        return true;
    }

    private void linkAdjacent(Entry a, Entry b, BlockPos aPos, BlockPos bPos) {
        double ohmsPerMetre = 0.5 * (ohmsPerMetre(a.node) + ohmsPerMetre(b.node)); // half a block of each
        double ohms = ohmsPerMetre > 0 ? ohmsPerMetre * CIRCUIT.nodalOhmsFactor() : CONTACT_OHMS;
        // Reactance: half a block of each side's cable; device contacts have none to speak of
        double metres = 0.5 * ((a.node.cable() != null ? 1 : 0) + (b.node.cable() != null ? 1 : 0));
        double x = CableSpec.CABLE_REACTANCE_PER_METRE * metres * CIRCUIT.nodalOhmsFactor();
        // A two-core cable carries one phase (and the neutral): the grid picks which, for the whole run.
        // It prefers a phase by position (as single-phase loads do), so the run keeps its phase through a reload.
        boolean aTwin = a.node.cable() != null && a.node.cable().twoCore();
        boolean bTwin = b.node.cable() != null && b.node.cable().twoCore();
        BlockPos at = aTwin && bTwin ? (aPos.asLong() < bPos.asLong() ? aPos : bPos) : aTwin ? aPos : bPos;
        addBranch(a, b, LinkType.ADJACENT, BranchKind.CONDUCTOR, ohms, x,
                minRating(a.node.ratedAmps(), b.node.ratedAmps()), true,
                aTwin || bTwin ? Phase.anyOne(autoPhase(at)) : Phase.ALL);
    }

    private void linkWire(Entry a, Entry b, OverheadWires.Wire wire) {
        CableSpec spec = wire.spec();
        double ohms = spec.ohmsPerMetre() * wire.length() * CIRCUIT.nodalOhmsFactor();
        double x = CableSpec.OVERHEAD_REACTANCE_PER_METRE * wire.length() * CIRCUIT.nodalOhmsFactor();
        addBranch(a, b, LinkType.WIRE, BranchKind.CONDUCTOR, ohms, x, spec.ratedAmps(), true);
    }

    /**
     * The phase a load goes on: MV and HV equipment is always three-phase (balanced); an LV load keeps the phase
     * its block asks for, else phases rotate L1, L2, L3 from block to block along a row.
     */
    private static Phase phaseFor(NodeKey key, ElectricalNode node) {
        if (node.nominalVolts() > 1000 || node.load() == null) {
            return Phase.THREE;
        }
        if (node.load().phase() != null) {
            return node.load().phase();
        }
        return autoPhase(BlockPos.of(key.pos()));
    }

    /** Where a single-phase load goes when its block hasn't chosen. */
    public static Phase autoPhase(BlockPos pos) {
        return Phase.SINGLE[Math.floorMod(pos.getX() + pos.getY() + pos.getZ(), 3)];
    }

    /** @return the branch id (existing one if already linked) */
    private long addBranch(Entry a, Entry b, LinkType type, BranchKind kind, double ohms, double reactance,
                           double rated, boolean closed) {
        return addBranch(a, b, type, kind, ohms, reactance, rated, closed, Phase.ALL);
    }

    private long addBranch(Entry a, Entry b, LinkType type, BranchKind kind, double ohms, double reactance,
                           double rated, boolean closed, int phases) {
        Link link = Link.of(a.id, b.id, type);
        Long existing = links.get(link);
        if (existing != null) {
            return existing;
        }
        long branchId = nextBranchId++;
        links.put(link, branchId);
        linkById.put(branchId, link);
        a.links.add(link);
        b.links.add(link);
        sim.queueEdit(new GridEdit.AddBranch(branchId, a.id, b.id, kind, CIRCUIT, ohms, 1.0, rated, closed,
                reactance, phases));
        return branchId;
    }

    // ---- switchable devices -----------------------------------------------------------------

    /**
     * Joins two registered nodes (normally at the same block) with a switch: a breaker, fuse, isolator
     * or board way. Re-registering either node removes it, so devices add it again after joining.
     *
     * @return the branch id, or -1 if either node is missing
     */
    public long addSwitch(NodeKey a, NodeKey b, boolean closed) {
        return addSwitch(a, b, closed, Phase.ALL);
    }

    /**
     * {@link #addSwitch(NodeKey, NodeKey, boolean)} for a switch carrying only the phases in {@code phases} (a
     * {@link Phase#mask()}): a single-pole breaker. Called again with another mask, it changes the switch's.
     */
    public long addSwitch(NodeKey a, NodeKey b, boolean closed, int phases) {
        Entry ea = nodes.get(a);
        Entry eb = nodes.get(b);
        if (closed() || ea == null || eb == null) {
            return -1;
        }
        phases &= Phase.ALL;
        if (phases == 0) {
            phases = Phase.ALL;
        }
        boolean existed = links.containsKey(Link.of(ea.id, eb.id, LinkType.SWITCH));
        long id = addBranch(ea, eb, LinkType.SWITCH, BranchKind.SWITCH, CONTACT_OHMS, 0, 0, closed, phases);
        int had = switchPhases.getOrDefault(id, Phase.ALL);
        if (existed && had != phases) { // re-send it with the new phases (an AddBranch with the same id replaces it)
            sim.queueEdit(new GridEdit.AddBranch(id, ea.id, eb.id, BranchKind.SWITCH, CIRCUIT, CONTACT_OHMS, 1.0, 0,
                    closed, 0, phases));
        }
        if (phases == Phase.ALL) {
            switchPhases.remove(id);
        } else {
            switchPhases.put(id, phases);
        }
        sim.queueEdit(new GridEdit.SetBranchClosed(id, closed));
        topologyChanged = true;
        if (closed) {
            openSwitches.remove(id);
        } else {
            openSwitches.add(id);
        }
        return id;
    }

    /**
     * Joins a transformer's two winding nodes. Re-registering either node removes it.
     *
     * @param ratio      primary volts / secondary volts at the current tap
     * @param ohms       series resistance referred to the secondary
     * @param reactance  leakage reactance referred to the secondary
     * @param ratedAmps  secondary current rating
     * @return the branch id, or -1 if either node is missing
     */
    public long addTransformer(NodeKey primary, NodeKey secondary, double ratio, double ohms, double reactance,
                               double ratedAmps) {
        Entry ep = nodes.get(primary);
        Entry es = nodes.get(secondary);
        if (closed() || ep == null || es == null) {
            return -1;
        }
        Link link = Link.of(ep.id, es.id, LinkType.TRANSFORMER);
        Long existing = links.get(link);
        long id = existing != null ? existing : nextBranchId++;
        if (existing == null) {
            links.put(link, id);
            linkById.put(id, link);
            ep.links.add(link);
            es.links.add(link);
        }
        GridEdit.AddBranch edit = new GridEdit.AddBranch(id, ep.id, es.id, BranchKind.TRANSFORMER, CIRCUIT,
                ohms, ratio, ratedAmps, true, reactance);
        transformers.put(id, edit);
        sim.queueEdit(edit);
        topologyChanged = true;
        return id;
    }

    /** Changes a transformer's ratio (a tap change). */
    public void setTransformerRatio(long branchId, double ratio) {
        GridEdit.AddBranch old = transformers.get(branchId);
        if (closed() || old == null || old.ratio() == ratio) {
            return;
        }
        GridEdit.AddBranch edit = new GridEdit.AddBranch(old.id(), old.from(), old.to(), old.kind(), old.circuit(),
                old.ohms(), ratio, old.ratedAmps(), old.closed(), old.reactance());
        transformers.put(branchId, edit);
        sim.queueEdit(edit);
        topologyChanged = true;
    }

    /** Thermal stage of a branch at the last solve. */
    public ThermalStage branchStage(long branchId) {
        ThermalStage s = branchId < 0 ? null : result.branchStage(branchId);
        return s == null ? ThermalStage.NORMAL : s;
    }

    public void setSwitch(long branchId, boolean closed) {
        if (!closed() && linkById.containsKey(branchId)) {
            sim.queueEdit(new GridEdit.SetBranchClosed(branchId, closed));
            topologyChanged = true;
            if (closed) {
                openSwitches.remove(branchId);
            } else {
                openSwitches.add(branchId);
            }
        }
    }

    /** Current through a branch at the last solve (A, magnitude), 0 if unknown. */
    public double branchAmps(long branchId) {
        return branchId < 0 ? 0 : Math.abs(orZero(result.branchAmps(branchId)));
    }

    /**
     * Signed current through a branch at the last solve: positive from its first node to its second
     * (for a transformer, primary to secondary).
     */
    public double branchFlow(long branchId) {
        return branchId < 0 ? 0 : orZero(result.branchAmps(branchId));
    }

    /** Voltage at a node at the last solve, 0 if dead or unknown. */
    public double nodeVolts(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null ? 0 : orZero(result.nodeVolts(entry.id));
    }

    /**
     * The voltage a load sees as a fraction of its nominal (its own phase's, where phases are modelled): 0 if it is
     * dead or not solved yet.
     */
    public double loadVoltsPerUnit(NodeKey key) {
        Entry entry = nodes.get(key);
        if (entry == null || entry.node.nominalVolts() <= 0) {
            return 0;
        }
        SimResult r = result;
        IslandSummary island = r.islandOfNode(entry.id);
        if (island == null || !island.energised()) {
            return 0;
        }
        Phase phase = effectivePhase(entry);
        boolean phases = r.threePhase() && entry.node.nominalVolts() <= 1000;
        double volts = phases && phase != null && phase != Phase.THREE
                ? orZero(r.nodePhaseVolts(entry.id, phase.ordinal())) : orZero(r.nodeVolts(entry.id));
        return volts / entry.node.nominalVolts();
    }

    /** Whether the last solve included this node (so "not energised" really means dead, not "too new"). */
    public boolean isSolved(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry != null && result.islandOfNode(entry.id) != null;
    }

    public boolean isEnergised(NodeKey key) {
        Entry entry = nodes.get(key);
        IslandSummary island = entry == null ? null : result.islandOfNode(entry.id);
        return island != null && island.energised();
    }

    private boolean closed() {
        return closed;
    }

    // ---- burn-out ---------------------------------------------------------------------------

    /** What a burning branch would destroy: the weaker conductor end, or the overhead wire. */
    record BurnTarget(BlockPos pos, int slot, @Nullable OverheadWires.Wire wire) {}

    /** Null if the branch has no conductor that can burn (e.g. two devices touching). */
    @Nullable BurnTarget burnTarget(long branchId) {
        Link link = linkById.get(branchId);
        if (link == null || link.type() == LinkType.SWITCH) {
            return null;
        }
        NodeKey ka = keyById.get(link.a());
        NodeKey kb = keyById.get(link.b());
        if (ka == null || kb == null) {
            return null;
        }
        if (link.type() == LinkType.TRANSFORMER) {
            return new BurnTarget(BlockPos.of(ka.pos()), BLOCK_SLOT, null); // the whole transformer
        }
        if (link.type() == LinkType.WIRE) {
            return new BurnTarget(BlockPos.of(ka.pos()), ka.slot(), OverheadWires.get(level).at(BlockPos.of(ka.pos()))
                    .stream().filter(w -> w.other(BlockPos.of(ka.pos())).equals(BlockPos.of(kb.pos())))
                    .findFirst().orElse(null));
        }
        ElectricalNode na = nodes.get(ka).node;
        ElectricalNode nb = nodes.get(kb).node;
        boolean ca = na.cable() != null;
        boolean cb = nb.cable() != null;
        if (!ca && !cb) {
            return null;
        }
        NodeKey weaker = !cb || (ca && na.ratedAmps() <= nb.ratedAmps()) ? ka : kb;
        return new BurnTarget(BlockPos.of(weaker.pos()), weaker.slot(), null);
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
        Link link = Link.of(a.id, b.id, LinkType.WIRE);
        Long branch = links.remove(link);
        if (branch != null) {
            linkById.remove(branch);
            hotBranches.remove(branch);
            criticalSince.remove(branch);
            a.links.remove(link);
            b.links.remove(link);
            sim.queueEdit(new GridEdit.RemoveBranch(branch));
        }
    }

    // ---- per-tick values --------------------------------------------------------------------

    /** Sets how many watts the load at {@code pos} wants. Only sends real changes to the solver. */
    public void setDemand(BlockPos pos, double watts) {
        setDemand(NodeKey.block(pos), watts);
    }

    /** Demand at the load's own power factor (see {@link ElectricalNode.Load#powerFactor}). */
    public void setDemand(NodeKey key, double watts) {
        Entry entry = nodes.get(key);
        if (entry != null && entry.node.load() != null) {
            setDemand(key, watts, entry.node.load().powerFactor());
        }
    }

    /** Demand at a given lagging power factor (e.g. after a correction upgrade). */
    public void setDemand(BlockPos pos, double watts, double powerFactor) {
        setDemand(NodeKey.block(pos), watts, powerFactor);
    }

    public void setDemand(NodeKey key, double watts, double powerFactor) {
        setDemandVars(key, watts, ElectricalNode.Load.varsAt(watts, powerFactor));
    }

    /**
     * Sets real and reactive demand directly: positive vars lag (motors), negative lead (a capacitor bank
     * supplies vars). Reactive power is dropped when the power factor model is turned off.
     */
    public void setDemandVars(NodeKey key, double watts, double vars) {
        Entry entry = nodes.get(key);
        if (closed || entry == null) {
            return;
        }
        if (!KiloVoltConfig.POWER_FACTOR.get()) {
            vars = 0;
        }
        // also true for the initial NaN
        if (!(Math.abs(entry.sentDemand - watts) <= 1e-3) || !(Math.abs(entry.sentVars - vars) <= 1e-3)) {
            entry.sentDemand = watts;
            entry.sentVars = vars;
            sim.setLoadDemand(entry.id, watts, vars);
        }
    }

    /**
     * The phase the load at {@code key} is on, or null if there is none: the one it asked for, unless the last
     * solve found that phase doesn't reach it (a single-pole breaker on another phase) and put it on one that does.
     */
    public @Nullable Phase loadPhase(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null ? null : effectivePhase(entry);
    }

    /**
     * False if the last solve found no phase the load at {@code key} can use reaches it (a three-phase machine on
     * a single-pole circuit); true if it can, or isn't known.
     */
    public boolean loadServable(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null || entry.phase == null || result.loadRequestedPhase(entry.id) != entry.phase
                || result.loadServable(entry.id);
    }

    /** The phase the load at {@code key} asked for (its block's choice, or by position), or null if none. */
    public @Nullable Phase requestedLoadPhase(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null ? null : entry.phase;
    }

    private @Nullable Phase effectivePhase(Entry entry) {
        if (entry.phase == null || result.loadRequestedPhase(entry.id) != entry.phase) {
            return entry.phase; // not solved since it (re)registered
        }
        Phase now = result.loadPhase(entry.id);
        return now == null ? entry.phase : now;
    }

    /** Whether the three phases are modelled in this level. */
    public boolean threePhase() {
        return threePhase;
    }

    /** Watts the load at {@code pos} is currently receiving (0 if none / not solved yet). */
    public double servedWatts(BlockPos pos) {
        return servedWatts(NodeKey.block(pos));
    }

    public double servedWatts(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null || entry.node.load() == null ? 0 : orZero(result.loadServedWatts(entry.id));
    }

    /** Reactive power (vars, + lagging) the load at {@code key} is currently taking: negative for a capacitor. */
    public double servedVars(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null || entry.node.load() == null ? 0 : orZero(result.loadServedVars(entry.id));
    }

    /** Sets how many watts the source at {@code key} can give (battery charge, fuel...). Real changes only. */
    public void setAvailable(NodeKey key, double watts) {
        Entry entry = nodes.get(key);
        if (closed || entry == null || entry.node.source() == null) {
            return;
        }
        if (!(Math.abs(entry.sentAvailable - watts) <= 1e-3)) {
            entry.sentAvailable = watts;
            sim.setSourceAvailable(entry.id, watts);
        }
    }

    /**
     * Sets how many watts the grid-forming source at {@code key} can take in from surplus generation
     * (a forming battery inverter charging from solar or wind). Real changes only.
     */
    public void setSink(NodeKey key, double watts) {
        Entry entry = nodes.get(key);
        if (closed || entry == null || entry.node.source() == null) {
            return;
        }
        if (!(Math.abs(entry.sentSink - watts) <= 1e-3)) {
            entry.sentSink = watts;
            sim.setSourceSink(entry.id, watts);
        }
    }

    /** Watts the source at {@code key} delivered at the last solve (0 if none; negative if it absorbed). */
    public double sourceWatts(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null || entry.node.source() == null ? 0 : orZero(result.sourceOutputWatts(entry.id));
    }

    /**
     * Whether the island {@code key} is on has a grid-forming source other than {@code key} itself, i.e. a
     * real supply. With {@code excludeStorage}, battery-backed formers (inverters, UPS) don't count, so
     * a backup inverter can tell "the grid is up" from "I am the grid".
     */
    public boolean hasGridSupply(NodeKey key, boolean excludeStorage) {
        Entry self = nodes.get(key);
        IslandSummary island = self == null ? null : result.islandOfNode(self.id);
        if (island == null || !island.energised()) {
            return false;
        }
        for (Entry f : formers) {
            if (f == self || (excludeStorage && f.node.source().storage())) {
                continue;
            }
            IslandSummary other = result.islandOfNode(f.id);
            if (other != null && other.id() == island.id()) {
                return true;
            }
        }
        return false;
    }

    // ---- frequency ----------------------------------------------------------------------------

    /**
     * Whether the source at {@code key} was tripped by frequency protection since the last call. The owner
     * should take it offline (available 0) until reset.
     */
    public boolean takeTrip(NodeKey key) {
        return trips.remove(key);
    }

    /** Trips the source at {@code key} as if its frequency protection had operated (tests, commands). */
    public void reportTrip(NodeKey key) {
        trips.add(key);
    }

    /** The island {@code key} is on, or null if it is not registered or not solved yet. */
    public @Nullable IslandSummary island(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null ? null : result.islandOfNode(entry.id);
    }

    /** Per island id: game tick of the last automatic reactive-power switch on it. */
    private final Map<Integer, Long> reactiveSwitches = new HashMap<>();

    /**
     * Asks to switch reactive compensation (an automatic capacitor bank) on {@code key}'s island. Granted only if
     * the latest solution already includes the island's previous switch, so two controllers never act on the same
     * picture of the grid (which would make them overcorrect, then both back off, forever).
     *
     * @return whether the caller may switch now
     */
    public boolean claimReactiveSwitch(NodeKey key) {
        IslandSummary island = island(key);
        if (island == null) {
            return false;
        }
        Long last = reactiveSwitches.get(island.id());
        if (last != null && result.tick() < last) {
            return false; // the solver hasn't seen the last switch yet
        }
        reactiveSwitches.put(island.id(), level.getGameTime());
        return true;
    }

    /** System frequency at {@code key}, 0 if dead. */
    public double frequency(NodeKey key) {
        IslandSummary island = island(key);
        return island == null || !island.energised() ? 0 : island.frequencyHz();
    }

    /** What is registered at {@code key}, or null. */
    /**
     * Current rating (A, after grouping derating) of the smallest conductor the device terminal {@code key}
     * feeds directly: cables, route slots and overhead wires, looking through connectors and junction boxes but
     * not through other devices. 0 if it feeds no conductor. A breaker rated above this won't protect it.
     */
    public double fedConductorAmps(NodeKey key) {
        Entry start = nodes.get(key);
        if (start == null) {
            return 0;
        }
        double min = Double.MAX_VALUE;
        java.util.ArrayDeque<Entry> queue = new java.util.ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(start);
        seen.add(start.id);
        int budget = 64;
        while (!queue.isEmpty() && budget-- > 0) {
            Entry e = queue.poll();
            for (Link link : e.links) {
                if (link.type() != LinkType.ADJACENT && link.type() != LinkType.WIRE) {
                    continue;
                }
                long otherId = link.other(e.id);
                if (!seen.add(otherId)) {
                    continue;
                }
                NodeKey otherKey = keyById.get(otherId);
                Entry other = otherKey == null ? null : nodes.get(otherKey);
                if (other == null) {
                    continue;
                }
                if (link.type() == LinkType.WIRE) {
                    NodeKey here = keyById.get(e.id);
                    if (here != null) {
                        for (OverheadWires.Wire w : OverheadWires.get(level).at(BlockPos.of(here.pos()))) {
                            if (w.other(BlockPos.of(here.pos())).asLong() == otherKey.pos()) {
                                min = Math.min(min, w.spec().ratedAmps());
                            }
                        }
                    }
                }
                if (other.node.cable() != null) {
                    min = Math.min(min, other.node.ratedAmps());
                } else if (other.node.kind() == ElectricalNode.Kind.CONNECTOR
                        || other.node.kind() == ElectricalNode.Kind.JUNCTION) {
                    queue.add(other);
                }
            }
        }
        return min == Double.MAX_VALUE ? 0 : min;
    }

    public @Nullable ElectricalNode node(NodeKey key) {
        Entry entry = nodes.get(key);
        return entry == null ? null : entry.node;
    }

    /** Every registered node (a snapshot, safe to modify the grid while iterating it). */
    private static boolean bareLive(ElectricalNode node) {
        return node.kind() == ElectricalNode.Kind.CONNECTOR && node.nominalVolts() > VoltageClass.LV.maxVolts();
    }

    /** The MV / HV insulators in the grid (their conductors are bare). */
    public Set<NodeKey> bareConnectors() {
        return Collections.unmodifiableSet(bareConnectors);
    }

    public List<Map.Entry<NodeKey, ElectricalNode>> allNodes() {
        List<Map.Entry<NodeKey, ElectricalNode>> out = new ArrayList<>(nodes.size());
        nodes.forEach((k, e) -> out.add(Map.entry(k, e.node)));
        return out;
    }

    /**
     * Nodes reachable from {@code start} through the grid's links, breadth first, at most {@code limit}.
     *
     * @param throughOpen        also cross open switches (a lightning surge flashes over open contacts)
     * @param throughTransformers also cross transformers (an earth fault does not: the winding isolates it)
     * @param stop               nodes not to expand from (they are still returned)
     */
    public List<NodeKey> reach(NodeKey start, int limit, boolean throughOpen, boolean throughTransformers,
                               java.util.function.Predicate<NodeKey> stop) {
        Entry first = nodes.get(start);
        List<NodeKey> out = new ArrayList<>();
        if (first == null) {
            return out;
        }
        Set<Long> seen = new HashSet<>();
        java.util.ArrayDeque<Entry> queue = new java.util.ArrayDeque<>();
        queue.add(first);
        seen.add(first.id);
        while (!queue.isEmpty() && out.size() < limit) {
            Entry e = queue.poll();
            NodeKey key = keyById.get(e.id);
            out.add(key);
            if (stop.test(key)) {
                continue;
            }
            for (Link link : e.links) {
                Long branch = links.get(link);
                if (branch == null
                        || (link.type() == LinkType.SWITCH && !throughOpen && openSwitches.contains(branch))
                        || (link.type() == LinkType.TRANSFORMER && !throughTransformers)) {
                    continue;
                }
                long other = link.other(e.id);
                NodeKey otherKey = keyById.get(other);
                Entry next = otherKey == null ? null : nodes.get(otherKey);
                if (next != null && seen.add(other)) {
                    queue.add(next);
                }
            }
        }
        return out;
    }

    /** Every node registered at a block position (empty if none). */
    public List<NodeKey> keysAt(BlockPos pos) {
        List<NodeKey> keys = keysAtPos.get(pos.asLong());
        return keys == null ? List.of() : List.copyOf(keys);
    }

    /** Whether two nodes are on the same island right now. */
    public boolean sameIsland(NodeKey a, NodeKey b) {
        IslandSummary ia = island(a);
        IslandSummary ib = island(b);
        return ia != null && ib != null && ia.id() == ib.id();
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
        long busiest = -1;
        ThermalStage worst = ThermalStage.NORMAL;
        for (Link link : entry.links) {
            Long branch = links.get(link);
            if (branch == null) {
                continue;
            }
            double a = Math.max(Math.abs(orZero(r.branchAmps(branch))), orZero(r.branchNeutralAmps(branch)));
            if (a >= amps) {
                amps = a;
                busiest = branch;
            }
            ThermalStage s = r.branchStage(branch);
            if (s != null && s.ordinal() > worst.ordinal()) {
                worst = s;
            }
        }
        amps = busiest < 0 ? 0 : Math.abs(orZero(r.branchAmps(busiest)));
        IslandSummary island = r.islandOfNode(id);
        boolean on = island != null && island.energised();
        ElectricalNode node = entry.node;
        boolean phases = r.threePhase() && node.nominalVolts() <= 1000;
        double[] phaseAmps = new double[0];
        double neutral = 0;
        if (phases && busiest >= 0) {
            phaseAmps = new double[] {orZero(r.branchPhaseAmps(busiest, 0)), orZero(r.branchPhaseAmps(busiest, 1)),
                    orZero(r.branchPhaseAmps(busiest, 2))};
            neutral = orZero(r.branchNeutralAmps(busiest));
        }
        Phase phase = effectivePhase(entry);
        double volts = phases && phase != null && phase != Phase.THREE
                ? orZero(r.nodePhaseVolts(id, phase.ordinal())) : orZero(r.nodeVolts(id));
        double vars = node.load() != null ? orZero(r.loadServedVars(id))
                : node.source() != null ? orZero(r.sourceOutputVars(id)) : 0;
        return new Reading(kind, on, volts, node.nominalVolts(),
                amps, node.ratedAmps(), worst,
                node.load() != null ? orZero(r.loadDemandWatts(id)) : 0,
                node.load() != null ? orZero(r.loadServedWatts(id)) : 0,
                node.source() != null ? orZero(r.sourceOutputWatts(id)) : 0,
                0,
                island == null ? 0 : island.nodeCount(),
                island == null ? 0 : island.demandWatts(),
                island == null ? 0 : island.generationWatts(),
                island == null ? 0 : island.lossesWatts(),
                on ? island.frequencyHz() : 0,
                vars, phase == null ? -1 : phases || phase == Phase.THREE ? phase.ordinal() : -1, phaseAmps, neutral,
                island == null ? 0 : island.generationVars(), island != null && island.reactiveLimited());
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
