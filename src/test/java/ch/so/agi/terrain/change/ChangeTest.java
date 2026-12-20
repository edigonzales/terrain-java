package ch.so.agi.terrain.change;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.change.Change.CutFill;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangeTest {
    @TempDir Path dir;
    private int id;

    private static GeoKeys keys(int code) throws IOException {
        return GeoKeys.projected(2056, code == 0 ? OptionalInt.empty() : OptionalInt.of(code));
    }

    private static GeoKeys key(int code, int id, int value) throws IOException {
        var keys = keys(code);
        var a = keys.sortedDirectoryValues();
        var b = Arrays.copyOf(a, a.length + 4);
        b[3]++;
        b[a.length] = (short) id;
        b[a.length + 2] = 1;
        b[a.length + 3] = (short) value;
        return GeoKeys.of(b, new double[0], "");
    }

    private RasterReader open(RasterGrid grid, List<BandMetadata> bands, double... raw) throws IOException {
        var path = dir.resolve(++id + ".tif");
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), bands);
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h * bands.size());
            for (int j = 0; j < h && raw.length > 0; j++) {
                System.arraycopy(raw, ((y + j) * grid.width() + x) * bands.size(),
                        data.doubles(), j * w * bands.size(), w * bands.size());
            }
            return data;
        });
        return RasterReader.open(path);
    }

    private RasterReader single(GeoKeys keys) throws IOException {
        return open(RasterGrid.of(1, 1, 100, 200, 2, -3, keys), List.of(BandMetadata.EMPTY));
    }

    private static BandMetadata band(String unit, double scale, double offset) {
        return new BandMetadata(Optional.empty(), OptionalDouble.of(scale), OptionalDouble.of(offset),
                Optional.of(unit), Optional.empty());
    }

    @Test
    void scaledHeightsFourCellsBothOrdersAndThresholds() throws IOException {
        var grid = RasterGrid.of(2, 2, 100, 200, 2, -2, keys(5728));
        var window = new Window(0, 0, 2, 2);
        try (var a = open(grid, List.of(band("ft", 1, 0), band("m", 0.5, 10)), 1,100, 2,100, 3,100, 4,100);
             var b = open(grid, List.of(band("metre", 0.5, 20)), 84,78,80.5,-9999)) {
            assertThrows(IllegalArgumentException.class, () -> Change.between(a, b));
            var old = new ElevationBand(a, 1);
            var current = new ElevationBand(b, 0);
            var pair = Change.between(old, current);
            double[] expected = {2, -1, 0.25, Double.NaN};
            assertArrayEquals(expected, pair.difference(window).doubles());
            assertEquals(new CutFill(5728, 0, 3, 1, 12, 4, 4, 9, 5), pair.cutFill(window));
            assertEquals(pair.cutFill(window), pair.cutFill(window, -0.0));
            for (double t : new double[]{0.25, 0.5}) {
                assertEquals(new CutFill(5728, t, 3, 1, 12, 4, 4, 8, 4), pair.cutFill(window, t));
            }
            assertEquals(new CutFill(5728, 1, 3, 1, 12, 4, 0, 8, 8), pair.cutFill(window, 1));
            assertEquals(new CutFill(5728, 2, 3, 1, 12, 4, 0, 0, 0), pair.cutFill(window, 2));
            assertEquals(new CutFill(5728, 0, 3, 1, 12, 4, 9, 4, -5), Change.between(current, old).cutFill(window));
            assertEquals(new CutFill(5728, 0, 0, 1, 0, 4, 0, 0, 0), pair.cutFill(new Window(1, 1, 1, 1)));
            assertEquals(new CutFill(5728, 0, 3, 1, 12, 4, 0, 0, 0), Change.between(b, b).cutFill(window));
            for (double t : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> pair.cutFill(window, t));
            }
            assertThrows(IllegalArgumentException.class, () -> pair.cutFill(new Window(1, 1, 2, 2)));
            var file = dir.resolve("delta.tif");
            pair.writeDifference(window, file);
            try (var delta = RasterReader.open(file)) {
                assertArrayEquals(expected, delta.readBands(0, 0, 2, 2).doubles());
                var m = delta.metadata();
                assertEquals(SampleType.Float64, m.sampleType());
                assertEquals(1, m.bandCount());
                assertEquals(keys(0).verticalEpsg(), m.geoKeys().verticalEpsg());
                assertEquals(OptionalInt.of(2056), m.geoKeys().horizontalEpsg());
                assertEquals(new BandMetadata(Optional.of("elevation_difference"), OptionalDouble.empty(),
                        OptionalDouble.empty(), Optional.of("m"), Optional.empty()), m.bands().getFirst());
            }
        }
    }

    @Test
    void gridZMappingCannotSilentlyReplaceBandScaling() throws IOException {
        var ref = new RasterMetadata.GeoReference(100, 200, 102, 197, 2, -3, 0.5, 20);
        var grid = new RasterGrid(1, 1, ref, keys(5728));
        try (var old = single(keys(5728));
             var ambiguous = open(grid, List.of(BandMetadata.EMPTY), 84);
             var explicit = open(grid, List.of(band("m", 0.5, 20)), 84)) {
            var ex = assertThrows(IllegalArgumentException.class, () -> Change.between(old, ambiguous));
            assertTrue(ex.getMessage().contains("new: Ambiguous grid Z"));
            assertEquals(62, Change.between(old, explicit).difference(new Window(0, 0, 1, 1)).value(0));
        }
    }

    @Test
    void strictThresholdAndCancellation() throws IOException {
        var grid = RasterGrid.of(9, 1, 0, 1, 1, -1, keys(5728));
        double more = Math.nextUp(1.0), less = Math.nextDown(1.0);
        try (var a = open(grid, List.of(BandMetadata.EMPTY));
             var b = open(grid, List.of(BandMetadata.EMPTY), more,1,less,-more,-1,-less,0x1p54,1,-0x1p54)) {
            var pair = Change.between(a, b);
            assertEquals(new CutFill(5728, 1, 6, 0, 6, 0, more, more, 0), pair.cutFill(new Window(0, 0, 6, 1), 1));
            assertEquals(1, pair.cutFill(new Window(6, 0, 3, 1)).netM3());
            Thread.currentThread().interrupt();
            try {
                assertThrows(InterruptedIOException.class, () -> pair.cutFill(new Window(0, 0, 1, 1)));
            } finally {
                assertTrue(Thread.interrupted());
            }
        }
    }

    @Test
    void partialBlocksAcrossBothAxes() throws IOException {
        int w = 261, h = 259;
        var grid = RasterGrid.of(w, h, 0, 100, 0.2, -0.3, keys(5729));
        var data = new double[w*h];
        BigDecimal cut = BigDecimal.ZERO, fill = BigDecimal.ZERO;
        for (int i = 0; i < data.length; i++) {
            data[i] = (i % 17 - 7) * 0.1;
            if (i % w < 2 || i / w < 1) continue;
            var v = new BigDecimal(data[i] * (0.2 * 0.3));
            if (v.signum() < 0) cut = cut.subtract(v);
            else fill = fill.add(v);
        }
        try (var a = open(grid, List.of(BandMetadata.EMPTY)); var b = open(grid, List.of(BandMetadata.EMPTY), data)) {
            var b1 = Change.between(a, b).cutFill(new Window(2, 1, w-2, h-1));
            assertEquals((w-2)*(h-1), b1.validCells());
            assertEquals(5729, b1.verticalEpsg());
            assertEquals(cut.doubleValue(), b1.cutM3(), 2 * Math.ulp(cut.doubleValue()));
            assertEquals(fill.doubleValue(), b1.fillM3(), 2 * Math.ulp(fill.doubleValue()));
            double net = fill.subtract(cut).doubleValue();
            assertEquals(net, b1.netM3(), 2 * Math.ulp(net));
        }
    }

    @Test
    void missingDeclaredAndConflictingHeightReferences() throws IOException {
        try (var a = single(keys(5728)); var b = single(keys(5729)); var c = single(keys(0))) {
            var old = new ElevationBand(a, 0);
            var other = new ElevationBand(b, 0);
            var absent = new ElevationBand(c, 0);
            assertThrows(IllegalArgumentException.class, () -> Change.between(a, b));
            assertThrows(IllegalArgumentException.class, () -> Change.between(old, other, 5728));
            assertThrows(IllegalArgumentException.class, () -> Change.between(a, c));
            assertThrows(IllegalArgumentException.class, () -> Change.between(c, c));
            assertThrows(IllegalArgumentException.class, () -> Change.between(old, absent, 5729));
            assertThrows(IllegalArgumentException.class, () -> Change.between(old, old, 5729));
            for (int code : new int[]{-1, 0, 2056, 5773}) {
                assertThrows(IllegalArgumentException.class, () -> Change.between(absent, absent, code));
            }
            for (var pair : List.of(Change.between(old, old, 5728), Change.between(absent, old, 5728),
                    Change.between(old, absent, 5728), Change.between(absent, absent, 5728))) {
                assertEquals(5728, pair.cutFill(new Window(0, 0, 1, 1)).verticalEpsg());
            }
            for (var k : List.of(keys(5773), key(0, 4098, 5127), key(0, 4099, 9002),
                    key(5728, 4098, 5128), key(5728, 4099, 9002), key(0, 4096, 32767))) {
                try (var invalid = single(k)) {
                    var ex = assertThrows(IllegalArgumentException.class,
                            () -> Change.between(old, new ElevationBand(invalid, 0), 5728));
                    assertTrue(ex.getMessage().contains("new"));
                }
            }
        }
    }

    @Test
    void descriptiveTextDoesNotChangeTheGrid() throws IOException {
        var keys = keys(5728);
        var a = keys.sortedDirectoryValues();
        var b = Arrays.copyOf(a, a.length + 4);
        b[3]++;
        String text = "Another survey|";
        b[a.length] = 4097;
        b[a.length + 1] = (short) GeoKeys.ASCII;
        b[a.length + 2] = (short) text.length();
        try (var first = single(keys); var second = single(GeoKeys.of(b, new double[0], text))) {
            assertEquals(0, Change.between(first, second).difference(new Window(0, 0, 1, 1)).value(0));
        }
    }

    @Test
    void strictGridAndPointFootprints() throws IOException {
        var area = keys(5728);
        var directory = area.sortedDirectoryValues();
        for (int i = 4; i < directory.length; i += 4) if (directory[i] == GeoKeys.RASTER) directory[i + 3] = 2;
        var point = GeoKeys.of(directory, new double[0], "");
        try (var a = single(area); var b = single(point);
             var c = open(RasterGrid.of(1, 1, 100, 200, 2, -3, point), List.of(BandMetadata.EMPTY), 1.5)) {
            assertThrows(IllegalArgumentException.class, () -> Change.between(a, b));
            for (var grid : List.of(RasterGrid.of(1, 1, 101, 200, 2, -3, area),
                    RasterGrid.of(1, 1, Math.nextUp(100.0), 200, 2, -3, area),
                    RasterGrid.of(1, 1, 100, 200, 2, -1, area),
                    RasterGrid.of(1, 2, 100, 200, 2, -3, area),
                    RasterGrid.of(1, 1, 100, 200, 2, -3, GeoKeys.projected(3857, OptionalInt.of(5728))))) {
                try (var wrong = open(grid, List.of(BandMetadata.EMPTY))) {
                    assertThrows(IllegalArgumentException.class, () -> Change.between(a, wrong));
                }
            }
            var pair = Change.between(b, c);
            var cell = new Window(0, 0, 1, 1);
            assertEquals(new CutFill(5728, 0, 1, 0, 6, 0, 0, 9, 9), pair.cutFill(cell));
            var file = dir.resolve("point.tif");
            pair.writeDifference(cell, file);
            try (var result = RasterReader.open(file)) {
                assertEquals(RasterMetadata.RasterType.PixelIsPoint, result.metadata().rasterType());
                assertEquals(b.metadata().geoReference(), result.metadata().geoReference());
            }
        }
    }

    @Test
    void detectsArithmeticOverflowAtEachStage() throws IOException {
        var grid = RasterGrid.of(2, 1, 0, 1, 2, -1, keys(5728));
        double max = Double.MAX_VALUE;
        var all = new Window(0, 0, 2, 1);
        try (var a = open(grid, List.of(BandMetadata.EMPTY), -max, 0);
             var b = open(grid, List.of(BandMetadata.EMPTY), max, max);
             var c = open(grid, List.of(BandMetadata.EMPTY), max/2, max/2);
             var zero = open(grid, List.of(BandMetadata.EMPTY))) {
            assertThrows(IllegalArgumentException.class, () -> Change.between(a, b).difference(all));
            assertThrows(IllegalArgumentException.class, () -> Change.between(zero, b).cutFill(all));
            assertThrows(IllegalArgumentException.class, () -> Change.between(zero, c).cutFill(all));
        }
    }
}
