package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import java.io.InterruptedIOException;
import java.util.Arrays;

/** Clockwise from NE. Code 1 << k points to neighbour k. */
final class D8 {
    private static final int[] DX = {1,1,1,0,-1,-1,-1,0};
    private static final int[] DY = {-1,0,1,1,1,0,-1,-1};
    final double[] z;
    private final int width, height;
    private final NoDataEdge edge;
    private final double dx, dy, diagonal;

    D8(RasterGrid grid, double[] values, NoDataEdge edge) {
        width = grid.width();
        height = grid.height();
        dx = grid.reference().stepX();
        dy = -grid.reference().stepY();
        diagonal = finite(Math.hypot(dx, dy));
        z = values;
        this.edge = edge;
    }

    static void check(int step) throws InterruptedIOException {
        if ((step & 4095) == 0) Elevation.checkInterrupted();
    }

    String location(int i) {
        return "column " + i%width + ", row " + i/width;
    }

    int neighbour(int i, int k) {
        int x = i%width + DX[k], y = i/width + DY[k];
        return x < 0 || x >= width || y < 0 || y >= height ? -1 : y*width+x;
    }

    boolean open(int i) {
        if (i < width || i >= z.length-width || i%width == 0 || i%width == width-1) return true;
        if (edge == NoDataEdge.OUTLET) {
            for (int k = 0; k < 8; k++) if (Double.isNaN(z[neighbour(i, k)])) return true;
        }
        return false;
    }

    double length(int i, int j) {
        if (i/width == j/width) return dx;
        return i%width == j%width ? dy : diagonal;
    }

    double[] directions(Flats flats) throws InterruptedIOException {
        double[] codes = new double[z.length];
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (Double.isNaN(z[i])) {
                codes[i] = Double.NaN;
                continue;
            }
            double best = 0;
            for (int k = 0; k < 8; k++) {
                int j = neighbour(i, k);
                if (j < 0 || !(z[j] < z[i])) continue;
                double slope = finite((z[i]-z[j]) / length(i, j));
                if (slope == 0) throw new IllegalArgumentException("Unrepresentable slope at " + location(i));
                if (slope > best) {
                    best = slope;
                    codes[i] = 1 << k;
                }
            }
        }
        if (flats == Flats.ROUTE) route(codes);
        return codes;
    }

    // Separate the distance search from tie-breaking so queue order cannot choose a direction.
    private void route(double[] codes) throws InterruptedIOException {
        int[] distance = new int[z.length], queue = new int[z.length];
        Arrays.fill(distance, -1);
        int tail = 0;
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (!Double.isNaN(z[i]) && (codes[i] > 0 || open(i))) {
                distance[i] = 0;
                queue[tail++] = i;
            }
        }
        for (int head = 0; head < tail; head++) {
            check(head);
            int i = queue[head];
            for (int k = 0; k < 8; k++) {
                int j = neighbour(i, k);
                if (j >= 0 && distance[j] < 0 && z[j] == z[i]) {
                    distance[j] = distance[i]+1;
                    queue[tail++] = j;
                }
            }
        }
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (distance[i] <= 0) continue;
            for (int k = 0; k < 8; k++) {
                int j = neighbour(i, k);
                if (j >= 0 && distance[j] == distance[i]-1 && z[j] == z[i]) {
                    codes[i] = 1 << k;
                    break;
                }
            }
        }
    }

    private static boolean code(double value) {
        return value >= 0 && value <= 128 && value == (int) value && Integer.bitCount((int) value) <= 1;
    }

    static void checkMarker(double marker) {
        if (code(marker)) throw new IllegalArgumentException("NoData marker conflicts with D8 code " + marker);
    }

    private int downstream(int i) {
        return neighbour(i, Integer.numberOfTrailingZeros((int) z[i]));
    }

    double[] accumulation(Unit unit) throws InterruptedIOException {
        byte[] inflow = new byte[z.length];
        int valid = 0;
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (Double.isNaN(z[i])) continue;
            valid++;
            if (z[i] == 0) continue;
            int j = code(z[i]) ? downstream(i) : -1;
            if (j < 0 || Double.isNaN(z[j])) {
                throw new IllegalArgumentException("Invalid D8 code or destination for " + z[i] + " at " + location(i));
            }
            inflow[j]++;
        }
        double[] total = new double[z.length];
        int[] queue = new int[z.length];
        int tail = 0;
        for (int i = 0; i < z.length; i++) {
            check(i);
            total[i] = Double.isNaN(z[i]) ? Double.NaN : 1;
            if (inflow[i] == 0 && !Double.isNaN(z[i])) queue[tail++] = i;
        }
        double ends = 0;
        for (int head = 0; head < tail; head++) {
            check(head);
            int i = queue[head];
            if (z[i] == 0) {
                ends += total[i];
            } else {
                int j = downstream(i);
                total[j] += total[i];
                if (--inflow[j] == 0) queue[tail++] = j;
            }
        }
        if (tail != valid) {
            for (int i = 0; i < z.length; i++) {
                check(i);
                if (inflow[i] > 0) throw new IllegalArgumentException("D8 cycle at " + location(i));
            }
        }
        if (ends != valid) throw new IllegalStateException("Incomplete D8 accumulation");
        if (unit == Unit.M2) {
            double area = finite(dx*dy);
            if (area == 0) throw new IllegalArgumentException("Unrepresentable cell area");
            for (int i = 0; i < total.length; i++) {
                check(i);
                if (!Double.isNaN(total[i])) total[i] = finite(total[i]*area);
            }
        }
        return total;
    }
}
