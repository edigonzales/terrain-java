import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.hydrology.Hydrology;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class Runoff {
    record Basin(double[] original, double[] depth, double[] filled, double volume) {}
    record Dam(double[] original, double[] filled, double[] cut, double[] limited) {}
    record Branches(double[] heights, double[] codes, double[] counts, double area) {}
    record Drainage(double[] depths, double[] cuts, double[] before, double[] after) {}

    public static void main(String[] args) throws IOException {
        var dir = Path.of("build");
        for (boolean open : new boolean[]{false, true}) {
            System.out.println("Fill volume (m³) " + basin(dir, open).volume());
        }
        var dam = dam(dir);
        System.out.println("Fill " + Arrays.toString(dam.filled()));
        System.out.println("Cut " + Arrays.toString(dam.cut()));
        System.out.println("Limited cut " + Arrays.toString(dam.limited()));
        var b = branches(dir);
        System.out.println(Arrays.toString(b.codes()) + " outlet " + b.counts()[7] + " cells, " + b.area() + " m²");
        var site = solothurn();
        for (var cells : List.of(site.before(), site.after())) {
            System.out.println("Largest contribution " + Arrays.stream(cells).max().orElseThrow());
        }
    }

    static Basin basin(Path dir, boolean open) throws IOException {
        var path = dir.resolve(open ? "hydro-open.tif" : "hydro-bowl.tif");
        var z = new double[36];
        Arrays.fill(z, 11);
        z[14] = z[15] = z[20] = z[21] = 10;
        if (open) z[2] = z[8] = 10;
        write(path, 6, 1, 1, z);
        // tag::basin[]
        try (var source = RasterReader.open(path)) {
            var dem = Hydrology.on(source);
            double[] depth = dem.depressionDepth().samples().doubles();
            double volume = Arrays.stream(depth).sum() * 1.0; // 1 m² per cell
            return new Basin(z, depth, dem.fillDepressions().samples().doubles(), volume);
        }
        // end::basin[]
    }

    static Dam dam(Path dir) throws IOException {
        var path = dir.resolve("hydro-dam.tif");
        var z = new double[25];
        Arrays.fill(z, 14);
        z[2] = 9;
        z[7] = 11;
        z[12] = 10;
        write(path, 5, 1, 1, z);
        // tag::dam[]
        try (var source = RasterReader.open(path)) {
            var dem = Hydrology.on(source);
            var profile = new Window(2, 0, 1, 5);
            var limits = new BreachLimits(OptionalDouble.of(1), OptionalDouble.of(1.9));
            return new Dam(source.readBand(0, 2, 0, 1, 5).doubles(),
                    dem.fillDepressions().samples(profile).doubles(),
                    dem.breachDepressions().samples(profile).doubles(),
                    dem.breachDepressions(limits).samples(profile).doubles());
        }
        // end::dam[]
    }

    static Branches branches(Path dir) throws IOException {
        var path = dir.resolve("hydro-branches.tif");
        double gap = Double.NaN;
        double[] z = {3,gap,3, 2,gap,2, gap,1,gap};
        write(path, 3, 2, 3, z);
        // tag::branches[]
        try (var source = RasterReader.open(path)) {
            var directions = Hydrology.on(source).flowDirection();
            var cells = Hydrology.flowAccumulation(directions);
            var area = Hydrology.flowAccumulation(directions, Unit.M2);
            return new Branches(z, directions.samples().doubles(), cells.samples().doubles(),
                    area.samples(new Window(1, 2, 1, 1)).value(0));
        }
        // end::branches[]
    }

    static Drainage solothurn() throws IOException {
        // tag::solothurn[]
        try (var source = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var dem = Hydrology.on(source);
            var before = Hydrology.flowAccumulation(dem.flowDirection());
            var breached = dem.breachDepressions();
            var after = Hydrology.flowAccumulation(Hydrology.on(breached).flowDirection());
            double[] cuts = breached.samples().doubles();
            var z = source.readBand(0, 0, 0, 290, 242);
            for (int i = 0; i < cuts.length; i++) cuts[i] = z.value(i) - cuts[i];
            return new Drainage(dem.depressionDepth().samples().doubles(), cuts,
                    before.samples().doubles(), after.samples().doubles());
        }
        // end::solothurn[]
    }

    private static void write(Path path, int width, int dx, int dy, double[] z) throws IOException {
        var grid = RasterGrid.of(width, z.length/width, 2600000, 1200000, dx, -dy,
                GeoKeys.projected(2056, OptionalInt.empty()));
        var m = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(path, m, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w*h);
            System.arraycopy(z, 0, data.doubles(), 0, z.length);
            return data;
        });
    }
}
