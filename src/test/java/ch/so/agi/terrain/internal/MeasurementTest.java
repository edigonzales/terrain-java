package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.measurement.Measurement.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MeasurementTest {
    @TempDir Path dir;
    private int id;
    private static final Window CELL = new Window(0, 0, 2, 2);
    private static final Plane ZERO = Plane.horizontal(0);

    private RasterReader open(int w, int h, int dx, int dy, IntBinaryOperator z) throws IOException {
        var keys = GeoKeys.projected(2056, OptionalInt.of(5728));
        return open(RasterGrid.of(w, h, 99 - dx / 2.0, 205 + dy / 2.0, dx, -dy, keys), 64, z);
    }

    private RasterReader open(RasterGrid grid, int tile, IntBinaryOperator z) throws IOException {
        var path = dir.resolve(++id + ".tif");
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(BandMetadata.EMPTY));
        var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, false, TiffCompression.NONE,
                1, tile, tile, RasterWriter.Overview.NEAREST, false);
        RasterWriter.write(path, metadata, options, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < w * h; i++) data.doubles()[i] = z.applyAsInt(x + i % w, y + i / w);
            return data;
        });
        return RasterReader.open(path);
    }

    private static double[] heights(List<Station> stations) {
        return stations.stream().mapToDouble(Station::elevationMetres).toArray();
    }

    @Test
    void continuousChainageIncludesBendsAndBothEnds() throws IOException {
        try (var dem = open(13, 17, 1, 1, (x, y) -> x - 1 + 2 * (5 - y))) {
            var band = new ElevationBand(dem, 0);
            var line = List.of(new Point(100, 200), new Point(103, 200), new Point(103, 204));
            var stations = profile(dem, line, 2);
            assertEquals(stations, profile(band, line, 2, Interpolation.BILINEAR));
            assertArrayEquals(new double[]{0, 2, 3, 4, 6, 7}, stations.stream().mapToDouble(Station::distanceMetres).toArray());
            assertArrayEquals(new double[]{0, 2, 3, 5, 9, 11}, heights(stations));
            var shifted = line.stream().map(p -> new Point(p.x() + 0.25, p.y())).toList();
            assertArrayEquals(new double[]{.25, 2.25, 3.25, 5.25, 9.25, 11.25}, heights(profile(dem, shifted, 2)));
            assertArrayEquals(heights(stations), heights(profile(band, shifted, 2, Interpolation.NEAREST)));
            assertThrows(UnsupportedOperationException.class, stations::clear);
            var loop = List.of(line.get(0), line.get(1), line.get(0));
            assertArrayEquals(new double[]{0, 3, 0}, heights(profile(dem, loop, 3)));
            assertEquals(profile(dem, loop, 3), profile(dem, loop, 10));
            assertThrows(IllegalArgumentException.class, () -> profile(dem, List.of(line.get(0), line.get(0)), 1));
            assertThrows(IllegalArgumentException.class, () -> profile(dem, List.of(new Point(0, 0),
                    new Point(1e20, 0), new Point(1e20, 1)), 1));
            for (double d : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.MIN_VALUE}) {
                assertThrows(IllegalArgumentException.class, () -> profile(dem, line, d));
                assertThrows(IllegalArgumentException.class, () -> contours(dem, CELL, d));
            }
            assertThrows(IllegalArgumentException.class, () -> new Point(Double.NaN, 0));
            assertThrows(IllegalArgumentException.class, () -> new Plane(0, 0, 0, 0, Double.NaN));
            assertThrows(IllegalArgumentException.class, () -> contours(band, CELL, 1, Double.NaN));
            assertThrows(IllegalArgumentException.class, () -> surfaceArea(dem, new Window(0, 0, 1, 2)));
            assertThrows(IllegalArgumentException.class, () -> volume(dem, new Window(0, 0, 14, 2), ZERO));
            assertThrows(IllegalArgumentException.class, () -> volume(band, CELL, ZERO, 5729));
        }
    }

    @Test
    void supportAtCentresEdgesAndOutside() throws IOException {
        try (var dem = open(2, 2, 1, 1, (x, y) -> x == 0 && y == 1 ? -9999 : 1 + x + 2*y)) {
            var band = new ElevationBand(dem, 0);
            var row = List.of(new Point(98.5, 205), new Point(100.5, 205));
            double gap = Double.NaN;
            assertArrayEquals(new double[]{gap, 1, 1.5, 2, gap}, heights(profile(dem, row, .5)));
            assertArrayEquals(new double[]{1, 1, 2, 2, gap}, heights(profile(band, row, .5, Interpolation.NEAREST)));
            var column = List.of(new Point(99.5, 205.5), new Point(99.5, 203.5));
            assertArrayEquals(new double[]{2, 2, 4, 4, gap}, heights(profile(band, column, .5, Interpolation.NEAREST)));
            assertArrayEquals(new double[]{gap, 1.5, gap, gap, gap}, heights(profile(dem, column, .5)));
            assertArrayEquals(new double[]{2, 3, 4}, heights(profile(dem, List.of(new Point(100, 205), new Point(100, 204)), .5)));
        }
    }

    @Test
    void planesAndWorldAnchors() throws IOException {
        var all = new Window(0, 0, 11, 11);
        for (int slope : new int[]{0, 1, 2, 3}) {
            int east = slope & 1, north = slope >> 1;
            try (var dem = open(11, 11, 1, 1, (x, y) -> 502 + east*x - north*y)) {
                var plane = new Plane(99, 205, 500, east, north);
                var shifted = new Plane(101, 202, 500+2*east-3*north, east, north);
                assertEquals(100*Math.sqrt(1+east+north), surfaceArea(dem, all).surfaceAreaM2(), 1e-10);
                assertEquals(new Volume(5728, 100, 0, 200), volume(dem, all, plane));
                assertEquals(80, volume(dem, new Window(0, 0, 5, 11), shifted).aboveM3());
                assertEquals(120, volume(dem, new Window(4, 0, 7, 11), shifted).aboveM3());
                if (slope == 0) {
                    assertEquals(0, volume(dem, all, Plane.horizontal(502)).aboveM3());
                    assertEquals(0, volume(dem, all, Plane.horizontal(503)).aboveM3());
                    assertTrue(contours(dem, all, 1).isEmpty());
                }
            }
        }
    }

    @Test
    void clippedWedgeAndMissingRectangles() throws IOException {
        try (var dem = open(2, 2, 2, 3, (x, y) -> 2*x-1)) {
            assertEquals(6*Math.sqrt(2), surfaceArea(dem, CELL).surfaceAreaM2(), 1e-12);
            assertEquals(1.5, volume(dem, CELL, ZERO).aboveM3());
            assertEquals(List.of(new Contour(0, List.of(new Point(100, 205), new Point(100, 203.5),
                    new Point(100, 202)))), contours(dem, CELL, 2));
            // Two positive vertices on a clipped triangle, integrated as a quadrilateral.
            assertEquals(3.375, volume(dem, CELL, Plane.horizontal(-.5)).aboveM3(), 1e-12);
        }
        var all = new Window(0, 0, 3, 3);
        for (int gap : new int[]{-1, 0, 1}) {
            try (var dem = open(3, 3, 2, 3, (x, y) -> x == gap && y == gap ? -9999 : 2)) {
                double missing = gap == 0 ? 6 : gap == 1 ? 24 : 0;
                assertEquals(new Area(24-missing, missing, 24-missing), surfaceArea(dem, all));
                assertEquals(new Volume(5728, 24-missing, missing, (24-missing)*2), volume(dem, all, ZERO));
            }
        }
    }

    @Test
    void saddleSplitsAtJunctionAndChangesConnectivity() throws IOException {
        try (var dem = open(2, 2, 1, 1, (x, y) -> x == y ? 1 : -1)) {
            assertEquals(Math.sqrt(5), surfaceArea(dem, CELL).surfaceAreaM2(), 1e-12);
            assertEquals(1.0/6, volume(dem, CELL, ZERO).aboveM3(), 1e-12);
            var lines = contours(dem, CELL, .5);
            assertEquals(8, lines.size());
            for (var l : lines) {
                var p = l.points();
                if (l.elevationMetres() == 0) {
                    assertEquals(2, p.size());
                    assertTrue(p.contains(new Point(99.5, 204.5)));
                } else {
                    assertEquals(3, p.size());
                    assertEquals(l.elevationMetres() > 0, (p.get(1).x()-99.5)*(p.get(1).y()-204.5)<0);
                }
            }
            assertThrows(UnsupportedOperationException.class, lines::clear);
            assertThrows(UnsupportedOperationException.class, lines.getFirst().points()::clear);
        }
    }

    @Test
    void nanMarkerAndDecimalLevels() throws IOException {
        var path = dir.resolve("nan.tif");
        var grid = RasterGrid.of(3, 2, 0, 2, 1, -1, GeoKeys.projected(2056, OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN),
                List.of(BandMetadata.EMPTY));
        double base = -0.3, step = 0.1;
        double bottom = Math.fma(2, step, base), top = Math.fma(4, step, base);
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h);
            double[] values = {bottom, top, Double.NaN, bottom, top, top};
            System.arraycopy(values, 0, data.doubles(), 0, values.length);
            return data;
        });
        try (var dem = RasterReader.open(path)) {
            var window = new Window(0, 0, 3, 2);
            var band = new ElevationBand(dem, 0);
            assertEquals(1, surfaceArea(dem, window).missingAreaM2());
            assertEquals(1, volume(dem, window, ZERO).missingAreaM2());
            var lines = contours(band, window, step, base);
            assertEquals(List.of(Math.fma(3, step, base), top), lines.stream().map(Contour::elevationMetres).toList());
            for (var p : lines.getLast().points()) assertEquals(1.5, p.x());
            assertThrows(IllegalArgumentException.class, () -> contours(band, window, 1, 1e30));
        }
    }

    @Test
    void seamAtFourBlocksCountsMissingCornerOncePerRectangle() throws IOException {
        var all = new Window(0, 0, 258, 258);
        try (var dem = open(258, 258, 1, 1, (x, y) -> x == 256 && y == 256 ? -9999 : 2)) {
            assertEquals(new Area(66045, 4, 66045), surfaceArea(dem, all));
            assertEquals(new Volume(5728, 66045, 4, 132090), volume(dem, all, ZERO));
        }
    }

    @Test
    void ambiguousGridAndUnresolvedVerticalDatum() throws IOException {
        var keys = GeoKeys.projected(2056, OptionalInt.empty());
        var ref = new RasterMetadata.GeoReference(100, 200, 102, 198, 1, -1, 0.5, 20);
        try (var dem = open(new RasterGrid(2, 2, ref, keys), 32, (x, y) -> 1)) {
            assertThrows(IllegalArgumentException.class, () -> surfaceArea(dem, CELL));
            assertThrows(IllegalArgumentException.class, () -> profile(dem, List.of(new Point(100, 200), new Point(101, 200)), 1));
        }
        var original = keys.sortedDirectoryValues();
        var extra = Arrays.copyOf(original, original.length+4);
        extra[3]++;
        extra[original.length]=4098;
        extra[original.length+2]=1;
        extra[original.length+3]=5100;
        var unresolved = GeoKeys.of(extra, new double[0],"");
        try (var dem = open(RasterGrid.of(2, 2, 100, 200, 1, -1, unresolved), 32, (x, y) -> 1)) {
            assertThrows(IllegalArgumentException.class, () -> volume(new ElevationBand(dem, 0), CELL, ZERO, 5728));
        }
    }

    @Test
    void peakPlateauAndGap() throws IOException {
        try (var peak = open(3, 3, 1, 1, (x, y) -> x == 1 && y == 1 ? 2 : 0);
             var plateau = open(4, 4, 1, 1, (x, y) -> x>0 && x<3 && y>0 && y<3 ? 1 : 0);
             var ridge = open(3, 5, 1, 1, (x, y) -> y == 2 ? -9999 : x == 1 ? 1 : 0)) {
            var lines = contours(peak, new Window(0, 0, 3, 3), 1);
            assertEquals(1, lines.size());
            var ring = lines.getFirst().points();
            assertEquals(9, ring.size());
            assertEquals(ring.getFirst(), ring.getLast());
            assertEquals(8, new HashSet<>(ring).size());
            assertEquals(5, contours(plateau, new Window(0, 0, 4, 4), 1).getFirst().points().size());
            var split = contours(ridge, new Window(0, 0, 3, 5), 1);
            assertEquals(2, split.size());
            for (var l : split) assertEquals(2, l.points().size());
        }
    }

    @Test
    void identicalResultsAcrossTilesBlocksAndPixelConventions() throws IOException {
        var keys = GeoKeys.projected(2056, OptionalInt.of(5728));
        var directory = keys.sortedDirectoryValues();
        for (int i = 4; i<directory.length; i += 4) if (directory[i]==GeoKeys.RASTER) directory[i+3]=2;
        var point = GeoKeys.of(directory, new double[0],"");
        var window = new Window(0, 0, 258, 18);
        List<Contour> expected = null;
        for (var convention : List.of(keys, point)) {
            var grid = RasterGrid.of(258, 18, 0, 18, 1, -1, convention);
            for (int tile : new int[]{32, 64}) {
                try (var dem = open(grid, tile, (x, y) -> x-128)) {
                    var band = new ElevationBand(dem, 0);
                    for (int size : new int[]{1, 7, 256}) {
                        var mesh = new Mesh(band, window, size);
                        var lines = mesh.contours(32, .25);
                        if (expected == null) expected = lines;
                        assertEquals(expected, lines);
                        assertEquals(9, lines.size());
                        for (var l : lines) {
                            assertEquals(3*17+1, l.points().size());
                            for (var p : l.points()) assertEquals(l.elevationMetres()+128.5, p.x(), 4*Math.ulp(p.x()));
                        }
                        assertEquals(257*17*Math.sqrt(2), mesh.surfaceArea().surfaceAreaM2(), 1e-10);
                        assertEquals(129*129*17/2.0, mesh.volume(ZERO, null).aboveM3(), 1e-9);
                    }
                    assertArrayEquals(new double[]{127.5, 128, 128.5, 129}, heights(profile(dem,
                            List.of(new Point(256, 1), new Point(257.5, 1)), .5)));
                    Thread.currentThread().interrupt();
                    try {
                        assertThrows(InterruptedIOException.class, () -> contours(dem, window, 1));
                    } finally {
                        Thread.interrupted();
                    }
                }
            }
        }
    }
}
