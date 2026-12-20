import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Lighting, relative height and relief at different scales. Real data ©swisstopo. */
public class Scales {
    static final Path DEM = Path.of("examples/fixtures/solothurn.tif");

    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path dir) throws IOException {
        var window = new Window(0, 0, 290, 242);
        try (var dsm = RasterReader.open(Path.of("examples/fixtures/solothurn-dsm.tif"))) {
            // tag::cloud[]
            Relief.writeSkyIllumination(dsm, window, 10, dir.resolve("cloud.tif"));
            // end::cloud[]
        }
        try (var dem = RasterReader.open(DEM)) {
            // tag::dominance[]
            Relief.writeLocalDominance(dem, window, dir.resolve("dominance.tif"));
            // end::dominance[]

            // tag::msrm[]
            Relief.writeMsrm(dem, window, dir.resolve("msrm.tif"));
            // end::msrm[]

            // tag::mstp[]
            Relief.writeMstp(dem, window, dir.resolve("position.tif"));
            // end::mstp[]

            // tag::color[]
            Relief.writeMstpColor(dem, window, dir.resolve("position-color.tif"));
            // end::color[]
        }

        var small = new Window(0, 0, 145, 121);
        try (var wall = model(dir.resolve("wall.tif"), 1, true)) {
            // tag::shadow[]
            var sky = new SkyIlluminationOptions(SkyModel.UNIFORM, 32, GradientMethod.ZEVENBERGEN_THORNE, 1);
            Relief.writeSkyIllumination(wall, small, 10, sky, dir.resolve("uniform.tif"));
            var sun = new Shadow(90, 30, 20, 0.5);
            Relief.writeSkyIllumination(wall, small, 10, sky, sun, dir.resolve("sun.tif"));
            // end::shadow[]

            // tag::height[]
            Relief.writeLocalDominance(wall, small, dir.resolve("observer.tif"));
            var raised = new LocalDominanceOptions(5, new Radii(10, 20, 1), 15);
            Relief.writeLocalDominance(wall, small, raised, dir.resolve("raised.tif"));
            // end::height[]
        }
        try (var fine = model(dir.resolve("fine.tif"), 0.5, false);
             var coarse = model(dir.resolve("coarse.tif"), 2, false)) {
            // tag::width[]
            Relief.writeMsrm(fine, small, dir.resolve("fine-msrm.tif"));
            Relief.writeMsrm(coarse, small, dir.resolve("coarse-msrm.tif"));
            // end::width[]
            // tag::sign[]
            Relief.writeMstpColor(coarse, small, dir.resolve("banks-color.tif"));
            Relief.writeMstp(coarse, small, dir.resolve("banks.tif"));
            // end::sign[]
        }
    }

    private static RasterReader model(Path file, double step, boolean wall) throws IOException {
        var grid = RasterGrid.of(145, 121, 2600000, 1200000, step, -step, GeoKeys.projected(2056, OptionalInt.empty()));
        var meta = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(file, meta, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < w * h; i++) {
                int col = x + i % w - 72, row = y + i / w - 60;
                if (wall) {
                    z.doubles()[i] = Math.abs(col) <= 2 && Math.abs(row) <= 32 ? 8 : 0;
                } else {
                    // Identical raised and sunken strips on either side of the centre.
                    double distance = Math.abs(col) * step;
                    if (Math.abs(distance - 6) <= 2 || Math.abs(distance - 21) <= 8) {
                        z.doubles()[i] = Math.signum(col);
                    }
                }
            }
            return z;
        });
        return RasterReader.open(file);
    }
}
