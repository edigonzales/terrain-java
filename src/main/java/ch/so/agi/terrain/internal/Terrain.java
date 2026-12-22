package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;

/** One validated request. Tiles use source coordinates even for subset output. */
final class Terrain extends Calculation {
    private final Window output;
    private final Operation op;
    private final int padX;
    private final int padY;
    private final Operation.Padding margin;
    private final Elevation elevation;
    private final RasterGrid grid;

    Terrain(ElevationBand input, Window window, Operation op) throws IOException {
        this.op = op;
        output = window;
        elevation = new Elevation(input, CrsCatalog.load());
        grid = elevation.grid;
        elevation.checkWindow(window);
        padX = padding(op.radius, grid.reference().stepX());
        padY = padding(op.radius, -grid.reference().stepY());
        if (padX == 0 && padY == 0) throw new IllegalArgumentException("Radius includes no neighbour");
        margin = op.padding == null ? new Operation.Padding(padX, padY, padX, padY) : op.padding;
    }

    // Zero is reserved for the fixed neighbourhood. Check the boundary in source units.
    static int padding(double radius, double step) {
        if (radius == 0) return 1;
        int cells = (int) (radius / step);
        if (cells * step > radius) return cells - 1;
        return cells < Integer.MAX_VALUE && (cells + 1) * step <= radius ? cells + 1 : cells;
    }

    void write(TerrainOutput target) throws IOException {
        write(target, output);
    }

    @Override RasterMetadata outputMetadata(Window window, double marker) throws IOException {
        return outputMetadata(window, marker, op.type, op.bands);
    }

    RasterMetadata outputMetadata(Window window, double marker, SampleType type,
            List<RasterMetadata.BandMetadata> bands) throws IOException {
        var output = elevation.horizontal(window);
        if (type == SampleType.UInt8) {
            return new RasterMetadata(output.width(), output.height(), type, 2,
                    RasterMetadata.Alpha.UNASSOCIATED, output.geoKeys(), elevation.metadata.rasterType(),
                    Optional.of(output.reference()), OptionalDouble.empty(), bands);
        }
        return RasterMetadata.numeric(output, SampleType.Float64, OptionalDouble.of(marker), bands);
    }

    RasterSamples compute(Window window) throws IOException {
        return compute(window, null, 1);
    }

    @Override RasterSamples calculate(Window window, ExecutorService pool, int workers)
            throws IOException, InterruptedException {
        int bands = op.bands.size();
        long pixels = (long) window.width() * window.height();
        if (pixels > (Integer.MAX_VALUE - 8) / bands) throw new IllegalArgumentException("Output window too large");
        long resultBytes = pixels * bands * op.type.bytes();
        long budget = Runtime.getRuntime().maxMemory() / 2;
        if (resultBytes > budget) throw new IllegalArgumentException("Reduce output window or tile file size");
        var result = new RasterSamples(op.type, Math.multiplyExact((int) pixels, bands));
        if (op.type == SampleType.Float64) Arrays.fill(result.doubles(), Double.NaN);
        boolean extend = op.edges == Edges.EXTRAPOLATE;
        if (extend && (grid.width() < 2 || grid.height() < 2)) return result;
        // A multiscale cell can contribute to smaller bands right up to their own source margins.
        var required = op.minimum == null ? margin : op.minimum;
        int x0 = extend ? window.column() : Math.max(window.column(), required.left());
        int y0 = extend ? window.row() : Math.max(window.row(), required.top());
        int x1 = extend ? window.right() : Math.min(window.right(), grid.width() - required.right());
        int y1 = extend ? window.bottom() : Math.min(window.bottom(), grid.height() - required.bottom());
        if (x1 <= x0 || y1 <= y0) return result;
        int left = Math.max(0, x0 - margin.left());
        int top = Math.max(0, y0 - margin.top());
        int right = (int) Math.min(grid.width(), (long) x1 + margin.right());
        int bottom = (int) Math.min(grid.height(), (long) y1 + margin.bottom());
        int count = Math.min(workers, y1 - y0);
        long cells = (long) (right - left) * (bottom - top);
        long remaining = budget - resultBytes - count * op.scratchBytes;
        if (cells > Integer.MAX_VALUE - 8 || cells > remaining / elevation.bytesPerCell()) {
            throw new IllegalArgumentException("Buffered input exceeds heap budget, reduce window, radius or threads");
        }
        var extent = new Window(left, top, right - left, bottom - top);
        var block = elevation.read(extent);
        rows(pool, count, y0, y1, (from, to) -> computeRows(window, extent, block, result, x0, x1, from, to));
        return result;
    }

    private void computeRows(Window window, Window extent, Elevation.Block block, RasterSamples result,
            int x0, int x1, int from, int to) {
        var tile = new Tile(extent, block);
        int bands = op.bands.size();
        for (int y = from; y < to; y++) {
            checkInterrupted();
            int index = ((y - window.row()) * window.width() + x0 - window.column()) * bands;
            tile.y = y - extent.row();
            for (int x = x0; x < x1; x++, index += bands) {
                tile.x = x - extent.column();
                double centre = tile.at(0, 0);
                if (!Double.isNaN(centre)) op.cell.compute(tile, centre, result, index);
            }
        }
    }

    /** One moving neighbourhood per worker. Only the extrapolation mode reaches outside. */
    final class Tile {
        final double dx = grid.reference().stepX();
        final double dy = -grid.reference().stepY();
        final int rx = padX;
        final int ry = padY;
        private final int left, top, width, height;
        private final Elevation.Block block;
        private int x, y;
        private Columns columns;

        Tile(Window extent, Elevation.Block block) {
            left = extent.column();
            top = extent.row();
            width = extent.width();
            height = extent.height();
            this.block = block;
        }

        Columns columns(int rx, int ry) {
            if (columns == null) columns = new Columns(dx, dy, rx, ry);
            return columns;
        }

        int column() { return left + x; }
        int row() { return top + y; }

        boolean fits(int rx, int ry) {
            return x >= rx && y >= ry && x < width-rx && y < height-ry;
        }

        double at(int east, int south) {
            int col = x + east;
            int row = y + south;
            if (row < 0) return extend(rowValue(col, 0), rowValue(col, 1));
            if (row >= height) return extend(rowValue(col, height - 1), rowValue(col, height - 2));
            return rowValue(col, row);
        }

        private double rowValue(int col, int row) {
            int i = row * width;
            if (col < 0) return extend(block.sample(i), block.sample(i + 1));
            if (col >= width) return extend(block.sample(i + width - 1), block.sample(i + width - 2));
            return block.sample(i + col);
        }

        private double extend(double edge, double next) {
            if (Double.isNaN(edge) || Double.isNaN(next)) return Double.NaN;
            return Operation.finite(edge + (edge - next));
        }
    }
}
