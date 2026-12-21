package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.raster.RasterGrid.Window;
import java.io.IOException;

/** Bilinear support in a shared rectangle or one moving block per reader. */
final class Surface {
    private final Elevation dem;
    private Window window;
    private Elevation.Block block;

    Surface(Elevation dem) {
        this.dem = dem;
    }

    Surface(Elevation dem, Window window) throws IOException {
        this.dem = null;
        this.window = window;
        block = dem.read(window);
    }

    private int index(int col, int row, boolean east, boolean south) throws IOException {
        if (window == null || col < window.column() || row < window.row()
                || col + (east ? 1 : 0) >= window.right() || row + (south ? 1 : 0) >= window.bottom()) {
            if (dem == null) throw new IllegalStateException("Sight ray left the shared window");
            int west = col / 256 * 256, north = row / 256 * 256;
            window = new Window(west, north, Math.min(257, dem.grid.width() - west), Math.min(257, dem.grid.height() - north));
            block = dem.read(window);
        }
        return (row - window.row()) * window.width() + col - window.column();
    }

    double at(double x, double y) throws IOException {
        return sample((int) x, (int) y, x - (int) x, y - (int) y);
    }

    double sample(int col, int row, double u, double v) throws IOException {
        int i = index(col, row, u != 0, v != 0);
        double upper = across(i, u);
        return v == 0 ? upper : mix(upper, across(i + window.width(), u), v);
    }

    // Coefficient of u*v on the open rectangle. All four supports are required.
    double mixed(int col, int row) throws IOException {
        int i = index(col, row, true, true);
        int j = i + window.width();
        return (block.sample(j + 1) - block.sample(j)) - (block.sample(i + 1) - block.sample(i));
    }

    private double across(int i, double u) {
        double left = block.sample(i);
        return u == 0 ? left : mix(left, block.sample(i + 1), u);
    }

    private static double mix(double a, double b, double t) {
        if (Double.isNaN(a) || Double.isNaN(b)) return Double.NaN;
        if (a == b) return a;
        return finite((1 - t) * a + t * b);
    }
}
