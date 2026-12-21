package ch.so.agi.terrain.internal;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import ch.so.agi.terrain.relief.Relief.HillshadeOptions;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** Output bands, neighbourhood and calculation for one requested terrain quantity. */
public final class Operation {
    final List<BandMetadata> bands;
    final Edges edges;
    final double radius;
    final Cell cell;
    final long scratchBytes;
    final SampleType type;
    final Padding padding;
    final Padding minimum;

    record Padding(int left, int top, int right, int bottom) {
        Padding union(Padding other) {
            return new Padding(Math.max(left, other.left), Math.max(top, other.top),
                    Math.max(right, other.right), Math.max(bottom, other.bottom));
        }
    }

    private Operation(List<BandMetadata> bands, Edges edges, double radius, Cell cell) {
        this(bands, edges, radius, null, SampleType.Float64, cell);
    }

    Operation(List<BandMetadata> bands, Edges edges, double radius, Padding padding, SampleType type, Cell cell) {
        this(bands, edges, radius, padding, type, 0, cell);
    }

    Operation(List<BandMetadata> bands, Edges edges, double radius, Padding padding, SampleType type,
            long scratchBytes, Cell cell) {
        this(bands, edges, radius, padding, type, scratchBytes, padding, cell);
    }

    private Operation(List<BandMetadata> bands, Edges edges, double radius, Padding padding, SampleType type,
            long scratchBytes, Padding minimum, Cell cell) {
        this.minimum = minimum;
        this.scratchBytes = scratchBytes;
        this.padding = padding;
        this.type = type;
        this.bands = bands;
        this.edges = edges;
        this.radius = radius;
        this.cell = cell;
    }

    public RasterSamples compute(ElevationBand dem, Window window) throws IOException {
        return new Terrain(dem, window, this).compute(window);
    }

    public void write(ElevationBand dem, Window window, TerrainOutput target) throws IOException {
        new Terrain(dem, window, this).write(target);
    }

    public static void requirePositive(double value, String name) {
        if (!(value > 0 && Double.isFinite(value))) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }

    @FunctionalInterface
    interface Cell {
        // The output starts as NaN or transparent black. Only write complete results.
        void compute(Terrain.Tile tile, double centre, RasterSamples out, int index);
    }

    static List<BandMetadata> bands(String unit, String... names) {
        return Arrays.stream(names).map(name -> new BandMetadata(Optional.of(name),
                OptionalDouble.empty(), OptionalDouble.empty(), Optional.of(unit), Optional.empty())).toList();
    }

    static List<BandMetadata> rgba() {
        return List.of("Red", "Green", "Blue", "Alpha").stream()
                .map(role -> new BandMetadata(Optional.of(role), OptionalDouble.empty(), OptionalDouble.empty(),
                        Optional.empty(), Optional.of(role))).toList();
    }

    static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Terrain calculation overflow");
        return value;
    }

    record Gradient(double east, double north) {
        static Gradient central(double e, double w, double n, double s, double dx, double dy) {
            return new Gradient((e - w) / (2 * dx), (n - s) / (2 * dy));
        }

        static Gradient at(Terrain.Tile tile) {
            return central(tile.at(1, 0), tile.at(-1, 0), tile.at(0, -1), tile.at(0, 1), tile.dx, tile.dy);
        }

        static Gradient horn(double e, double w, double n, double s, double ne, double nw,
                             double se, double sw, double dx, double dy) {
            return new Gradient(((ne - nw) + 2 * (e - w) + (se - sw)) / (8 * dx),
                                ((nw - sw) + 2 * (n - s) + (ne - se)) / (8 * dy));
        }

        static Gradient at(Terrain.Tile tile, GradientMethod method) {
            if (method != GradientMethod.HORN) return at(tile);
            return horn(tile.at(1, 0), tile.at(-1, 0), tile.at(0, -1), tile.at(0, 1),
                    tile.at(1, -1), tile.at(-1, -1), tile.at(1, 1), tile.at(-1, 1), tile.dx, tile.dy);
        }

        double magnitude() {
            return Math.hypot(east, north);
        }
    }

    static double slopeDegrees(double rise) {
        return Math.toDegrees(Math.atan(finite(rise)));
    }

    private enum Derivative { SLOPE, ASPECT, NORMALS, PROFILE, PLAN }

    public static Operation slope(SlopeOptions options) {
        return derivative(Derivative.SLOPE, options);
    }

    public static Operation aspect(GradientMethod method, Edges edges) {
        return derivative(Derivative.ASPECT, new SlopeOptions(method, SlopeUnit.DEGREE, 1, edges));
    }

    public static Operation normals(GradientMethod method, double zFactor, Edges edges) {
        return derivative(Derivative.NORMALS, new SlopeOptions(method, SlopeUnit.DEGREE, zFactor, edges));
    }

    public static Operation profileCurvature() {
        return derivative(Derivative.PROFILE, SlopeOptions.DEFAULT);
    }

    public static Operation planCurvature() {
        return derivative(Derivative.PLAN, SlopeOptions.DEFAULT);
    }

    public static void checkDirectionCount(int count) {
        if (count < 1 || count > 65535) {
            throw new IllegalArgumentException("Expected 1 to 65535 directions");
        }
    }

    public static Operation hillshade(double azimuth, HillshadeOptions options) {
        return shading(Illumination.single(azimuth, options.sunElevation()), options);
    }

    public static Operation multiHillshade(List<Double> azimuths, HillshadeOptions options) {
        return shading(Illumination.stack(azimuths, options.sunElevation()), options);
    }

    public static Operation meanHillshade(List<Double> azimuths, List<Double> weights, HillshadeOptions options) {
        return shading(Illumination.mean(azimuths, weights, options.sunElevation()), options);
    }

    private static Operation shading(Illumination light, HillshadeOptions options) {
        var gradient = new SlopeOptions(options.method(), SlopeUnit.DEGREE, options.zFactor(), options.edges());
        return derivative(Derivative.NORMALS, gradient, light);
    }

    private static Operation derivative(Derivative kind, SlopeOptions options) {
        return derivative(kind, options, null);
    }

    private static Operation derivative(Derivative kind, SlopeOptions options, Illumination light) {
        var bands = switch (kind) {
            case SLOPE -> bands(options.unit() == SlopeUnit.DEGREE ? "degree" : "percent", "slope");
            case ASPECT -> bands("degree", "aspect");
            case NORMALS -> light != null ? light.output() : bands("1", "normal_east", "normal_north", "normal_up");
            case PROFILE -> bands("1/m", "profile_curvature");
            case PLAN -> bands("1/m", "plan_curvature");
        };
        boolean horn = options.method() == GradientMethod.HORN;
        boolean diagonals = horn || kind == Derivative.PROFILE || kind == Derivative.PLAN;
        return new Operation(bands, options.edges(), 0, (tile, c, result, i) -> {
            double[] out = result.doubles();
            double e = tile.at(1, 0), w = tile.at(-1, 0), n = tile.at(0, -1), s = tile.at(0, 1);
            if (Double.isNaN(e) || Double.isNaN(w) || Double.isNaN(n) || Double.isNaN(s)) return;
            double ne = 0, nw = 0, se = 0, sw = 0;
            if (diagonals) {
                ne = tile.at(1, -1);
                nw = tile.at(-1, -1);
                se = tile.at(1, 1);
                sw = tile.at(-1, 1);
                if (Double.isNaN(ne) || Double.isNaN(nw) || Double.isNaN(se) || Double.isNaN(sw)) return;
            }
            double dx = tile.dx, dy = tile.dy;
            var gradient = horn
                    ? Gradient.horn(e, w, n, s, ne, nw, se, sw, dx, dy)
                    : Gradient.central(e, w, n, s, dx, dy);
            double p = gradient.east(), q = gradient.north();
            double g = finite(gradient.magnitude());
            double f = options.zFactor();
            switch (kind) {
                case SLOPE -> {
                    double rise = f * g;
                    out[i] = options.unit() == SlopeUnit.DEGREE
                            ? slopeDegrees(rise) : finite(100 * rise);
                }
                case ASPECT -> {
                    if (g == 0) return;
                    double angle = Math.toDegrees(Math.atan2(-p, -q));
                    if (angle < 0) angle += 360;
                    out[i] = angle == 0 || angle == 360 ? 0 : angle;
                }
                case NORMALS -> {
                    double length = Math.hypot(1, finite(f * g));
                    double east = -p * f / length, north = -q * f / length, up = 1 / length;
                    if (light == null) {
                        out[i] = east;
                        out[i + 1] = north;
                        out[i + 2] = up;
                    } else {
                        light.shade(east, north, up, out, i);
                    }
                }
                case PROFILE, PLAN -> {
                    if (g == 0) return;
                    double xx = ((e - c) + (w - c)) / (dx * dx);
                    double xy = ((ne - nw) - (se - sw)) / (4 * dx * dy);
                    double yy = ((n - c) + (s - c)) / (dy * dy);
                    double u = p / g, v = q / g;
                    double mixed = 2 * xy * u * v;
                    if (kind == Derivative.PROFILE) {
                        double length = Math.hypot(1, g);
                        out[i] = finite(-(xx * u * u + mixed + yy * v * v) / length / length / length);
                    } else {
                        out[i] = finite(-(xx * v * v - mixed + yy * u * u) / g);
                    }
                }
            }
        });
    }

    public static Operation tri(TriMethod method) {
        Objects.requireNonNull(method);
        return new Operation(bands("m", "tri"), Edges.STRICT, 0, (tile, centre, result, i) -> {
            double[] out = result.doubles();
            double sum = 0;
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    double d = tile.at(x, y) - centre;
                    if (Double.isNaN(d)) return;
                    sum = method == TriMethod.RILEY ? Math.hypot(sum, d) : sum + Math.abs(d) / 8;
                }
            }
            out[i] = finite(sum);
        });
    }

    public static Operation roughness() {
        return new Operation(bands("m", "roughness"), Edges.STRICT, 0, (tile, centre, result, i) -> {
            double[] out = result.doubles();
            double max = 0;
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    double d = tile.at(x, y) - centre;
                    if (Double.isNaN(d)) return;
                    max = Math.max(max, Math.abs(d));
                }
            }
            out[i] = finite(max);
        });
    }

    public static Operation tpi() {
        return meanDifference(0, Shape.SQUARE, false);
    }

    public static Operation tpi(double radius, Shape shape) {
        requirePositive(radius, "Radius");
        return meanDifference(radius, Objects.requireNonNull(shape), false);
    }

    public static Operation tpi(RasterGrid grid, List<Double> radii, Shape shape) {
        Objects.requireNonNull(shape);
        int count = radii.size();
        if (count < 2 || count > 65535) throw new IllegalArgumentException("Expected 2 to 65535 TPI scales");
        record Scale(double radius, int x, int y) {
            Padding padding() { return new Padding(x, y, x, y); }
        }
        var scales = new Scale[count];
        var names = new String[count];
        double previous = 0;
        int i = 0, largest = 0;
        for (double radius : radii) {
            if (!(radius > previous && Double.isFinite(radius))) {
                throw new IllegalArgumentException("TPI scales must be positive, finite and strictly increasing");
            }
            int x = Terrain.padding(radius, grid.reference().stepX());
            int y = Terrain.padding(radius, -grid.reference().stepY());
            if (x == 0 && y == 0) throw new IllegalArgumentException("Radius " + radius + " m includes no neighbour");
            scales[i] = new Scale(radius, x, y);
            names[i] = "tpi_" + BigDecimal.valueOf(radius).stripTrailingZeros().toPlainString() + "m";
            // A scale that cannot fit anywhere should not enlarge a small read to the full DEM.
            if (2L*x < grid.width() && 2L*y < grid.height()) largest = i;
            previous = radius;
            i++;
        }
        return new Operation(bands("m", names), Edges.STRICT, 0, scales[largest].padding(), SampleType.Float64,
                0, scales[0].padding(), (tile, centre, out, index) -> {
            for (Scale scale : scales) {
                if (!tile.fits(scale.x, scale.y)) break;
                double value = difference(tile, centre, scale.radius, shape, false, scale.x, scale.y);
                if (Double.isNaN(value)) break; // Every larger neighbourhood contains the same gap.
                out.doubles()[index++] = value;
            }
        });
    }

    public static Operation slrm(double radius, Shape shape) {
        requirePositive(radius, "Radius");
        return meanDifference(radius, Objects.requireNonNull(shape), true);
    }

    private static Operation meanDifference(double radius, Shape shape, boolean includeCentre) {
        var bands = bands("m", includeCentre ? "slrm" : "tpi");
        return new Operation(bands, Edges.STRICT, radius, (tile, centre, result, i) ->
                result.doubles()[i] = difference(tile, centre, radius, shape, includeCentre));
    }

    static double difference(Terrain.Tile tile, double centre, double radius, Shape shape, boolean includeCentre) {
        return difference(tile, centre, radius, shape, includeCentre, tile.rx, tile.ry);
    }

    private static double difference(Terrain.Tile tile, double centre, double radius, Shape shape,
            boolean includeCentre, int rx, int ry) {
        double sum = 0;
        // The centre contributes zero to the sum and counts only for SLRM.
        int count = includeCentre ? 1 : 0;
        for (int y = -ry; y <= ry; y++) {
            for (int x = -rx; x <= rx; x++) {
                if (x == 0 && y == 0) continue;
                if (shape == Shape.CIRCLE && Math.hypot(x * tile.dx, y * tile.dy) > radius) continue;
                double z = tile.at(x, y);
                if (Double.isNaN(z)) return Double.NaN;
                sum += centre - z;
                count++;
            }
        }
        return finite(sum / count);
    }
}
