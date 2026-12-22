package ch.so.agi.terrain.relief;

import static ch.so.agi.terrain.relief.Relief.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LandformsTest {
    private static final Window MID = new Window(25, 25, 1, 1);
    private static final double EPS = 1e-12;
    private static final GradientMethod CENTRAL = GradientMethod.ZEVENBERGEN_THORNE;
    private static final MstpOptions SINGLE = new MstpOptions(new Radii(1, 1, 1),
            new Radii(2, 2, 1), new Radii(3, 3, 1));
    @TempDir Path dir;

    private RasterReader open(String name, double h, DoubleBinaryOperator z) throws IOException {
        var grid = RasterGrid.of(301, 201, 2600000, 1200000, h, -h, GeoKeys.projected(2056, OptionalInt.empty()));
        var meta = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        Path path = dir.resolve(name + ".tif");
        RasterWriter.write(path, meta, RasterWriter.Options.DEFAULT, (x, y, w, height) -> {
            var samples = new RasterSamples(SampleType.Float64, w * height);
            for (int i = 0; i < samples.size(); i++) {
                samples.doubles()[i] = z.applyAsDouble((x + i % w - 150) * h, (y + i / w - 100) * h);
            }
            return samples;
        });
        return RasterReader.open(path);
    }

    @Test
    void centimetreReliefKeepsItsColourWhenTheHeightOriginChanges() throws IOException {
        DoubleBinaryOperator terrain = (x, y) -> ((x*x + 3*y + x*y) % 17) / 512;
        var window = new Window(147, 97, 7, 7);
        try (var low = open("low", .5, terrain);
             var high = open("high", .5, (x,y) -> 450 + terrain.applyAsDouble(x,y))) {
            var positions = mstp(low, window).doubles();
            assertTrue(Arrays.stream(positions).anyMatch(x -> x > .5));
            assertArrayEquals(positions, mstp(high, window).doubles());
            var colour = e4Mstp(low, window).bytes();
            assertEquals(-1, colour[3]);
            assertArrayEquals(colour, e4Mstp(high, window).bytes());
        }
    }

    @Test
    void constantHorizonAndIndependentSunBearing() throws IOException {
        var uniform = new SkyIlluminationOptions(SkyModel.UNIFORM, 4, CENTRAL, 1);
        var cloud = new SkyIlluminationOptions(SkyModel.OVERCAST, 4, CENTRAL, 1);
        try (var dem = Elevations.open(dir, "pit", 1, (x, y) -> Math.abs(x) + Math.abs(y) == 1 ? 1 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            assertEquals(1, skyIllumination(dem, MID, 3).value(0), EPS);
            assertEquals(0.5, skyIllumination(b, MID, 1, uniform).value(0), EPS);
            assertEquals(0.5836837768038435, skyIllumination(b, MID, 1, cloud).value(0), EPS);
            var taller = new SkyIlluminationOptions(SkyModel.UNIFORM, 4, CENTRAL, 2);
            assertEquals(0.2, skyIllumination(b, MID, 1, taller).value(0), EPS);
        }
        try (var dem = Elevations.open(dir, "wall", 1, (x, y) -> x == 3 && y == 0 ? 3 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            var three = new SkyIlluminationOptions(SkyModel.UNIFORM, 3, CENTRAL, 1);
            assertEquals(1, skyIllumination(b, MID, 4, three).value(0), EPS);
            assertEquals(0.875, skyIllumination(b, MID, 4, uniform).value(0), EPS);
            assertEquals(1, skyIllumination(b, MID, 2, uniform).value(0), EPS);
            for (var visible : List.of(new Shadow(90, 45, 2, 0.25), new Shadow(90, 46, 3, 0.25),
                    new Shadow(0, 45, 3, 0.25))) {
                assertEquals(1, skyIllumination(b, MID, 2, three, visible).value(0), EPS);
            }
            assertEquals(0.75, skyIllumination(b, MID, 2, three, new Shadow(90, 45, 3, 0.25)).value(0), EPS);
            assertEquals(0.4, skyIllumination(b, MID, 2, three, new Shadow(90, 45, 3, 0.6)).value(0), EPS);
        }
    }

    @Test
    void overcastIsIndependentOfCoreAndGradientIsSelectable() throws IOException {
        try (var dem = Elevations.open(dir, "east", 1, (x, y) -> x == 1 && y == 0 ? 10 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            var opts = new SkyIlluminationOptions(SkyModel.OVERCAST, 16, CENTRAL, 1);
            var horn = new SkyIlluminationOptions(SkyModel.OVERCAST, 16, GradientMethod.HORN, 1);
            double single = skyIllumination(b, MID, 3, opts).value(0);
            assertNotEquals(single, skyIllumination(b, MID, 3, horn).value(0));
            for (var w : List.of(new Window(5, 5, 41, 41), new Window(22, 20, 7, 11), new Window(10, 10, 16, 16))) {
                assertEquals(single, skyIllumination(b, w, 3, opts).value((25-w.row())*w.width()+25-w.column()));
            }
        }
    }

    @Test
    void dominanceUsesMetricRadiiAndOnlyNonzeroInterpolationWeights() throws IOException {
        var axial = new LocalDominanceOptions(1.7, new Radii(2, 4, 2), 90);
        var mid = new Window(150, 100, 1, 1);
        for (double h : new double[]{0.5, 1, 2}) {
            try (var dem = open("cone"+h, h, (x, y) -> 100 - Math.hypot(x, y))) {
                assertEquals(1 + 16 / (1.7 * 5.5), localDominance(dem, mid, axial).value(0), EPS);
                var higher = new LocalDominanceOptions(2, axial.radii(), 90);
                assertEquals(1 + 16 / 11.0, localDominance(dem, mid, higher).value(0), EPS);
            }
        }
        try (var dem = Elevations.open(dir, "ramp", 2, (x, y) -> 4*x+y, 2)) {
            var b = new ElevationBand(dem, 1);
            var r = new Radii(1, 1, 1);
            assertEquals(1.25, localDominance(b, MID, new LocalDominanceOptions(1, r, 90)).value(0), EPS);
            assertEquals(1, localDominance(b, MID, new LocalDominanceOptions(1, r, 180)).value(0), EPS);
            assertTrue(Double.isNaN(localDominance(b, MID, axial).value(0)));
            var decimal = new LocalDominanceOptions(0.1, new Radii(0.1, 0.3, 0.1), 90);
            double expected = (3*1.25 + 2.5*2 + (7.0/3)*2.75)/(3+2.5+7.0/3);
            assertEquals(expected, localDominance(b, MID, decimal).value(0), EPS);
        }
    }

    @Test
    void msrmUsesTheActualLastRadiusAndOnlyCompleteWindows() throws IOException {
        var mid = new Window(150, 100, 1, 1);
        try (var dem = open("tip", 1, (x, y) -> x == 0 && y == 0 ? 101 : 100)) {
            assertEquals((1-1.0/1089)/4, msrm(dem, mid).value(0), EPS);
            for (double width : new double[]{Math.nextDown(19.0), 19, Math.nextUp(19.0)}) {
                var options = new MsrmOptions(9, width, 2);
                int last = width > 19 ? 4 : 3;
                double sum = 0;
                for (int j = 2; j < last; j++) {
                    sum += 1 / Math.pow(2*j*j+1, 2) - 1 / Math.pow(2*(j+1)*(j+1)+1, 2);
                }
                assertEquals(sum/(last-2), msrm(dem, mid, options).value(0), EPS);
            }
        }
        try (var dem = open("gap", 1, (x, y) -> x == 27 && y == 0 ? -9999 : 0)) {
            assertEquals(0, msrm(dem, mid).value(0));
            assertTrue(Double.isNaN(msrm(dem, mid, new MsrmOptions(1, 20, 3)).value(0)));
            assertTrue(Double.isNaN(localDominance(dem, mid,
                    new LocalDominanceOptions(2, new Radii(27, 28, 2), 90)).value(0)));
            assertTrue(Double.isNaN(skyIllumination(dem, mid, 2, SkyIlluminationOptions.DEFAULT,
                    new Shadow(90, 35, 27, 0.2)).value(0)));
            assertTrue(Double.isNaN(msrm(dem, new Window(177, 100, 1, 1)).value(0)));
            assertTrue(Double.isNaN(msrm(dem, new Window(1, 100, 1, 1)).value(0)));
            assertTrue(Arrays.stream(mstp(dem, mid).doubles()).allMatch(Double::isNaN));
            assertArrayEquals(new byte[4], mstpColor(dem, mid).bytes());
        }
    }

    @Test
    void signedBandsRemainStableUnderHighOffsetsAndColorReversesTheOrder() throws IOException {
        var mid = new Window(150, 100, 1, 1);
        for (int sign : new int[]{1, -1}) {
            try (var dem = open("spike"+sign, 1, (x, y) -> 1e9 + (x == 0 && y == 0 ? sign*0.125 : 0))) {
                var dev = mstp(dem, mid, SINGLE).doubles();
                assertArrayEquals(new double[]{sign*Math.sqrt(8), sign*Math.sqrt(24), sign*Math.sqrt(48)}, dev, EPS);
                var color = mstpColor(dem, mid, SINGLE, 0.25).bytes();
                for (int i = 0; i < 3; i++) assertEquals(Math.round(255*(1-Math.exp(-0.25*Math.abs(dev[2-i])))), color[i]&255);
                assertEquals(255, color[3]&255);
                assertFalse(Arrays.equals(color, mstpColor(dem, mid, SINGLE, 0.9).bytes()));
                assertArrayEquals(new byte[]{0, 0, 0, -1}, mstpColor(dem, new Window(60, 60, 1, 1)).bytes());
            }
        }
    }

    @Test
    void stripMeansAndPopulationDeviationsMatchDirectWindowsAtBothResolutions() throws IOException {
        var mid = new Window(150, 100, 1, 1);
        for (double h : new double[]{0.5, 2}) {
            for (int width : new int[]{4, 16}) {
                for (int sign : new int[]{1, -1}) {
                    try (var dem = open("strip"+h+"-"+width+"-"+sign, h, (x, y) ->
                            100 + (Math.abs(x) <= width/2 ? sign : 0))) {
                        int last = h == 2 ? 3 : 5;
                        int cells = (int)(width/h)+1;
                        assertEquals(sign*(1-cells/(2.0*last*last+1))/last, msrm(dem, mid).value(0), EPS);
                        var dev = mstp(dem, mid);
                        int b=0;
                        for (int[] scale : new int[][]{{2, 4, 6},{8, 12, 16},{20, 30, 40}}) {
                            double best=0;
                            for (int r : scale) {
                                double fraction = Math.min(1, cells/(2*r/h+1));
                                // Bernoulli variance of a two-height window.
                                double d = sign*Math.sqrt((1-fraction)/fraction);
                                if (Math.abs(d)>Math.abs(best)) best=d;
                            }
                            assertEquals(best, dev.value(b++), EPS);
                        }
                    }
                }
            }
        }
    }

    @Test
    void invalidOrExcessiveSearchIsRejectedBeforeSampling() throws IOException {
        try (var dem = Elevations.open(dir, "flat", 1, (x, y) -> 0, -1)) {
            assertThrows(IllegalArgumentException.class, () -> msrm(dem, MID, new MsrmOptions(0, 1, 2)));
            assertThrows(IllegalArgumentException.class, () -> msrm(dem, MID, new MsrmOptions(1, 20, 99999999)));
            assertThrows(IllegalArgumentException.class, () -> skyIllumination(dem, MID, 0.5));
            assertThrows(IllegalArgumentException.class, () -> localDominance(dem, MID,
                    new LocalDominanceOptions(1, new Radii(1, 2, 1e-200), 1)));
            assertThrows(IllegalArgumentException.class, () -> mstp(dem, MID,
                    new MstpOptions(new Radii(1, 1, 1), new Radii(1.1, 1.2, 1), new Radii(2, 3, 1))));
        }
    }

    @Test
    void eachScaleKeepsItsSignAtAChangeAndPrefersTheFirstEqualMagnitude() throws IOException {
        var mid = new Window(150, 100, 1, 1);
        var options = new MstpOptions(new Radii(1, 4, 3), new Radii(5, 5, 1), new Radii(6, 6, 1));
        // First square has three -1 cells. The 9x9 square adds 24 halves and 18 ones.
        // The means are -1/3 and +1/3, both second moments are 1/3.
        try (var dem = open("tie", 1, (x, y) -> {
            if (Math.abs(x) <= 1 && y == -1) return -1;
            if (Math.abs(x) >= 2 && Math.abs(y) <= 1) return 1;
            if (Math.abs(y) >= 2 && Math.abs(x) <= 2 && x != 0) return 0.5;
            return 0;
        })) {
            var dev = mstp(dem, mid, options);
            assertEquals(1/Math.sqrt(2), dev.value(0), EPS);
            assertTrue(dev.value(1) < 0);
        }
    }

    @Test
    void resultsAreIndependentOfTheWriterSeam() throws IOException {
        try (var dem = open("seam", 1, (x, y) -> x == 106 && y == 0 ? 10 : x == 106 && y == 5 ? -9999 : 0)) {
            var window = new Window(0, 98, 301, 10);
            var subset = new Window(251, 99, 9, 7);
            Path sky = dir.resolve("light.tif"), dominance = dir.resolve("dominance.tif");
            Path relief = dir.resolve("relief.tif"), position = dir.resolve("position.tif");
            writeSkyIllumination(dem, window, 4, sky);
            writeLocalDominance(dem, window, dominance);
            writeMsrm(dem, window, relief);
            writeMstp(dem, window, position);
            var files = List.of(sky, dominance, relief, position);
            var results = List.of(skyIllumination(dem, subset, 4), localDominance(dem, subset),
                    msrm(dem, subset), mstp(dem, subset));
            for (int i = 0; i < files.size(); i++) {
                try (var file = RasterReader.open(files.get(i))) {
                    assertArrayEquals(results.get(i).doubles(), file.readBands(251, 1, 9, 7).doubles());
                    assertEquals(i == 2 ? "m" : "1", file.metadata().bands().getFirst().unit().orElseThrow());
                }
            }
            assertThrows(IOException.class, () -> writeMstp(dem, window, position));
        }
    }

    @Test
    void pointSampleBandChoiceScaleAndMetadata() throws IOException {
        try (var dem = Elevations.open(dir, "two", 2, (x, y) -> x == 0 && y == 0 ? 9 : 0, -1)) {
            var b = new ElevationBand(dem, 1);
            assertEquals(0, msrm(dem, MID).value(0));
            assertEquals(9 * (1 - 1.0/(19*37))/3, msrm(b, MID).value(0), EPS);
            var file = dir.resolve("point.tif");
            writeMstp(b, MID, SINGLE, file);
            try (var read = RasterReader.open(file)) {
                assertEquals(RasterMetadata.RasterType.PixelIsPoint, read.metadata().rasterType());
                assertEquals(List.of("mstp_local", "mstp_meso", "mstp_broad"),
                        read.metadata().bands().stream().map(band -> band.description().orElseThrow()).toList());
                assertArrayEquals(new double[]{Math.sqrt(2), Math.sqrt(14), Math.sqrt(20)},
                        read.readBands(0, 0, 1, 1).doubles(), EPS);
            }
        }
    }

    @Test
    void skyOnAnEastFacingInclineMatchesDirectIntegration() throws IOException {
        // One metre downhill to the east per metre. The tangent plane hides the western sky.
        try (var dem = Elevations.open(dir, "incline", 1, (x, y) -> -x, -1)) {
            var b = new ElevationBand(dem, 1);
            for (var model : SkyModel.values()) {
                int steps = 20000;
                double k = model == SkyModel.UNIFORM ? 0 : 2;
                double sum = 0;
                for (int j = 0; j < steps; j++) {
                    double theta = (j + 0.5) * Math.PI / (2 * steps);
                    double c = Math.cos(theta), s = Math.sin(theta);
                    // North and south, then east and west. The western horizon is 45 degrees.
                    sum += (2*s + (s+c) + Math.max(0, s-c)) / Math.sqrt(2) * c * (1+k*s);
                }
                double expected = sum * Math.PI / (2 * steps * 4) / (0.5 + k/3);
                var settings = new SkyIlluminationOptions(model, 4, CENTRAL, 1);
                // Midpoint quadrature with the kink exactly on a subinterval boundary.
                assertEquals(expected, skyIllumination(b, MID, 3, settings).value(0), 2e-9);
            }
        }
    }

    @Test
    void masksInvalidateOnlyRequiredSamplesAndAllOutputBandsTogether() throws IOException {
        try (var dem = Elevations.open(dir, "masked", 1, (x, y) -> 1, 1)) {
            var band = new ElevationBand(dem, 1);
            assertTrue(Double.isNaN(skyIllumination(band, MID, 4).value(0)));
            assertTrue(Double.isNaN(msrm(band, MID).value(0)));
            assertTrue(Arrays.stream(mstp(band, MID, SINGLE).doubles()).allMatch(Double::isNaN));
            assertArrayEquals(new byte[4], mstpColor(band, MID, SINGLE, 1).bytes());
            var axial = new LocalDominanceOptions(2, new Radii(2, 2, 1), 90);
            assertEquals(1, localDominance(band, MID, axial).value(0));
            var partial = new LocalDominanceOptions(2, new Radii(1.5, 1.5, 1), 90);
            assertTrue(Double.isNaN(localDominance(band, MID, partial).value(0)));
        }
    }
}
