package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.terrain.measurement.Measurement.Contour;
import ch.so.agi.terrain.measurement.Measurement.Point;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** One undirected graph per level. Shared edges have the same key across blocks. */
final class Contours {
    private final RasterGrid grid;
    private final double interval, base;
    private final TreeMap<Long, TreeMap<Key, Node>> levels = new TreeMap<>();
    // Includes both endpoints, neighbours, maps and the worst case of one output line per edge.
    private long remaining = Math.min(Integer.MAX_VALUE - 9, Elevation.resultBudget() / 1024);

    Contours(RasterGrid grid, double interval, double base) {
        if (!(interval > 0 && Double.isFinite(interval)) || !Double.isFinite(base)) {
            throw new IllegalArgumentException("Expected positive finite --interval and finite --base");
        }
        this.grid = grid;
        this.interval = interval;
        this.base = base;
    }

    private static IllegalArgumentException tooDense() {
        return new IllegalArgumentException("Contour levels too dense or result too large, increase --interval or reduce --bounds");
    }

    private double level(long k) {
        return Math.fma(k, interval, base);
    }

    // First representable level strictly above z. Correct rounding in the inverse calculation.
    private long first(double z) {
        double index = (z - base) / interval;
        if (!(Math.abs(index) < 0x1.0p53 - 2)) throw tooDense();
        long k = (long) Math.floor(index) + 1;
        while (level(k) <= z) {
            if (!(level(k + 1) > level(k))) throw tooDense();
            k++;
        }
        while (level(k - 1) > z) {
            if (!(level(k - 2) < level(k - 1))) throw tooDense();
            k--;
        }
        if (!(level(k) > level(k - 1)) || level(k - 1) == level(k - 2)) throw tooDense();
        return k;
    }

    void rectangle(int col, int row, double nw, double ne, double se, double sw, double mid)
            throws InterruptedIOException {
        double low = Math.min(Math.min(nw, ne), Math.min(se, sw));
        double high = Math.max(Math.max(nw, ne), Math.max(se, sw));
        if (low == high) return;
        long start = first(low);
        if (level(start) > high) return;
        long stop = first(high);
        if (stop - start - 1 > remaining) throw tooDense();
        long id = 2 * ((long) row * grid.width() + col);
        long south = id + 2L * grid.width();
        double x = grid.centerX(col), y = grid.centerY(row);
        double east = grid.centerX(col + 1), bottom = grid.centerY(row + 1);
        var a = new Vertex(id, x, y, nw);
        var b = new Vertex(id + 2, east, y, ne);
        var c = new Vertex(south + 2, east, bottom, se);
        var d = new Vertex(south, x, bottom, sw);
        var m = new Vertex(id + 1, x + (east - x) / 2, y + (bottom - y) / 2, mid);
        for (long k = start; k < stop; k++) {
            Elevation.checkInterrupted();
            double z = level(k);
            if (!(z > level(k - 1))) throw tooDense();
            triangle(k, z, a, b, m);
            triangle(k, z, b, c, m);
            triangle(k, z, c, d, m);
            triangle(k, z, d, a, m);
        }
    }

    private record Vertex(long id, double x, double y, double z) {}

    private record Key(long first, long second) implements Comparable<Key> {
        @Override public int compareTo(Key other) {
            int order = Long.compare(first, other.first);
            return order != 0 ? order : Long.compare(second, other.second);
        }
    }

    private static final class Node {
        final Key key;
        final Point point;
        final List<Node> neighbours = new ArrayList<>(2);
        boolean through;

        Node(Key key, Point point) {
            this.key = key;
            this.point = point;
        }
    }

    private void triangle(long k, double z, Vertex a, Vertex b, Vertex c) {
        if ((a.z < z) == (b.z < z)) {
            if ((a.z < z) != (c.z < z)) segment(k, z, c, a, b);
        } else if ((a.z < z) == (c.z < z)) {
            segment(k, z, b, c, a);
        } else {
            segment(k, z, a, b, c);
        }
    }

    // a lies on the opposite side of the level from b and c.
    private void segment(long k, double z, Vertex a, Vertex b, Vertex c) {
        if (a.z == z) return; // point contact
        var graph = levels.computeIfAbsent(k, ignored -> new TreeMap<>());
        Node u = crossing(graph, z, a, b), v = crossing(graph, z, a, c);
        if (u.neighbours.contains(v)) return;
        if (--remaining < 0) throw tooDense();
        if (u.point.equals(v.point)) return;
        u.neighbours.add(v);
        v.neighbours.add(u);
    }

    private static Node crossing(TreeMap<Key, Node> graph, double z, Vertex a, Vertex b) {
        if (b.z == z) return graph.computeIfAbsent(new Key(b.id, b.id), key -> new Node(key, new Point(b.x, b.y)));
        if (a.id > b.id) return crossing(graph, z, b, a);
        return graph.computeIfAbsent(new Key(a.id, b.id), key -> {
            double t = finite(z - a.z) / finite(b.z - a.z);
            return new Node(key, new Point(Math.fma(t, b.x - a.x, a.x), Math.fma(t, b.y - a.y, a.y)));
        });
    }

    List<Contour> trace() throws InterruptedIOException {
        var result = new ArrayList<Contour>();
        for (var entry : levels.entrySet()) {
            double z = level(entry.getKey());
            var nodes = entry.getValue().values();
            for (Node node : nodes) {
                Elevation.checkInterrupted();
                node.through = node.neighbours.size() == 2;
                node.neighbours.sort(Comparator.comparing(n -> n.key));
            }
            for (Node node : nodes) if (!node.through) follow(node, z, result);
            for (Node node : nodes) follow(node, z, result);
        }
        return List.copyOf(result);
    }

    private static void follow(Node start, double level, List<Contour> result) throws InterruptedIOException {
        while (!start.neighbours.isEmpty()) {
            var points = new ArrayList<Point>();
            Node node = start;
            points.add(node.point);
            do {
                Elevation.checkInterrupted();
                Node next = node.neighbours.removeFirst();
                next.neighbours.remove(node);
                points.add(next.point);
                node = next;
            } while (node.through && node != start);
            result.add(new Contour(level, points));
        }
    }
}
