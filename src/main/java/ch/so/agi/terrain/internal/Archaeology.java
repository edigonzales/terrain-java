package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.internal.Illumination.Sun;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.morphometry.Morphometry.Shape;
import ch.so.agi.terrain.relief.Relief.SkyViewOptions;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Two terrain-specific recipes. Both use the central gradient in metres. */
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
            double overlay = base <= 0.5 ? 2 * base * open : 1 - 2 * (1 - base) * (1 - open);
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
        var rgba = List.of("Red", "Green", "Blue", "Alpha").stream()
                .map(role -> new BandMetadata(Optional.of(role), OptionalDouble.empty(), OptionalDouble.empty(),
                        Optional.empty(), Optional.of(role))).toList();
        return new Operation(rgba, Edges.STRICT, radius, new Padding(x, y, x, y), SampleType.UInt8,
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
}
