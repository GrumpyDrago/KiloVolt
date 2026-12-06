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
 * </ol>
 */
public final class GridEngine {
    private static final int MAX_DISPATCH_PASSES = 4;
    private static final int FAST_PATH_ITERATIONS = 15;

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
                || in.tick() - lastSolveTick >= settings.solveIntervalTicks()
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

    /** Number of solves performed (for diagnostics and tests). */
    public int solveCount() {
        return solveCount;
    }

    // ---------------------------------------------------------------------------------------

    private void recompile() {
        CompiledGrid old = grid;
        CompiledGrid fresh = CompiledGrid.compile(model, settings);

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

        List<IslandSummary> summaries = new ArrayList<>(g.islands.length);
        for (CompiledGrid.Island island : g.islands) {
            summaries.add(solveIsland(island, demand, avail, sink, loadTarget, sourceTarget,
                    loadServed, sourceOut, branchNodalAmps, branchAmps, branchLoss));
        }

        List<SimEvent> events = updateThermal(branchAmps, dtSeconds);

        return new SimResult(tick, g, volts.clone(), branchAmps, branchLoss, heat.clone(), stages.clone(),
                demand, loadServed, sourceOut, summaries, events);
    }

    private IslandSummary solveIsland(CompiledGrid.Island is, double[] demand, double[] avail, double[] sink,
                                      double[] loadTarget, double[] sourceTarget,
                                      double[] loadServed, double[] sourceOut,
                                      double[] branchNodalAmps, double[] branchAmps, double[] branchLoss) {
        CompiledGrid g = grid;
        double totalDemand = 0;
        for (int l : is.loads) {
            totalDemand += demand[l];
        }

        double formingAvailable = 0;
        for (int s : is.sources) {
            if (g.sourceForming[s]) {
                formingAvailable += avail[s];
            }
        }
        // No grid-forming source, or all of them out of fuel / empty: nothing holds the voltage up.
        if (!is.energised() || formingAvailable <= 0) {
            for (int n : is.nodes) {
                volts[n] = 0.0;
            }
            return new IslandSummary(is.id, false, is.nodes.length, totalDemand, 0, 0, 0, totalDemand > 0, true);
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

        return new IslandSummary(is.id, true, is.nodes.length, totalDemand, served, generation, losses,
                shortage, converged);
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

    private List<SimEvent> updateThermal(double[] branchAmps, double dtSeconds) {
        CompiledGrid g = grid;
        double k = dtSeconds > 0 ? 1.0 - Math.exp(-dtSeconds / settings.thermalTimeConstantSeconds()) : 0.0;
        List<SimEvent> events = new ArrayList<>();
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
        return events;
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
