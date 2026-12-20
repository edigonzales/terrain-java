package ch.so.agi.terrain.morphometry;

import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** Output bands, neighbourhood and calculation for one requested terrain quantity. */
record Operation(List<BandMetadata> bands, Edges edges, double radius, Cell cell) {
    @FunctionalInterface
    interface Cell {
        // The output is already NaN. Only write complete results.
        void compute(Terrain.Tile tile, double centre, double[] out, int index);
    }

    private static List<BandMetadata> bands(String unit, String... names) {
        return Arrays.stream(names).map(name -> new BandMetadata(Optional.of(name),
                OptionalDouble.empty(), OptionalDouble.empty(), Optional.of(unit), Optional.empty())).toList();
    }

    static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Terrain calculation overflow");
        return value;
    }

    private enum Derivative { SLOPE, ASPECT, NORMALS, PROFILE, PLAN }

    static Operation slope(SlopeOptions options) {
        return derivative(Derivative.SLOPE, options);
    }

    static Operation aspect(GradientMethod method, Edges edges) {
        return derivative(Derivative.ASPECT, new SlopeOptions(method, SlopeUnit.DEGREE, 1, edges));
    }

    static Operation normals(GradientMethod method, double zFactor, Edges edges) {
        return derivative(Derivative.NORMALS, new SlopeOptions(method, SlopeUnit.DEGREE, zFactor, edges));
    }

    static Operation profileCurvature() {
        return derivative(Derivative.PROFILE, SlopeOptions.DEFAULT);
    }

    static Operation planCurvature() {
        return derivative(Derivative.PLAN, SlopeOptions.DEFAULT);
    }

    private static Operation derivative(Derivative kind, SlopeOptions options) {
        var bands = switch (kind) {
            case SLOPE -> bands(options.unit() == SlopeUnit.DEGREE ? "degree" : "percent", "slope");
            case ASPECT -> bands("degree", "aspect");
            case NORMALS -> bands("1", "normal_east", "normal_north", "normal_up");
            case PROFILE -> bands("1/m", "profile_curvature");
            case PLAN -> bands("1/m", "plan_curvature");
        };
        boolean horn = options.method() == GradientMethod.HORN;
        boolean diagonals = horn || kind == Derivative.PROFILE || kind == Derivative.PLAN;
        return new Operation(bands, options.edges(), 0, (tile, c, out, i) -> {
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
            double p = horn ? ((ne - nw) + 2 * (e - w) + (se - sw)) / (8 * dx) : (e - w) / (2 * dx);
            double q = horn ? ((nw - sw) + 2 * (n - s) + (ne - se)) / (8 * dy) : (n - s) / (2 * dy);
            double g = finite(Math.hypot(p, q));
            double f = options.zFactor();
            switch (kind) {
                case SLOPE -> {
                    double rise = finite(f * g);
                    out[i] = options.unit() == SlopeUnit.DEGREE
                            ? Math.toDegrees(Math.atan(rise)) : finite(100 * rise);
                }
                case ASPECT -> {
                    if (g == 0) return;
                    double angle = Math.toDegrees(Math.atan2(-p, -q));
                    if (angle < 0) angle += 360;
                    out[i] = angle == 0 || angle == 360 ? 0 : angle;
                }
                case NORMALS -> {
                    double length = Math.hypot(1, finite(f * g));
                    out[i] = -p * f / length;
                    out[i + 1] = -q * f / length;
                    out[i + 2] = 1 / length;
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

    static Operation tri(TriMethod method) {
        Objects.requireNonNull(method);
        return new Operation(bands("m", "tri"), Edges.STRICT, 0, (tile, centre, out, i) -> {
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

    static Operation roughness() {
        return new Operation(bands("m", "roughness"), Edges.STRICT, 0, (tile, centre, out, i) -> {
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

    static Operation tpi() {
        return meanDifference(0, Shape.SQUARE);
    }

    static Operation tpi(double radius, Shape shape) {
        Morphometry.requirePositive(radius, "Radius");
        return meanDifference(radius, Objects.requireNonNull(shape));
    }

    private static Operation meanDifference(double radius, Shape shape) {
        return new Operation(bands("m", "tpi"), Edges.STRICT, radius, (tile, centre, out, i) -> {
            double sum = 0;
            int count = 0;
            for (int y = -tile.ry; y <= tile.ry; y++) {
                for (int x = -tile.rx; x <= tile.rx; x++) {
                    if (x == 0 && y == 0) continue;
                    if (shape == Shape.CIRCLE && Math.hypot(x * tile.dx, y * tile.dy) > radius) continue;
                    double z = tile.at(x, y);
                    if (Double.isNaN(z)) return;
                    sum += centre - z;
                    count++;
                }
            }
            out[i] = finite(sum / count);
        });
    }
}
