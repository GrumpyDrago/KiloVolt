package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Mutable grid topology plus current demand/availability values. Owned by exactly one thread
 * (the solver thread). TreeMaps keep iteration order by id, so compilation is deterministic.
 */
final class GridModel {
    record Node(long id, double nominalVolts) {}

    record Branch(long id, long from, long to, BranchKind kind, CircuitType circuit,
                  double ohms, double ratio, double ratedAmps, boolean closed, double reactance, int phases) {}

    record Load(long id, long node, int priority, Phase phase, boolean singleFallback) {}

    record Source(long id, long node, SourceKind kind, double maxWatts, double setpointVolts) {}

    final TreeMap<Long, Node> nodes = new TreeMap<>();
    final TreeMap<Long, Branch> branches = new TreeMap<>();
    final TreeMap<Long, Load> loads = new TreeMap<>();
    final TreeMap<Long, Source> sources = new TreeMap<>();

    /**
     * Per node id: the ids of the branches, loads and sources attached to it, so removing a node touches only
     * those (not the whole grid).
     */
    private final Map<Long, Attached> attached = new HashMap<>();

    private static final class Attached {
        final java.util.Set<Long> branches = new java.util.HashSet<>(4);
        final java.util.Set<Long> loads = new java.util.HashSet<>(2);
        final java.util.Set<Long> sources = new java.util.HashSet<>(2);
    }

    private Attached at(long node) {
        return attached.computeIfAbsent(node, n -> new Attached());
    }

    private final Map<Long, Double> loadDemand = new HashMap<>();
    private final Map<Long, Double> loadVars = new HashMap<>();
    private final Map<Long, Double> sourceAvailable = new HashMap<>();
    private final Map<Long, Double> sourceSink = new HashMap<>();
    private final Map<Long, SourceDynamics> sourceDynamics = new HashMap<>();
    private double totalDemand;
    private boolean topologyDirty = true;
    private int rejectedEdits;

    boolean apply(GridEdit edit) {
        if (edit instanceof GridEdit.SetSourceDynamics e) {
            if (!sources.containsKey(e.id()) || e.dynamics() == null) {
                rejectedEdits++;
                return false;
            }
            sourceDynamics.put(e.id(), e.dynamics().sanitized());
            return true;
        }
        boolean ok = switch (edit) {
            case GridEdit.AddNode e -> addNode(e);
            case GridEdit.RemoveNode e -> removeNode(e.id());
            case GridEdit.AddBranch e -> addBranch(e);
            case GridEdit.RemoveBranch e -> removeBranch(e.id());
            case GridEdit.SetBranchClosed e -> setClosed(e);
            case GridEdit.AddLoad e -> addLoad(e);
            case GridEdit.RemoveLoad e -> removeLoad(e.id());
            case GridEdit.AddSource e -> addSource(e);
            case GridEdit.RemoveSource e -> removeSource(e.id());
            case GridEdit.SetSourceDynamics e -> throw new AssertionError(); // handled above
        };
        if (ok) {
            topologyDirty = true;
        } else {
            rejectedEdits++;
        }
        return ok;
    }

    private boolean addNode(GridEdit.AddNode e) {
        if (!(e.nominalVolts() > 0) || !Double.isFinite(e.nominalVolts())) {
            return false;
        }
        nodes.put(e.id(), new Node(e.id(), e.nominalVolts()));
        return true;
    }

    private boolean removeNode(long id) {
        if (nodes.remove(id) == null) {
            return false;
        }
        Attached a = attached.remove(id);
        if (a != null) {
            List.copyOf(a.branches).forEach(this::removeBranch);
            List.copyOf(a.loads).forEach(this::removeLoad);
            List.copyOf(a.sources).forEach(this::removeSource);
        }
        return true;
    }

    private boolean removeBranch(long id) {
        Branch b = branches.remove(id);
        if (b == null) {
            return false;
        }
        detach(b.from(), id, 0);
        detach(b.to(), id, 0);
        return true;
    }

    /** Forgets that {@code id} (0: a branch, 1: a load, 2: a source) is attached to {@code node}. */
    private void detach(long node, long id, int what) {
        Attached a = attached.get(node);
        if (a != null) {
            (what == 0 ? a.branches : what == 1 ? a.loads : a.sources).remove(id);
        }
    }

    private boolean addBranch(GridEdit.AddBranch e) {
        if (!nodes.containsKey(e.from()) || !nodes.containsKey(e.to()) || e.from() == e.to()
                || !(e.ohms() >= 0) || !(e.ratio() > 0) || !(e.ratedAmps() >= 0)
                || !Double.isFinite(e.ohms()) || !Double.isFinite(e.ratio())
                || !(e.reactance() >= 0) || !Double.isFinite(e.reactance()) || ((e.phases() & Phase.ALL) == 0 && !Phase.isAnyOne(e.phases()))) {
            return false;
        }
        Branch old = branches.put(e.id(), new Branch(e.id(), e.from(), e.to(), e.kind(), e.circuit(),
                e.ohms(), e.ratio(), e.ratedAmps(), e.closed(), e.reactance(),
                Phase.isAnyOne(e.phases()) ? e.phases() & 0x3f : e.phases() & Phase.ALL));
        if (old != null) { // replaced: it may have moved
            detach(old.from(), e.id(), 0);
            detach(old.to(), e.id(), 0);
        }
        at(e.from()).branches.add(e.id());
        at(e.to()).branches.add(e.id());
        return true;
    }

    private boolean setClosed(GridEdit.SetBranchClosed e) {
        Branch b = branches.get(e.id());
        if (b == null) {
            return false;
        }
        branches.put(b.id(), new Branch(b.id(), b.from(), b.to(), b.kind(), b.circuit(),
                b.ohms(), b.ratio(), b.ratedAmps(), e.closed(), b.reactance(), b.phases()));
        return true;
    }

    private boolean addLoad(GridEdit.AddLoad e) {
        if (!nodes.containsKey(e.node())) {
            return false;
        }
        Load old = loads.put(e.id(), new Load(e.id(), e.node(), e.priority(), e.phase() == null ? Phase.L1 : e.phase(),
                e.singleFallback()));
        if (old != null) {
            detach(old.node(), e.id(), 1);
        }
        at(e.node()).loads.add(e.id());
        loadDemand.putIfAbsent(e.id(), 0.0);
        return true;
    }

    private boolean removeLoad(long id) {
        Load load = loads.remove(id);
        if (load == null) {
            return false;
        }
        detach(load.node(), id, 1);
        loadVars.remove(id);
        Double old = loadDemand.remove(id);
        if (old != null) {
            totalDemand -= old;
        }
        return true;
    }

    private boolean addSource(GridEdit.AddSource e) {
        if (!nodes.containsKey(e.node()) || !(e.maxWatts() >= 0) || !(e.setpointVolts() > 0)
                || !Double.isFinite(e.maxWatts()) || !Double.isFinite(e.setpointVolts())) {
            return false;
        }
        Source previous = sources.put(e.id(), new Source(e.id(), e.node(), e.kind(), e.maxWatts(), e.setpointVolts()));
        if (previous != null) {
            detach(previous.node(), e.id(), 2);
        }
        at(e.node()).sources.add(e.id());
        if (previous == null) {
            sourceAvailable.put(e.id(), e.maxWatts());
        } else {
            sourceAvailable.computeIfPresent(e.id(), (k, v) -> Math.min(v, e.maxWatts()));
        }
        return true;
    }

    private boolean removeSource(long id) {
        sourceAvailable.remove(id);
        sourceSink.remove(id);
        sourceDynamics.remove(id);
        Source s = sources.remove(id);
        if (s != null) {
            detach(s.node(), id, 2);
        }
        return s != null;
    }

    /** @return absolute change in watts (0 if the load is unknown) */
    double setLoadDemand(long id, double watts) {
        if (!loads.containsKey(id)) {
            return 0;
        }
        double w = sanitize(watts, Double.MAX_VALUE);
        double old = loadDemand.getOrDefault(id, 0.0);
        loadDemand.put(id, w);
        totalDemand += w - old;
        return Math.abs(w - old);
    }

    /**
     * Sets a load's reactive demand (var; positive lagging, as a motor; negative leading, as a capacitor).
     *
     * @return absolute change in var (0 if the load is unknown)
     */
    double setLoadVars(long id, double vars) {
        if (!loads.containsKey(id)) {
            return 0;
        }
        double q = Double.isFinite(vars) ? vars : 0;
        Double old = loadVars.put(id, q);
        return Math.abs(q - (old == null ? 0 : old));
    }

    double loadVars(long id) {
        return loadVars.getOrDefault(id, 0.0);
    }

    /** @return absolute change in watts (0 if the source is unknown) */
    double setSourceAvailable(long id, double watts) {
        Source s = sources.get(id);
        if (s == null) {
            return 0;
        }
        double w = sanitize(watts, s.maxWatts());
        double old = sourceAvailable.getOrDefault(id, 0.0);
        sourceAvailable.put(id, w);
        return Math.abs(w - old);
    }

    /** @return absolute change in watts (0 if the source is unknown) */
    double setSourceSink(long id, double watts) {
        if (!sources.containsKey(id)) {
            return 0;
        }
        double w = sanitize(watts, Double.MAX_VALUE);
        Double old = sourceSink.put(id, w);
        return Math.abs(w - (old == null ? 0 : old));
    }

    SourceDynamics sourceDynamics(long id) {
        return sourceDynamics.getOrDefault(id, SourceDynamics.DEFAULT);
    }

    double sourceSink(long id) {
        return sourceSink.getOrDefault(id, 0.0);
    }

    private static double sanitize(double watts, double max) {
        if (!(watts > 0)) {
            return 0; // also catches NaN
        }
        return Math.min(watts, max);
    }

    double loadDemand(long id) {
        return loadDemand.getOrDefault(id, 0.0);
    }

    double sourceAvailable(long id) {
        return sourceAvailable.getOrDefault(id, 0.0);
    }

    double totalDemand() {
        return Math.max(0, totalDemand);
    }

    boolean isTopologyDirty() {
        return topologyDirty;
    }

    void clearTopologyDirty() {
        topologyDirty = false;
    }

    void markTopologyDirty() {
        topologyDirty = true;
    }

    int rejectedEdits() {
        return rejectedEdits;
    }
}
