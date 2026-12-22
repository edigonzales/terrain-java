package ch.so.agi.terrain.relief;

import static ch.so.agi.terrain.relief.Relief.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdvancedReliefTest {
    @TempDir Path dir;
    private static final Window CENTRE = new Window(25, 25, 1, 1);
    private static final Window FULL = new Window(0, 0, 51, 51);

    private static E4MstpOptions small(int opacity) {
        var scales = new MstpOptions(new Radii(2, 3, 1), new Radii(4, 5, 1), new Radii(6, 8, 2));
        var dominance = new LocalDominanceOptions(1.7, new Radii(2, 5, 1), 30);
        return new E4MstpOptions(scales, dominance, 3, 6, 16, .9, opacity);
    }

    private static EnhancedPrismaticOpennessOptions prism(List<Double> angles, int opacity) {
        var d = EnhancedPrismaticOpennessOptions.DEFAULT;
        return new EnhancedPrismaticOpennessOptions(5, d.sky(), angles, d.sunElevation(), d.method(), opacity);
    }

    @Test
    void levelGroundAndMissingSupportAreDistinctEvenWithoutOverlay() throws IOException {
        try (var dem = Elevations.open(dir, "flat", 2, (x,y) -> x, -1)) {
            assertArrayEquals(new byte[]{11,11,11,-1}, e4Mstp(dem, CENTRE, small(90)).bytes());
            assertArrayEquals(new byte[]{-111,-111,-111,-1}, enhancedPrismaticOpenness(dem, CENTRE).bytes());
            assertArrayEquals(new double[3], pcaMultiHillshade(dem, CENTRE).doubles());
            assertArrayEquals(new byte[]{-128,-128,-128,-1}, pcaMultiHillshadeColor(dem, CENTRE).bytes());
            var band = new ElevationBand(dem, 1);
            assertFalse(Arrays.equals(e4Mstp(dem, CENTRE, small(90)).bytes(), e4Mstp(band, CENTRE, small(90)).bytes()));
            var h = multiHillshade(band, CENTRE, List.of(90.0, 0.0, 270.0), HillshadeOptions.DEFAULT);
            var raw = enhancedPrismaticOpenness(band, CENTRE, prism(List.of(90.0, 0.0, 270.0), 0));
            for (int i = 0; i < 3; i++) assertEquals(Math.round(h.value(i)*255), raw.value(i));
        }
        try (var dem = Elevations.open(dir, "hole", 1, (x,y) -> x, 3)) {
            assertArrayEquals(new byte[4], e4Mstp(dem, CENTRE, small(0)).bytes());
            var d = EnhancedPrismaticOpennessOptions.DEFAULT;
            assertArrayEquals(new byte[4], enhancedPrismaticOpenness(dem, CENTRE, prism(d.azimuths(), 0)).bytes());
        }
    }

    @Test
    void invertNegativeFirstAndPermuteOnlyLights() throws IOException {
        try (var dem = Elevations.open(dir, "ditch", 1, (x,y) -> x == -2 ? -3 : x == 1 ? 1 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            var angles = EnhancedPrismaticOpennessOptions.DEFAULT.azimuths();
            var h = multiHillshade(b, CENTRE, angles, HillshadeOptions.DEFAULT);
            double pos = Math.clamp((positiveOpenness(b, CENTRE, 5).value(0)-68)/25, 0, 1);
            double neg = Math.clamp((93-negativeOpenness(b, CENTRE, 5).value(0))/25, 0, 1);
            var rgb = enhancedPrismaticOpenness(b, CENTRE, prism(angles, 100));
            var reversed = enhancedPrismaticOpenness(b, CENTRE, prism(angles.reversed(), 100));
            for (int i = 0; i < 3; i++) {
                double x = h.value(i);
                double y = x <= .5 ? 2*x*neg : 1 - 2*(1-x)*(1-neg);
                double z = y <= .5 ? 2*y*pos : 1 - 2*(1-y)*(1-pos);
                assertEquals(Math.round(z * 255), rgb.value(i));
                assertEquals(rgb.value(i), reversed.value(2-i));
            }
            assertNotEquals(rgb.value(0), rgb.value(2));
        }
    }

    @Test
    void zeroOrOneCompleteGradient() throws IOException {
        for (int limit : new int[]{0,1}) {
            try (var dem = Elevations.open(dir, "valid"+limit, 1,
                    (x,y) -> Math.abs(x)+Math.abs(y) <= limit ? x : -4999, -1)) {
                var band = new ElevationBand(dem, 1);
                var scores = pcaMultiHillshade(band, FULL).doubles();
                assertEquals(3L * limit, Arrays.stream(scores).filter(Double::isFinite).count());
                var colour = pcaMultiHillshadeColor(band, CENTRE);
                assertArrayEquals(limit == 1 ? new byte[]{-128,-128,-128,-1} : new byte[4], colour.bytes());
            }
        }
    }

    @Test
    void sameBasisForSubsetsResumedTilesAndFullFile() throws IOException {
        try (var dem = Elevations.open(dir, "wall", 1, (x,y) -> x > 4 ? x*y : x == 0 ? 5 : 0, 2)) {
            var b = new ElevationBand(dem, 1);
            var all = pcaMultiHillshade(b, FULL).doubles();
            var w = new Window(2, 2, 7, 11);
            var crop = pcaMultiHillshade(b, w).doubles();
            assertNotEquals(0, crop[0]);
            for (int y = 0; y < 11; y++) for (int i = 0; i < 21; i++) {
                assertEquals(all[((y+2)*51+2)*3+i], crop[y*21+i]);
            }
            var rgb = pcaMultiHillshadeColor(b, FULL).bytes();
            var target = TerrainOutput.tileFiles(dir, 25, 25).withStartTile(4).withThreads(2);
            writePcaMultiHillshadeColor(target, b, FULL, AZIMUTHS, HillshadeOptions.DEFAULT, 2);
            assertFalse(Files.exists(dir.resolve("00000003_tile_00000_00001.tif")));
            try (var tile = RasterReader.open(dir.resolve("00000004_tile_00001_00001.tif"))) {
                var values = tile.readBands(0,0,25,25).bytes();
                for (int y = 0; y < 25; y++) for (int i = 0; i < 100; i++) {
                    assertEquals(rgb[((y+25)*51+25)*4+i], values[y*100+i]);
                }
            }
        }
    }
}
