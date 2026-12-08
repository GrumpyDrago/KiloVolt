package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.EnergyUnits;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Single-threaded electrical simulation: applies edits, decides whether a solve is due, runs
 * dispatch + power flow + thermal model, and produces an immutable {@link SimResult}.
 *
 * <p>Not thread-safe: use from one thread only. {@link GridSimulator} runs it on a background thread.
 *
 * <h2>Per island</h2>
 * <ol>
 *   <li><b>Dispatch</b>: grid-following sources (solar, wind) run first. Surplus goes into the slack
 *       source if it can absorb power (a battery inverter, see {@link SimInputs.Builder#sourceSink}),
 *       otherwise it is curtailed.
 *       Grid-forming sources cover the rest in proportion to their available capacity. If supply is
 *       short, loads are shed by priority (highest served first).</li>
 *   <li><b>Power flow</b> (AC, complex voltages): the slack source holds its node voltage; loads are
 *       constant-power injections {@code I = conj(S / V)} with S = P + jQ, other sources inject real power at
 *       their node's voltage angle. Branches are series impedances R + jX. Fixed-point iteration over a
 *       pre-factorised admittance matrix; below {@link SimSettings#lowVoltageFraction()} of nominal, loads turn
 *       into constant impedances. With {@link SimSettings#threePhase()} each phase is its own network (see
 *       {@link CompiledGrid}): single-phase loads draw on theirs, three-phase loads and every source a third on
 *       each. On LV the phase conductors and the neutral are solved in turn: a load sees its phase less the
 *       neutral's voltage, and the neutral carries what the phases don't cancel back to its earths (transformer
 *       star points, LV generators), so unbalance shifts it and its loss is counted.</li>
 *   <li>The slack source absorbs the remaining mismatch (losses, and all the reactive power). Dispatch is
 *       repeated with the measured losses until they agree. If the grid-forming sources can't supply the
 *       reactive power (each can give up to {@code √(S² − P²)} with S = {@link #RATED_KVA_PER_KW} × its rating),
 *       their voltage regulators hit the limit and the island's voltage sags. The reactive power is reported
 *       shared among them in proportion to that headroom.</li>
 *   <li><b>Frequency</b> (on top of the quasi-static solution): every grid-forming source is a machine with
 *       inertia H, a droop governor (R) and a prime-mover lag (Tg), see {@link SourceDynamics}. The swing
 *       equation integrates the gap between their mechanical power and the electrical demand on them
 *       (including load the solver had to shed for lack of supply, so an overloaded island sags until loads
 *       come off); a slow secondary control (AGC) brings the frequency back to {@link #NOMINAL_HZ}.
 *       Machines with frequency protection report {@link SimEvent.SourceTripped} outside
 *       {@link #TRIP_LOW_HZ}..{@link #TRIP_HIGH_HZ}. While the frequency is off nominal the engine solves
 *       every tick.</li>
 * </ol>
 */
public final class GridEngine {
    private static final int MAX_DISPATCH_PASSES = 4;
    private static final int FAST_PATH_ITERATIONS = 15;
    /** Most passes of phases-then-neutral per power flow in three-phase mode. */
    private static final int MAX_NEUTRAL_PASSES = 30;

    public static final double NOMINAL_HZ = 50.0;
    public static final double TRIP_LOW_HZ = 47.5;
    public static final double TRIP_HIGH_HZ = 52.5;
    /** Seconds outside the band before frequency protection trips. */
    public static final double TRIP_DELAY_SECONDS = 1.0;
    /** Secondary control (AGC) time constant. */
    public static final double AGC_SECONDS = 20.0;
    /** Load damping: demand changes by this many % per % of frequency change. */
    public static final double LOAD_DAMPING = 1.0;
    /** Longest interval integrated per solve (a stalled server should not swing the frequency wildly). */
    private static final double MAX_DYNAMICS_SECONDS = 5.0;
    /** Below this deviation (Hz) the frequency counts as settled and solves go back to the normal interval. */
    private static final double SETTLED_HZ = 0.01;
    /** Within this (Hz), with the machines' governors and AGC at rest too, an unchanged island isn't solved again. */
    private static final double QUIET_HZ = 1e-4;
    /** Grid-forming sources are rated for 0.8 power factor: kVA = 1.25 × kW. */
    public static final double RATED_KVA_PER_KW = 1.25;
    /** Voltage sag per unit of reactive shortfall (as a fraction of the sources' kVA), and its limits. */
    private static final double SAG_PER_SHORTFALL = 0.5;
    private static final double MAX_SAG = 0.2;
    private static final double MAX_RISE = 0.1;

    /** Phase angle of L1, L2, L3 (for the neutral current), radians. */
    private static final double[] PHASE_COS = {1, Math.cos(-2 * Math.PI / 3), Math.cos(-4 * Math.PI / 3)};
    private static final double[] PHASE_SIN = {0, Math.sin(-2 * Math.PI / 3), Math.sin(-4 * Math.PI / 3)};

    // Per grid-forming source (by id): speed, mechanical power, AGC setpoint, trip timer.
    private static final int F = 0;
    private static final int PM = 1;
    private static final int P0 = 2;
    private static final int TRIP = 3;
    private final java.util.Map<Long, double[]> machines = new java.util.HashMap<>();
    private boolean dynamicsActive;
    /**
     * Each energised island's losses at its last solve, by slack source id: the first dispatch pass starts from them,
     * and usually needs no second.
     */
    private final java.util.Map<Long, Double> lastLosses = new java.util.HashMap<>();
    private final List<SimEvent> events = new ArrayList<>();

    private final SimSettings settings;
    private final GridModel model = new GridModel();

    private CompiledGrid grid;
    /** Complex node voltage per phase (each phase in its own reference frame). */
    private double[][] vr = new double[3][0];
    private double[][] vi = new double[3][0];
    /** LV neutral voltage per node (three-phase mode), in L1's frame; 0 where earthed or not solved. */
    private double[] vnr = new double[0];
    private double[] vni = new double[0];
    /** Per branch, last solve: neutral current (L1's frame), and whether it came from a neutral solve. */
    private double[] inr = new double[0];
    private double[] ini = new double[0];
    private boolean[] neutralSolved = new boolean[0];
    private double[] heat = new double[0];
    private ThermalStage[] stages = new ThermalStage[0];

    // Per solve, per phase: complex branch current (to side).
    private double[][] ir = new double[3][0];
    private double[][] ii = new double[3][0];

    private SimResult last = SimResult.EMPTY;
    private boolean everSolved;
    private long lastSolveTick;
    private double pendingChange;
    private int solveCount;
    private int lastSolvedIslands;

    public GridEngine(SimSettings settings) {
        this.settings = settings;
    }

    /** Applies the inputs and, if a solve is due, solves. Returns the latest result either way. */
    public SimResult step(SimInputs in) {
        for (GridEdit edit : in.edits()) {
            if (model.apply(edit) && edit instanceof GridEdit.SetSourceDynamics e) {
                markSource(e.id());
            }
        }
        for (int i = 0; i < in.loadUpdateCount(); i++) {
            double change = model.setLoadDemand(in.loadId(i), in.loadWatts(i))
                    + model.setLoadVars(in.loadId(i), in.loadVars(i));
            if (change > 0) {
                pendingChange += change;
                markLoad(in.loadId(i));
            }
        }
        for (int i = 0; i < in.sourceUpdateCount(); i++) {
            double change = model.setSourceAvailable(in.sourceId(i), in.sourceWatts(i));
            if (change > 0) {
                pendingChange += change;
                markSource(in.sourceId(i));
            }
        }
        for (int i = 0; i < in.sinkUpdateCount(); i++) {
            double change = model.setSourceSink(in.sinkId(i), in.sinkWatts(i));
            if (change > 0) {
                pendingChange += change;
                markSource(in.sinkId(i));
            }
        }

        boolean due = !everSolved
                || model.isTopologyDirty()
                || in.tick() - lastSolveTick >= (dynamicsActive ? 1 : settings.solveIntervalTicks())
                || pendingChange > settings.changeThreshold() * (model.totalDemand() + 1.0);
        if (!due) {
            return last;
        }

        try {
            if (grid == null || model.isTopologyDirty()) {
                recompile();
            }
            double dtSeconds = everSolved
                    ? Math.max(0, in.tick() - lastSolveTick) / (double) EnergyUnits.TICKS_PER_SECOND
                    : 0.0;
            last = solve(in.tick(), dtSeconds);
        } catch (RuntimeException e) {
            model.markTopologyDirty(); // rebuild from scratch next time
            throw e;
        }
        everSolved = true;
        lastSolveTick = in.tick();
        pendingChange = 0;
        solveCount++;
        return last;
    }

    public SimResult lastResult() {
        return last;
    }

    /** Number of edits rejected as invalid since creation. */
    public int rejectedEdits() {
        return model.rejectedEdits();
    }

    /** Islands whose factorisation the last recompile reused (for diagnostics and tests). */
    int lastReusedIslands() {
        return grid == null ? 0 : grid.reusedIslands;
    }

    /** Islands the last solve ran a power flow for (diagnostics and tests). */
    int lastSolvedIslands() {
        return lastSolvedIslands;
    }

    /** Number of solves performed (for diagnostics and tests). */
    public int solveCount() {
        return solveCount;
    }

    // ---------------------------------------------------------------------------------------

    /** The island of a load whose demand changed must be solved again (a stale grid is recompiled anyway). */
    private void markLoad(long id) {
        int l = grid == null ? -1 : grid.loadIndex.get(id);
        if (l >= 0) {
            islandDirty[grid.nodeIsland[grid.loadNode[l]]] = true;
        }
    }

    private void markSource(long id) {
        int s = grid == null ? -1 : grid.sourceIndex.get(id);
        if (s >= 0) {
            islandDirty[grid.nodeIsland[grid.sourceNode[s]]] = true;
        }
    }

    private int phases() {
        return settings.threePhase() ? 3 : 1;
    }

    private void recompile() {
        CompiledGrid old = grid;
        CompiledGrid fresh = CompiledGrid.compile(model, settings, old);
        int nN = fresh.nodeIds.length;
        int nB = fresh.branchIds.length;
        int nL = fresh.loadIds.length;
        int nS = fresh.sourceIds.length;
        int[] oldNode = match(fresh.nodeIds, old == null ? null : old.nodeIds);
        int[] oldBranch = match(fresh.branchIds, old == null ? null : old.branchIds);

        double[][] newRe = new double[3][nN];
        double[][] newIm = new double[3][nN];
        double[] newNr = new double[nN];
        double[] newNi = new double[nN];
        for (int i = 0; i < nN; i++) {
            int o = oldNode[i];
            if (o >= 0) { // warm start where possible
                for (int p = 0; p < 3; p++) {
                    newRe[p][i] = vr[p][o];
                    newIm[p][i] = vi[p][o];
                }
                newNr[i] = vnr[o];
                newNi[i] = vni[o];
            }
        }
        double[] newHeat = new double[nB];
        ThermalStage[] newStages = new ThermalStage[nB];
        for (int i = 0; i < nB; i++) {
            int o = oldBranch[i];
            newHeat[i] = o >= 0 ? heat[o] : 0.0;
            newStages[i] = o >= 0 ? stages[o] : ThermalStage.NORMAL;
        }
        double[][] newIr = new double[3][nB];
        double[][] newIi = new double[3][nB];
        double[] newInr = new double[nB];
        double[] newIni = new double[nB];
        boolean[] newNeutralSolved = new boolean[nB];
        Out o = new Out(nN, nL, nS, nB);
        boolean[] dirty = new boolean[fresh.islands.length];
        boolean[] moving = new boolean[fresh.islands.length];
        IslandSummary[] sums = new IslandSummary[fresh.islands.length];
        Arrays.fill(dirty, true);

        // An island the same in every respect keeps its solution, and whether it still needs solving or stepping.
        int[] oldLoad = null;
        int[] oldSource = null;
        for (CompiledGrid.Island is : fresh.islands) {
            if (is.previous < 0) {
                continue;
            }
            if (oldLoad == null) {
                oldLoad = match(fresh.loadIds, old.loadIds);
                oldSource = match(fresh.sourceIds, old.sourceIds);
            }
            int k = is.previous;
            dirty[is.id] = islandDirty[k];
            moving[is.id] = islandMoving[k];
            IslandSummary was = summaries[k];
            sums[is.id] = was == null ? null : new IslandSummary(is.id, was.energised(), was.nodeCount(),
                    was.demandWatts(), was.servedWatts(), was.generationWatts(), was.lossesWatts(), was.shortage(),
                    was.converged(), was.frequencyHz(), was.capacityWatts(), was.demandVars(), was.generationVars(),
                    was.reactiveLimited());
            dirty[is.id] |= was == null;
            for (int n : is.nodes) {
                int f = oldNode[n];
                o.volts[n] = out.volts[f];
                for (int p = 0; p < 3; p++) {
                    o.phaseVolts[p][n] = out.phaseVolts[p][f];
                }
            }
            for (int b : is.branches) {
                int f = oldBranch[b];
                for (int p = 0; p < 3; p++) {
                    newIr[p][b] = ir[p][f];
                    newIi[p][b] = ii[p][f];
                    o.phaseAmps[p][b] = out.phaseAmps[p][f];
                }
                newInr[b] = inr[f];
                newIni[b] = ini[f];
                newNeutralSolved[b] = neutralSolved[f];
                o.branchLoss[b] = out.branchLoss[f];
                o.branchAmps[b] = out.branchAmps[f];
                o.neutralAmps[b] = out.neutralAmps[f];
                o.branchWatts[b] = out.branchWatts[f];
                o.branchVars[b] = out.branchVars[f];
                o.thermalAmps[b] = out.thermalAmps[f];
            }
            for (int l : is.loads) {
                int f = oldLoad[l];
                o.demand[l] = out.demand[f];
                o.vars[l] = out.vars[f];
                o.wanted[l] = out.wanted[f];
                o.wantedVars[l] = out.wantedVars[f];
                o.loadTarget[l] = out.loadTarget[f];
                o.loadTargetQ[l] = out.loadTargetQ[f];
                o.loadServed[l] = out.loadServed[f];
                o.loadServedQ[l] = out.loadServedQ[f];
            }
            for (int s : is.sources) {
                int f = oldSource[s];
                o.avail[s] = out.avail[f];
                o.sink[s] = out.sink[f];
                o.sourceTarget[s] = out.sourceTarget[f];
                o.sourceOut[s] = out.sourceOut[f];
                o.sourceQ[s] = out.sourceQ[f];
            }
        }
        machines.keySet().removeIf(id -> fresh.sourceIndex.get(id) < 0); // removed sources
        lastLosses.keySet().removeIf(id -> fresh.sourceIndex.get(id) < 0);
        grid = fresh;
        vr = newRe;
        vi = newIm;
        vnr = newNr;
        vni = newNi;
        heat = newHeat;
        stages = newStages;
        ir = newIr;
        ii = newIi;
        inr = newInr;
        ini = newIni;
        neutralSolved = newNeutralSolved;
        out = o;
        islandDirty = dirty;
        islandMoving = moving;
        summaries = sums;
        model.clearTopologyDirty();
    }

    /**
     * For each id in {@code fresh}, its index in {@code old} or -1. Both are in ascending order (the model keeps them
     * sorted), so one merge walk pairs them, with no hashing.
     */
    private static int[] match(long[] fresh, long[] old) {
        int[] at = new int[fresh.length];
        Arrays.fill(at, -1);
        if (old == null) {
            return at;
        }
        for (int i = 0, o = 0; i < fresh.length && o < old.length; i++) {
            while (o < old.length && old[o] < fresh[i]) {
                o++;
            }
            if (o < old.length && old[o] == fresh[i]) {
                at[i] = o;
            }
        }
        return at;
    }

    /**
     * What the solves produce, beyond the voltages and branch currents kept in the engine: kept per compile, each
     * island's part rewritten when it is solved, and copied into every {@link SimResult}.
     */
    private static final class Out {
        // Inputs, per load / source, as of the island's last solve.
        final double[] demand;
        final double[] vars;
        /** Demand less what no usable phase reaches (such a load is reported as demanding, and unserved). */
        final double[] wanted;
        final double[] wantedVars;
        final double[] avail;
        final double[] sink;
        // Dispatch and power flow.
        final double[] loadTarget;
        final double[] loadTargetQ;
        final double[] sourceTarget;
        final double[] loadServed;
        final double[] loadServedQ;
        final double[] sourceOut;
        final double[] sourceQ;
        final double[] branchLoss;
        // Readouts.
        final double[] volts;
        final double[][] phaseVolts;
        final double[] branchAmps;
        final double[][] phaseAmps;
        final double[] neutralAmps;
        final double[] branchWatts;
        final double[] branchVars;
        final double[] thermalAmps;

        Out(int nN, int nL, int nS, int nB) {
            demand = new double[nL];
            vars = new double[nL];
            wanted = new double[nL];
            wantedVars = new double[nL];
            avail = new double[nS];
            sink = new double[nS];
            loadTarget = new double[nL];
            loadTargetQ = new double[nL];
            sourceTarget = new double[nS];
            loadServed = new double[nL];
            loadServedQ = new double[nL];
            sourceOut = new double[nS];
            sourceQ = new double[nS];
            branchLoss = new double[nB];
            volts = new double[nN];
            phaseVolts = new double[3][nN];
            branchAmps = new double[nB];
            phaseAmps = new double[3][nB];
            neutralAmps = new double[nB];
            branchWatts = new double[nB];
            branchVars = new double[nB];
            thermalAmps = new double[nB];
        }
    }

    private Out out;
    /**
     * Islands to solve at the next solve: an input changed, or the last solve didn't converge. Any other island
     * would solve to what it already has, so it keeps that.
     */
    private boolean[] islandDirty = new boolean[0];
    /**
     * Islands whose frequency is still moving: their machines are stepped on at each solve. That needs no power
     * flow (loads draw constant power whatever the frequency), only the swing equation.
     */
    private boolean[] islandMoving = new boolean[0];
    private IslandSummary[] summaries = new IslandSummary[0];
    /** Set by {@link #frequency}: the island's frequency, governors and AGC are at rest. */
    private boolean islandQuiet;

    private SimResult solve(long tick, double dtSeconds) {
        CompiledGrid g = grid;
        Out o = out;
        events.clear();
        dynamicsActive = false;
        lastSolvedIslands = 0;
        for (int k = 0; k < g.islands.length; k++) {
            CompiledGrid.Island is = g.islands[k];
            if (islandDirty[k]) {
                lastSolvedIslands++;
                readInputs(is);
                clearIsland(is);
                summaries[k] = solveIsland(is, o.wanted, o.wantedVars, o.avail, o.sink, o, dtSeconds);
                readouts(is);
                islandDirty[k] = !summaries[k].converged();
                islandMoving[k] = !islandQuiet;
            } else if (islandMoving[k]) {
                double hz = frequency(is, o.wanted, o.avail, o.sink, o.loadTarget, o.sourceOut, dtSeconds);
                summaries[k] = summaries[k].withFrequency(hz);
                islandMoving[k] = !islandQuiet;
            }
        }
        updateThermal(o.thermalAmps, dtSeconds);

        double[][] phaseVolts = {o.phaseVolts[0].clone(), o.phaseVolts[1].clone(), o.phaseVolts[2].clone()};
        double[][] phaseAmps = {o.phaseAmps[0].clone(), o.phaseAmps[1].clone(), o.phaseAmps[2].clone()};
        return new SimResult(tick, g, o.volts.clone(), phaseVolts, o.branchAmps.clone(), phaseAmps,
                o.neutralAmps.clone(), o.branchWatts.clone(), o.branchVars.clone(), o.branchLoss.clone(), heat.clone(),
                stages.clone(), o.demand.clone(), o.vars.clone(), o.loadServed.clone(), o.loadServedQ.clone(),
                o.sourceOut.clone(), o.sourceQ.clone(), Arrays.asList(summaries), List.copyOf(events));
    }

    /** Reads the island's demand and availability from the model. */
    private void readInputs(CompiledGrid.Island is) {
        CompiledGrid g = grid;
        Out o = out;
        for (int l : is.loads) {
            o.demand[l] = model.loadDemand(g.loadIds[l]);
            o.vars[l] = model.loadVars(g.loadIds[l]);
            // A load no usable phase reaches asks for nothing.
            o.wanted[l] = g.loadServable[l] ? o.demand[l] : 0;
            o.wantedVars[l] = g.loadServable[l] ? o.vars[l] : 0;
        }
        for (int s : is.sources) {
            // A source puts its whole output on the phases that reach it (a small inverter on a single-phase
            // circuit is a single-phase inverter); one no phase reaches puts out nothing.
            o.avail[s] = g.sourceReach[s] > 0 ? model.sourceAvailable(g.sourceIds[s]) : 0;
            o.sink[s] = model.sourceSink(g.sourceIds[s]);
        }
    }

    /** Zeroes what the island's last solve left, as a fresh solve expects. */
    private void clearIsland(CompiledGrid.Island is) {
        Out o = out;
        for (int l : is.loads) {
            o.loadTarget[l] = 0;
            o.loadTargetQ[l] = 0;
            o.loadServed[l] = 0;
            o.loadServedQ[l] = 0;
        }
        for (int s : is.sources) {
            o.sourceTarget[s] = 0;
            o.sourceOut[s] = 0;
            o.sourceQ[s] = 0;
        }
        for (int b : is.branches) {
            for (int p = 0; p < 3; p++) {
                ir[p][b] = 0;
                ii[p][b] = 0;
            }
            inr[b] = 0;
            ini[b] = 0;
            neutralSolved[b] = false;
            o.branchLoss[b] = 0;
        }
    }

    /** The island's node voltages (each phase's magnitude, and their mean) and branch readouts. */
    private void readouts(CompiledGrid.Island is) {
        CompiledGrid g = grid;
        Out o = out;
        int ph = phases();
        for (int n : is.nodes) {
            double sum = 0;
            for (int p = 0; p < ph; p++) {
                loadVolts(n, p); // phase to neutral
                o.phaseVolts[p][n] = g.nodeReached[p][n] ? mag(lx, ly) : 0;
                sum += o.phaseVolts[p][n];
            }
            o.volts[n] = sum / ph;
            if (ph == 1) {
                o.phaseVolts[1][n] = o.phaseVolts[0][n];
                o.phaseVolts[2][n] = o.phaseVolts[0][n];
            }
        }
        // Branches: per-phase current on the old equivalent basis, neutral, power, signed current.
        for (int b : is.branches) {
            int to = g.branchTo[b];
            double k = g.branchScale[b] * g.branchLineFactor[b];
            double max = 0;
            double nr = 0;
            double ni = 0;
            double watts = 0;
            double vars = 0;
            for (int p = 0; p < ph; p++) {
                double cr = ir[p][b];
                double ci = ii[p][b];
                double a = mag(cr, ci) * k;
                o.phaseAmps[p][b] = a;
                max = Math.max(max, a);
                // S = V · conj(I), delivered at the to side
                watts += vr[p][to] * cr + vi[p][to] * ci;
                vars += vi[p][to] * cr - vr[p][to] * ci;
                nr += cr * PHASE_COS[p] - ci * PHASE_SIN[p];
                ni += cr * PHASE_SIN[p] + ci * PHASE_COS[p];
            }
            double neutral = 0;
            if (ph == 1) {
                o.phaseAmps[1][b] = o.phaseAmps[0][b];
                o.phaseAmps[2][b] = o.phaseAmps[0][b];
            } else if (g.branchBalanced[b]) {
                max = (o.phaseAmps[0][b] + o.phaseAmps[1][b] + o.phaseAmps[2][b]) / 3;
            } else if (g.branchNeutral[b]) {
                // The neutral network's own current where it was solved (it splits round meshes as the phases
                // do); else what the phases leave over.
                neutral = (neutralSolved[b] ? mag(inr[b], ini[b]) : mag(nr, ni)) * g.branchLineFactor[b];
            } else if (g.branchScale[b] == 1) {
                neutral = mag(nr, ni) * g.branchLineFactor[b];
            }
            boolean forward = watts > 1e-9 || (watts >= -1e-9 && ir[0][b] >= 0);
            o.branchWatts[b] = watts;
            o.branchVars[b] = vars;
            o.neutralAmps[b] = neutral;
            o.branchAmps[b] = forward ? max : -max;
            o.thermalAmps[b] = Math.max(max, neutral);
        }
    }

    private IslandSummary solveIsland(CompiledGrid.Island is, double[] demand, double[] vars, double[] avail,
                                      double[] sink, Out out, double dtSeconds) {
        CompiledGrid g = grid;
        double totalDemand = 0;
        double totalVars = 0;
        for (int l : is.loads) {
            totalDemand += demand[l];
            totalVars += vars[l];
        }

        double formingAvailable = 0;
        double capacity = 0;
        for (int s : is.sources) {
            capacity += avail[s];
            if (g.sourceForming[s]) {
                formingAvailable += avail[s];
            }
        }
        // No grid-forming source, or all of them out of fuel / empty: nothing holds the voltage up.
        if (!is.energised() || formingAvailable <= 0) {
            for (int p = 0; p < 3; p++) {
                for (int n : is.nodes) {
                    vr[p][n] = 0.0;
                    vi[p][n] = 0.0;
                }
            }
            for (int n : is.nodes) {
                vnr[n] = 0.0;
                vni[n] = 0.0;
            }
            for (int s : is.sources) {
                machines.remove(g.sourceIds[s]); // spun down: a restart is a fresh start
                lastLosses.remove(g.sourceIds[s]);
            }
            islandQuiet = true;
            return new IslandSummary(is.id, false, is.nodes.length, totalDemand, 0, 0, 0, totalDemand > 0, true,
                    0, capacity, totalVars, 0, false);
        }

        for (int p = 0; p < phases(); p++) {
            for (int n : is.nodes) {
                if (!g.nodeReached[p][n]) { // this phase isn't connected here
                    vr[p][n] = 0;
                    vi[p][n] = 0;
                } else if (!(mag(vr[p][n], vi[p][n]) > 0.1 * g.nodeNominal[n])) {
                    vr[p][n] = g.nodeNominal[n]; // cold start
                    vi[p][n] = 0;
                }
            }
        }
        double setpoint = g.sourceSetpoint[is.slackSource];
        double vSlack = setpoint;

        long slackId = g.sourceIds[is.slackSource];
        double lossEstimate = lastLosses.getOrDefault(slackId, 0.0);
        double losses = 0;
        boolean shortage = false;
        boolean converged = false;
        for (int pass = 0; pass < MAX_DISPATCH_PASSES; pass++) {
            shortage = dispatch(is, demand, avail, sink, lossEstimate, out.loadTarget, out.sourceTarget);
            shareReactive(is, demand, vars, out);
            converged = powerFlow(is, vSlack, out);
            losses = branchFlows(is, out.branchLoss);
            if (Math.abs(losses - lossEstimate) <= Math.max(1.0, 0.005 * totalDemand)) {
                break;
            }
            lossEstimate = losses;
        }
        lastLosses.put(slackId, losses);

        double[] slack = slackPower(is, vSlack, out);
        // Reactive limit: past it the regulators can't hold the voltage, which sags (or, leading, rises).
        double kvaCapacity = 0;
        double qCapacity = 0;
        for (int s : is.sources) {
            if (g.sourceForming[s] && avail[s] > 0) {
                double kva = RATED_KVA_PER_KW * g.sourceMax[s];
                double pOut = s == is.slackSource ? slack[0] : out.sourceTarget[s];
                kvaCapacity += kva;
                qCapacity += Math.sqrt(Math.max(0, kva * kva - pOut * pOut));
            }
        }
        boolean reactiveLimited = false;
        double shortfall = Math.abs(slack[1]) - qCapacity;
        if (shortfall > 1e-6 * Math.max(1, kvaCapacity) && kvaCapacity > 0) {
            reactiveLimited = true;
            double change = SAG_PER_SHORTFALL * shortfall / kvaCapacity;
            vSlack = setpoint * (slack[1] > 0 ? 1 - Math.min(MAX_SAG, change) : 1 + Math.min(MAX_RISE, change));
            converged = powerFlow(is, vSlack, out);
            losses = branchFlows(is, out.branchLoss);
            slack = slackPower(is, vSlack, out);
        }

        // Final powers.
        double served = 0;
        for (int l : is.loads) {
            served += out.loadServed[l];
        }
        double generation = slack[0];
        for (int s : is.sources) {
            if (s != is.slackSource) {
                generation += out.sourceOut[s];
            }
        }
        out.sourceOut[is.slackSource] = slack[0];
        shareVars(is, avail, slack, out);

        double hz = frequency(is, demand, avail, sink, out.loadTarget, out.sourceOut, dtSeconds);
        return new IslandSummary(is.id, true, is.nodes.length, totalDemand, served, generation, losses,
                shortage, converged, hz, capacity, totalVars, slack[1], reactiveLimited);
    }

    /**
     * Shares the island's reactive power ({@code slack[1]}, which the power flow puts all on the slack) among the
     * running grid-forming sources, as their voltage regulators would: in proportion to the vars each has room
     * for at its real output, or to their kVA if none has room left. Only the reported split changes; the island
     * total, and the voltage it sags to when that runs out, were settled by the power flow.
     */
    private void shareVars(CompiledGrid.Island is, double[] avail, double[] slack, Out out) {
        CompiledGrid g = grid;
        double roomSum = 0;
        double kvaSum = 0;
        for (int s : is.sources) {
            if (g.sourceForming[s] && avail[s] > 0) {
                double kva = RATED_KVA_PER_KW * g.sourceMax[s];
                double p = out.sourceOut[s];
                roomSum += Math.sqrt(Math.max(0, kva * kva - p * p));
                kvaSum += kva;
            }
        }
        if (kvaSum <= 0) {
            out.sourceQ[is.slackSource] = slack[1]; // only the slack is up (out of fuel, still holding voltage)
            return;
        }
        for (int s : is.sources) {
            if (g.sourceForming[s] && avail[s] > 0) {
                double kva = RATED_KVA_PER_KW * g.sourceMax[s];
                double p = out.sourceOut[s];
                double share = roomSum > 0 ? Math.sqrt(Math.max(0, kva * kva - p * p)) / roomSum : kva / kvaSum;
                out.sourceQ[s] = slack[1] * share;
            }
        }
    }

    /** A shed load gives up its reactive demand in the same proportion as its real demand. */
    private static void shareReactive(CompiledGrid.Island is, double[] demand, double[] vars, Out out) {
        for (int l : is.loads) {
            double f = demand[l] > 0 ? out.loadTarget[l] / demand[l] : 1;
            out.loadTargetQ[l] = vars[l] * f;
        }
    }

    /** Share of a load's power on phase {@code p} (its effective phase: see {@link CompiledGrid#loadPhase}). */
    private double loadShare(int l, int p) {
        if (!grid.loadServable[l]) {
            return 0;
        }
        if (!settings.threePhase()) {
            return p == 0 ? 1 : 0;
        }
        Phase phase = grid.loadPhase[l];
        return phase == Phase.THREE ? 1.0 / 3 : (phase.ordinal() == p ? 1 : 0);
    }

    /** Share of a source's power on each phase that reaches it. */
    private double sourceShare(int s) {
        return settings.threePhase() ? 1.0 / Math.max(1, Math.round(3 * grid.sourceReach[s])) : 1;
    }

    /**
     * Solves every phase of the island (one, if they all solve alike), then works out what each load and
     * non-slack source actually got. @return true if every phase converged
     */
    private boolean powerFlow(CompiledGrid.Island is, double vSlack, Out out) {
        CompiledGrid g = grid;
        boolean alike = !settings.threePhase() || is.balanced;
        int solved = alike ? 1 : 3;
        boolean neutral = neutralActive(is);
        for (int n : is.nodes) {
            if (!neutral || g.neutralOf[n] < 0) { // earthed, or no solved neutral here
                vnr[n] = 0;
                vni[n] = 0;
            }
        }
        // Phases with the neutral's voltage held, then the neutral from the phases' load currents, until the
        // neutral settles (one pass if there is no neutral to solve).
        boolean converged = true;
        for (int pass = 0; pass < (neutral ? MAX_NEUTRAL_PASSES : 1); pass++) {
            converged = true;
            for (int p = 0; p < solved; p++) {
                for (int n : is.nodes) {
                    if (n == is.slackNode) {
                        vr[p][n] = vSlack;
                        vi[p][n] = 0;
                    }
                }
                converged &= iterate(is, p, vSlack, out);
            }
            if (!neutral || solveNeutral(is, out) < settings.tolerance()) {
                break;
            }
            if (pass == MAX_NEUTRAL_PASSES - 1) {
                converged = false;
            }
        }
        if (alike && settings.threePhase()) {
            for (int p = 1; p < 3; p++) {
                for (int n : is.nodes) {
                    vr[p][n] = vr[0][n];
                    vi[p][n] = vi[0][n];
                }
            }
        }
        int ph = phases();
        for (int l : is.loads) {
            int n = g.loadNode[l];
            double pSum = 0;
            double qSum = 0;
            for (int p = 0; p < ph; p++) {
                double share = loadShare(l, p);
                if (share > 0) {
                    loadVolts(n, p);
                    double v2 = lx * lx + ly * ly;
                    double scale = v2 / Math.max(v2, lowVolts(n) * lowVolts(n));
                    pSum += out.loadTarget[l] * share * scale;
                    qSum += out.loadTargetQ[l] * share * scale;
                }
            }
            out.loadServed[l] = pSum;
            out.loadServedQ[l] = qSum;
        }
        for (int s : is.sources) {
            if (s == is.slackSource) {
                continue;
            }
            int n = g.sourceNode[s];
            double pSum = 0;
            for (int p = 0; p < ph; p++) {
                double v = mag(vr[p][n], vi[p][n]);
                if (g.nodeReached[p][n]) {
                    pSum += out.sourceTarget[s] * sourceShare(s) * (v / Math.max(v, lowVolts(n)));
                }
            }
            out.sourceOut[s] = pSum;
            out.sourceQ[s] = 0;
        }
        return converged;
    }

    /**
     * What the slack source supplies, summed over the phases: {P, Q}. That is what flows out of its node into the
     * branches, plus anything at its own node (loads there, less other sources there).
     */
    private double[] slackPower(CompiledGrid.Island is, double vSlack, Out out) {
        CompiledGrid g = grid;
        int ph = phases();
        double pSum = 0;
        double qSum = 0;
        for (int p = 0; p < ph; p++) {
            double lr = 0;
            double li = 0;
            for (int b : is.branches) {
                if (g.branchFrom[b] == is.slackNode) {
                    lr += ir[p][b] / g.branchRatio[b];
                    li += ii[p][b] / g.branchRatio[b];
                } else if (g.branchTo[b] == is.slackNode) {
                    lr -= ir[p][b];
                    li -= ii[p][b];
                }
            }
            // S = V · conj(I) with V = vSlack (real)
            pSum += vSlack * lr;
            qSum += -vSlack * li;
        }
        for (int l : is.loads) {
            if (g.loadNode[l] == is.slackNode) {
                pSum += out.loadServed[l];
                qSum += out.loadServedQ[l];
            }
        }
        for (int s : is.sources) {
            if (s != is.slackSource && g.sourceNode[s] == is.slackNode) {
                pSum -= out.sourceOut[s];
            }
        }
        return new double[] {pSum, qSum};
    }

    /**
     * Advances the island's frequency over {@code dt} seconds. The electrical demand on the forming machines
     * is what they were dispatched plus any load shed for lack of supply. Battery charging (negative
     * priority) is flexible: chargers back off instantly, so it only takes what the machines have spare.
     *
     * @return the island frequency in Hz
     */
    private double frequency(CompiledGrid.Island is, double[] demand, double[] avail, double[] sink,
                             double[] loadTarget, double[] sourceOut, double dt) {
        CompiledGrid g = grid;
        double pe = 0;
        double load = 0;
        double charging = 0;
        for (int l : is.loads) {
            if (g.loadPriority[l] >= 0) {
                load += loadTarget[l];
                pe += Math.max(0, demand[l] - loadTarget[l]);
            } else {
                charging += loadTarget[l];
            }
        }
        pe -= charging; // added back below as whatever the machines can spare
        int nF = 0;
        double availSum = 0;
        for (int s : is.sources) {
            if (g.sourceForming[s]) {
                nF++;
                pe += sourceOut[s];
                availSum += avail[s];
            }
        }
        int[] forming = new int[nF];
        SourceDynamics[] dyn = new SourceDynamics[nF];
        double[][] state = new double[nF][];
        double knownInertia = 0;
        double weightedHz = 0;
        double inertia = 0; // Σ H·S, watt-seconds
        double omegaMax = 0;
        int k = 0;
        for (int s : is.sources) {
            if (!g.sourceForming[s]) {
                continue;
            }
            forming[k] = s;
            dyn[k] = model.sourceDynamics(g.sourceIds[s]);
            double hs = dyn[k].inertiaSeconds() * Math.max(1, g.sourceMax[s]);
            inertia += hs;
            omegaMax = Math.max(omegaMax,
                    Math.sqrt(1 / (2 * dyn[k].droop() * dyn[k].inertiaSeconds() * dyn[k].governorSeconds())));
            state[k] = machines.get(g.sourceIds[s]);
            if (state[k] != null) {
                knownInertia += hs;
                weightedHz += hs * state[k][F];
            }
            k++;
        }
        boolean fresh = knownInertia <= 0;
        double f = fresh ? NOMINAL_HZ : weightedHz / knownInertia;
        for (k = 0; k < nF; k++) {
            if (state[k] == null) {
                // A new island starts balanced; a machine joining a running one starts unloaded and is picked up
                // by the AGC.
                double share = fresh && availSum > 0 ? (pe + charging) * avail[forming[k]] / availSum : 0;
                state[k] = new double[] {f, share, share, 0};
                machines.put(g.sourceIds[forming[k]], state[k]);
            }
        }

        double h = Math.min(0.02, 0.3 / Math.max(omegaMax, 1e-3));
        double span = Math.min(dt, MAX_DYNAMICS_SECONDS);
        int steps = (int) Math.ceil(span / h);
        if (steps > 0) {
            h = span / steps;
        }
        double agc = h / AGC_SECONDS;
        for (int step = 0; step < steps; step++) {
            double mech = 0;
            for (k = 0; k < nF; k++) {
                int s = forming[k];
                double lo = -sink[s];
                double hi = avail[s];
                double share = availSum > 0 ? (pe + charging) * avail[s] / availSum : 0;
                double[] st = state[k];
                st[P0] += (clamp(share, lo, hi) - st[P0]) * agc;
                double gain = Math.max(1, g.sourceMax[s]) / (dyn[k].droop() * NOMINAL_HZ); // W per Hz
                double target = clamp(st[P0] + gain * (NOMINAL_HZ - f), lo, hi);
                st[PM] += (target - st[PM]) * (1 - Math.exp(-h / dyn[k].governorSeconds()));
                mech += st[PM];
            }
            double electrical = pe + Math.min(charging, Math.max(0, mech - pe))
                    + LOAD_DAMPING * load * (f - NOMINAL_HZ) / NOMINAL_HZ;
            f += (mech - electrical) * NOMINAL_HZ / (2 * inertia) * h;
            f = clamp(f, 0.5 * NOMINAL_HZ, 1.5 * NOMINAL_HZ);

            boolean outside = f < TRIP_LOW_HZ || f > TRIP_HIGH_HZ;
            for (k = 0; k < nF; k++) {
                double[] st = state[k];
                if (!dyn[k].frequencyTrip()) {
                    continue;
                }
                if (!outside) {
                    st[TRIP] = 0;
                } else if (st[TRIP] >= 0) {
                    st[TRIP] += h;
                    if (st[TRIP] >= TRIP_DELAY_SECONDS) {
                        st[TRIP] = -1; // latched until the frequency is back in band
                        events.add(new SimEvent.SourceTripped(g.sourceIds[forming[k]], f));
                    }
                }
            }
        }
        double slack = 0;
        double agcLeft = 0; // how far the AGC setpoints still have to go
        for (k = 0; k < nF; k++) {
            int s = forming[k];
            state[k][F] = f;
            slack = Math.max(slack, Math.abs(state[k][PM] - state[k][P0]));
            double share = availSum > 0 ? (pe + charging) * avail[s] / availSum : 0;
            agcLeft = Math.max(agcLeft, Math.abs(clamp(share, -sink[s], avail[s]) - state[k][P0]));
        }
        double scale = Math.max(1, Math.abs(pe));
        if (Math.abs(f - NOMINAL_HZ) > SETTLED_HZ || slack > 1e-3 * scale) {
            dynamicsActive = true;
        }
        // At rest (far inside the settled band): integrating on would change nothing worth a solve.
        islandQuiet = Math.abs(f - NOMINAL_HZ) <= QUIET_HZ && slack <= 1e-4 * scale && agcLeft <= 1e-4 * scale;
        return f;
    }

    /** |x + jy|. Not {@link Math#hypot}: that guards against overflow nothing here can reach, at several times the cost. */
    private static double mag(double x, double y) {
        return Math.sqrt(x * x + y * y);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Fills load and source targets. @return true if loads had to be shed. */
    private boolean dispatch(CompiledGrid.Island is, double[] demand, double[] avail, double[] sink,
                             double lossEstimate, double[] loadTarget, double[] sourceTarget) {
        CompiledGrid g = grid;
        double totalDemand = 0;
        for (int l : is.loads) {
            totalDemand += demand[l];
            loadTarget[l] = demand[l];
        }
        double following = 0;
        double forming = 0;
        for (int s : is.sources) {
            if (g.sourceForming[s]) {
                forming += avail[s];
            } else {
                following += avail[s];
            }
        }
        double need = totalDemand + lossEstimate;

        if (following >= need) {
            // Surplus: the slack may soak some of it up (AC-coupled battery), the rest is curtailed.
            // The slack's output then comes out of the power flow negative.
            double absorbed = Math.min(following - need, sink[is.slackSource]);
            double scale = following > 0 ? (need + absorbed) / following : 0;
            for (int s : is.sources) {
                sourceTarget[s] = g.sourceForming[s] ? 0 : avail[s] * scale;
            }
            return false;
        }
        if (following + forming >= need) {
            double share = forming > 0 ? (need - following) / forming : 0;
            for (int s : is.sources) {
                sourceTarget[s] = g.sourceForming[s] ? avail[s] * share : avail[s];
            }
            return false;
        }

        // Shortage: everything runs flat out, loads shed by priority.
        for (int s : is.sources) {
            sourceTarget[s] = avail[s];
        }
        double remaining = Math.max(0, following + forming - lossEstimate);
        int[] order = is.loadsByPriority;
        int i = 0;
        while (i < order.length) {
            int j = i;
            double levelDemand = 0;
            while (j < order.length && g.loadPriority[order[j]] == g.loadPriority[order[i]]) {
                levelDemand += demand[order[j]];
                j++;
            }
            double satisfaction = levelDemand <= 0 ? 1.0 : Math.min(1.0, remaining / levelDemand);
            for (int k = i; k < j; k++) {
                loadTarget[order[k]] = demand[order[k]] * satisfaction;
            }
            remaining = Math.max(0, remaining - levelDemand * satisfaction);
            i = j;
        }
        return true;
    }

    /**
     * Power flow for one phase of an island. Fast path: loads as current injections against the cached
     * factorisation. If that has not converged after {@link #FAST_PATH_ITERATIONS} (heavy load,
     * weak network), fall back to modelling loads as impedances inside the matrix and refactorising
     * each iteration, which is robust right down to voltage collapse.
     *
     * @return true if converged
     */
    private boolean iterate(CompiledGrid.Island is, int p, double vSlack, Out out) {
        CompiledGrid.PhaseSystem sys = is.systems[p];
        int m = sys.reducedNodes.length;
        if (m == 0) {
            return true;
        }
        int fast = Math.min(FAST_PATH_ITERATIONS, settings.maxIterations());
        double[] startRe = new double[m];
        double[] startIm = new double[m];
        for (int r = 0; r < m; r++) {
            startRe[r] = vr[p][sys.reducedNodes[r]];
            startIm[r] = vi[p][sys.reducedNodes[r]];
        }
        for (int iter = 0; iter < fast; iter++) {
            fillInjections(is, p, vSlack, out, true);
            sys.ldl.solve(sys.workRe, sys.workIm);
            if (applyVoltages(is, p) < settings.tolerance()) {
                return true;
            }
        }

        // Fallback: impedance iteration from the pre-solve voltages.
        for (int r = 0; r < m; r++) {
            vr[p][sys.reducedNodes[r]] = startRe[r];
            vi[p][sys.reducedNodes[r]] = startIm[r];
        }
        CompiledGrid g = grid;
        double[] shuntRe = new double[m];
        double[] shuntIm = new double[m];
        double[] yRe = new double[is.loads.length];
        double[] yIm = new double[is.loads.length];
        for (int iter = fast; iter < settings.maxIterations(); iter++) {
            Arrays.fill(shuntRe, 0.0);
            Arrays.fill(shuntIm, 0.0);
            for (int k = 0; k < is.loads.length; k++) {
                int l = is.loads[k];
                int n = g.loadNode[l];
                int r = g.reducedOf[p][n];
                double share = loadShare(l, p);
                yRe[k] = 0;
                yIm[k] = 0;
                if (r >= 0 && share > 0) {
                    loadVolts(n, p);
                    double v2 = Math.max(lx * lx + ly * ly, lowVolts(n) * lowVolts(n));
                    // y = conj(S) / |V|²
                    yRe[k] = out.loadTarget[l] * share / v2;
                    yIm[k] = -out.loadTargetQ[l] * share / v2;
                    shuntRe[r] += yRe[k];
                    shuntIm[r] += yIm[k];
                }
            }
            fillInjections(is, p, vSlack, out, false);
            // A load hangs between its phase and the neutral: y·(V − Vn), so y·Vn goes on the right-hand side.
            for (int k = 0; k < is.loads.length; k++) {
                int n = g.loadNode[is.loads[k]];
                int r = g.reducedOf[p][n];
                if (r >= 0 && (yRe[k] != 0 || yIm[k] != 0) && (vnr[n] != 0 || vni[n] != 0)) {
                    double nx = vr[p][n] - lxAt(n, p);
                    double ny = vi[p][n] - lyAt(n, p);
                    sys.workRe[r] += yRe[k] * nx - yIm[k] * ny;
                    sys.workIm[r] += yRe[k] * ny + yIm[k] * nx;
                }
            }
            g.factorWithShunts(is, p, shuntRe, shuntIm).solve(sys.workRe, sys.workIm);
            if (applyVoltages(is, p) < settings.tolerance()) {
                return true;
            }
        }
        return false;
    }

    /** Right-hand side for phase {@code p}: slack coupling + source injections (+ load currents if {@code withLoads}). */
    private void fillInjections(CompiledGrid.Island is, int p, double vSlack, Out out, boolean withLoads) {
        CompiledGrid g = grid;
        CompiledGrid.PhaseSystem sys = is.systems[p];
        double[] br = sys.workRe;
        double[] bi = sys.workIm;
        for (int r = 0; r < br.length; r++) {
            br[r] = sys.couplingRe[r] * vSlack;
            bi[r] = sys.couplingIm[r] * vSlack;
        }
        if (withLoads) {
            for (int l : is.loads) {
                int n = g.loadNode[l];
                int r = g.reducedOf[p][n];
                double share = loadShare(l, p);
                if (r < 0 || share <= 0) {
                    continue;
                }
                double pw = out.loadTarget[l] * share;
                double q = out.loadTargetQ[l] * share;
                if (pw == 0 && q == 0) {
                    continue;
                }
                // I = conj(S / V) = (P − jQ)·V / |V|², with |V| floored at the low-voltage threshold; V is what
                // the load sees, phase to neutral
                loadVolts(n, p);
                double x = lx;
                double y = ly;
                double den = Math.max(x * x + y * y, lowVolts(n) * lowVolts(n));
                br[r] -= (pw * x + q * y) / den;
                bi[r] -= (pw * y - q * x) / den;
            }
        }
        for (int s : is.sources) {
            if (s == is.slackSource) {
                continue;
            }
            double share = sourceShare(s);
            int n = g.sourceNode[s];
            int r = g.reducedOf[p][n];
            double pw = out.sourceTarget[s] * share;
            if (r < 0 || pw <= 0) {
                continue;
            }
            // Real power at the node's voltage angle: I = P / |V|, in phase with V
            double x = vr[p][n];
            double y = vi[p][n];
            double v = mag(x, y);
            if (v < 1e-9) {
                br[r] += pw / lowVolts(n);
            } else {
                double den = v * Math.max(v, lowVolts(n));
                br[r] += pw * x / den;
                bi[r] += pw * y / den;
            }
        }
    }

    /** Copies the solved voltages back. @return largest change as a fraction of nominal. */
    private double applyVoltages(CompiledGrid.Island is, int p) {
        CompiledGrid g = grid;
        CompiledGrid.PhaseSystem sys = is.systems[p];
        double[] re = vr[p];
        double[] im = vi[p];
        double[] workRe = sys.workRe;
        double[] workIm = sys.workIm;
        int[] nodes = sys.reducedNodes;
        double max2 = 0; // largest (change / nominal)², one square root at the end
        for (int r = 0; r < nodes.length; r++) {
            int n = nodes[r];
            double nr = workRe[r];
            double ni = workIm[r];
            if (!Double.isFinite(nr) || !Double.isFinite(ni)) {
                nr = 0;
                ni = 0;
            }
            double dr = nr - re[n];
            double di = ni - im[n];
            max2 = Math.max(max2, (dr * dr + di * di) * g.nodeInvNominal2[n]);
            re[n] = nr;
            im[n] = ni;
        }
        return Math.sqrt(max2);
    }

    /** Computes every phase's branch currents and the losses for the island. @return total losses in watts. */
    private double branchFlows(CompiledGrid.Island is, double[] loss) {
        CompiledGrid g = grid;
        int ph = phases();
        boolean neutral = neutralActive(is);
        double total = 0;
        for (int b : is.branches) {
            double a = g.branchRatio[b];
            int f = g.branchFrom[b];
            int t = g.branchTo[b];
            double rPhase = g.branchZ[b] * g.branchOhms[b];
            loss[b] = 0;
            for (int p = 0; p < ph; p++) {
                if ((g.branchPhases[b] & (1 << p)) == 0) { // this phase isn't carried (a single-pole breaker)
                    ir[p][b] = 0;
                    ii[p][b] = 0;
                    continue;
                }
                double dr = vr[p][f] / a - vr[p][t];
                double di = vi[p][f] / a - vi[p][t];
                double cr = dr * g.branchYRe[b] - di * g.branchYIm[b];
                double ci = dr * g.branchYIm[b] + di * g.branchYRe[b];
                ir[p][b] = cr;
                ii[p][b] = ci;
                loss[b] += (cr * cr + ci * ci) * rPhase;
            }
            if (neutral && g.branchNeutral[b]) {
                // The neutral conductor: the same size as a phase, carrying what the phases don't cancel.
                double dr = vnr[f] - vnr[t];
                double di = vni[f] - vni[t];
                inr[b] = dr * g.branchYRe[b] - di * g.branchYIm[b];
                ini[b] = dr * g.branchYIm[b] + di * g.branchYRe[b];
                neutralSolved[b] = true;
                loss[b] += (inr[b] * inr[b] + ini[b] * ini[b]) * rPhase;
            }
            total += loss[b];
        }
        return total;
    }

    private void updateThermal(double[] amps, double dtSeconds) {
        CompiledGrid g = grid;
        double k = dtSeconds > 0 ? 1.0 - Math.exp(-dtSeconds / settings.thermalTimeConstantSeconds()) : 0.0;
        for (int b = 0; b < heat.length; b++) {
            double rated = g.branchRated[b];
            if (rated <= 0) {
                heat[b] = 0;
                continue;
            }
            double ratio = amps[b] / rated;
            heat[b] += (ratio * ratio - heat[b]) * k;
            ThermalStage now = ThermalStage.of(heat[b]);
            if (now != stages[b]) {
                events.add(new SimEvent.BranchThermalChanged(g.branchIds[b], stages[b], now));
                stages[b] = now;
            }
        }
    }

    /** Whether the island's LV neutral is solved: three-phase mode, an earthed neutral, and loads that differ. */
    private boolean neutralActive(CompiledGrid.Island is) {
        return settings.threePhase() && !is.balanced && is.neutralLdl != null;
    }

    // Out-parameters of loadVolts (the engine is single-threaded).
    private double lx;
    private double ly;

    /**
     * The voltage a load on phase {@code p} at node {@code n} sees, phase to neutral, in phase p's frame: into
     * ({@link #lx}, {@link #ly}).
     */
    private void loadVolts(int n, int p) {
        double x = vr[p][n];
        double y = vi[p][n];
        if (vnr[n] != 0 || vni[n] != 0) {
            // The neutral's voltage turned from L1's frame into phase p's: × e^(−jθp)
            double c = PHASE_COS[p];
            double s = PHASE_SIN[p];
            x -= vnr[n] * c + vni[n] * s;
            y -= vni[n] * c - vnr[n] * s;
        }
        lx = x;
        ly = y;
    }

    private double lxAt(int n, int p) {
        loadVolts(n, p);
        return lx;
    }

    private double lyAt(int n, int p) {
        loadVolts(n, p);
        return ly;
    }

    /**
     * Solves the island's neutral for the load currents at the present phase voltages: each load's current comes
     * back on the neutral, turned into L1's frame, and flows to the earths. @return the largest change in the
     * neutral's voltage, as a fraction of nominal
     */
    private double solveNeutral(CompiledGrid.Island is, Out out) {
        CompiledGrid g = grid;
        double[] br = is.neutralRe;
        double[] bi = is.neutralIm;
        Arrays.fill(br, 0);
        Arrays.fill(bi, 0);
        for (int l : is.loads) {
            int n = g.loadNode[l];
            int r = g.neutralOf[n];
            if (r < 0) {
                continue; // at an earth, or on a neutral with none
            }
            for (int p = 0; p < 3; p++) {
                double share = loadShare(l, p);
                double pw = out.loadTarget[l] * share;
                double q = out.loadTargetQ[l] * share;
                if (share <= 0 || (pw == 0 && q == 0)) {
                    continue;
                }
                loadVolts(n, p);
                double den = Math.max(lx * lx + ly * ly, lowVolts(n) * lowVolts(n));
                double cr = (pw * lx + q * ly) / den;
                double ci = (pw * ly - q * lx) / den;
                br[r] += cr * PHASE_COS[p] - ci * PHASE_SIN[p];
                bi[r] += cr * PHASE_SIN[p] + ci * PHASE_COS[p];
            }
        }
        is.neutralLdl.solve(br, bi);
        double max2 = 0;
        for (int k = 0; k < is.neutralNodes.length; k++) {
            int n = is.neutralNodes[k];
            double nr = Double.isFinite(br[k]) ? br[k] : 0;
            double ni = Double.isFinite(bi[k]) ? bi[k] : 0;
            double dr = nr - vnr[n];
            double di = ni - vni[n];
            max2 = Math.max(max2, (dr * dr + di * di) * g.nodeInvNominal2[n]);
            vnr[n] = nr;
            vni[n] = ni;
        }
        return Math.sqrt(max2);
    }

    private double lowVolts(int node) {
        return settings.lowVoltageFraction() * grid.nodeNominal[node];
    }
}
