package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;
import java.util.function.IntToDoubleFunction;

/** Source binding and storage for global drainage computations. */
public final class Drainage {
    private final Elevation dem;
    private final double[] heights;
    private final RasterGrid grid;
    private final RasterGrid horizontal;
    private final NoDataEdge edge;

    public Drainage(ElevationBand band, NoDataEdge edge) throws IOException {
        dem = Elevation.survey("DEM", band, CrsCatalog.load());
        heights = null;
        grid = subset(dem.grid, full(dem.grid));
        horizontal = dem.horizontal(full(grid));
        this.edge = edge;
    }

    public Drainage(Map source, NoDataEdge edge) {
        if (source.kind != Kind.FILLED && source.kind != Kind.BREACHED) {
            throw new IllegalArgumentException("Expected filled or breached elevations");
        }
        dem = null;
        heights = source.values;
        grid = source.grid;
        horizontal = source.horizontal;
        this.edge = edge;
    }

    private static Window full(RasterGrid grid) {
        return new Window(0, 0, grid.width(), grid.height());
    }

    private static RasterGrid subset(RasterGrid grid, Window w) {
        return RasterGrid.of(w.width(), w.height(), grid.edgeX(w.column()), grid.edgeY(w.row()),
                grid.reference().stepX(), grid.reference().stepY(), grid.geoKeys());
    }

    // Count all live primitive arrays, including a caller-supplied input map.
    // resultBudget reserves space for read blocks, replacement and array headers.
    private static int capacity(RasterGrid grid, String operation, int bytesPerCell, long extra) throws IOException {
        Elevation.checkInterrupted();
        long n = (long) grid.width() * grid.height();
        long budget = Elevation.resultBudget();
        if (n > Integer.MAX_VALUE - 8 || n > (budget - extra) / bytesPerCell) {
            String size = n > (Long.MAX_VALUE - extra) / bytesPerCell ? "over " + Long.MAX_VALUE
                    : Long.toString(n * bytesPerCell + extra);
            throw new IllegalArgumentException(operation + " on " + grid.width() + "x" + grid.height()
                    + " needs " + size + " bytes, budget " + budget + ", maximum " + (Integer.MAX_VALUE - 8)
                    + " cells. Increase heap or use a smaller source domain. Output windows do not limit drainage.");
        }
        return (int) n;
    }

    private interface Blocks {
        IntToDoubleFunction read(Window window) throws IOException;
    }

    private static double[] read(RasterGrid grid, int n, Blocks blocks) throws IOException {
        double[] values = new double[n];
        for (int y = 0; y < grid.height();) {
            int h = Math.min(256, grid.height() - y);
            for (int x = 0; x < grid.width();) {
                Elevation.checkInterrupted();
                int w = Math.min(256, grid.width() - x);
                var block = blocks.read(new Window(x, y, w, h));
                for (int j = 0; j < h; j++) {
                    int start = (y+j)*grid.width()+x;
                    for (int i = 0; i < w; i++) values[start+i] = block.applyAsDouble(j*w+i);
                }
                x += w;
            }
            y += h;
        }
        return values;
    }

    private D8 terrain(Kind kind, int bytesPerCell) throws IOException {
        int n = capacity(grid, kind.name, bytesPerCell, 0);
        double[] values = heights != null ? heights : read(grid, n, w -> dem.read(w)::sample);
        return new D8(grid, values, edge);
    }

    public Map depth() throws IOException {
        var surface = terrain(Kind.DEPTH, 24);
        return new Map(Kind.DEPTH, horizontal, horizontal, edge, new Depressions(surface, false).depth());
    }

    public Map fill(double maxDepth) throws IOException {
        var surface = terrain(Kind.FILLED, 24);
        return new Map(Kind.FILLED, grid, horizontal, edge, new Depressions(surface, false).fill(maxDepth));
    }

    public Map breach(BreachLimits limits) throws IOException {
        var surface = terrain(Kind.BREACHED, 37);
        return new Map(Kind.BREACHED, grid, horizontal, edge, new Depressions(surface, true).breach(limits));
    }

    public Map direction(Flats flats) throws IOException {
        var surface = terrain(Kind.DIRECTION, flats == Flats.ROUTE ? 24 : 16);
        return new Map(Kind.DIRECTION, horizontal, horizontal, edge, surface.directions(flats));
    }

    public static Map accumulate(RasterSource source, int band, Unit unit) throws IOException {
        var m = source.metadata();
        if (band < 0 || band >= m.bandCount()) throw new IllegalArgumentException("Direction band outside raster");
        Elevation.checkNumericBand(m, band);
        var b = m.bands().get(band);
        if (!b.unit().orElse("1").equals("1") || b.scale().orElse(1) != 1 || b.offset().orElse(0) != 0) {
            throw new IllegalArgumentException("Expected unscaled dimensionless D8 codes");
        }
        D8.checkMarker(m.noData().orElse(Double.NaN));
        var crs = Elevation.projected(m, CrsCatalog.load());
        var original = RasterGrid.from(m);
        var grid = Elevation.horizontal(original, full(original), crs.horizontal().orElseThrow().epsg());
        int n = capacity(grid, "flow-accumulation", 21, 0);
        double[] codes = read(grid, n, w -> {
            var raw = source.readBand(band, w.column(), w.row(), w.width(), w.height());
            byte[] mask = source.hasMask() ? source.readMask(w.column(), w.row(), w.width(), w.height()) : null;
            return i -> {
                double value = raw.value(i);
                return (mask != null && mask[i] == 0) || m.isNoData(value) ? Double.NaN : value;
            };
        });
        return accumulate(grid, codes, unit);
    }

    public static Map accumulate(Map source, Unit unit) throws IOException {
        if (source.kind != Kind.DIRECTION) throw new IllegalArgumentException("Expected D8 directions");
        capacity(source.grid, "flow-accumulation", 21, 0);
        return accumulate(source.grid, source.values, unit);
    }

    private static Map accumulate(RasterGrid grid, double[] codes, Unit unit) throws IOException {
        var d8 = new D8(grid, codes, NoDataEdge.BARRIER);
        return new Map(unit == Unit.M2 ? Kind.AREA : Kind.CELLS, grid, grid, NoDataEdge.BARRIER,
                d8.accumulation(unit));
    }

    private enum Kind {
        DEPTH("depression_depth", "m"), FILLED("filled_elevation", "m"), BREACHED("breached_elevation", "m"),
        DIRECTION("d8_direction", "1"), CELLS("contributing_cells", "1"), AREA("contributing_area", "m2");

        final String name, unit;

        Kind(String name, String unit) {
            this.name = name;
            this.unit = unit;
        }
    }

    /** Only copies windows. TerrainWriter can request a block twice and modifies its NoData values. */
    public static final class Map extends Calculation {
        private final Kind kind;
        private final RasterGrid grid, horizontal;
        private final NoDataEdge edge;
        private final double[] values;

        private Map(Kind kind, RasterGrid grid, RasterGrid horizontal, NoDataEdge edge, double[] values) {
            this.kind = kind;
            this.grid = grid;
            this.horizontal = horizontal;
            this.edge = edge;
            this.values = values;
        }

        public RasterGrid grid() { return grid; }
        public NoDataEdge edge() { return edge; }

        private void check(Window w) {
            if (w.right() > grid.width() || w.bottom() > grid.height()) {
                throw new IllegalArgumentException("Window exceeds drainage grid");
            }
        }

        public RasterSamples samples(Window w) throws IOException {
            check(w);
            capacity(grid, kind.name, 8, (long) w.width()*w.height()*8);
            return compute(w, null, 1);
        }

        public void save(TerrainOutput target, Window w) throws IOException {
            check(w);
            var writer = target.writer();
            if ((kind == Kind.DIRECTION || kind == Kind.CELLS || kind == Kind.AREA)
                    && writer.overview() != RasterWriter.Overview.NEAREST) {
                throw new IllegalArgumentException("D8 directions and accumulation require --overview nearest");
            }
            double marker = target.noData().orElse(Double.NaN);
            if (kind == Kind.DIRECTION) D8.checkMarker(marker);
            long copies = (long) Math.min(w.width(), writer.tileWidth()) * Math.min(w.height(), writer.tileHeight());
            if (target.parts().isPresent()) {
                var parts = target.parts().get();
                copies += (long) Math.min(w.width(), parts.width()) * Math.min(w.height(), parts.height());
                if (!Double.isNaN(marker)) {
                    for (int y = w.row(); y < w.bottom(); y++) {
                        Elevation.checkInterrupted();
                        for (int x = w.column(); x < w.right(); x++) {
                            if (values[y*grid.width()+x] == marker) {
                                throw new IllegalArgumentException("Valid drainage result collides with --nodata");
                            }
                        }
                    }
                }
            }
            capacity(grid, kind.name, 8, copies*8);
            write(target, w);
        }

        @Override RasterMetadata outputMetadata(Window w, double marker) {
            return RasterMetadata.numeric(subset(grid, w), SampleType.Float64,
                    OptionalDouble.of(marker), Operation.bands(kind.unit, kind.name));
        }

        @Override RasterSamples calculate(Window w, ExecutorService pool, int workers)
                throws IOException, InterruptedException {
            var result = new RasterSamples(SampleType.Float64, w.width()*w.height());
            rows(pool, Math.min(workers, w.height()), 0, w.height(), (from, to) -> {
                for (int y = from; y < to; y++) {
                    checkInterrupted();
                    System.arraycopy(values, (w.row()+y)*grid.width()+w.column(), result.doubles(), y*w.width(), w.width());
                }
            });
            return result;
        }
    }
}
