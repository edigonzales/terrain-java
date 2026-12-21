package ch.so.agi.terrain.morphometry;

import static ch.so.agi.terrain.morphometry.Morphometry.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.TerrainOutput;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LandformTest {
    @TempDir Path dir;
    private int id;
    private static final Window CENTRE = new Window(16, 16, 1, 1);

    private RasterReader dem(double dx, double dy, IntBinaryOperator height) throws IOException {
        var grid = RasterGrid.of(33, 33, 0, 100, dx, -dy, GeoKeys.projected(2056, OptionalInt.empty()));
        var m = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(BandMetadata.EMPTY));
        var path = dir.resolve(++id+".tif");
        RasterWriter.write(path, m, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w*h);
            for (int i = 0; i < w*h; i++) z.doubles()[i] = height.applyAsInt(x+i%w-16, y+i/w-16);
            return z;
        });
        return RasterReader.open(path);
    }

    private void form(Geomorphon expected, IntBinaryOperator height) throws IOException {
        try (var input = dem(1, 1, height)) {
            assertEquals(expected.code(), geomorphons(input, CENTRE, 5).value(0));
        }
    }

    @Test
    void planesAndExtrema() throws IOException {
        form(Geomorphon.FLAT, (x, y) -> 100);
        form(Geomorphon.SLOPE, (x, y) -> 100+x);
        form(Geomorphon.PEAK, (x, y) -> x==0 && y==0 ? 102 : 100);
        form(Geomorphon.PIT, (x, y) -> x==0 && y==0 ? 98 : 100);
        form(Geomorphon.RIDGE, (x, y) -> 100-Math.abs(x));
        form(Geomorphon.VALLEY, (x, y) -> 100+Math.abs(x));
        form(Geomorphon.FLAT, (x, y) -> switch (Math.max(Math.abs(x), Math.abs(y))) {
            case 1 -> 1;
            case 2 -> -2;
            default -> 0;
        });
        form(Geomorphon.PIT, (x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 2 ? 3 : 1);
    }

    @Test
    void allCountsUnderRotationAndReflection() throws IOException {
        int[][] expected = {{1, 1, 1, 8, 8, 9, 9, 9, 10}, {1, 1, 8, 8, 8, 9, 9, 9}, {1, 4, 6, 6, 7, 7, 9},
                {4, 4, 6, 6, 6, 7}, {4, 4, 5, 6, 6}, {3, 3, 5, 5}, {3, 3, 3}, {3, 3}, {2}};
        // 9 by 9 blocks of 3 by 3 cells, each with one independent centre.
        for (int direction : new int[]{1, -1}) {
            try (var input = dem(1, 1, (x, y) -> {
                int col = x+13, row = y+13;
                if (col < 0 || row < 0 || col%3 == 1 && row%3 == 1) return 100;
                int offset = (row%3)*3+col%3;
                int k = Math.floorMod(direction*(offset > 4 ? offset-1 : offset)+row/3, 8);
                return k < row/3 ? 99 : k < row/3+col/3 ? 101 : 100;
            })) {
                var values = geomorphons(input, new Window(3, 3, 27, 27), 2);
                for (int n = 0; n <= 8; n++) {
                    for (int p = 0; p <= 8-n; p++) {
                        assertEquals(expected[n][p], values.value((3*n+1)*27+3*p+1));
                    }
                }
            }
        }
    }

    @Test
    void ringThresholdAndRectangularSpacing() throws IOException {
        try (var input = dem(1, 1, (x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 1 ? 99 : 100)) {
            assertEquals(2, geomorphons(input, CENTRE, 2).value(0));
            assertEquals(1, geomorphons(input, CENTRE, new GeomorphonOptions(2, 0, 45)).value(0));
            assertEquals(4, geomorphons(input, CENTRE, new GeomorphonOptions(2, 0, 44)).value(0));
            assertEquals(4, geomorphons(input, CENTRE, new GeomorphonOptions(4, 1, 1)).value(0));
        }
        try (var input = dem(1, 1, (x, y) -> x*x+y*y == 25 ? 102 : 100)) {
            assertEquals(1, geomorphons(input, CENTRE, 5).value(0));
            assertEquals(8, geomorphons(input, CENTRE, Math.nextUp(5.0)).value(0));
        }
        for (boolean rotate : List.of(false, true)) {
            try (var input = dem(rotate?3:2, rotate?2:3, (x, y) -> {
                int east = Math.abs(rotate?y:x), north = Math.abs(rotate?x:y);
                if (east == 1 && north == 0) return -9999;
                return north == 1 && east <= 1 ? 102 : 100;
            })) {
                double diagonal = Math.hypot(2, 3);
                assertThrows(IllegalArgumentException.class, () -> geomorphons(input, CENTRE, diagonal));
                assertTrue(Double.isNaN(geomorphons(input, CENTRE, Math.nextUp(diagonal)).value(0)));
                assertEquals(9, geomorphons(input, CENTRE, new GeomorphonOptions(5, 2, 0)).value(0));
                assertThrows(IllegalArgumentException.class, () ->
                        geomorphons(input, CENTRE, new GeomorphonOptions(4, 2, 1)));
            }
        }
    }

    @Test
    void gapsOnAndOffProfiles() throws IOException {
        for (int[] xy : new int[][]{{0, 0}, {1, 1}, {2, 0}, {1, 2}, {0, 5}}) {
            try (var input = dem(1, 1, (x, y) -> x==xy[0] && y==xy[1] ? -9999 : 100)) {
                double value = geomorphons(input, CENTRE, 5).value(0);
                assertEquals(xy[0]+xy[1] <= 2 ? Double.NaN : 1, value);
            }
        }
    }

    @Test
    void scaleBandsAreIndependentEvenAtEdgesAndHoles() throws IOException {
        var radii = List.of(1.0, 1.1, 2.0, Double.MAX_VALUE);
        var window = new Window(0, 0, 33, 33);
        try (var input = dem(1, 1, (x, y) -> x==1 && y==0 ? 12 : 0)) {
            assertArrayEquals(new double[]{-3, -3, -1, Double.NaN}, tpi(input, CENTRE, radii).doubles());
            assertArrayEquals(new double[]{-1.5, -1.5, -.5, Double.NaN}, tpi(input, CENTRE, radii, Shape.SQUARE).doubles());
            for (Shape shape : Shape.values()) {
                var multi = tpi(input, window, radii, shape);
                for (int i = 0; i < radii.size(); i++) {
                    var single = tpi(input, window, radii.get(i), shape);
                    for (int k = 0; k < single.size(); k++) assertEquals(single.value(k), multi.value(4*k+i));
                }
            }
        }
        try (var input = dem(1, 1, (x, y) -> x==2 && y==0 ? -9999 : 0)) {
            assertArrayEquals(new double[]{0, 0, Double.NaN, Double.NaN}, tpi(input, CENTRE, radii).doubles());
            assertArrayEquals(new double[]{0, 0, Double.NaN, Double.NaN}, tpi(input, new Window(1, 1, 1, 1), radii).doubles());
        }
    }

    @Test
    void validZerosByScale() throws IOException {
        var grid = RasterGrid.of(7, 7, 0, 100, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var path = dir.resolve("flat.tif");
        RasterWriter.write(path, RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(BandMetadata.EMPTY)), RasterWriter.Options.DEFAULT,
                (x, y, w, h) -> new RasterSamples(SampleType.Float64, w*h));
        try (var input = RasterReader.open(path)) {
            var result = tpi(input, new Window(0, 0, 7, 7), List.of(1., 2.));
            for (int i = 0; i < 49; i++) {
                int edge = Math.min(Math.min(i%7, 6-i%7), Math.min(i/7, 6-i/7));
                assertEquals(edge >= 1 ? 0 : Double.NaN, result.value(2*i));
                assertEquals(edge >= 2 ? 0 : Double.NaN, result.value(2*i+1));
            }
        }
    }

    @Test
    void invalidOptionsAndInterruption() throws IOException {
        for (double bad : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new GeomorphonOptions(bad));
            assertThrows(IllegalArgumentException.class, () -> new GeomorphonOptions(5, bad, 1));
            assertThrows(IllegalArgumentException.class, () -> new GeomorphonOptions(5, 0, bad));
        }
        assertThrows(IllegalArgumentException.class, () -> new GeomorphonOptions(0));
        try (var input = dem(1, 1, (x, y) -> 0)) {
            for (var bad : List.of(List.<Double>of(), Collections.nCopies(65536, 1.),
                    List.of(0., 1.), List.of(-1., 1.), List.of(1., Double.POSITIVE_INFINITY))) {
                assertThrows(IllegalArgumentException.class, () -> tpi(input, CENTRE, bad));
            }
            var file = dir.resolve("bad.tif");
            assertThrows(IllegalArgumentException.class, () -> writeGeomorphons(
                    TerrainOutput.file(file).withNoData(2), new ElevationBand(input, 0), CENTRE,
                    new GeomorphonOptions(5)));
            assertFalse(Files.exists(file));
            try {
                Thread.currentThread().interrupt();
                assertThrows(InterruptedIOException.class, () -> geomorphons(input, CENTRE, 5));
                assertThrows(InterruptedIOException.class, () -> tpi(input, CENTRE, List.of(1., 2.)));
            } finally {
                Thread.interrupted();
            }
        }
    }
}
