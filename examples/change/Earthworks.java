import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.change.Change;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** A four-cell check and a simulated second survey of Solothurn (original DEM ©swisstopo). */
public class Earthworks {
    record Comparison(Change.CutFill all, Change.CutFill filtered) {}

    public static void main(String[] args) throws IOException {
        System.out.println(fourCells(Path.of("build")));
        System.out.println(solothurn(Path.of("build")));
    }

    static Comparison fourCells(Path dir) throws IOException {
        var grid = RasterGrid.of(2, 2, 2600000, 1200000, 2, -2, GeoKeys.projected(2056, OptionalInt.of(5728)));
        Path oldFile = dir.resolve("old.tif"), newFile = dir.resolve("new.tif");
        write(oldFile, grid, new double[]{60, 60, 60, 60});
        write(newFile, grid, new double[]{62, 59, 60.25, Double.NaN});
        // tag::cells[]
        try (var oldDem = RasterReader.open(oldFile); var newDem = RasterReader.open(newFile)) {
            var pair = Change.between(oldDem, newDem);
            var window = new Window(0, 0, 2, 2);
            pair.writeDifference(window, dir.resolve("delta.tif"));
            var all = pair.cutFill(window);
            var filtered = pair.cutFill(window, 0.5);
            return new Comparison(all, filtered);
        }
        // end::cells[]
    }

    static Comparison solothurn(Path dir) throws IOException {
        var source = Path.of("examples/fixtures/solothurn.tif");
        var simulated = dir.resolve("simulated.tif");
        try (var original = RasterReader.open(source)) {
            var grid = RasterGrid.from(original.metadata());
            var data = original.readBand(0, 0, 0, grid.width(), grid.height());
            double[] z = new double[data.size()];
            for (int i = 0; i < z.length; i++) {
                int x = i % grid.width(), y = i / grid.width();
                z[i] = data.value(i);
                if (!original.metadata().isValidSample(z[i])) throw new IOException("Unexpected gap in fixture");
                if (y >= 60 && y < 140 && x >= 40 && x < 260) {
                    z[i] += x < 120 ? -1 : x < 180 ? 0.25 : 2;
                }
                if (x >= 140 && x < 160 && y >= 180 && y < 200) z[i] = Double.NaN;
            }
            write(simulated, grid, z);
            // tag::simulation[]
            try (var second = RasterReader.open(simulated)) {
                var pair = Change.between(new ElevationBand(original, 0), new ElevationBand(second, 0), 5728);
                var window = new Window(0, 0, 290, 242);
                pair.writeDifference(window, dir.resolve("earthworks.tif"));
                var all = pair.cutFill(window);
                var filtered = pair.cutFill(window, 0.5);
                return new Comparison(all, filtered);
            }
            // end::simulation[]
        }
    }

    private static void write(Path file, RasterGrid grid, double[] z) throws IOException {
        var band = new RasterMetadata.BandMetadata(Optional.of("elevation"), OptionalDouble.empty(),
                OptionalDouble.empty(), Optional.of("m"), Optional.empty());
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN), List.of(band));
        RasterWriter.write(file, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var block = new RasterSamples(SampleType.Float64, w * h);
            for (int j = 0; j < h; j++) System.arraycopy(z, (y + j) * grid.width() + x, block.doubles(), j * w, w);
            return block;
        });
    }
}
