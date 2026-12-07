package io.github.grumpydrago.kilovolt.sim.grid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Runs a {@link GridEngine} on its own thread, tied to server ticks.
 *
 * <p>All public methods must be called from the <b>server thread</b>. Per tick:
 * <pre>
 *   SimResult r = sim.collect();      // start of tick: newest finished result
 *   ... apply r to the world; queue edits / demand changes ...
 *   sim.endTick(gameTick);            // end of tick: hand the batch to the solver thread
 * </pre>
 * Results lag one tick behind (more if a solve overruns; the last result is reused meanwhile).
 * Edits and value changes made while the solver is busy are batched, never dropped.
 * In inline mode ({@code threaded = false}) the solve runs inside {@code endTick}, with the
 * same one-tick latency, which makes debugging easy.
 */
public final class GridSimulator implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger("kilovolt.sim");

    private final GridEngine engine;
    private final ExecutorService executor; // null when inline

    private final List<GridEdit> pendingEdits = new ArrayList<>();
    private final Map<Long, double[]> pendingLoads = new LinkedHashMap<>();
    private final Map<Long, Double> pendingSources = new LinkedHashMap<>();
    private final Map<Long, Double> pendingSinks = new LinkedHashMap<>();

    private CompletableFuture<SimResult> inFlight;
    /** Duration of the last solve that did work, and a smoothed average (ns). Written by the solver thread. */
    private volatile long lastSolveNanos;
    private volatile double avgSolveNanos;
    /** Running totals (solver thread writes, server thread reads), for load statistics. */
    private final AtomicLong totalSolveNanos = new AtomicLong();
    private final AtomicLong totalSolves = new AtomicLong();
    private final AtomicLong peakSolveNanos = new AtomicLong();
    private SimResult latest = SimResult.EMPTY;
    private Throwable lastError;
    private boolean closed;

    public GridSimulator(SimSettings settings, boolean threaded, String threadName) {
        this.engine = new GridEngine(settings);
        this.executor = threaded
                ? Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, threadName);
                    t.setDaemon(true);
                    return t;
                })
                : null;
    }

    public boolean isThreaded() {
        return executor != null;
    }

    public void queueEdit(GridEdit edit) {
        pendingEdits.add(edit);
    }

    public void setLoadDemand(long loadId, double watts) {
        setLoadDemand(loadId, watts, 0);
    }

    /** Real (W) and reactive (var, positive lagging) demand. */
    public void setLoadDemand(long loadId, double watts, double vars) {
        pendingLoads.put(loadId, new double[] {watts, vars});
    }

    public void setSourceAvailable(long sourceId, double watts) {
        pendingSources.put(sourceId, watts);
    }

    /** How many watts a grid-forming source can absorb from surplus (see {@link SimInputs.Builder#sourceSink}). */
    public void setSourceSink(long sourceId, double watts) {
        pendingSinks.put(sourceId, watts);
    }

    /** Newest finished result. Call at the start of each tick. */
    public SimResult collect() {
        if (inFlight != null && inFlight.isDone()) {
            take();
        }
        return latest;
    }

    /** Hands the batched changes to the solver unless it is still busy. Call at the end of each tick. */
    public void endTick(long gameTick) {
        if (closed || inFlight != null) {
            return; // still busy: keep batching
        }
        SimInputs inputs = drain(gameTick);
        if (executor == null) {
            try {
                latest = timedStep(inputs);
            } catch (RuntimeException e) {
                recordError(e);
            }
        } else {
            inFlight = CompletableFuture.supplyAsync(() -> timedStep(inputs), executor);
        }
    }

    /** Waits for any running solve. Call before saving and on shutdown. */
    public SimResult flush() {
        if (inFlight != null) {
            take();
        }
        return latest;
    }

    public boolean isBusy() {
        return inFlight != null && !inFlight.isDone();
    }

    /** Last solver failure, if any (the previous good result keeps being served). */
    public Throwable lastError() {
        return lastError;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        flush();
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    private SimResult timedStep(SimInputs inputs) {
        int before = engine.solveCount();
        long t0 = System.nanoTime();
        SimResult r = engine.step(inputs);
        if (engine.solveCount() != before) {
            long ns = System.nanoTime() - t0;
            lastSolveNanos = ns;
            avgSolveNanos = avgSolveNanos == 0 ? ns : avgSolveNanos * 0.9 + ns * 0.1;
            totalSolveNanos.addAndGet(ns);
            totalSolves.incrementAndGet();
            peakSolveNanos.accumulateAndGet(ns, Math::max);
        }
        return r;
    }

    /** Milliseconds the last solve took (on the solver thread when threaded). */
    public double lastSolveMillis() {
        return lastSolveNanos / 1e6;
    }

    /** Smoothed solve time in milliseconds. */
    public double averageSolveMillis() {
        return avgSolveNanos / 1e6;
    }

    /** Total time spent solving since start (ns): on the solver thread when threaded, else the server thread. */
    public long totalSolveNanos() {
        return totalSolveNanos.get();
    }

    /** Number of solves that did work since start. */
    public long totalSolves() {
        return totalSolves.get();
    }

    /** Longest solve since the last call (ns), and resets it. */
    public long takePeakSolveNanos() {
        return peakSolveNanos.getAndSet(0);
    }

    private void take() {
        try {
            latest = inFlight.join();
        } catch (CompletionException e) {
            recordError(e.getCause() != null ? e.getCause() : e);
        } finally {
            inFlight = null;
        }
    }

    private void recordError(Throwable t) {
        lastError = t;
        LOG.log(System.Logger.Level.ERROR, "KiloVolt grid solve failed; keeping previous result", t);
    }

    private SimInputs drain(long tick) {
        SimInputs.Builder b = SimInputs.builder(tick).edits(pendingEdits);
        pendingLoads.forEach((id, pq) -> b.loadDemand(id, pq[0], pq[1]));
        pendingSources.forEach(b::sourceAvailable);
        pendingSinks.forEach(b::sourceSink);
        pendingEdits.clear();
        pendingLoads.clear();
        pendingSources.clear();
        pendingSinks.clear();
        return b.build();
    }
}
