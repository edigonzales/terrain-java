package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.measurement.Measurement.*;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.List;

/** Each centre rectangle belongs to the block containing its north-west vertex. */
public final class Mesh {
    private final CrsCatalog catalog;
    private final Elevation dem;
    private final Window window;
    private final int size;
    private final double dx, dy, area;
    private final long rectangles;

    public Mesh(ElevationBand band, Window window) throws IOException {
        this(band, window, 256);
    }

    Mesh(ElevationBand band, Window window, int size) throws IOException {
        catalog = CrsCatalog.load();
        dem = Elevation.survey("DEM", band, catalog);
        dem.checkWindow(window);
        if (window.width() < 2 || window.height() < 2) {
            throw new IllegalArgumentException("Expected at least 2 by 2 centres in --window or --bounds");
        }
        this.window = window;
        this.size = size;
        dx = dem.grid.reference().stepX();
        dy = -dem.grid.reference().stepY();
        area = finite(dx * dy);
        if (area / 4 <= 0) throw new IllegalArgumentException("Triangle area must be positive");
        rectangles = (long) (window.width() - 1) * (window.height() - 1);
        finite(rectangles * area);
    }

    private interface Rectangle {
        void accept(int col, int row, double nw, double ne, double se, double sw, double mid)
                throws InterruptedIOException;
    }

    private long visit(Rectangle action) throws IOException {
        long valid = 0;
        for (int y = window.row(); y < window.bottom() - 1;) {
            int h = Math.min(size, window.bottom() - 1 - y);
            for (int x = window.column(); x < window.right() - 1;) {
                Elevation.checkInterrupted();
                int w = Math.min(size, window.right() - 1 - x);
                var block = dem.read(new Window(x, y, w + 1, h + 1));
                for (int j = 0; j < h; j++) {
                    Elevation.checkInterrupted();
                    int i = j * (w + 1);
                    double ne = block.sample(i), se = block.sample(i + w + 1);
                    for (int k = 0; k < w; k++) {
                        double nw = ne, sw = se;
                        ne = block.sample(++i);
                        se = block.sample(i + w + 1);
                        if (Double.isNaN(nw) || Double.isNaN(ne) || Double.isNaN(se) || Double.isNaN(sw)) continue;
                        double mid = finite(((nw + se) + (ne + sw)) / 4);
                        action.accept(x + k, y + j, nw, ne, se, sw, mid);
                        valid++;
                    }
                }
                x += w;
            }
            y += h;
        }
        Elevation.checkInterrupted();
        return valid;
    }

    public Area surfaceArea() throws IOException {
        var sum = new CompensatedSum();
        long valid = visit((x, y, nw, ne, se, sw, mid) -> {
            sum.add(surface(nw, ne, mid, dx, dy));
            sum.add(surface(ne, se, mid, dy, dx));
            sum.add(surface(se, sw, mid, dx, dy));
            sum.add(surface(sw, nw, mid, dy, dx));
        });
        return new Area(valid * area, (rectangles - valid) * area, sum.value());
    }

    // Half the cross product norm in local axes along and perpendicular to the base.
    private double surface(double a, double b, double mid, double width, double height) {
        double rise = b - a;
        return 0.5 * Math.hypot(area / 2, Math.hypot(rise * (height / 2), width * ((mid - a) - rise / 2)));
    }

    public Volume volume(Plane plane, Integer explicit) throws IOException {
        if (plane == null) throw new IllegalArgumentException("Missing reference plane");
        int code = dem.vertical("DEM", explicit);
        Elevation.checkVertical(catalog, code);
        var sum = new CompensatedSum();
        long valid = visit((x, y, nw, ne, se, sw, mid) -> {
            double west = dem.grid.centerX(x) - plane.x(), east = dem.grid.centerX(x + 1) - plane.x();
            double north = dem.grid.centerY(y) - plane.y(), south = dem.grid.centerY(y + 1) - plane.y();
            double a = finite(nw - reference(plane, west, north));
            double b = finite(ne - reference(plane, east, north));
            double c = finite(se - reference(plane, east, south));
            double d = finite(sw - reference(plane, west, south));
            double m = finite(mid - reference(plane, (west + east) / 2, (north + south) / 2));
            sum.add(positive(a, b, m));
            sum.add(positive(b, c, m));
            sum.add(positive(c, d, m));
            sum.add(positive(d, a, m));
        });
        return new Volume(code, valid * area, (rectangles - valid) * area, sum.value());
    }

    private static double reference(Plane p, double x, double y) {
        return Math.fma(p.northSlope(), y, Math.fma(p.eastSlope(), x, p.z()));
    }

    private double positive(double a, double b, double c) {
        if (a <= 0 && b <= 0 && c <= 0) return 0;
        double triangle = area / 4;
        if (a >= 0 && b >= 0 && c >= 0) return triangle * ((a + b + c) / 3);
        if ((a > 0) == (b > 0)) return clipped(c, a, b);
        if ((a > 0) == (c > 0)) return clipped(b, c, a);
        return clipped(a, b, c);
    }

    // a is the isolated vertex. Fractions along the two cut edges give the areas.
    private double clipped(double a, double b, double c) {
        double triangle = area / 4;
        if (a > 0) return triangle * (a / finite(a - b)) * (a / finite(a - c)) * (a / 3);
        // Quadrilateral: join b to the zero crossing on c-a.
        double bc = c / finite(c - a);
        double tip = (b / finite(b - a)) * (-a / (c - a));
        return triangle * (bc * ((b + c) / 3) + tip * (b / 3));
    }

    public List<Contour> contours(double interval, double base) throws IOException {
        var lines = new Contours(dem.grid, interval, base);
        visit(lines::rectangle);
        return lines.trace();
    }
}
