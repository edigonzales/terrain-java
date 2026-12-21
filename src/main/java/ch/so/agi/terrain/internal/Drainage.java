package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.hydrology.Hydrology.*;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.measurement.Measurement.Point;
import java.io.IOException;
import java.util.List;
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

    static RasterGrid subset(RasterGrid grid, Window w) {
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

    interface Blocks {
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
        return new D8(grid, elevations(n), edge);
    }

    private double[] elevations(int n) throws IOException {
        return heights != null ? heights : read(grid, n, w -> dem.read(w)::sample);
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

    // Codes, inflow, FIFO and one shared accumulation/ID buffer. Reserve outlet
    // records plus references in both the working list and its immutable copy.
    private static int networkSize(RasterGrid grid, int outlets) throws IOException {
        if (outlets > (long) grid.width()*grid.height()) throw new IllegalArgumentException("More outlets than cells");
        return capacity(grid, outlets == 0 ? "flow-accumulation" : "watershed", 21, 80L*outlets);
    }

    public Map mfd(Unit unit, OptionalDouble width, MfdOptions options) throws IOException {
        var surface = terrain(Kind.EQUIVALENT, options.flats() == Flats.ROUTE ? 29 : 21);
        return new Map(contribution(unit, Kind.EQUIVALENT), horizontal, horizontal, edge,
                surface.mfd(unit, width, options));
    }

    private static Kind contribution(Unit unit, Kind cells) {
        return switch (unit) {
            case CELLS -> cells;
            case M2 -> Kind.AREA;
            case M -> Kind.SPECIFIC;
        };
    }

    public static Map directions(RasterSource source, int band, int outlets) throws IOException {
        var input = codes(source, band, Kind.DIRECTION);
        var grid = input.grid;
        int n = networkSize(grid, outlets);
        return new Map(Kind.DIRECTION, grid, grid, NoDataEdge.BARRIER, read(grid, n, input.blocks));
    }

    // Delay the raster reads until all HAND grids and the combined budget have been checked.
    private record Codes(RasterGrid grid, Blocks blocks) {}

    private static Codes codes(RasterSource source, int band, Kind kind) throws IOException {
        var m = source.metadata();
        String role = kind == Kind.DIRECTION ? "D8" : "stream";
        if (band < 0 || band >= m.bandCount()) throw new IllegalArgumentException(role + " band outside raster");
        Elevation.checkNumericBand(m, band);
        var b = m.bands().get(band);
        if (!b.unit().orElse("1").equals("1") || b.scale().orElse(1) != 1 || b.offset().orElse(0) != 0) {
            throw new IllegalArgumentException("Expected unscaled dimensionless " + role + " codes");
        }
        double marker = m.noData().orElse(Double.NaN);
        if (kind == Kind.DIRECTION) D8.checkMarker(marker);
        else HydroMetrics.checkStreamMarker(marker);
        var crs = Elevation.projected(m, CrsCatalog.load());
        var original = RasterGrid.from(m);
        var grid = Elevation.horizontal(original, full(original), crs.horizontal().orElseThrow().epsg());
        return new Codes(grid, w -> {
            var raw = source.readBand(band, w.column(), w.row(), w.width(), w.height());
            byte[] mask = source.hasMask() ? source.readMask(w.column(), w.row(), w.width(), w.height()) : null;
            return i -> {
                double value = raw.value(i);
                return (mask != null && mask[i] == 0) || m.isNoData(value) ? Double.NaN : value;
            };
        });
    }

    public Map hand(RasterSource directions, int directionBand, RasterSource streams, int streamBand) throws IOException {
        var arrows = codes(directions, directionBand, Kind.DIRECTION);
        var mask = codes(streams, streamBand, Kind.STREAM);
        int n = handSize(arrows.grid, mask.grid, 29);
        return hand(read(grid, n, arrows.blocks), read(grid, n, mask.blocks));
    }

    public Map hand(Map directions, RasterSource streams, int streamBand) throws IOException {
        var mask = codes(streams, streamBand, Kind.STREAM);
        directions.requireDirections();
        int n = handSize(directions.grid, mask.grid, 29);
        return hand(directions.values, read(grid, n, mask.blocks));
    }

    public Map hand(Map directions, Map streams) throws IOException {
        directions.requireDirections();
        if (streams.kind != Kind.STREAM) throw new IllegalArgumentException("Expected a stream mask");
        handSize(directions.grid, streams.grid, 37);
        return hand(directions.values, streams.values.clone());
    }

    private int handSize(RasterGrid directions, RasterGrid streams, int bytes) throws IOException {
        HydroMetrics.requireSameGrid(horizontal, directions, "HAND DEM and D8");
        HydroMetrics.requireSameGrid(horizontal, streams, "HAND DEM and stream mask");
        return capacity(grid, "hand", bytes, 0);
    }

    private Map hand(double[] directions, double[] streams) throws IOException {
        var d8 = new D8(horizontal, directions, edge);
        return new Map(Kind.HAND, horizontal, horizontal, edge, d8.hand(elevations(directions.length), streams));
    }

    private enum Kind {
        DEPTH("depression_depth", "m"), FILLED("filled_elevation", "m"), BREACHED("breached_elevation", "m"),
        DIRECTION("d8_direction", "1"), CELLS("contributing_cells", "1"), AREA("contributing_area", "m2"),
        SPECIFIC("specific_contributing_area", "m"), BASINS("watershed_id", "1"),
        STREAM("stream", "1"), HAND("height_above_drainage", "m"), EQUIVALENT("equivalent_cells", "1");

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
        private final int outletCount;

        private Map(Kind kind, RasterGrid grid, RasterGrid horizontal, NoDataEdge edge, double[] values) {
            this(kind, grid, horizontal, edge, values, 0);
        }

        private Map(Kind kind, RasterGrid grid, RasterGrid horizontal, NoDataEdge edge, double[] values, int outlets) {
            outletCount = outlets;
            this.kind = kind;
            this.grid = grid;
            this.horizontal = horizontal;
            this.edge = edge;
            this.values = values;
        }

        public RasterGrid grid() { return grid; }
        public NoDataEdge edge() { return edge; }

        public Map streams(double minimum) throws IOException {
            var mask = HydroMetrics.streams(this, minimum).samples(full(grid));
            return new Map(Kind.STREAM, grid, grid, edge, mask.doubles());
        }

        private void requireDirections() {
            if (kind != Kind.DIRECTION) throw new IllegalArgumentException("Expected D8 directions");
        }

        private D8 network(int outlets) throws IOException {
            requireDirections();
            networkSize(grid, outlets);
            return new D8(grid, values, edge);
        }

        public Map accumulate(Unit unit, OptionalDouble width) throws IOException {
            Kind result = contribution(unit, Kind.CELLS);
            return new Map(result, grid, grid, edge, network(0).accumulation(unit, width));
        }

        public Map watershed(List<Point> points, Snap snap, List<Outlet> outlets) throws IOException {
            double[] ids = network(points.size()).watershed(points, snap, outlets);
            return new Map(Kind.BASINS, grid, grid, edge, ids, points.size());
        }

        Blocks contributions(boolean specific) {
            Kind required = specific ? Kind.SPECIFIC : Kind.AREA;
            if (kind != required) throw new IllegalArgumentException("Expected " + required.name);
            return w -> i -> values[(w.row()+i/w.width())*grid.width()+w.column()+i%w.width()];
        }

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
            if (kind != Kind.DEPTH && kind != Kind.FILLED && kind != Kind.BREACHED && kind != Kind.HAND
                    && writer.overview() != RasterWriter.Overview.NEAREST) {
                throw new IllegalArgumentException("D8 directions, accumulation, streams and watersheds require --overview nearest");
            }
            double marker = target.noData().orElse(Double.NaN);
            if (kind == Kind.DIRECTION) D8.checkMarker(marker);
            if (kind == Kind.STREAM) HydroMetrics.checkStreamMarker(marker);
            if (kind == Kind.HAND && marker == 0) throw new IllegalArgumentException("NoData conflicts with HAND zero");
            if (kind == Kind.BASINS && marker >= -1 && marker < outletCount && marker == (int) marker) {
                throw new IllegalArgumentException("NoData marker conflicts with watershed ID or background");
            }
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
