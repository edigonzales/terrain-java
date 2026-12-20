package ch.so.agi.terrain.change;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.Difference;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;

/**
 * Change between two surveys of the same surface on identical north-up projected metre grids.
 * Keep both sources open and unchanged for all calls. Heights are in metres after band scale
 * and offset. Missing band units imply metres. Both surveys need the same upward vertical CRS.
 * A nontrivial grid Z mapping alone is ambiguous for single-band inputs. Supply physical
 * heights on a 2D grid or explicit band scaling. Invalid inputs and arithmetic overflow
 * raise IllegalArgumentException.
 */
public final class Change {
    private final Difference pair;

    private Change(Difference pair) {
        this.pair = pair;
    }

    /**
     * Selects band zero of both sources.
     * @param oldDem earlier survey
     * @param newDem later survey
     * @return validated pair with declared height references
     * @throws IOException if the CRS catalogue cannot be read
     */
    public static Change between(RasterSource oldDem, RasterSource newDem) throws IOException {
        return between(new ElevationBand(oldDem, 0), new ElevationBand(newDem, 0));
    }

    /**
     * Both sources must declare their vertical CRS.
     * @param oldBand earlier survey
     * @param newBand later survey
     * @return validated pair
     * @throws IOException if the CRS catalogue cannot be read
     */
    public static Change between(ElevationBand oldBand, ElevationBand newBand) throws IOException {
        return new Change(new Difference(oldBand, newBand, null));
    }

    /**
     * Confirms the height reference for missing declarations. Existing declarations must agree.
     * No transformation or alignment is performed.
     * @param oldBand earlier survey
     * @param newBand later survey
     * @param verticalEpsg common vertical EPSG code (upward, metres)
     * @return validated pair
     * @throws IOException if the CRS catalogue cannot be read
     */
    public static Change between(ElevationBand oldBand, ElevationBand newBand, int verticalEpsg) throws IOException {
        return new Change(new Difference(oldBand, newBand, verticalEpsg));
    }

    /**
     * Computes new minus old at full resolution, including edge cells.
     * @param window shared source window
     * @return caller-owned Float64 metres in row order, NaN wherever either input is missing
     * @throws IOException for read errors or interruption
     */
    public RasterSamples difference(Window window) throws IOException {
        return pair.difference(window);
    }

    /**
     * Writes a new GeoTIFF of signed changes in metres with NaN for missing values.
     * @param window shared source window
     * @param target new local file
     * @throws IOException for read or write errors or interruption
     */
    public void writeDifference(Window window, Path target) throws IOException {
        writeDifference(TerrainOutput.file(target), window);
    }

    /**
     * Writes signed changes in metres on the horizontal grid without a vertical CRS.
     * @param target file or tile directory with output settings
     * @param window shared source window
     * @throws IOException for read or write errors or interruption
     */
    public void writeDifference(TerrainOutput target, Window window) throws IOException {
        pair.writeDifference(target, window);
    }

    /**
     * Balance over full projected cell footprints, including those centred on point samples.
     * @param verticalEpsg common vertical EPSG code
     * @param thresholdMetres absolute exclusion threshold in metres
     * @param validCells count of jointly valid cells, including small and zero changes
     * @param missingCells count of cells missing either or both heights
     * @param validAreaM2 jointly valid area in square metres
     * @param missingAreaM2 excluded missing area in square metres
     * @param cutM3 nonnegative removed volume in cubic metres
     * @param fillM3 nonnegative added volume in cubic metres
     * @param netM3 independently summed signed volume in cubic metres, positive for net fill
     */
    public record CutFill(int verticalEpsg, double thresholdMetres, long validCells, long missingCells,
            double validAreaM2, double missingAreaM2, double cutM3, double fillM3, double netM3) {}

    /**
     * Includes all changes (zero threshold).
     * @param window shared source window
     * @return balance at full resolution
     * @throws IOException for read errors or interruption
     */
    public CutFill cutFill(Window window) throws IOException {
        return cutFill(window, 0);
    }

    /**
     * Visits the window once in bounded blocks. Only absolute changes strictly above the
     * threshold contribute their full signed volume. The threshold never reduces valid area.
     * @param window shared source window
     * @param thresholdMetres finite, nonnegative exclusion threshold in metres
     * @return balance at full resolution
     * @throws IOException for read errors or interruption
     */
    public CutFill cutFill(Window window, double thresholdMetres) throws IOException {
        if (!Double.isFinite(thresholdMetres) || thresholdMetres < 0) {
            throw new IllegalArgumentException("Threshold must be finite and nonnegative in metres");
        }
        pair.checkWindow(window);
        double area = pair.cellArea();
        long valid = 0;
        Sum cut = new Sum(), fill = new Sum(), net = new Sum();
        for (int y = window.row(); y < window.bottom();) {
            int h = Math.min(256, window.bottom() - y);
            for (int x = window.column(); x < window.right();) {
                int w = Math.min(256, window.right() - x);
                for (double delta : difference(new Window(x, y, w, h)).doubles()) {
                    if (Double.isNaN(delta)) continue;
                    valid++;
                    if (Math.abs(delta) <= thresholdMetres) continue;
                    double volume = finite(delta * area);
                    if (volume < 0) cut.add(-volume);
                    else fill.add(volume);
                    net.add(volume);
                }
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Balance interrupted");
                x += w;
            }
            y += h;
        }
        long missing = (long) window.width() * window.height() - valid;
        return new CutFill(pair.verticalEpsg, thresholdMetres + 0.0, valid, missing,
                finite(valid * area), finite(missing * area), cut.value(), fill.value(), net.value());
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Area or volume overflow");
        return value;
    }

    // Neumaier compensation retains small residuals even when large cut and fill cancel.
    private static final class Sum {
        private double sum, correction;

        void add(double value) {
            double next = finite(sum + value);
            correction += Math.abs(sum) >= Math.abs(value) ? (sum - next) + value : (value - next) + sum;
            sum = next;
        }

        double value() {
            return finite(sum + correction) + 0.0;
        }
    }
}
