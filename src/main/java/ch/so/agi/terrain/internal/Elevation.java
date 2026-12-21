package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

/** One selected height band, including its physical units and horizontal grid. */
final class Elevation {
    private final RasterSource dem;
    private final int bandIndex;
    final RasterMetadata metadata;
    final RasterGrid grid;
    final CrsCatalog.Identity crs;
    private final double scale, offset;

    Elevation(ElevationBand input, CrsCatalog catalog) {
        dem = input.source();
        bandIndex = input.band();
        metadata = dem.metadata();
        grid = RasterGrid.from(metadata);
        var band = metadata.bands().get(bandIndex);
        checkNumericBand(metadata, bandIndex);
        crs = projected(metadata, catalog);
        if (crs.verticalDeclared()) {
            var vertical = crs.vertical().orElseThrow(() ->
                    new IllegalArgumentException("Cannot establish the declared vertical CRS unit, GeoKey 4096 = "
                            + metadata.geoKeys().shortValue(4096).orElseThrow()));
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

    static void checkNumericBand(RasterMetadata metadata, int bandIndex) {
        var band = metadata.bands().get(bandIndex);
        // TIFF can declare RGB and alpha even when per-band colour roles are absent.
        if (metadata.photometricInterpretation() == 2 && bandIndex < 3
                || bandIndex == 3 && metadata.alpha() != RasterMetadata.Alpha.NONE) {
            throw new IllegalArgumentException("Band " + bandIndex + " is a colour or alpha channel");
        }
        var role = band.colorInterpretation().orElse("Undefined");
        if (!role.equals("Gray") && !role.equals("Undefined")) {
            throw new IllegalArgumentException("Expected a numeric band, found " + role);
        }
    }

    static CrsCatalog.Identity projected(RasterMetadata metadata, CrsCatalog catalog) {
        var crs = catalog.identify(metadata.geoKeys());
        var horizontal = crs.horizontal().filter(def -> def.kind() == CrsCatalog.Kind.PROJECTED)
                .orElseThrow(() -> new IllegalArgumentException("Expected a known projected CRS"));
        requireMetres("Horizontal CRS", horizontal.unit());
        return crs;
    }

    static void checkInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Terrain calculation interrupted");
    }

    // A 257 by 257 Float64 band and mask, including replacement.
    static final long BLOCK_BUDGET = 2L * 1024 * 1024;

    static long resultBudget() {
        return Runtime.getRuntime().maxMemory() / 2 - BLOCK_BUDGET;
    }

    static Elevation survey(String name, ElevationBand band, CrsCatalog catalog) {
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

    int vertical(String name, Integer explicit) {
        if (crs.verticalDeclared()) {
            int code = crs.vertical().orElseThrow().epsg();
            if (explicit != null && explicit != code) {
                throw new IllegalArgumentException(name + " vertical EPSG " + code + " conflicts with " + explicit);
            }
            return code;
        }
        var keys = metadata.geoKeys();
        if (keys.entries().containsKey(4098)) {
            throw new IllegalArgumentException(name + ": unresolved vertical datum without vertical CRS");
        }
        if (explicit == null) {
            throw new IllegalArgumentException(name + ": missing vertical CRS, confirm the common --vertical-epsg");
        }
        return explicit;
    }

    static void checkVertical(CrsCatalog catalog, int code) {
        var definition = catalog.resolve(code)
                .filter(d -> d.kind() == CrsCatalog.Kind.VERTICAL && d.axes().equals(List.of("up")))
                .orElseThrow(() -> new IllegalArgumentException("Expected a known upward vertical EPSG, found " + code));
        requireMetres("Vertical CRS", definition.unit());
    }

    static void requireMetres(String field, String unit) {
        switch (unit.strip().toLowerCase(Locale.ROOT)) {
            case "m", "metre", "metres", "meter", "meters" -> { }
            default -> throw new IllegalArgumentException(field + " must use metres, found " + unit);
        }
    }

    void checkWindow(Window window) {
        if (window.right() > grid.width() || window.bottom() > grid.height()) {
            throw new IllegalArgumentException("Window exceeds the elevation raster");
        }
    }

    int bytesPerCell() {
        return metadata.sampleType().bytes() + (dem.hasMask() ? 1 : 0);
    }

    Block read(Window window) throws IOException {
        int x = window.column(), y = window.row(), w = window.width(), h = window.height();
        var raw = dem.readBand(bandIndex, x, y, w, h);
        return new Block(raw, dem.hasMask() ? dem.readMask(x, y, w, h) : null);
    }

    final class Block {
        private final RasterSamples raw;
        private final byte[] mask;

        Block(RasterSamples raw, byte[] mask) {
            this.raw = raw;
            this.mask = mask;
        }

        boolean valid(int i) {
            return (mask == null || mask[i] != 0) && metadata.isValidSample(raw.value(i));
        }

        double metres(int i) {
            return Operation.finite(raw.value(i) * scale + offset);
        }

        double sample(int i) {
            return valid(i) ? metres(i) : Double.NaN;
        }
    }

    RasterGrid horizontal(Window window) throws IOException {
        return horizontal(grid, window, crs.horizontal().orElseThrow().epsg());
    }

    static RasterGrid horizontal(RasterGrid grid, Window window, int epsg) throws IOException {
        var keys = GeoKeys.projected(epsg, OptionalInt.empty());
        if (grid.geoKeys().shortValue(GeoKeys.RASTER).orElse(1) == 2) {
            // projected() creates inline PixelIsArea keys. Preserve point sampling.
            short[] directory = keys.sortedDirectoryValues();
            for (int i = 4; i < directory.length; i += 4) {
                if (directory[i] == GeoKeys.RASTER) directory[i + 3] = 2;
            }
            keys = GeoKeys.of(directory, keys.parameterValues(), keys.asciiValues());
        }
        return RasterGrid.of(window.width(), window.height(),
                grid.edgeX(window.column()), grid.edgeY(window.row()),
                grid.reference().stepX(), grid.reference().stepY(), keys);
    }
}
