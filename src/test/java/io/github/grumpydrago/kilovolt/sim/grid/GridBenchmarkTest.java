package io.github.grumpydrago.kilovolt.sim.grid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.grumpydrago.kilovolt.sim.CircuitType;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Performance check against the plan's target (10k nodes, solve well under 1 ms on average once
 * compiled). Assertions are deliberately loose so slower CI machines don't fail; the printed
 * numbers are what to watch.
 */
class GridBenchmarkTest {
    private static final int NODES = 10_000;

    @Test
    void radialTenThousandNodes() {
        Random rnd = new Random(99);
        SimInputs.Builder b = SimInputs.builder(0);
        for (int i = 0; i < NODES; i++) {
            b.edit(new GridEdit.AddNode(i, 11_000));
        }
        for (int i = 1; i < NODES; i++) {
            b.edit(branch(i, rnd.nextInt(i), i, 0.05));
        }
        run("radial 10k", b, rnd);
    }

    @Test
    void meshedHundredByHundred() {
        Random rnd = new Random(98);
        int side = 100;
        SimInputs.Builder b = SimInputs.builder(0);
        for (int i = 0; i < side * side; i++) {
            b.edit(new GridEdit.AddNode(i, 11_000));
        }
        int id = 0;
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int n = y * side + x;
                if (x + 1 < side) {
                    b.edit(branch(id++, n, n + 1, 0.05));
                }
                if (y + 1 < side) {
                    b.edit(branch(id++, n, n + side, 0.05));
                }
            }
        }
        run("mesh 100x100", b, rnd);
    }

    /**
     * The common in-game case: a big world (100 islands × 100 nodes) while a player lays cable, so every
     * tick brings a topology edit to one island.
     */
    @Test
    void editsInAManyIslandWorld() {
        int islands = 100;
        int per = 100;
        SimInputs.Builder b = SimInputs.builder(0);
        long branchId = 0;
        for (int k = 0; k < islands; k++) {
            long base = (long) k * 1_000_000;
            for (int i = 0; i < per; i++) {
                b.edit(new GridEdit.AddNode(base + i, 230));
                if (i > 0) {
                    b.edit(branch(branchId++, base + i - 1, base + i, 0.01));
                }
            }
            b.edit(new GridEdit.AddSource(k, base, SourceKind.GRID_FORMING, 1e6, 230));
            b.edit(new GridEdit.AddLoad(k, base + per - 1, 0));
            b.loadDemand(k, 2000);
        }
        GridEngine engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));
        long t0 = System.nanoTime();
        engine.step(b.build());
        double firstMs = (System.nanoTime() - t0) / 1e6;

        int ticks = 200;
        long total = 0;
        long nextNode = 900_000_000L;
        for (int tick = 1; tick <= ticks; tick++) {
            SimInputs.Builder in = SimInputs.builder(tick);
            long island = (long) (tick % islands) * 1_000_000;
            long node = nextNode++;
            in.edit(new GridEdit.AddNode(node, 230));
            in.edit(branch(branchId++, island + per - 1, node, 0.01));
            long s = System.nanoTime();
            SimResult r = engine.step(in.build());
            total += System.nanoTime() - s;
            assertTrue(r.islands().size() == islands, "islands stay separate");
        }
        double avgMs = total / 1e6 / ticks;
        System.out.printf("[benchmark] edits, 100 islands x 100 nodes: first %.1f ms, per edit tick avg %.3f ms%n",
                firstMs, avgMs);
        assertTrue(avgMs < 50, "edit ticks too slow: " + avgMs + " ms");
    }

    private static GridEdit branch(long id, long a, long c, double ohms) {
        return new GridEdit.AddBranch(id, a, c, BranchKind.CONDUCTOR, CircuitType.THREE_PHASE, ohms, 1, 0, true);
    }

    private static void run(String name, SimInputs.Builder b, Random rnd) {
        b.edit(new GridEdit.AddSource(0, 0, SourceKind.GRID_FORMING, 1e9, 11_000));
        for (int l = 0; l < NODES / 2; l++) {
            long node = 1 + rnd.nextInt(NODES - 1);
            b.edit(new GridEdit.AddLoad(l, node, 0));
            b.loadDemand(l, 500 + rnd.nextDouble() * 1500);
        }
        GridEngine engine = new GridEngine(SimSettings.defaults().withSolveIntervalTicks(1));

        long t0 = System.nanoTime();
        SimResult first = engine.step(b.build());
        double compileMs = (System.nanoTime() - t0) / 1e6;
        assertTrue(first.islands().get(0).converged(), name + " converged");

        // Warm-up, then measure steady-state solves with fluctuating demand.
        int warm = 20;
        int measured = 200;
        long total = 0;
        for (int tick = 1; tick <= warm + measured; tick++) {
            SimInputs.Builder in = SimInputs.builder(tick);
            for (int k = 0; k < 50; k++) {
                in.loadDemand(rnd.nextInt(NODES / 2), 500 + rnd.nextDouble() * 1500);
            }
            long s = System.nanoTime();
            SimResult r = engine.step(in.build());
            long e = System.nanoTime() - s;
            if (tick > warm) {
                total += e;
            }
            assertTrue(r.islands().get(0).converged());
        }
        double avgMs = total / 1e6 / measured;
        System.out.printf("[benchmark] %s: first solve (compile+factor) %.1f ms, steady solve avg %.3f ms%n",
                name, compileMs, avgMs);
        assertTrue(avgMs < 25, name + " steady solve too slow: " + avgMs + " ms");
    }
}
