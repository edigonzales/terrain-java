import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.visibility.Visibility;
import ch.so.agi.terrain.visibility.Visibility.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;
import java.util.stream.IntStream;

public class Lookout {
    record Ridge(double[] profile, HorizonPoint peak, List<Sight> targets) {}
    record Site(List<HorizonPoint> sky, RasterSamples visible) {}
    record Maps(RasterSamples first, RasterSamples second, RasterSamples count) {}
    record Reach(double q, Sight sight, RasterSamples count) {}

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("build");
        var ridge = ridge(dir);
        System.out.println(ridge.peak());
        System.out.println(ridge.targets());
        for (String name : List.of("solothurn.tif", "solothurn-dsm.tif")) {
            var site = site(Path.of("examples/fixtures", name));
            System.out.println(name + " " + site.sky().get(90));
            System.out.println(java.util.Arrays.stream(site.visible().doubles()).filter(v -> v == 1).count());
        }
        var maps = pair(dir);
        System.out.println("Centre count " + maps.count().value(40*81+40));
        for (var run : reach(dir)) System.out.println(run.sight() + "  " + java.util.Arrays.toString(run.count().doubles()));
    }

    static Ridge ridge(Path dir) throws IOException {
        Path path = dir.resolve("ridge.tif");
        write(path, 21, 1, 1, (x, y) -> x == 10 ? 110 : 100);
        // tag::ridge[]
        try (var dem = RasterReader.open(path)) {
            var view = Visibility.on(dem, 20);
            var eye = new Observer(new Point(0, 0), 0);
            var peak = view.horizon(eye, List.of(90.0)).getFirst();
            var end = new Point(20, 0);
            var targets = List.of(view.lineOfSight(eye, end, 19),
                    view.lineOfSight(eye, end, 20), view.lineOfSight(eye, end, 21));
            return new Ridge(dem.readBand(0, 0, 0, 21, 1).doubles(), peak, targets);
        }
        // end::ridge[]
    }

    static Site site(Path path) throws IOException {
        // tag::site[]
        try (var dem = RasterReader.open(path)) {
            var view = Visibility.on(dem, 20);
            var a = new Observer(new Point(2607610.25, 1228789.75));
            var angles = IntStream.range(0, 360).mapToDouble(i -> i).boxed().toList();
            var sky = view.horizon(a, angles);
            var visible = view.viewshed(a, new Window(100, 80, 81, 81));
            return new Site(sky, visible);
        }
        // end::site[]
    }

    static Maps pair(Path dir) throws IOException {
        Path path = dir.resolve("sight-wall.tif");
        write(path, 81, 81, 1, (x, y) -> x == 30 && y == 46 ? -9999 : x == 40 && y < 56 ? 6 : 0);
        // tag::pair[]
        try (var dem = RasterReader.open(path)) {
            var view = Visibility.on(dem, 35);
            var a = new Observer(new Point(20, 40));
            var b = new Observer(new Point(60, 40));
            var w = new Window(0, 0, 81, 81);
            return new Maps(view.viewshed(a, w), view.viewshed(b, w),
                    view.cumulativeViewshed(List.of(a, b), w));
        }
        // end::pair[]
    }

    static List<Reach> reach(Path dir) throws IOException {
        Path path = dir.resolve("flat-8km.tif");
        write(path, 9, 1, 1000, (x, y) -> 0);
        // tag::reach[]
        try (var dem = RasterReader.open(path)) {
            var flat = Visibility.on(dem, 8000);
            var earth = flat.withCurvature(6400000);
            var air = flat.withCurvature(6400000, 0.25);
            return List.of(test(flat, 0), test(earth, 1.0/12800000), test(air, 0.75/12800000));
        }
    }

    private static Reach test(Visibility view, double q) throws IOException {
        var a = new Observer(new Point(0, 0), 1);
        var b = new Observer(new Point(8000, 0), 1);
        return new Reach(q, view.lineOfSight(a, b.position(), 1),
                view.cumulativeViewshed(List.of(a, b), new Window(0, 0, 9, 1), 1));
    }
    // end::reach[]

    private static void write(Path path, int width, int height, int step, DoubleBinaryOperator elevation)
            throws IOException {
        var grid = RasterGrid.of(width, height, -.5*step, (height-.5)*step, step, -step,
                GeoKeys.projected(2056, OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var samples = new RasterSamples(SampleType.Float64, w*h);
            for (int i = 0; i < w*h; i++) samples.doubles()[i] = elevation.applyAsDouble(
                    grid.centerX(x+i%w), grid.centerY(y+i/w));
            return samples;
        });
    }
}
