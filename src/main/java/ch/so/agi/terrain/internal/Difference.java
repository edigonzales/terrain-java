package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;

/** Two coincident grids. No neighbourhood or resampling is involved. */
public final class Difference extends Calculation {
    private final Elevation old, current;
    public final int verticalEpsg;

    public Difference(ElevationBand a, ElevationBand b, Integer explicit) throws IOException {
        var catalog = CrsCatalog.load();
        old = input("old", a, catalog);
        current = input("new", b, catalog);
        if (old.crs.compare(current.crs).horizontal() != CrsCatalog.Compatibility.MATCH) {
            throw mismatch("horizontal EPSG", old.crs.horizontal().orElseThrow().epsg(),
                    current.crs.horizontal().orElseThrow().epsg());
        }
        if (old.metadata.rasterType() != current.metadata.rasterType()) {
            throw mismatch("pixel convention", old.metadata.rasterType(), current.metadata.rasterType());
        }
        var x = old.grid.reference();
        var y = current.grid.reference();
        if (old.grid.width() != current.grid.width() || old.grid.height() != current.grid.height()
                || x.west() != y.west() || x.north() != y.north()
                || x.stepX() != y.stepX() || x.stepY() != y.stepY()) {
            throw mismatch("grid", geometry(old), geometry(current));
        }
        int first = vertical("old", old, explicit);
        int second = vertical("new", current, explicit);
        if (first != second) throw mismatch("vertical EPSG", first, second);
        var definition = catalog.resolve(first)
                .filter(d -> d.kind() == CrsCatalog.Kind.VERTICAL && d.axes().equals(List.of("up")))
                .orElseThrow(() -> new IllegalArgumentException("Expected a known upward vertical EPSG, found " + first));
        Elevation.requireMetres("Vertical CRS", definition.unit());
        verticalEpsg = first;
    }

    private static Elevation input(String name, ElevationBand band, CrsCatalog catalog) {
        try {
            var input = new Elevation(band, catalog);
            var ref = input.grid.reference();
            var selected = input.metadata.bands().get(band.band());
            // Some single-band GeoTIFFs store the height conversion only in the grid Z mapping.
            if (input.metadata.bandCount() == 1 && selected.scale().isEmpty() && selected.offset().isEmpty()
                    && (ref.offsetZ() != 0 || ref.scaleZ() != 0 && ref.scaleZ() != 1)) {
                throw new IllegalArgumentException("Ambiguous grid Z mapping (scale " + ref.scaleZ()
                        + ", offset " + ref.offsetZ() + "). Supply heights in metres or explicit band scale and offset");
            }
            return input;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
        }
    }

    private static IllegalArgumentException mismatch(String field, Object a, Object b) {
        return new IllegalArgumentException("Different " + field + ": old " + a + ", new " + b);
    }

    private static String geometry(Elevation input) {
        var g = input.grid;
        var r = g.reference();
        return g.width() + "x" + g.height() + " at " + r.west() + "," + r.north()
                + " with steps " + r.stepX() + "," + r.stepY();
    }

    private static int vertical(String name, Elevation input, Integer explicit) {
        if (input.crs.verticalDeclared()) {
            int code = input.crs.vertical().orElseThrow().epsg();
            if (explicit != null && explicit != code) {
                throw new IllegalArgumentException(name + " vertical EPSG " + code + " conflicts with " + explicit);
            }
            return code;
        }
        var keys = input.metadata.geoKeys();
        if (keys.entries().containsKey(4098)) {
            throw new IllegalArgumentException(name + ": unresolved vertical datum without vertical CRS");
        }
        if (explicit == null) {
            throw new IllegalArgumentException(name + ": missing vertical CRS, confirm the common --vertical-epsg");
        }
        return explicit;
    }

    public void checkWindow(Window window) {
        old.checkWindow(window);
    }

    public double cellArea() {
        var r = old.grid.reference();
        double area = finite(r.stepX() * -r.stepY());
        if (area <= 0) throw new IllegalArgumentException("Cell area must be positive");
        return area;
    }

    public RasterSamples difference(Window window) throws IOException {
        checkWindow(window);
        return compute(window, null, 1);
    }

    public void writeDifference(TerrainOutput target, Window window) throws IOException {
        checkWindow(window);
        write(target, window);
    }

    @Override RasterMetadata outputMetadata(Window window, double marker) throws IOException {
        return RasterMetadata.numeric(old.horizontal(window), SampleType.Float64, OptionalDouble.of(marker),
                Operation.bands("m", "elevation_difference"));
    }

    @Override RasterSamples calculate(Window window, ExecutorService pool, int workers)
            throws IOException, InterruptedException {
        long cells = (long) window.width() * window.height();
        int bytes = old.bytesPerCell() + current.bytesPerCell() + Double.BYTES;
        if (cells > Integer.MAX_VALUE - 8 || cells > Runtime.getRuntime().maxMemory() / 2 / bytes) {
            throw new IllegalArgumentException("Paired input exceeds heap budget, reduce window or tile size");
        }
        var a = old.read(window);
        var b = current.read(window);
        var delta = new RasterSamples(SampleType.Float64, (int) cells);
        double[] values = delta.doubles();
        rows(pool, Math.min(workers, window.height()), 0, window.height(), (from, to) -> {
            for (int y = from; y < to; y++) {
                checkInterrupted();
                int end = (y + 1) * window.width();
                for (int i = y * window.width(); i < end; i++) {
                    values[i] = a.valid(i) && b.valid(i) ? finite(b.metres(i) - a.metres(i)) : Double.NaN;
                }
            }
        });
        return delta;
    }
}
