package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.raster.RasterReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SolarCliTest {
    @TempDir Path dir;
    private static final String SITE = " --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354";
    private static final String DAY = SITE + " --start 2026-06-21T00:00:00Z --end 2026-06-22T00:00:00Z --step-seconds 300";
    private static final String ANGLES = " --sun-azimuth 180 --sun-elevation 30";
    private static final String LIGHT = " --dni 800 --dhi 100";
    private static final String CELL = " --radius 20 --window 145,121,1,1";
    private static final String DEM = " examples/fixtures/solothurn-dsm.tif ";
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    private String run(int expected, String command) {
        errors.reset();
        var out = new ByteArrayOutputStream();
        String[] args = ("solar "+command).split(" ");
        if (args.length > 3 && !args[1].equals("position")) args[3] = dir.resolve(args[3]).toString();
        int code = TerrainCli.run(args,new PrintStream(out),new PrintStream(errors));
        assertEquals(expected,code,command+" "+errors);
        if (expected == 1) {
            assertEquals(0,out.size());
            assertFalse(errors.toString().isBlank());
            assertFalse(Files.exists(dir.resolve("bad")));
        }
        return out.toString();
    }

    @Test
    void positionReport() {
        String cmd = "position"+SITE+" --time ";
        String noon = run(0,cmd+"2026-06-21T12:00:00Z");
        assertEquals(0,errors.size());
        assertEquals(noon,run(0,cmd+"2026-06-21T14:00:00+02:00"));
        assertTrue(noon.startsWith("trueAzimuthDegrees,gridAzimuthDegrees,elevationDegrees\n195.86734"));
        assertEquals(run(0,cmd+"2026-12-31T23:30:00Z"),run(0,cmd+"2027-01-01T00:30:00+01:00"));
        run(0,"position --latitude 0 --longitude -157 --time 2000-02-29T00:00:00Z");
        assertTrue(errors.toString().contains("grid north"));
        for (String t : List.of("2026-06-21T12:00:00","2026-06-21T12:00:00.0Z","2026-06-21T12:00:60Z",
                "2026-02-29T12:00:00Z","2026-12-31T24:00:00Z","2100-01-01T00:00:00Z","1900-01-01T00:00:00+01:00")) {
            run(1,cmd+t);
        }
        for (String flag : List.of("--band 0","--window 0,0,1,1","--bounds 1,2,3,4","--latitude 1","--tile 16,16",
                "--threads 1","--start-tile 1","--radius 1","--sun-elevation 10","--grid_convergence 1","-b 0")) {
            run(1,cmd+"2026-06-21T12:00:00Z "+flag);
        }
        assertFalse(run(0,"position --help").contains("--band"));
    }

    private double[] check(String name, String quantity, String unit, double... expected) throws IOException {
        try (var r = RasterReader.open(dir.resolve(name))) {
            var m = r.metadata();
            assertEquals(expected.length,m.bandCount());
            var prefix = new String[]{"direct_","diffuse_","total_"};
            var actual = r.readBands(0,0,1,1).doubles();
            for (int i=0;i<expected.length;i++) {
                var band = m.bands().get(i);
                assertEquals(unit,band.unit().orElseThrow());
                assertEquals((expected.length == 1 ? "" : prefix[i])+quantity,band.description().orElseThrow());
            }
            assertArrayEquals(expected,actual,1e-7);
            return actual;
        }
    }

    @Test
    void solothurnAndOptions() throws IOException {
        run(0,"shadow-mask"+DEM+"mask"+ANGLES+CELL);
        check("mask","shadow_mask","1",1);
        run(0,"sunshine-duration"+DEM+"hours"+DAY+CELL);
        check("hours","sunshine_duration","h",605./60);
        run(0,"sunshine-duration"+DEM+"offset"+CELL+SITE
                +" --start 2026-06-21T13:00:00+01:00 --end 2026-06-21T14:10:01+02:00 --step-seconds 300");
        check("offset","sunshine_duration","h",601./3600);
        run(0,"irradiation"+DEM+"day"+DAY+CELL+LIGHT);
        check("day","irradiation","Wh/m2",5489.660014884,1043.583940254,6533.243955138);
        String power = "irradiance"+DEM;
        run(0,power+"p"+ANGLES+CELL+LIGHT);
        double d=66.25929779391186;
        double[] p=check("p","irradiance","W/m2",0,d,d);
        run(0,power+"explicit"+ANGLES+LIGHT+" --radius 20 --band 0 --bounds 2607622.5,1228789,2607623,1228789.5"
                +" --sky-model uniform --directions 32 --method zevenbergen-thorne");
        assertArrayEquals(p,check("explicit","irradiance","W/m2",p));
        run(0,power+"sky"+ANGLES+LIGHT+CELL+" --sky-model overcast");
        check("sky","irradiance","W/m2",0,72.7979892853,72.7979892853);
        run(0,power+"more"+ANGLES+LIGHT+CELL+" --directions 64");
        check("more","irradiance","W/m2",0,66.2143857252,66.2143857252);
        run(0,power+"horn"+ANGLES+LIGHT+CELL+" --method horn");
        try (var r=RasterReader.open(dir.resolve("horn"))) {
            assertNotEquals(d,r.readBand(1,0,0,1,1).value(0),1e-6);
        }
        String parts = "shadow-mask"+DEM+"parts"+ANGLES+" --radius 20 --window 145,121,2,1 --tile-files 1,1";
        run(0,parts);
        var last = dir.resolve("parts/00000001_tile_00001_00000.tif");
        byte[] before = Files.readAllBytes(last);
        Files.delete(last);
        run(0,parts+" --start-tile 1");
        assertArrayEquals(before,Files.readAllBytes(last));
        run(1,power+"p"+ANGLES+CELL+LIGHT);
        check("p","irradiance","W/m2",p);
    }

    @Test
    void rejectInvalidOptionsBeforeWriting() {
        for (String cmd : List.of("shadow-mask","sunshine-duration","irradiance","irradiation")) {
            assertTrue(run(0,cmd+" --help").contains("--radius"));
            String base = cmd+DEM+"bad"+CELL;
            String valid = base+(cmd.equals("sunshine-duration") || cmd.equals("irradiation") ? DAY : ANGLES)
                    +(cmd.startsWith("irradi") ? LIGHT : "");
            run(1,base);
            for (String option : List.of("--compute-edges","--compute-shadow","--time 2026-06-21T00:00:00Z",
                    "--nodata 0","--band 1","--xy 1,2","--z-factor 1")) run(1,valid+" "+option);
        }
        String mask = "shadow-mask"+DEM+"bad"+CELL+ANGLES;
        for (String option : List.of("--dni 2","--directions 10","--nodata 1","--latitude 0","--cog --overview average"))
            run(1,mask+" "+option);
        String power = "irradiance"+DEM+"bad"+CELL+ANGLES;
        for (String option : List.of("--dni 1","--dhi 1","--dni 0 --dhi 0 --directions 3",
                "--dni 0 --dhi 0 --sky-model overcast","--dni 0 --dhi 2 --method central"))
            run(1,power+" "+option);
        for (String step : List.of("0","-1","1.5","2147483648")) {
            run(1,"sunshine-duration"+DEM+"bad"+CELL+DAY.replace("300",step));
        }
    }
}
