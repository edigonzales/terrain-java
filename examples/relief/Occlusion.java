import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.relief.Relief;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Light on a Solothurn surface model (©swisstopo) and in a synthetic street. */
public class Occlusion {
    static final Path DSM = Path.of("examples/fixtures/solothurn-dsm.tif");

    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path dir) throws IOException {
        try (var dsm = RasterReader.open(DSM)) {
            var window = new Window(0, 0, 290, 242);
            // tag::direct[]
            Relief.writeAmbientOcclusion(dsm, window, 10, dir.resolve("direct.tif"));
            // end::direct[]

            // tag::cog[]
            var writer = new RasterWriter.Options(RasterWriter.Container.AUTO, true,
                    TiffCompression.DEFLATE, 1, 128, 128, RasterWriter.Overview.NEAREST, false);
            var output = TerrainOutput.file(dir.resolve("light-cog.tif"))
                    .withWriter(writer).withThreads(4).withCogTemp(dir);
            Relief.writeAmbientOcclusion(output, new ElevationBand(dsm, 0), window, 10,
                    Relief.RaytracingOptions.DEFAULT);
            // end::cog[]

            // tag::horizon[]
            Relief.writeAmbientOcclusion(dsm, window, 10, Relief.HorizonOptions.DEFAULT,
                    dir.resolve("horizon.tif"));
            // end::horizon[]
        }

        Path street = dir.resolve("street.tif");
        street(street);
        try (var dsm = RasterReader.open(street)) {
            var window = new Window(0, 0, 145, 121);
            // tag::bounce[]
            var diffuse = new Relief.RaytracingOptions(128, 1, 0.6, 1, 1);
            Relief.writeAmbientOcclusion(dsm, window, 10, dir.resolve("street-direct.tif"));
            Relief.writeAmbientOcclusion(dsm, window, 10, diffuse, dir.resolve("street-bounce.tif"));
            // end::bounce[]
        }
    }

    private static void street(Path file) throws IOException {
        var grid = RasterGrid.of(145, 121, 2600000, 1200000, 0.5, -0.5, GeoKeys.projected(2056, OptionalInt.empty()));
        var meta = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(file, meta, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < w * h; i++) {
                int col = x + i % w, row = y + i / w;
                boolean road = Math.abs(col - 72) <= 10 || Math.abs(row - 38) <= 6;
                z.doubles()[i] = road ? 0 : 12;
            }
            return z;
        });
    }
}
