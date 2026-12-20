package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.SkyViewOptions;
import java.util.Arrays;

/** Grid-specific samples shared by every cell of one request. */
public final class Horizon {
    private record Sample(int col, int row, double distance) {}
    private record Ray(Sample[] samples, double weight) {}
    record View(double sky, double openness) {}

    private final Ray[] rays;
    private final double weightSum;
    private final double factor;
    final Padding padding;

    Horizon(RasterGrid grid, double radius, SkyViewOptions options, double azimuth, int level) {
        requirePositive(radius, "Radius");
        if (!(azimuth >= 0 && azimuth < 360)) throw new IllegalArgumentException("Azimuth must be in [0, 360)");
        double dx = grid.reference().stepX(), dy = -grid.reference().stepY();
        double h = Math.min(dx, dy);
        double fraction = switch (options.noise()) {
            case 0 -> 0;
            case 1 -> 0.1;
            case 2 -> 0.2;
            default -> 0.4;
        };
        double first = Math.max(1, Math.rint(radius * fraction / h));
        double steps = Math.ceil(3 * (radius / h - first));
        // Bound the scratch array and all retained offsets before allocating either.
        if (steps < 0) throw empty(radius, dx, dy);
        if (radius / h > Integer.MAX_VALUE - 1 || (steps + 1) * options.directions() * 48
                > Math.min(Integer.MAX_VALUE - 8L, Runtime.getRuntime().maxMemory() / 2)) {
            throw new IllegalArgumentException("Horizon too large for the requested radius and direction count");
        }
        Sample[] samples = new Sample[(int) steps + 1];
        rays = new Ray[options.directions()];
        factor = options.zFactor();
        int left = 0, top = 0, right = 0, bottom = 0;
        double sum = 0;
        int i = 0;
        for (double direction : Relief.evenAzimuths(options.directions())) {
            double angle = Math.toRadians(direction);
            double east = Math.sin(angle), south = -Math.cos(angle);
            int count = 0;
            for (int j = 0; j < samples.length; j++) {
                double t = j == steps ? radius : (first + j / 3.0) * h;
                int x = (int) Math.rint(t * east / dx);
                int y = (int) Math.rint(t * south / dy);
                if (x == 0 && y == 0) continue;
                if (count > 0 && samples[count - 1].col == x && samples[count - 1].row == y) continue;
                double distance = Math.hypot(x * dx, y * dy);
                if (distance > radius) continue;
                samples[count++] = new Sample(x, y, distance);
                left = Math.max(left, -x);
                right = Math.max(right, x);
                top = Math.max(top, -y);
                bottom = Math.max(bottom, y);
            }
            if (count == 0) throw empty(radius, dx, dy);
            double cosine = Math.cos(Math.toRadians(direction - azimuth) / 2);
            double weight = switch (level) {
                case 1 -> 0.4 + 0.6 * Math.pow(cosine, 4);
                case 2 -> 0.1 + 0.9 * Math.pow(cosine, 8);
                default -> 1;
            };
            rays[i++] = new Ray(Arrays.copyOf(samples, count), weight);
            sum += weight;
        }
        weightSum = sum;
        padding = new Padding(left, top, right, bottom);
    }

    private static IllegalArgumentException empty(double radius, double dx, double dy) {
        return new IllegalArgumentException("Radius " + radius + " m leaves a direction empty on a "
                + dx + " x " + dy + " m grid");
    }

    View view(Terrain.Tile tile, double centre, boolean invert) {
        double sky = 0, angles = 0;
        for (Ray ray : rays) {
            double maximum = Double.NEGATIVE_INFINITY;
            for (Sample sample : ray.samples) {
                double height = tile.at(sample.col, sample.row);
                if (Double.isNaN(height)) return null;
                double rise = finite(factor * (invert ? centre - height : height - centre));
                maximum = Math.max(maximum, Math.atan2(rise, sample.distance));
            }
            angles += maximum;
            sky += (1 - Math.sin(Math.max(0, maximum))) * ray.weight;
        }
        return new View(sky / weightSum, 90 - Math.toDegrees(angles / rays.length));
    }

    private Operation measure(String name, boolean openness, boolean invert) {
        return new Operation(bands(openness ? "degree" : "1", name), Edges.STRICT, 0, padding,
                SampleType.Float64, (tile, centre, out, i) -> {
                    var view = view(tile, centre, invert);
                    if (view != null) out.doubles()[i] = openness ? view.openness : view.sky;
                });
    }

    public static Operation svf(RasterGrid grid, double radius, SkyViewOptions options) {
        return new Horizon(grid, radius, options, 0, 0).measure("svf", false, false);
    }

    public static Operation asvf(RasterGrid grid, double radius, SkyViewOptions options, double azimuth, int level) {
        if (level != 1 && level != 2) throw new IllegalArgumentException("Anisotropy level must be 1 or 2");
        return new Horizon(grid, radius, options, azimuth, level).measure("asvf", false, false);
    }

    public static Operation openness(RasterGrid grid, double radius, SkyViewOptions options, boolean invert) {
        return new Horizon(grid, radius, options, 0, 0)
                .measure(invert ? "negative_openness" : "positive_openness", true, invert);
    }
}
