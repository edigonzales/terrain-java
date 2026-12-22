package ch.so.agi.terrain.morphometry;

import static ch.so.agi.terrain.morphometry.Morphometry.*;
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
import ch.so.agi.terrain.TerrainOutput;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MorphometryTest {
    private static final Window ALL = new Window(0, 0, 9, 9);
    private static final Window CENTRE = new Window(4, 4, 1, 1);
    private static final double TOLERANCE = 1e-12;

    @TempDir Path dir;

    private static BandMetadata band(String unit, double scale, double offset) {
        return new BandMetadata(Optional.empty(), OptionalDouble.of(scale), OptionalDouble.of(offset),
                Optional.of(unit), Optional.empty());
    }

    private static RasterMetadata dem(int width, int height, double dx, BandMetadata band) throws IOException {
        var grid = RasterGrid.of(width, height, 2600000, 1200000, dx, -1,
                GeoKeys.projected(2056, OptionalInt.empty()));
        return RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(band));
    }

    private static RasterWriter.Tiles values(DoubleBinaryOperator z) {
        return (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h);
            for (int row = 0; row < h; row++) {
                for (int col = 0; col < w; col++) {
                    data.doubles()[row * w + col] = z.applyAsDouble(x + col, y + row);
                }
            }
            return data;
        };
    }

    private RasterReader open(RasterMetadata metadata, DoubleBinaryOperator z) throws IOException {
        var file = dir.resolve("dem.tif");
        RasterWriter.write(file, metadata, RasterWriter.Options.DEFAULT, values(z));
        return RasterReader.open(file);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void flatOrRampWithLargeOffset(int rise) throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> 100000000 + rise * x)) {
            var result = slope(reader, ALL);
            assertEquals(SampleType.Float64, result.type());
            assertEquals(81, result.size());
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < 9; x++) {
                    boolean edge = x == 0 || x == 8 || y == 0 || y == 8;
                    assertEquals(edge ? Double.NaN : 45 * rise, result.value(y * 9 + x), TOLERANCE);
                }
            }
            result.doubles()[40] = -42;
            assertEquals(45 * rise, slope(reader, CENTRE).value(0), TOLERANCE);
            assertEquals(100000000 + 4 * rise, reader.readBand(0, 4, 4, 1, 1).value(0));
            assertThrows(IllegalArgumentException.class, () -> slope(reader, new Window(8, 8, 1, 2)));
        }
    }

    @Test
    void usesBothCellDimensions() throws IOException {
        try (var reader = open(dem(9, 9, 2, band("metre", 1, 0)), (x, y) -> 2 * x + y)) {
            assertEquals(54.735610317245346, slope(reader, CENTRE).value(0), TOLERANCE);
            for (var method : GradientMethod.values()) {
                assertEquals(315, aspect(reader, CENTRE, method).value(0), TOLERANCE);
                double a = 1 / Math.sqrt(3);
                assertArrayEquals(new double[]{-a, a, a}, normals(reader, CENTRE, method).doubles(), TOLERANCE);
            }
        }
    }

    @Test
    void checksSentinelBeforeScaling() throws IOException {
        var metadata = dem(9, 9, 2, band("m", 2, 10));
        try (var reader = open(metadata, (x, y) -> x == 3 && y == 4 ? -9999 : x)) {
            assertEquals(45, slope(reader, new Window(2, 2, 1, 1)).value(0), TOLERANCE);
            assertTrue(Double.isNaN(slope(reader, CENTRE).value(0)));
        }
    }

    private RasterReader rampWithGap(String mode, int cell) throws IOException {
        var metadata = dem(9, 9, 1, BandMetadata.EMPTY);
        var file = dir.resolve("gap.tif");
        if (mode.equals("mask")) {
            RasterWriter.write(file, metadata, RasterWriter.Options.DEFAULT, values((x, y) -> 100 + x),
                    (x, y, w, h) -> {
                        byte[] mask = new byte[w * h];
                        Arrays.fill(mask, (byte) 255);
                        mask[cell * w + cell] = 0;
                        return mask;
                    });
        } else {
            double gap = mode.equals("sentinel") ? -9999 : Double.NaN;
            RasterWriter.write(file, metadata, RasterWriter.Options.DEFAULT,
                    values((x, y) -> x == cell && y == cell ? gap : 100 + x));
        }
        return RasterReader.open(file);
    }

    @Test
    void scaleEachSelectedBandBeforeClassifyingOrAveraging() throws IOException {
        var grid = RasterGrid.of(9, 9, 0, 100, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(band("m", .5, 100), band("m", 2, 20)));
        var file = dir.resolve("two.tif");
        RasterWriter.write(file, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var raw = new RasterSamples(SampleType.Float64, 2*w*h);
            raw.doubles()[80] = raw.doubles()[81] = 1;
            raw.doubles()[85] = -9999;
            return raw;
        });
        try (var input = RasterReader.open(file)) {
            var second = new ElevationBand(input, 1);
            var options = new GeomorphonOptions(2, 0, 45);
            assertEquals(1, geomorphons(input, CENTRE, options).value(0));
            assertEquals(2, geomorphons(second, CENTRE, options).value(0));
            assertTrue(Double.isNaN(geomorphons(second, CENTRE, 3).value(0)));
            var radii = List.of(1., 2.);
            assertArrayEquals(new double[]{.5, .5}, tpi(input, CENTRE, radii).doubles());
            assertArrayEquals(new double[]{2, Double.NaN}, tpi(second, CENTRE, radii).doubles());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"sentinel", "nan", "mask"})
    void onlyDirectNeighboursAndCentreDependOnMissingCell(String mode) throws IOException {
        try (var reader = rampWithGap(mode, 3)) {
            var result = slope(reader, ALL);
            assertEquals(44, Arrays.stream(result.doubles()).filter(Double::isFinite).count());
            for (var method : GradientMethod.values()) {
                boolean horn = method == GradientMethod.HORN;
                var opts = new SlopeOptions(method, SlopeUnit.DEGREE, 1, Edges.EXTRAPOLATE);
                var extended = slope(reader, ALL, opts).doubles();
                assertEquals(horn ? 72 : 76, Arrays.stream(extended).filter(Double::isFinite).count());
                assertEquals(horn ? 40 : 44, Arrays.stream(aspect(reader, ALL, method).doubles())
                        .filter(Double::isFinite).count());
                assertTrue(Arrays.stream(normals(reader, new Window(4, 3, 1, 1), method, 1, Edges.EXTRAPOLATE)
                        .doubles()).allMatch(Double::isNaN));
            }
            assertEquals(0, tpi(reader, CENTRE, 1).value(0));
            assertTrue(Double.isNaN(geomorphons(reader, CENTRE, 3).value(0)));
            assertArrayEquals(new double[]{0,Double.NaN},tpi(reader, CENTRE, List.of(1.,2.)).doubles());
            assertTrue(Double.isNaN(tpi(reader, CENTRE, 1, Shape.SQUARE).value(0)));
            for (int y = 1; y <= 7; y++) {
                for (int x = 1; x <= 7; x++) {
                    boolean missing = Math.abs(x - 3) + Math.abs(y - 3) <= 1;
                    assertEquals(missing ? Double.NaN : 45, result.value(9 * y + x), TOLERANCE);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void narrowSourceHasNoCompleteNeighbourhood(int width) throws IOException {
        try (var reader = open(dem(width, 9, 1, BandMetadata.EMPTY), (x, y) -> x)) {
            var result = slope(reader, new Window(0, 0, width, 9));
            assertTrue(Arrays.stream(result.doubles()).allMatch(Double::isNaN));
            var angles = aspect(reader, new Window(0, 0, width, 9), GradientMethod.HORN, Edges.EXTRAPOLATE);
            assertTrue(Arrays.stream(angles.doubles()).allMatch(width == 1 ? Double::isNaN : a -> a == 270));
        }
    }

    @Test
    void windowsAndWrittenTilesAgreeAcrossSeams() throws IOException {
        var file = dir.resolve("slope.tif");
        var all = new Window(0, 0, 515, 259);
        try (var reader = open(dem(515, 259, 1, BandMetadata.EMPTY),
                (x, y) -> x == 256 && y == 255 ? -9999 : x * x + y * y)) {
            double[] whole = slope(reader, all).doubles();
            assertTrue(Double.isNaN(whole[255 * 515 + 255]));
            assertTrue(Double.isFinite(whole[256 * 515 + 255]));
            for (int y = 0; y < 259; y += 113) {
                for (int x = 0; x < 515; x += 201) {
                    var w = new Window(x, y, Math.min(201, 515 - x), Math.min(113, 259 - y));
                    double[] tile = slope(reader, w).doubles();
                    for (int j = 0; j < w.height(); j++) {
                        int i = (y + j) * 515 + x;
                        assertEquals(-1, Arrays.mismatch(whole, i, i + w.width(),
                                tile, j * w.width(), (j + 1) * w.width()));
                    }
                }
            }
            writeSlope(reader, all, file);
            try (var output = RasterReader.open(file)) {
                assertArrayEquals(whole, output.readBands(0, 0, 515, 259).doubles());
            }
        }
    }

    @Test
    void pointSubsetKeepsCellCentresAndDropsHeightMetadata() throws IOException {
        var keys = GeoKeys.of(new short[]{1, 1, 1, 4, 1024, 0, 1, 1, 1025, 0, 1, 2,
                3072, 0, 1, 2056, 4096, 0, 1, 5728}, new double[0], "");
        var grid = new RasterGrid(9, 9, new RasterMetadata.GeoReference(
                2600000, 1200000, 2600009, 1199991, 1, -1, 7, 11), keys);
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(band("m", 2, 10)));
        var file = dir.resolve("subset.tif");
        try (var reader = open(metadata, (x, y) -> x * x)) {
            var crop = new Window(2, 3, 4, 5);
            writeSlope(reader, crop, file);
            writeTpi(reader, crop, List.of(1.,2.), dir.resolve("scales.tif"));
            writeGeomorphons(reader, crop, 2, dir.resolve("forms.tif"));
        }
        for (String name : List.of("scales.tif","forms.tif")) {
            try (var result = RasterReader.open(dir.resolve(name))) {
                var m = result.metadata();
                assertEquals(RasterMetadata.RasterType.PixelIsPoint,m.rasterType());
                assertEquals(2056,m.horizontalEpsg().orElseThrow());
                assertTrue(m.geoKeys().verticalEpsg().isEmpty());
                assertEquals(grid.centerX(2),RasterGrid.from(m).centerX(0));
                assertEquals(grid.centerY(3),RasterGrid.from(m).centerY(0));
                assertEquals(name.equals("forms.tif") ? 6 : -1,result.readBand(0,0,0,1,1).value(0));
            }
        }
        try (var output = RasterReader.open(file)) {
            var m = output.metadata();
            var result = RasterGrid.from(m);
            assertEquals(4, m.width());
            assertEquals(5, m.height());
            assertEquals(grid.centerX(2), result.centerX(0));
            assertEquals(grid.centerY(3), result.centerY(0));
            assertEquals(RasterMetadata.RasterType.PixelIsPoint, m.rasterType());
            assertEquals(2056, m.horizontalEpsg().orElseThrow());
            assertTrue(m.geoKeys().verticalEpsg().isEmpty());
            assertEquals(0, result.reference().scaleZ());
            assertEquals(0, result.reference().offsetZ());
            assertEquals(1, m.bandCount());
            var band = m.bands().getFirst();
            assertEquals("slope", band.description().orElseThrow());
            assertEquals("degree", band.unit().orElseThrow());
            assertTrue(band.scale().isEmpty());
            assertTrue(band.offset().isEmpty());
            assertTrue(Double.isNaN(m.noData().orElseThrow()));
            assertEquals(Math.toDegrees(Math.atan(8)), output.readBands(0, 0, 1, 1).value(0), TOLERANCE);
        }
    }

    @Test
    void rejectsUnsupportedMetadata() throws IOException {
        var single = List.of(BandMetadata.EMPTY);
        var noData = OptionalDouble.empty();
        var grid = RasterGrid.from(dem(9, 9, 1, BandMetadata.EMPTY));
        var verticalFeet = GeoKeys.of(new short[]{1, 1, 1, 4, 1024, 0, 1, 1, 1025, 0, 1, 1,
                3072, 0, 1, 2056, 4099, 0, 1, 9002}, new double[0], "");
        var cases = List.of(
                RasterMetadata.numeric(9, 9, SampleType.Float64, noData, single),
                RasterMetadata.numeric(RasterGrid.of(9, 9, 7, 48, .01, -.01,
                        GeoKeys.geographic(4326, OptionalInt.empty())), SampleType.Float64, noData, single),
                RasterMetadata.numeric(RasterGrid.of(9, 9, 0, 9, 1, -1,
                        GeoKeys.projected(32766, OptionalInt.empty())), SampleType.Float64, noData, single),
                RasterMetadata.numeric(new RasterGrid(9, 9, grid.reference(), verticalFeet),
                        SampleType.Float64, noData, List.of(band("m", 1, 0))),
                dem(9, 9, 1, band("ft", 1, 0)));
        for (int i = 0; i < cases.size(); i++) {
            var m = cases.get(i);
            var input = dir.resolve("invalid" + i + ".tif");
            RasterWriter.write(input, m, RasterWriter.Options.DEFAULT,
                    (x, y, w, h) -> new RasterSamples(m.sampleType(), w * h * m.bandCount()));
            try (var reader = RasterReader.open(input)) {
                assertThrows(IllegalArgumentException.class, () -> slope(reader, ALL), input.toString());
            }
        }
    }

    @Test
    void arithmeticOverflowIsNotMissingData() throws IOException {
        try (var reader = open(dem(9, 9, 1, band("m", 2, 0)), (x, y) -> Double.MAX_VALUE)) {
            assertThrows(IllegalArgumentException.class, () -> slope(reader, CENTRE));
        }
    }

    @Test
    void protectsSourceAliasesAndExistingTargets() throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> x)) {
            var source = dir.resolve("dem.tif");
            var original = Files.readAllBytes(source);
            var existing = Files.writeString(dir.resolve("exists"), "keep");
            var hard = Files.createLink(dir.resolve("hard"), source);
            var soft = Files.createSymbolicLink(dir.resolve("soft"), source);
            for (var file : List.of(existing, source, hard, soft)) {
                assertThrows(FileAlreadyExistsException.class, () -> writeSlope(reader, ALL, file));
            }
            assertEquals("keep", Files.readString(existing));
            assertArrayEquals(original, Files.readAllBytes(source));
            assertTrue(Files.isSameFile(source, hard));
            assertTrue(Files.isSymbolicLink(soft));
        }
    }

    @Test
    void lateReadFailureDoesNotPublishPartialOutput() throws IOException {
        var source = dir.resolve("dem.tif");
        var target = dir.resolve("partial.tif");
        try (var reader = open(dem(515, 9, 1, BandMetadata.EMPTY), (x, y) -> x);
             var channel = FileChannel.open(source, StandardOpenOption.WRITE)) {
            channel.truncate(channel.size() - 1);
            // The first output tile including its halo only needs the first two input tiles.
            assertEquals(45, slope(reader, new Window(0, 0, 256, 9)).value(257), TOLERANCE);
            assertThrows(IOException.class, () -> writeSlope(reader, new Window(0, 0, 515, 9), target));
        }
        try (var files = Files.list(dir)) {
            assertEquals(List.of(source), files.toList());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "1,0,270", "-1,0,90", "0,1,180", "0,-1,0", "0.001,-1,359.9427042395855", "-0.001,-1,0.0572957604145"
    })
    void downhillAzimuthAndEdges(double p, double q, double azimuth) throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> p * (x - 4) - q * (y - 4))) {
            for (var method : GradientMethod.values()) {
                var angles = aspect(reader, ALL, method, Edges.EXTRAPOLATE);
                var options = new SlopeOptions(method, SlopeUnit.PERCENT, 2, Edges.EXTRAPOLATE);
                var rise = slope(reader, ALL, options);
                for (int i = 0; i < 81; i++) {
                    double angle = angles.value(i);
                    assertTrue(angle >= 0 && angle < 360);
                    double d = Math.abs(azimuth - angle);
                    assertEquals(0, Math.min(d, 360 - d), TOLERANCE);
                    assertEquals(200 * Math.hypot(p, q), rise.value(i), TOLERANCE);
                }
            }
            assertEquals(0, profileCurvature(reader, CENTRE).value(0), TOLERANCE);
            assertEquals(0, planCurvature(reader, CENTRE).value(0), TOLERANCE);
        }
    }

    @Test
    void flatAndDiagonalSpikeSeparateTheMethods() throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> x == 5 && y == 3 ? 8 : 0)) {
            assertEquals(0, slope(reader, CENTRE).value(0));
            assertTrue(Double.isNaN(aspect(reader, CENTRE).value(0)));
            assertArrayEquals(new double[]{0, 0, 1}, normals(reader, CENTRE).doubles(), TOLERANCE);
            assertTrue(Double.isNaN(profileCurvature(reader, CENTRE).value(0)));
            assertTrue(Double.isNaN(planCurvature(reader, CENTRE).value(0)));
            var horn = GradientMethod.HORN;
            assertEquals(54.735610317245346, slope(reader, CENTRE, horn).value(0), TOLERANCE);
            assertEquals(225, aspect(reader, CENTRE, horn).value(0), TOLERANCE);
            double a = 1 / Math.sqrt(3);
            assertArrayEquals(new double[]{-a, -a, a}, normals(reader, CENTRE, horn).doubles(), TOLERANCE);
            assertEquals(-1, tpi(reader, CENTRE).value(0));
            assertEquals(-1, tpi(reader, CENTRE, 1, Shape.SQUARE).value(0));
            assertEquals(0, tpi(reader, CENTRE, 1).value(0));
            assertEquals(-2.0 / 3, tpi(reader, CENTRE, 2).value(0), TOLERANCE);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void secondDerivativesIncludeMixedTerm(int dx) throws IOException {
        DoubleBinaryOperator[] surfaces = {(x, y) -> x*x + y*y, (x, y) -> -x*x - y*y,
                (x, y) -> x*x - y*y, (x, y) -> x + y + x*y};
        double a = 2 / (5 * Math.sqrt(5));
        double[] profile = {-a, a, -a, -1 / (3 * Math.sqrt(3))};
        double[] plan = {-1, 1, 1, 1 / Math.sqrt(2)};
        for (int j = 0; j < surfaces.length; j++) {
            var f = surfaces[j];
            int x0 = j == 3 ? 0 : 1;
            try (var reader = open(dem(9, 9, dx, BandMetadata.EMPTY),
                    (x, y) -> 1e8 + f.applyAsDouble((x - 4) * dx + x0, 4 - y))) {
                assertEquals(profile[j], profileCurvature(reader, CENTRE).value(0), TOLERANCE);
                assertEquals(plan[j], planCurvature(reader, CENTRE).value(0), TOLERANCE);
            }
            Files.delete(dir.resolve("dem.tif"));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {-8, 8})
    void ruggednessAndPosition(int height) throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> x == 4 && y == 4 ? height : 0)) {
            assertEquals(8 * Math.sqrt(8), tri(reader, CENTRE).value(0), TOLERANCE);
            assertEquals(8, tri(reader, CENTRE, TriMethod.WILSON).value(0));
            assertEquals(height, tpi(reader, CENTRE).value(0));
            assertEquals(8, roughness(reader, CENTRE).value(0));
        }
    }

    @Test
    void mixedHeightsUseCentreAndMetricDistances() throws IOException {
        try (var reader = open(dem(9, 9, 2, BandMetadata.EMPTY),
                (x, y) -> y != 4 ? 0 : x == 5 ? 4 : x == 3 ? -2 : 0)) {
            assertEquals(Math.sqrt(20), tri(reader, CENTRE).value(0), TOLERANCE);
            assertEquals(-0.25, tpi(reader, CENTRE).value(0));
            assertEquals(4, roughness(reader, CENTRE).value(0));
            assertEquals(0, tpi(reader, CENTRE, 1.99).value(0));
            assertEquals(-2.0 / 6, tpi(reader, CENTRE, 2).value(0), TOLERANCE);
            assertTrue(Double.isNaN(tpi(reader, CENTRE, Double.MAX_VALUE).value(0)));
            for (double r : new double[]{-1, 0, 0.99, Double.NaN, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> tpi(reader, CENTRE, r));
            }
        }
    }

    @Test
    void rejectsImplicitColourAndAlphaChannels() throws IOException {
        var grid = RasterGrid.from(dem(9, 9, 1, BandMetadata.EMPTY));
        var rgba = new RasterMetadata(9, 9, SampleType.UInt8, 2, RasterMetadata.Alpha.UNASSOCIATED,
                grid.geoKeys(), RasterMetadata.RasterType.PixelIsArea, Optional.of(grid.reference()),
                OptionalDouble.empty(), java.util.Collections.nCopies(4, BandMetadata.EMPTY));
        Path file = dir.resolve("rgba.tif");
        RasterWriter.write(file, rgba, RasterWriter.Options.DEFAULT,
                (x, y, w, h) -> new RasterSamples(SampleType.UInt8, w * h * 4));
        try (var reader = RasterReader.open(file)) {
            for (int i = 0; i < 4; i++) {
                var channel = new ElevationBand(reader, i);
                assertThrows(IllegalArgumentException.class, () -> slope(channel, ALL));
            }
        }
    }

    @Test
    void slopeOverloadsPreserveMethodBandAndOutput() throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> x == 5 && y == 3 ? 8 : 0)) {
            var band = new ElevationBand(reader, 0);
            var horn = GradientMethod.HORN;
            var options = new SlopeOptions(horn, SlopeUnit.DEGREE, 1, Edges.STRICT);
            assertEquals(0, slope(reader, CENTRE).value(0));
            assertEquals(0, slope(band, CENTRE).value(0));
            double expected = 54.735610317245346;
            assertEquals(expected, slope(reader, CENTRE, horn).value(0), TOLERANCE);
            assertEquals(expected, slope(band, CENTRE, horn).value(0), TOLERANCE);
            assertEquals(expected, slope(reader, CENTRE, options).value(0), TOLERANCE);
            assertEquals(expected, slope(band, CENTRE, options).value(0), TOLERANCE);
            var standard = dir.resolve("standard.tif");
            var explicit = dir.resolve("explicit.tif");
            writeSlope(reader, CENTRE, standard);
            writeSlope(band, CENTRE, explicit);
            assertEquals(-1, Files.mismatch(standard, explicit));
            var reference = dir.resolve("reference.tif");
            writeSlope(TerrainOutput.file(reference), band, CENTRE, options);
            try (var written = RasterReader.open(reference)) {
                assertEquals(expected, written.readBands(0, 0, 1, 1).value(0), TOLERANCE);
            }
            writeSlope(reader, CENTRE, horn, dir.resolve("a.tif"));
            writeSlope(band, CENTRE, horn, dir.resolve("b.tif"));
            writeSlope(reader, CENTRE, options, dir.resolve("c.tif"));
            writeSlope(band, CENTRE, options, dir.resolve("d.tif"));
            for (var name : List.of("a.tif", "b.tif", "c.tif", "d.tif")) {
                assertEquals(-1, Files.mismatch(reference, dir.resolve(name)));
            }
        }
    }

    @Test
    void defaultsMatchExplicitSettings() throws IOException {
        try (var reader = open(dem(9, 9, 1, BandMetadata.EMPTY), (x, y) -> x * x + 2 * y)) {
            var dem = new ElevationBand(reader, 0);
            var method = GradientMethod.ZEVENBERGEN_THORNE;
            var defaults = new SlopeOptions(method, SlopeUnit.DEGREE, 1, Edges.STRICT);
            assertArrayEquals(slope(reader, ALL).doubles(), slope(dem, ALL, defaults).doubles());
            assertArrayEquals(aspect(reader, ALL).doubles(), aspect(dem, ALL, method, Edges.STRICT).doubles());
            assertArrayEquals(normals(reader, ALL).doubles(), normals(dem, ALL, method, 1, Edges.STRICT).doubles());
            assertArrayEquals(tri(reader, ALL).doubles(), tri(dem, ALL, TriMethod.RILEY).doubles());
            assertArrayEquals(tpi(reader, ALL).doubles(), tpi(dem, ALL, 1, Shape.SQUARE).doubles());
            assertArrayEquals(tpi(reader, ALL, 2).doubles(), tpi(dem, ALL, 2, Shape.CIRCLE).doubles());
            for (double f : new double[]{-1, 0, Double.NaN, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> normals(dem, ALL, method, f, Edges.STRICT));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"sentinel", "mask"})
    void missingSupportAtTheOuterEdgeIsNotExtrapolated(String mode) throws IOException {
        try (var reader = rampWithGap(mode, 1)) {
            var corner = new Window(0, 0, 1, 1);
            var central = new SlopeOptions(GradientMethod.ZEVENBERGEN_THORNE, SlopeUnit.DEGREE, 1, Edges.EXTRAPOLATE);
            var horn = new SlopeOptions(GradientMethod.HORN, SlopeUnit.DEGREE, 1, Edges.EXTRAPOLATE);
            assertEquals(45, slope(reader, corner, central).value(0), TOLERANCE);
            assertTrue(Double.isNaN(slope(reader, corner, horn).value(0)));
            assertTrue(Double.isNaN(slope(reader, new Window(0, 1, 1, 1), central).value(0)));
        }
    }

    @Test
    void selectsBandBeforeScalingAndCheckingUnits() throws IOException {
        var grid = RasterGrid.from(dem(9, 9, 2, BandMetadata.EMPTY));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(band("m", 1, 0), band("m", 2, 10), band("ft", 1, 0)));
        var path = dir.resolve("stack.tif");
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x,y,w,h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h * 3);
            for (int i = 0; i < w * h; i++) data.doubles()[3*i + 1] = i % w;
            data.doubles()[3 * 10] = -9999;
            return data;
        });
        try (var reader = RasterReader.open(path)) {
            var b = new ElevationBand(reader, 1);
            assertEquals(0, slope(reader, CENTRE).value(0));
            assertEquals(45, slope(b, new Window(1, 1, 1, 1)).value(0), TOLERANCE);
            assertEquals(270, aspect(b, CENTRE).value(0));
            var opts = new SlopeOptions(GradientMethod.HORN, SlopeUnit.PERCENT, 2, Edges.STRICT);
            assertEquals(200, slope(b, CENTRE, opts).value(0));
            double z = 1 / Math.sqrt(5);
            assertArrayEquals(new double[]{-2*z, 0, z},
                    normals(b, CENTRE, GradientMethod.HORN, 2, Edges.STRICT).doubles(), TOLERANCE);
            assertThrows(IllegalArgumentException.class, () -> slope(new ElevationBand(reader, 2), CENTRE));
            assertThrows(IllegalArgumentException.class, () -> new ElevationBand(reader, -1));
            assertThrows(IllegalArgumentException.class, () -> new ElevationBand(reader, 3));
        }
    }
}
