package ch.so.agi.terrain.internal;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.SampleType;
import ch.so.agi.raster.TiffCompression;
import ch.so.agi.terrain.TerrainOutput;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Turns one calculation into complete files. Raster Java owns TIFF encoding and atomic publication. */
final class TerrainWriter {
    private final Calculation terrain;
    private final TerrainOutput target;
    private final Window window;
    private final RasterWriter.Options options;
    private final RasterMetadata metadata;
    private final double marker;
    private final int workers;

    TerrainWriter(Calculation terrain, TerrainOutput target, Window window) throws IOException {
        this.terrain = terrain;
        this.target = target;
        this.window = window;
        options = target.writer();
        marker = target.noData().orElse(Double.NaN);
        metadata = terrain.outputMetadata(window, marker);
        boolean colour = metadata.sampleType() == SampleType.UInt8;
        if (colour && (target.noData().isPresent() || options.overview() != RasterWriter.Overview.NEAREST)) {
            throw new IllegalArgumentException("RGBA requires nearest overviews and uses alpha instead of NoData");
        }
        if (options.predictor() != 1 && (options.compression() == TiffCompression.NONE
                || options.predictor() != (colour ? 2 : 3))) {
            throw new IllegalArgumentException("Invalid predictor for " + metadata.sampleType() + " and " + options.compression());
        }
        long pixels = (long) options.tileWidth() * options.tileHeight();
        int bytes = metadata.sampleType().bytes() * metadata.bandCount();
        if (pixels > (Integer.MAX_VALUE - 8) / bytes || pixels * bytes > Runtime.getRuntime().maxMemory() / 4) {
            throw new IllegalArgumentException("TIFF block too large for band count and heap, reduce --tile");
        }
        int rows = target.parts().map(TerrainOutput.Parts::height).orElse(options.tileHeight());
        workers = Math.min(Math.min(rows, window.height()),
                Math.min(target.threads(), Runtime.getRuntime().availableProcessors()));
    }

    void write() throws IOException {
        if (target.cogTemp().isPresent()) {
            var directory = target.cogTemp().get();
            if (!Files.isDirectory(directory) || !Files.isWritable(directory)) {
                throw new IOException("--cog-temp requires an existing writable directory: " + directory);
            }
        }
        try (var pool = workers == 1 ? null : Executors.newFixedThreadPool(workers)) {
            if (target.parts().isPresent()) {
                writeParts(target.parts().get(), pool);
                return;
            }
            RasterWriter.Tiles blocks = (x, y, w, h) -> {
                var samples = terrain.compute(new Window(window.column() + x, window.row() + y, w, h), pool, workers);
                encode(samples);
                return samples;
            };
            if (target.cogTemp().isPresent() &&
                    (window.width() > options.tileWidth() || window.height() > options.tileHeight())) {
                stage(metadata, blocks);
            } else {
                RasterWriter.write(target.path(), metadata, options, blocks);
            }
        }
    }

    private void stage(RasterMetadata metadata, RasterWriter.Tiles blocks) throws IOException {
        requireNew(target.path());
        var raw = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, false, TiffCompression.NONE, 1,
                options.tileWidth(), options.tileHeight(), RasterWriter.Overview.NEAREST, false);
        var directory = Files.createTempDirectory(target.cogTemp().orElseThrow(), ".terrain-");
        var base = directory.resolve("base.tif");
        boolean published = false;
        try (var cleanup = new Scratch(directory, base)) {
            RasterWriter.write(base, metadata, raw, blocks);
            try (var source = RasterReader.open(base)) {
                RasterWriter.write(target.path(), source, options);
                published = true;
            }
        } catch (IOException e) {
            if (published) throw new IOException("COG written to " + target.path() + " but cleanup failed: " + e.getMessage(), e);
            throw e;
        }
    }

    private record Scratch(Path directory, Path file) implements AutoCloseable {
        @Override public void close() throws IOException {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
    }

    private static void requireNew(Path path) throws IOException {
        if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) throw new FileAlreadyExistsException(path.toString());
    }

    private void writeParts(TerrainOutput.Parts parts, ExecutorService pool) throws IOException {
        int columns = Math.ceilDiv(window.width(), parts.width());
        long count = (long) columns * Math.ceilDiv(window.height(), parts.height());
        if (parts.startTile() >= count) throw new IllegalArgumentException("Start tile outside output grid");
        Files.createDirectories(target.path());
        for (long id = parts.startTile(); id < count; id++) {
            int col = (int) (id % columns), row = (int) (id / columns);
            var path = target.path().resolve(String.format(Locale.ROOT, "%08d_tile_%05d_%05d.tif", id, col, row));
            int left = window.column() + col * parts.width(), top = window.row() + row * parts.height();
            var core = new Window(left, top, Math.min(parts.width(), window.right() - left),
                    Math.min(parts.height(), window.bottom() - top));
            try {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Interrupted");
                requireNew(path);
                var samples = terrain.compute(core, pool, workers);
                if (empty(samples)) continue;
                encode(samples);
                var metadata = terrain.outputMetadata(core, marker);
                int bands = metadata.bandCount();
                RasterWriter.write(path, metadata, options, (x, y, w, h) -> {
                    if (w == core.width() && h == core.height()) return samples;
                    var block = new RasterSamples(samples.type(), w * h * bands);
                    for (int j = 0; j < h; j++) {
                        System.arraycopy(array(samples), ((y + j) * core.width() + x) * bands,
                                array(block), j * w * bands, w * bands);
                    }
                    return block;
                });
            } catch (IOException | IllegalArgumentException e) {
                throw new IOException("Check tile " + id + " before continuing: " + e.getMessage(), e);
            }
        }
    }

    private static Object array(RasterSamples samples) {
        return samples.type() == SampleType.UInt8 ? samples.bytes() : samples.doubles();
    }

    private static boolean empty(RasterSamples samples) {
        if (samples.type() == SampleType.UInt8) {
            byte[] rgba = samples.bytes();
            for (int i = 3; i < rgba.length; i += 4) if (rgba[i] != 0) return false;
        } else {
            for (double value : samples.doubles()) if (!Double.isNaN(value)) return false;
        }
        return true;
    }

    private void encode(RasterSamples samples) throws IOException {
        if (Double.isNaN(marker)) return;
        double[] values = samples.doubles();
        for (int i = 0; i < values.length; i++) {
            if (values[i] == marker) throw new IOException("Valid result collides with NoData " + marker);
            if (Double.isNaN(values[i])) values[i] = marker;
        }
    }
}
