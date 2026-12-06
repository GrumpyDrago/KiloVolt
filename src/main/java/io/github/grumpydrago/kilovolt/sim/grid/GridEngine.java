package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.EnergyUnits;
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
 *   <li><b>Power flow</b>: the slack source holds its node voltage; loads and other sources are current
 *       injections {@code I = P / V}. Fixed-point iteration over a pre-factorised conductance matrix.
 *       Below {@link SimSettings#lowVoltageFraction()} of nominal, loads turn into constant impedances.</li>
 *   <li>The slack source absorbs the remaining mismatch (losses). Dispatch is repeated with the
 *       measured losses until they agree.</li>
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

    // Per grid-forming source (by id): speed, mechanical power, AGC setpoint, trip timer.
    private static final int F = 0;
    private static final int PM = 1;
    private static final int P0 = 2;
    private static final int TRIP = 3;
    private final java.util.Map<Long, double[]> machines = new java.util.HashMap<>();
    private boolean dynamicsActive;
    private final List<SimEvent> events = new ArrayList<>();

    private final SimSettings settings;
    private final GridModel model = new GridModel();

    private CompiledGrid grid;
    private double[] volts = new double[0];
    private double[] heat = new double[0];
    private ThermalStage[] stages = new ThermalStage[0];

    private SimResult last = SimResult.EMPTY;
    private boolean everSolved;
    private long lastSolveTick;
    private double pendingChange;
    private int solveCount;

    public GridEngine(SimSettings settings) {
        this.settings = settings;
    }

    /** Applies the inputs and, if a solve is due, solves. Returns the latest result either way. */
    public SimResult step(SimInputs in) {
        for (GridEdit edit : in.edits()) {
            model.apply(edit);
        }
        for (int i = 0; i < in.loadUpdateCount(); i++) {
            pendingChange += model.setLoadDemand(in.loadId(i), in.loadWatts(i));
        }
        for (int i = 0; i < in.sourceUpdateCount(); i++) {
            pendingChange += model.setSourceAvailable(in.sourceId(i), in.sourceWatts(i));
        }
        for (int i = 0; i < in.sinkUpdateCount(); i++) {
            pendingChange += model.setSourceSink(in.sinkId(i), in.sinkWatts(i));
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

    /** Number of solves performed (for diagnostics and tests). */
    public int solveCount() {
        return solveCount;
    }

    // ---------------------------------------------------------------------------------------

    private void recompile() {
        CompiledGrid old = grid;
        CompiledGrid fresh = CompiledGrid.compile(model, settings, old);

        double[] newVolts = new double[fresh.nodeIds.length];
        for (int i = 0; i < newVolts.length; i++) {
            int o = old == null ? -1 : old.nodeIndex.get(fresh.nodeIds[i]);
            newVolts[i] = o >= 0 ? volts[o] : 0.0; // warm start where possible
        }
        double[] newHeat = new double[fresh.branchIds.length];
        ThermalStage[] newStages = new ThermalStage[fresh.branchIds.length];
        for (int i = 0; i < newHeat.length; i++) {
            int o = old == null ? -1 : old.branchIndex.get(fresh.branchIds[i]);
            newHeat[i] = o >= 0 ? heat[o] : 0.0;
            newStages[i] = o >= 0 ? stages[o] : ThermalStage.NORMAL;
        }
        grid = fresh;
        volts = newVolts;
        heat = newHeat;
        stages = newStages;
        model.clearTopologyDirty();
    }

    private SimResult solve(long tick, double dtSeconds) {
        CompiledGrid g = grid;
        int nL = g.loadIds.length;
        int nS = g.sourceIds.length;
        int nB = g.branchIds.length;

        double[] demand = new double[nL];
        for (int l = 0; l < nL; l++) {
            demand[l] = model.loadDemand(g.loadIds[l]);
        }
        double[] avail = new double[nS];
        for (int s = 0; s < nS; s++) {
            avail[s] = model.sourceAvailable(g.sourceIds[s]);
        }
        double[] sink = new double[nS];
        for (int s = 0; s < nS; s++) {
            sink[s] = model.sourceSink(g.sourceIds[s]);
        }

        double[] loadTarget = new double[nL];
        double[] sourceTarget = new double[nS];
        double[] loadServed = new double[nL];
        double[] sourceOut = new double[nS];
        double[] branchNodalAmps = new double[nB];
        double[] branchAmps = new double[nB];
        double[] branchLoss = new double[nB];

        events.clear();
        dynamicsActive = false;
        List<IslandSummary> summaries = new ArrayList<>(g.islands.length);
        for (CompiledGrid.Island island : g.islands) {
            summaries.add(solveIsland(island, demand, avail, sink, loadTarget, sourceTarget,
                    loadServed, sourceOut, branchNodalAmps, branchAmps, branchLoss, dtSeconds));
        }
        machines.keySet().removeIf(id -> g.sourceIndex.get(id) < 0); // removed sources

        updateThermal(branchAmps, dtSeconds);

        return new SimResult(tick, g, volts.clone(), branchAmps, branchLoss, heat.clone(), stages.clone(),
                demand, loadServed, sourceOut, summaries, List.copyOf(events));
    }

    private IslandSummary solveIsland(CompiledGrid.Island is, double[] demand, double[] avail, double[] sink,
                                      double[] loadTarget, double[] sourceTarget,
                                      double[] loadServed, double[] sourceOut,
                                      double[] branchNodalAmps, double[] branchAmps, double[] branchLoss,
                                      double dtSeconds) {
        CompiledGrid g = grid;
        double totalDemand = 0;
        for (int l : is.loads) {
            totalDemand += demand[l];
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
            for (int n : is.nodes) {
                volts[n] = 0.0;
            }
            for (int s : is.sources) {
                machines.remove(g.sourceIds[s]); // spun down: a restart is a fresh start
            }
            return new IslandSummary(is.id, false, is.nodes.length, totalDemand, 0, 0, 0, totalDemand > 0, true,
                    0, capacity);
        }

        for (int n : is.nodes) {
            if (!(volts[n] > 0.1 * g.nodeNominal[n])) {
                volts[n] = g.nodeNominal[n]; // cold start
            }
        }
        double vSlack = g.sourceSetpoint[is.slackSource];
        volts[is.slackNode] = vSlack;

        double lossEstimate = 0;
        double losses = 0;
        boolean shortage = false;
        boolean converged = false;
        for (int pass = 0; pass < MAX_DISPATCH_PASSES; pass++) {
            shortage = dispatch(is, demand, avail, sink, lossEstimate, loadTarget, sourceTarget);
            converged = iterate(is, vSlack, loadTarget, sourceTarget);
            losses = branchFlows(is, branchNodalAmps, branchAmps, branchLoss);
            if (Math.abs(losses - lossEstimate) <= Math.max(1.0, 0.005 * totalDemand)) {
                break;
            }
            lossEstimate = losses;
        }

        // Final powers.
        double served = 0;
        double slackLocal = 0; // load at the slack node minus other sources there
        for (int l : is.loads) {
            int n = g.loadNode[l];
            double p = volts[n] * loadCurrent(loadTarget[l], volts[n], lowVolts(n));
            loadServed[l] = p;
            served += p;
            if (n == is.slackNode) {
                slackLocal += p;
            }
        }
        double generation = 0;
        for (int s : is.sources) {
            if (s == is.slackSource) {
                continue;
            }
            int n = g.sourceNode[s];
            double p = volts[n] * sourceCurrent(sourceTarget[s], volts[n], lowVolts(n));
            sourceOut[s] = p;
            generation += p;
            if (n == is.slackNode) {
                slackLocal -= p;
            }
        }
        double slackBranchAmps = 0; // nodal current leaving the slack node through branches
        for (int b : is.branches) {
            if (g.branchFrom[b] == is.slackNode) {
                slackBranchAmps += branchNodalAmps[b] / g.branchRatio[b];
            } else if (g.branchTo[b] == is.slackNode) {
                slackBranchAmps -= branchNodalAmps[b];
            }
        }
        double slackPower = vSlack * slackBranchAmps + slackLocal;
        sourceOut[is.slackSource] = slackPower;
        generation += slackPower;

        double hz = frequency(is, demand, avail, sink, loadTarget, sourceOut, dtSeconds);
        return new IslandSummary(is.id, true, is.nodes.length, totalDemand, served, generation, losses,
                shortage, converged, hz, capacity);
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
        for (k = 0; k < nF; k++) {
            state[k][F] = f;
            slack = Math.max(slack, Math.abs(state[k][PM] - state[k][P0]));
        }
        if (Math.abs(f - NOMINAL_HZ) > SETTLED_HZ || slack > 1e-3 * Math.max(1, Math.abs(pe))) {
            dynamicsActive = true;
        }
        return f;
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
     * Power flow for one island. Fast path: loads as current injections against the cached
     * factorisation. If that has not converged after {@link #FAST_PATH_ITERATIONS} (heavy load,
     * weak network), fall back to modelling loads as impedances inside the matrix and refactorising
     * each iteration, which is robust right down to voltage collapse.
     *
     * @return true if converged
     */
    private boolean iterate(CompiledGrid.Island is, double vSlack, double[] loadTarget, double[] sourceTarget) {
        int m = is.reducedNodes.length;
        if (m == 0) {
            return true;
        }
        int fast = Math.min(FAST_PATH_ITERATIONS, settings.maxIterations());
        double[] start = new double[m];
        for (int r = 0; r < m; r++) {
            start[r] = volts[is.reducedNodes[r]];
        }
        for (int iter = 0; iter < fast; iter++) {
            fillInjections(is, vSlack, loadTarget, sourceTarget, true);
            is.ldl.solve(is.work);
            if (applyVoltages(is) < settings.tolerance()) {
                return true;
            }
        }

        // Fallback: impedance iteration from the pre-solve voltages.
        for (int r = 0; r < m; r++) {
            volts[is.reducedNodes[r]] = start[r];
        }
        CompiledGrid g = grid;
        double[] shunt = new double[m];
        for (int iter = fast; iter < settings.maxIterations(); iter++) {
            Arrays.fill(shunt, 0.0);
            for (int l : is.loads) {
                int n = g.loadNode[l];
                int r = g.reducedOf[n];
                if (r >= 0 && loadTarget[l] > 0) {
                    double v = Math.max(volts[n], lowVolts(n));
                    shunt[r] += loadTarget[l] / (v * v); // y = P / V²
                }
            }
            fillInjections(is, vSlack, loadTarget, sourceTarget, false);
            g.factorWithShunts(is, shunt).solve(is.work);
            if (applyVoltages(is) < settings.tolerance()) {
                return true;
            }
        }
        return false;
    }


    /** Right-hand side: slack coupling + source injections (+ load currents if {@code withLoads}). */
    private void fillInjections(CompiledGrid.Island is, double vSlack, double[] loadTarget,
                                double[] sourceTarget, boolean withLoads) {
        CompiledGrid g = grid;
        double[] b = is.work;
        for (int r = 0; r < b.length; r++) {
            b[r] = is.slackCoupling[r] * vSlack;
        }
        if (withLoads) {
            for (int l : is.loads) {
                int n = g.loadNode[l];
                int r = g.reducedOf[n];
                if (r >= 0) {
                    b[r] -= loadCurrent(loadTarget[l], volts[n], lowVolts(n));
                }
            }
        }
        for (int s : is.sources) {
            if (s == is.slackSource) {
                continue;
            }
            int n = g.sourceNode[s];
            int r = g.reducedOf[n];
            if (r >= 0) {
                b[r] += sourceCurrent(sourceTarget[s], volts[n], lowVolts(n));
            }
        }
    }

    /** Copies the solved voltages back. @return largest change as a fraction of nominal. */
    private double applyVoltages(CompiledGrid.Island is) {
        CompiledGrid g = grid;
        double maxDelta = 0;
        for (int r = 0; r < is.reducedNodes.length; r++) {
            int n = is.reducedNodes[r];
            double next = Math.max(0.0, is.work[r]);
            maxDelta = Math.max(maxDelta, Math.abs(next - volts[n]) / g.nodeNominal[n]);
            volts[n] = next;
        }
        return maxDelta;
    }

    /** Computes branch currents and losses for the island. @return total losses in watts. */
    private double branchFlows(CompiledGrid.Island is, double[] nodalAmps, double[] amps, double[] loss) {
        CompiledGrid g = grid;
        double total = 0;
        for (int b : is.branches) {
            double r = g.branchOhms[b];
            double i = (volts[g.branchFrom[b]] / g.branchRatio[b] - volts[g.branchTo[b]]) / r;
            nodalAmps[b] = i;
            amps[b] = i * g.branchLineFactor[b];
            loss[b] = i * i * r;
            total += loss[b];
        }
        return total;
    }

    private void updateThermal(double[] branchAmps, double dtSeconds) {
        CompiledGrid g = grid;
        double k = dtSeconds > 0 ? 1.0 - Math.exp(-dtSeconds / settings.thermalTimeConstantSeconds()) : 0.0;
        for (int b = 0; b < heat.length; b++) {
            double rated = g.branchRated[b];
            if (rated <= 0) {
                heat[b] = 0;
                continue;
            }
            double ratio = branchAmps[b] / rated;
            heat[b] += (ratio * ratio - heat[b]) * k;
            ThermalStage now = ThermalStage.of(heat[b]);
            if (now != stages[b]) {
                events.add(new SimEvent.BranchThermalChanged(g.branchIds[b], stages[b], now));
                stages[b] = now;
            }
        }
    }

    private double lowVolts(int node) {
        return settings.lowVoltageFraction() * grid.nodeNominal[node];
    }

    /** Constant power above the threshold, constant impedance below it (continuous at the threshold). */
    static double loadCurrent(double watts, double v, double vLow) {
        if (watts <= 0 || v <= 0) {
            return 0;
        }
        return v >= vLow ? watts / v : watts * v / (vLow * vLow);
    }

    static double sourceCurrent(double watts, double v, double vLow) {
        if (watts <= 0) {
            return 0;
        }
        return watts / Math.max(v, vLow);
    }
}
