package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.*;
import static ch.so.agi.terrain.morphometry.Morphometry.Geomorphon.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.morphometry.Morphometry.*;

/** Eight signed elevation profiles through actual cell centres. */
public final class Geomorphons {
    private Geomorphons() {}

    // Rows count lower directions, columns count higher ones. The rest are level.
    private static final Geomorphon[][] FORMS = {
        {FLAT, FLAT, FLAT, FOOTSLOPE, FOOTSLOPE, VALLEY, VALLEY, VALLEY, PIT},
        {FLAT, FLAT, FOOTSLOPE, FOOTSLOPE, FOOTSLOPE, VALLEY, VALLEY, VALLEY},
        {FLAT, SHOULDER, SLOPE, SLOPE, HOLLOW, HOLLOW, VALLEY},
        {SHOULDER, SHOULDER, SLOPE, SLOPE, SLOPE, HOLLOW},
        {SHOULDER, SHOULDER, SPUR, SLOPE, SLOPE},
        {RIDGE, RIDGE, SPUR, SPUR},
        {RIDGE, RIDGE, RIDGE},
        {RIDGE, RIDGE},
        {PEAK}
    };

    // Use the same distance expression at the limit and in the angle calculation.
    private static int last(double dx, double dy, double limit) {
        int low = 0, high = Integer.MAX_VALUE;
        while (low < high) {
            int mid = high - (high-low)/2;
            if (Math.hypot(mid*dx, mid*dy) <= limit) low = mid;
            else high = mid-1;
        }
        return low;
    }

    private record Range(int first, int last) {
        static Range of(double dx, double dy, GeomorphonOptions options) {
            int skip = Geomorphons.last(dx, dy, options.innerRadiusMetres());
            int end = Geomorphons.last(dx, dy, Math.nextDown(options.radiusMetres()));
            if (skip >= end) throw new IllegalArgumentException("Geomorphon search leaves a direction empty");
            return new Range(skip+1, end);
        }
    }

    public static Operation operation(RasterGrid grid, GeomorphonOptions options) {
        double dx = grid.reference().stepX(), dy = -grid.reference().stepY();
        var horizontal = Range.of(dx, 0, options);
        var vertical = Range.of(0, dy, options);
        var diagonal = Range.of(dx, dy, options);
        double threshold = Math.toRadians(options.flatAngleDegrees());
        var padding = new Padding(horizontal.last, vertical.last, horizontal.last, vertical.last);
        return new Operation(bands("1", "geomorphon"), Edges.STRICT, 0, padding, SampleType.Float64,
                (tile, centre, out, index) -> {
            int lower = 0, higher = 0;
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    if (x == 0 && y == 0) continue;
                    Range range = x == 0 ? vertical : y == 0 ? horizontal : diagonal;
                    double up = 0, down = 0;
                    for (int k = range.first; k <= range.last; k++) {
                        double z = tile.at(k*x, k*y);
                        if (Double.isNaN(z)) return;
                        double distance = Math.hypot(k*x*dx, k*y*dy);
                        double angle = Math.atan2(finite(z-centre), distance);
                        up = Math.max(up, angle);
                        down = Math.max(down, -angle);
                    }
                    if (up > threshold && up > down) higher++;
                    if (down > threshold && down > up) lower++;
                }
            }
            out.doubles()[index] = FORMS[lower][higher].code();
        });
    }
}
