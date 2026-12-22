package ch.so.agi.terrain.internal;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/** Online sample covariance and a deterministic basis for small directional stacks. */
final class PrincipalComponents {
    private final double[] mean, delta;
    private final double[][] covariance;
    private long count;

    PrincipalComponents(int d) {
        mean = new double[d];
        delta = new double[d];
        covariance = new double[d][d];
    }

    void add(double[] h, int offset) {
        if (Double.isNaN(h[offset])) return; // All lights share one gradient and mask.
        count++;
        for (int j = 0; j < mean.length; j++) {
            delta[j] = h[offset + j] - mean[j];
            mean[j] += delta[j] / count;
        }
        double weight = (count - 1.0) / count;
        for (int j = 0; j < mean.length; j++) {
            double x = weight * delta[j];
            for (int k = 0; k <= j; k++) covariance[j][k] += x * delta[k];
        }
    }

    record Basis(double[] mean, double[][] axes, double[] sigma) {
        double score(double[] h, int offset, int component) {
            if (sigma[component] == 0) return 0;
            double sum = 0;
            for (int i = 0; i < mean.length; i++) sum += (h[offset + i] - mean[i]) * axes[component][i];
            return sum;
        }
    }

    Basis finish() {
        int d = mean.length;
        double[][] a = new double[d][d];
        double[][] vectors = new double[d][d];
        for (int i = 0; i < d; i++) {
            vectors[i][i] = 1;
            for (int j = 0; j <= i; j++) {
                double value = covariance[i][j] / Math.max(1, count - 1);
                a[i][j] = a[j][i] = value;
                covariance[i][j] = covariance[j][i] = value;
            }
        }
        diagonalize(a, vectors);
        var order = IntStream.range(0, d).boxed().sorted(Comparator.comparingDouble(i -> -a[i][i])).toList();
        double[] eigen = new double[d];
        double[][] axes = new double[d][];
        for (int i = 0; i < d; i++) {
            int j = order.get(i);
            eigen[i] = a[j][j];
            axes[i] = vectors[j];
        }
        double tolerance = eigen[0] * 1e-12;
        if (eigen[d - 1] < -tolerance) throw new IllegalArgumentException("Negative PCA variance");
        double[] sigma = new double[d];
        for (int start = 0; start < d && eigen[start] > tolerance;) {
            int end = start + 1;
            while (end < d && eigen[end] > tolerance && eigen[start] - eigen[end] <= tolerance) end++;
            if (end > start + 1) canonicalize(axes, start, end);
            for (int i = start; i < end; i++) {
                double[] v = axes[i];
                double max = 0;
                for (double x : v) max = Math.max(max, Math.abs(x));
                for (double x : v) {
                    if (Math.abs(x) < max - 1e-12) continue;
                    if (x < 0) for (int j = 0; j < d; j++) v[j] = -v[j];
                    break;
                }
                double variance = 0;
                for (int j = 0; j < d; j++) variance += v[j] * dot(v, covariance[j]);
                sigma[i] = Math.sqrt(variance);
            }
            start = end;
        }
        return new Basis(mean, axes, sigma);
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    // Project successive coordinate axes onto the entire tied eigenspace before selecting k.
    private static void canonicalize(double[][] axes, int start, int end) {
        var space = Arrays.copyOfRange(axes, start, end);
        int next = start;
        for (int i = 0; i < axes.length && next < end; i++) {
            double[] v = new double[axes.length];
            for (double[] u : space) for (int j = 0; j < v.length; j++) v[j] += u[i] * u[j];
            for (int pass = 0; pass < 2; pass++) {
                for (int k = start; k < next; k++) {
                    double along = dot(v, axes[k]);
                    for (int j = 0; j < v.length; j++) v[j] -= along * axes[k][j];
                }
            }
            double length = Math.sqrt(dot(v, v));
            if (length <= 1e-12) continue;
            for (int j = 0; j < v.length; j++) v[j] /= length;
            axes[next++] = v;
        }
        if (next != end) throw new IllegalArgumentException("Incomplete PCA eigenspace");
    }

    // Cyclic symmetric Jacobi rotations. Eigenvectors are stored by row.
    private static void diagonalize(double[][] a, double[][] v) {
        int d = a.length;
        for (int sweep = 0; sweep <= 100; sweep++) {
            double off = 0, diagonal = 0;
            for (int i = 0; i < d; i++) {
                diagonal += a[i][i] * a[i][i];
                for (int j = 0; j < i; j++) off += 2 * a[i][j] * a[i][j];
            }
            if (off <= 1e-28 * (diagonal + off)) return;
            if (sweep == 100) throw new IllegalArgumentException("PCA did not converge");
            for (int p = 0; p < d; p++) for (int q = p + 1; q < d; q++) {
                double b = a[p][q];
                if (b == 0) continue;
                double r = (a[q][q] - a[p][p]) / (2 * b);
                double t = Math.copySign(1 / (Math.abs(r) + Math.hypot(1, r)), r);
                double c = 1 / Math.sqrt(1 + t * t), s = c * t;
                a[p][p] -= t * b;
                a[q][q] += t * b;
                a[p][q] = a[q][p] = 0;
                for (int j = 0; j < d; j++) {
                    if (j != p && j != q) {
                        double x = a[p][j], y = a[q][j];
                        a[p][j] = a[j][p] = c * x - s * y;
                        a[q][j] = a[j][q] = s * x + c * y;
                    }
                    double x = v[p][j], y = v[q][j];
                    v[p][j] = c * x - s * y;
                    v[q][j] = s * x + c * y;
                }
            }
        }
    }
}
