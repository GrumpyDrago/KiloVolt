package io.github.grumpydrago.kilovolt.sim.solver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Sparse {@code L·D·Lᵀ} factorisation of a symmetric positive-definite matrix, with
 * greedy minimum-degree elimination ordering.
 *
 * <p>For electrical networks this is very cheap: tree-shaped (radial) networks factor with
 * zero fill-in, and eliminating degree-2 nodes first is exactly series reduction of
 * unbranched cable runs. Factorising happens only when the topology changes; every solve
 * afterwards is two triangular sweeps, {@code O(nnz(L))}.
 */
public final class SparseLdl {
    private final int n;
    private final int[] order;      // order[k] = matrix index eliminated at step k
    private final double[] pivots;  // D, by step
    private final int[] colStart;   // column k of L spans colStart[k] .. colStart[k+1]
    private final int[] colRows;    // matrix indices of the below-diagonal entries
    private final double[] colVals;

    private SparseLdl(int n, int[] order, double[] pivots, int[] colStart, int[] colRows, double[] colVals) {
        this.n = n;
        this.order = order;
        this.pivots = pivots;
        this.colStart = colStart;
        this.colRows = colRows;
        this.colVals = colVals;
    }

    public static Builder builder(int n) {
        return new Builder(n);
    }

    public int size() {
        return n;
    }

    /** Number of stored below-diagonal entries of L (a measure of fill-in). */
    public int nonZeros() {
        return colRows.length;
    }

    /** Solves {@code A·x = b} in place: on return {@code b} holds {@code x}. */
    public void solve(double[] b) {
        // Forward: L·y = b
        for (int k = 0; k < n; k++) {
            double bp = b[order[k]];
            if (bp != 0.0) {
                for (int e = colStart[k], end = colStart[k + 1]; e < end; e++) {
                    b[colRows[e]] -= colVals[e] * bp;
                }
            }
        }
        // Diagonal: D·z = y
        for (int k = 0; k < n; k++) {
            b[order[k]] /= pivots[k];
        }
        // Backward: Lᵀ·x = z
        for (int k = n - 1; k >= 0; k--) {
            int p = order[k];
            double s = b[p];
            for (int e = colStart[k], end = colStart[k + 1]; e < end; e++) {
                s -= colVals[e] * b[colRows[e]];
            }
            b[p] = s;
        }
    }

    /** Accumulates matrix entries, then factorises. */
    public static final class Builder {
        private final int n;
        private final double[] diag;
        private final List<Map<Integer, Double>> off;

        private Builder(int n) {
            this.n = n;
            this.diag = new double[n];
            this.off = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                off.add(new HashMap<>());
            }
        }

        public Builder addDiagonal(int i, double value) {
            diag[i] += value;
            return this;
        }

        /** Adds {@code value} at (i, j) and (j, i). For i == j adds to the diagonal once. */
        public Builder addSymmetric(int i, int j, double value) {
            if (i == j) {
                diag[i] += value;
            } else {
                off.get(i).merge(j, value, Double::sum);
                off.get(j).merge(i, value, Double::sum);
            }
            return this;
        }

        /**
         * Factorises the accumulated matrix. Consumes the builder.
         *
         * @throws IllegalStateException if the matrix is not positive definite
         *                               (e.g. part of a network has no path to the reference node)
         */
        public SparseLdl factor() {
            int[] order = new int[n];
            double[] pivots = new double[n];
            int[] colStart = new int[n + 1];
            IntArray rows = new IntArray(n * 2);
            DoubleArray vals = new DoubleArray(n * 2);
            boolean[] done = new boolean[n];

            PriorityQueue<Long> queue = new PriorityQueue<>(Math.max(1, n));
            for (int i = 0; i < n; i++) {
                queue.add(key(off.get(i).size(), i));
            }

            int k = 0;
            while (k < n) {
                long top = queue.remove();
                int p = (int) (top & 0xFFFFFFFFL);
                int degree = (int) (top >>> 32);
                Map<Integer, Double> rowP = off.get(p);
                if (done[p] || rowP.size() != degree) {
                    continue; // stale queue entry
                }
                double d = diag[p];
                if (!(d > 0.0) || !Double.isFinite(d)) {
                    throw new IllegalStateException("Matrix is not positive definite at index " + p + " (pivot " + d + ")");
                }

                int[] nb = new int[rowP.size()];
                int t = 0;
                for (int j : rowP.keySet()) {
                    nb[t++] = j;
                }
                Arrays.sort(nb); // deterministic regardless of hash order
                double[] a = new double[nb.length];
                for (t = 0; t < nb.length; t++) {
                    a[t] = rowP.get(nb[t]);
                }

                order[k] = p;
                pivots[k] = d;
                colStart[k] = rows.size;
                for (t = 0; t < nb.length; t++) {
                    rows.add(nb[t]);
                    vals.add(a[t] / d);
                }

                // Schur complement update on the neighbours of p.
                for (t = 0; t < nb.length; t++) {
                    int i = nb[t];
                    Map<Integer, Double> rowI = off.get(i);
                    rowI.remove(p);
                    diag[i] -= a[t] * a[t] / d;
                    for (int u = t + 1; u < nb.length; u++) {
                        int j = nb[u];
                        double delta = -a[t] * a[u] / d;
                        rowI.merge(j, delta, Double::sum);
                        off.get(j).merge(i, delta, Double::sum);
                    }
                }
                rowP.clear();
                done[p] = true;
                for (int i : nb) {
                    queue.add(key(off.get(i).size(), i));
                }
                k++;
            }
            colStart[n] = rows.size;
            return new SparseLdl(n, order, pivots, colStart, rows.toArray(), vals.toArray());
        }

        private static long key(int degree, int index) {
            return ((long) degree << 32) | (index & 0xFFFFFFFFL);
        }
    }

    private static final class IntArray {
        int[] data;
        int size;

        IntArray(int capacity) {
            data = new int[Math.max(4, capacity)];
        }

        void add(int v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = v;
        }

        int[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }

    private static final class DoubleArray {
        double[] data;
        int size;

        DoubleArray(int capacity) {
            data = new double[Math.max(4, capacity)];
        }

        void add(double v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = v;
        }

        double[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
