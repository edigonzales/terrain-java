import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.GeomorphonOptions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** Synthetic landforms and the Solothurn swissALTI3D crop (©swisstopo). */
public class Forms {
    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path dir) throws IOException {
        // NW, N, NE, W, E, SW, S, SE. Each pattern surrounds a 100 m centre.
        String[] patterns = {"00000000", "--------", "-0----0-", "00000---", "++0-----",
                "+0-+-+0-", "--0+++++", "00000+++", "+0++++0+", "++++++++"};
        write(dir.resolve("patterns.tif"), 55, 22, (x, y) -> {
            int col = x%11-4, row = y%11-4;
            if (col < 0 || col > 2 || row < 0 || row > 2 || col == 1 && row == 1) return 100;
            int i = row*3+col;
            return 99 + "-0+".indexOf(patterns[5*(y/11)+x/11].charAt(i < 4 ? i : i-1));
        });
        try (var dem = RasterReader.open(dir.resolve("patterns.tif"))) {
            // tag::ten[]
            var window = new RasterGrid.Window(0, 0, 55, 22);
            Morphometry.writeGeomorphons(dem, window, 5, dir.resolve("ten.tif"));
            // end::ten[]
        }

        // tag::valley[]
        write(dir.resolve("valley.tif"), 121, 61, (x, y) ->
                Math.abs(x-35) <= 1 ? 102 : Math.abs(x-85) <= 6 ? 98 : 100);
        try (var dem = RasterReader.open(dir.resolve("valley.tif"))) {
            var window = new RasterGrid.Window(0, 0, 121, 61);
            Morphometry.writeGeomorphons(dem, window, 5, dir.resolve("forms5.tif"));
            Morphometry.writeGeomorphons(dem, window, 12, dir.resolve("forms12.tif"));
            Morphometry.writeTpi(dem, window, List.of(5., 12.), dir.resolve("valley-tpi.tif"));
        }
        // end::valley[]

        // tag::site[]
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var window = new RasterGrid.Window(0, 0, 290, 242);
            Morphometry.writeGeomorphons(dem, window, 5, dir.resolve("forms-1deg.tif"));
            var search = new GeomorphonOptions(5, 0, 3);
            Morphometry.writeGeomorphons(dem, window, search, dir.resolve("forms-3deg.tif"));
            Morphometry.writeTpi(dem, window, List.of(1., 5., 10.), dir.resolve("site-tpi.tif"));
        }
        // end::site[]
    }

    private static void write(Path path, int width, int height, java.util.function.IntBinaryOperator elevation)
            throws IOException {
        var grid = RasterGrid.of(width, height, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var band = new RasterMetadata.BandMetadata(Optional.empty(), OptionalDouble.empty(), OptionalDouble.empty(),
                Optional.of("m"), Optional.empty());
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN), List.of(band));
        RasterWriter.write(path, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var values = new RasterSamples(SampleType.Float64, w*h);
            for (int i = 0; i < w*h; i++) values.doubles()[i] = elevation.applyAsInt(x+i%w, y+i/w);
            return values;
        });
    }
}
