package ch.so.agi.terrain.hydrology;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HydrologyTest {
    @TempDir Path dir;
    private int id;
    private static final double X = Double.NaN;

    private RasterReader grid(int width, double... z) throws IOException {
        return open(width, 1, 1, z);
    }

    private RasterReader open(int width, double dx, double dy, double[] z) throws IOException {
        var grid = RasterGrid.of(width, z.length/width, 0, 100, dx, -dy, GeoKeys.projected(2056, OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        Path path = dir.resolve(++id + ".tif");
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w*h);
            for (int j = 0; j < h; j++) System.arraycopy(z, (y+j)*width+x, data.doubles(), j*w, w);
            return data;
        });
        return RasterReader.open(path);
    }

    private static double[] constant(int n, double height) {
        var z = new double[n];
        Arrays.fill(z, height);
        return z;
    }

    @Test
    void wholeBasinOrNone() throws IOException {
        var z = constant(36, 11);
        z[14] = z[15] = z[20] = z[21] = 10;
        try (var source = grid(6, z)) {
            var dem = Hydrology.on(source);
            var depth = dem.depressionDepth();
            assertEquals(4, Arrays.stream(depth.samples().doubles()).sum());
            assertArrayEquals(constant(4, 1), depth.samples(new Window(2, 2, 2, 2)).doubles());
            assertArrayEquals(z, dem.fillDepressions(Math.nextDown(1.0)).samples().doubles());
            var filled = dem.fillDepressions(1);
            assertArrayEquals(constant(36, 11), filled.samples().doubles());
            assertArrayEquals(filled.samples().doubles(), Hydrology.on(filled).fillDepressions().samples().doubles());
            assertArrayEquals(new double[36], Hydrology.on(filled).depressionDepth().samples().doubles());
            assertThrows(IllegalArgumentException.class, () -> Hydrology.on(depth));
            assertThrows(IllegalArgumentException.class, () -> Hydrology.flowAccumulation(filled));
        }
        z[21] = 9;
        try (var source = grid(6, z)) {
            var dem = Hydrology.on(source);
            assertArrayEquals(z, dem.fillDepressions(1).samples().doubles());
            assertEquals(5, Arrays.stream(dem.depressionDepth().samples().doubles()).sum());
            assertArrayEquals(constant(36, 11), dem.fillDepressions(2).samples().doubles());
        }
        z[21] = z[8] = z[2] = 10;
        try (var source = grid(6, z)) {
            var dem = Hydrology.on(source);
            assertArrayEquals(new double[36], dem.depressionDepth().samples().doubles());
            assertArrayEquals(z, dem.breachDepressions().samples().doubles());
        }
    }

    @Test
    void cutOnlyCompletePaths() throws IOException {
        var z = constant(25, 14);
        z[12] = 10;
        z[7] = 11;
        z[2] = 9;
        try (var source = grid(5, z)) {
            var dem = Hydrology.on(source);
            var cut = z.clone();
            cut[7] = 10;
            var filled = z.clone();
            filled[12] = 11;
            assertArrayEquals(filled, dem.fillDepressions().samples().doubles());
            assertArrayEquals(cut, dem.breachDepressions().samples().doubles());
            assertArrayEquals(cut, dem.breachDepressions(limits(1, 2)).samples().doubles());
            assertArrayEquals(z, dem.breachDepressions(limits(Math.nextDown(1.0), 2)).samples().doubles());
            assertArrayEquals(z, dem.breachDepressions(limits(1, Math.nextDown(2.0))).samples().doubles());
            assertArrayEquals(z, dem.breachDepressions(limits(0, 10)).samples().doubles());
        }
    }

    private BreachLimits limits(double depth, double length) {
        return new BreachLimits(OptionalDouble.of(depth), OptionalDouble.of(length));
    }

    @Test
    void codesDistancesAndTieOrder() throws IOException {
        int[] neighbours = {2, 5, 8, 7, 6, 3, 0, 1};
        for (int k = 0; k < 8; k++) {
            var z = constant(9, 10);
            z[neighbours[k]] = 9;
            try (var source = grid(3, z)) {
                assertEquals(1 << k, Hydrology.on(source).flowDirection().samples().value(4));
            }
        }
        for (double south : new double[]{7.5, 7, 6}) {
            try (var source = open(3, 2, 3, new double[]{10,10,10,10,10,8,10,south,10})) {
                assertEquals(south < 7 ? 8 : 2, Hydrology.on(source).flowDirection().samples().value(4));
            }
        }
        try (var source = open(3, 2, 3, new double[]{10,10,6,10,10,8,10,7,10})) {
            assertEquals(1, Hydrology.on(source).flowDirection().samples().value(4));
        }
    }

    @Test
    void branchesAndInvalidArrows() throws IOException {
        try (var input = open(3, 2, 3, new double[]{8,X,8,4,X,16,X,0,X})) {
            var result = Hydrology.flowAccumulation(input);
            assertArrayEquals(new double[]{1,X,1,2,X,2,X,5,X}, result.samples().doubles());
            assertEquals(30, Hydrology.flowAccumulation(input, 0, Unit.M2).samples(new Window(1,2,1,1)).value(0));
        }
        for (var bad : List.of(new double[]{0,2,0,0}, new double[]{2,X}, new double[]{3,0},
                new double[]{1.5,0}, new double[]{Double.POSITIVE_INFINITY,0}, new double[]{2,32}, new double[]{2,8,0,64}, new double[]{2,2,32,0})) {
            try (var input = grid(bad.length == 4 ? 2 : bad.length, bad)) {
                assertThrows(IllegalArgumentException.class, () -> Hydrology.flowAccumulation(input));
            }
        }
    }

    @Test
    void floodAgreesWithReachabilityAtEachLevel() throws IOException {
        var random = new Random(51);
        for (int trial = 0; trial < 25; trial++) {
            double[] z = random.ints(81, -3, 5).asDoubleStream().toArray();
            var expected = constant(81, Double.POSITIVE_INFINITY);
            for (int level = -3; level <= 4; level++) {
                boolean changed;
                do {
                    changed = false;
                    for (int i = 0; i < 81; i++) {
                        if (z[i] > level || expected[i] <= level) continue;
                        boolean reached = i < 9 || i >= 72 || i%9 == 0 || i%9 == 8;
                        if (!reached) {
                            for (int j : new int[]{-10,-9,-8,-1,1,8,9,10}) reached |= expected[i+j] <= level;
                        }
                        if (reached) {
                            expected[i] = level;
                            changed = true;
                        }
                    }
                } while (changed);
            }
            try (var input = grid(9, z)) {
                var dem = Hydrology.on(input);
                var filled = dem.fillDepressions();
                assertArrayEquals(expected, filled.samples().doubles());
                var cut = dem.breachDepressions();
                var values = cut.samples().doubles();
                for (int i = 0; i < 81; i++) assertTrue(values[i] <= z[i]);
                for (var result : List.of(cut, filled)) {
                    var conditioned = Hydrology.on(result);
                    assertArrayEquals(new double[81], conditioned.depressionDepth().samples().doubles());
                    var directions = conditioned.flowDirection();
                    var codes = directions.samples().doubles();
                    var counts = Hydrology.flowAccumulation(directions).samples();
                    double sum = 0;
                    for (int i = 0; i < 81; i++) {
                        if (codes[i] != 0) continue;
                        assertTrue(i < 9 || i >= 72 || i%9 == 0 || i%9 == 8);
                        sum += counts.value(i);
                    }
                    assertEquals(81, sum);
                }
            }
        }
    }

    @Test
    void firstOutletWinsAndSharedChannelsTakeTheLowestCut() throws IOException {
        double[] z = constant(49, 20);
        z[3] = z[45] = 0;
        z[10] = z[17] = z[31] = z[38] = 12;
        z[24] = 5;
        try (var input = grid(7, z)) {
            var expected = z.clone();
            expected[10] = expected[17] = 5;
            assertArrayEquals(expected, Hydrology.on(input).breachDepressions().samples().doubles());
        }
        z[24] = z[31] = z[38] = 20;
        z[23] = 6;
        z[25] = 5;
        try (var input = grid(7, z)) {
            var expected = z.clone();
            expected[10] = expected[17] = 5;
            var dem = Hydrology.on(input);
            assertArrayEquals(expected, dem.breachDepressions().samples().doubles());
            expected[10] = expected[17] = 6;
            assertArrayEquals(expected, dem.breachDepressions(limits(6, 4)).samples().doubles());
        }
    }

    @Test
    void shortestFlatRouteAndTieBetweenTwoOutlets() throws IOException {
        var z = constant(49, 20);
        Arrays.fill(z, 21, 28, 5);
        z[21] = z[27] = 1;
        var row = new Window(0, 3, 7, 1);
        try (var source = grid(7, z)) {
            var dem = Hydrology.on(source);
            assertArrayEquals(new double[]{0,32,32,2,2,2,0}, dem.flowDirection().samples(row).doubles());
            assertArrayEquals(new double[]{0,32,0,0,0,2,0}, dem.flowDirection(Flats.STOP).samples(row).doubles());
        }
        z[17] = X;
        try (var source = grid(7, z)) {
            var dem = Hydrology.on(source, NoDataEdge.OUTLET);
            assertEquals(0, dem.flowDirection().samples(row).value(3));
            assertEquals(2, Hydrology.on(source).flowDirection().samples(row).value(3));
        }
    }

    @Test
    void flatsBarriersAndOutlets() throws IOException {
        try (var input = grid(5, constant(25, 0))) {
            var dem = Hydrology.on(input);
            assertEquals(1, dem.flowDirection().samples().value(12));
            assertArrayEquals(new double[25], dem.flowDirection(Flats.STOP).samples().doubles());
        }
        var z = constant(25, 0);
        z[12] = -2;
        z[6] = -9999;
        try (var input = grid(5, z)) {
            var closed = Hydrology.on(input);
            assertEquals(2, closed.depressionDepth().samples().value(12));
            assertEquals(0, closed.flowDirection().samples().value(12));
            var open = Hydrology.on(input, NoDataEdge.OUTLET).fillDepressions();
            assertEquals(-2, open.samples().value(12));
            assertEquals(0, Hydrology.on(open).depressionDepth().samples().value(12));
            assertEquals(2, Hydrology.on(open, NoDataEdge.BARRIER).depressionDepth().samples().value(12));
        }
        try (var input = grid(3, X,X,X,X,-5,X,X,X,X)) {
            var dem = Hydrology.on(input);
            assertThrows(IllegalArgumentException.class, dem::fillDepressions);
            assertThrows(IllegalArgumentException.class, dem::depressionDepth);
            assertThrows(IllegalArgumentException.class, dem::breachDepressions);
            assertEquals(1, Hydrology.flowAccumulation(dem.flowDirection()).samples().value(4));
            assertEquals(-5, Hydrology.on(input, NoDataEdge.OUTLET).breachDepressions().samples().value(4));
        }
        try (var input = grid(2, X,-9999,X,X)) {
            var dem = Hydrology.on(input);
            for (var r : List.of(dem.fillDepressions(), dem.depressionDepth(), dem.breachDepressions(),
                    dem.flowDirection(), Hydrology.flowAccumulation(input))) {
                assertArrayEquals(constant(4, X), r.samples().doubles());
            }
        }
    }

    @Test
    void validateBeforePublicationAndRespectInterrupts() throws IOException {
        try (var input = grid(5, 5,4,3,2,1)) {
            var dem = Hydrology.on(input);
            for (double bad : new double[]{-1, X, Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> dem.fillDepressions(bad));
                assertThrows(IllegalArgumentException.class, () -> limits(bad, 1));
                assertThrows(IllegalArgumentException.class, () -> limits(1, bad));
            }
            assertThrows(IllegalArgumentException.class, () -> limits(1, 0));
            var d = dem.flowDirection();
            var w = new Window(0, 0, 5, 1);
            var parts = TerrainOutput.tileFiles(dir.resolve("parts"), 2, 1);
            for (int marker : new int[]{0,1,2,4,8,16,32,64,128}) {
                assertThrows(IllegalArgumentException.class, () -> d.write(parts.withNoData(marker), w));
            }
            var c = Hydrology.flowAccumulation(d);
            assertThrows(IllegalArgumentException.class, () -> c.write(parts.withNoData(5), w));
            assertFalse(java.nio.file.Files.exists(parts.path()));
            assertThrows(IllegalArgumentException.class, () -> c.samples(new Window(5, 0, 1, 1)));
            Thread.currentThread().interrupt();
            try {
                assertThrows(InterruptedIOException.class, dem::breachDepressions);
                assertThrows(InterruptedIOException.class, () -> c.write(parts, w));
            } finally {
                Thread.interrupted();
            }
        }
    }

    @Test
    void globalResultSurvivesCloseAndDifferentOutputBlocks() throws IOException {
        var z = new double[33];
        for (int i = 0; i < 33; i++) z[i] = 33-i;
        Result directions;
        try (var source = grid(33, z)) {
            directions = Hydrology.on(source).flowDirection();
        }
        directions.samples().doubles()[0] = 0;
        var counts = Hydrology.flowAccumulation(directions);
        assertEquals(33, counts.samples(new Window(32,0,1,1)).value(0));
        for (int size : new int[]{16,64,256}) {
            var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, true, TiffCompression.DEFLATE,
                    3, size, size, RasterWriter.Overview.NEAREST, false);
            for (int threads : new int[]{1,4}) {
                var path = dir.resolve(size+"-"+threads+".tif");
                var target = TerrainOutput.file(path).withWriter(options).withThreads(threads);
                directions.write(threads == 1 ? target : target.withCogTemp(dir), new Window(0,0,33,1));
                try (var input = RasterReader.open(path)) {
                    assertArrayEquals(counts.samples().doubles(), Hydrology.flowAccumulation(input).samples().doubles());
                }
            }
        }
    }

    @Test
    void nestedWatershedsIncludeTheOutletAndPreserveInputOrder() throws IOException {
        var middle = new Point(5,98.5);
        var last = new Point(9,98.5);
        var row = new Window(0,0,5,1);
        try (var input = open(5,2,3,new double[]{2,2,2,2,0,2,2,2,2,0})) {
            var pair = Hydrology.watershed(input, List.of(middle,last));
            assertArrayEquals(new double[]{0,0,0,1,1,-1,-1,-1,-1,-1}, pair.basins().samples().doubles());
            assertThrows(UnsupportedOperationException.class, () -> pair.outlets().clear());
            assertEquals(new Outlet(middle,2,0,0), pair.outlets().getFirst());
            var reverse = Hydrology.watershed(input,0,List.of(last,middle));
            assertArrayEquals(new double[]{1,1,1,0,0}, reverse.basins().samples(row).doubles());
            var both = Hydrology.watershed(input,List.of(last,new Point(9,95.5)));
            assertArrayEquals(new double[]{0,0,0,0,0,1,1,1,1,1}, both.basins().samples().doubles());
            var one = Hydrology.watershed(input,List.of(last)).basins();
            assertArrayEquals(new double[5],one.samples(row).doubles());
            assertEquals(30, Hydrology.flowAccumulation(input,0,Unit.M2).samples().value(4));
            for (int marker : new int[]{-1,0,1}) {
                var target = TerrainOutput.file(dir.resolve("ids.tif")).withNoData(marker);
                assertThrows(IllegalArgumentException.class, () -> pair.basins().write(target, new Window(0,0,1,1)));
            }
            for (var points : List.of(List.<Point>of(),List.of(last,last), List.of(new Point(10,99)),
                    List.of(new Point(0,94)), List.of(new Point(-1,99)))) {
                assertThrows(IllegalArgumentException.class, () -> Hydrology.watershed(input,points));
            }
            var edges = Hydrology.watershed(input,List.of(new Point(0,100),new Point(2,97)));
            assertEquals(0,edges.outlets().getFirst().column());
            assertEquals(new Outlet(new Point(2,97),1,1,0),edges.outlets().getLast());
        }
    }

    @Test
    void snappedOutletUsesTrueCentreDistanceThenAreaThenRowAndColumn() throws IOException {
        var first = new Point(1,98.5);
        try (var input = open(5,2,3,new double[]{2,2,2,2,0})) {
            var chosen = Hydrology.watershed(input,List.of(first),new Snap(2,12));
            assertEquals(new Outlet(first,1,0,2),chosen.outlets().getFirst());
            assertArrayEquals(new double[]{0,0,-1,-1,-1},chosen.basins().samples().doubles());
            assertThrows(IllegalArgumentException.class, () ->
                    Hydrology.watershed(input,List.of(first),new Snap(Math.nextDown(2.0),12)));
            var between = new Point(2,98.5);
            assertEquals(new Outlet(between,1,0,1),
                    Hydrology.watershed(input,List.of(between),new Snap(1,6)).outlets().getFirst());
            assertThrows(IllegalArgumentException.class, () ->
                    Hydrology.watershed(input,List.of(first,between),new Snap(2,12)));
            assertThrows(IllegalArgumentException.class, () ->
                    Hydrology.watershed(input,List.of(new Point(-1,99)),new Snap(10,1)));
        }
        try (var input = open(3,2,3,new double[]{0,X,0,0,X,0})) {
            var gap = new Point(3,97);
            assertThrows(IllegalArgumentException.class, () -> Hydrology.watershed(input,List.of(gap)));
            var snap = Hydrology.watershed(input,0,List.of(gap),new Snap(Double.MAX_VALUE,1));
            assertEquals(new Outlet(gap,0,0,2.5),snap.outlets().getFirst());
            assertArrayEquals(new double[]{0,X,-1,-1,X,-1},snap.basins().samples().doubles());
        }
        try (var input = open(1,2,3,new double[]{8,0})) {
            assertThrows(IllegalArgumentException.class, () -> Hydrology.watershed(input,List.of(first),new Snap(2,12)));
        }
    }

    @Test
    void contributingAreaUnitsStreamThresholdAndTypedResults() throws IOException {
        var row = new Window(0,0,5,1);
        try (var source = open(5,2,3,new double[]{5,4,3,2,1})) {
            var directions = Hydrology.on(source).flowDirection();
            var area = Hydrology.flowAccumulation(directions,Unit.M2);
            var sca = Hydrology.flowAccumulation(directions,Unit.M);
            assertArrayEquals(new double[]{6,12,18,24,30},area.samples().doubles());
            assertArrayEquals(new double[]{2.4,4.8,7.2,9.6,12},sca.samples().doubles());
            assertArrayEquals(sca.samples().doubles(),Hydrology.specificContributingArea(directions,2.5).samples().doubles());
            assertEquals(6,Hydrology.specificContributingArea(directions,5).samples().value(4));
            assertArrayEquals(new double[]{0,1,1,1,1},Hydrology.streams(area,row,12).doubles());
            assertArrayEquals(new double[]{0,1,1,1,1},Hydrology.streams(area,row,Math.nextDown(12.0)).doubles());
            assertArrayEquals(new double[]{0,0,1,1,1},Hydrology.streams(area,row,Math.nextUp(12.0)).doubles());
            assertArrayEquals(new double[5],Hydrology.streams(area,row,31).doubles());
            assertThrows(IllegalArgumentException.class, () -> Hydrology.streams(sca,row,1));
            assertThrows(IllegalArgumentException.class, () -> Hydrology.twi(area,source,row));
            assertThrows(IllegalArgumentException.class, () -> Hydrology.watershed(sca,List.of(new Point(1,99))));
            var basin = Hydrology.watershed(directions,List.of(new Point(1,99)),new Snap(3,12));
            assertEquals(1,basin.outlets().getFirst().column());
            assertArrayEquals(new double[]{0,0,-1,-1,-1},basin.basins().samples().doubles());
            var file = dir.resolve("network.tif");
            Hydrology.writeStreams(area,row,12,file);
            try (var result = RasterReader.open(file)) {
                assertArrayEquals(new double[]{0,1,1,1,1},result.readBand(0,0,0,5,1).doubles());
            }
            for (double bad : new double[]{-1,0,X,Double.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> Hydrology.specificContributingArea(directions,bad));
                assertThrows(IllegalArgumentException.class, () -> Hydrology.streams(area,row,bad));
                assertThrows(IllegalArgumentException.class, () -> new Snap(bad,1));
                assertThrows(IllegalArgumentException.class, () -> new Snap(1,bad));
            }
        }
    }

    @Test
    void junctionMaskAndInterruptedTraversal() throws IOException {
        try (var d8 = open(3,2,3,new double[]{8,X,8,4,X,16,X,0,X})) {
            var a = Hydrology.flowAccumulation(d8,0,Unit.M2);
            assertArrayEquals(new double[]{0,X,0,1,X,1,X,1,X},Hydrology.streams(a,new Window(0,0,3,3),12).doubles());
            var p = List.of(new Point(3,92.5));
            assertArrayEquals(new double[]{0,X,0,0,X,0,X,0,X},Hydrology.watershed(d8,p).basins().samples().doubles());
            Thread.currentThread().interrupt();
            try {
                assertThrows(InterruptedIOException.class, () -> Hydrology.watershed(d8,p));
                assertThrows(InterruptedIOException.class, () -> Hydrology.streams(a,new Window(0,0,1,1),1));
            } finally {
                Thread.interrupted();
            }
        }
    }
}
