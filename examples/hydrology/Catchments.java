import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.hydrology.Hydrology;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.morphometry.Morphometry;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class Catchments {
    record Chains(double[] separate, double[] nested, double[] standard, double[] wider) {}
    record Site(double[] small, double[] large, double[] before, double[] after, Outlet outlet,
                double[] specific, double[] slope, double[] wetness) {}

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("build");
        var rows = chains(dir);
        System.out.println("Separate " + Arrays.toString(rows.separate()));
        System.out.println("Nested " + Arrays.toString(rows.nested()));
        System.out.println("TWI " + rows.standard()[4] + " and " + rows.wider()[4]);
        var site = site(dir);
        System.out.println("Stream cells " + count(site.small(),1) + " and " + count(site.large(),1));
        System.out.println(site.outlet());
        System.out.println("Upstream cells " + count(site.before(),0) + " and " + count(site.after(),0));
        System.out.println("TWI " + site.wetness()[121*290+145] + " and " + site.wetness()[115*290+152]);
    }

    static long count(double[] values, int id) {
        return Arrays.stream(values).filter(v -> v == id).count();
    }

    static Chains chains(Path dir) throws IOException {
        Path d8 = dir.resolve("chains.tif"), angles = dir.resolve("angles.tif");
        write(d8, "1", new double[]{2,2,2,2,0, 2,2,2,2,0});
        write(angles, "degree", new double[]{45,45,45,45,45, 0,0,0,0,0});
        try (var arrows = RasterReader.open(d8); var slope = RasterReader.open(angles)) {
            // tag::chains[]
            var north = new Point(9, 98.5);
            var south = new Point(9, 95.5);
            var middle = new Point(5, 98.5);
            var separate = Hydrology.watershed(arrows, List.of(north, south));
            var nested = Hydrology.watershed(arrows, List.of(middle, north));
            // end::chains[]
            // tag::width[]
            var both = new Window(0, 0, 5, 2);
            var standard = Hydrology.flowAccumulation(arrows, 0, Unit.M);
            var wider = Hydrology.specificContributingArea(arrows, 5);
            var first = Hydrology.twi(standard, slope, both);
            var second = Hydrology.twi(wider, slope, both);
            // end::width[]
            return new Chains(separate.basins().samples().doubles(), nested.basins().samples().doubles(),
                    first.doubles(), second.doubles());
        }
    }

    static Site site(Path dir) throws IOException {
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            // tag::network[]
            var window = new Window(0, 0, 290, 242);
            var filled = Hydrology.on(dem).fillDepressions();
            var d8 = Hydrology.on(filled).flowDirection();
            var area = Hydrology.flowAccumulation(d8, Unit.M2);
            var small = Hydrology.streams(area, window, 100);
            var large = Hydrology.streams(area, window, 500);
            // end::network[]
            // tag::snap[]
            var point = new Point(2607622.75, 1228789.25);
            var direct = Hydrology.watershed(d8, List.of(point));
            var snapped = Hydrology.watershed(d8, List.of(point), new Snap(5, 100));
            var outlet = snapped.outlets().getFirst();
            // end::snap[]
            // tag::wetness[]
            Path grade = dir.resolve("site-grade.tif");
            Morphometry.writeSlope(dem, window, grade);
            var sca = Hydrology.flowAccumulation(d8, Unit.M);
            RasterSamples wetness, degrees;
            try (var slope = RasterReader.open(grade)) {
                wetness = Hydrology.twi(sca, slope, window);
                degrees = slope.readBand(0, 0, 0, 290, 242);
            }
            // end::wetness[]
            return new Site(small.doubles(), large.doubles(), direct.basins().samples().doubles(),
                    snapped.basins().samples().doubles(), outlet, sca.samples().doubles(),
                    degrees.doubles(), wetness.doubles());
        }
    }

    private static void write(Path path, String unit, double[] z) throws IOException {
        var grid = RasterGrid.of(5, 2, 0, 100, 2, -3, GeoKeys.projected(2056, OptionalInt.empty()));
        var band = new BandMetadata(java.util.Optional.empty(), OptionalDouble.empty(), OptionalDouble.empty(),
                java.util.Optional.of(unit), java.util.Optional.empty());
        var m = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN), List.of(band));
        RasterWriter.write(path, m, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var samples = new RasterSamples(SampleType.Float64, w*h);
            System.arraycopy(z, 0, samples.doubles(), 0, z.length);
            return samples;
        });
    }
}
