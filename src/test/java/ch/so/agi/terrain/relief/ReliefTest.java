package ch.so.agi.terrain.relief;

import static ch.so.agi.terrain.morphometry.Morphometry.*;
import static ch.so.agi.terrain.relief.Relief.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.SampleType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReliefTest {
    private static final double EPS = 1e-12;
    private static final Window ALL = new Window(0, 0, 9, 9);
    private static final Window CENTRE = new Window(4, 4, 1, 1);
    private static final GradientMethod CENTRAL = GradientMethod.ZEVENBERGEN_THORNE;
    private static final HillshadeOptions LOW = new HillshadeOptions(30, CENTRAL, 1, Edges.STRICT);
    private static final List<Double> CARDINAL = List.of(0.0, 90.0, 180.0, 270.0);

    @TempDir Path dir;

    private RasterReader open(DoubleBinaryOperator heights) throws IOException {
        return open(1, BandMetadata.EMPTY, heights, -1);
    }

    private RasterReader open(int dx, BandMetadata band, DoubleBinaryOperator heights, int masked) throws IOException {
        var grid = RasterGrid.of(9, 9, 2600000, 1200000, dx, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(band));
        Path path = dir.resolve("dem.tif");
        RasterWriter.Tiles values = (x, y, w, h) -> {
            var tile = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < w * h; i++) tile.doubles()[i] = heights.applyAsDouble(x + i % w, y + i / w);
            return tile;
        };
        if (masked < 0) RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, values);
        else RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, values, (x, y, w, h) -> {
            byte[] mask = new byte[w * h];
            Arrays.fill(mask, (byte) 255);
            mask[masked] = 0;
            return mask;
        });
        return RasterReader.open(path);
    }

    @Test
    void flatGroundHasLightEvenWithoutAspect() throws IOException {
        try (var dem = open((x, y) -> 100)) {
            for (double h : new double[]{0, 30, 90}) {
                var options = new HillshadeOptions(h, CENTRAL, 1, Edges.STRICT);
                for (double intensity : multiHillshade(dem, CENTRE, CARDINAL, options).doubles()) {
                    assertEquals(h == 30 ? 0.5 : h / 90, intensity, EPS);
                }
            }
            assertEquals(0, slrm(dem, CENTRE, 2).value(0));
        }
    }

    @Test
    void lightComesFromTheSpecifiedCompassDirection() throws IOException {
        try (var dem = open((x, y) -> -y)) {
            var options = new HillshadeOptions(45, CENTRAL, 1, Edges.STRICT);
            assertEquals(1, hillshade(dem, CENTRE, 180, options).value(0), EPS);
            assertEquals(0, hillshade(dem, CENTRE, 0, options).value(0), EPS);
        }
    }

    @Test
    void defaultStackMatchesIndividualDirectionsAndMean() throws IOException {
        try (var dem = open((x, y) -> x)) {
            var band = new ElevationBand(dem, 0);
            var options = new HillshadeOptions(35, CENTRAL, 1, Edges.STRICT);
            assertEquals(0.815155809817135, hillshade(dem, CENTRE).value(0), EPS);
            assertArrayEquals(hillshade(dem, ALL).doubles(), hillshade(band, ALL, 315, options).doubles());
            double[] stack = multiHillshade(dem, ALL).doubles();
            assertEquals(81 * 16, stack.length);
            assertArrayEquals(stack, multiHillshade(band, ALL, evenAzimuths(16), options).doubles());
            for (int i = 0; i < 16; i++) {
                var single = hillshade(dem, ALL, i * 22.5, options);
                for (int j = 0; j < 81; j++) assertEquals(single.value(j), stack[j * 16 + i]);
            }
            assertArrayEquals(meanHillshade(dem, ALL).doubles(),
                    meanHillshade(band, ALL, evenAzimuths(16), options).doubles());
            assertEquals(Arrays.stream(stack, 40 * 16, 41 * 16).average().orElseThrow(),
                    meanHillshade(dem, CENTRE).value(0), EPS);
            assertEquals(1 / Math.sqrt(2), hillshade(dem, CENTRE, 315,
                    new HillshadeOptions(90, CENTRAL, 1, Edges.STRICT)).value(0), EPS);
        }
    }

    @Test
    void clampBeforeAveragingAndPreserveOrder() throws IOException {
        try (var dem = open((x, y) -> x)) {
            assertEquals(CARDINAL, evenAzimuths(4));
            double side = 1 / (2 * Math.sqrt(2)), west = Math.cos(Math.toRadians(15));
            assertArrayEquals(new double[]{side, 0, side, west},
                    multiHillshade(dem, CENTRE, CARDINAL, LOW).doubles(), EPS);
            assertEquals(0.418258151868904, meanHillshade(dem, CENTRE, CARDINAL, LOW).value(0), EPS);
            var angles = List.of(270.0, 90.0);
            assertArrayEquals(new double[]{west, 0}, multiHillshade(dem, CENTRE, angles, LOW).doubles(), EPS);
            for (var weights : List.of(List.of(3.0, 1.0), List.of(6.0, 2.0))) {
                assertEquals(0.724444369716801, meanHillshade(dem, CENTRE, angles, weights, LOW).value(0), EPS);
            }
            double max = Double.MAX_VALUE;
            assertEquals(west / 2, meanHillshade(dem, CENTRE, angles, List.of(max, max), LOW).value(0), EPS);
            assertEquals(0, meanHillshade(dem, CENTRE, angles, List.of(0.0, 1.0), LOW).value(0));
            double[] single = hillshade(dem, ALL, 123.45, LOW).doubles();
            assertArrayEquals(single, multiHillshade(dem, ALL, List.of(123.45), LOW).doubles());
            assertArrayEquals(single, meanHillshade(dem, ALL, List.of(123.45), LOW).doubles());
        }
    }

    @Test
    void hornAndExaggerationChangeTheNormal() throws IOException {
        try (var dem = open((x, y) -> x == 5 && y == 3 ? 8 : 0)) {
            assertEquals(1, hillshade(dem, CENTRE, 0, new HillshadeOptions(90, CENTRAL, 1, Edges.STRICT)).value(0));
            for (int factor : new int[]{1, 2}) {
                var horn = new HillshadeOptions(90, GradientMethod.HORN, factor, Edges.STRICT);
                assertEquals(1 / Math.sqrt(1 + 2 * factor * factor), hillshade(dem, CENTRE, 0, horn).value(0), EPS);
            }
        }
    }

    @Test
    void scaleAndSpacingPrecedeExaggeration() throws IOException {
        var band = new BandMetadata(Optional.empty(), OptionalDouble.of(2), OptionalDouble.of(10));
        try (var dem = open(2, band, (x, y) -> x, -1)) {
            assertEquals(0.815155809817135, hillshade(dem, CENTRE).value(0), EPS);
            for (var method : GradientMethod.values()) {
                var options = new HillshadeOptions(90, method, 2, Edges.EXTRAPOLATE);
                for (double intensity : hillshade(dem, ALL, 35, options).doubles()) {
                    assertEquals(1 / Math.sqrt(5), intensity, EPS);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {9, -9})
    void localMeanIncludesCentre(int height) throws IOException {
        try (var dem = open((x, y) -> 1e8 + (x == 4 && y == 4 ? height : 0))) {
            assertEquals(height * 8.0 / 9, slrm(dem, CENTRE, 1).value(0), EPS);
            assertEquals(height * 4.0 / 5, slrm(dem, CENTRE, 1, Shape.CIRCLE).value(0), EPS);
            assertArrayEquals(slrm(dem, ALL, 1).doubles(), slrm(dem, ALL, 1, Shape.SQUARE).doubles());
            for (var shape : Shape.values()) assertEquals(height, tpi(dem, CENTRE, 1, shape).value(0));
        }
    }

    @Test
    void metricCircleIncludesBoundaryOnRectangularGrid() throws IOException {
        try (var dem = open(2, BandMetadata.EMPTY, (x, y) -> x == 5 && y == 4 ? 6 : 0, -1)) {
            assertEquals(0, slrm(dem, CENTRE, 1.99, Shape.CIRCLE).value(0));
            assertEquals(-6.0 / 7, slrm(dem, CENTRE, 2, Shape.CIRCLE).value(0), EPS);
            assertEquals(-6.0 / 15, slrm(dem, CENTRE, 2).value(0), EPS);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"mask", "nan", "sentinel"})
    void internalGapsRemainMissingInEveryBand(String mode) throws IOException {
        double missing = mode.equals("sentinel") ? -9999 : Double.NaN;
        boolean mask = mode.equals("mask");
        try (var dem = open(1, BandMetadata.EMPTY,
                (x, y) -> !mask && x == 3 && y == 3 ? missing : x, mask ? 30 : -1)) {
            for (var method : GradientMethod.values()) {
                for (var edge : Edges.values()) {
                    boolean horn = method == GradientMethod.HORN;
                    int count = (edge == Edges.STRICT ? 49 : 81) - (horn ? 9 : 5);
                    var opts = new HillshadeOptions(30, method, 1, edge);
                    var multi = multiHillshade(dem, ALL, CARDINAL, opts);
                    var mean = meanHillshade(dem, ALL, CARDINAL, opts);
                    var single = hillshade(dem, ALL, 0, opts);
                    assertEquals(count, Arrays.stream(single.doubles()).filter(Double::isFinite).count());
                    for (int i = 0; i < 81; i++) {
                        assertEquals(Double.isNaN(single.value(i)), Double.isNaN(mean.value(i)));
                        for (int b = 0; b < 4; b++) {
                            assertEquals(Double.isNaN(single.value(i)), Double.isNaN(multi.value(i * 4 + b)));
                        }
                    }
                }
            }
            assertEquals(40, Arrays.stream(slrm(dem, ALL, 1).doubles()).filter(Double::isFinite).count());
            assertEquals(44, Arrays.stream(slrm(dem, ALL, 1, Shape.CIRCLE).doubles()).filter(Double::isFinite).count());
        }
    }

    @Test
    void invalidSupportCannotExtendTheEdge() throws IOException {
        try (var dem = open(1, BandMetadata.EMPTY, (x, y) -> x, 10)) {
            for (var method : GradientMethod.values()) {
                var opt = new HillshadeOptions(35, method, 1, Edges.EXTRAPOLATE);
                assertTrue(Double.isNaN(hillshade(dem, new Window(0, 1, 1, 1), 315, opt).value(0)));
            }
        }
    }

    @Test
    void rejectInvalidChoicesBeforeWriting() throws IOException {
        var target = dir.resolve("out.tif");
        try (var dem = open((x, y) -> x)) {
            for (double bad : new double[]{-1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> new HillshadeOptions(bad, CENTRAL, 1, Edges.STRICT));
                assertThrows(IllegalArgumentException.class, () -> new HillshadeOptions(35, CENTRAL, bad, Edges.STRICT));
                assertThrows(IllegalArgumentException.class, () -> writeHillshade(dem, ALL, bad, LOW, target));
                assertThrows(IllegalArgumentException.class, () -> writeSlrm(dem, ALL, bad, target));
                assertThrows(IllegalArgumentException.class,
                        () -> writeMeanHillshade(dem, ALL, List.of(1.0), List.of(bad), LOW, target));
            }
            assertThrows(IllegalArgumentException.class, () -> evenAzimuths(Integer.MAX_VALUE));
            assertThrows(IllegalArgumentException.class, () -> writeMultiHillshade(dem, ALL, List.of(), LOW, target));
            assertThrows(IllegalArgumentException.class,
                    () -> writeMultiHillshade(dem, ALL, evenAzimuths(4096), LOW, target));
            assertThrows(IllegalArgumentException.class,
                    () -> writeMultiHillshade(dem, ALL, List.of(0.0, -0.0), LOW, target));
            assertFalse(Files.exists(target));
        }
    }
}
