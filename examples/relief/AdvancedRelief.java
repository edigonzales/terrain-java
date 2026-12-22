import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.EnhancedPrismaticOpennessOptions;
import java.io.IOException;
import java.nio.file.Path;

/** Compare three ways to reveal small features on the same Solothurn DEM (©swisstopo). */
public class AdvancedRelief {
    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path dir) throws IOException {
        var window = new Window(0, 0, 290, 242);
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            // tag::e4[]
            Relief.writeMstpColor(dem, window, dir.resolve("plain-mstp.tif"));
            Relief.writeE4Mstp(dem, window, dir.resolve("e4.tif"));
            // end::e4[]

            // tag::pca[]
            Relief.writePcaMultiHillshade(dem, window, dir.resolve("scores.tif"));
            Relief.writePcaMultiHillshadeColor(dem, window, dir.resolve("components.tif"));
            // end::pca[]

            // tag::prism[]
            Relief.writeEnhancedPrismaticOpenness(dem, window, dir.resolve("prism.tif"));
            var d = EnhancedPrismaticOpennessOptions.DEFAULT;
            var lights = new EnhancedPrismaticOpennessOptions(d.radiusMetres(), d.sky(), d.azimuths(),
                    d.sunElevation(), d.method(), 0);
            Relief.writeEnhancedPrismaticOpenness(dem, window, lights, dir.resolve("lights.tif"));
            // end::prism[]
        }
    }
}
