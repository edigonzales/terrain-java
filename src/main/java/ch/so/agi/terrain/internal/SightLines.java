package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.visibility.Visibility.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;

/** Fixed source and search geometry. All buffers belong to the individual request. */
public final class SightLines {
    private final Elevation dem;
    private final RasterGrid grid;
    private final double radius, q, dx, dy;

    public SightLines(ElevationBand band, double radius) throws IOException {
        this(Elevation.survey("DEM", band, CrsCatalog.load()), radius, 0);
    }

    private SightLines(Elevation dem, double radius, double q) {
        Operation.requirePositive(radius, "--radius");
        this.dem = dem;
        grid = dem.grid;
        dx = grid.reference().stepX();
        dy = -grid.reference().stepY();
        this.radius = radius;
        this.q = q;
    }

    public SightLines curved(double earthRadius, double k) {
        Operation.requirePositive(earthRadius, "--earth-radius");
        if (!(k >= 0 && k <= 1)) throw new IllegalArgumentException("--refraction-coefficient must be in [0,1]");
        double correction = finite(0.5 * (1 - k) / earthRadius);
        if (k != 1 && correction == 0) throw new IllegalArgumentException("Unrepresentable curvature");
        return new SightLines(dem, radius, correction);
    }

    private static void checkHeight(double height) {
        if (!(height >= 0 && Double.isFinite(height))) {
            throw new IllegalArgumentException("--target-height must be finite and nonnegative");
        }
    }

    private record Position(double x, double y) {}

    private Position position(Point p) {
        double x = p.x(), y = p.y();
        if (x < grid.centerX(0) || x > grid.centerX(grid.width() - 1)
                || y > grid.centerY(0) || y < grid.centerY(grid.height() - 1)) {
            throw new IllegalArgumentException("Position outside outer cell centres: " + x + "," + y);
        }
        int col = grid.column(x), row = grid.row(y);
        if (x < grid.centerX(col)) col--;
        if (y > grid.centerY(row)) row--;
        double left = grid.centerX(col), top = grid.centerY(row);
        return new Position(x == left ? col : col + (x - left) / (grid.centerX(col + 1) - left),
                y == top ? row : row + (top - y) / (top - grid.centerY(row + 1)));
    }

    private double distance(Position p, double x, double y) {
        return finite(Math.hypot((x - p.x) * dx, (y - p.y) * dy));
    }

    public Sight sight(Observer observer, Point target, double height) throws IOException {
        Elevation.checkInterrupted();
        checkHeight(height);
        var p = position(observer.position());
        var b = position(target);
        double distance = distance(p, b.x, b.y);
        if (distance > radius) return new Sight(State.OUT_OF_RANGE, distance);
        var ray = new SightRay(new Surface(dem), p.x, p.y, observer.heightMetres(), q);
        return new Sight(ray.sight(b.x, b.y, distance, height), distance);
    }

    public List<HorizonPoint> horizon(Observer observer, List<Double> angles) throws IOException {
        Elevation.checkInterrupted();
        var p = position(observer.position());
        if (angles.isEmpty() || angles.size() > Elevation.resultBudget() / 160) {
            throw new IllegalArgumentException("Expected a nonempty list of --azimuths within the heap budget");
        }
        var seen = new HashSet<Double>();
        for (double a : angles) {
            if (!(a >= 0 && a < 360) || !seen.add(a + 0.0)) {
                throw new IllegalArgumentException("Expected distinct --azimuths in [0,360), found " + a);
            }
        }
        var result = new ArrayList<HorizonPoint>(angles.size());
        var ray = new SightRay(new Surface(dem), p.x, p.y, observer.heightMetres(), q);
        for (double a : angles) {
            Elevation.checkInterrupted();
            double radians = Math.toRadians(a);
            double east = a == 0 || a == 180 ? 0 : Math.sin(radians);
            double north = a == 90 || a == 270 ? 0 : Math.cos(radians);
            double e = east * radius, n = north * radius;
            if (a % 90 == 45) {
                e = Math.copySign(radius / Math.sqrt(2), east);
                n = Math.copySign(radius / Math.sqrt(2), north);
            }
            double x = finite(p.x + e / dx), y = finite(p.y - n / dy);
            if (x < 0 || y < 0 || x > grid.width() - 1 || y > grid.height() - 1) {
                result.add(new HorizonPoint(a, Double.NaN, Double.NaN));
            } else {
                if (x == p.x && y == p.y) throw new IllegalArgumentException("Unrepresentable --radius");
                result.add(ray.horizon(a, x, y, radius));
            }
        }
        return List.copyOf(result);
    }

    public RasterSamples raster(List<Observer> observers, Window window, double height, boolean cumulative)
            throws IOException {
        return new Viewshed(observers, window, height, cumulative).compute(window, null, 1);
    }

    public void writeRaster(TerrainOutput output, List<Observer> observers, Window window, double height,
            boolean cumulative) throws IOException {
        if (output.writer().overview() != RasterWriter.Overview.NEAREST) {
            throw new IllegalArgumentException("Visibility requires --overview nearest");
        }
        double marker = output.noData().orElse(Double.NaN);
        if (marker == -1 || marker >= 0 && marker <= observers.size() && marker == Math.rint(marker)) {
            throw new IllegalArgumentException("--nodata collides with a visibility class or count");
        }
        new Viewshed(observers, window, height, cumulative).write(output, window);
    }

    private record Site(Position point, double eye) {}

    private final class Viewshed extends Calculation {
        private final List<Site> sites = new ArrayList<>();
        private final double height;
        private final String name;

        Viewshed(List<Observer> observers, Window window, double height, boolean cumulative) {
            dem.checkWindow(window);
            checkHeight(height);
            this.height = height;
            name = cumulative ? "visible_observers" : "visibility";
            if (observers.isEmpty() || observers.size() > Elevation.resultBudget() / 192) {
                throw new IllegalArgumentException("Expected --observers within the heap budget");
            }
            var seen = new HashSet<Position>();
            for (Observer observer : observers) {
                var point = position(observer.position());
                if (!seen.add(point)) throw new IllegalArgumentException("Duplicate --observers position");
                sites.add(new Site(point, observer.heightMetres()));
            }
        }

        @Override RasterMetadata outputMetadata(Window window, double marker) throws IOException {
            return RasterMetadata.numeric(dem.horizontal(window), SampleType.Float64,
                    OptionalDouble.of(marker), Operation.bands("1", name));
        }

        @Override RasterSamples calculate(Window window, ExecutorService pool, int workers)
                throws IOException, InterruptedException {
            long cells = (long) window.width() * window.height();
            int threads = Math.min(workers, window.height());
            long budget = Runtime.getRuntime().maxMemory() / 2 - 192L * sites.size();
            if (cells > Integer.MAX_VALUE - 8 || cells > (budget - threads * Elevation.BLOCK_BUDGET) / Double.BYTES) {
                throw new IllegalArgumentException("Visibility output of " + cells
                        + " cells exceeds heap budget, reduce --window, --tile or --threads");
            }
            var result = new RasterSamples(SampleType.Float64, (int) cells);
            var values = result.doubles();
            Arrays.fill(values, -1);
            long available = (budget - cells * Double.BYTES) / dem.bytesPerCell();
            for (var site : sites) {
                checkInterrupted();
                var p = site.point;
                double nearX = Math.clamp(p.x, window.column(), window.right() - 1);
                double nearY = Math.clamp(p.y, window.row(), window.bottom() - 1);
                if (distance(p, nearX, nearY) > radius) continue;
                Window input = support(window, p);
                long size = (long) input.width() * input.height();
                var shared = size <= Math.min(available, Integer.MAX_VALUE - 8)
                        ? new Surface(dem, input) : null;
                rows(pool, threads, window.row(), window.bottom(), (from, to) -> {
                    var surface = shared != null ? shared : new Surface(dem);
                    var ray = new SightRay(surface, p.x, p.y, site.eye, q);
                    for (int y = from; y < to; y++) {
                        checkInterrupted();
                        int i = (y - window.row()) * window.width();
                        for (int x = window.column(); x < window.right(); x++, i++) {
                            if (Double.isNaN(values[i])) continue;
                            double d = distance(p, x, y);
                            if (d > radius) continue;
                            State state = ray.sight(x, y, d, height);
                            values[i] = state == State.UNKNOWN ? Double.NaN
                                    : Math.max(0, values[i]) + (state == State.VISIBLE ? 1 : 0);
                        }
                    }
                });
            }
            return result;
        }

        // Every segment lies inside the box enclosing observer and reachable targets.
        private Window support(Window w, Position p) {
            int left = (int) Math.min(p.x, Math.max(w.column(), p.x - radius / dx));
            int top = (int) Math.min(p.y, Math.max(w.row(), p.y - radius / dy));
            int right = (int) Math.ceil(Math.max(p.x, Math.min(w.right() - 1, p.x + radius / dx)));
            int bottom = (int) Math.ceil(Math.max(p.y, Math.min(w.bottom() - 1, p.y + radius / dy)));
            return new Window(left, top, right - left + 1, bottom - top + 1);
        }
    }
}
