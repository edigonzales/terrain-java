package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.measurement.Measurement.Interpolation;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.measurement.Measurement.Station;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Ordered sampling with one cached support block. */
public final class Profile {
    private final Elevation dem;
    private final boolean bilinear;
    private Window window;
    private Elevation.Block block;

    private Profile(ElevationBand band, Interpolation interpolation) throws IOException {
        dem = Elevation.survey("DEM", band, CrsCatalog.load());
        bilinear = interpolation == Interpolation.BILINEAR;
    }

    public static List<Station> sample(ElevationBand band, List<Point> line, double spacing,
            Interpolation interpolation) throws IOException {
        if (line.size() < 2) throw new IllegalArgumentException("Expected --line with at least two points");
        if (interpolation == null) throw new IllegalArgumentException("Missing interpolation method");
        if (!(spacing > 0 && Double.isFinite(spacing))) {
            throw new IllegalArgumentException("Expected positive finite --spacing");
        }
        // Allow for station objects, both lists and the cached support block.
        long limit = Math.min(Integer.MAX_VALUE - 8, Elevation.resultBudget() / 80);
        double length = 0;
        Point previous = null;
        for (var p : line) {
            Elevation.checkInterrupted();
            if (previous != null) length = advance(length, previous, p);
            previous = p;
        }
        if (length / spacing + line.size() > limit) {
            throw new IllegalArgumentException("Profile too large, increase --spacing or shorten --line");
        }

        var profile = new Profile(band, interpolation);
        var result = new ArrayList<Station>();
        var vertices = line.iterator();
        Point a = vertices.next();
        double start = 0;
        result.add(profile.at(0, a.x(), a.y()));
        long k = 1;
        while (vertices.hasNext()) {
            Point b = vertices.next();
            double end = advance(start, a, b);
            while (k * spacing < end) {
                double distance = k++ * spacing;
                double t = (distance - start) / (end - start);
                result.add(profile.at(distance, Math.fma(t, b.x() - a.x(), a.x()), Math.fma(t, b.y() - a.y(), a.y())));
            }
            if (k * spacing == end) k++;
            result.add(profile.at(end, b.x(), b.y()));
            start = end;
            a = b;
        }
        Elevation.checkInterrupted();
        return List.copyOf(result);
    }

    private static double advance(double start, Point a, Point b) {
        double end = start + Math.hypot(b.x() - a.x(), b.y() - a.y());
        if (!(end > start && Double.isFinite(end))) {
            throw new IllegalArgumentException("--line requires distinct neighbours and finite, increasing distances");
        }
        return end;
    }

    private Station at(double distance, double x, double y) throws IOException {
        Elevation.checkInterrupted();
        return new Station(distance, x, y, height(x, y));
    }

    private double height(double x, double y) throws IOException {
        var grid = dem.grid;
        int col = grid.column(x), row = grid.row(y);
        if (col < 0 || row < 0) return Double.NaN;
        double u = 0, v = 0;
        if (bilinear) {
            if (x < grid.centerX(col)) col--;
            if (y > grid.centerY(row)) row--;
            if (col < 0 || row < 0 || x > grid.centerX(grid.width() - 1) || y < grid.centerY(grid.height() - 1)) {
                return Double.NaN;
            }
            double left = grid.centerX(col), top = grid.centerY(row);
            if (x != left) u = (x - left) / (grid.centerX(col + 1) - left);
            if (y != top) v = (top - y) / (top - grid.centerY(row + 1));
        }
        int west = col / 256 * 256, north = row / 256 * 256;
        if (window == null || west != window.column() || north != window.row()) {
            int size = bilinear ? 257 : 256;
            window = new Window(west, north, Math.min(size, grid.width() - west), Math.min(size, grid.height() - north));
            block = dem.read(window);
        }
        int index = (row - north) * window.width() + col - west;
        double upper = across(index, u);
        return v == 0 ? upper : mix(upper, across(index + window.width(), u), v);
    }

    private double across(int i, double u) {
        double left = block.sample(i);
        return u == 0 ? left : mix(left, block.sample(i + 1), u);
    }

    private static double mix(double a, double b, double t) {
        if (Double.isNaN(a) || Double.isNaN(b)) return Double.NaN;
        return finite((1 - t) * a + t * b);
    }
}
