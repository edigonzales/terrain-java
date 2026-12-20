package ch.so.agi.terrain.relief;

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
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchaeologyTest {
    private static final double EPS = 1e-12;
    private static final Window MID = new Window(25, 25, 1, 1);
    private static final SkyViewOptions FOUR = new SkyViewOptions(4, 0, 1);
    @TempDir Path dir;

    // The first band is flat. The second stores half metres relative to 100 m.
    private RasterReader open(String name, double dx, IntBinaryOperator metres, int maskedX) throws IOException {
        var keys = GeoKeys.projected(2056, OptionalInt.empty());
        short[] entries = keys.sortedDirectoryValues();
        for (int i = 4; i < entries.length; i += 4) if (entries[i] == GeoKeys.RASTER) entries[i + 3] = 2;
        var grid = RasterGrid.of(51, 51, 2600000, 1200000, dx, -1,
                GeoKeys.of(entries, keys.parameterValues(), keys.asciiValues()));
        var scaled = new BandMetadata(Optional.empty(), OptionalDouble.of(0.5), OptionalDouble.of(100),
                Optional.of("m"), Optional.empty());
        var meta = RasterMetadata.numeric(grid, SampleType.Int16, OptionalDouble.of(-9998),
                List.of(BandMetadata.EMPTY, scaled));
        Path path = dir.resolve(name + ".tif");
        RasterWriter.write(path, meta, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Int16, w * h * 2);
            for (int i = 0; i < w * h; i++) {
                data.shorts()[2 * i + 1] = (short) (2 * metres.applyAsInt(x + i % w - 25, y + i / w - 25));
            }
            return data;
        }, (x, y, w, h) -> {
            byte[] mask = new byte[w * h];
            Arrays.fill(mask, (byte) 255);
            if (maskedX >= 0) mask[25 * w + 25 + maskedX] = 0;
            return mask;
        });
        return RasterReader.open(path);
    }

    @Test
    void eastObstructionDistinguishesBearingsOpennessAndExaggeration() throws IOException {
        try (var dem = open("east", 1, (x, y) -> x == 1 && y == 0 ? 1 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            assertEquals(1, svf(dem, MID, 1, FOUR).value(0));
            assertEquals(1 - Math.sqrt(2) / 8, svf(b, MID, 1, FOUR).value(0), EPS);
            assertEquals(78.75, positiveOpenness(b, MID, 1, FOUR).value(0), EPS);
            assertEquals(101.25, negativeOpenness(b, MID, 1, FOUR).value(0), EPS);
            assertEquals(90, negativeOpenness(b, MID, 2, FOUR).value(0), EPS);
            assertEquals(1 - Math.sqrt(2) / 5, asvf(b, MID, 1, FOUR, 90, 1).value(0), EPS);
            assertEquals(1 - 2 * Math.sqrt(2) / 25, asvf(b, MID, 1, FOUR, 270, 1).value(0), EPS);
            assertTrue(asvf(b, MID, 1, FOUR, 90, 2).value(0) < asvf(b, MID, 1, FOUR, 90, 1).value(0));
            assertEquals(1 - 0.5 / Math.sqrt(5), svf(b, MID, 1, new SkyViewOptions(4, 0, 2)).value(0), EPS);
            assertNotEquals(svf(b, MID, 2, FOUR).value(0), svf(b, MID, 2).value(0));
            assertEquals(asvf(b, MID, 2, SkyViewOptions.DEFAULT, 315, 1).value(0), asvf(b, MID, 2).value(0));
        }
    }

    @Test
    void noiseMovesFirstSampleAndUsesTiesToEven() throws IOException {
        try (var dem = open("ridge", 1, (x, y) -> x > 0 && y == 0 ? 1 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            int[] start = {1, 2, 5, 10};
            for (int level = 0; level <= 3; level++) {
                double expected = 1 - 0.25 / Math.hypot(1, start[level]);
                assertEquals(expected, svf(b, MID, 25, new SkyViewOptions(4, level, 1)).value(0), EPS);
            }
        }
    }

    @Test
    void actualCellDistanceAndAsymmetricSupport() throws IOException {
        try (var dem = open("rect", 2, (x, y) -> x == 2 && y == 0 ? 4 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            assertEquals(1, svf(b, MID, Math.nextDown(4.0), FOUR).value(0));
            for (double radius : new double[]{4, Math.nextUp(4.0)}) {
                assertEquals(1 - Math.sqrt(2) / 8, svf(b, MID, radius, FOUR).value(0), EPS);
            }
            // A one-metre SLRM sees only north and south, while slope still sees east and west.
            var near = new Window(26, 25, 1, 1);
            assertEquals(0, slrm(b, near, 1).value(0));
            assertEquals(255, simpleRedRelief(b, near, 1).value(3));
            assertTrue(simpleRedRelief(b, near, 1).value(1) < 201);
            assertEquals(0, simpleRedRelief(b, new Window(0, 25, 1, 1), 1).value(3));
            var three = new SkyViewOptions(3, 0, 1);
            assertEquals(1, svf(dem, new Window(25, 48, 1, 1), 4, three).value(0));
            assertTrue(Double.isNaN(svf(dem, new Window(25, 3, 1, 1), 4, three).value(0)));
        }
    }

    @Test
    void invertedWallAndTrenchExchangeOpenness() throws IOException {
        try (var dem = open("wall", 1, (x, y) -> x == -3 ? 3 : x == 4 ? -2 : 0, -1);
             var inv = open("trench", 1, (x, y) -> x == -3 ? -3 : x == 4 ? 2 : 0, -1)) {
            var w = new Window(18, 20, 12, 8);
            var b = new ElevationBand(dem, 1);
            var inverse = new ElevationBand(inv, 1);
            assertArrayEquals(positiveOpenness(b, w, 6).doubles(), negativeOpenness(inverse, w, 6).doubles());
            assertArrayEquals(negativeOpenness(b, w, 6).doubles(), positiveOpenness(inverse, w, 6).doubles());
        }
    }

    @Test
    void gapsOnlyMatterWhereSampled() throws IOException {
        try (var dem = open("hole", 1, (x, y) -> x == 1 && y == 1 ? -4999 : 0, -1);
             var isolated = open("island", 1, (x, y) -> x == 0 && y == 0 ? 1 : -4999, -1)) {
            var b = new ElevationBand(dem, 1);
            assertEquals(1, svf(b, MID, 3, FOUR).value(0));
            assertTrue(Double.isNaN(svf(b, MID, 3).value(0)));
            assertTrue(Double.isNaN(positiveOpenness(b, new Window(26, 26, 1, 1), 3, FOUR).value(0)));
            assertMissing(new ElevationBand(isolated, 1));
        }
        for (int gap : new int[]{0, 1}) {
            try (var dem = open("masked" + gap, 1, (x, y) -> 0, gap)) {
                assertMissing(new ElevationBand(dem, 1));
            }
        }
    }

    private void assertMissing(ElevationBand b) throws IOException {
        for (var result : List.of(svf(b, MID, 3), asvf(b, MID, 3), positiveOpenness(b, MID, 3),
                negativeOpenness(b, MID, 3), vat(b, MID))) assertTrue(Double.isNaN(result.value(0)));
        assertArrayEquals(new byte[4], simpleRedRelief(b, MID).bytes());
    }

    @Test
    void levelSurfaceAndVatEndpoints() throws IOException {
        try (var dem = open("flat", 1, (x, y) -> x == 2 ? 3 : 0, -1)) {
            assertEquals(1, svf(dem, MID, 10).value(0));
            assertEquals(1, asvf(dem, MID, 10).value(0));
            assertEquals(90, positiveOpenness(dem, MID, 10).value(0));
            assertEquals(90, negativeOpenness(dem, MID, 10).value(0));
            assertEquals(0.8678086952688242, vat(dem, MID, VatPreset.GENERAL).value(0), EPS);
            assertEquals(0.6757333322323529, vat(dem, MID, VatPreset.FLAT).value(0), EPS);
            assertArrayEquals(new byte[]{(byte) 200, (byte) 201, (byte) 188, -1}, simpleRedRelief(dem, MID).bytes());
            var b = new ElevationBand(dem, 1);
            double general = vat(b, MID, VatPreset.GENERAL).value(0), flat = vat(b, MID, VatPreset.FLAT).value(0);
            assertNotEquals(general, flat);
            assertEquals((general + flat) / 2, vat(b, MID).value(0), EPS);
            assertEquals(0.3 * general + 0.7 * flat, vat(b, MID, 30).value(0), EPS);
            assertEquals(flat, vat(b, MID, 0).value(0));
            var edge = new Window(10, 25, 1, 1);
            assertEquals(0.8678086952688242, vat(b, edge, VatPreset.GENERAL).value(0), EPS);
            assertEquals(vat(b, edge, VatPreset.GENERAL).value(0), vat(b, edge, 100).value(0));
            assertTrue(Double.isNaN(vat(b, edge, 99).value(0)));
        }
    }

    @Test
    void pointSamplingAndColourSurviveWriting() throws IOException {
        try (var dem = open("source", 1, (x, y) -> 0, -1)) {
            var target = dir.resolve("image.tif");
            writeSimpleRedRelief(dem, MID, target);
            try (var image = RasterReader.open(target)) {
                assertEquals(RasterMetadata.RasterType.PixelIsPoint, image.metadata().rasterType());
                var grid = RasterGrid.from(image.metadata());
                assertEquals(2600025, grid.edgeX(0));
                assertEquals(1199975, grid.edgeY(0));
                assertArrayEquals(simpleRedRelief(dem, MID, 20).bytes(), image.readBands(0, 0, 1, 1).bytes());
            }
            var before = Files.readAllBytes(target);
            assertThrows(IOException.class, () -> writeVat(dem, MID, target));
            assertArrayEquals(before, Files.readAllBytes(target));
        }
    }

    @Test
    void rejectInvalidRaysWeightsAndSizesBeforeWriting() throws IOException {
        try (var dem = open("invalid", 1, (x, y) -> 0, -1)) {
            Path target = dir.resolve("out.tif");
            for (double bad : new double[]{Double.NaN, -1, 0, Double.POSITIVE_INFINITY, Double.MAX_VALUE}) {
                assertThrows(IllegalArgumentException.class, () -> writeSvf(dem, MID, bad, target));
            }
            assertThrows(IllegalArgumentException.class, () -> writeSvf(dem, MID, 1, target));
            assertThrows(IllegalArgumentException.class, () -> writeAsvf(dem, MID, 2, FOUR, Double.NaN, 1, target));
            assertThrows(IllegalArgumentException.class, () -> writeAsvf(dem, MID, 2, FOUR, 0, 3, target));
            assertThrows(IllegalArgumentException.class, () -> new SkyViewOptions(16, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> new SkyViewOptions(65536, 0, 1));
            assertThrows(IllegalArgumentException.class, () -> writeVat(dem, MID, -1, target));
            assertThrows(IllegalArgumentException.class, () -> writeSimpleRedRelief(dem, MID, 0.1, target));
            assertFalse(Files.exists(target));
        }
    }
}
