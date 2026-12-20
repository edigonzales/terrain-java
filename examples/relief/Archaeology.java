import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.SkyViewOptions;
import ch.so.agi.terrain.relief.Relief.VatPreset;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Synthetic earthwork and swissALTI3D Solothurn crop (©swisstopo). */
public class Archaeology {
    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path dir) throws IOException {
        Path wall = dir.resolve("earthwork.tif");
        earthwork(wall);
        try (var dem = RasterReader.open(wall)) {
            var window = new Window(0, 0, 145, 121);
            // tag::asvf[]
            var sky = SkyViewOptions.DEFAULT;
            Relief.writeAsvf(dem, window, 12, sky, 90, 2, dir.resolve("east.tif"));
            Relief.writeAsvf(dem, window, 12, sky, 270, 2, dir.resolve("west.tif"));
            // end::asvf[]

            // tag::openness[]
            Relief.writePositiveOpenness(dem, window, 12, dir.resolve("positive.tif"));
            Relief.writeNegativeOpenness(dem, window, 12, dir.resolve("negative.tif"));
            // end::openness[]
        }

        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var window = new Window(0, 0, 290, 242);
            // tag::svf[]
            Relief.writeSvf(dem, window, 5, dir.resolve("sky5.tif"));
            Relief.writeSvf(dem, window, 10, dir.resolve("sky10.tif"));
            // end::svf[]

            // tag::vat[]
            Relief.writeVat(dem, window, dir.resolve("combined.tif"));
            Relief.writeVat(dem, window, VatPreset.GENERAL, dir.resolve("general.tif"));
            Relief.writeVat(dem, window, VatPreset.FLAT, dir.resolve("flat.tif"));
            // For the general preset, sky5.tif above is the fourth component.
            Morphometry.writeSlope(dem, window, dir.resolve("inclination.tif"));
            Relief.writeHillshade(dem, window, dir.resolve("light.tif"));
            Relief.writePositiveOpenness(dem, window, 5, dir.resolve("open5.tif"));
            // end::vat[]

            // tag::red[]
            var interior = new Window(40, 40, 210, 162);
            Relief.writeSimpleRedRelief(dem, interior, dir.resolve("red20.tif"));
            Relief.writeSimpleRedRelief(dem, interior, 12, dir.resolve("red12.tif"));
            // end::red[]
        }
    }

    private static void earthwork(Path file) throws IOException {
        var grid = RasterGrid.of(145, 121, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var meta = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(file, meta, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < w * h; i++) {
                int col = x + i % w - 72, row = y + i / w - 60;
                double d = Math.max(Math.abs(col) - 34, Math.abs(row) - 23);
                boolean gate = row > 0 && Math.abs(col) < 6;
                double bank = Math.max(0, 4 - Math.abs(d));
                double ditch = Math.max(0, 3 - Math.abs(d - 8));
                z.doubles()[i] = 100 + (gate ? 0 : bank - ditch);
            }
            return z;
        });
    }
}
