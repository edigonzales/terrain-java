package ch.so.agi.terrain.hydrology;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.hydrology.Hydrology.Unit;
import ch.so.agi.terrain.measurement.Measurement.Point;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HydroMetricsTest {
    @TempDir Path dir;
    private int id;

    private RasterReader input(RasterGrid grid, String unit, double... z) throws IOException {
        var band = new BandMetadata(Optional.empty(), OptionalDouble.empty(), OptionalDouble.empty(),
                Optional.ofNullable(unit), Optional.empty());
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999), List.of(band));
        var path = dir.resolve(++id+".tif");
        RasterWriter.write(path,metadata,RasterWriter.Options.DEFAULT,(x,y,w,h) -> {
            var samples = new RasterSamples(SampleType.Float64,w*h);
            for (int i = 0; i < w*h; i++) samples.doubles()[i] = z[(x+i%w)%z.length];
            return samples;
        });
        return RasterReader.open(path);
    }

    private RasterGrid grid(int width, int height) throws IOException {
        return RasterGrid.of(width,height,0,100,2,-3,GeoKeys.projected(2056,OptionalInt.empty()));
    }

    @Test
    void handCalculationAndRoundTrips() throws IOException {
        var g = grid(5,1);
        var w = new Window(0,0,5,1);
        try (var arrows = input(g,"1",2,2,2,2,0);
                var degrees = input(g,"degree",45,45,45,45,45);
                var percent = input(g,"percent",100,100,100,100,100)) {
            var sca = Hydrology.flowAccumulation(arrows,0,Unit.M);
            var expected = Arrays.stream(sca.samples().doubles()).map(Math::log).toArray();
            assertArrayEquals(expected,Hydrology.twi(sca,degrees,w).doubles(),1e-14);
            assertArrayEquals(expected,Hydrology.twi(sca,percent,0,w).doubles(),1e-14);
            var wider = Hydrology.specificContributingArea(arrows,5);
            assertEquals(Math.log(6),Hydrology.twi(wider,degrees,w).value(4),1e-14);
            sca.write(dir.resolve("sca.tif"));
            try (var file = RasterReader.open(dir.resolve("sca.tif"))) {
                assertArrayEquals(expected,Hydrology.twi(file,degrees,w).doubles(),1e-14);
                Hydrology.writeTwi(file,degrees,w,dir.resolve("written.tif"));
                Hydrology.writeTwi(sca,degrees,w,dir.resolve("direct.tif"));
                assertEquals(-1,java.nio.file.Files.mismatch(dir.resolve("written.tif"),dir.resolve("direct.tif")));
            }
        }
        try (var a = input(g,"m",10,1,1,1,Double.MAX_VALUE);
                var slope = input(g,"percent",50,0,1e-310,100,1e-300)) {
            var indices = Hydrology.twi(a,slope,w);
            assertEquals(Math.log(20),indices.value(0),1e-14);
            assertTrue(Double.isNaN(indices.value(1)));
            assertEquals(312*Math.log(10),indices.value(2),1e-12);
            assertEquals(0,indices.value(3));
            assertTrue(Double.isFinite(indices.value(4)));
        }
    }

    @Test
    void validateUnitsDomainsAndGridBeforeCropping() throws IOException {
        var g = grid(2,2);
        var w = new Window(0,0,1,1);
        var point = GeoKeys.of(new short[]{1,1,1,3, 1024,0,1,1, 1025,0,1,2, 3072,0,1,2056},new double[0],"");
        try (var sca = input(g,"m",1); var grade = input(g,"degree",45); var codes = input(g,"1",0)) {
            for (var other : List.of(grid(2,1),RasterGrid.of(2,2,1,100,2,-3,g.geoKeys()),
                    RasterGrid.of(2,2,0,100,2,-2,g.geoKeys()),RasterGrid.of(2,2,0,100,2,-3,point),
                    RasterGrid.of(2,2,0,100,2,-3,GeoKeys.projected(21781,OptionalInt.empty())))) {
                try (var slope = input(other,"degree",10); var different = input(other,"1",0)) {
                    var dem = Hydrology.on(sca);
                    assertThrows(IllegalArgumentException.class, () -> dem.hand(different,codes));
                    assertThrows(IllegalArgumentException.class, () -> dem.hand(codes,different));
                    assertThrows(IllegalArgumentException.class, () -> Hydrology.twi(sca,slope,w));
                }
            }
            for (double v : new double[]{-1,90,Double.POSITIVE_INFINITY,Double.MIN_VALUE}) {
                try (var bad = input(g,"degree",0,v)) {
                    var error = assertThrows(IllegalArgumentException.class,
                            () -> Hydrology.twi(sca,bad,new Window(1,1,1,1)));
                    assertTrue(error.getMessage().contains("column 1, row 1"));
                }
            }
            for (double v : new double[]{-1,0,Double.NEGATIVE_INFINITY}) {
                try (var bad = input(g,"m",v); var area = input(g,"m2",v)) {
                    assertThrows(IllegalArgumentException.class, () -> Hydrology.twi(bad,grade,w));
                    assertThrows(IllegalArgumentException.class, () -> Hydrology.streams(area,w,1));
                }
            }
            try (var missing = input(g,null,1)) {
                assertThrows(IllegalArgumentException.class, () -> Hydrology.twi(missing,grade,w));
                assertThrows(IllegalArgumentException.class, () -> Hydrology.twi(sca,missing,w));
            }
        }
    }

    @Test
    void tiledAndStagedOutputsMatchOddWindowAcrossSeams() throws IOException {
        var grid = grid(299,39);
        var w = new Window(7,3,277,35);
        var row = new double[299];
        Arrays.fill(row,2);
        row[298] = 0;
        try (var d8 = input(grid,"1",row); var slope = input(grid,"degree",0,45,15,30)) {
            var sca = Hydrology.flowAccumulation(d8,0,Unit.M);
            var area = Hydrology.flowAccumulation(d8,0,Unit.M2);
            var basin = Hydrology.watershed(d8,List.of(new Point(597,89.5))).basins();
            var ids = basin.samples(w).doubles();
            assertEquals(0,ids[276]);
            assertEquals(-1,ids[277]);
            var twi = Hydrology.twi(sca,slope,w).doubles();
            var streams = Hydrology.streams(area,w,600).doubles();
            for (int block : new int[]{16,64,256}) {
                var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF,true,TiffCompression.DEFLATE,
                        3,block,block,RasterWriter.Overview.NEAREST,false);
                for (int threads : new int[]{1,4}) {
                    for (String name : List.of("twi","streams","basin")) {
                        var path = dir.resolve(name+block+"-"+threads+".tif");
                        var target = TerrainOutput.file(path).withWriter(options).withThreads(threads);
                        if (threads == 4) target = target.withCogTemp(dir);
                        switch (name) {
                            case "twi" -> Hydrology.writeTwi(target,sca,slope,0,w);
                            case "streams" -> Hydrology.writeStreams(target,area,w,600);
                            default -> basin.write(target,w);
                        }
                        try (var output = RasterReader.open(path)) {
                            assertArrayEquals(name.equals("twi") ? twi : name.equals("streams") ? streams : ids,
                                    output.readBand(0,0,0,w.width(),w.height()).doubles());
                        }
                    }
                }
            }
        }
    }
}
