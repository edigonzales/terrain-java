package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MeasurementCliTest {
    @TempDir Path dir;
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    private void stack(boolean mask) throws IOException {
        var grid = RasterGrid.of(4, 3, 0, 3, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var second = new BandMetadata(Optional.empty(), OptionalDouble.of(0.5), OptionalDouble.of(10),
                Optional.of("m"), Optional.empty());
        var m = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-99), List.of(BandMetadata.EMPTY, second));
        RasterWriter.write(dir.resolve("stack.tif"), m, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, 2*w*h);
            for (int i = 0; i < w*h; i++) data.doubles()[2*i+1] = i == 11 ? -99 : 2*(i%w);
            return data;
        }, (x, y, w, h) -> {
            var bytes = new byte[w*h];
            Arrays.fill(bytes, (byte)255);
            if (mask) bytes[5]=0;
            return bytes;
        });
    }

    private String run(int expected, String command) {
        var out = new ByteArrayOutputStream();
        errors.reset();
        String[] args = ("measurement " + command).split(" ");
        if (args.length > 2 && args[2].equals("dem")) args[2] = dir.resolve("stack.tif").toString();
        assertEquals(expected, TerrainCli.run(args, new PrintStream(out), new PrintStream(errors)), command + " " + errors);
        if (expected != 0) {
            assertEquals(0, out.size());
            assertTrue(errors.toString().contains(args[1]), errors.toString());
        }
        return out.toString();
    }

    @Test
    void defaultsBandScaleMaskAndCrop() throws IOException {
        stack(false);
        String flat = "validAreaM2=6.0\nmissingAreaM2=0.0\nsurfaceAreaM2=6.0\n";
        String csv = "lineId,elevationMetres,vertexIndex,x,y\n";
        assertEquals(flat, run(0,"surface-area dem"));
        assertTrue(errors.toString().contains("assuming metres"));
        assertTrue(errors.toString().contains("no vertical CRS"));
        assertEquals(flat, run(0,"surface-area dem --band 0 --window 0,0,4,3"));
        assertEquals(csv, run(0,"contours dem --interval 1"));
        String section = "profile dem --line 0.5,2.5,1.5,2.5 --spacing 0.5 --band 1";
        String elevations = run(0, section);
        assertEquals("distanceMetres,x,y,elevationMetres\n0.0,0.5,2.5,10.0\n0.5,1.0,2.5,10.5\n1.0,1.5,2.5,11.0\n", elevations);
        assertEquals(elevations, run(0, section+" --interpolation bilinear"));
        assertEquals(elevations.replace("10.5","11.0"), run(0, section+" --interpolation nearest"));
        String volume = "volume dem --band 1 --vertical-epsg 5728";
        assertEquals("verticalEpsg=5728\nvalidAreaM2=5.0\nmissingAreaM2=1.0\naboveM3=6.5\n",
                run(0, volume+" --reference-height 10"));
        assertTrue(errors.toString().contains("using EPSG 5728"));
        assertTrue(run(0, volume+" --plane 0.5,2.5,10,1,0").endsWith("aboveM3=0.0\n"));
        String contours = "contours dem --band 1 --interval 2";
        assertEquals(run(0, contours), run(0, contours+" --base 0"));
        assertTrue(run(0, contours+" --base 1").startsWith(csv+"0,11.0,0,1.5,2.5\n"));
        for (String cmd : List.of("surface-area dem --band 1", volume+" --reference-height 9", contours)) {
            assertEquals(run(0, cmd+" --window 1,0,3,2"), run(0, cmd+" --bounds 1.2,1.1,4,3"));
        }
    }

    @Test
    void maskExcludesAllTouchingRectangles() throws IOException {
        stack(true);
        assertTrue(run(0,"surface-area dem --band 1").startsWith("validAreaM2=1.0\nmissingAreaM2=5.0\n"));
        assertTrue(run(0,"volume dem --band 1 --reference-height 10 --vertical-epsg 5728").endsWith("aboveM3=2.5\n"));
        assertTrue(run(0,"profile dem --band 1 --line 1.5,1.5,3.5,0.5 --spacing 3").lines().skip(1).allMatch(s -> s.endsWith("NaN")));
        assertEquals(1, run(0,"contours dem --interval 1 --band 1 --window 0,0,3,3").lines().count());
    }

    @Test
    void helpAndFailures() throws IOException {
        stack(false);
        assertTrue(run(0,"--help").contains("--interval"));
        assertFalse(run(0,"profile --help").contains("--window"));
        for (String cmd : List.of("profile","surface-area","volume","contours")) {
            String help = run(0, cmd+" --help");
            assertTrue(help.contains("--band"));
            assertFalse(help.contains("--threads"));
        }
        for (String option : List.of("--interval", "--band", "--base")) {
            run(1,"contours dem " + (option.equals("--interval") ? "" : "--interval 1 ") + option + " bad");
            assertTrue(errors.toString().contains(option));
        }
        for (String cmd : List.of("surface-area dem --window 0,0,1,2","surface-area dem --band 2",
                "surface-area dem --bounds 0,0,2,2 --window 0,0,2,2","surface-area dem --threads 2",
                "surface-area dem --compute-edges","profile dem --window 0,0,2,2","profile dem --bounds 1,1,2,2",
                "profile dem --line 1,1,2 --spacing 1","profile dem --line 1,1,2,2 --spacing 1 --interpolation cubic",
                "profile dem --line 1,1,1,1 --spacing 1","profile dem --spacing 1","profile dem --line 1,1,2,2",
                "volume dem","volume dem --plane 1,2,3","volume dem --reference-height 2",
                "volume dem --reference-height 2 --vertical-epsg 2056","volume dem --plane 0,0,0,1,0 --reference-height 0",
                "contours dem --interval 1 --interval 2","contours dem --interval 0","contours dem --base 0",
                "contours dem --interval","contours dem --interval 1 --base NaN","contours dem --cog")) run(1, cmd);
    }
}
