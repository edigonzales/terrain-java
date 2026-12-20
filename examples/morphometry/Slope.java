import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.terrain.morphometry.Morphometry;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class Slope {
    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path directory) throws IOException {
        createHill(directory.resolve("hill.tif"));
        // tag::slope[]
        try (var dem = RasterReader.open(directory.resolve("hill.tif"))) {
            var window = new RasterGrid.Window(0, 0, 145, 121);
            var slope = Morphometry.slope(dem, window);
            System.out.printf("Summit %.2f°, east flank %.2f°%n",
                    slope.value(60 * 145 + 72), slope.value(60 * 145 + 92));
            Morphometry.writeSlope(dem, window, directory.resolve("slope.tif"));
        }
        // end::slope[]
    }

    private static void createHill(Path path) throws IOException {
        var grid = RasterGrid.of(145, 121, 2600000, 1200000, 2, -2,
                GeoKeys.projected(2056, OptionalInt.empty()));
        var band = new RasterMetadata.BandMetadata(Optional.of("height"), OptionalDouble.empty(),
                OptionalDouble.empty(), Optional.of("m"), Optional.empty());
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(), List.of(band));
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var samples = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < samples.size(); i++) {
                double radius = 2 * Math.hypot(x + i % w - 72, y + i / w - 60);
                samples.doubles()[i] = 500 + 80 * StrictMath.exp(-radius * radius / (2 * 40 * 40));
            }
            return samples;
        });
    }
}
