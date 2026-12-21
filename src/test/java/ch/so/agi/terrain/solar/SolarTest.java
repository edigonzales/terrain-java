package ch.so.agi.terrain.solar;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;
import ch.so.agi.terrain.relief.Relief.SkyModel;
import ch.so.agi.terrain.solar.Solar.*;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SolarTest {
    @TempDir Path dir;
    private int id;
    private static final Site SITE = new Site(47.21, 7.539243, .07354);
    private static final Instant NOON = Instant.parse("2026-06-21T12:00:00Z");
    private static final Window CELL = new Window(2,2,1,1);
    private static final Radiation LIGHT = new Radiation(800,100);

    private RasterReader raster(int width, double... z) throws IOException {
        var grid = RasterGrid.of(width,z.length/width,0,100,1,-1,GeoKeys.projected(2056,OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid,SampleType.Float64,OptionalDouble.of(-9999),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        Path path = dir.resolve(++id+".tif");
        RasterWriter.write(path,metadata,RasterWriter.Options.DEFAULT,(x,y,w,h) -> {
            var samples = new RasterSamples(SampleType.Float64,w*h);
            for (int i=0;i<h;i++) System.arraycopy(z,(i+y)*width+x,samples.doubles(),i*w,w);
            return samples;
        });
        return RasterReader.open(path);
    }

    @Test
    void ridgeTangentAndSearchLimit() throws IOException {
        var z = new double[21];
        Arrays.fill(z,100);
        z[10]=110;
        var first = new Window(0,0,1,1);
        try (var dem = raster(21,z)) {
            var terrain = Solar.on(dem,20);
            for (int h : new int[]{44,45,46}) {
                assertEquals(h>45 ? 0 : 1,terrain.shadowMask(first,90,h).value(0));
            }
            assertEquals(0,Solar.on(dem,9).shadowMask(first,90,44).value(0));
            assertEquals(1,Solar.on(dem,10).shadowMask(first,90,44).value(0));
            assertTrue(Double.isNaN(terrain.shadowMask(first,270,44).value(0)));
            assertEquals(1,terrain.shadowMask(first,270,0).value(0));
            assertEquals(0,terrain.shadowMask(first,270,90).value(0));
        }
        z[19]=-9999;
        try (var dem = raster(21,z)) {
            assertTrue(Double.isNaN(Solar.on(dem,20).shadowMask(first,90,44).value(0)));
        }
    }

    @Test
    void solarCoordinatesAndNorth() {
        String[] utc = {"03-20T06","06-21T00","06-21T04","06-21T12","06-21T18","12-21T12"};
        double[] a = {94.252924,6.900821,57.804064,195.867343,291.192060,187.783718};
        double[] h = {3.732948,-19.064126,2.828002,65.558316,12.424577,18.984979};
        for (int i=0;i<utc.length;i++) {
            var sun = Solar.position(SITE,Instant.parse("2026-"+utc[i]+":00:00Z"));
            assertEquals(a[i],sun.trueAzimuthDegrees(),1e-6);
            assertEquals(a[i]-.07354,sun.gridAzimuthDegrees(),1e-6);
            assertEquals(h[i],sun.elevationDegrees(),1e-6);
        }
        var zenith = Solar.position(new Site(-23.033503799852458, .8257934350725691),
                Instant.parse("2000-01-01T12:00:00Z"));
        assertEquals(90,zenith.elevationDegrees(),1e-12);
        if (zenith.elevationDegrees() == 90) {
            assertTrue(Double.isNaN(zenith.trueAzimuthDegrees()));
            assertTrue(Double.isNaN(zenith.gridAzimuthDegrees()));
        }
        var t = NOON.minusSeconds(43200);
        assertEquals(356.900821,Solar.position(new Site(47.21,7.539243,10),t).gridAzimuthDegrees(),1e-6);
        assertEquals(16.900821,Solar.position(new Site(47.21,7.539243,-10),t).gridAzimuthDegrees(),1e-6);
        assertTrue(Solar.position(new Site(69.65,18.96),t).elevationDegrees()>0);
        assertTrue(Solar.position(new Site(69.65,18.96),Instant.parse("2026-12-21T12:00:00Z")).elevationDegrees()<0);
    }

    @Test
    void flatSurfaceAndPartialStep() throws IOException {
        try (var dem = raster(5,new double[25])) {
            var terrain = Solar.on(dem,2);
            for (int step : new int[]{300,900}) {
                var period = new Interval(NOON,NOON.plusSeconds(601),step);
                assertEquals(601./3600,terrain.sunshineDuration(CELL,SITE,period).value(0));
            }
            var hours = new Interval(NOON,NOON.plusSeconds(7200),300);
            assertArrayEquals(new double[]{0,200,200},terrain.irradiation(CELL,SITE,hours,new Radiation(0,100)).doubles(),1e-10);
            for (var sky : SkyModel.values()) {
                var light = new Radiation(800,100,sky,32,GradientMethod.ZEVENBERGEN_THORNE);
                assertArrayEquals(new double[]{400,100,500},terrain.irradiance(CELL,180,30,light).doubles(),1e-10);
            }
        }
    }

    @Test
    void tiltedAndPartlyKnownComponents() throws IOException {
        double[] z=new double[25];
        for (int i=0;i<z.length;i++) z[i]=i%5;
        try (var dem=raster(5,z)) {
            var terrain=Solar.on(dem,2);
            assertArrayEquals(new double[]{800,85.35533905932738,885.35533905932738},
                    terrain.irradiance(CELL,270,45,LIGHT).doubles(),1e-10);
            var edge=new Window(3,2,1,1);
            assertArrayEquals(new double[]{0,Double.NaN,Double.NaN},terrain.irradiance(edge,90,20,LIGHT).doubles());
            assertArrayEquals(new double[]{800,Double.NaN,Double.NaN},terrain.irradiance(edge,270,45,LIGHT).doubles(),1e-10);
            assertArrayEquals(new double[]{800,0,800},terrain.irradiance(edge,270,45,new Radiation(800,0)).doubles(),1e-10);
        }
        z[11]=-9999;
        try (var dem=raster(5,z)) {
            var t=Solar.on(dem,2);
            assertArrayEquals(new double[]{0,Double.NaN,Double.NaN},t.irradiance(CELL,90,30,LIGHT).doubles());
            assertTrue(Double.isNaN(t.irradiance(CELL,90,70,LIGHT).value(0)));
            assertArrayEquals(new double[3],t.irradiance(CELL,90,70,new Radiation(0,0)).doubles());
            var night=new Interval(NOON.minusSeconds(43200),NOON.minusSeconds(42000),300);
            assertEquals(0,t.sunshineDuration(CELL,SITE,night).value(0));
            assertArrayEquals(new double[3],t.irradiation(CELL,SITE,night,LIGHT).doubles());
            for(double x:t.irradiation(new Window(1,2,1,1),SITE,night,LIGHT).doubles()) assertTrue(Double.isNaN(x));
        }
    }

    @Test
    void integrateActualMidpointsAndRequireEveryDaylightRay() throws IOException {
        try (var dem=raster(5,new double[25])) {
            var terrain=Solar.on(dem,2);
            var interval=new Interval(NOON,NOON.plusSeconds(600),1200);
            var middle=Solar.position(SITE,NOON.plusSeconds(300));
            double a=middle.gridAzimuthDegrees(), h=middle.elevationDegrees();
            double mask=terrain.shadowMask(CELL,a,h).value(0);
            assertEquals((1-mask)/6,terrain.sunshineDuration(CELL,SITE,interval).value(0));
            var power=terrain.irradiance(CELL,a,h,LIGHT);
            var first=terrain.irradiation(CELL,SITE,interval,LIGHT);
            var rest=terrain.irradiation(CELL,SITE,new Interval(interval.end(),NOON.plusSeconds(601),600),LIGHT);
            var day=terrain.irradiation(CELL,SITE,new Interval(NOON,NOON.plusSeconds(601),600),LIGHT);
            for (int i=0;i<3;i++) {
                assertEquals(power.value(i)/6,first.value(i),1e-11);
                assertEquals(first.value(i)+rest.value(i),day.value(i),1e-11);
            }
            double average=(Solar.position(SITE,interval.end()).elevationDegrees()
                    +Solar.position(SITE,interval.end().plusSeconds(1)).elevationDegrees())/2;
            assertEquals(800*Math.sin(Math.toRadians(average))/3600,rest.value(0),1e-9);
            var morning=new Interval(NOON.minusSeconds(21600),NOON,21600);
            var both=new Interval(morning.start(),NOON.plusSeconds(21600),21600);
            var west=new Window(0,2,1,1);
            assertEquals(6,terrain.sunshineDuration(west,SITE,morning).value(0));
            assertTrue(Double.isNaN(terrain.sunshineDuration(west,SITE,both).value(0)));
            var problem=assertThrows(IllegalArgumentException.class,()->terrain.irradiance(CELL,0,90,
                    new Radiation(Double.MAX_VALUE,Double.MAX_VALUE)));
            assertTrue(problem.getMessage().contains("column 2, row 2"));
        }
    }

    @Test
    void rejectInvalidParametersAndExcessiveSeries() throws IOException {
        var end=Instant.parse("2100-01-01T00:00:00Z");
        var huge=new Interval(Instant.parse("1900-01-01T00:00:00Z"),end,1);
        assertThrows(IllegalArgumentException.class,()->Solar.position(SITE,end));
        assertThrows(IllegalArgumentException.class,()->Solar.position(SITE,NOON.plusNanos(1)));
        assertThrows(IllegalArgumentException.class,()->new Interval(NOON,NOON,1));
        assertThrows(IllegalArgumentException.class,()->new Interval(NOON,NOON.minusSeconds(1),1));
        assertThrows(IllegalArgumentException.class,()->new Site(-90,0));
        assertThrows(IllegalArgumentException.class,()->new Site(0,181));
        assertThrows(IllegalArgumentException.class,()->new Site(0,0,-181));
        assertThrows(IllegalArgumentException.class,()->new Radiation(-1,0));
        assertThrows(IllegalArgumentException.class,()->new Radiation(1,Double.NaN));
        for (int n : new int[]{2,65536})
            assertThrows(IllegalArgumentException.class,()->new Radiation(1,1,SkyModel.UNIFORM,n,GradientMethod.HORN));
        try (var dem=raster(5,new double[25])) {
            assertThrows(IllegalArgumentException.class,()->Solar.on(dem,0));
            var t=Solar.on(dem,2);
            assertThrows(IllegalArgumentException.class,()->t.shadowMask(CELL,360,1));
            assertThrows(IllegalArgumentException.class,()->t.shadowMask(CELL,1,-1));
            assertThrows(IllegalArgumentException.class,()->t.shadowMask(CELL,1,91));
            assertThrows(IllegalArgumentException.class,()->t.sunshineDuration(CELL,SITE,huge));
            try {
                Thread.currentThread().interrupt();
                assertThrows(InterruptedIOException.class,()->t.irradiation(CELL,SITE,new Interval(NOON,end,3600),LIGHT));
            } finally {
                Thread.interrupted();
            }
        }
    }

    @Test
    void cogBlocksAndWorkers() throws IOException {
        int width=269, height=33;
        double[] z=new double[width*height];
        for (int i=0;i<z.length;i++) z[i]=i%width < 10 ? 0 : Math.sin(i%width*.4);
        try (var dem=raster(width,z)) {
            var t=Solar.on(dem,2);
            var all=new Window(0,0,width,height);
            var power=t.irradiance(all,180,30,LIGHT).doubles();
            assertArrayEquals(Arrays.copyOfRange(power,3*(2*width+2),3*(2*width+3)),t.irradiance(CELL,180,30,LIGHT).doubles());
            for (int size:new int[]{16,64,256}) {
                var options=new RasterWriter.Options(RasterWriter.Container.BIGTIFF,true,TiffCompression.DEFLATE,3,
                        size,size,RasterWriter.Overview.AVERAGE,false);
                for (int workers:new int[]{1,4}) {
                    var path=dir.resolve(size+"-"+workers+".tif");
                    var dest=TerrainOutput.file(path).withWriter(options).withThreads(workers);
                    t.writeIrradiance(workers==1 ? dest : dest.withCogTemp(dir),all,180,30,LIGHT);
                    try (var r=RasterReader.open(path)) {
                        assertArrayEquals(power,r.readBands(0,0,width,height).doubles());
                        assertArrayEquals(Arrays.copyOfRange(power,3*(2*width+2),3*(2*width+3)),
                                r.readOverview(0,1,1,1,1).doubles(),1e-9);
                    }
                }
            }
        }
    }

    @Test
    void rejectCollisionsInBaseAndOverview() throws IOException {
        double[] z=new double[19*3];
        z[19+3]=2;
        try (var dem=raster(19,z)) {
            var terrain=Solar.on(dem,1);
            var window=new Window(1,1,17,1);
            var light=new Radiation(1,0);
            var power=terrain.irradiance(window,0,90,light);
            double mean=(power.value(0)+power.value(3))/2;
            var options=new RasterWriter.Options(RasterWriter.Container.BIGTIFF,true,TiffCompression.DEFLATE,3,
                    16,16,RasterWriter.Overview.AVERAGE,false);
            for (double marker:new double[]{1,mean}) {
                var path=dir.resolve("collision.tif");
                var dest=TerrainOutput.file(path).withWriter(options).withNoData(marker);
                var failure=assertThrows(IOException.class,()->terrain.writeIrradiance(dest,window,0,90,light));
                assertTrue(failure.getMessage().contains(marker==1 ? "collides" : "Overview"),failure.toString());
                assertFalse(java.nio.file.Files.exists(path));
            }
        }
    }

    @Test
    void scaledBandPointGridAndMask() throws IOException {
        var keys=GeoKeys.of(new short[]{1,1,1,4,1024,0,1,1,1025,0,1,2,3072,0,1,2056,4096,0,1,5728},new double[0],"");
        var grid=RasterGrid.of(5,3,0,100,2,-1,keys);
        var band=new RasterMetadata.BandMetadata(Optional.empty(),OptionalDouble.of(2),OptionalDouble.of(100),
                Optional.of("m"),Optional.empty());
        var m=RasterMetadata.numeric(grid,SampleType.Float64,OptionalDouble.of(-99),
                List.of(RasterMetadata.BandMetadata.EMPTY,band));
        var path=dir.resolve("stack.tif");
        RasterWriter.write(path,m,RasterWriter.Options.DEFAULT,(x,y,w,h)-> {
            var z=new RasterSamples(SampleType.Float64,2*w*h);
            z.doubles()[3]=1;
            z.doubles()[13]=-99;
            return z;
        },(x,y,w,h)-> {
            byte[] mask=new byte[w*h];
            Arrays.fill(mask,(byte)255);
            mask[11]=0;
            return mask;
        });
        try (var dem=RasterReader.open(path)) {
            var first=new Window(0,0,1,3);
            assertEquals(0,Solar.on(dem,2).shadowMask(first,90,44).value(0));
            var t=Solar.on(new ElevationBand(dem,1),2);
            var target=dir.resolve("shadow.tif");
            t.writeShadowMask(TerrainOutput.file(target).withNoData(-1),first,90,44);
            try (var r=RasterReader.open(target)) {
                assertArrayEquals(new double[]{1,-1,-1},r.readBand(0,0,0,1,3).doubles());
                assertEquals(2,r.metadata().geoKeys().shortValue(1025).orElseThrow());
                assertEquals(-1,r.metadata().noData().orElseThrow());
                assertEquals(grid.centerX(0),RasterGrid.from(r.metadata()).centerX(0));
            }
        }
    }
}
