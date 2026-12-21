package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisibilityCliTest {
    @TempDir Path dir;
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    @BeforeEach
    void stack() throws IOException {
        var keys = GeoKeys.of(new short[]{1, 1, 1, 3, 1024, 0, 1, 1, 1025, 0, 1, 2, 3072, 0, 1, 2056},
                new double[0], "");
        var grid = RasterGrid.of(5, 3, -.5, 2.5, 1, -1, keys);
        var second = new BandMetadata(Optional.empty(), OptionalDouble.of(.5), OptionalDouble.of(10),
                Optional.of("m"), Optional.empty());
        var m = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-99), List.of(BandMetadata.EMPTY, second));
        RasterWriter.write(dir.resolve("stack.tif"), m, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, 2*w*h);
            for (int i = 0; i < w*h; i++) data.doubles()[2*i+1] = i == 14 ? -99 : i%w == 2 ? 4 : 0;
            return data;
        }, (x, y, w, h) -> {
            var bytes = new byte[w*h];
            Arrays.fill(bytes, (byte)255);
            bytes[1] = 0;
            return bytes;
        });
    }

    private String run(int expected, String command) {
        var out = new ByteArrayOutputStream();
        errors.reset();
        String[] args = ("visibility " + command).split(" ");
        if (args.length > 2 && args[2].equals("dem")) args[2] = dir.resolve("stack.tif").toString();
        if (args.length > 3 && !args[3].startsWith("-")) args[3] = dir.resolve(args[3]).toString();
        assertEquals(expected, TerrainCli.run(args, new PrintStream(out), new PrintStream(errors)), command + " " + errors);
        if (expected != 0) {
            assertEquals(0, out.size());
            assertTrue(errors.toString().contains(args[1]), errors.toString());
        }
        return out.toString();
    }

    @Test
    void reports() {
        String line = "line-of-sight dem --xy 0,1 --target 4,1 --radius 4";
        String yes = "state=visible\ndistanceMetres=4.0\n";
        assertEquals(yes, run(0, line));
        assertTrue(errors.toString().contains("assuming metres"));
        assertTrue(errors.toString().contains("no vertical CRS"));
        assertEquals(yes, run(0, line+" --observer-height 1.7 --target-height 0 --band 0"));
        assertEquals("state=blocked\ndistanceMetres=4.0\n", run(0, line+" --band 1"));
        assertEquals(yes, run(0, line+" --band 1 --target-height 4"));
        assertEquals(yes, run(0, line+" --band 1 --observer-height 4"));
        assertTrue(run(0, line+" --earth-radius 1").contains("blocked"));
        assertEquals(yes, run(0, line+" --earth-radius 1 --refraction-coefficient 1"));
        assertTrue(run(0, line.replace("radius 4", "radius 3")).contains("out-of-range"));
        assertTrue(run(0, line.replace(",1", ",2")).contains("unknown"));
        assertTrue(run(0, line.replace(",1", ",0")+" --band 1").contains("unknown"));
        String sky = "horizon dem --xy 0,1 --radius 4 --azimuths 90,270 --band 1 --observer-height 0";
        assertEquals("azimuthDegrees,elevationDegrees,distanceMetres\n90.0,45.0,2.0\n270.0,NaN,NaN\n", run(0, sky));
    }

    @Test
    void rasterFiles() throws IOException {
        String sites = " --observers 0,1,4,1 --radius 4 --band 1";
        String command = "cumulative-viewshed dem ";
        run(0, command+"a.tif"+sites+" --window 0,1,5,1 --observer-height 4,0 --threads 3 --tile 64,64");
        run(0, command+"b.tif"+sites+" --bounds 0,0.6,4,1.4 --observer-height 4 --cog --overview nearest");
        run(0, command+"c.tif"+sites+" --window 0,1,5,1 --target-height 4");
        for (String name : List.of("a.tif","b.tif","c.tif")) {
            try (var file = RasterReader.open(dir.resolve(name))) {
                assertEquals(RasterMetadata.RasterType.PixelIsPoint, file.metadata().rasterType());
                assertEquals(1, RasterGrid.from(file.metadata()).centerY(0));
                int side = name.equals("c.tif") ? 2 : 1;
                assertArrayEquals(new double[]{name.equals("a.tif") ? 1 : 2, side, 2, side, 2},
                        file.readBand(0, 0, 0, 5, 1).doubles());
            }
        }
        String map = "viewshed dem ";
        String opts = " --xy 0,1 --band 1 --radius 3 --nodata -9";
        run(0, map+"map.tif"+opts);
        try (var file = RasterReader.open(dir.resolve("map.tif"))) {
            assertEquals("visibility", file.metadata().bands().getFirst().description().orElseThrow());
            assertEquals(-9, file.metadata().noData().orElseThrow());
            assertEquals(-9, file.readBand(0, 1, 0, 1, 1).value(0));
        }
        run(0, map+"parts"+opts+" --tile-files 1,1 --start-tile 1");
        for (int i : new int[]{0, 1, 8, 9}) {
            Path part = dir.resolve("parts/%08d_tile_%05d_%05d.tif".formatted(i, i%5, i/5));
            if (i < 2) assertFalse(Files.exists(part));
            else try (var file = RasterReader.open(part)) {
                assertEquals(i == 8 ? 0 : -1, file.readBand(0, 0, 0, 1, 1).value(0));
            }
        }
    }

    @Test
    void helpAndInvalidCombinations() {
        assertTrue(run(0, "--help").contains("--observers"));
        for (String command : List.of("horizon", "line-of-sight", "viewshed", "cumulative-viewshed")) {
            String help = run(0, command+" --help");
            assertTrue(help.contains("--band") && help.contains("--radius"));
            assertEquals(command.endsWith("viewshed"), help.contains("--threads"));
            assertEquals(!command.equals("horizon"), help.contains("--target-height"));
        }
        String horizon = "horizon dem --xy 0,1 --radius 2 --azimuths 90";
        for (String extra : List.of("--band 2", "--radius 3", "--target-height 1", "--bounds 0,0,2,2",
                "--window 0,0,1,1", "--threads 2", "--observer-height 1,2", "--observer-height -1",
                "--band", "--compute-edges", "--refraction-coefficient 0", "--earth-radius NaN")) run(1,horizon+" "+extra);
        String count = "cumulative-viewshed dem out --observers 0,1,4,1 --radius 4";
        for (String extra : List.of("--xy 1,1", "--observer-height 1,2,3", "--nodata 0", "--nodata -1",
                "--nodata 1", "--nodata 2", "--cog --overview average", "--window 0,0,2,2 --bounds 0,0,1,1")) {
            run(1,count+" "+extra);
        }
        for (String bad : List.of("0,1,0,1", "0,1,2", "0,1,", "0,1,2,3")) run(1,count.replace("0,1,4,1",bad));
        run(1,"line-of-sight dem --xy 1,1 --target 2,1");
        run(1,"line-of-sight dem --xy 1,1 --radius 2");
        run(1,"viewshed dem out --xy 1,1 --radius 0");
        assertFalse(Files.exists(dir.resolve("out")));
    }
}
