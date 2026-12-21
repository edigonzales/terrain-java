package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import ch.so.agi.terrain.measurement.Measurement.Point;
import java.io.InterruptedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;

/** Clockwise from NE. Code 1 << k points to neighbour k. */
final class D8 {
    private static final int[] DX = {1,1,1,0,-1,-1,-1,0};
    private static final int[] DY = {-1,0,1,1,1,0,-1,-1};
    private final RasterGrid grid;
    final double[] z;
    private final int width, height;
    private final NoDataEdge edge;
    private final double dx, dy, diagonal;

    D8(RasterGrid grid, double[] values, NoDataEdge edge) {
        this.grid = grid;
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

    // The FIFO retains the topological order, including the terminal cells.
    private int[] order() throws InterruptedIOException {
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
        int[] queue = new int[valid];
        int tail = 0;
        for (int i = 0; i < z.length; i++) {
            check(i);
            if (inflow[i] == 0 && !Double.isNaN(z[i])) queue[tail++] = i;
        }
        for (int head = 0; head < tail; head++) {
            check(head);
            int i = queue[head];
            if (z[i] != 0) {
                int j = downstream(i);
                if (--inflow[j] == 0) queue[tail++] = j;
            }
        }
        if (tail != valid) {
            for (int i = 0; i < z.length; i++) {
                check(i);
                if (inflow[i] > 0) throw new IllegalArgumentException("D8 cycle at " + location(i));
            }
        }
        return queue;
    }

    double[] accumulation(Unit unit, OptionalDouble flowWidth) throws InterruptedIOException {
        return accumulation(order(), unit, flowWidth);
    }

    private double[] accumulation(int[] order, Unit unit, OptionalDouble flowWidth) throws InterruptedIOException {
        double[] total = new double[z.length];
        for (int i = 0; i < z.length; i++) {
            check(i);
            total[i] = Double.isNaN(z[i]) ? Double.NaN : 1;
        }
        double ends = 0;
        for (int k = 0; k < order.length; k++) {
            check(k);
            int i = order[k];
            if (z[i] == 0) ends += total[i];
            else total[downstream(i)] += total[i];
        }
        if (ends != order.length) throw new IllegalStateException("Incomplete D8 accumulation");
        if (unit != Unit.CELLS) {
            double area = finite(dx*dy);
            if (area == 0) throw new IllegalArgumentException("Unrepresentable cell area");
            double breadth = flowWidth.orElse((dx+dy)/2);
            for (int k = 0; k < order.length; k++) {
                check(k);
                int i = order[k];
                double a = finite(total[i]*area);
                if (unit == Unit.M) a = finite(a/breadth);
                if (a == 0) throw new IllegalArgumentException("Unrepresentable contribution at " + location(i));
                total[i] = a;
            }
        }
        return total;
    }

    double[] watershed(List<Point> points, Snap snap, List<Outlet> outlets) throws InterruptedIOException {
        int[] order = order();
        double[] ids = snap == null ? new double[z.length] : accumulation(order, Unit.M2, OptionalDouble.empty());
        for (Point point : points) {
            check(outlets.size());
            int x = grid.column(point.x()), y = grid.row(point.y());
            if (x < 0 || y < 0) throw new IllegalArgumentException("Outlet " + outlets.size() + " outside source");
            if (snap != null) {
                outlets.add(nearest(point, x, y, snap, ids, outlets.size()));
            } else {
                if (Double.isNaN(z[y*width+x])) {
                    throw new IllegalArgumentException("Outlet " + outlets.size() + " on a gap at " + location(y*width+x));
                }
                outlets.add(new Outlet(point, x, y, 0));
            }
        }
        // All searches are finished. Reuse the area array for the final labels.
        for (int i = 0; i < ids.length; i++) {
            check(i);
            ids[i] = Double.isNaN(z[i]) ? Double.NaN : -1;
        }
        for (int id = 0; id < outlets.size(); id++) {
            check(id);
            var outlet = outlets.get(id);
            int i = outlet.row()*width+outlet.column();
            if (ids[i] >= 0) {
                throw new IllegalArgumentException("Outlets " + (int) ids[i] + " and " + id + " coincide at " + location(i));
            }
            ids[i] = id;
        }
        for (int k = order.length-1; k >= 0; k--) {
            check(k);
            int i = order[k];
            if (ids[i] < 0 && z[i] != 0) ids[i] = ids[downstream(i)];
        }
        return ids;
    }

    private Outlet nearest(Point p, int x, int y, Snap snap, double[] area, int id) throws InterruptedIOException {
        double radius = snap.distanceMetres();
        // Include the partly covered outer cells, even for a point away from the centre.
        long rx = (long) Math.min(width, radius/dx) + 1;
        long ry = (long) Math.min(height, radius/dy) + 1;
        int best = -1, steps = 0;
        double distance = radius;
        for (int row = (int) Math.max(0, y-ry); row <= Math.min(height-1, y+ry); row++) {
            for (int col = (int) Math.max(0, x-rx); col <= Math.min(width-1, x+rx); col++) {
                check(steps++);
                int i = row*width+col;
                if (!(area[i] >= snap.minAreaM2())) continue;
                double d = Math.hypot(grid.centerX(col)-p.x(), grid.centerY(row)-p.y());
                if (d < distance || d == distance && (best < 0 || area[i] > area[best])) {
                    best = i;
                    distance = d;
                }
            }
        }
        if (best < 0) throw new IllegalArgumentException("No stream within --snap-distance for outlet " + id);
        return new Outlet(p, best%width, best/width, distance);
    }
}
