package io.github.grumpydrago.kilovolt.sim.solver;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SparseLdlTest {

    @Test
    void matchesDenseSolveOnRandomSpdMatrices() {
        Random rnd = new Random(42);
        for (int trial = 0; trial < 20; trial++) {
            int n = 5 + rnd.nextInt(60);
            double[][] dense = new double[n][n];
            SparseLdl.Builder builder = SparseLdl.builder(n);
            // Random weighted graph Laplacian plus a positive diagonal -> SPD, like a grounded network.
            for (int e = 0; e < n * 2; e++) {
                int i = rnd.nextInt(n);
                int j = rnd.nextInt(n);
                if (i == j) {
                    continue;
                }
                double g = 0.1 + rnd.nextDouble() * 10;
                dense[i][i] += g;
                dense[j][j] += g;
                dense[i][j] -= g;
                dense[j][i] -= g;
                builder.addDiagonal(i, g).addDiagonal(j, g).addSymmetric(i, j, -g);
            }
            for (int i = 0; i < n; i++) {
                double g = 0.01 + rnd.nextDouble();
                dense[i][i] += g;
                builder.addDiagonal(i, g);
            }
            double[] b = new double[n];
            for (int i = 0; i < n; i++) {
                b[i] = rnd.nextDouble() * 100 - 50;
            }
            double[] expected = gauss(dense, b.clone());
            double[] actual = b.clone();
            builder.factor().solve(actual);
            for (int i = 0; i < n; i++) {
                assertEquals(expected[i], actual[i], 1e-8 * Math.max(1, Math.abs(expected[i])), "trial " + trial);
            }
        }
    }

    @Test
    void chainHasNoFillIn() {
        int n = 1000;
        SparseLdl.Builder builder = SparseLdl.builder(n);
        for (int i = 0; i + 1 < n; i++) {
            builder.addDiagonal(i, 1).addDiagonal(i + 1, 1).addSymmetric(i, i + 1, -1);
        }
        builder.addDiagonal(0, 1); // grounded at one end
        SparseLdl ldl = builder.factor();
        assertEquals(n - 1, ldl.nonZeros());
    }

    @Test
    void emptyMatrix() {
        SparseLdl ldl = SparseLdl.builder(0).factor();
        ldl.solve(new double[0]);
        assertEquals(0, ldl.size());
    }

    @Test
    void floatingNetworkIsRejected() {
        // Two nodes joined by a resistor but not connected to any reference: singular.
        SparseLdl.Builder builder = SparseLdl.builder(2)
                .addDiagonal(0, 1).addDiagonal(1, 1).addSymmetric(0, 1, -1);
        assertThrows(IllegalStateException.class, builder::factor);
    }

    private static double[] gauss(double[][] a, double[] b) {
        int n = b.length;
        double[][] m = new double[n][];
        for (int i = 0; i < n; i++) {
            m[i] = a[i].clone();
        }
        for (int c = 0; c < n; c++) {
            int p = c;
            for (int r = c + 1; r < n; r++) {
                if (Math.abs(m[r][c]) > Math.abs(m[p][c])) {
                    p = r;
                }
            }
            double[] tmp = m[c];
            m[c] = m[p];
            m[p] = tmp;
            double tb = b[c];
            b[c] = b[p];
            b[p] = tb;
            for (int r = c + 1; r < n; r++) {
                double f = m[r][c] / m[c][c];
                for (int k = c; k < n; k++) {
                    m[r][k] -= f * m[c][k];
                }
                b[r] -= f * b[c];
            }
        }
        double[] x = new double[n];
        for (int r = n - 1; r >= 0; r--) {
            double s = b[r];
            for (int k = r + 1; k < n; k++) {
                s -= m[r][k] * x[k];
            }
            x[r] = s / m[r][r];
        }
        return x;
    }
}
