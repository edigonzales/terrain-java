package ch.so.agi.terrain.internal;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.terrain.TerrainOutput;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;

/** A window calculation shared by in-memory and tiled output. */
abstract class Calculation {
    abstract RasterMetadata outputMetadata(Window window, double marker) throws IOException;

    abstract RasterSamples calculate(Window window, ExecutorService pool, int workers)
            throws IOException, InterruptedException;

    final void write(TerrainOutput target, Window window) throws IOException {
        new TerrainWriter(this, target, window).write();
    }

    RasterSamples compute(Window window, ExecutorService pool, int workers) throws IOException {
        try {
            checkInterrupted();
            return calculate(window, pool, workers);
        } catch (InterruptedException | CancellationException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Terrain calculation interrupted");
        }
    }

    static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    interface Rows { void accept(int from, int to) throws IOException; }

    static void rows(ExecutorService pool, int count, int y0, int y1, Rows task)
            throws IOException, InterruptedException {
        if (count == 1) {
            task.accept(y0, y1);
        } else {
            var done = new ExecutorCompletionService<Void>(pool);
            try {
                for (int i = 0; i < count; i++) {
                    int from = y0 + (int) ((long) (y1 - y0) * i / count);
                    int to = y0 + (int) ((long) (y1 - y0) * (i + 1) / count);
                    done.submit(() -> { task.accept(from, to); return null; });
                }
                for (int i = 0; i < count; i++) done.take().get();
            } catch (InterruptedException e) {
                pool.shutdownNow();
                throw e;
            } catch (ExecutionException e) {
                pool.shutdownNow();
                if (e.getCause() instanceof IOException cause) throw cause;
                if (e.getCause() instanceof RuntimeException cause) throw cause;
                if (e.getCause() instanceof Error cause) throw cause;
                throw new IOException(e.getCause());
            }
        }
    }
}
