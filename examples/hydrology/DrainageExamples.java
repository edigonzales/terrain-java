import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.terrain.hydrology.Hydrology;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class DrainageExamples {
    record Pathway(double[] heights, double[] arrows, double[] streams, double[] hand) {}
    record Split(double[] row, double[] diamond) {}
    record Site(double[] filled, double[] original, double[] streams, double[] routedD8, double[] stoppedD8,
                double[] stopped, double[] routed) {}

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("build");
        System.out.println("HAND (m) " + Arrays.toString(pathway(dir).hand()));
        for (var split : split(dir)) {
            System.out.println("Row " + Arrays.toString(split.row()));
            System.out.println("Diamond " + Arrays.toString(split.diamond()));
        }
        var site = site();
        int low = 135*290+77, south = 241*290+210;
        System.out.println("HAND (m) " + site.filled()[low] + " and " + site.original()[low]);
        System.out.println("Equivalent cells " + site.stopped()[south] + " and " + site.routed()[south]);
    }

    static Pathway pathway(Path dir) throws IOException {
        double[] z = {10,9,8,7,6, 12,11,10,9,8, 10,10,11,12,13};
        double[] streams = {0,0,0,1,1, 0,0,0,0,0, 1,0,0,0,0};
        Path heights = dir.resolve("pathway.tif"), mask = dir.resolve("channels.tif");
        write(heights, 5, z);
        write(mask, 5, streams);
        try (var dem = RasterReader.open(heights); var network = RasterReader.open(mask)) {
            // tag::connected[]
            var terrain = Hydrology.on(dem);
            var directions = terrain.flowDirection(Flats.STOP);
            var hand = terrain.hand(directions, network);
            // end::connected[]
            return new Pathway(z, directions.samples().doubles(), streams, hand.samples().doubles());
        }
    }

    static Split[] split(Path dir) throws IOException {
        double x = Double.NaN;
        Path rowFile = dir.resolve("fork.tif"), diamondFile = dir.resolve("diamond.tif");
        write(rowFile, 3, new double[]{9,10,8});
        write(diamondFile, 3, new double[]{x,3,x, 2,x,2, x,1,x});
        try (var row = RasterReader.open(rowFile); var diamond = RasterReader.open(diamondFile)) {
            // tag::split[]
            var splits = new Split[2];
            for (int p = 1; p <= 2; p++) {
                var options = new MfdOptions(p, Flats.STOP);
                var fork = Hydrology.on(row).mfdAccumulation(Unit.CELLS, options);
                var joined = Hydrology.on(diamond).mfdAccumulation(Unit.CELLS, options);
                splits[p-1] = new Split(fork.samples().doubles(), joined.samples().doubles());
            }
            // end::split[]
            return splits;
        }
    }

    static Site site() throws IOException {
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            // tag::reference[]
            var original = Hydrology.on(dem);
            var filled = Hydrology.on(original.fillDepressions());
            var d8 = filled.flowDirection();
            var area = Hydrology.flowAccumulation(d8, Unit.M2);
            var streams = Hydrology.streams(area, 100);
            var level = filled.hand(d8, streams);
            var raw = original.hand(d8, streams);
            // end::reference[]
            // tag::distributed[]
            var stop = filled.mfdAccumulation();
            var route = filled.mfdAccumulation(Unit.CELLS, new MfdOptions(1.1, Flats.ROUTE));
            var stoppedDirections = filled.flowDirection(Flats.STOP);
            // end::distributed[]
            return new Site(level.samples().doubles(), raw.samples().doubles(), streams.samples().doubles(),
                    d8.samples().doubles(), stoppedDirections.samples().doubles(),
                    stop.samples().doubles(), route.samples().doubles());
        }
    }

    private static void write(Path path, int width, double[] values) throws IOException {
        var grid = RasterGrid.of(width, values.length/width, 0, 100, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x,y,w,h) -> {
            var samples = new RasterSamples(SampleType.Float64, w*h);
            System.arraycopy(values, 0, samples.doubles(), 0, values.length);
            return samples;
        });
    }
}
