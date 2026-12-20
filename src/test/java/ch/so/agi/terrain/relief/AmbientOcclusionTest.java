package ch.so.agi.terrain.relief;

import static ch.so.agi.terrain.relief.Relief.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AmbientOcclusionTest {
    private static final double EPS = 1e-12;
    private static final Window MID = new Window(25, 25, 1, 1);
    @TempDir Path dir;

    @Test
    void rectangularFootprintsAndWeights() throws IOException {
        try (var dem = Elevations.open(dir, "south", 2, (x, y) -> x == 0 && y == 1 ? 1 : 0, -1)) {
            var band = new ElevationBand(dem, 1);
            var one = new HorizonOptions(1, 1, 1);
            assertEquals(1, ambientOcclusion(dem, MID, 1, one).value(0));
            assertEquals(0.2, ambientOcclusion(band, MID, Math.nextUp(0.5), one).value(0), EPS);
            assertEquals(0.5, ambientOcclusion(band, MID, 1, new HorizonOptions(1, 1, 0.5)).value(0), EPS);
            assertEquals(1 - 1 / Math.sqrt(2), ambientOcclusion(band, MID, 1, new HorizonOptions(1, 2, 0.5)).value(0), EPS);
            assertEquals(1, ambientOcclusion(band, MID, 1, new HorizonOptions(2, 1, 1)).value(0));
            assertEquals(1, ambientOcclusion(band, new Window(0, 25, 1, 1), 1).value(0));
            assertTrue(Double.isNaN(ambientOcclusion(band, new Window(0, 25, 1, 1), Math.nextUp(1.0)).value(0)));
        }
    }

    @Test
    void sameResultAcrossWindowsAndElevationOrigins() throws IOException {
        var cell = new Window(4, 4, 1, 1);
        var window = new Window(1, 2, 9, 9);
        for (int base : new int[]{-100, 0, 100}) {
            try (var dem = Elevations.open(dir, "east" + base, 1,
                    (x, y) -> base - 100 + (x == -19 && y == -21 ? 2 : 0), -1)) {
                var b = new ElevationBand(dem, 1);
                assertEquals(0.9375, ambientOcclusion(b, cell, 4).value(0));
                var full = new Window(0, 0, 51, 51);
                assertEquals(0.9375, ambientOcclusion(b, full, 4).value(4 * 51 + 4));
                assertEquals(1, ambientOcclusion(b, cell, 1.5).value(0));
                // Only an exactly axial ray reaches the wall this close to the limit.
                var axes = new HorizonOptions(2, 1, 1);
                assertEquals(1, ambientOcclusion(b, cell, 1.5, axes).value(0));
                assertEquals(0.68, ambientOcclusion(b, cell, Math.nextUp(1.5), axes).value(0), EPS);
                for (var options : List.of(RaytracingOptions.DEFAULT, HorizonOptions.DEFAULT,
                        new RaytracingOptions(31, 2, 0.6, 1, 1))) {
                    double single = ambientOcclusion(b, cell, 4, options).value(0);
                    assertEquals(single, ambientOcclusion(b, window, 4, options).value(21));
                    assertEquals(1, ambientOcclusion(b, MID, 4, options).value(0));
                }
                var target = dir.resolve("sky" + base + ".tif");
                writeAmbientOcclusion(b, cell, 4, target);
                try (var sky = RasterReader.open(target)) {
                    assertEquals(RasterMetadata.RasterType.PixelIsPoint, sky.metadata().rasterType());
                    assertEquals(2600004, RasterGrid.from(sky.metadata()).edgeX(0));
                    assertEquals(0.9375, sky.readBand(0, 0, 0, 1, 1).value(0));
                }
            }
        }
    }

    @Test
    void wholeDiskRequiredEvenBehindWallButCornersMayBeMissing() throws IOException {
        for (var options : List.of(RaytracingOptions.DEFAULT, HorizonOptions.DEFAULT)) {
            for (int gap : new int[]{0, 3}) {
                try (var dem = Elevations.open(dir, "masked" + gap + options.getClass().getSimpleName(), 1,
                        (x, y) -> x == 1 ? 100 : 0, gap)) {
                    assertTrue(Double.isNaN(ambientOcclusion(new ElevationBand(dem, 1), MID, 3, options).value(0)));
                }
            }
            try (var dem = Elevations.open(dir, "corner" + options.getClass().getSimpleName(), 1,
                    (x, y) -> x == 3 && y == 3 ? -4999 : 0, -1)) {
                var band = new ElevationBand(dem, 1);
                double distance = Math.hypot(2.5, 2.5);
                assertEquals(1, ambientOcclusion(band, MID, distance, options).value(0));
                assertTrue(Double.isNaN(ambientOcclusion(band, MID, Math.nextUp(distance), options).value(0)));
                assertTrue(Double.isNaN(ambientOcclusion(band, new Window(28, 28, 1, 1), 1, options).value(0)));
            }
        }
    }

    @Test
    void invalidOptionsBeforeWriting() throws IOException {
        try (var dem = Elevations.open(dir, "flat", 1, (x, y) -> 0, -1)) {
            var target = dir.resolve("invalid.tif");
            assertTrue(Double.isNaN(ambientOcclusion(dem, MID, 1000).value(0)));
            for (double bad : new double[]{-1, 0, 0.5, Double.NaN, Double.POSITIVE_INFINITY, Double.MAX_VALUE, 50000}) {
                assertThrows(IllegalArgumentException.class, () -> writeAmbientOcclusion(dem, MID, bad, target));
            }
            assertFalse(Files.exists(target));
        }
        assertThrows(IllegalArgumentException.class, () -> new RaytracingOptions(8, 0, 0.5, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new HorizonOptions(1, Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> new HorizonOptions(1, 1, 0));
        for (double bad : new double[]{-1, 0, 1.1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new RaytracingOptions(8, 1, bad, 1, 1));
        }
    }
}
