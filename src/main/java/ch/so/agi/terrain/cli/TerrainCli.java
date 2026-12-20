package ch.so.agi.terrain.cli;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.*;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TerrainCli {
    private static final List<String> MORPHOMETRY = List.of("slope", "aspect", "normals", "profile-curvature",
            "plan-curvature", "tri", "tpi", "roughness");
    private static final List<String> RELIEF = List.of("hillshade", "multi-hillshade", "mean-hillshade", "slrm",
            "svf", "asvf", "positive-openness", "negative-openness", "vat", "simple-red-relief", "ambient-occlusion",
            "sky-illumination", "local-dominance", "msrm", "mstp");
    private static final Map<String, Set<String>> OPTIONS = Map.of(
            "ambient-occlusion", Set.of("--method", "--bias", "--z-factor", "--directions",
                    "--rays", "--bounces", "--reflectance"),
            "sky-illumination", Set.of("--sky-model", "--directions", "--z-factor", "--method", "--compute-shadow",
                    "--sun-azimuth", "--sun-elevation", "--shadow-distance", "--shadow-weight"),
            "local-dominance", Set.of("--observer-height", "--radii", "--angular-resolution"),
            "msrm", Set.of("--feature-min", "--feature-max", "--scaling-factor"),
            "mstp", Set.of("--local-scale", "--meso-scale", "--broad-scale", "--color", "--lightness"));
    private static final String COMMON = """
            terrain <group> <command> <dem.tif> <output.tif> [options]

            All commands use a local projected metre grid. Missing elevation units imply metres.
              --band <index>                         Zero-based elevation band (default 0)
              --bounds <west>,<south>,<east>,<north> Source coordinates with positive cell overlap
              --window <col>,<row>,<width>,<height>  Zero-based pixels inside the raster
            Choose at most one extent. It limits output only. Default is the whole raster.
            Writes a new GeoTIFF. Numeric results use Float64 and NaN for missing support.
            Simple Red Relief and mstp --color use UInt8 RGBA and transparent black for missing support.
            """;
    private static final String MORPHOMETRY_HELP = """

            terrain morphometry slope <dem.tif> <output.tif> [options]
            Replace slope with aspect, normals, profile-curvature, plan-curvature, tri, tpi or roughness.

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
            """;
    private static final String RELIEF_HELP = """

            terrain relief hillshade <dem.tif> <output.tif> [options]
            Choose one relief command from the groups below.

            hillshade, multi-hillshade, mean-hillshade produce intensities from 0 to 1.
              --sun-elevation <degrees>             Above horizon, 0 to 90 (default 35)
              --method zevenbergen-thorne|horn      Central (default) or weighted differences
              --z-factor <factor>                   Positive exaggeration (default 1)
              --compute-edges                       Extend source edges linearly, never fill gaps
            Azimuths are clockwise from grid north in degrees [0, 360).
            hillshade
              --sun-azimuth <degrees>               Light direction (default 315)
            multi-hillshade writes one band per direction. mean-hillshade writes their mean.
              --directions <count>                  Equal spacing from north (default 16)
              --azimuths <a,b,...>                  Instead of count, distinct angles in given order
              --weights <w1,w2,...>                 Mean only, one per angle (default equal)
            Use 1 to 65535 directions (at most 4095 for a stack before compression).
            Use finite non-negative weights with at least one positive value.
            slrm returns height minus local mean in metres, including the centre.
              --radius <metres>                     Required, must reach a neighbour
              --shape square|circle                 Default square, radius is half the side

            svf, asvf (0 to 1), positive-openness, negative-openness (degrees)
              --radius <metres>                     Required, must reach a cell in every direction
              --directions <count>                  3 to 65535, equally spaced from north (default 16)
              --noise <level>                       0, 1, 2, 3 start at 0, 10, 20, 40 percent (default 0)
              --z-factor <factor>                   Positive exaggeration (default 1)
            asvf only
              --azimuth <degrees>                   Preferred direction [0, 360) (default 315)
              --anisotropy-level <level>            1 broad (default) or 2 concentrated

            vat combines slope, hillshade, positive openness and SVF (0 to 1).
              --preset general|flat|combined        Default combined, radii 10 and 20 longer cell sides
              --general-opacity <percent>           Integer 0 to 100, combined only (default 50)
            simple-red-relief combines slope and square SLRM as colour.
              --radius <metres>                     Positive SLRM radius reaching a neighbour (default 20)
            Horizon and composite commands require complete support. No edge extrapolation.

            ambient-occlusion returns diffuse light from 0 (dark) to 1 (full light).
              --radius <metres>                     Required horizontal distance into a neighbour
              --method raytracing|horizon           Default raytracing
              --bias <exponent>                     Positive, above 1 favours low rays (default 1)
              --z-factor <factor>                   Positive exaggeration (default 1)
            raytracing only
              --rays <count>                        Positive primary ray count (default 128)
              --bounces <count>                     Non-negative reflection limit (default 0)
              --reflectance <fraction>              In (0, 1], needs positive bounces (default 1)
            horizon only
              --directions <count>                  Positive sector count (default 32)
            Requires valid heights throughout the disk. No edge extrapolation.

            sky-illumination returns light relative to a clear horizontal surface (0 to 1).
              --radius <metres>                     Required, must reach a cell in every direction
              --sky-model overcast|uniform          CIE overcast (default) or constant luminance
              --directions <count>                  3 to 65535 from north (default 32)
              --method zevenbergen-thorne|horn      Central (default) or weighted differences
              --z-factor <factor>                   Positive exaggeration of slopes and horizons (default 1)
              --compute-shadow                      Mix in direct sun visibility (default off)
            Only with --compute-shadow
              --sun-azimuth <degrees>               From grid north in [0, 360) (default 315)
              --sun-elevation <degrees>             Above horizon, 0 to 90 (default 35)
              --shadow-distance <metres>            Positive, reaches a neighbour (default radius)
              --shadow-weight <fraction>            In (0, 1) (default 0.2)

            local-dominance is 1 on a level surface and can exceed 1.
              --observer-height <metres>            Positive (default 1.7)
              --radii <min,max,step>                Search distances in metres (default 10,20,1)
              --angular-resolution <degrees>        Positive divisor of 360 up to 180 (default 15)
            msrm returns signed multi-scale relief in metres.
              --feature-min <metres>                Non-negative minimum width (default 1)
              --feature-max <metres>                Above minimum and longer cell side (default 20)
              --scaling-factor <integer>            Positive radius exponent (default 2)
            mstp returns signed standardised deviations in local, meso, broad order.
              --local-scale <min,max,step>          Metres (default 2,6,2)
              --meso-scale <min,max,step>           Metres (default 8,16,4)
              --broad-scale <min,max,step>          Metres (default 20,40,10)
              --color                               Broad, meso, local magnitudes as RGB with alpha
              --lightness <factor>                  Positive, only with --color (default 0.9)
            Use positive radius triples with min <= max. MSTP ranges must be ordered,
            with distinct windows. All four require full support. No edge extrapolation.
            """;

    private TerrainCli() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        String group = args.length == 0 ? "" : args[0];
        boolean knownGroup = group.equals("morphometry") || group.equals("relief");
        var commands = group.equals("relief") ? RELIEF : MORPHOMETRY;
        boolean knownCommand = knownGroup && args.length >= 2 && commands.contains(args[1]);
        if (args.length == 1 && group.equals("--help")) {
            out.print(COMMON + MORPHOMETRY_HELP + RELIEF_HELP);
            return 0;
        }
        if ((args.length == 2 && knownGroup || args.length == 3 && knownCommand)
                && args[args.length - 1].equals("--help")) {
            out.print(COMMON + (group.equals("relief") ? RELIEF_HELP : MORPHOMETRY_HELP));
            return 0;
        }
        if (args.length < 4 || !knownCommand
                || args[2].startsWith("-") || args[3].startsWith("-")) {
            err.print("Usage: " + COMMON + MORPHOMETRY_HELP + RELIEF_HELP);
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
        var shape = command.equals("slrm") ? Relief.SLRM_SHAPE : Shape.DEFAULT;
        double elevation = HillshadeOptions.DEFAULT.sunElevation();
        double azimuth = Relief.SUN_AZIMUTH;
        var angles = Relief.AZIMUTHS;
        List<Double> weights = null;
        boolean multiple = command.equals("multi-hillshade") || command.equals("mean-hillshade");
        boolean shade = multiple || command.equals("hillshade");
        boolean gradient = shade || command.equals("slope") || command.equals("aspect") || command.equals("normals");
        boolean sky = command.equals("svf") || command.equals("asvf") || command.endsWith("-openness");
        int directions = SkyViewOptions.DEFAULT.directions();
        int noise = SkyViewOptions.DEFAULT.noise();
        if (sky) factor = SkyViewOptions.DEFAULT.zFactor();
        double preferred = Relief.ASVF_AZIMUTH;
        int level = Relief.ANISOTROPY_LEVEL;
        var preset = VatPreset.COMBINED;
        Integer opacity = null;
        boolean occlusion = command.equals("ambient-occlusion");
        boolean illumination = command.equals("sky-illumination");
        var specific = OPTIONS.getOrDefault(command, Set.of());
        var options = new HashMap<String, String>();
        var seen = new HashSet<String>();
        for (int i = 4; i < args.length; i++) {
            String option = args[i];
            if (!seen.add(option)) throw new IllegalArgumentException("Duplicate option " + option);
            boolean commandOption = specific.contains(option);
            boolean allowed = commandOption || switch (option) {
                case "--band", "--window", "--bounds" -> true;
                case "--method" -> gradient || command.equals("tri");
                case "--unit" -> command.equals("slope");
                case "--z-factor" -> sky || gradient && !command.equals("aspect");
                case "--compute-edges" -> gradient;
                case "--radius" -> illumination || occlusion || sky || command.equals("simple-red-relief") || command.equals("tpi") || command.equals("slrm");
                case "--shape" -> command.equals("tpi") || command.equals("slrm");
                case "--sun-elevation" -> shade;
                case "--sun-azimuth" -> command.equals("hillshade");
                case "--directions" -> sky || multiple;
                case "--azimuths" -> multiple;
                case "--noise" -> sky;
                case "--azimuth", "--anisotropy-level" -> command.equals("asvf");
                case "--preset", "--general-opacity" -> command.equals("vat");
                case "--weights" -> command.equals("mean-hillshade");
                default -> false;
            };
            if (!allowed) throw new IllegalArgumentException("Invalid option for " + command + ": " + option);
            if (option.equals("--compute-shadow") || option.equals("--color")) {
                options.put(option, "true");
                continue;
            }
            if (option.equals("--compute-edges")) {
                edges = Edges.EXTRAPOLATE;
                continue;
            }
            if (++i >= args.length || args[i].startsWith("--")) {
                throw new IllegalArgumentException("Missing value for " + option);
            }
            String value = args[i];
            if (commandOption) {
                options.put(option, value);
                continue;
            }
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
                case "--sun-elevation" -> elevation = Double.parseDouble(value);
                case "--sun-azimuth" -> azimuth = Double.parseDouble(value);
                case "--directions" -> {
                    if (sky) directions = Integer.parseInt(value);
                    else angles = Relief.evenAzimuths(Integer.parseInt(value));
                }
                case "--noise" -> noise = Integer.parseInt(value);
                case "--azimuth" -> preferred = Double.parseDouble(value);
                case "--anisotropy-level" -> level = Integer.parseInt(value);
                case "--preset" -> preset = choice(VatPreset.values(), option, value);
                case "--general-opacity" -> opacity = Integer.valueOf(value);
                case "--azimuths" -> angles = numbers(value, option);
                case "--weights" -> weights = numbers(value, option);
            }
        }
        if (bounds != null && window != null) throw new IllegalArgumentException("Choose --bounds or --window");
        if (seen.contains("--directions") && seen.contains("--azimuths")) {
            throw new IllegalArgumentException("Choose --directions or --azimuths");
        }
        if ((illumination || sky || occlusion || command.equals("slrm")) && radius == null) {
            throw new IllegalArgumentException(command + " requires --radius");
        }
        if (opacity != null && preset != VatPreset.COMBINED) {
            throw new IllegalArgumentException("--general-opacity requires the combined preset");
        }
        var search = sky ? new SkyViewOptions(directions, noise, factor) : null;
        if (seen.contains("--shape") && radius == null) throw new IllegalArgumentException("--shape requires --radius");
        var ambient = occlusion ? ambientOptions(options) : null;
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
                case "slrm" -> Relief.writeSlrm(dem, window, radius, shape, target);
                case "sky-illumination" -> {
                    var d = SkyIlluminationOptions.DEFAULT;
                    var light = new SkyIlluminationOptions(
                            options.containsKey("--sky-model") ? choice(SkyModel.values(), "--sky-model", options.get("--sky-model")) : d.skyModel(),
                            count(options, "--directions", d.directions()),
                            options.containsKey("--method") ? choice(GradientMethod.values(), "--method", options.get("--method")) : d.method(),
                            number(options, "--z-factor", d.zFactor()));
                    if (options.containsKey("--compute-shadow")) {
                        var sun = new Shadow(radius);
                        var shadow = new Shadow(number(options, "--sun-azimuth", sun.sunAzimuth()),
                                number(options, "--sun-elevation", sun.sunElevation()),
                                number(options, "--shadow-distance", radius), number(options, "--shadow-weight", sun.weight()));
                        Relief.writeSkyIllumination(dem, window, radius, light, shadow, target);
                    } else {
                        for (String key : List.of("--sun-azimuth", "--sun-elevation", "--shadow-distance", "--shadow-weight")) {
                            if (options.containsKey(key)) throw new IllegalArgumentException(key + " requires --compute-shadow");
                        }
                        Relief.writeSkyIllumination(dem, window, radius, light, target);
                    }
                }
                case "local-dominance" -> {
                    var d = LocalDominanceOptions.DEFAULT;
                    Relief.writeLocalDominance(dem, window, new LocalDominanceOptions(
                            number(options, "--observer-height", d.observerHeightMetres()),
                            radii(options, "--radii", d.radii()),
                            count(options, "--angular-resolution", d.angularResolution())), target);
                }
                case "msrm" -> {
                    var d = MsrmOptions.DEFAULT;
                    Relief.writeMsrm(dem, window, new MsrmOptions(number(options, "--feature-min", d.featureMinMetres()),
                            number(options, "--feature-max", d.featureMaxMetres()),
                            count(options, "--scaling-factor", d.scalingFactor())), target);
                }
                case "mstp" -> {
                    var d = MstpOptions.DEFAULT;
                    var scales = new MstpOptions(radii(options, "--local-scale", d.localScale()),
                            radii(options, "--meso-scale", d.mesoScale()), radii(options, "--broad-scale", d.broadScale()));
                    if (options.containsKey("--color")) {
                        Relief.writeMstpColor(dem, window, scales, number(options, "--lightness", Relief.MSTP_LIGHTNESS), target);
                    } else {
                        if (options.containsKey("--lightness")) throw new IllegalArgumentException("--lightness requires --color");
                        Relief.writeMstp(dem, window, scales, target);
                    }
                }
                case "ambient-occlusion" -> Relief.writeAmbientOcclusion(dem, window, radius, ambient, target);
                case "svf" -> Relief.writeSvf(dem, window, radius, search, target);
                case "asvf" -> Relief.writeAsvf(dem, window, radius, search, preferred, level, target);
                case "positive-openness" -> Relief.writePositiveOpenness(dem, window, radius, search, target);
                case "negative-openness" -> Relief.writeNegativeOpenness(dem, window, radius, search, target);
                case "vat" -> {
                    if (opacity == null) Relief.writeVat(dem, window, preset, target);
                    else Relief.writeVat(dem, window, opacity, target);
                }
                case "simple-red-relief" -> {
                    if (radius == null) Relief.writeSimpleRedRelief(dem, window, target);
                    else Relief.writeSimpleRedRelief(dem, window, radius, target);
                }
                case "hillshade" -> Relief.writeHillshade(dem, window, azimuth,
                        new HillshadeOptions(elevation, method, factor, edges), target);
                case "multi-hillshade" -> Relief.writeMultiHillshade(dem, window, angles,
                        new HillshadeOptions(elevation, method, factor, edges), target);
                case "mean-hillshade" -> {
                    var light = new HillshadeOptions(elevation, method, factor, edges);
                    if (weights == null) Relief.writeMeanHillshade(dem, window, angles, light, target);
                    else Relief.writeMeanHillshade(dem, window, angles, weights, light, target);
                }
                case "tpi" -> {
                    if (radius == null) Morphometry.writeTpi(dem, window, target);
                    else Morphometry.writeTpi(dem, window, radius, shape, target);
                }
            }
        }
    }

    private static double number(Map<String, String> options, String key, double fallback) {
        return options.containsKey(key) ? Double.parseDouble(options.get(key)) : fallback;
    }

    private static int count(Map<String, String> options, String key, int fallback) {
        return options.containsKey(key) ? Integer.parseInt(options.get(key)) : fallback;
    }

    private static Radii radii(Map<String, String> options, String key, Radii fallback) {
        if (!options.containsKey(key)) return fallback;
        var values = numbers(options.get(key), key);
        if (values.size() != 3) throw new IllegalArgumentException(key + " requires min,max,step in metres");
        return new Radii(values.get(0), values.get(1), values.get(2));
    }

    private static Relief.OcclusionOptions ambientOptions(Map<String, String> args) {
        var rays = Relief.RaytracingOptions.DEFAULT;
        var sky = Relief.HorizonOptions.DEFAULT;
        String method = args.getOrDefault("--method", "raytracing");
        Relief.OcclusionOptions defaults = switch (method) {
            case "raytracing" -> rays;
            case "horizon" -> sky;
            default -> throw new IllegalArgumentException("Invalid value for --method: " + method);
        };
        double bias = number(args, "--bias", defaults.bias());
        double factor = number(args, "--z-factor", defaults.zFactor());
        if (defaults instanceof Relief.HorizonOptions) {
            for (String option : List.of("--rays", "--bounces", "--reflectance")) {
                if (args.containsKey(option)) throw new IllegalArgumentException(option + " requires raytracing");
            }
            int count = count(args, "--directions", sky.directions());
            return new Relief.HorizonOptions(count, bias, factor);
        }
        if (args.containsKey("--directions")) throw new IllegalArgumentException("--directions requires horizon");
        int count = count(args, "--rays", rays.rays());
        int bounces = count(args, "--bounces", rays.bounces());
        double reflectance = rays.reflectance();
        if (args.containsKey("--reflectance")) {
            if (bounces <= 0) throw new IllegalArgumentException("--reflectance requires positive --bounces");
            reflectance = Double.parseDouble(args.get("--reflectance"));
        }
        return new Relief.RaytracingOptions(count, bounces, reflectance, bias, factor);
    }

    private static List<Double> numbers(String value, String option) {
        try {
            return Arrays.stream(value.split(",", -1)).map(Double::valueOf).toList();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " requires a comma-separated list of numbers");
        }
    }

    private static <E extends Enum<E>> E choice(E[] choices, String option, String value) {
        for (var choice : choices) {
            if (choice.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-').equals(value)) return choice;
        }
        throw new IllegalArgumentException("Invalid value for " + option + ": " + value);
    }
}
