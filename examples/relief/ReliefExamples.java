import static ch.so.agi.terrain.morphometry.Morphometry.Edges;
import static ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.HillshadeOptions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Run after building the distribution. The Solothurn crop is from swissALTI3D (©swisstopo). */
public class ReliefExamples {
    public static void main(String[] args) throws IOException {
        Path dir = Path.of("build");
        Slope.createHill(dir.resolve("relief-hill.tif"));
        run(dir, dir.resolve("relief-hill.tif"));
    }

    static void run(Path dir, Path hill) throws IOException {
        // tag::hillshade[]
        try (var dem = RasterReader.open(hill)) {
            var window = new Window(0, 0, 145, 121);
            Relief.writeHillshade(dem, window, dir.resolve("northwest.tif"));
            Relief.writeHillshade(dem, window, 135, HillshadeOptions.DEFAULT, dir.resolve("southeast.tif"));
        }
        // end::hillshade[]
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var window = new Window(0, 0, 290, 242);
            // tag::stack[]
            var angles = Relief.evenAzimuths(4);
            var light = new HillshadeOptions(30, GradientMethod.ZEVENBERGEN_THORNE, 1, Edges.STRICT);
            Relief.writeMultiHillshade(dem, window, angles, light, dir.resolve("four.tif"));
            // end::stack[]

            // tag::mean[]
            Relief.writeMeanHillshade(dem, window, angles, light, dir.resolve("equal.tif"));
            Relief.writeMeanHillshade(dem, window, angles, List.of(0.0, 1.0, 0.0, 3.0), light,
                    dir.resolve("weighted.tif"));
            // end::mean[]

            // tag::slrm[]
            Relief.writeSlrm(dem, window, 5, dir.resolve("local5.tif"));
            Relief.writeSlrm(dem, window, 10, dir.resolve("local10.tif"));
            // end::slrm[]
        }
    }
}
