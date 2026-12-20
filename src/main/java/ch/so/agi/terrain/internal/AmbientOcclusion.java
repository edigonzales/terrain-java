package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Columns.*;
import static ch.so.agi.terrain.internal.Operation.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.relief.Relief.HorizonOptions;
import ch.so.agi.terrain.relief.Relief.OcclusionOptions;
import ch.so.agi.terrain.relief.Relief.RaytracingOptions;
import java.util.Objects;

/** Diffuse light over a disk of rectangular column footprints. */
public final class AmbientOcclusion {
    private AmbientOcclusion() {}

    public static Operation operation(RasterGrid grid, double radius, OcclusionOptions options) {
        Objects.requireNonNull(options);
        requirePositive(radius, "Radius");
        double dx = grid.reference().stepX(), dy = -grid.reference().stepY();
        int rx = reach(radius, dx), ry = reach(radius, dy);
        if (rx == 0 && ry == 0) throw new IllegalArgumentException("Radius must reach inside a neighbouring cell");
        long cells = (2L * rx + 1) * (2L * ry + 1);
        if (cells > Math.min(Integer.MAX_VALUE - 8L, Runtime.getRuntime().maxMemory() / 16)) {
            throw new IllegalArgumentException("Ambient occlusion neighbourhood too large");
        }

        var padding = new Padding(rx, ry, rx, ry);
        var output = bands("1", "ambient_occlusion");
        if (2 * rx >= grid.width() || 2 * ry >= grid.height()) {
            // No complete disk fits. Leave the entire result at its initial NaN.
            return new Operation(output, Edges.STRICT, 0, padding, SampleType.Float64, (tile, c, out, i) -> {});
        }

        int[] span = new int[ry + 1];
        int x = rx;
        for (int y = 0; y <= ry; y++) {
            double nearY = Math.max(0, y - 0.5) * dy;
            while (x > 0 && Math.hypot((x - 0.5) * dx, nearY) >= radius) x--;
            span[y] = x;
        }
        return new Operation(output, Edges.STRICT, 0, padding, SampleType.Float64, cells * Double.BYTES,
                (tile, centre, out, index) -> {
            // The cell function is shared. Each moving neighbourhood owns its column heights.
            var columns = tile.columns(rx, ry);
            for (int j = -ry; j <= ry; j++) {
                int half = span[Math.abs(j)];
                for (int i = -half; i <= half; i++) {
                    double height = tile.at(i, j);
                    if (Double.isNaN(height)) return;
                    columns.set(i, j, finite((height - centre) * options.zFactor()));
                }
            }
            out.doubles()[index] = switch (options) {
                case RaytracingOptions rays -> trace(columns, radius, rays, tile.column(), tile.row());
                case HorizonOptions sky -> integrate(columns, radius, sky);
            };
        });
    }

    private static int reach(double radius, double step) {
        if (radius / step > (Integer.MAX_VALUE - 1) / 2) {
            throw new IllegalArgumentException("Radius too large for the elevation grid");
        }
        int n = (int) Math.ceil(radius / step - 0.5);
        if (n > 0 && (n - 0.5) * step >= radius) return n - 1;
        return (n + 0.5) * step < radius ? n + 1 : n;
    }

    static double trace(Columns columns, double radius, RaytracingOptions options, int col, int row) {
        long key = 1423L ^ ((long) col << 32) ^ row;
        double a = unit(key), b = unit(key + 0x9E3779B97F4A7C15L);
        double sum = 0;
        for (int i = 0; i < options.rays(); i++) {
            if ((i & 255) == 0) Terrain.checkInterrupted();
            double turn = a + i * 0.6180339887498949;
            double azimuth = 2 * Math.PI * (turn - Math.floor(turn));
            double u = (i + b) / options.rays();
            double sin2 = options.bias() == 1 ? u : Math.pow(u, options.bias());
            double slope = Math.sqrt(sin2 / (1 - sin2));
            var ray = new Ray(0, 0, 0, Math.sin(azimuth), -Math.cos(azimuth), slope);
            sum += light(columns, ray, radius, options, key, i);
        }
        return sum / options.rays();
    }

    static double light(Columns columns, Ray ray, double remaining, RaytracingOptions options, long key, int i) {
        double weight = 1;
        for (int k = 0; ; k++) {
            Hit hit = columns.first(ray, remaining);
            if (hit == null) return ray.slope() >= 0 ? weight : 0;
            if (k == options.bounces()) return 0;
            remaining -= hit.distance();
            weight *= options.reflectance();
            long q = key ^ mix(((long) i << 32) + k);
            ray = columns.reflect(ray, hit, unit(q + 100), unit(q + 101));
        }
    }

    static double integrate(Columns columns, double radius, HorizonOptions options) {
        double sum = 0;
        for (int i = 0; i < options.directions(); i++) {
            if ((i & 255) == 0) Terrain.checkInterrupted();
            double angle = 2 * Math.PI * ((i + 0.5) / options.directions());
            double s = columns.horizon(Math.sin(angle), -Math.cos(angle), radius);
            // 1 - sin(atan(s))^(2/bias), retaining precision at steep horizons.
            sum += options.bias() == 1 ? 1 / (1 + s * s) : -Math.expm1(-Math.log1p(1 / s / s) / options.bias());
        }
        return sum / options.directions();
    }

    // SplitMix64 finalizer as in terrainvis RaySampler (MIT), without its seed increment.
    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double unit(long key) {
        return Math.min(Math.nextDown(1.0), ((mix(key) >>> 11) + 0.5) * 0x1p-53);
    }
}
