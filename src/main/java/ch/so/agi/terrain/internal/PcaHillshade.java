package ch.so.agi.terrain.internal;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.relief.Relief.HillshadeOptions;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** One basis per request. The writer validates its destination before the first source scan. */
public final class PcaHillshade extends Calculation {
    private static final int BLOCK = 128;
    private final Terrain stack;
    private final Window source, output;
    private final int directions;
    private final double clip;
    private final List<RasterMetadata.BandMetadata> bands;
    private final SampleType type;
    private PrincipalComponents.Basis basis;

    private PcaHillshade(ElevationBand dem, Window window, List<Double> angles, HillshadeOptions options,
                         int components, double clip) throws IOException {
        directions = angles.size();
        if (directions < 3 || directions > 64) throw new IllegalArgumentException("PCA requires 3 to 64 azimuths");
        if (components < 1 || components > directions) {
            throw new IllegalArgumentException("Components must be between 1 and the number of lights");
        }
        this.clip = clip;
        type = clip > 0 ? SampleType.UInt8 : SampleType.Float64;
        bands = clip > 0 ? Operation.rgba() : Operation.bands("1", IntStream.rangeClosed(1, components)
                .mapToObj(i -> "pc_" + i).toArray(String[]::new));
        var metadata = dem.source().metadata();
        source = new Window(0, 0, metadata.width(), metadata.height());
        output = window;
        stack = new Terrain(dem, window, Operation.multiHillshade(angles, options));
    }

    public static PcaHillshade numeric(ElevationBand dem, Window window, List<Double> angles,
                                       HillshadeOptions options, int components) throws IOException {
        return new PcaHillshade(dem, window, angles, options, components, 0);
    }

    public static PcaHillshade color(ElevationBand dem, Window window, List<Double> angles,
                                     HillshadeOptions options, double clipSigma) throws IOException {
        Operation.requirePositive(clipSigma, "Clip sigma");
        return new PcaHillshade(dem, window, angles, options, 3, clipSigma);
    }

    public RasterSamples compute() throws IOException {
        return compute(output, null, 1);
    }

    public void write(TerrainOutput target) throws IOException {
        write(target, output);
    }

    @Override RasterMetadata outputMetadata(Window window, double marker) throws IOException {
        return stack.outputMetadata(window, marker, type, bands);
    }

    @Override RasterSamples calculate(Window window, ExecutorService pool, int workers)
            throws IOException, InterruptedException {
        long pixels = (long) window.width() * window.height();
        if (pixels > (Integer.MAX_VALUE - 8) / bands.size()
                || pixels > Runtime.getRuntime().maxMemory() / 2 / type.bytes() / bands.size()) {
            throw new IllegalArgumentException("Reduce output window or tile file size");
        }
        if (basis == null) {
            var stats = new PrincipalComponents(directions);
            blocks(source, pool, workers, (block, h) -> {
                for (int i = 0; i < h.length; i += directions) stats.add(h, i);
            });
            basis = stats.finish();
        }
        var result = new RasterSamples(type, (int) pixels * bands.size());
        if (clip == 0) Arrays.fill(result.doubles(), Double.NaN);
        blocks(window, pool, workers, (block, h) -> {
            int offset = 0;
            for (int y = block.row(); y < block.bottom(); y++) {
                checkInterrupted();
                int index = ((y - window.row()) * window.width() + block.column() - window.column()) * bands.size();
                for (int x = 0; x < block.width(); x++, offset += directions, index += bands.size()) {
                    if (Double.isNaN(h[offset])) continue;
                    if (clip == 0) {
                        for (int b = 0; b < bands.size(); b++) result.doubles()[index + b] = basis.score(h, offset, b);
                    } else {
                        for (int b = 0; b < 3; b++) {
                            double sigma = basis.sigma()[b];
                            double z = sigma == 0 ? 0 : basis.score(h, offset, b) / sigma;
                            result.bytes()[index + b] = Archaeology.colour(0.5 + 0.5 * z / clip);
                        }
                        result.bytes()[index + 3] = (byte) 255;
                    }
                }
            }
        });
        return result;
    }

    private void blocks(Window window, ExecutorService pool, int workers,
                        BiConsumer<Window, double[]> consume) throws IOException {
        for (int y = window.row(); y < window.bottom();) {
            int height = Math.min(BLOCK, window.bottom() - y);
            for (int x = window.column(); x < window.right();) {
                int width = Math.min(BLOCK, window.right() - x);
                var block = new Window(x, y, width, height);
                consume.accept(block, stack.compute(block, pool, workers).doubles());
                x += width;
            }
            y += height;
        }
    }
}
