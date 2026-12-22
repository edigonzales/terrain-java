package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.*;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.relief.Relief.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Metric neighbourhoods for local dominance, multi-scale relief and topographic position. */
public final class Landforms {
    private Landforms() {}

    // Decimal endpoints such as 0.1,0.3,0.1 must include the last sample.
    private static double[] radii(Radii range, int directions) {
        var step = BigDecimal.valueOf(range.step());
        var start = BigDecimal.valueOf(range.min());
        var intervals = BigDecimal.valueOf(range.max()).subtract(start).divideToIntegralValue(step);
        double count = intervals.doubleValue() + 1;
        if (count * directions * 96 > Math.min(Integer.MAX_VALUE - 8L, Runtime.getRuntime().maxMemory() / 2)) {
            throw new IllegalArgumentException("Too many radius samples");
        }
        double[] values = new double[(int) count];
        for (int i = 0; i < values.length; i++) {
            values[i] = start.add(step.multiply(BigDecimal.valueOf(i))).doubleValue();
            if (i > 0 && values[i] <= values[i - 1]) throw new IllegalArgumentException("Radius step too small");
        }
        return values;
    }

    private record Probe(int x, int y, double fx, double fy, double weight) {
        double row(Terrain.Tile tile, double centre, int row) {
            double left = centre - tile.at(x, row);
            if (fx == 0) return left;
            return left * (1 - fx) + (centre - tile.at(x + 1, row)) * fx;
        }

        double difference(Terrain.Tile tile, double centre) {
            double top = row(tile, centre, y);
            return fy == 0 ? top : top * (1 - fy) + row(tile, centre, y + 1) * fy;
        }
    }

    private static double coordinate(double value) {
        if (!(Math.abs(value) < Integer.MAX_VALUE - 1)) throw new IllegalArgumentException("Radius too large for grid");
        double nearest = Math.rint(value);
        return Math.abs(value - nearest) <= 8 * Math.ulp(Math.max(1, Math.abs(value))) ? nearest : value;
    }

    public static Operation localDominance(RasterGrid grid, LocalDominanceOptions options) {
        var search = dominance(grid, options);
        return new Operation(bands("1", "local_dominance"), Edges.STRICT, 0, search.padding, SampleType.Float64,
                (tile, centre, out, index) -> out.doubles()[index] = search.value(tile, centre));
    }

    static Dominance dominance(RasterGrid grid, LocalDominanceOptions options) {
        int step = options.angularResolution();
        var distances = radii(options.radii(), 360 / step);
        var probes = new Probe[distances.length * (360 / step)];
        int i = 0, left = 0, right = 0, top = 0, bottom = 0;
        double sum = 0;
        for (int a = 0; a < 360; a += step) {
            double east = a % 180 == 0 ? 0 : Math.sin(Math.toRadians(a));
            double south = a % 180 == 90 ? 0 : -Math.cos(Math.toRadians(a));
            for (double r : distances) {
                double x = coordinate(r * east / grid.reference().stepX());
                double y = coordinate(r * south / -grid.reference().stepY());
                int col = (int) Math.floor(x), row = (int) Math.floor(y);
                left = Math.max(left, -col);
                right = Math.max(right, (int) Math.ceil(x));
                top = Math.max(top, -row);
                bottom = Math.max(bottom, (int) Math.ceil(y));
                double weight = 2 + options.radii().step() / r;
                probes[i++] = new Probe(col, row, x - col, y - row, weight);
                sum += weight;
            }
        }
        return new Dominance(new Padding(left, top, right, bottom), probes, options.observerHeightMetres(), finite(sum));
    }

    record Dominance(Padding padding, Probe[] probes, double height, double total) {
        double value(Terrain.Tile tile, double centre) {
            double value = 0;
            for (var probe : probes) {
                double d = probe.difference(tile, centre);
                if (Double.isNaN(d)) return Double.NaN;
                value += probe.weight * Math.max(0, 1 + finite(d) / height);
            }
            return finite(value / total);
        }
    }

    private record Box(int x, int y) {
        static Box at(RasterGrid grid, double radius) {
            if (radius == 0) return new Box(0, 0);
            int x = Terrain.padding(radius, grid.reference().stepX());
            int y = Terrain.padding(radius, -grid.reference().stepY());
            if (x == 0 && y == 0) throw new IllegalArgumentException("Radius " + radius + " m includes no neighbour");
            if (2L * x + 1 > (Integer.MAX_VALUE - 8L) / (2L * y + 1)) {
                throw new IllegalArgumentException("Scale window too large");
            }
            return new Box(x, y);
        }

        Padding padding() { return new Padding(x, y, x, y); }
    }

    private static int scale(double width, double h, int power, boolean upper) {
        if (width <= h) return 0;
        double estimate = Math.pow((width - h) / (2 * h), 1.0 / power);
        if (!(estimate < Integer.MAX_VALUE - 2)) throw new IllegalArgumentException("Feature width too large");
        int j = (int) estimate;
        // Correct roots rounded across an exact filter width.
        while (j > 0 && h + 2 * (h * Math.pow(j, power)) > width) j--;
        while (h + 2 * (h * Math.pow(j + 1, power)) <= width) j++;
        return upper && h + 2 * (h * Math.pow(j, power)) < width ? j + 1 : j;
    }

    public static Operation msrm(RasterGrid grid, MsrmOptions options) {
        double h = Math.max(grid.reference().stepX(), -grid.reference().stepY());
        if (options.featureMaxMetres() <= h) {
            throw new IllegalArgumentException("Maximum feature width must exceed the longer cell side");
        }
        int p = options.scalingFactor();
        int first = scale(options.featureMinMetres(), h, p, false);
        int last = scale(options.featureMaxMetres(), h, p, true);
        var inner = Box.at(grid, finite(h * Math.pow(first, p)));
        var outer = Box.at(grid, finite(h * Math.pow(last, p)));
        int count = last - first;
        return new Operation(bands("m", "msrm"), Edges.STRICT, 0, outer.padding(), SampleType.Float64,
                (tile, centre, out, i) -> {
            // Adjacent differences telescope. Subtract the centre before summing either window.
            var stats = new Moments();
            stats.expand(tile, centre, inner, false);
            if (Double.isNaN(stats.sum)) return;
            double small = stats.mean();
            stats.expand(tile, centre, outer, false);
            if (!Double.isNaN(stats.sum)) out.doubles()[i] = finite((small - stats.mean()) / count);
        });
    }

    private static final class Moments {
        private int rx = -1, ry = -1, count;
        private double sum, squares;

        void expand(Terrain.Tile tile, double centre, Box box, boolean variance) {
            // Skip the previous rectangle, including a shared scale endpoint.
            for (int y = -box.y; y <= box.y; y++) {
                for (int x = -box.x; x <= box.x; x++) {
                    if (Math.abs(y) <= ry && x == -rx) {
                        x = rx;
                        continue;
                    }
                    double z = tile.at(x, y);
                    if (Double.isNaN(z)) {
                        sum = Double.NaN;
                        return;
                    }
                    double d = finite(z - centre);
                    sum += d;
                    if (variance) squares += d * d;
                    count++;
                }
            }
            rx = box.x;
            ry = box.y;
        }

        double mean() { return sum / count; }

        double deviation() {
            // Differences include a zero at the centre, so only a flat window has zero variance.
            if (squares == 0) return 0;
            double mean = mean();
            return finite(-mean / Math.sqrt(finite(squares) / count - mean * mean));
        }
    }

    private static List<Box> windows(RasterGrid grid, Radii range) {
        var boxes = new ArrayList<Box>();
        for (double r : radii(range, 1)) {
            var box = Box.at(grid, r);
            if (boxes.isEmpty() || !box.equals(boxes.getLast())) boxes.add(box);
        }
        return boxes;
    }

    public static Operation mstp(RasterGrid grid, MstpOptions options) {
        return position(grid, options, 0);
    }

    public static Operation mstpColor(RasterGrid grid, MstpOptions options, double lightness) {
        requirePositive(lightness, "Lightness");
        return position(grid, options, lightness);
    }

    static Position scales(RasterGrid grid, MstpOptions options) {
        var local = windows(grid, options.localScale());
        var meso = windows(grid, options.mesoScale());
        var broad = windows(grid, options.broadScale());
        int shared = (local.getLast().equals(meso.getFirst()) ? 1 : 0)
                + (meso.getLast().equals(broad.getFirst()) ? 1 : 0);
        if (local.getFirst().equals(meso.getFirst()) || meso.getLast().equals(broad.getLast())
                || meso.size() <= shared) {
            throw new IllegalArgumentException("Each MSTP scale needs a distinct window on this grid");
        }
        return new Position(broad.getLast().padding(), List.of(local, meso, broad));
    }

    record Position(Padding padding, List<List<Box>> scales) {
        double[] deviations(Terrain.Tile tile, double centre) {
            var stats = new Moments();
            double[] values = new double[3];
            for (int b = 0; b < 3; b++) {
                for (var box : scales.get(b)) {
                    stats.expand(tile, centre, box, true);
                    if (Double.isNaN(stats.sum)) return null;
                    double dev = stats.deviation();
                    if (Math.abs(dev) > Math.abs(values[b])) values[b] = dev;
                }
            }
            return values;
        }
    }

    static double magnitude(double deviation, double lightness) {
        return -Math.expm1(-lightness * Math.abs(deviation));
    }

    private static Operation position(RasterGrid grid, MstpOptions options, double lightness) {
        var position = scales(grid, options);
        boolean color = lightness > 0;
        var metadata = color ? rgba() : bands("1", "mstp_local", "mstp_meso", "mstp_broad");
        return new Operation(metadata, Edges.STRICT, 0, position.padding,
                color ? SampleType.UInt8 : SampleType.Float64, (tile, centre, out, i) -> {
            double[] values = position.deviations(tile, centre);
            if (values == null) return;
            if (color) {
                for (int b = 0; b < 3; b++) {
                    double channel = magnitude(values[2 - b], lightness);
                    out.bytes()[i + b] = (byte) Math.round(255 * channel);
                }
                out.bytes()[i + 3] = (byte) 255;
            } else {
                System.arraycopy(values, 0, out.doubles(), i, 3);
            }
        });
    }
}
