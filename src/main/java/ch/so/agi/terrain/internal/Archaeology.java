package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.internal.Illumination.Sun;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.morphometry.Morphometry.Shape;
import ch.so.agi.terrain.relief.Relief.*;

/** Terrain-specific relief recipes on unrounded measurements. */
public final class Archaeology {
    private Archaeology() {}

    private record Vat(Horizon horizon, Sun sun, double maxSlope, double minOpen, double minSky) {
        double value(Terrain.Tile tile, double centre, Gradient gradient, double length, double degrees) {
            var view = horizon.view(tile, centre, false);
            if (view == null) return Double.NaN;
            double light = sun.intensity(-gradient.east() / length, -gradient.north() / length, 1 / length);
            double slope = 1 - Math.min(1, degrees / maxSlope);
            double open = Math.clamp((view.openness() - minOpen) / (93 - minOpen), 0, 1);
            double sky = Math.clamp((view.sky() - minSky) / (1 - minSky), 0, 1);
            double base = (light + slope) / 2;
            double overlay = overlay(base, open);
            return (base + overlay) / 2 * (0.75 + 0.25 * sky);
        }
    }

    public static Operation vat(RasterGrid grid, int generalOpacityPercent) {
        if (generalOpacityPercent < 0 || generalOpacityPercent > 100) {
            throw new IllegalArgumentException("General opacity must be between 0 and 100 percent");
        }
        double a = generalOpacityPercent / 100.0;
        double b = Math.max(grid.reference().stepX(), -grid.reference().stepY());
        var general = a == 0 ? null : new Vat(
                new Horizon(grid, 10 * b, SkyViewOptions.DEFAULT, 0, 0), Sun.at(315, 35), 50, 68, 0.7);
        var flat = a == 1 ? null : new Vat(
                new Horizon(grid, 20 * b, new SkyViewOptions(16, 3, 1), 0, 0), Sun.at(315, 15), 15, 85, 0.9);
        // Both presets sample all four cardinal directions. Flat reaches twice as far.
        var padding = (flat == null ? general : flat).horizon.padding;
        return new Operation(bands("1", "vat"), Edges.STRICT, 0, padding, SampleType.Float64, (tile, c, out, i) -> {
            var gradient = Gradient.at(tile);
            double g = gradient.magnitude();
            if (Double.isNaN(g)) return;
            double length = Math.hypot(1, g), degrees = slopeDegrees(g);
            double first = general == null ? 0 : general.value(tile, c, gradient, length, degrees);
            double second = flat == null ? 0 : flat.value(tile, c, gradient, length, degrees);
            out.doubles()[i] = a * first + (1 - a) * second;
        });
    }

    public static Operation simpleRedRelief(RasterGrid grid, double radius) {
        requirePositive(radius, "Radius");
        int x = Math.max(1, Terrain.padding(radius, grid.reference().stepX()));
        int y = Math.max(1, Terrain.padding(radius, -grid.reference().stepY()));
        if (x == Integer.MAX_VALUE || y == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Simple Red Relief radius too large for grid");
        }
        return new Operation(rgba(), Edges.STRICT, radius, new Padding(x, y, x, y), SampleType.UInt8,
                (tile, centre, out, i) -> {
                    double g = Gradient.at(tile).magnitude();
                    if (Double.isNaN(g)) return;
                    double local = difference(tile, centre, radius, Shape.SQUARE, true);
                    if (!Double.isNaN(local)) red(local, slopeDegrees(g), out.bytes(), i);
                });
    }

    // Luke Auld-Thomas, A Recipe for Simple Red Relief (2022). Round once after multiplying.
    static void red(double local, double degrees, byte[] rgba, int i) {
        double t = Math.clamp((local + 1) / (local < -1 ? 7.79 - 1 : 8.42 + 1), -1, 1);
        double slope = Math.min(1, degrees / 50);
        rgba[i] = channel(t, slope, 0, 254, 182);
        rgba[i + 1] = channel(t, slope, 158, 255, 39);
        rgba[i + 2] = channel(t, slope, 162, 172, 0);
        rgba[i + 3] = (byte) 255;
    }

    private static byte channel(double t, double slope, int low, int high, int steep) {
        double local = 138 + Math.abs(t) * ((t < 0 ? low : high) - 138);
        double adjusted = Math.clamp((local - 127.5) * 1.44 + 167.5, 0, 255);
        return (byte) Math.round(adjusted * (255 + (steep - 255) * slope) / 255);
    }
    private static double normalize(double x, double low, double high) {
        return Math.clamp((x - low) / (high - low), 0, 1);
    }

    private static double overlay(double base, double layer) {
        return base <= 0.5 ? 2 * base * layer : 1 - 2 * (1 - base) * (1 - layer);
    }

    static double mix(double base, double layer, double opacity) {
        return base + opacity * (overlay(base, layer) - base);
    }

    static byte colour(double value) {
        return (byte) Math.round(255 * Math.clamp(value, 0, 1));
    }

    // ColorBrewer Reds (Cynthia Brewer), interpolated at full precision.
    private static final int[] REDS = {0xfff5f0, 0xfee0d2, 0xfcbba1, 0xfc9272, 0xfb6a4a,
            0xef3b2c, 0xcb181d, 0xa50f15, 0x67000d};

    static double redChannel(double slope, int channel) {
        double x = 8 * normalize(slope, 0, 55);
        int j = Math.min(7, (int) x);
        int shift = 16 - 8 * channel;
        int low = REDS[j] >> shift & 255;
        int high = REDS[j + 1] >> shift & 255;
        return (low + (high - low) * (x - j)) / 255;
    }

    public static Operation e4Mstp(RasterGrid grid, E4MstpOptions options) {
        var position = Landforms.scales(grid, options.scales());
        var dominance = Landforms.dominance(grid, options.dominance());
        var near = new Horizon(grid, options.radiusMetres(), new SkyViewOptions(options.directions(), 0, 1), 0, 0);
        var far = new Horizon(grid, options.flatRadiusMetres(), new SkyViewOptions(options.directions(), 3, 1), 0, 0);
        var padding = new Padding(1, 1, 1, 1).union(position.padding()).union(dominance.padding())
                .union(near.padding).union(far.padding);
        double opacity = options.mstpOpacity() / 100.0;
        return new Operation(rgba(), Edges.STRICT, 0, padding, SampleType.UInt8, (tile, centre, out, i) -> {
            double g = Gradient.at(tile).magnitude();
            if (Double.isNaN(g)) return;
            var positive = near.view(tile, centre, false);
            var negative = near.view(tile, centre, true);
            var flat = far.view(tile, centre, false);
            if (positive == null || negative == null || flat == null) return;
            double ld = dominance.value(tile, centre);
            if (Double.isNaN(ld)) return;
            var deviations = position.deviations(tile, centre);
            if (deviations == null) return;
            double sky = (normalize(positive.sky(), 0.7, 1) + normalize(flat.sky(), 0.9, 1)) / 2;
            double detail = (normalize(positive.openness() - negative.openness(), -15, 15)
                    + normalize(ld, 0.5, 1.8)) / 2;
            double slope = slopeDegrees(g);
            for (int b = 0; b < 3; b++) {
                double base = redChannel(slope, b) * detail * (0.75 + 0.25 * normalize(sky, -0.5, 0.5));
                double layer = Landforms.magnitude(deviations[2 - b], options.lightness());
                out.bytes()[i + b] = colour(mix(base, layer, opacity));
            }
            out.bytes()[i + 3] = (byte) 255;
        });
    }

    public static Operation enhancedPrismaticOpenness(RasterGrid grid, EnhancedPrismaticOpennessOptions options) {
        var horizon = new Horizon(grid, options.radiusMetres(), options.sky(), 0, 0);
        var padding = new Padding(1, 1, 1, 1).union(horizon.padding);
        var lights = Illumination.directions(options.azimuths(), options.sunElevation());
        double opacity = options.opennessOpacity() / 100.0;
        double factor = options.sky().zFactor();
        return new Operation(rgba(), Edges.STRICT, 0, padding, SampleType.UInt8, (tile, centre, out, i) -> {
            var gradient = Gradient.at(tile, options.method());
            double g = gradient.magnitude();
            if (Double.isNaN(g)) return;
            var positive = horizon.view(tile, centre, false);
            var negative = horizon.view(tile, centre, true);
            if (positive == null || negative == null) return;
            double length = Math.hypot(1, finite(g * factor));
            double dark = 1 - normalize(negative.openness(), 68, 93);
            double bright = normalize(positive.openness(), 68, 93);
            for (int b = 0; b < 3; b++) {
                double light = lights[b].intensity(-gradient.east() * factor / length,
                        -gradient.north() * factor / length, 1 / length);
                out.bytes()[i + b] = colour(mix(mix(light, dark, opacity), bright, opacity));
            }
            out.bytes()[i + 3] = (byte) 255;
        });
    }
}
