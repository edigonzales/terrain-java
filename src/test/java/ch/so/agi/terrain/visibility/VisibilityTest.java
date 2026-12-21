package ch.so.agi.terrain.visibility;

import static ch.so.agi.terrain.visibility.Visibility.State.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.visibility.Visibility.*;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisibilityTest {
    @TempDir Path dir;
    private int id;

    private RasterReader open(int w, int h, double dx, double dy, DoubleBinaryOperator z) throws IOException {
        var grid = RasterGrid.of(w, h, -dx / 2, (h - .5) * dy, dx, -dy, GeoKeys.projected(2056, OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(BandMetadata.EMPTY));
        Path path = dir.resolve(++id + ".tif");
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, width, height) -> {
            var data = new RasterSamples(SampleType.Float64, width * height);
            for (int i = 0; i < data.size(); i++) data.doubles()[i] = z.applyAsDouble(
                    grid.centerX(x + i % width), grid.centerY(y + i / width));
            return data;
        });
        return RasterReader.open(path);
    }

    private static final Point ORIGIN = new Point(0, 0);
    private static final Observer GROUND = new Observer(ORIGIN, 0);
    private static final List<Double> EAST = List.of(90.0);

    @Test
    void ridgeTangentAndNearestMaximum() throws IOException {
        try (var dem = open(21, 1, 1, 1, (x, y) -> x == 10 ? 110 : 100)) {
            var view = Visibility.on(dem, 20);
            assertEquals(new HorizonPoint(90, 45, 10), view.horizon(GROUND, EAST).getFirst());
            for (int x = 0; x <= 20; x++) {
                assertEquals(x <= 10 ? VISIBLE : BLOCKED, view.lineOfSight(GROUND, new Point(x, 0)).state());
            }
            Point target = new Point(20, 0);
            for (int h : new int[]{19, 20, 21}) {
                assertEquals(h < 20 ? BLOCKED : VISIBLE, view.lineOfSight(GROUND, target, h).state());
            }
            assertEquals(BLOCKED, view.lineOfSight(GROUND, target, Math.nextDown(20.0)).state());
            assertArrayEquals(new double[10], view.viewshed(GROUND, new Window(11, 0, 10, 1)).doubles());
        }
        try (var dem = open(11, 1, 1, 1, (x, y) -> x == 5 || x == 10 ? x : 0)) {
            assertEquals(new HorizonPoint(90, 45, 5), Visibility.on(dem, 10).horizon(GROUND, EAST).getFirst());
        }
    }

    @Test
    void horizonAtBoundaryAndSignedAngles() throws IOException {
        try (var dem = open(21, 21, 1, 1, (x, y) -> 100)) {
            var view = Visibility.on(dem, 10);
            var centre = new Observer(new Point(10, 10));
            var angles = List.of(270.0, 0.0, 45.0, 90.0, 180.0);
            var sky = view.horizon(centre, angles);
            assertEquals(angles, sky.stream().map(HorizonPoint::azimuthDegrees).toList());
            assertThrows(UnsupportedOperationException.class, sky::clear);
            for (var p : sky) {
                assertEquals(Math.toDegrees(Math.atan(-.17)), p.elevationDegrees(), 1e-9);
                assertEquals(10, p.distanceMetres());
            }
            var edge = view.horizon(GROUND, angles);
            assertTrue(Double.isNaN(edge.getFirst().distanceMetres()));
            assertTrue(Double.isNaN(edge.getLast().elevationDegrees()));
            assertEquals(0, edge.get(1).distanceMetres());
            assertEquals(0, edge.get(1).elevationDegrees());
            assertEquals(317, java.util.Arrays.stream(view.viewshed(centre, new Window(0, 0, 21, 21)).doubles())
                    .filter(d -> d == 1).count());
        }
    }

    @Test
    void diagonalPeakAndFreePositions() throws IOException {
        try (var dem = open(2, 2, 1, 1, (x, y) -> x == y ? 0 : 2)) {
            var view = Visibility.on(dem, 2);
            var end = new Point(1, 1);
            assertEquals(BLOCKED, view.lineOfSight(new Observer(ORIGIN, .75), end, .75).state());
            assertEquals(VISIBLE, view.lineOfSight(new Observer(ORIGIN, 1), end, 1).state());
            assertEquals(BLOCKED, view.lineOfSight(new Observer(new Point(.25, .25), .1), new Point(.75, .75), .1).state());
            assertEquals(VISIBLE, view.lineOfSight(new Observer(new Point(.25, .25), .25), new Point(.75, .75), .25).state());
            var peak = Visibility.on(dem, 1).horizon(new Observer(ORIGIN, .25), List.of(45.0)).getFirst();
            assertEquals(Math.sqrt(.125), peak.distanceMetres(), 1e-9);
            assertEquals(Math.toDegrees(Math.atan(Math.sqrt(2))), peak.elevationDegrees(), 1e-9);
        }
    }

    @Test
    void obliqueTangentsAndCornerCrossings() throws IOException {
        try (var dem = open(11, 11, 1, 1, (x, y) -> 450 + x - 2*y)) {
            var view = Visibility.on(dem, 15);
            for (var eye : List.of(GROUND, new Observer(new Point(10, 10), 0))) {
                for (double value : view.viewshed(eye, new Window(0, 0, 11, 11)).doubles()) assertEquals(1, value);
            }
        }
        try (var dem = open(3, 3, 1, 1, (x, y) -> x == 2 && y == 0 ? -9999 : 0)) {
            var view = Visibility.on(dem, 3);
            assertEquals(VISIBLE, view.lineOfSight(GROUND, new Point(2, 2)).state());
            assertEquals(UNKNOWN, view.lineOfSight(GROUND, new Point(2, 1.99999999)).state());
            assertEquals(VISIBLE, view.lineOfSight(GROUND, new Point(1.99999999, 2)).state());
            assertEquals(0, Visibility.on(dem, Math.sqrt(8)).horizon(GROUND, List.of(45.0))
                    .getFirst().elevationDegrees());
        }
    }

    @Test
    void curvatureBetweenCentres() throws IOException {
        try (var dem = open(9, 1, 1000, 1, (x, y) -> 0)) {
            var flat = Visibility.on(dem, 8000);
            var a = new Observer(ORIGIN, 1);
            var b = new Point(8000, 0);
            var curved = flat.withCurvature(6400000);
            assertEquals(BLOCKED, curved.lineOfSight(a, b, 1).state());
            assertEquals(curved.lineOfSight(a, b, 1), flat.withCurvature(6400000, 0).lineOfSight(a, b, 1));
            assertEquals(VISIBLE, flat.withCurvature(6400000, .25).lineOfSight(a, b, 1).state());
            assertEquals(VISIBLE, flat.lineOfSight(a, b, 1).state());
            assertEquals(flat.horizon(a, EAST), flat.withCurvature(6400000, 1).horizon(a, EAST));
            var h = curved.horizon(a, EAST).getFirst();
            assertEquals(-.032029311117386675, h.elevationDegrees(), 1e-9);
            assertEquals(Math.sqrt(12800000), h.distanceMetres(), 1e-6);
        }
    }

    @Test
    void rectangularPixelsAndExactRadius() throws IOException {
        try (var dem = open(3, 3, 2, 3, (x, y) -> x + 2*y)) {
            var b = new Point(2, 3);
            double radius = Math.sqrt(13);
            var view = Visibility.on(dem, radius);
            assertEquals(new Sight(VISIBLE, radius), view.lineOfSight(GROUND, b));
            assertEquals(OUT_OF_RANGE, Visibility.on(dem, Math.nextDown(radius)).lineOfSight(GROUND, b).state());
            var angle = Math.toDegrees(Math.atan2(2, 3));
            var h = view.horizon(new Observer(ORIGIN, 1), List.of(angle)).getFirst();
            assertEquals(Math.toDegrees(Math.atan2(7, radius)), h.elevationDegrees(), 1e-9);
            assertEquals(radius, h.distanceMetres(), 1e-9);
        }
    }

    @Test
    void unknownOverridesOcclusionButNotRange() throws IOException {
        for (double missing : new double[]{-9999, Double.NaN}) {
            try (var dem = open(8, 3, 1, 1, (x, y) -> x == 5 && y == 0 ? missing : x == 2 ? 6 : 0)) {
                var view = Visibility.on(dem, 6);
                var a = new Observer(ORIGIN);
                assertEquals(BLOCKED, view.lineOfSight(a, new Point(4, 0)).state());
                assertEquals(UNKNOWN, view.lineOfSight(a, new Point(5, 0)).state());
                assertEquals(UNKNOWN, view.lineOfSight(a, new Point(6, 0)).state());
                assertEquals(UNKNOWN, view.lineOfSight(new Observer(new Point(5, 0)), ORIGIN).state());
                assertEquals(OUT_OF_RANGE, view.lineOfSight(a, new Point(7, 0)).state());
                assertTrue(Double.isNaN(view.horizon(a, EAST).getFirst().elevationDegrees()));
                assertEquals(BLOCKED, view.lineOfSight(new Observer(new Point(0, 1)), new Point(6, 1)).state());
                assertEquals(UNKNOWN, view.lineOfSight(new Observer(new Point(0, .99)), new Point(6, .99)).state());
                var b = new Observer(new Point(6, 0));
                assertArrayEquals(new double[]{Double.NaN, Double.NaN, Double.NaN, 1},
                        view.cumulativeViewshed(List.of(a, b), new Window(4, 2, 4, 1)).doubles());
            }
        }
    }

    @Test
    void cumulativeEqualsIndependentSightLinesAndTiledFiles() throws IOException {
        try (var dem = open(79, 65, 1, 1, (x, y) -> x == 36 ? 10 : y == 25 && x > 42 ? -9999 : x % 7)) {
            var a = new Observer(new Point(20.5, 34.75), 3);
            var b = new Observer(new Point(65, 37), 1);
            var w = new Window(23, 7, 53, 49);
            var view = Visibility.on(dem, 33);
            var band = Visibility.on(new ElevationBand(dem, 0), 33);
            var one = view.viewshed(a, w);
            assertArrayEquals(one.doubles(), band.cumulativeViewshed(List.of(a), w, 0).doubles());
            var expected = view.cumulativeViewshed(List.of(a, b), w, 2);
            assertArrayEquals(expected.doubles(), view.cumulativeViewshed(List.of(b, a), w, 2).doubles());
            for (int y = 0; y < w.height(); y += 3) {
                for (int x = 0; x < w.width(); x += 4) {
                    var target = new Point(x + w.column(), 64 - y - w.row());
                    var states = List.of(view.lineOfSight(a, target, 2).state(), view.lineOfSight(b, target, 2).state());
                    double count = states.contains(UNKNOWN) ? Double.NaN
                            : states.stream().allMatch(s -> s == OUT_OF_RANGE) ? -1
                            : states.stream().filter(s -> s == VISIBLE).count();
                    assertEquals(count, expected.value(y*w.width()+x));
                }
            }
            var file = dir.resolve("count.tif");
            var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, true, TiffCompression.DEFLATE,
                    3, 16, 16, RasterWriter.Overview.NEAREST, false);
            view.writeCumulativeViewshed(TerrainOutput.file(file).withThreads(3).withWriter(options).withCogTemp(dir),
                    List.of(a, b), w, 2);
            try (var result = RasterReader.open(file)) {
                assertArrayEquals(expected.doubles(), result.readBand(0, 0, 0, w.width(), w.height()).doubles());
                var m = result.metadata();
                assertEquals(SampleType.Float64, m.sampleType());
                assertEquals("1", m.bands().getFirst().unit().orElseThrow());
                assertEquals("visible_observers", m.bands().getFirst().description().orElseThrow());
                assertTrue(m.geoKeys().verticalEpsg().isEmpty());
                assertEquals(2056, m.geoKeys().horizontalEpsg().orElseThrow());
                assertEquals(23, RasterGrid.from(m).centerX(0));
                assertEquals(57, RasterGrid.from(m).centerY(0));
            }
            assertThrows(IOException.class, () -> view.writeViewshed(a, w, file));
        }
    }

    @Test
    void invalidRequestsAndInterruption() throws IOException {
        try (var dem = open(3, 3, 1, 1, (x, y) -> 1)) {
            var view = Visibility.on(dem, 1);
            var w = new Window(0, 0, 3, 3);
            for (double n : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> Visibility.on(dem, n));
                assertThrows(IllegalArgumentException.class, () -> view.withCurvature(n));
                assertThrows(IllegalArgumentException.class, () -> view.withCurvature(1000, n));
                assertThrows(IllegalArgumentException.class, () -> view.viewshed(GROUND, w, n));
                assertThrows(IllegalArgumentException.class, () -> new Observer(ORIGIN, n));
                assertThrows(IllegalArgumentException.class, () -> view.horizon(GROUND, List.of(n)));
            }
            assertThrows(IllegalArgumentException.class, () -> view.withCurvature(1, 1.1));
            assertThrows(IllegalArgumentException.class, () -> view.lineOfSight(GROUND, new Point(-.01, 0)));
            assertThrows(IllegalArgumentException.class, () -> view.horizon(GROUND, List.of(-0.0, 0.0)));
            assertThrows(IllegalArgumentException.class, () -> view.horizon(GROUND, List.of(360.0)));
            assertThrows(IllegalArgumentException.class, () -> view.horizon(GROUND, List.of()));
            assertThrows(IllegalArgumentException.class, () -> view.cumulativeViewshed(List.of(), w));
            assertThrows(IllegalArgumentException.class, () -> view.cumulativeViewshed(List.of(GROUND, new Observer(ORIGIN)), w));
            Thread.currentThread().interrupt();
            try {
                assertThrows(InterruptedIOException.class, () -> view.viewshed(GROUND, w));
            } finally {
                Thread.interrupted();
            }
        }
    }
}
