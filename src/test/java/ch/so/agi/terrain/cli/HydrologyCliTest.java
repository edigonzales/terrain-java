package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.hydrology.Hydrology;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HydrologyCliTest {
    @TempDir Path dir;

    private String run(int status, String command) {
        String[] args = ("hydrology " + command).split(" ");
        if (args.length > 3) {
            args[2] = dir.resolve(args[2]).toString();
            args[3] = dir.resolve(args[3]).toString();
            int end = args[1].equals("hand") ? 6 : args[1].equals("twi") ? 5 : 4;
            for (int i = 4; i < Math.min(end, args.length); i++) args[i] = dir.resolve(args[i]).toString();
        }
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        assertEquals(status, TerrainCli.run(args, stream, stream), command + " " + log);
        return log.toString();
    }

    private void stack(String name, int width, double[] values, BandMetadata band, int gap, double marker) throws IOException {
        var keys = GeoKeys.of(new short[]{1,1,1,4, 1024,0,1,1, 1025,0,1,2, 3072,0,1,2056, 4096,0,1,5728},
                new double[0], "");
        var grid = RasterGrid.of(width, values.length/width, 0, 10, 1, -1, keys);
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(marker),
                List.of(BandMetadata.EMPTY, band));
        RasterWriter.write(dir.resolve(name), metadata, RasterWriter.Options.DEFAULT, (x,y,w,h) -> {
            var samples = new RasterSamples(SampleType.Float64, 2*w*h);
            for (int i = 0; i < values.length; i++) samples.doubles()[2*i+1] = values[i];
            return samples;
        }, (x,y,w,h) -> {
            var mask = new byte[w*h];
            Arrays.fill(mask, (byte)255);
            if (gap >= 0) mask[gap] = 0;
            return mask;
        });
    }

    private double[] read(String name) throws IOException {
        try (var file = RasterReader.open(dir.resolve(name))) {
            var m = file.metadata();
            assertEquals(2, m.geoKeys().shortValue(1025).orElseThrow());
            assertEquals(SampleType.Float64, m.sampleType());
            assertEquals(1, m.bandCount());
            assertEquals(1, m.bands().getFirst().scale().orElse(1));
            assertEquals(0, m.bands().getFirst().offset().orElse(0));
            return file.readBand(0, 0, 0, m.width(), m.height()).doubles();
        }
    }

    @Test
    void physicalHeightsAndGaps() throws IOException {
        double[] z = new double[25];
        Arrays.fill(z, 8);
        z[12] = 0;
        z[7] = 2;
        z[2] = -2;
        z[24] = -99;
        var scaled = new BandMetadata(Optional.empty(), OptionalDouble.of(.5), OptionalDouble.of(10),
                Optional.of("m"), Optional.empty());
        stack("dam", 5, z, scaled, 16, -99);
        try (var source = RasterReader.open(dir.resolve("dam"))) {
            var dem = Hydrology.on(new ElevationBand(source, 1));
            assertEquals(1, dem.depressionDepth().samples().value(12));
            assertThrows(IllegalArgumentException.class, () -> Hydrology.flowAccumulation(source, 1));
        }
        run(0, "depression-depth dam depth --band 1 --nodata-edge barrier");
        assertEquals(1, read("depth")[12]);
        assertTrue(Double.isNaN(read("depth")[16]));
        assertTrue(Double.isNaN(read("depth")[24]));
        run(0, "depression-depth dam open --band 1 --nodata-edge outlet");
        assertEquals(0, read("open")[12]);
        run(0, "fill-depressions dam fill --band 1 --max-depth 1");
        run(0, "fill-depressions dam skip --band 1 --max-depth 0.99");
        assertEquals(11, read("fill")[12]);
        assertEquals(10, read("skip")[12]);
        run(0, "breach-depressions dam cut --band 1 --max-depth 1 --max-length 2");
        run(0, "breach-depressions dam long --band 1 --max-length 1.99");
        run(0, "breach-depressions dam deep --band 1 --max-depth 0.99");
        assertEquals(10, read("cut")[7]);
        assertEquals(11, read("long")[7]);
        assertEquals(11, read("deep")[7]);
        run(0, "flow-direction fill route");
        run(0, "flow-direction fill explicit --flats route --band 0");
        run(0, "flow-direction fill stop --flats stop");
        assertArrayEquals(read("route"), read("explicit"));
        assertEquals(128, read("route")[12]);
        assertEquals(0, read("stop")[12]);
        run(0, "flow-accumulation route cells");
        run(0, "flow-accumulation route count --unit cells");
        assertArrayEquals(read("cells"), read("count"));
        for (String file : List.of("depth", "fill", "cut", "route", "cells")) {
            try (var input = RasterReader.open(dir.resolve(file))) {
                assertEquals(file.equals("fill") || file.equals("cut") ? 5728 : 0,
                        input.metadata().geoKeys().shortValue(4096).orElse(0));
            }
        }
    }

    @Test
    void completeNetworkBeforeWindowOrTileSelection() throws IOException {
        stack("chain", 5, new double[]{5,4,3,2,1}, BandMetadata.EMPTY, -1, -99);
        run(0, "flow-direction chain arrows --band 1");
        assertArrayEquals(new double[]{2,2,2,2,0}, read("arrows"));
        assertTrue(run(0, "flow-direction chain last --band 1 --window 4,0,1,1").contains("cropped"));
        assertEquals(0, read("last")[0]);
        for (String cmd : List.of("flow-direction", "depression-depth")) {
            run(0, cmd+" chain "+cmd+" --band 1 --tile-files 1,1");
            assertEquals(0, read(cmd+"/00000004_tile_00004_00000.tif")[0]);
        }
        run(0, "flow-accumulation arrows parts --tile-files 2,1");
        for (int i = 0; i < 3; i++) {
            String name = "parts/%08d_tile_%05d_00000.tif".formatted(i,i);
            assertArrayEquals(i == 2 ? new double[]{5} : new double[]{2*i+1,2*i+2}, read(name));
        }
        String last = "parts/00000002_tile_00002_00000.tif";
        Files.delete(dir.resolve(last));
        run(0, "flow-accumulation arrows parts --tile-files 2,1 --start-tile 2");
        assertEquals(5, read(last)[0]);
        stack("codes", 5, new double[]{2,2,2,2,0}, BandMetadata.EMPTY, -1, -99);
        run(0, "flow-accumulation codes window --band 1 --window 4,0,1,1");
        run(0, "flow-accumulation codes bounds --band 1 --bounds 4,9,5,10 --unit m2");
        assertEquals(5, read("window")[0]);
        assertEquals(5, read("bounds")[0]);
        run(1, "flow-accumulation arrows bounds");
        assertEquals(5, read("bounds")[0]);
        stack("cycle", 4, new double[]{0,2,2,32}, BandMetadata.EMPTY, -1, -99);
        assertTrue(run(1, "flow-accumulation cycle bad --band 1 --window 0,0,1,1").contains("cycle at column 2"));
        assertFalse(Files.exists(dir.resolve("bad")));
    }

    @Test
    void invalidOptionsAndDirectionMetadata() throws IOException {
        stack("a", 1, new double[]{0}, BandMetadata.EMPTY, -1, -99);
        assertFalse(run(0, "flow-accumulation --help").contains("--nodata-edge"));
        assertTrue(run(0, "breach-depressions --help").contains("--max-length"));
        for (var opt : List.of("--band 2", "-b 1", "--flats fill", "--compute-edges", "--nodata-edge open",
                "--nodata_edge outlet", "--nodata 0", "--nodata 128", "--cog --overview average", "--unit m2")) {
            run(1, "flow-direction a bad "+opt);
        }
        for (var opt : List.of("--unit area", "--flats route", "--nodata-edge outlet", "--cog --overview average")) {
            run(1, "flow-accumulation a bad "+opt);
        }
        for (var opt : List.of("--max-depth -1", "--max-depth NaN", "--max-length 0", "--max-length Infinity")) {
            run(1, "breach-depressions a bad "+opt);
        }
        run(1, "depression-depth a bad --max-depth 1");
        run(1, "depression-depth a bad --nodata 0");
        run(1, "fill-depressions a bad --max-length 1");
        run(1, "fill-depressions a bad --max-depth -1");
        stack("zero", 1, new double[]{0}, BandMetadata.EMPTY, -1, 0);
        run(1, "flow-accumulation zero bad");
        stack("hole", 2, new double[]{2,0}, BandMetadata.EMPTY, 1, -99);
        run(1, "flow-accumulation hole bad --band 1");
        for (int i = 0; i < 3; i++) {
            var band = new BandMetadata(Optional.empty(), OptionalDouble.of(i == 0 ? 2 : 1),
                    OptionalDouble.of(i == 1 ? 1 : 0), Optional.of(i == 2 ? "m" : "1"), Optional.empty());
            stack("stack"+i, 1, new double[]{0}, band, -1, -99);
            run(1, "flow-accumulation stack"+i+" bad --band 1");
        }
        assertFalse(Files.exists(dir.resolve("bad")));
    }

    private BandMetadata units(String unit, double scale, double offset) {
        return new BandMetadata(Optional.empty(), OptionalDouble.of(scale), OptionalDouble.of(offset),
                Optional.of(unit), Optional.empty());
    }

    @Test
    void streamsWatershedsAndSpecificArea() throws IOException {
        stack("d8",5,new double[]{2,2,2,2,0},BandMetadata.EMPTY,-1,-99);
        run(0,"flow-accumulation d8 area --band 1 --unit m2");
        run(0,"flow-accumulation d8 sca --band 1 --unit m");
        run(0,"flow-accumulation d8 same --band 1 --unit m --flow-width 1");
        run(0,"flow-accumulation d8 half --band 1 --unit m --flow-width 2");
        assertArrayEquals(read("sca"), read("same"));
        assertArrayEquals(new double[]{.5,1,1.5,2,2.5},read("half"));
        run(0,"streams area net --min-area 2");
        assertArrayEquals(new double[]{0,1,1,1,1},read("net"));
        run(0,"watershed d8 one --band 1 --xy 2,10");
        run(0,"watershed d8 other --band 1 --xy 2,10 --snap-distance 0");
        assertArrayEquals(new double[]{0,0,0,-1,-1},read("one"));
        assertArrayEquals(read("one"),read("other"));
        run(0,"watershed d8 pair --band 1 --outlets 2,10,4,10 --window 1,0,3,1");
        assertArrayEquals(new double[]{0,0,1},read("pair"));
        String log = run(0,"watershed d8 snap --band 1 --xy 0.5,9.5 --snap-distance 2 --min-area 3 --bounds 0,9,2,10");
        assertTrue(log.contains("outlet 0 at column 2, row 0, centre 2.5,9.5, distance 2.0 m"));
        assertArrayEquals(new double[]{0,0},read("snap"));
        run(0,"watershed d8 parts --band 1 --xy 2,10 --tile-files 2,1");
        assertArrayEquals(new double[]{0,0},read("parts/00000000_tile_00000_00000.tif"));
        assertEquals(-1,read("parts/00000002_tile_00002_00000.tif")[0]);
        run(0,"streams area zero --min-area 6 --tile-files 2,1 --start-tile 1");
        assertArrayEquals(new double[]{0,0},read("zero/00000001_tile_00001_00000.tif"));
        assertFalse(Files.exists(dir.resolve("zero/00000000_tile_00000_00000.tif")));
        run(1,"streams area net --min-area 6");
        assertArrayEquals(new double[]{0,1,1,1,1},read("net"));
        try (var input = RasterReader.open(dir.resolve("d8")); var sca = RasterReader.open(dir.resolve("sca"))) {
            assertArrayEquals(read("half"),Hydrology.specificContributingArea(input,1,2).samples().doubles());
            assertEquals("m",sca.metadata().bands().getFirst().unit().orElseThrow());
            assertEquals("specific_contributing_area",sca.metadata().bands().getFirst().description().orElseThrow());
        }
    }

    @Test
    void scaledAreaAndSlopeRespectBothMasksAndFlatCells() throws IOException {
        stack("sca",9,new double[]{2,0,-1,22,2,-99,2,2,2},units("m",.5,1),6,-99);
        stack("rise",9,new double[]{50,50,50,50,0,50,50,-99,50},units("percent",2,0),8,-99);
        stack("degrees",9,new double[]{90,90,90,90,0,90,90,-99,90},units("degree",.5,0),8,-99);
        double x = Double.NaN;
        double[] expected = {Math.log(2),0,Math.log(.5),Math.log(12),x,x,x,x,x};
        for (String slope : List.of("rise","degrees")) {
            run(0,"twi sca "+slope+" wet-"+slope+" --sca-band 1 --slope-band 1 --threads 3 --cog --overview average");
            assertArrayEquals(expected,read("wet-"+slope),1e-14);
            try (var file = RasterReader.open(dir.resolve("wet-"+slope))) {
                assertEquals("topographic_wetness_index",file.metadata().bands().getFirst().description().orElseThrow());
                assertFalse(file.metadata().geoKeys().shortValue(4096).isPresent());
            }
        }
        stack("area",4,new double[]{0,2,4,-99},units("m2",.5,1),2,-99);
        run(0,"streams area selected --band 1 --min-area 2");
        assertArrayEquals(new double[]{0,1,x,x},read("selected"));
    }

    @Test
    void rejectAmbiguousOptionsAndInvalidGlobalGraph() throws IOException {
        stack("d",4,new double[]{0,2,2,32},BandMetadata.EMPTY,-1,-99);
        assertTrue(run(1,"watershed d bad --band 1 --xy 0,10 --window 0,0,1,1").contains("cycle"));
        for (var extra : List.of("", "--outlets 0,10", "--outlets 0,10,2", "--xy 0,10,1,10",
                "--xy 0,10 --outlets 0,10,2,10", "--xy 0,10 --min-area 1", "--xy 0,10 --snap-distance 1",
                "--xy 0,10 --snap-distance 0 --min-area 1", "--xy 0,10 --snap-distance -1",
                "--xy 0,10 --snap-distance 1 --min-area 2", "--xy 0,10 --nodata 0", "--xy 0,10 --nodata -1",
                "--xy 0,10 --cog --overview average","--xy 0,10 --snap_distance 1")) run(1,"watershed d bad "+extra);
        for (var extra : List.of("--flow-width 1", "--unit m2 --flow-width 1",
                "--unit cells --flow-width 1", "--unit m --flow-width 0", "--unit m --flow-width NaN")) {
            run(1,"flow-accumulation d bad "+extra);
        }
        run(0,"flow-accumulation d area --unit m2");
        run(0,"flow-accumulation d sca --unit m");
        for (var extra : List.of("", "--min-area -1","--min-area 0", "--min-area 1 --nodata 0",
                "--min-area 1 --nodata 1","--min-area 1 --cog --overview average","--min-area 1 --band 1")) {
            run(1,"streams area bad "+extra);
        }
        run(1,"streams sca bad --min-area 1");
        run(1,"streams d bad --min-area 1");
        stack("angle",4,new double[]{45,45,45,45},units("degree",1,0),-1,-99);
        for (var extra : List.of("--band 0","--sca-band 1",
                "--unit degree","--compute-edges","--min-area 1","--slope-band 1")) {
            run(1,"twi sca angle bad --slope-band 1 "+extra);
        }
        run(1,"twi sca angle bad --slope-band 2");
        run(1,"twi sca angle bad --slope-band -1");
        run(1,"twi sca angle");
        run(1,"twi area angle bad --slope-band 1");
        run(1,"twi sca area bad");
        run(1,"twi angle sca bad --sca-band 1");
        assertFalse(Files.exists(dir.resolve("bad")));
        assertFalse(run(0,"twi --help").contains("--band "));
        assertTrue(run(0,"streams --help").contains("--min-area"));
        assertTrue(run(0,"watershed --help").contains("--snap-distance"));
    }

    @Test
    void independentHandBandsAndCompleteGraphValidation() throws IOException {
        var grid = RasterGrid.of(5,1,0,10,1,-1,GeoKeys.of(new short[]{1,1,1,3, 1024,0,1,1,
                1025,0,1,2, 3072,0,1,2056}, new double[0], ""));
        var bands = List.of(units("m",1,0), units("m",.5,10), units("m",2,-10));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-99), bands);
        RasterWriter.write(dir.resolve("dem"), metadata, RasterWriter.Options.DEFAULT, (x,y,w,h) -> {
            var samples = new RasterSamples(SampleType.Float64, 3*w*h);
            for (int i=0; i<5; i++) Arrays.fill(samples.doubles(),3*i,3*i+3,5-i);
            return samples;
        });
        stack("d8",5,new double[]{2,2,2,2,0},BandMetadata.EMPTY,-1,-99);
        run(0,"flow-accumulation d8 area --unit m2 --band 1");
        run(0,"streams area net --min-area 5");
        String hand = "hand dem d8 net ";
        for (int i=0; i<3; i++) {
            run(0,hand+"result"+i+" --direction-band 1 --stream-band 0 --dem-band "+i);
            double scale = bands.get(i).scale().orElseThrow();
            assertArrayEquals(new double[]{4*scale,3*scale,2*scale,scale,0},read("result"+i));
        }
        stack("mask",5,new double[]{0,0,0,0,1},BandMetadata.EMPTY,-1,-99);
        run(0,"flow-direction dem arrows");
        run(0,"hand dem arrows mask window --stream-band 1 --window 1,0,3,1");
        run(0,"hand dem arrows net bounds --bounds 1,9,4,10");
        assertArrayEquals(new double[]{3,2,1},read("window"));
        assertArrayEquals(read("window"),read("bounds"));
        run(1,"hand dem arrows net bounds");
        stack("cycle",5,new double[]{0,0,0,2,32},BandMetadata.EMPTY,-1,-99);
        assertTrue(run(1,"hand dem cycle net bad --direction-band 1 --window 0,0,1,1").contains("cycle"));
        stack("hole",5,new double[5],BandMetadata.EMPTY,3,-99);
        stack("scaled",5,new double[5],units("1",2,0),-1,-99);
        stack("marker",5,new double[5],BandMetadata.EMPTY,-1,1);
        for (String invalid : List.of("hole","scaled","marker")) {
            run(1,"hand dem arrows "+invalid+" bad --stream-band 1");
            run(1,"hand dem "+invalid+" net bad --direction-band 1");
        }
        for (String extra : List.of("--band 0","--min-area 1","--flats stop","--nodata-edge barrier",
                "--compute-edges","--dem-band 3","--direction-band -1","--stream-band 2","--nodata 0",
                "--dem_band 0","--dem-band 0 --dem-band 1")) run(1,"hand dem arrows net bad "+extra);
        run(1,"hand dem arrows net");
        assertFalse(run(0,"hand --help").contains("--band "));
        assertTrue(run(0,"hand --help").contains("--stream-band"));
        assertFalse(Files.exists(dir.resolve("bad")));
    }

    @Test
    void distributedFlowOptionsAndResumption() throws IOException {
        stack("split",3,new double[]{9,10,8},units("m",.5,5),-1,-99);
        String cmd = "mfd-accumulation split ";
        run(0,cmd+"cells --band 1");
        run(0,cmd+"same --band 1 --unit cells --exponent 1.1 --flats stop");
        assertArrayEquals(read("cells"),read("same"));
        run(0,cmd+"area --band 1 --unit m2 --exponent 2");
        assertArrayEquals(new double[]{1.2,1,1.8},read("area"),1e-14);
        run(0,cmd+"wide --band 1 --unit m --flow-width 2 --exponent 2");
        assertArrayEquals(new double[]{.6,.5,.9},read("wide"),1e-14);
        run(0,cmd+"open --band 1 --flats route --nodata-edge outlet");
        assertArrayEquals(read("cells"),read("open"));
        for (String extra : List.of("--exponent 0","--exponent -1","--exponent NaN","--exponent Infinity",
                "--exponent 1 --exponent 2","--flats auto","--nodata-edge outlet","--flats stop --nodata-edge barrier",
                "--unit m2 --flow-width 1","--flow-width 1","--unit m --flow-width 0","--direction-band 0",
                "--compute-edges","--cog --overview average","--nodata 1")) run(1,cmd+"bad "+extra);
        assertTrue(run(0,"mfd-accumulation --help").contains("--exponent"));
        assertFalse(Files.exists(dir.resolve("bad")));
        stack("row",5,new double[]{5,4,3,2,1},BandMetadata.EMPTY,-1,-99);
        run(0,"flow-direction row d8 --band 1");
        run(0,"flow-accumulation d8 total --unit m2");
        run(0,"streams total network --min-area 5");
        for (boolean hand : List.of(true,false)) {
            String folder = hand ? "heights" : "counts";
            String parts = (hand ? "hand row d8 network " : "mfd-accumulation row ") + folder
                    + (hand ? " --dem-band 1" : " --band 1") + " --tile-files 2,1";
            run(0,parts);
            assertEquals(hand ? 4 : 1,read(folder+"/00000000_tile_00000_00000.tif")[0]);
            String last = folder+"/00000002_tile_00002_00000.tif";
            Files.delete(dir.resolve(last));
            run(0,parts+" --start-tile 2");
            assertEquals(hand ? 0 : 5,read(last)[0]);
        }
    }
}
