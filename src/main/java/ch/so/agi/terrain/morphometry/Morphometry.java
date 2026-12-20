package ch.so.agi.terrain.morphometry;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.Operation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Local derivatives of a north-up projected metre grid. The selected height band
 * must be in metres after applying scale and offset. Missing units imply metres.
 * Keep the source open and unchanged until return. A source alone selects band 0.
 * Results are caller-owned Float64 samples in row-major, pixel-interleaved order.
 * Gradient methods default to Zevenbergen–Thorne, strict edges and a vertical factor of 1.
 * Missing required samples give NaN in memory and by default on disk. Windows limit output only. Writers create a
 * new GeoTIFF in bounded tiles, preserving horizontal CRS and pixel convention.
 * Invalid inputs or numerical overflow raise IllegalArgumentException.
 */
public final class Morphometry {
    private Morphometry() {}

    private static void requireNearest(TerrainOutput target) {
        if (target.writer().overview() != RasterWriter.Overview.NEAREST) {
            throw new IllegalArgumentException("Aspect and normals require nearest overviews");
        }
    }

    /**
     * A zero-based selection. The caller owns the source.
     * @param source open raster
     * @param band zero-based elevation index
     */
    public record ElevationBand(RasterSource source, int band) {
        /**
         * Checks the index against the supplied source.
         * @param source open raster
         * @param band zero-based elevation index
         */
        public ElevationBand {
            if (band < 0 || band >= source.metadata().bandCount()) {
                throw new IllegalArgumentException("Band index outside raster: " + band);
            }
        }
    }

    /** Central differences (four neighbours) or weighted differences (eight). */
    public enum GradientMethod {
        /** Central differences using direct neighbours. */
        ZEVENBERGEN_THORNE,
        /** Parallel differences weighted 1, 2, 1. */
        HORN
    }

    /** Vertical angle or rise per hundred horizontal units. */
    public enum SlopeUnit {
        /** Angle in degrees. */
        DEGREE,
        /** Rise per hundred horizontal units. */
        PERCENT
    }

    /** Require real neighbours or linearly extend the outer edge by one cell. Never fill gaps. */
    public enum Edges {
        /** Return NaN for incomplete neighbourhoods. */
        STRICT,
        /** Continue the outer edge linearly by one cell, leaving internal gaps intact. */
        EXTRAPOLATE
    }

    /** Root sum of squares or mean absolute difference from the centre. */
    public enum TriMethod {
        /** Root of the sum of squared height differences. */
        RILEY,
        /** Mean absolute height difference. */
        WILSON;

        /** Used when the caller omits the TRI method. */
        public static final TriMethod DEFAULT = RILEY;
    }

    /** Include cell centres up to the radius or half side length in metres. */
    public enum Shape {
        /** Include centres within the given distance. */
        CIRCLE,
        /** Use the radius as half the side length. */
        SQUARE;

        /** Used when the caller omits the shape for a given radius. */
        public static final Shape DEFAULT = CIRCLE;
    }

    /**
     * Slope settings. The positive vertical exaggeration multiplies the metric gradient once.
     * @param method gradient method
     * @param unit output slope unit
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     */
    public record SlopeOptions(GradientMethod method, SlopeUnit unit, double zFactor, Edges edges) {
        /** Central differences, degrees, original heights and strict edges. */
        public static final SlopeOptions DEFAULT =
                new SlopeOptions(GradientMethod.ZEVENBERGEN_THORNE, SlopeUnit.DEGREE, 1, Edges.STRICT);

        private static SlopeOptions withMethod(GradientMethod method) {
            return new SlopeOptions(method, DEFAULT.unit, DEFAULT.zFactor, DEFAULT.edges);
        }

        /**
         * Checks all settings before reading any pixels.
         * @param method gradient method
         * @param unit output slope unit
         * @param zFactor finite positive vertical exaggeration
         * @param edges source boundary rule
         */
        public SlopeOptions {
            Objects.requireNonNull(method);
            Objects.requireNonNull(unit);
            Objects.requireNonNull(edges);
            Operation.requirePositive(zFactor, "Z factor");
        }
    }

    /**
     * Slope in degrees from central differences.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(RasterSource dem, Window window) throws IOException {
        return slope(new ElevationBand(dem, 0), window);
    }

    /**
     * Write slope in degrees from central differences.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(RasterSource dem, Window window, Path target) throws IOException {
        writeSlope(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Slope in degrees from central differences.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(ElevationBand dem, Window window) throws IOException {
        return slope(dem, window, SlopeOptions.DEFAULT);
    }

    /**
     * Write slope in degrees from central differences.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(ElevationBand dem, Window window, Path target) throws IOException {
        writeSlope(dem, window, SlopeOptions.DEFAULT, target);
    }

    /**
     * Slope in degrees using the selected method and strict edges.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(RasterSource dem, Window window, GradientMethod method) throws IOException {
        return slope(new ElevationBand(dem, 0), window, method);
    }

    /**
     * Write slope in degrees using the selected method and strict edges.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(RasterSource dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeSlope(new ElevationBand(dem, 0), window, method, target);
    }

    /**
     * Slope in degrees using the selected method and strict edges.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(ElevationBand dem, Window window, GradientMethod method) throws IOException {
        return slope(dem, window, SlopeOptions.withMethod(method));
    }

    /**
     * Write slope in degrees using the selected method and strict edges.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(ElevationBand dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeSlope(dem, window, SlopeOptions.withMethod(method), target);
    }

    /**
     * Slope in the selected unit using the supplied gradient, vertical factor and edge rule.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param options slope settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(RasterSource dem, Window window, SlopeOptions options) throws IOException {
        return slope(new ElevationBand(dem, 0), window, options);
    }

    /**
     * Write slope in the selected unit using the supplied gradient, vertical factor and edge rule.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param options slope settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(RasterSource dem, Window window,
            SlopeOptions options, Path target) throws IOException {
        writeSlope(new ElevationBand(dem, 0), window, options, target);
    }

    /**
     * Slope in the selected unit using the supplied gradient, vertical factor and edge rule.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options slope settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slope(ElevationBand dem, Window window, SlopeOptions options) throws IOException {
        return Operation.slope(options).compute(dem, window);
    }

    /**
     * Write slope in the selected unit using the supplied gradient, vertical factor and edge rule.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options slope settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(ElevationBand dem, Window window,
            SlopeOptions options, Path target) throws IOException {
        writeSlope(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * Write slope in the selected unit using the supplied gradient, vertical factor and edge rule.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options slope settings
     * @throws IOException if reading or writing fails
     */
    public static void writeSlope(TerrainOutput target, ElevationBand dem, Window window,
            SlopeOptions options) throws IOException {
        Operation.slope(options).write(dem, window, target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(RasterSource dem, Window window) throws IOException {
        return aspect(new ElevationBand(dem, 0), window);
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(RasterSource dem, Window window, Path target) throws IOException {
        writeAspect(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(ElevationBand dem, Window window) throws IOException {
        return aspect(dem, window, SlopeOptions.DEFAULT.method());
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(ElevationBand dem, Window window, Path target) throws IOException {
        writeAspect(dem, window, SlopeOptions.DEFAULT.method(), target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(RasterSource dem, Window window, GradientMethod method) throws IOException {
        return aspect(new ElevationBand(dem, 0), window, method);
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(RasterSource dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeAspect(new ElevationBand(dem, 0), window, method, target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(ElevationBand dem, Window window, GradientMethod method) throws IOException {
        return aspect(dem, window, method, SlopeOptions.DEFAULT.edges());
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(ElevationBand dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeAspect(dem, window, method, SlopeOptions.DEFAULT.edges(), target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param edges source boundary rule
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(RasterSource dem, Window window,
            GradientMethod method, Edges edges) throws IOException {
        return aspect(new ElevationBand(dem, 0), window, method, edges);
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param edges source boundary rule
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(RasterSource dem, Window window,
            GradientMethod method, Edges edges, Path target) throws IOException {
        writeAspect(new ElevationBand(dem, 0), window, method, edges, target);
    }

    /**
     * Downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param edges source boundary rule
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples aspect(ElevationBand dem, Window window,
            GradientMethod method, Edges edges) throws IOException {
        return Operation.aspect(method, edges).compute(dem, window);
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param edges source boundary rule
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(ElevationBand dem, Window window,
            GradientMethod method, Edges edges, Path target) throws IOException {
        writeAspect(TerrainOutput.file(target), dem, window, method, edges);
    }

    /**
     * Write downhill azimuth clockwise from grid north in [0, 360) degrees, NaN on flats.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param edges source boundary rule
     * @throws IOException if reading or writing fails
     */
    public static void writeAspect(TerrainOutput target, ElevationBand dem, Window window,
            GradientMethod method, Edges edges) throws IOException {
        requireNearest(target);
        Operation.aspect(method, edges).write(dem, window, target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(RasterSource dem, Window window) throws IOException {
        return normals(new ElevationBand(dem, 0), window);
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(RasterSource dem, Window window, Path target) throws IOException {
        writeNormals(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(ElevationBand dem, Window window) throws IOException {
        return normals(dem, window, SlopeOptions.DEFAULT.method());
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(ElevationBand dem, Window window, Path target) throws IOException {
        writeNormals(dem, window, SlopeOptions.DEFAULT.method(), target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(RasterSource dem, Window window, GradientMethod method) throws IOException {
        return normals(new ElevationBand(dem, 0), window, method);
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(RasterSource dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeNormals(new ElevationBand(dem, 0), window, method, target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(ElevationBand dem, Window window, GradientMethod method) throws IOException {
        return normals(dem, window, method, SlopeOptions.DEFAULT.zFactor(), SlopeOptions.DEFAULT.edges());
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(ElevationBand dem, Window window,
            GradientMethod method, Path target) throws IOException {
        writeNormals(dem, window, method, SlopeOptions.DEFAULT.zFactor(), SlopeOptions.DEFAULT.edges(), target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(RasterSource dem, Window window,
            GradientMethod method, double zFactor, Edges edges) throws IOException {
        return normals(new ElevationBand(dem, 0), window, method, zFactor, edges);
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method gradient method
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(RasterSource dem, Window window,
            GradientMethod method, double zFactor, Edges edges, Path target) throws IOException {
        writeNormals(new ElevationBand(dem, 0), window, method, zFactor, edges, target);
    }

    /**
     * Upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     * @return interleaved east, north and up components
     * @throws IOException if reading fails
     */
    public static RasterSamples normals(ElevationBand dem, Window window,
            GradientMethod method, double zFactor, Edges edges) throws IOException {
        return Operation.normals(method, zFactor, edges).compute(dem, window);
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(ElevationBand dem, Window window,
            GradientMethod method, double zFactor, Edges edges, Path target) throws IOException {
        writeNormals(TerrainOutput.file(target), dem, window, method, zFactor, edges);
    }

    /**
     * Write upward unit normals in east, north, up order.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method gradient method
     * @param zFactor finite positive vertical exaggeration
     * @param edges source boundary rule
     * @throws IOException if reading or writing fails
     */
    public static void writeNormals(TerrainOutput target, ElevationBand dem, Window window,
            GradientMethod method, double zFactor, Edges edges) throws IOException {
        requireNearest(target);
        Operation.normals(method, zFactor, edges).write(dem, window, target);
    }

    /**
     * Vertical profile curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples profileCurvature(RasterSource dem, Window window) throws IOException {
        return profileCurvature(new ElevationBand(dem, 0), window);
    }

    /**
     * Write vertical profile curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeProfileCurvature(RasterSource dem, Window window, Path target) throws IOException {
        writeProfileCurvature(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Vertical profile curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples profileCurvature(ElevationBand dem, Window window) throws IOException {
        return Operation.profileCurvature().compute(dem, window);
    }

    /**
     * Write vertical profile curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeProfileCurvature(ElevationBand dem, Window window, Path target) throws IOException {
        writeProfileCurvature(TerrainOutput.file(target), dem, window);
    }

    /**
     * Write vertical profile curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @throws IOException if reading or writing fails
     */
    public static void writeProfileCurvature(TerrainOutput target, ElevationBand dem, Window window) throws IOException {
        Operation.profileCurvature().write(dem, window, target);
    }

    /**
     * Horizontal contour curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples planCurvature(RasterSource dem, Window window) throws IOException {
        return planCurvature(new ElevationBand(dem, 0), window);
    }

    /**
     * Write horizontal contour curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePlanCurvature(RasterSource dem, Window window, Path target) throws IOException {
        writePlanCurvature(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Horizontal contour curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples planCurvature(ElevationBand dem, Window window) throws IOException {
        return Operation.planCurvature().compute(dem, window);
    }

    /**
     * Write horizontal contour curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePlanCurvature(ElevationBand dem, Window window, Path target) throws IOException {
        writePlanCurvature(TerrainOutput.file(target), dem, window);
    }

    /**
     * Write horizontal contour curvature in inverse metres, positive on convex slopes, NaN on flats.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @throws IOException if reading or writing fails
     */
    public static void writePlanCurvature(TerrainOutput target, ElevationBand dem, Window window) throws IOException {
        Operation.planCurvature().write(dem, window, target);
    }

    /**
     * Riley terrain ruggedness in metres over eight neighbours.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tri(RasterSource dem, Window window) throws IOException {
        return tri(new ElevationBand(dem, 0), window);
    }

    /**
     * Write Riley terrain ruggedness in metres over eight neighbours.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTri(RasterSource dem, Window window, Path target) throws IOException {
        writeTri(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Riley terrain ruggedness in metres over eight neighbours.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tri(ElevationBand dem, Window window) throws IOException {
        return tri(dem, window, TriMethod.DEFAULT);
    }

    /**
     * Write Riley terrain ruggedness in metres over eight neighbours.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTri(ElevationBand dem, Window window, Path target) throws IOException {
        writeTri(dem, window, TriMethod.DEFAULT, target);
    }

    /**
     * Terrain ruggedness in metres over eight neighbours.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method ruggedness measure
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tri(RasterSource dem, Window window, TriMethod method) throws IOException {
        return tri(new ElevationBand(dem, 0), window, method);
    }

    /**
     * Write terrain ruggedness in metres over eight neighbours.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param method ruggedness measure
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTri(RasterSource dem, Window window, TriMethod method, Path target) throws IOException {
        writeTri(new ElevationBand(dem, 0), window, method, target);
    }

    /**
     * Terrain ruggedness in metres over eight neighbours.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method ruggedness measure
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tri(ElevationBand dem, Window window, TriMethod method) throws IOException {
        return Operation.tri(method).compute(dem, window);
    }

    /**
     * Write terrain ruggedness in metres over eight neighbours.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method ruggedness measure
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTri(ElevationBand dem, Window window, TriMethod method, Path target) throws IOException {
        writeTri(TerrainOutput.file(target), dem, window, method);
    }

    /**
     * Write terrain ruggedness in metres over eight neighbours.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param method ruggedness measure
     * @throws IOException if reading or writing fails
     */
    public static void writeTri(TerrainOutput target, ElevationBand dem, Window window, TriMethod method) throws IOException {
        Operation.tri(method).write(dem, window, target);
    }

    /**
     * Height minus the mean of eight neighbours in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(RasterSource dem, Window window) throws IOException {
        return tpi(new ElevationBand(dem, 0), window);
    }

    /**
     * Write height minus the mean of eight neighbours in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(RasterSource dem, Window window, Path target) throws IOException {
        writeTpi(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Height minus the mean of eight neighbours in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(ElevationBand dem, Window window) throws IOException {
        return Operation.tpi().compute(dem, window);
    }

    /**
     * Write height minus the mean of eight neighbours in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(ElevationBand dem, Window window, Path target) throws IOException {
        writeTpi(TerrainOutput.file(target), dem, window);
    }

    /**
     * Write height minus the mean of eight neighbours in metres.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(TerrainOutput target, ElevationBand dem, Window window) throws IOException {
        Operation.tpi().write(dem, window, target);
    }

    /**
     * Height above the circular neighbourhood mean in metres, excluding the centre.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(RasterSource dem, Window window, double radiusMetres) throws IOException {
        return tpi(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Write height above the circular neighbourhood mean in metres, excluding the centre.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeTpi(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Height above the circular neighbourhood mean in metres, excluding the centre.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(ElevationBand dem, Window window, double radiusMetres) throws IOException {
        return tpi(dem, window, radiusMetres, Shape.DEFAULT);
    }

    /**
     * Write height above the circular neighbourhood mean in metres, excluding the centre.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeTpi(dem, window, radiusMetres, Shape.DEFAULT, target);
    }

    /**
     * Height above the chosen neighbourhood mean in metres, excluding the centre.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param shape neighbourhood shape
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(RasterSource dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        return tpi(new ElevationBand(dem, 0), window, radiusMetres, shape);
    }

    /**
     * Write height above the chosen neighbourhood mean in metres, excluding the centre.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param shape neighbourhood shape
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(RasterSource dem, Window window,
            double radiusMetres, Shape shape, Path target) throws IOException {
        writeTpi(new ElevationBand(dem, 0), window, radiusMetres, shape, target);
    }

    /**
     * Height above the chosen neighbourhood mean in metres, excluding the centre.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param shape neighbourhood shape
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples tpi(ElevationBand dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        return Operation.tpi(radiusMetres, shape).compute(dem, window);
    }

    /**
     * Write height above the chosen neighbourhood mean in metres, excluding the centre.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param shape neighbourhood shape
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(ElevationBand dem, Window window,
            double radiusMetres, Shape shape, Path target) throws IOException {
        writeTpi(TerrainOutput.file(target), dem, window, radiusMetres, shape);
    }

    /**
     * Write height above the chosen neighbourhood mean in metres, excluding the centre.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres positive finite radius reaching at least one neighbour
     * @param shape neighbourhood shape
     * @throws IOException if reading or writing fails
     */
    public static void writeTpi(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        Operation.tpi(radiusMetres, shape).write(dem, window, target);
    }

    /**
     * Maximum absolute difference from the eight neighbours in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples roughness(RasterSource dem, Window window) throws IOException {
        return roughness(new ElevationBand(dem, 0), window);
    }

    /**
     * Write maximum absolute difference from the eight neighbours in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeRoughness(RasterSource dem, Window window, Path target) throws IOException {
        writeRoughness(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Maximum absolute difference from the eight neighbours in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples roughness(ElevationBand dem, Window window) throws IOException {
        return Operation.roughness().compute(dem, window);
    }

    /**
     * Write maximum absolute difference from the eight neighbours in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeRoughness(ElevationBand dem, Window window, Path target) throws IOException {
        writeRoughness(TerrainOutput.file(target), dem, window);
    }

    /**
     * Write maximum absolute difference from the eight neighbours in metres.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @throws IOException if reading or writing fails
     */
    public static void writeRoughness(TerrainOutput target, ElevationBand dem, Window window) throws IOException {
        Operation.roughness().write(dem, window, target);
    }
}
