package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.D8.check;
import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.terrain.hydrology.Hydrology.BreachLimits;
import java.io.InterruptedIOException;
import java.util.Arrays;

/** Priority-Flood from open cells. Equal spill levels are processed in insertion order. */
final class Depressions {
    private final D8 grid;
    private final double[] z, spill;
    private final int[] queue, order, parent;
    private int size, visited;

    Depressions(D8 grid, boolean paths) throws InterruptedIOException {
        this.grid = grid;
        z = grid.z;
        spill = new double[z.length];
        Arrays.fill(spill, Double.NaN);
        queue = new int[z.length];
        order = new int[z.length];
        parent = paths ? new int[z.length] : null;
        int valid = 0;
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (Double.isNaN(z[i])) continue;
            valid++;
            if (grid.open(i)) add(i, z[i], -1);
        }
        for (int step = 0; size > 0; step++) {
            check(step);
            int i = pop();
            for (int k = 0; k < 8; k++) {
                int j = grid.neighbour(i, k);
                if (j >= 0 && !Double.isNaN(z[j]) && Double.isNaN(spill[j])) {
                    add(j, Math.max(spill[i], z[j]), i);
                }
            }
        }
        if (visited != valid) {
            for (int i = 0; i < z.length; i++) {
                check(i);
                if (Double.isNaN(spill[i]) && !Double.isNaN(z[i])) {
                    throw new IllegalArgumentException("No open outlet at " + grid.location(i)
                            + ". Check --nodata-edge barrier or use outlet");
                }
            }
        }
    }

    // Primitive binary heap. Each cell enters once. Reuse its storage for component searches.
    private boolean before(int i, int j) {
        return spill[i] < spill[j] || spill[i] == spill[j] && order[i] < order[j];
    }

    private void add(int i, double level, int from) {
        spill[i] = level;
        order[i] = visited++;
        if (parent != null) parent[i] = from;
        int pos = size++;
        while (pos > 0) {
            int up = (pos-1)/2;
            if (!before(i, queue[up])) break;
            queue[pos] = queue[up];
            pos = up;
        }
        queue[pos] = i;
    }

    private int pop() {
        int first = queue[0], last = queue[--size], pos = 0;
        while (pos < size/2) {
            int child = 2*pos+1;
            if (child+1 < size && before(queue[child+1], queue[child])) child++;
            if (!before(queue[child], last)) break;
            queue[pos] = queue[child];
            pos = child;
        }
        queue[pos] = last;
        return first;
    }

    double[] depth() throws InterruptedIOException {
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (!Double.isNaN(z[i])) spill[i] = finite(spill[i]-z[i]);
        }
        return spill;
    }

    double[] fill(double limit) throws InterruptedIOException {
        if (limit == Double.POSITIVE_INFINITY) return spill;
        // The heap is empty, so insertion order can double as the visited flag.
        for (int start = 0; start < z.length; start++) {
            check(start);
            if (order[start] < 0 || !(spill[start] > z[start])) continue;
            queue[0] = start;
            order[start] = -1;
            int tail = 1;
            double deepest = 0;
            for (int head = 0; head < tail; head++) {
                check(head);
                int i = queue[head];
                deepest = Math.max(deepest, finite(spill[i]-z[i]));
                for (int k = 0; k < 8; k++) {
                    int j = grid.neighbour(i, k);
                    if (j >= 0 && order[j] >= 0 && spill[j] == spill[i] && spill[j] > z[j]) {
                        order[j] = -1;
                        queue[tail++] = j;
                    }
                }
            }
            if (deepest > limit) {
                for (int p = 0; p < tail; p++) {
                    check(p);
                    spill[queue[p]] = z[queue[p]];
                }
            }
        }
        return spill;
    }

    double[] breach(BreachLimits limits) throws InterruptedIOException {
        double[] result = z.clone();
        boolean[] seen = new boolean[z.length];
        for (int start = 0; start < z.length; start++) {
            check(start);
            if (seen[start] || Double.isNaN(z[start])) continue;
            seen[start] = true;
            queue[0] = start;
            int tail = 1, first = start;
            boolean closed = true;
            for (int head = 0; head < tail; head++) {
                check(head);
                int i = queue[head];
                if (grid.open(i)) closed = false;
                if (order[i] < order[first]) first = i;
                for (int k = 0; k < 8; k++) {
                    int j = grid.neighbour(i, k);
                    if (j < 0) continue;
                    if (z[j] < z[i]) closed = false;
                    if (z[i] == z[j] && !seen[j]) {
                        seen[j] = true;
                        queue[tail++] = j;
                    }
                }
            }
            if (closed) cut(first, result, limits);
        }
        return result;
    }

    private void cut(int start, double[] result, BreachLimits limits) throws InterruptedIOException {
        double length = 0;
        int i = start, steps = 0;
        // Test the original profile before changing any cell. Include the first lower cell.
        while (parent[i] >= 0) {
            check(steps);
            int j = parent[i];
            length = finite(length + grid.length(i, j));
            if (length > limits.maxLengthMetres().orElse(Double.POSITIVE_INFINITY)
                    || finite(z[j]-z[start]) > limits.maxDepthMetres().orElse(Double.POSITIVE_INFINITY)) return;
            queue[steps++] = j;
            if (z[j] < z[start]) break;
            i = j;
        }
        for (int p = 0; p < steps; p++) {
            check(p);
            int j = queue[p];
            result[j] = Math.min(result[j], z[start]);
        }
    }
}
