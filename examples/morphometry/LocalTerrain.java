import ch.so.agi.raster.*;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

/** One 0.5 m swissALTI3D crop, ©swisstopo. */
public class LocalTerrain {
    public static void main(String[] args) throws IOException {
        run(Path.of("build"));
    }

    static void run(Path directory) throws IOException {
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var window = new RasterGrid.Window(0, 0, 290, 242);
            // tag::gradients[]
            Morphometry.writeSlope(dem, window, directory.resolve("central.tif"));
            Morphometry.writeSlope(dem, window, GradientMethod.HORN, directory.resolve("horn.tif"));
            // end::gradients[]

            // tag::slope-cog[]
            var writer = new RasterWriter.Options(RasterWriter.Container.AUTO, true,
                    TiffCompression.DEFLATE, 1, 128, 128, RasterWriter.Overview.AVERAGE, false);
            var cog = TerrainOutput.file(directory.resolve("slope-cog.tif")).withWriter(writer).withNoData(-9999);
            Morphometry.writeSlope(cog, new ElevationBand(dem, 0), window, SlopeOptions.DEFAULT);
            // end::slope-cog[]

            // tag::direction[]
            Morphometry.writeAspect(dem, window, directory.resolve("aspect.tif"));
            Morphometry.writeNormals(dem, window, directory.resolve("normals.tif"));
            // end::direction[]

            // tag::curvature[]
            Morphometry.writeProfileCurvature(dem, window, directory.resolve("profile.tif"));
            Morphometry.writePlanCurvature(dem, window, directory.resolve("plan.tif"));
            // end::curvature[]

            // tag::texture[]
            Morphometry.writeTri(dem, window, TriMethod.WILSON, directory.resolve("wilson.tif"));
            Morphometry.writeRoughness(dem, window, directory.resolve("roughness.tif"));
            // end::texture[]

            // tag::position[]
            Morphometry.writeTpi(dem, window, 1, directory.resolve("near.tif"));
            Morphometry.writeTpi(dem, window, 5, directory.resolve("far.tif"));
            // end::position[]

            createStack(dem, directory.resolve("stack.tif"));
            // tag::edges[]
            try (var stack = RasterReader.open(directory.resolve("stack.tif"))) {
                var band = new ElevationBand(stack, 1);
                var options = new SlopeOptions(GradientMethod.ZEVENBERGEN_THORNE,
                        SlopeUnit.DEGREE, 1, Edges.EXTRAPOLATE);
                Morphometry.writeSlope(band, window, options, directory.resolve("edges.tif"));
            }
            // end::edges[]
        }
        for (String name : List.of("central", "horn", "edges", "aspect", "normals", "profile",
                "plan", "wilson", "roughness", "near", "far")) {
            try (var result = RasterReader.open(directory.resolve(name + ".tif"))) {
                System.out.printf(Locale.ROOT, "%s at (145,121) = %.6f%n", name,
                        result.readBand(name.equals("normals") ? 2 : 0, 145, 121, 1, 1).value(0));
            }
        }
    }

    // Band 0 is a horizontal plane. Band 1 contains the original terrain.
    private static void createStack(RasterReader dem, Path target) throws IOException {
        var band = dem.metadata().bands().getFirst();
        var metadata = RasterMetadata.numeric(RasterGrid.from(dem.metadata()), SampleType.Float32,
                OptionalDouble.of(-9999), List.of(band, band));
        RasterWriter.write(target, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var heights = dem.readBand(0, x, y, w, h);
            var stack = new RasterSamples(SampleType.Float32, 2 * w * h);
            for (int i = 0; i < w * h; i++) stack.floats()[2 * i + 1] = (float) heights.value(i);
            return stack;
        });
    }
}
