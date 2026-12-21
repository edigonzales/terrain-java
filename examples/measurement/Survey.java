import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.measurement.Measurement;
import ch.so.agi.terrain.measurement.Measurement.*;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleBinaryOperator;

/** Run from the repository root after ./gradlew installDist. */
public class Survey {
    record Profiles(List<Station> bilinear, List<Station> nearest) {}
    record Measures(Area area, Volume volume) {}
    record Site(List<Station> profile, List<Contour> contours, Area area, Volume volume) {}

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("build");
        System.out.println(bend(dir));
        System.out.println(plane(dir));
        System.out.println(saddle(dir));
        var site = solothurn();
        System.out.println(site.profile().get(14));
        System.out.println(site.contours().size() + " contour lines");
        System.out.println(site.area());
        System.out.println(site.volume());
    }

    static Profiles bend(Path dir) throws IOException {
        Path path = dir.resolve("bend.tif");
        write(path, 13, 17, 99, 205, (x, y) -> x == 104 && y == 201 ? -9999 : (x - 100) + 2 * (y - 200));
        // tag::bend[]
        try (var dem = RasterReader.open(path)) {
            var axis = List.of(new Point(100.25, 200), new Point(103.25, 200), new Point(103.25, 204));
            var bilinear = Measurement.profile(dem, axis, 2);
            var nearest = Measurement.profile(new ElevationBand(dem, 0), axis, 2, Interpolation.NEAREST);
            return new Profiles(bilinear, nearest);
        }
        // end::bend[]
    }

    static Measures plane(Path dir) throws IOException {
        Path path = dir.resolve("ramp.tif");
        write(path, 11, 11, 0, 10, (x, y) -> x);
        // tag::plane[]
        try (var dem = RasterReader.open(path)) {
            var window = new Window(0, 0, 11, 11);
            var area = Measurement.surfaceArea(dem, window);
            var volume = Measurement.volume(dem, window, Plane.horizontal(5));
            return new Measures(area, volume);
        }
        // end::plane[]
    }

    static List<Contour> saddle(Path dir) throws IOException {
        Path path = dir.resolve("saddle.tif");
        write(path, 2, 2, 0, 1, (x, y) -> x == y ? -1 : 1);
        // tag::saddle[]
        try (var dem = RasterReader.open(path)) {
            var band = new ElevationBand(dem, 0);
            var window = new Window(0, 0, 2, 2);
            var low = Measurement.contours(band, window, 3, -0.5);
            var middle = Measurement.contours(dem, window, 3);
            var high = Measurement.contours(band, window, 3, 0.5);
            return java.util.stream.Stream.of(low, middle, high).flatMap(List::stream).toList();
        }
        // end::saddle[]
    }

    static Site solothurn() throws IOException {
        // tag::site[]
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var window = new Window(0, 0, 290, 242);
            var line = List.of(new Point(2607552.5, 1228789.5), new Point(2607692.5, 1228789.5));
            var profile = Measurement.profile(dem, line, 5);
            var contours = Measurement.contours(dem, window, 2);
            var area = Measurement.surfaceArea(dem, window);
            var volume = Measurement.volume(new ElevationBand(dem, 0), window, Plane.horizontal(446), 5728);
            return new Site(profile, contours, area, volume);
        }
        // end::site[]
    }

    private static void write(Path path, int width, int height, double west, double north,
            DoubleBinaryOperator elevation) throws IOException {
        var grid = RasterGrid.of(width, height, west - .5, north + .5, 1, -1,
                GeoKeys.projected(2056, OptionalInt.of(5728)));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(-9999),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w*h);
            for (int i = 0; i<w*h; i++) data.doubles()[i] = elevation.applyAsDouble(
                    grid.centerX(x+i%w), grid.centerY(y+i/w));
            return data;
        });
    }
}
