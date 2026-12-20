package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.Edges;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;

/** One validated request. Tiles use source coordinates even for subset output. */
final class Terrain {
    private final int bandIndex;
    private final Window output;
    private final Operation op;
    private final int padX;
    private final int padY;
    private final Operation.Padding margin;
    private final RasterSource dem;
    private final RasterMetadata metadata;
    private final RasterGrid grid;
    private final int epsg;
    private final double scale;
    private final double offset;

    Terrain(ElevationBand input, Window window, Operation op) throws IOException {
        this.op = op;
        output = window;
        dem = input.source();
        bandIndex = input.band();
        metadata = dem.metadata();
        grid = RasterGrid.from(metadata);
        if (window.right() > grid.width() || window.bottom() > grid.height()) {
            throw new IllegalArgumentException("Window exceeds the elevation raster");
        }
        padX = padding(op.radius, grid.reference().stepX());
        padY = padding(op.radius, -grid.reference().stepY());
        if (padX == 0 && padY == 0) throw new IllegalArgumentException("Radius includes no neighbour");
        margin = op.padding == null ? new Operation.Padding(padX, padY, padX, padY) : op.padding;
        var band = metadata.bands().get(bandIndex);
        // TIFF can declare RGB and alpha even when per-band colour roles are absent.
        if (metadata.photometricInterpretation() == 2 && bandIndex < 3
                || bandIndex == 3 && metadata.alpha() != RasterMetadata.Alpha.NONE) {
            throw new IllegalArgumentException("Band " + bandIndex + " is a colour or alpha channel");
        }
        var role = band.colorInterpretation().orElse("Undefined");
        if (!role.equals("Gray") && !role.equals("Undefined")) {
            throw new IllegalArgumentException("Expected an elevation band, found " + role);
        }
        var crs = CrsCatalog.load().identify(metadata.geoKeys());
        var horizontal = crs.horizontal().filter(def -> def.kind() == CrsCatalog.Kind.PROJECTED)
                .orElseThrow(() -> new IllegalArgumentException("Expected a known projected CRS"));
        epsg = horizontal.epsg();
        requireMetres("Horizontal CRS", horizontal.unit());
        if (crs.verticalDeclared()) {
            var vertical = crs.vertical().orElseThrow(() ->
                    new IllegalArgumentException("Cannot establish the declared vertical CRS unit"));
            requireMetres("Vertical CRS", vertical.unit());
        }
        // VerticalUnitsGeoKey can be present without a vertical CRS code.
        if (metadata.geoKeys().shortValue(4099).orElse(9001) != 9001) {
            throw new IllegalArgumentException("Vertical units must be metres");
        }
        band.unit().ifPresent(unit -> requireMetres("Elevation band", unit));
        scale = band.scale().orElse(1);
        offset = band.offset().orElse(0);
        if (!Double.isFinite(scale) || !Double.isFinite(offset)) {
            throw new IllegalArgumentException("Elevation scale and offset must be finite");
        }
    }

    private static void requireMetres(String field, String unit) {
        switch (unit.strip().toLowerCase(Locale.ROOT)) {
            case "m", "metre", "metres", "meter", "meters" -> { }
            default -> throw new IllegalArgumentException(field + " must use metres, found " + unit);
        }
    }

    // Zero is reserved for the fixed neighbourhood. Check the boundary in source units.
    static int padding(double radius, double step) {
        if (radius == 0) return 1;
        int cells = (int) (radius / step);
        if (cells * step > radius) return cells - 1;
        return cells < Integer.MAX_VALUE && (cells + 1) * step <= radius ? cells + 1 : cells;
    }

    void write(TerrainOutput target) throws IOException {
        new TerrainWriter(this, target, output, op).write();
    }

    RasterMetadata outputMetadata(Window window, double marker) throws IOException {
        var keys = GeoKeys.projected(epsg, OptionalInt.empty());
        if (metadata.rasterType() == RasterMetadata.RasterType.PixelIsPoint) {
            // projected() creates inline PixelIsArea keys. Preserve point sampling.
            short[] directory = keys.sortedDirectoryValues();
            for (int i = 4; i < directory.length; i += 4) {
                if (directory[i] == GeoKeys.RASTER) directory[i + 3] = 2;
            }
            keys = GeoKeys.of(directory, keys.parameterValues(), keys.asciiValues());
        }
        var output = RasterGrid.of(window.width(), window.height(),
                grid.edgeX(window.column()), grid.edgeY(window.row()),
                grid.reference().stepX(), grid.reference().stepY(), keys);
        if (op.type == SampleType.UInt8) {
            return new RasterMetadata(output.width(), output.height(), op.type, 2,
                    RasterMetadata.Alpha.UNASSOCIATED, keys, metadata.rasterType(), Optional.of(output.reference()),
                    OptionalDouble.empty(), op.bands);
        }
        return RasterMetadata.numeric(output, SampleType.Float64, OptionalDouble.of(marker), op.bands);
    }

    RasterSamples compute(Window window) throws IOException {
        return compute(window, null, 1);
    }

    RasterSamples compute(Window window, ExecutorService pool, int workers) throws IOException {
        try {
            return calculate(window, pool, workers);
        } catch (InterruptedException | CancellationException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Terrain calculation interrupted");
        }
    }

    static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    private RasterSamples calculate(Window window, ExecutorService pool, int workers)
            throws IOException, InterruptedException {
        checkInterrupted();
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
        int x0 = extend ? window.column() : Math.max(window.column(), margin.left());
        int y0 = extend ? window.row() : Math.max(window.row(), margin.top());
        int x1 = extend ? window.right() : Math.min(window.right(), grid.width() - margin.right());
        int y1 = extend ? window.bottom() : Math.min(window.bottom(), grid.height() - margin.bottom());
        if (x1 <= x0 || y1 <= y0) return result;
        int left = Math.max(0, x0 - margin.left());
        int top = Math.max(0, y0 - margin.top());
        int right = x1 == grid.width() ? x1 : x1 + margin.right();
        int bottom = y1 == grid.height() ? y1 : y1 + margin.bottom();
        int count = Math.min(workers, y1 - y0);
        long cells = (long) (right - left) * (bottom - top);
        long remaining = budget - resultBytes - count * op.scratchBytes;
        if (cells > Integer.MAX_VALUE - 8 || cells > remaining / (metadata.sampleType().bytes() + 1)) {
            throw new IllegalArgumentException("Buffered input exceeds heap budget, reduce window, radius or threads");
        }
        var raw = dem.readBand(bandIndex, left, top, right - left, bottom - top);
        var mask = dem.hasMask() ? dem.readMask(left, top, right - left, bottom - top) : null;
        var input = new Input(left, top, right - left, bottom - top, raw, mask);
        if (count == 1) {
            rows(window, input, result, x0, x1, y0, y1);
        } else {
            var done = new ExecutorCompletionService<Void>(pool);
            try {
                for (int i = 0; i < count; i++) {
                    int from = y0 + (int) ((long) (y1 - y0) * i / count);
                    int to = y0 + (int) ((long) (y1 - y0) * (i + 1) / count);
                    done.submit(() -> rows(window, input, result, x0, x1, from, to), null);
                }
                for (int i = 0; i < count; i++) done.take().get();
            } catch (InterruptedException e) {
                pool.shutdownNow();
                throw e;
            } catch (ExecutionException e) {
                pool.shutdownNow();
                if (e.getCause() instanceof RuntimeException cause) throw cause;
                if (e.getCause() instanceof Error cause) throw cause;
                throw new IOException(e.getCause());
            }
        }
        return result;
    }

    private record Input(int left, int top, int width, int height, RasterSamples raw, byte[] mask) {}

    private void rows(Window window, Input input, RasterSamples result, int x0, int x1, int from, int to) {
        var tile = new Tile(input);
        int bands = op.bands.size();
        for (int y = from; y < to; y++) {
            checkInterrupted();
            int index = ((y - window.row()) * window.width() + x0 - window.column()) * bands;
            tile.y = y - input.top;
            for (int x = x0; x < x1; x++, index += bands) {
                tile.x = x - input.left;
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
        private final RasterSamples raw;
        private final byte[] mask;
        private int x, y;
        private Columns columns;

        Tile(Input input) {
            left = input.left;
            top = input.top;
            width = input.width;
            height = input.height;
            raw = input.raw;
            mask = input.mask;
        }

        Columns columns(int rx, int ry) {
            if (columns == null) columns = new Columns(dx, dy, rx, ry);
            return columns;
        }

        int column() { return left + x; }
        int row() { return top + y; }

        double at(int east, int south) {
            int col = x + east;
            int row = y + south;
            if (row < 0) return extend(rowValue(col, 0), rowValue(col, 1));
            if (row >= height) return extend(rowValue(col, height - 1), rowValue(col, height - 2));
            return rowValue(col, row);
        }

        private double rowValue(int col, int row) {
            int i = row * width;
            if (col < 0) return extend(sample(i), sample(i + 1));
            if (col >= width) return extend(sample(i + width - 1), sample(i + width - 2));
            return sample(i + col);
        }

        private double extend(double edge, double next) {
            if (Double.isNaN(edge) || Double.isNaN(next)) return Double.NaN;
            return Operation.finite(edge + (edge - next));
        }

        private double sample(int i) {
            double value = raw.value(i);
            if ((mask != null && mask[i] == 0) || !metadata.isValidSample(value)) return Double.NaN;
            return Operation.finite(value * scale + offset);
        }
    }
}
