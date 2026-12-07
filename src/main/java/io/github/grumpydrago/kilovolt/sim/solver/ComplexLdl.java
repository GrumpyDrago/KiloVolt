package io.github.grumpydrago.kilovolt.sim.solver;

import java.util.Arrays;

/**
 * Sparse {@code L·D·Lᵀ} factorisation of a complex <em>symmetric</em> (not Hermitian) matrix, such as the nodal
 * admittance matrix {@code Y = G + jB} of an AC network, with the same greedy minimum-degree ordering as
 * {@link SparseLdl} (radial networks factor with no fill-in). No pivoting: admittance matrices of networks with
 * resistive branches are diagonally dominant in their real part, which keeps every pivot away from zero.
 *
 * <p>Complex numbers are kept as separate real and imaginary arrays.
 */
public final class ComplexLdl {
    private final int n;
    private final int[] order;
    private final double[] pivRe;
    private final double[] pivIm;
    private final int[] colStart;
    private final int[] colRows;
    private final double[] valRe;
    private final double[] valIm;

    private ComplexLdl(int n, int[] order, double[] pivRe, double[] pivIm, int[] colStart, int[] colRows,
                       double[] valRe, double[] valIm) {
        this.n = n;
        this.order = order;
        this.pivRe = pivRe;
        this.pivIm = pivIm;
        this.colStart = colStart;
        this.colRows = colRows;
        this.valRe = valRe;
        this.valIm = valIm;
    }

    public static Builder builder(int n) {
        return new Builder(n);
    }

    public int size() {
        return n;
    }

    public int nonZeros() {
        return colRows.length;
    }

    /** Solves {@code A·x = b} in place: on return ({@code re}, {@code im}) hold {@code x}. */
    public void solve(double[] re, double[] im) {
        // Forward: L·y = b
        for (int k = 0; k < n; k++) {
            int p = order[k];
            double br = re[p];
            double bi = im[p];
            if (br != 0.0 || bi != 0.0) {
                for (int e = colStart[k], end = colStart[k + 1]; e < end; e++) {
                    int r = colRows[e];
                    re[r] -= valRe[e] * br - valIm[e] * bi;
                    im[r] -= valRe[e] * bi + valIm[e] * br;
                }
            }
        }
        // Diagonal: D·z = y
        for (int k = 0; k < n; k++) {
            int p = order[k];
            double dr = pivRe[k];
            double di = pivIm[k];
            double den = dr * dr + di * di;
            double xr = re[p];
            double xi = im[p];
            re[p] = (xr * dr + xi * di) / den;
            im[p] = (xi * dr - xr * di) / den;
        }
        // Backward: Lᵀ·x = z
        for (int k = n - 1; k >= 0; k--) {
            int p = order[k];
            double sr = re[p];
            double si = im[p];
            for (int e = colStart[k], end = colStart[k + 1]; e < end; e++) {
                int r = colRows[e];
                sr -= valRe[e] * re[r] - valIm[e] * im[r];
                si -= valRe[e] * im[r] + valIm[e] * re[r];
            }
            re[p] = sr;
            im[p] = si;
        }
    }

    /** Accumulates matrix entries, then factorises. */
    public static final class Builder {
        private final int n;
        private final double[] diagRe;
        private final double[] diagIm;
        private final Row[] off;

        private Builder(int n) {
            this.n = n;
            this.diagRe = new double[n];
            this.diagIm = new double[n];
            this.off = new Row[n];
            for (int i = 0; i < n; i++) {
                off[i] = new Row();
            }
        }

        public Builder addDiagonal(int i, double re, double im) {
            diagRe[i] += re;
            diagIm[i] += im;
            return this;
        }

        /** Adds ({@code re}, {@code im}) at (i, j) and (j, i). For i == j adds to the diagonal once. */
        public Builder addSymmetric(int i, int j, double re, double im) {
            if (i == j) {
                addDiagonal(i, re, im);
            } else {
                off[i].add(j, re, im);
                off[j].add(i, re, im);
            }
            return this;
        }

        /**
         * Factorises the accumulated matrix. Consumes the builder.
         *
         * @throws IllegalStateException on a zero or non-finite pivot (a part of the network with no path to the
         *                               reference node)
         */
        public ComplexLdl factor() {
            int[] order = new int[n];
            double[] pivRe = new double[n];
            double[] pivIm = new double[n];
            int[] colStart = new int[n + 1];
            IntArray rows = new IntArray(n * 2);
            DoubleArray vRe = new DoubleArray(n * 2);
            DoubleArray vIm = new DoubleArray(n * 2);
            boolean[] done = new boolean[n];

            LongHeap queue = new LongHeap(Math.max(4, n * 2));
            for (int i = 0; i < n; i++) {
                queue.add(key(off[i].size, i));
            }

            int k = 0;
            while (k < n) {
                long top = queue.remove();
                int p = (int) (top & 0xFFFFFFFFL);
                int degree = (int) (top >>> 32);
                Row rowP = off[p];
                if (done[p] || rowP.size != degree) {
                    continue; // stale queue entry
                }
                double dr = diagRe[p];
                double di = diagIm[p];
                double den = dr * dr + di * di;
                if (!(dr > 0.0) || !(den > 0.0) || !Double.isFinite(den)) {
                    throw new IllegalStateException("Admittance matrix is singular at index " + p
                            + " (pivot " + dr + " + j" + di + ")");
                }
                // 1/d
                double ir = dr / den;
                double ii = -di / den;

                int[] nb = Arrays.copyOf(rowP.idx, rowP.size);
                double[] ar = Arrays.copyOf(rowP.re, rowP.size);
                double[] ai = Arrays.copyOf(rowP.im, rowP.size);

                order[k] = p;
                pivRe[k] = dr;
                pivIm[k] = di;
                colStart[k] = rows.size;
                // l_t = a_t / d
                double[] lr = new double[nb.length];
                double[] li = new double[nb.length];
                for (int t = 0; t < nb.length; t++) {
                    lr[t] = ar[t] * ir - ai[t] * ii;
                    li[t] = ar[t] * ii + ai[t] * ir;
                    rows.add(nb[t]);
                    vRe.add(lr[t]);
                    vIm.add(li[t]);
                }

                // Schur complement: A_ij -= a_i · a_j / d = l_i · a_j
                for (int t = 0; t < nb.length; t++) {
                    int i = nb[t];
                    Row rowI = off[i];
                    rowI.remove(p);
                    diagRe[i] -= lr[t] * ar[t] - li[t] * ai[t];
                    diagIm[i] -= lr[t] * ai[t] + li[t] * ar[t];
                    for (int u = t + 1; u < nb.length; u++) {
                        int j = nb[u];
                        double dRe = -(lr[t] * ar[u] - li[t] * ai[u]);
                        double dIm = -(lr[t] * ai[u] + li[t] * ar[u]);
                        rowI.add(j, dRe, dIm);
                        off[j].add(i, dRe, dIm);
                    }
                }
                rowP.size = 0;
                done[p] = true;
                for (int i : nb) {
                    queue.add(key(off[i].size, i));
                }
                k++;
            }
            colStart[n] = rows.size;
            return new ComplexLdl(n, order, pivRe, pivIm, colStart, rows.toArray(), vRe.toArray(), vIm.toArray());
        }

        private static long key(int degree, int index) {
            return ((long) degree << 32) | (index & 0xFFFFFFFFL);
        }
    }

    private static final class Row {
        int[] idx = new int[4];
        double[] re = new double[4];
        double[] im = new double[4];
        int size;

        void add(int j, double vr, double vi) {
            int at = Arrays.binarySearch(idx, 0, size, j);
            if (at >= 0) {
                re[at] += vr;
                im[at] += vi;
                return;
            }
            at = -at - 1;
            if (size == idx.length) {
                idx = Arrays.copyOf(idx, size * 2);
                re = Arrays.copyOf(re, size * 2);
                im = Arrays.copyOf(im, size * 2);
            }
            System.arraycopy(idx, at, idx, at + 1, size - at);
            System.arraycopy(re, at, re, at + 1, size - at);
            System.arraycopy(im, at, im, at + 1, size - at);
            idx[at] = j;
            re[at] = vr;
            im[at] = vi;
            size++;
        }

        void remove(int j) {
            int at = Arrays.binarySearch(idx, 0, size, j);
            if (at >= 0) {
                System.arraycopy(idx, at + 1, idx, at, size - at - 1);
                System.arraycopy(re, at + 1, re, at, size - at - 1);
                System.arraycopy(im, at + 1, im, at, size - at - 1);
                size--;
            }
        }
    }

    private static final class LongHeap {
        long[] data;
        int size;

        LongHeap(int capacity) {
            data = new long[capacity];
        }

        void add(long v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, size * 2);
            }
            int i = size++;
            while (i > 0) {
                int parent = (i - 1) >>> 1;
                if (data[parent] <= v) {
                    break;
                }
                data[i] = data[parent];
                i = parent;
            }
            data[i] = v;
        }

        long remove() {
            long top = data[0];
            long last = data[--size];
            int i = 0;
            int half = size >>> 1;
            while (i < half) {
                int c = 2 * i + 1;
                if (c + 1 < size && data[c + 1] < data[c]) {
                    c++;
                }
                if (last <= data[c]) {
                    break;
                }
                data[i] = data[c];
                i = c;
            }
            if (size > 0) {
                data[i] = last;
            }
            return top;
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
