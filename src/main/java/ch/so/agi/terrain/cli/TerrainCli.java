package ch.so.agi.terrain.cli;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;

final class TerrainCli {
    private static final List<String> COMMANDS = List.of("slope", "aspect", "normals", "profile-curvature",
            "plan-curvature", "tri", "tpi", "roughness");
    private static final String HELP = """
            terrain morphometry slope <dem.tif> <output.tif> [options]
            Replace slope with aspect, normals, profile-curvature, plan-curvature, tri, tpi or roughness.

            All commands use a local projected metre grid. Missing elevation units imply metres.
              --band <index>                         Zero-based elevation band (default 0)
              --bounds <west>,<south>,<east>,<north> Source coordinates with positive cell overlap
              --window <col>,<row>,<width>,<height>  Zero-based pixels inside the raster
            Choose at most one extent. It limits output only. Default is the whole raster.

            slope, aspect, normals
              --method zevenbergen-thorne|horn       Central (default) or weighted differences
              --compute-edges                       Linearly extend the source edge, never fill gaps
              --z-factor <factor>                   Positive exaggeration (default 1), slope and normals only
              --unit degree|percent                 Slope only (default degree)
            Aspect is downhill clockwise from north in degrees, undefined on flats.
            Unit normals have three bands in east, north, up order.
            Profile and plan curvature use inverse metres, positive on convex slopes, NaN on flats.

            tri       --method riley|wilson          Root sum of squares (default) or mean absolute difference
            tpi       --radius <metres>             Positive search radius including at least one neighbour
                      --shape circle|square         Requires radius (default circle)
            TRI, TPI and roughness use metres and eight neighbours unless TPI specifies a radius.
            TPI excludes the centre from the mean. Roughness is the largest absolute difference from it.
            Writes a new Float64 GeoTIFF. Missing required samples yield NaN.""";

    private TerrainCli() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        var command = List.of(args);
        if (command.equals(List.of("--help")) || command.equals(List.of("morphometry", "--help"))
                || args.length == 3 && args[0].equals("morphometry") && COMMANDS.contains(args[1])
                && args[2].equals("--help")) {
            out.println(HELP);
            return 0;
        }
        if (args.length < 4 || !args[0].equals("morphometry") || !COMMANDS.contains(args[1])
                || args[2].startsWith("-") || args[3].startsWith("-")) {
            err.println("Usage: " + HELP);
            return 1;
        }
        try {
            execute(args, err);
            return 0;
        } catch (NoSuchFileException e) {
            err.println("terrain: file or directory not found: " + e.getFile());
        } catch (IOException | IllegalArgumentException e) {
            err.println("terrain: " + e.getMessage());
        }
        return 1;
    }

    private static void execute(String[] args, PrintStream err) throws IOException {
        String command = args[1];
        int band = 0;
        RasterGrid.Window window = null;
        RasterGrid.Bounds bounds = null;
        var defaults = SlopeOptions.DEFAULT;
        var method = defaults.method();
        var edges = defaults.edges();
        var unit = defaults.unit();
        double factor = defaults.zFactor();
        var tri = TriMethod.DEFAULT;
        Double radius = null;
        var shape = Shape.DEFAULT;
        boolean gradient = command.equals("slope") || command.equals("aspect") || command.equals("normals");
        var seen = new HashSet<String>();
        for (int i = 4; i < args.length; i++) {
            String option = args[i];
            if (!seen.add(option)) throw new IllegalArgumentException("Duplicate option " + option);
            boolean allowed = switch (option) {
                case "--band", "--window", "--bounds" -> true;
                case "--method" -> gradient || command.equals("tri");
                case "--unit" -> command.equals("slope");
                case "--z-factor" -> command.equals("slope") || command.equals("normals");
                case "--compute-edges" -> gradient;
                case "--shape", "--radius" -> command.equals("tpi");
                default -> false;
            };
            if (!allowed) throw new IllegalArgumentException("Invalid option for " + command + ": " + option);
            if (option.equals("--compute-edges")) {
                edges = Edges.EXTRAPOLATE;
                continue;
            }
            if (++i >= args.length || args[i].startsWith("--")) {
                throw new IllegalArgumentException("Missing value for " + option);
            }
            String value = args[i];
            switch (option) {
                case "--band" -> band = Integer.parseInt(value);
                case "--bounds", "--window" -> {
                    String[] p = value.split(",", -1);
                    if (p.length != 4) throw new IllegalArgumentException(option + " requires four comma-separated values");
                    if (option.equals("--window")) {
                        window = new RasterGrid.Window(Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                                Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                    } else {
                        bounds = new RasterGrid.Bounds(Double.parseDouble(p[0]), Double.parseDouble(p[1]),
                                Double.parseDouble(p[2]), Double.parseDouble(p[3]));
                    }
                }
                case "--method" -> {
                    if (command.equals("tri")) tri = choice(TriMethod.values(), option, value);
                    else method = choice(GradientMethod.values(), option, value);
                }
                case "--unit" -> unit = choice(SlopeUnit.values(), option, value);
                case "--z-factor" -> factor = Double.parseDouble(value);
                case "--shape" -> shape = choice(Shape.values(), option, value);
                case "--radius" -> radius = Double.parseDouble(value);
            }
        }
        if (bounds != null && window != null) throw new IllegalArgumentException("Choose --bounds or --window");
        if (seen.contains("--shape") && radius == null) throw new IllegalArgumentException("--shape requires --radius");
        Path target = Path.of(args[3]);
        try (var source = RasterReader.open(Path.of(args[2]))) {
            var dem = new ElevationBand(source, band);
            var metadata = source.metadata();
            if (bounds != null) window = RasterGrid.from(metadata).snapAndClip(bounds);
            if (window == null) window = new RasterGrid.Window(0, 0, metadata.width(), metadata.height());
            if (metadata.bands().get(band).unit().isEmpty()) {
                err.println("terrain: no elevation unit for band " + band + ", assuming metres");
            }
            switch (command) {
                case "slope" -> Morphometry.writeSlope(dem, window, new SlopeOptions(method, unit, factor, edges), target);
                case "aspect" -> Morphometry.writeAspect(dem, window, method, edges, target);
                case "normals" -> Morphometry.writeNormals(dem, window, method, factor, edges, target);
                case "profile-curvature" -> Morphometry.writeProfileCurvature(dem, window, target);
                case "plan-curvature" -> Morphometry.writePlanCurvature(dem, window, target);
                case "tri" -> Morphometry.writeTri(dem, window, tri, target);
                case "roughness" -> Morphometry.writeRoughness(dem, window, target);
                case "tpi" -> {
                    if (radius == null) Morphometry.writeTpi(dem, window, target);
                    else Morphometry.writeTpi(dem, window, radius, shape, target);
                }
            }
        }
    }

    private static <E extends Enum<E>> E choice(E[] choices, String option, String value) {
        for (var choice : choices) {
            if (choice.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-').equals(value)) return choice;
        }
        throw new IllegalArgumentException("Invalid value for " + option + ": " + value);
    }
}
