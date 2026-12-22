package ch.so.agi.terrain.cli;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.TiffCompression;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.change.Change;
import ch.so.agi.terrain.hydrology.Hydrology;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import ch.so.agi.terrain.measurement.Measurement;
import ch.so.agi.terrain.measurement.Measurement.*;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.*;
import ch.so.agi.terrain.solar.Solar;
import ch.so.agi.terrain.visibility.Visibility;
import ch.so.agi.terrain.visibility.Visibility.Observer;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

final class TerrainCli {
    private static final List<String> MORPHOMETRY = List.of("slope", "aspect", "normals", "profile-curvature",
            "plan-curvature", "tri", "tpi", "roughness", "geomorphons");
    private static final List<String> RELIEF = List.of("hillshade", "multi-hillshade", "mean-hillshade", "slrm",
            "svf", "asvf", "positive-openness", "negative-openness", "vat", "simple-red-relief", "ambient-occlusion",
            "sky-illumination", "local-dominance", "msrm", "mstp", "e4mstp", "pca-multi-hillshade",
            "enhanced-prismatic-openness");
    private static final Set<String> RGBA = Set.of("simple-red-relief", "e4mstp", "enhanced-prismatic-openness");
    private static final List<String> SOLAR = List.of("shadow-mask", "position", "sunshine-duration", "irradiance", "irradiation");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssXXX", java.util.Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final List<String> HYDROLOGY = List.of("depression-depth", "fill-depressions",
            "breach-depressions", "flow-direction", "flow-accumulation", "watershed", "streams", "twi",
            "hand", "mfd-accumulation");
    private static final Set<String> SKY = Set.of("--directions", "--noise", "--z-factor");
    private static final Set<String> FLAGS = Set.of("--compute-edges", "--compute-shadow", "--color", "--cog");
    private static final Map<String, Set<String>> OPTIONAL = Map.ofEntries(
            Map.entry("position", Set.of("--grid-convergence")),
            Map.entry("sunshine-duration", Set.of("--grid-convergence")),
            Map.entry("irradiance", Set.of("--sky-model", "--directions", "--method")),
            Map.entry("irradiation", Set.of("--grid-convergence", "--sky-model", "--directions", "--method")),
            Map.entry("slope", Set.of("--method", "--unit", "--compute-edges", "--z-factor")),
            Map.entry("aspect", Set.of("--method", "--compute-edges")),
            Map.entry("normals", Set.of("--method", "--compute-edges", "--z-factor")),
            Map.entry("tri", Set.of("--method")),
            Map.entry("geomorphons", Set.of("--inner-radius", "--flat-angle")),
            Map.entry("tpi", Set.of("--radius", "--shape", "--scales")),
            Map.entry("hillshade", Set.of("--sun-azimuth", "--sun-elevation", "--method", "--z-factor",
                    "--compute-edges")),
            Map.entry("multi-hillshade", Set.of("--directions", "--azimuths", "--sun-elevation", "--method",
                    "--z-factor", "--compute-edges")),
            Map.entry("mean-hillshade", Set.of("--directions", "--azimuths", "--sun-elevation", "--method",
                    "--z-factor", "--compute-edges", "--weights")),
            Map.entry("slrm", Set.of("--shape")),
            Map.entry("svf", SKY),
            Map.entry("asvf", Set.of("--directions", "--noise", "--z-factor", "--azimuth", "--anisotropy-level")),
            Map.entry("positive-openness", SKY),
            Map.entry("negative-openness", SKY),
            Map.entry("vat", Set.of("--preset", "--general-opacity")),
            Map.entry("simple-red-relief", Set.of("--radius")),
            Map.entry("depression-depth", Set.of("--nodata-edge")),
            Map.entry("fill-depressions", Set.of("--nodata-edge", "--max-depth")),
            Map.entry("breach-depressions", Set.of("--nodata-edge", "--max-depth", "--max-length")),
            Map.entry("flow-direction", Set.of("--nodata-edge", "--flats")),
            Map.entry("flow-accumulation", Set.of("--unit", "--flow-width")),
            Map.entry("watershed", Set.of("--xy", "--outlets", "--snap-distance", "--min-area")),
            Map.entry("hand", Set.of("--dem-band", "--direction-band", "--stream-band")),
            Map.entry("mfd-accumulation", Set.of("--unit", "--flow-width", "--exponent", "--flats", "--nodata-edge")),
            Map.entry("twi", Set.of("--sca-band", "--slope-band")),
            Map.entry("line-of-sight", Set.of("--target-height")),
            Map.entry("viewshed", Set.of("--target-height")),
            Map.entry("cumulative-viewshed", Set.of("--target-height")),
            Map.entry("profile", Set.of("--interpolation")),
            Map.entry("volume", Set.of("--reference-height", "--plane", "--vertical-epsg")),
            Map.entry("contours", Set.of("--base")),
            Map.entry("difference", Set.of("--old-band", "--new-band", "--vertical-epsg")),
            Map.entry("cut-fill", Set.of("--old-band", "--new-band", "--vertical-epsg", "--threshold")),
            Map.entry("ambient-occlusion", Set.of("--method", "--bias", "--z-factor", "--directions", "--rays",
                    "--bounces", "--reflectance")),
            Map.entry("sky-illumination", Set.of("--sky-model", "--directions", "--z-factor", "--method",
                    "--compute-shadow", "--sun-azimuth", "--sun-elevation", "--shadow-distance", "--shadow-weight")),
            Map.entry("local-dominance", Set.of("--observer-height", "--radii", "--angular-resolution")),
            Map.entry("msrm", Set.of("--feature-min", "--feature-max", "--scaling-factor")),
            Map.entry("e4mstp", Set.of("--radius", "--flat-radius", "--directions", "--mstp-opacity", "--lightness",
                    "--observer-height", "--radii", "--angular-resolution", "--local-scale", "--meso-scale", "--broad-scale")),
            Map.entry("pca-multi-hillshade", Set.of("--directions", "--azimuths", "--sun-elevation", "--method",
                    "--z-factor", "--compute-edges", "--components", "--color", "--clip-sigma")),
            Map.entry("enhanced-prismatic-openness", Set.of("--radius", "--directions", "--noise", "--z-factor",
                    "--method", "--azimuths", "--sun-elevation", "--openness-opacity")),
            Map.entry("mstp", Set.of("--local-scale", "--meso-scale", "--broad-scale", "--color", "--lightness")));
    private static final Set<String> SIGHT = Set.of("--observer-height", "--earth-radius", "--refraction-coefficient");

    private static final Set<String> OUTPUT = Set.of("--format", "--cog", "--compression", "--tile",
            "--predictor", "--zstd-level", "--overview", "--nodata", "--threads", "--cog-temp",
            "--tile-files", "--start-tile");
    private static final String BAND = """
              --band <index>                         Zero-based elevation band (default 0)
            """;
    private static final String EXTENT = """

            Local or HTTP(S) GeoTIFF on a projected metre grid. DEMs without elevation units use metres.
              --bounds <west>,<south>,<east>,<north> Source coordinates with positive cell overlap
              --window <col>,<row>,<width>,<height>  Zero-based pixels inside the raster
            Choose at most one extent. It limits output only. Default is the whole raster.
            """;
    private static String writing(String command) {
        boolean nearest = RGBA.contains(command) || switch (command) {
            case "aspect", "normals", "geomorphons", "viewshed", "cumulative-viewshed",
                    "flow-direction", "flow-accumulation", "mfd-accumulation", "watershed", "streams", "shadow-mask" -> true;
            default -> false;
        };
        return """
            Writes new local files only. Numeric results use Float64 with missing values.
              --format auto|classic|bigtiff          TIFF container (default auto)
              --compression none|deflate|lzw|zstd    Lossless codec (default deflate)
              --predictor 1|2|3                      Default 1. Compressed UInt8 also allows 2, Float64 3.
              --zstd-level 1|2|3                     ZSTD only (default 3)
              --tile <width>,<height>                TIFF blocks, multiples of 16 (default 256,256)
              --cog                                  Cloud optimized TIFF, square blocks up to 1024
              --cog-temp <directory>                 Single COG only. Existing writable directory, checked even without overviews
              --threads <count>                      Positive worker limit (default 1)
              --tile-files <width>,<height>          Separate nonempty files in output directory, size in cells
              --start-tile <id>                      First file ID in row order (default 0), only with --tile-files
            """ + (nearest ? "  --overview nearest                   COG only, nearest required\n"
                    : "  --overview nearest|average           COG only, default nearest\n")
                + (RGBA.contains(command) ? ""
                    : "  --nodata <value>                     Numeric output only, finite or NaN (default NaN)\n")
                + (command.isEmpty() ? "Use nearest for aspect, normals, geomorphons, visibility, D8 directions, "
                    + "accumulation, watersheds, streams, shadow masks and RGBA.\n" : "");
    }

    private static final String GRADIENT = """
              --method zevenbergen-thorne|horn       Central (default) or weighted differences
              --compute-edges                       Linearly extend the source edge, never fill gaps
            """;
    private static final String FACTOR = "  --z-factor <factor>                   Positive exaggeration (default 1)\n";
    private static final String SHADE = GRADIENT + FACTOR + """
              --sun-elevation <degrees>             Above horizon, 0 to 90 (default 35)
            Intensities from 0 to 1. Azimuths clockwise from grid north in degrees [0, 360).
            """;
    private static final String MULTIPLE = SHADE + """
              --directions <count>                  1 to 65535, equal spacing from north (default 16)
              --azimuths <a,b,...>                  Instead of count, distinct angles in given order
            """;
    private static final String HORIZON = FACTOR + """
              --radius <metres>                     Required, must reach a cell in every direction
              --directions <count>                  3 to 65535, equally spaced from north (default 16)
              --noise <level>                       0, 1, 2, 3 start at 0, 10, 20, 40 percent (default 0)
            Requires complete support. No edge extrapolation.
            """;

    private static final String DOMINANCE = """
              --observer-height <metres>            Positive (default 1.7)
              --radii <min,max,step>                Dominance distances in metres (default 10,20,1)
              --angular-resolution <degrees>        Positive divisor of 360 up to 180 (default 15)
            """;

    private static final String SCALES = """
              --local-scale <min,max,step>          Metres (default 2,6,2)
              --meso-scale <min,max,step>           Metres (default 8,16,4)
              --broad-scale <min,max,step>          Metres (default 20,40,10)
            """;

    private static String localHelp(String group, String command) {
        var help = new StringBuilder();
        var names = group.equals("morphometry") ? MORPHOMETRY : RELIEF;
        for (String name : names) {
            if (!command.isEmpty() && !name.equals(command)) continue;
            help.append("terrain ").append(group).append(' ').append(name).append(" <file-or-url> <output> [options]\n");
            help.append(switch (name) {
                case "slope" -> GRADIENT + FACTOR + "  --unit degree|percent                 Slope unit (default degree)\n";
                case "aspect" -> GRADIENT + "Downhill clockwise from north in degrees, undefined on flats.\n";
                case "normals" -> GRADIENT + FACTOR + "Unit normals in east, north, up order.\n";
                case "profile-curvature", "plan-curvature" -> "Inverse metres, positive on convex slopes, NaN on flats.\n";
                case "tri" -> """
                      --method riley|wilson            Root sum of squares (default) or mean absolute difference
                    Uses eight neighbours. Result in metres.
                    """;
                case "roughness" -> "Largest absolute difference from the centre in metres using eight neighbours.\n";
                case "tpi" -> """
                      --radius <metres>                Positive search radius reaching at least one neighbour
                      --scales r1,r2,...               2 to 65535 strictly increasing such radii instead of --radius
                      --shape circle|square            Requires --radius or --scales (default circle)
                    Centre minus mean neighbour height (m). Default eight neighbours. Include the radius boundary.
                    Each scale has its own band in list order and its own valid extent. No edge extrapolation.
                    """;
                case "geomorphons" -> """
                      --radius <metres>                Required outer search radius
                      --inner-radius <metres>          Skip through this distance (default 0, less than radius)
                      --flat-angle <degrees>           Level through this angle in [0,90) (default 1)
                    All eight grid rays need centres strictly between the two radii. Tied angles are neutral.
                    1 flat, 2 peak, 3 ridge, 4 shoulder, 5 spur, 6 slope, 7 hollow, 8 footslope, 9 valley, 10 pit.
                    """;
                case "hillshade" -> SHADE + "  --sun-azimuth <degrees>               Light direction (default 315)\n";
                case "multi-hillshade" -> MULTIPLE + "One band per direction. A TIFF block must fit all bands.\n";
                case "mean-hillshade" -> MULTIPLE + """
                      --weights <w1,w2,...>            One per angle (default equal)
                    Mean intensity. Use finite non-negative weights with at least one positive value.
                    """;
                case "slrm" -> """
                    Height minus local mean in metres, including the centre.
                      --radius <metres>                Required, must reach a neighbour
                      --shape square|circle            Default square, radius is half the side
                    """;
                case "svf" -> HORIZON + "Sky-view factor from 0 to 1.\n";
                case "positive-openness", "negative-openness" -> HORIZON + "Openness in degrees.\n";
                case "asvf" -> HORIZON + """
                      --azimuth <degrees>              Preferred direction [0, 360) (default 315)
                      --anisotropy-level <level>       1 broad (default) or 2 concentrated
                    Anisotropic sky-view factor from 0 to 1.
                    """;
                case "vat" -> """
                    Combine slope, hillshade, positive openness and SVF (0 to 1). Complete support required.
                      --preset general|flat|combined   Default combined, radii 10 and 20 longer cell sides
                      --general-opacity <percent>      Integer 0 to 100, combined only (default 50)
                    """;
                case "simple-red-relief" -> """
                    Combine slope and square SLRM as UInt8 RGBA. Transparent black for missing support.
                      --radius <metres>                Positive SLRM radius reaching a neighbour (default 20)
                    """;
                case "ambient-occlusion" -> """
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
                    """;
                case "sky-illumination" -> """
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
                    Full support required. No edge extrapolation.
                    """;
                case "local-dominance" -> """
                    local-dominance is 1 on a level surface and can exceed 1.
                    """ + DOMINANCE + """
                    Full support required. No edge extrapolation.
                    """;
                case "msrm" -> """
                    msrm returns signed multi-scale relief in metres.
                      --feature-min <metres>                Non-negative minimum width (default 1)
                      --feature-max <metres>                Above minimum and longer cell side (default 20)
                      --scaling-factor <integer>            Positive radius exponent (default 2)
                    Full support required. No edge extrapolation.
                    """;
                case "e4mstp" -> """
                    Enhanced MSTP in RGBA. Strict support, central slope, true heights, noise levels 0 and 3.
                    """ + SCALES + """
                      --lightness <factor>                  Positive MSTP multiplier (default 0.9)
                      --mstp-opacity <percent>              Integer 0 to 100 (default 90)
                    """ + DOMINANCE + """
                      --radius <metres>                     Both openness layers and first sky view (default 5)
                      --flat-radius <metres>                Larger second sky view radius (default 10)
                      --directions <count>                  Horizon bearings, 3 to 65535 (default 16)
                    Use ordered positive radius triples with min <= max and distinct scale windows.
                    """;
                case "pca-multi-hillshade" -> SHADE + """
                    Centred scores, highest variance first. A full source scan precedes even a small output window.
                      --directions <count>                  3 to 64 lights, equal spacing from north (default 16)
                      --azimuths <a,b,...>                  Instead of count, 3 to 64 distinct ordered angles
                      --components <count>                  1 to number of lights (default 3), numeric only
                      --color                               First three scores as RGBA, nearest overviews only
                      --clip-sigma <factor>                 Positive half range in standard deviations (default 2), only with --color
                    """;
                case "enhanced-prismatic-openness" -> FACTOR + """
                    RGB hillshade with inverted negative then positive openness. Complete support required.
                      --method zevenbergen-thorne|horn      Central (default) or weighted differences for shading
                      --azimuths <r,g,b>                    Distinct lights clockwise from north [0,360) (default 315,22.5,90)
                      --sun-elevation <degrees>             Above horizon, 0 to 90 (default 35)
                      --radius <metres>                     Both openness layers (default 5)
                      --directions <count>                  Horizon bearings, 3 to 65535 (default 16)
                      --noise <level>                       0, 1, 2, 3 start at 0, 10, 20, 40 percent (default 0)
                      --openness-opacity <percent>          Integer 0 to 100 per overlay (default 50)
                    """;
                case "mstp" -> """
                    mstp returns signed standardised deviations in local, meso, broad order.
                    """ + SCALES + """
                      --color                               Broad, meso, local magnitudes as RGB with alpha
                      --lightness <factor>                  Positive, only with --color (default 0.9)
                    Use ordered positive radius triples with min <= max and distinct windows.
                    With --color use nearest overviews and transparent black for missing support.
                    Full support required. No edge extrapolation.
                    """;
                default -> throw new IllegalArgumentException("Unknown terrain command");
            });
        }
        return help.append(BAND).append(EXTENT).append(writing(command)).toString();
    }

    private static final String DIFFERENCE = """
            terrain change difference <old> <new> <output> [options]
            Write new minus old in metres. Missing on either side gives NoData. No threshold.
            """;
    private static final String CUT_FILL = """
            terrain change cut-fill <old> <new> [options]
              --threshold <metres>                   Finite, nonnegative (default 0)
            Only absolute changes strictly above the threshold contribute their full volume.
            Report valid and missing cells and areas (m²), cut, fill and signed net (m³) on stdout.
            Net is positive for fill. Valid area includes unchanged cells. No output or worker options.
            """;
    private static final String PAIR = """
            Both inputs must have the same grid, pixel convention and horizontal and vertical CRS.
              --old-band <index>                     Earlier elevation band, zero-based (default 0)
              --new-band <index>                     Later elevation band, zero-based (default 0)
              --vertical-epsg <code>                 Confirm common height CRS if missing (up, metres)
            No alignment or height transformation. Options for writing apply only to difference.
            """;
    private static final List<String> VISIBILITY = List.of("horizon", "line-of-sight", "viewshed", "cumulative-viewshed");

    private static boolean sightReport(String command) {
        return command.equals("horizon") || command.equals("line-of-sight");
    }

    private static String visibilityHelp(String command) {
        StringBuilder help = new StringBuilder();
        for (String name : VISIBILITY) {
            if (!command.isEmpty() && !command.equals(name)) continue;
            help.append("terrain visibility ").append(name).append(" <file-or-url> ");
            help.append(switch (name) {
                case "horizon" -> "--xy x,y --radius <metres> --azimuths a,b,...\n"
                        + "  Distinct degrees clockwise from grid north [0,360). CSV azimuthDegrees,elevationDegrees,distanceMetres.\n";
                case "line-of-sight" -> "--xy x,y --target x,y --radius <metres>\n"
                        + "  Reports state (visible, blocked, unknown, out-of-range) and distanceMetres. Tangents are visible.\n";
                case "viewshed" -> "<output> --xy x,y --radius <metres>\n";
                default -> "<output> --observers x1,y1,x2,y2,... --radius <metres>\n"
                        + "  Distinct positions. Supply one observer height or a comma-separated height per observer.\n";
            });
        }
        help.append("""
                Local or HTTP(S) DEM. XY in projected metres between outer centres. Positive horizontal radius, inclusive.
                  --band <index>                        Zero-based elevation band (default 0)
                  --observer-height <metres>            Nonnegative height above surface (default 1.7)
                  --earth-radius <metres>               Positive radius enables curvature (default flat)
                  --refraction-coefficient <k>          In [0,1], requires --earth-radius (default 0)
                """);
        if (!command.equals("horizon")) help.append("  --target-height <metres>              Nonnegative, default 0 (except horizon)\n");
        if (!sightReport(command)) {
            help.append("Raster values: visible observer count, -1 beyond all radii, NoData if unknown. Nearest overviews only.\n");
            help.append(EXTENT).append(writing(command));
        }
        return help.toString();
    }

    private static final String ACCUMULATION = """
              --unit cells|m2|m  Count (default), horizontal area or specific area. Include the target.
              --flow-width <m>   Positive width for --unit m only (default mean cell spacing).
            """;

    private static String solarHelp(String command) {
        var help = new StringBuilder();
        for (String name : SOLAR) {
            if (!command.isEmpty() && !name.equals(command)) continue;
            boolean position = name.equals("position");
            boolean timed = name.equals("sunshine-duration") || name.equals("irradiation");
            help.append("terrain solar ").append(name);
            if (!position) help.append(" <file-or-url> <output> --radius <metres>");
            if (position || timed) help.append(" --latitude <degrees> --longitude <degrees>");
            if (position) help.append(" --time <instant>");
            else if (timed) help.append(" --start <instant> --end <instant> --step-seconds <integer>");
            else help.append(" --sun-azimuth <degrees> --sun-elevation <degrees>");
            if (name.startsWith("irradi")) help.append(" --dni <W/m2> --dhi <W/m2>");
            help.append(" [options]\n").append(switch (name) {
                case "position" -> "  CSV trueAzimuthDegrees,gridAzimuthDegrees,elevationDegrees. Geometric centre, no refraction.\n";
                case "shadow-mask" -> "  Shadow including tangency 1, sunlight 0. Nearest overviews only.\n";
                case "sunshine-duration" -> "  Hours of geometric visibility above the terrain and horizontal.\n";
                case "irradiance" -> "  Direct, diffuse and total incident power in W/m2 of sloping surface.\n";
                case "irradiation" -> "  Direct, diffuse and total energy in Wh/m2 of sloping surface. Constant daylight inputs.\n";
                default -> throw new IllegalArgumentException("Unknown solar command");
            });
        }
        boolean all = command.isEmpty();
        if (all || command.equals("position") || command.equals("sunshine-duration") || command.equals("irradiation")) {
            help.append("""
                    One WGS 84 location. Latitude north (-90,90), longitude east [-180,180].
                      --grid-convergence <degrees>  Clockwise from true north to grid north [-180,180] (default 0)
                    Instants in 1900–2099 UTC, whole seconds with Z or offset, e.g. 2026-06-21T14:00:00+02:00.
                    """);
        }
        if (all || command.equals("sunshine-duration") || command.equals("irradiation")) {
            help.append("Midpoints from start to exclusive later end (up to 2100-01-01T00:00:00Z). Positive step, shorter last section.\n");
        }
        if (all || command.equals("shadow-mask") || command.equals("irradiance")) {
            help.append("Sun azimuth clockwise from grid north in [0,360), elevation in [0,90] degrees.\n");
        }
        if (all || command.startsWith("irradi")) {
            help.append("""
                    Nonnegative direct normal and diffuse horizontal irradiance under open sky. Zero power at night.
                      --method zevenbergen-thorne|horn  Central (default) or weighted differences
                      --sky-model uniform|overcast      Diffuse luminance (default uniform)
                      --directions <integer>            Diffuse bearings from north, 3 to 65535 (default 32)
                    Nondefault sky settings require positive --dhi.
                    """);
        }
        if (!command.equals("position")) {
            help.append("""
                    Local or HTTP(S) DEM. Positive horizontal radius in metres. Missing required support gives NoData.
                      --band <index>  Zero-based elevation band (default 0)
                    """).append(EXTENT).append(writing(command));
        }
        return help.toString();
    }

    private static String hydrologyHelp(String command) {
        var help = new StringBuilder();
        for (String name : HYDROLOGY) {
            if (!command.isEmpty() && !command.equals(name)) continue;
            help.append("terrain hydrology ").append(name)
                    .append(switch (name) {
                        case "twi" -> " <sca> <slope>";
                        case "hand" -> " <dem> <directions> <streams>";
                        default -> " <file-or-url>";
                    })
                    .append(" <output> [options]\n");
            help.append(switch (name) {
                case "depression-depth" -> "  Rise to the lowest spill in metres. Zero outside depressions.\n";
                case "fill-depressions" -> "  --max-depth <m>    Skip entire basins exceeding this rise (>= 0, default unlimited).\n";
                case "breach-depressions" -> """
                          --max-depth <m>    Maximum cut per cell (>= 0, default unlimited)
                          --max-length <m>   Maximum total path length (> 0, default unlimited)
                        Skip the whole path if either limit is exceeded. No automatic filling.
                        """;
                case "flow-direction" -> """
                          --flats route|stop   Route over equal heights by fewest steps (default) or stop.
                        D8 steepest descent on the supplied DEM. No automatic filling or breaching.
                        Tie order NE,E,SE,S,SW,W,NW,N with codes 1,2,4,8,16,32,64,128. End 0.
                        """;
                case "watershed" -> """
                          --xy x,y             One outlet in source coordinates (m), or
                          --outlets x,y,x,y,...  Two or more outlets in list order
                          --snap-distance <m>  Nearest stream centre within this radius (default 0, keep containing cell)
                          --min-area <m2>      Positive inclusive threshold required only with a positive radius
                        Complete D8 grid. First outlet reached, ID from 0, background -1.
                        Ties prefer larger area, then smaller row and column.
                        """;
                case "streams" -> """
                          --min-area <m2>    Required positive minimum horizontal area, inclusive.
                        Input band unit m2. Stream 1, background 0. Reads the output window only.
                        """;
                case "twi" -> """
                          --sca-band <index>    Specific contributing area in m (default 0)
                          --slope-band <index>  Slope in degree or percent (default 0)
                        Matching grids. Natural log of specific area in metres divided by gradient.
                        Flat cells give NoData. Reads the output window only.
                        """;
                case "hand" -> """
                          --dem-band <index>        Elevation in m (default 0)
                          --direction-band <index>  Complete D8 directions (default 0)
                          --stream-band <index>     Stream 1, background 0 (default 0)
                        Matching grids and valid cells. Signed metres above the first stream along D8.
                        No stream reached gives NoData. Negative differences are retained.
                        """;
                case "mfd-accumulation" -> ACCUMULATION + """
                          --exponent <p>     Positive finite slope exponent (default 1.1)
                          --flats stop|route Stop without a lower neighbour (default) or follow D8 on flats.
                        DEM input. Split among lower neighbours by slope^p. Cells may be fractional.
                        Explicit --nodata-edge requires --flats route. No automatic filling.
                        """;
                case "flow-accumulation" -> ACCUMULATION + """
                        Input is a complete, unscaled D8 grid (unit 1 or absent). Ends use 0.
                        Codes 1,2,4,8,16,32,64,128 run clockwise from NE. Reserve all nine codes.
                        """;
                default -> throw new IllegalArgumentException("Unknown hydrology command");
            });
        }
        if (command.isEmpty() || OPTIONAL.getOrDefault(command, Set.of()).contains("--nodata-edge")) {
            help.append("  --nodata-edge barrier|outlet   DEM only. Gaps block flow (default) or open adjacent cells.\n");
        }
        if (rasterInputs(command) == 1) {
            help.append("  --band <index>   Zero-based band for single inputs (default 0)\n");
        }
        if (!command.equals("twi") && !command.equals("streams")) {
            help.append("Global commands require the full grid in memory. Only output copies use worker threads.\n");
        }
        return help.append(EXTENT).append(writing(command)).toString();
    }

    private static String help(String group, String command) {
        return switch (group) {
            case "solar" -> solarHelp(command);
            case "hydrology" -> hydrologyHelp(command);
            case "visibility" -> visibilityHelp(command);
            case "measurement" -> measurementHelp(command);
            case "change" -> (command.equals("cut-fill") ? "" : DIFFERENCE)
                    + (command.equals("difference") ? "" : CUT_FILL) + PAIR + EXTENT
                    + (command.equals("cut-fill") ? "" : writing(command));
            default -> localHelp(group, command);
        };
    }

    private static String help() {
        var text = new StringBuilder();
        for (var group : List.of("morphometry", "relief", "change", "measurement", "visibility", "hydrology", "solar")) {
            text.append(help(group, "")).append('\n');
        }
        return text.toString();
    }

    private static String measurementHelp(String command) {
        String text = "";
        if (command.isEmpty() || command.equals("profile")) text += """
                terrain measurement profile <file-or-url> --line x,y,x,y[,...] --spacing <metres>
                  --interpolation bilinear|nearest    Default bilinear between centres, nearest uses containing cell
                Positive horizontal spacing plus all vertices. CSV distanceMetres,x,y,elevationMetres (NaN for gaps).
                """;
        if (command.isEmpty() || command.equals("surface-area")) text += """
                terrain measurement surface-area <file-or-url>
                Reports valid and missing horizontal area and sloping surface area in m².
                """;
        if (command.isEmpty() || command.equals("volume")) text += """
                terrain measurement volume <file-or-url> (--reference-height <metres> | --plane x,y,z,eastSlope,northSlope)
                  --vertical-epsg <code>              Confirm upward metre CRS, required if missing
                Anchor in metres, slopes in m/m. Reports horizontal coverage in m² and volume above the plane in m³.
                """;
        if (command.isEmpty() || command.equals("contours")) text += """
                terrain measurement contours <file-or-url> --interval <metres> [--base <metres>]
                Positive interval, base defaults to 0. CSV lineId,elevationMetres,vertexIndex,x,y (zero-based).
                """;
        if (!command.equals("profile")) text += """
                For surface-area, volume and contours choose at most one extent (default whole raster).
                  --bounds <west>,<south>,<east>,<north> Source coordinates with positive cell overlap
                  --window <col>,<row>,<width>,<height>  Zero-based pixels inside the raster
                Measures between centres (at least 2 by 2). A missing corner excludes the rectangle.
                """;
        return text + """
                Local or HTTP(S) GeoTIFF on a projected metre grid. Missing elevation units imply metres.
                  --band <index>                      Zero-based elevation band (default 0)
                """;
    }

    private TerrainCli() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        String group = args.length == 0 ? "" : args[0];
        var commands = switch (group) {
            case "morphometry" -> MORPHOMETRY;
            case "relief" -> RELIEF;
            case "change" -> List.of("difference", "cut-fill");
            case "visibility" -> VISIBILITY;
            case "hydrology" -> HYDROLOGY;
            case "solar" -> SOLAR;
            case "measurement" -> List.of("profile", "surface-area", "volume", "contours");
            default -> List.<String>of();
        };
        boolean knownGroup = !commands.isEmpty();
        boolean knownCommand = knownGroup && args.length >= 2 && commands.contains(args[1]);
        if (args.length == 1 && group.equals("--help")) {
            out.print(help());
            return 0;
        }
        if ((args.length == 2 && knownGroup || args.length == 3 && knownCommand)
                && args[args.length - 1].equals("--help")) {
            out.print(help(group, knownCommand ? args[1] : ""));
            return 0;
        }
        if (!knownCommand || missingPaths(args)) {
            err.print("Usage: " + (knownGroup ? help(group, knownCommand ? args[1] : "") : help()));
            return 1;
        }
        try {
            execute(args, out, err);
            return 0;
        } catch (NoSuchFileException e) {
            err.println("terrain: file or directory not found: " + e.getFile());
        } catch (AccessDeniedException e) {
            err.println("terrain: access denied: " + e.getFile());
        } catch (FileAlreadyExistsException e) {
            err.println("terrain: output already exists: " + e.getFile());
        } catch (IOException | IllegalArgumentException e) {
            err.println("terrain: " + group + " " + args[1] + ": " + e.getMessage());
        }
        return 1;
    }

    private static int rasterInputs(String command) {
        return switch (command) {
            case "position" -> 0;
            case "hand" -> 3;
            case "difference", "cut-fill", "twi" -> 2;
            default -> 1;
        };
    }

    private static int firstOption(String[] args) {
        return 2 + rasterInputs(args[1]) + (report(args[0], args[1]) ? 0 : 1);
    }

    private static boolean report(String group, String command) {
        return command.equals("position") || group.equals("measurement") || sightReport(command) || command.equals("cut-fill");
    }

    private static boolean missingPaths(String[] args) {
        int end = firstOption(args);
        if (args.length < end) return true;
        for (int i = 2; i < end; i++) if (args[i].startsWith("-")) return true;
        return false;
    }

    private static List<String> requiredOptions(String command) {
        return switch (command) {
            case "geomorphons", "slrm", "svf", "asvf", "positive-openness", "negative-openness",
                    "ambient-occlusion", "sky-illumination" -> List.of("--radius");
            case "position" -> List.of("--time", "--latitude", "--longitude");
            case "shadow-mask" -> List.of("--radius", "--sun-azimuth", "--sun-elevation");
            case "sunshine-duration" -> List.of("--radius", "--latitude", "--longitude", "--start", "--end",
                    "--step-seconds");
            case "irradiance" -> List.of("--radius", "--sun-azimuth", "--sun-elevation", "--dni", "--dhi");
            case "irradiation" -> List.of("--radius", "--latitude", "--longitude", "--start", "--end",
                    "--step-seconds", "--dni", "--dhi");
            case "streams" -> List.of("--min-area");
            case "horizon" -> List.of("--radius", "--xy", "--azimuths");
            case "line-of-sight" -> List.of("--radius", "--xy", "--target");
            case "viewshed" -> List.of("--radius", "--xy");
            case "cumulative-viewshed" -> List.of("--radius", "--observers");
            case "profile" -> List.of("--line", "--spacing");
            case "contours" -> List.of("--interval");
            default -> List.of();
        };
    }

    static Set<String> allowedOptions(String group, String command) {
        var allowed = new HashSet<>(OPTIONAL.getOrDefault(command, Set.of()));
        allowed.addAll(requiredOptions(command));
        int inputs = rasterInputs(command);
        if (inputs == 1) allowed.add("--band");
        if (inputs > 0 && !command.equals("profile") && !sightReport(command)) {
            allowed.add("--window");
            allowed.add("--bounds");
        }
        if (group.equals("visibility")) allowed.addAll(SIGHT);
        if (!report(group, command)) allowed.addAll(OUTPUT);
        if (RGBA.contains(command)) allowed.remove("--nodata");
        return allowed;
    }

    private static Map<String, String> parse(String[] args) {
        var allowed = allowedOptions(args[0], args[1]);
        var options = new HashMap<String, String>();
        for (int i = firstOption(args); i < args.length; i++) {
            String option = args[i];
            if (!allowed.contains(option)) throw new IllegalArgumentException("Invalid option for " + args[1] + ": " + option);
            if (options.containsKey(option)) throw new IllegalArgumentException("Duplicate option " + option);
            if (FLAGS.contains(option)) {
                options.put(option, "true");
            } else {
                if (++i >= args.length || args[i].startsWith("--")) {
                    throw new IllegalArgumentException("Missing value for " + option);
                }
                options.put(option, args[i]);
            }
        }
        for (String key : requiredOptions(args[1])) {
            if (!options.containsKey(key)) throw new IllegalArgumentException("Missing " + key);
        }
        if (args[1].equals("volume") && options.containsKey("--reference-height") == options.containsKey("--plane")) {
            throw new IllegalArgumentException("Choose exactly one of --reference-height and --plane");
        }
        if (args[1].equals("watershed") && options.containsKey("--xy") == options.containsKey("--outlets")) {
            throw new IllegalArgumentException("Choose --xy or --outlets");
        }
        return options;
    }

    private static void execute(String[] args, PrintStream out, PrintStream err) throws IOException {
        var options = parse(args);
        int band = count(options, "--band", 0);
        RasterGrid.Window window = null;
        RasterGrid.Bounds bounds = null;
        if (options.containsKey("--window") && options.containsKey("--bounds")) {
            throw new IllegalArgumentException("Choose --bounds or --window");
        }
        if (options.containsKey("--window")) {
            var p = options.get("--window").split(",", -1);
            if (p.length != 4) throw new IllegalArgumentException("--window requires column,row,width,height");
            window = new RasterGrid.Window(integer(p[0], "--window"), integer(p[1], "--window"),
                    integer(p[2], "--window"), integer(p[3], "--window"));
        }
        if (options.containsKey("--bounds")) {
            var p = numbers(options.get("--bounds"), "--bounds");
            if (p.size() != 4) throw new IllegalArgumentException("--bounds requires west,south,east,north");
            bounds = new RasterGrid.Bounds(p.get(0), p.get(1), p.get(2), p.get(3));
        }
        switch (args[0]) {
            case "solar" -> solar(args, band, options, window, bounds, out, err);
            case "hydrology" -> hydrology(args, band, options, window, bounds, err);
            case "visibility" -> visibility(args, band, options, window, bounds, out, err);
            case "measurement" -> measurement(args, band, options, window, bounds, out, err);
            case "change" -> change(args, options, window, bounds, out, err);
            default -> local(args, band, options, window, bounds, err);
        }
    }

    private static void local(String[] args, int band, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream err) throws IOException {
        String command = args[1];
        var edges = options.containsKey("--compute-edges") ? Edges.EXTRAPOLATE : SlopeOptions.DEFAULT.edges();
        var target = output(Path.of(args[3]), options);
        try (var source = open(args[2])) {
            window = extent(source, window, bounds);
            var dem = new ElevationBand(source, band);
            if (source.metadata().bands().get(band).unit().isEmpty()) {
                err.println("terrain: no elevation unit for band " + band + ", assuming metres");
            }
            switch (command) {
                case "slope", "aspect", "normals" -> {
                    var d = SlopeOptions.DEFAULT;
                    var method = choice(options, "--method", d.method());
                    double factor = number(options, "--z-factor", d.zFactor());
                    if (command.equals("aspect")) Morphometry.writeAspect(target, dem, window, method, edges);
                    else if (command.equals("normals")) Morphometry.writeNormals(target, dem, window, method, factor, edges);
                    else Morphometry.writeSlope(target, dem, window,
                            new SlopeOptions(method, choice(options, "--unit", d.unit()), factor, edges));
                }
                case "profile-curvature" -> Morphometry.writeProfileCurvature(target, dem, window);
                case "plan-curvature" -> Morphometry.writePlanCurvature(target, dem, window);
                case "tri" -> Morphometry.writeTri(target, dem, window, choice(options, "--method", TriMethod.DEFAULT));
                case "roughness" -> Morphometry.writeRoughness(target, dem, window);
                case "slrm" -> Relief.writeSlrm(target, dem, window, number(options, "--radius"),
                        choice(options, "--shape", Relief.SLRM_SHAPE));
                case "sky-illumination" -> {
                    double radius = number(options, "--radius");
                    var d = SkyIlluminationOptions.DEFAULT;
                    var light = new SkyIlluminationOptions(choice(options, "--sky-model", d.skyModel()),
                            count(options, "--directions", d.directions()), choice(options, "--method", d.method()),
                            number(options, "--z-factor", d.zFactor()));
                    if (options.containsKey("--compute-shadow")) {
                        var sun = new Shadow(radius);
                        var shadow = new Shadow(number(options, "--sun-azimuth", sun.sunAzimuth()),
                                number(options, "--sun-elevation", sun.sunElevation()),
                                number(options, "--shadow-distance", radius), number(options, "--shadow-weight", sun.weight()));
                        Relief.writeSkyIllumination(target, dem, window, radius, light, shadow);
                    } else {
                        for (String key : List.of("--sun-azimuth", "--sun-elevation", "--shadow-distance", "--shadow-weight")) {
                            if (options.containsKey(key)) throw new IllegalArgumentException(key + " requires --compute-shadow");
                        }
                        Relief.writeSkyIllumination(target, dem, window, radius, light);
                    }
                }
                case "local-dominance" -> Relief.writeLocalDominance(target, dem, window, dominance(options));
                case "enhanced-prismatic-openness" -> {
                    var d = EnhancedPrismaticOpennessOptions.DEFAULT;
                    var lights = options.containsKey("--azimuths") ? numbers(options.get("--azimuths"), "--azimuths") : d.azimuths();
                    Relief.writeEnhancedPrismaticOpenness(target, dem, window, new EnhancedPrismaticOpennessOptions(
                            number(options, "--radius", d.radiusMetres()), sky(options, d.sky()), lights,
                            number(options, "--sun-elevation", d.sunElevation()), choice(options, "--method", d.method()),
                            count(options, "--openness-opacity", d.opennessOpacity())));
                }
                case "msrm" -> {
                    var d = MsrmOptions.DEFAULT;
                    Relief.writeMsrm(target, dem, window, new MsrmOptions(number(options, "--feature-min", d.featureMinMetres()),
                            number(options, "--feature-max", d.featureMaxMetres()),
                            count(options, "--scaling-factor", d.scalingFactor())));
                }
                case "mstp", "e4mstp" -> {
                    var d = MstpOptions.DEFAULT;
                    var scales = new MstpOptions(radii(options, "--local-scale", d.localScale()),
                            radii(options, "--meso-scale", d.mesoScale()), radii(options, "--broad-scale", d.broadScale()));
                    if (command.equals("e4mstp")) {
                        var recipe = E4MstpOptions.DEFAULT;
                        Relief.writeE4Mstp(target, dem, window, new E4MstpOptions(scales, dominance(options),
                                number(options, "--radius", recipe.radiusMetres()),
                                number(options, "--flat-radius", recipe.flatRadiusMetres()),
                                count(options, "--directions", recipe.directions()),
                                number(options, "--lightness", recipe.lightness()),
                                count(options, "--mstp-opacity", recipe.mstpOpacity())));
                    } else if (options.containsKey("--color")) {
                        Relief.writeMstpColor(target, dem, window, scales, number(options, "--lightness", Relief.MSTP_LIGHTNESS));
                    } else {
                        if (options.containsKey("--lightness")) throw new IllegalArgumentException("--lightness requires --color");
                        Relief.writeMstp(target, dem, window, scales);
                    }
                }
                case "ambient-occlusion" -> Relief.writeAmbientOcclusion(target, dem, window,
                        number(options, "--radius"), ambientOptions(options));
                case "svf", "asvf", "positive-openness", "negative-openness" -> {
                    double radius = number(options, "--radius");
                    var search = sky(options, SkyViewOptions.DEFAULT);
                    switch (command) {
                        case "svf" -> Relief.writeSvf(target, dem, window, radius, search);
                        case "asvf" -> Relief.writeAsvf(target, dem, window, radius, search,
                                number(options, "--azimuth", Relief.ASVF_AZIMUTH),
                                count(options, "--anisotropy-level", Relief.ANISOTROPY_LEVEL));
                        case "positive-openness" -> Relief.writePositiveOpenness(target, dem, window, radius, search);
                        case "negative-openness" -> Relief.writeNegativeOpenness(target, dem, window, radius, search);
                    }
                }
                case "vat" -> {
                    var preset = choice(options, "--preset", VatPreset.COMBINED);
                    if (options.containsKey("--general-opacity")) {
                        if (preset != VatPreset.COMBINED) {
                            throw new IllegalArgumentException("--general-opacity requires the combined preset");
                        }
                        Relief.writeVat(target, dem, window, integer(options.get("--general-opacity"), "--general-opacity"));
                    } else Relief.writeVat(target, dem, window, preset);
                }
                case "simple-red-relief" -> Relief.writeSimpleRedRelief(target, dem, window,
                        number(options, "--radius", Relief.RED_RELIEF_RADIUS));
                case "hillshade", "multi-hillshade", "mean-hillshade", "pca-multi-hillshade" -> {
                    var d = HillshadeOptions.DEFAULT;
                    var light = new HillshadeOptions(number(options, "--sun-elevation", d.sunElevation()),
                            choice(options, "--method", d.method()), number(options, "--z-factor", d.zFactor()), edges);
                    if (command.equals("hillshade")) {
                        Relief.writeHillshade(target, dem, window, number(options, "--sun-azimuth", Relief.SUN_AZIMUTH), light);
                    } else {
                        var angles = azimuths(options);
                        if (command.equals("multi-hillshade")) Relief.writeMultiHillshade(target, dem, window, angles, light);
                        else if (command.equals("pca-multi-hillshade")) {
                            if (options.containsKey("--color")) {
                                if (options.containsKey("--components")) {
                                    throw new IllegalArgumentException("--components requires numeric output");
                                }
                                Relief.writePcaMultiHillshadeColor(target, dem, window, angles, light,
                                        number(options, "--clip-sigma", Relief.PCA_CLIP_SIGMA));
                            } else {
                                if (options.containsKey("--clip-sigma")) {
                                    throw new IllegalArgumentException("--clip-sigma requires --color");
                                }
                                Relief.writePcaMultiHillshade(target, dem, window, angles, light,
                                        count(options, "--components", Relief.PCA_COMPONENTS));
                            }
                        } else if (options.containsKey("--weights")) Relief.writeMeanHillshade(target, dem, window, angles,
                                numbers(options.get("--weights"), "--weights"), light);
                        else Relief.writeMeanHillshade(target, dem, window, angles, light);
                    }
                }
                case "geomorphons" -> {
                    double radius = number(options, "--radius");
                    var d = new GeomorphonOptions(radius);
                    Morphometry.writeGeomorphons(target, dem, window, new GeomorphonOptions(radius,
                            number(options, "--inner-radius", d.innerRadiusMetres()),
                            number(options, "--flat-angle", d.flatAngleDegrees())));
                }
                case "tpi" -> {
                    var shape = choice(options, "--shape", Shape.DEFAULT);
                    if (options.containsKey("--scales")) {
                        if (options.containsKey("--radius")) throw new IllegalArgumentException("Choose --radius or --scales");
                        Morphometry.writeTpi(target, dem, window, numbers(options.get("--scales"), "--scales"), shape);
                    } else if (options.containsKey("--radius")) {
                        Morphometry.writeTpi(target, dem, window, number(options, "--radius"), shape);
                    } else {
                        if (options.containsKey("--shape")) throw new IllegalArgumentException("--shape requires --radius or --scales");
                        Morphometry.writeTpi(target, dem, window);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown terrain command " + command);
            }
        }
    }

    private static LocalDominanceOptions dominance(Map<String, String> options) {
        var d = LocalDominanceOptions.DEFAULT;
        return new LocalDominanceOptions(number(options, "--observer-height", d.observerHeightMetres()),
                radii(options, "--radii", d.radii()), count(options, "--angular-resolution", d.angularResolution()));
    }

    private static SkyViewOptions sky(Map<String, String> options, SkyViewOptions d) {
        return new SkyViewOptions(count(options, "--directions", d.directions()),
                count(options, "--noise", d.noise()), number(options, "--z-factor", d.zFactor()));
    }

    private static List<Double> azimuths(Map<String, String> options) {
        if (options.containsKey("--directions")) {
            if (options.containsKey("--azimuths")) throw new IllegalArgumentException("Choose --directions or --azimuths");
            return Relief.evenAzimuths(integer(options.get("--directions"), "--directions"));
        }
        return options.containsKey("--azimuths") ? numbers(options.get("--azimuths"), "--azimuths") : Relief.AZIMUTHS;
    }

    private static RasterGrid.Window extent(RasterReader source, RasterGrid.Window window, RasterGrid.Bounds bounds) {
        if (window != null) return window;
        var m = source.metadata();
        if (bounds != null) return RasterGrid.from(m).snapAndClip(bounds);
        return new RasterGrid.Window(0, 0, m.width(), m.height());
    }

    private static OptionalDouble limit(Map<String, String> options, String name) {
        return options.containsKey(name) ? OptionalDouble.of(decimal(options.get(name), name)) : OptionalDouble.empty();
    }

    private static Instant instant(Map<String, String> options, String name) {
        String text = options.get(name);
        try {
            return OffsetDateTime.parse(text, TIME).toInstant();
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Expected whole seconds with Z or UTC offset for " + name + ", found " + text);
        }
    }

    private static Solar.Site site(Map<String, String> options, PrintStream err) {
        var site = new Solar.Site(number(options, "--latitude"),
                number(options, "--longitude"), number(options, "--grid-convergence", 0));
        if (!options.containsKey("--grid-convergence")) err.println("terrain: assuming grid north equals true north");
        return site;
    }

    private static Solar.Radiation radiation(Map<String, String> options) {
        return new Solar.Radiation(number(options, "--dni"), number(options, "--dhi"),
                choice(options, "--sky-model", Solar.Radiation.DEFAULT_SKY),
                count(options, "--directions", Solar.Radiation.DEFAULT_DIRECTIONS),
                choice(options, "--method", SlopeOptions.DEFAULT.method()));
    }

    private static void solar(String[] args, int band, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream out, PrintStream err) throws IOException {
        String command = args[1];
        if (command.equals("position")) {
            var sun = Solar.position(site(options, err), instant(options, "--time"));
            out.println("trueAzimuthDegrees,gridAzimuthDegrees,elevationDegrees");
            out.println(sun.trueAzimuthDegrees()+","+sun.gridAzimuthDegrees()+","+sun.elevationDegrees());
            return;
        }
        double radius = number(options, "--radius");
        var target = output(Path.of(args[3]), options);
        try (var source = open(args[2])) {
            var input = new ElevationBand(source, band);
            var terrain = Solar.on(input, radius);
            assumptions("DEM", input, null, err);
            window = extent(source, window, bounds);
            if (command.equals("shadow-mask") || command.equals("irradiance")) {
                double azimuth = number(options, "--sun-azimuth");
                double elevation = number(options, "--sun-elevation");
                if (command.equals("shadow-mask")) terrain.writeShadowMask(target,window,azimuth,elevation);
                else terrain.writeIrradiance(target,window,azimuth,elevation,radiation(options));
            } else {
                var site = site(options, err);
                var interval = new Solar.Interval(instant(options,"--start"),instant(options,"--end"),
                        integer(options.get("--step-seconds"), "--step-seconds"));
                if (command.equals("sunshine-duration")) terrain.writeSunshineDuration(target,window,site,interval);
                else terrain.writeIrradiation(target,window,site,interval,radiation(options));
            }
        }
    }

    private static void hydrology(String[] args, int band, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream err) throws IOException {
        var target = output(Path.of(args[2 + rasterInputs(args[1])]), options);
        Hydrology.Result result;
        try (var source = open(args[2])) {
            window = extent(source, window, bounds);
            if (window.right() > source.metadata().width() || window.bottom() > source.metadata().height()) {
                throw new IllegalArgumentException("Window exceeds source grid");
            }
            if (args[1].equals("twi")) {
                try (var slope = open(args[3])) {
                    Hydrology.writeTwi(target, source, count(options, "--sca-band", 0),
                            slope, count(options, "--slope-band", 0), window);
                }
                return;
            }
            if (args[1].equals("streams")) {
                Hydrology.writeStreams(target, source, band, window, number(options, "--min-area"));
                return;
            }
            Unit unit = choice(options, "--unit", Unit.DEFAULT);
            var width = limit(options, "--flow-width");
            if (width.isPresent() && unit != Unit.M) throw new IllegalArgumentException("--flow-width requires --unit m");
            if (args[1].equals("watershed")) {
                result = watershed(source, band, options, err);
            } else if (args[1].equals("flow-accumulation")) {
                result = width.isPresent() ? Hydrology.specificContributingArea(source, band, width.getAsDouble())
                        : Hydrology.flowAccumulation(source, band, unit);
            } else {
                var input = args[1].equals("hand") ? selection("dem", source, options) : new ElevationBand(source, band);
                var dem = options.containsKey("--nodata-edge")
                        ? Hydrology.on(input, choice(NoDataEdge.values(), "--nodata-edge", options.get("--nodata-edge")))
                        : Hydrology.on(input);
                assumptions("DEM", input, null, err);
                var depth = limit(options, "--max-depth");
                result = switch (args[1]) {
                    case "hand" -> {
                        try (var directions = open(args[3]); var streams = open(args[4])) {
                            yield dem.hand(directions, count(options, "--direction-band", 0),
                                    streams, count(options, "--stream-band", 0));
                        }
                    }
                    case "mfd-accumulation" -> {
                        var defaults = MfdOptions.DEFAULT;
                        var flats = choice(options, "--flats", defaults.flats());
                        if (options.containsKey("--nodata-edge") && flats != Flats.ROUTE) {
                            throw new IllegalArgumentException("--nodata-edge requires --flats route");
                        }
                        var mfd = new MfdOptions(number(options, "--exponent", defaults.exponent()), flats);
                        yield width.isPresent() ? dem.mfdSpecificContributingArea(width.getAsDouble(), mfd)
                                : dem.mfdAccumulation(unit, mfd);
                    }
                    case "depression-depth" -> dem.depressionDepth();
                    case "fill-depressions" -> depth.isPresent() ? dem.fillDepressions(depth.getAsDouble()) : dem.fillDepressions();
                    case "breach-depressions" -> dem.breachDepressions(new BreachLimits(depth, limit(options, "--max-length")));
                    case "flow-direction" -> options.containsKey("--flats")
                            ? dem.flowDirection(choice(Flats.values(), "--flats", options.get("--flats"))) : dem.flowDirection();
                    default -> throw new IllegalArgumentException("Unknown hydrology command");
                };
            }
        }
        if (args[1].equals("flow-direction") && (target.parts().isPresent()
                || window.width() != result.grid().width() || window.height() != result.grid().height())) {
            err.println("terrain: cropped D8 directions can omit inflows or destinations. Use the full grid for accumulation, watershed and HAND.");
        }
        result.write(target, window);
    }

    private static List<Point> points(Map<String, String> options, String key) {
        var xy = numbers(options.get(key), key);
        if (xy.size() % 2 != 0) throw new IllegalArgumentException(key + " requires x,y pairs");
        var points = new ArrayList<Point>();
        for (int i = 0; i < xy.size(); i += 2) points.add(new Point(xy.get(i), xy.get(i + 1)));
        return points;
    }

    private static Point point(Map<String, String> options, String key) {
        var points = points(options, key);
        if (points.size() != 1) throw new IllegalArgumentException(key + " requires one x,y pair");
        return points.getFirst();
    }

    private static Hydrology.Result watershed(RasterReader source, int band, Map<String, String> options,
            PrintStream err) throws IOException {
        boolean single = options.containsKey("--xy");
        var points = single ? List.of(point(options, "--xy")) : points(options, "--outlets");
        if (!single && points.size() < 2) throw new IllegalArgumentException("--outlets requires at least two points");
        double radius = number(options, "--snap-distance", 0);
        if (radius == 0) {
            if (options.containsKey("--min-area")) throw new IllegalArgumentException("--min-area requires positive --snap-distance");
            return Hydrology.watershed(source, band, points).basins();
        }
        if (radius < 0) throw new IllegalArgumentException("--snap-distance must be nonnegative");
        if (!options.containsKey("--min-area")) throw new IllegalArgumentException("Missing --min-area");
        var snap = new Snap(radius, number(options, "--min-area"));
        var result = Hydrology.watershed(source, band, points, snap);
        var grid = result.basins().grid();
        int id = 0;
        for (var o : result.outlets()) {
            err.println("terrain: outlet " + id++ + " at column " + o.column() + ", row " + o.row()
                    + ", centre " + grid.centerX(o.column()) + "," + grid.centerY(o.row())
                    + ", distance " + o.distanceMetres() + " m");
        }
        return result.basins();
    }

    private static List<Observer> observers(Map<String, String> options, boolean cumulative) {
        var points = cumulative ? points(options, "--observers") : List.of(point(options, "--xy"));
        var heights = options.containsKey("--observer-height")
                ? numbers(options.get("--observer-height"), "--observer-height") : List.<Double>of();
        if (heights.size() > 1 && heights.size() != points.size()) {
            throw new IllegalArgumentException("Expected one --observer-height or one value per observer");
        }
        var result = new ArrayList<Observer>();
        for (int i = 0; i < points.size(); i++) {
            var point = points.get(i);
            result.add(heights.isEmpty() ? new Observer(point)
                    : new Observer(point, heights.get(heights.size() == 1 ? 0 : i)));
        }
        return result;
    }

    private static void visibility(String[] args, int band, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream out, PrintStream err) throws IOException {
        boolean cumulative = args[1].equals("cumulative-viewshed");
        var observers = observers(options, cumulative);
        var observer = observers.getFirst();
        double radius = number(options, "--radius");
        Double height = options.containsKey("--target-height") ? number(options, "--target-height") : null;
        Runnable print;
        try (var source = open(args[2])) {
            var dem = new ElevationBand(source, band);
            var view = Visibility.on(dem, radius);
            if (options.containsKey("--earth-radius")) {
                double earth = number(options, "--earth-radius");
                view = options.containsKey("--refraction-coefficient")
                        ? view.withCurvature(earth, number(options, "--refraction-coefficient"))
                        : view.withCurvature(earth);
            } else if (options.containsKey("--refraction-coefficient")) {
                throw new IllegalArgumentException("--refraction-coefficient requires --earth-radius");
            }
            assumptions("DEM", dem, null, err);
            switch (args[1]) {
                case "horizon" -> {
                    var skyline = view.horizon(observer, numbers(options.get("--azimuths"), "--azimuths"));
                    print = () -> {
                        out.println("azimuthDegrees,elevationDegrees,distanceMetres");
                        for (var p : skyline) out.println(p.azimuthDegrees() + "," + p.elevationDegrees() + "," + p.distanceMetres());
                    };
                }
                case "line-of-sight" -> {
                    var point = point(options, "--target");
                    var sight = height == null ? view.lineOfSight(observer, point) : view.lineOfSight(observer, point, height);
                    print = () -> {
                        out.println("state=" + sight.state().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
                        out.println("distanceMetres=" + sight.distanceMetres());
                    };
                }
                default -> {
                    window = extent(source, window, bounds);
                    var destination = output(Path.of(args[3]), options);
                    if (cumulative) {
                        if (height == null) view.writeCumulativeViewshed(destination, observers, window);
                        else view.writeCumulativeViewshed(destination, observers, window, height);
                    } else {
                        if (height == null) view.writeViewshed(destination, observer, window);
                        else view.writeViewshed(destination, observer, window, height);
                    }
                    return;
                }
            }
        }
        print.run();
    }

    private static void measurement(String[] args, int band, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream out, PrintStream err) throws IOException {
        Runnable print;
        try (var source = open(args[2])) {
            var dem = new ElevationBand(source, band);
            Integer code = verticalEpsg(options);
            window = extent(source, window, bounds);
            switch (args[1]) {
                case "profile" -> {
                    var line = points(options, "--line");
                    if (line.size() < 2) throw new IllegalArgumentException("--line requires at least two points");
                    double spacing = number(options, "--spacing");
                    var stations = options.containsKey("--interpolation")
                            ? Measurement.profile(dem, line, spacing, choice(Interpolation.values(), "--interpolation", options.get("--interpolation")))
                            : Measurement.profile(dem, line, spacing);
                    print = () -> {
                        out.println("distanceMetres,x,y,elevationMetres");
                        for (var s : stations) out.println(s.distanceMetres() + "," + s.x() + "," + s.y() + "," + s.elevationMetres());
                    };
                }
                case "surface-area" -> {
                    var area = Measurement.surfaceArea(dem, window);
                    print = () -> {
                        out.println("validAreaM2=" + area.validAreaM2());
                        out.println("missingAreaM2=" + area.missingAreaM2());
                        out.println("surfaceAreaM2=" + area.surfaceAreaM2());
                    };
                }
                case "volume" -> {
                    Plane plane;
                    if (options.containsKey("--plane")) {
                        var p = numbers(options.get("--plane"), "--plane");
                        if (p.size() != 5) throw new IllegalArgumentException("--plane requires x,y,z,eastSlope,northSlope");
                        plane = new Plane(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4));
                    } else {
                        plane = Plane.horizontal(number(options, "--reference-height"));
                    }
                    var volume = code == null ? Measurement.volume(dem, window, plane) : Measurement.volume(dem, window, plane, code);
                    print = () -> {
                        out.println("verticalEpsg=" + volume.verticalEpsg());
                        out.println("validAreaM2=" + volume.validAreaM2());
                        out.println("missingAreaM2=" + volume.missingAreaM2());
                        out.println("aboveM3=" + volume.aboveM3());
                    };
                }
                case "contours" -> {
                    double interval = number(options, "--interval");
                    var lines = options.containsKey("--base")
                            ? Measurement.contours(dem, window, interval, number(options, "--base"))
                            : Measurement.contours(dem, window, interval);
                    print = () -> {
                        out.println("lineId,elevationMetres,vertexIndex,x,y");
                        for (int i = 0; i < lines.size(); i++) {
                            var line = lines.get(i);
                            int j = 0;
                            for (var p : line.points()) out.println(i + "," + line.elevationMetres() + "," + j++ + "," + p.x() + "," + p.y());
                        }
                    };
                }
                default -> throw new AssertionError(args[1]);
            }
            assumptions("DEM", dem, code, err);
        }
        print.run();
    }

    private static int integer(String value, String option) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected an integer for " + option + ", found " + value);
        }
    }

    private static double decimal(String value, String option) {
        try {
            double number = Double.parseDouble(value);
            if (Double.isFinite(number)) return number;
        } catch (NumberFormatException ignored) {
            // Report malformed and nonfinite numbers alike.
        }
        throw new IllegalArgumentException("Expected a finite number for " + option + ", found " + value);
    }

    private static Integer verticalEpsg(Map<String, String> options) {
        String value = options.get("--vertical-epsg");
        return value == null ? null : integer(value, "--vertical-epsg");
    }

    private static void change(String[] args, Map<String, String> options, RasterGrid.Window window,
            RasterGrid.Bounds bounds, PrintStream out, PrintStream err) throws IOException {
        Integer code = verticalEpsg(options);
        Change.CutFill balance;
        try (var a = open(args[2]); var b = open(args[3])) {
            var old = selection("old", a, options);
            var current = selection("new", b, options);
            var pair = code == null ? Change.between(old, current) : Change.between(old, current, code);
            assumptions("old", old, code, err);
            assumptions("new", current, code, err);
            window = extent(a, window, bounds);
            if (args[1].equals("difference")) {
                pair.writeDifference(output(Path.of(args[4]), options), window);
                return;
            }
            balance = options.containsKey("--threshold")
                    ? pair.cutFill(window, number(options, "--threshold")) : pair.cutFill(window);
        }
        print(balance, out);
    }

    private static ElevationBand selection(String epoch, RasterReader source, Map<String, String> options) {
        String option = "--" + epoch + "-band";
        try {
            return new ElevationBand(source, count(options, option, 0));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(option + ": " + e.getMessage(), e);
        }
    }

    private static void assumptions(String epoch, ElevationBand band, Integer code, PrintStream err) {
        var metadata = band.source().metadata();
        if (metadata.bands().get(band.band()).unit().isEmpty()) {
            err.println("terrain: " + epoch + " band " + band.band() + " has no elevation unit, assuming metres");
        }
        if (metadata.geoKeys().verticalEpsg().isEmpty()) {
            err.println("terrain: " + epoch + " has no vertical CRS" + (code == null ? "" : ", using EPSG " + code));
        }
    }

    private static void print(Change.CutFill b, PrintStream out) {
        out.println("verticalEpsg=" + b.verticalEpsg());
        out.println("thresholdMetres=" + b.thresholdMetres());
        out.println("validCells=" + b.validCells());
        out.println("missingCells=" + b.missingCells());
        out.println("validAreaM2=" + b.validAreaM2());
        out.println("missingAreaM2=" + b.missingAreaM2());
        out.println("cutM3=" + b.cutM3());
        out.println("fillM3=" + b.fillM3());
        out.println("netM3=" + b.netM3());
    }

    private static RasterReader open(String input) throws IOException {
        if (!input.regionMatches(true, 0, "http://", 0, 7) && !input.regionMatches(true, 0, "https://", 0, 8)) {
            return RasterReader.open(Path.of(input));
        }
        URI uri;
        try {
            uri = URI.create(input);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid HTTP(S) input URL");
        }
        return RasterReader.open(uri);
    }

    private static TerrainOutput output(Path path, Map<String, String> args) {
        var target = TerrainOutput.file(path);
        if (args.containsKey("--tile-files")) {
            var size = size(args, "--tile-files");
            target = TerrainOutput.tileFiles(path, size[0], size[1]);
        }
        if (args.containsKey("--start-tile")) {
            String value = args.get("--start-tile");
            try {
                target = target.withStartTile(Long.parseLong(value));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Expected an integer for --start-tile, found " + value);
            }
        }
        var defaults = target.writer();
        boolean cog = args.containsKey("--cog");
        if (!cog && args.containsKey("--overview")) throw new IllegalArgumentException("--overview requires --cog");
        var compression = choice(args, "--compression", defaults.compression());
        if (compression != TiffCompression.ZSTD && args.containsKey("--zstd-level")) {
            throw new IllegalArgumentException("--zstd-level requires --compression zstd");
        }
        int[] tile = args.containsKey("--tile") ? size(args, "--tile")
                : new int[]{defaults.tileWidth(), defaults.tileHeight()};
        var writer = new RasterWriter.Options(choice(args, "--format", defaults.container()), cog, compression,
                count(args, "--predictor", defaults.predictor()), tile[0], tile[1],
                choice(args, "--overview", defaults.overview()), false,
                count(args, "--zstd-level", compression == TiffCompression.ZSTD ? 3 : 0));
        target = target.withWriter(writer).withThreads(count(args, "--threads", target.threads()));
        if (args.containsKey("--cog-temp")) target = target.withCogTemp(Path.of(args.get("--cog-temp")));
        if (args.containsKey("--nodata")) {
            String value = args.get("--nodata");
            target = target.withNoData(value.equalsIgnoreCase("nan") ? Double.NaN : decimal(value, "--nodata"));
        }
        return target;
    }

    private static int[] size(Map<String, String> args, String option) {
        var parts = args.get(option).split(",", -1);
        if (parts.length != 2) throw new IllegalArgumentException(option + " requires width,height");
        return new int[]{integer(parts[0], option), integer(parts[1], option)};
    }

    private static <E extends Enum<E>> E choice(Map<String, String> args, String option, E fallback) {
        String value = args.get(option);
        if (value == null) return fallback;
        // Raster Java accepts case-insensitive writer settings.
        if (OUTPUT.contains(option)) value = value.toLowerCase(java.util.Locale.ROOT);
        return choice(fallback.getDeclaringClass().getEnumConstants(), option, value);
    }

    private static double number(Map<String, String> options, String key) {
        return decimal(options.get(key), key);
    }

    private static double number(Map<String, String> options, String key, double fallback) {
        return options.containsKey(key) ? number(options, key) : fallback;
    }

    private static int count(Map<String, String> options, String key, int fallback) {
        return options.containsKey(key) ? integer(options.get(key), key) : fallback;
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
        if (args.containsKey("--reflectance") && bounces <= 0) {
            throw new IllegalArgumentException("--reflectance requires positive --bounces");
        }
        return new Relief.RaytracingOptions(count, bounces, number(args, "--reflectance", rays.reflectance()), bias, factor);
    }

    private static List<Double> numbers(String value, String option) {
        return Arrays.stream(value.split(",", -1)).map(v -> decimal(v, option)).toList();
    }

    private static <E extends Enum<E>> E choice(E[] choices, String option, String value) {
        for (var choice : choices) {
            if (choice.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-').equals(value)) return choice;
        }
        throw new IllegalArgumentException("Invalid value for " + option + ": " + value);
    }
}
