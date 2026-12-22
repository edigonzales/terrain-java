package ch.so.agi.terrain.relief;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.AmbientOcclusion;
import ch.so.agi.terrain.internal.Archaeology;
import ch.so.agi.terrain.internal.Horizon;
import ch.so.agi.terrain.internal.Landforms;
import ch.so.agi.terrain.internal.Operation;
import ch.so.agi.terrain.internal.PcaHillshade;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Relief on north-up projected metre grids. A plain source selects band 0.
 * Supply heights in metres after scale and offset. Keep the source open until return.
 * Windows limit output only. Missing support gives NaN in memory and by default on disk.
 * Results are caller-owned and pixel-interleaved in row-major order. Numeric results use Float64.
 * Colour methods, including e4MSTP and enhanced prismatic openness, use UInt8 RGBA with transparent black for missing support.
 * Writers create new tiled GeoTIFFs. Invalid settings cause IllegalArgumentException.
 * Azimuths point towards the light or preferred sky direction, clockwise from grid north in [0, 360) degrees.
 * Intensities range from 0 to 1 with optional cast shadows for sky illumination.
 * Direction lists accept 1 to 65535 distinct azimuths, restricted to 3 through 64 for PCA and 3 for prismatic openness. A stack must also fit a
 * single TIFF block when writing to disk.
 */
public final class Relief {
    private Relief() {}

    private static RasterGrid grid(ElevationBand dem) {
        return RasterGrid.from(dem.source().metadata());
    }

    private static void checkSunElevation(double degrees) {
        if (!(degrees >= 0 && degrees <= 90)) throw new IllegalArgumentException("Sun elevation must be in [0, 90]");
    }

    /** Default single light from the northwest, in degrees. */
    public static final double SUN_AZIMUTH = 315;
    /** Default stack and mean, starting at north and spaced at 22.5 degrees. */
    public static final List<Double> AZIMUTHS = evenAzimuths(16);
    /** Default neighbourhood for the simple local relief model. */
    public static final Shape SLRM_SHAPE = Shape.SQUARE;

    /**
     * Common illumination settings.
     * @param sunElevation degrees above the horizon, 0 through 90
     * @param method gradient estimator
     * @param zFactor finite positive vertical exaggeration
     * @param edges outer source boundary rule
     */
    public record HillshadeOptions(double sunElevation, GradientMethod method, double zFactor, Edges edges) {
        /** Sun 35 degrees above the horizon with the default morphometry gradient. */
        public static final HillshadeOptions DEFAULT = new HillshadeOptions(35, SlopeOptions.DEFAULT.method(),
                SlopeOptions.DEFAULT.zFactor(), SlopeOptions.DEFAULT.edges());

        /**
         * Validate illumination before reading the DEM.
         * @param sunElevation degrees above the horizon in [0, 90]
         * @param method gradient estimator
         * @param zFactor finite positive vertical exaggeration
         * @param edges outer source boundary rule
         */
        public HillshadeOptions {
            checkSunElevation(sunElevation);
            Objects.requireNonNull(method);
            Objects.requireNonNull(edges);
            Operation.requirePositive(zFactor, "Z factor");
        }
    }

    /**
     * Generate clockwise azimuths starting at north, excluding the duplicate endpoint.
     * @param count number of directions from 1 to 65535
     * @return immutable list of angles in degrees
     */
    public static List<Double> evenAzimuths(int count) {
        Operation.checkDirectionCount(count);
        return IntStream.range(0, count).mapToObj(i -> 360.0 * i / count).toList();
    }

    /**
     * Compute intensity from the northwest at 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples hillshade(RasterSource dem, Window window) throws IOException {
        return hillshade(new ElevationBand(dem, 0), window);
    }

    /**
     * Write intensity from the northwest at 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeHillshade(RasterSource dem, Window window, Path target) throws IOException {
        writeHillshade(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Compute intensity from the northwest at 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples hillshade(ElevationBand dem, Window window) throws IOException {
        return hillshade(dem, window, SUN_AZIMUTH, HillshadeOptions.DEFAULT);
    }

    /**
     * Write intensity from the northwest at 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeHillshade(ElevationBand dem, Window window, Path target) throws IOException {
        writeHillshade(dem, window, SUN_AZIMUTH, HillshadeOptions.DEFAULT, target);
    }

    /**
     * Compute intensity from one direction.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param sunAzimuth light azimuth in degrees from grid north
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples hillshade(RasterSource dem, Window window,
            double sunAzimuth, HillshadeOptions options) throws IOException {
        return hillshade(new ElevationBand(dem, 0), window, sunAzimuth, options);
    }

    /**
     * Write intensity from one direction.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param sunAzimuth light azimuth in degrees from grid north
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeHillshade(RasterSource dem, Window window,
            double sunAzimuth, HillshadeOptions options, Path target) throws IOException {
        writeHillshade(new ElevationBand(dem, 0), window, sunAzimuth, options, target);
    }

    /**
     * Compute intensity from one direction.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param sunAzimuth light azimuth in degrees from grid north
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples hillshade(ElevationBand dem, Window window,
            double sunAzimuth, HillshadeOptions options) throws IOException {
        return Operation.hillshade(sunAzimuth, options).compute(dem, window);
    }

    /**
     * Write intensity from one direction.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param sunAzimuth light azimuth in degrees from grid north
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeHillshade(ElevationBand dem, Window window,
            double sunAzimuth, HillshadeOptions options, Path target) throws IOException {
        writeHillshade(TerrainOutput.file(target), dem, window, sunAzimuth, options);
    }

    /**
     * Write intensity from one direction.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param sunAzimuth light azimuth in degrees from grid north
     * @param options illumination and gradient settings
     * @throws IOException if reading or writing fails
     */
    public static void writeHillshade(TerrainOutput target, ElevationBand dem, Window window,
            double sunAzimuth, HillshadeOptions options) throws IOException {
        Operation.hillshade(sunAzimuth, options).write(dem, window, target);
    }

    /**
     * Compute 16 intensity bands starting at north at a solar elevation of 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return interleaved intensities in azimuth order
     * @throws IOException if reading fails
     */
    public static RasterSamples multiHillshade(RasterSource dem, Window window) throws IOException {
        return multiHillshade(new ElevationBand(dem, 0), window);
    }

    /**
     * Write 16 intensity bands starting at north at a solar elevation of 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMultiHillshade(RasterSource dem, Window window, Path target) throws IOException {
        writeMultiHillshade(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Compute 16 intensity bands starting at north at a solar elevation of 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return interleaved intensities in azimuth order
     * @throws IOException if reading fails
     */
    public static RasterSamples multiHillshade(ElevationBand dem, Window window) throws IOException {
        return multiHillshade(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT);
    }

    /**
     * Write 16 intensity bands starting at north at a solar elevation of 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMultiHillshade(ElevationBand dem, Window window, Path target) throws IOException {
        writeMultiHillshade(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT, target);
    }

    /**
     * Compute one intensity band per azimuth in the supplied order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @return interleaved intensities in azimuth order
     * @throws IOException if reading fails
     */
    public static RasterSamples multiHillshade(RasterSource dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        return multiHillshade(new ElevationBand(dem, 0), window, azimuths, options);
    }

    /**
     * Write one intensity band per azimuth in the supplied order.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMultiHillshade(RasterSource dem, Window window,
            List<Double> azimuths, HillshadeOptions options, Path target) throws IOException {
        writeMultiHillshade(new ElevationBand(dem, 0), window, azimuths, options, target);
    }

    /**
     * Compute one intensity band per azimuth in the supplied order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @return interleaved intensities in azimuth order
     * @throws IOException if reading fails
     */
    public static RasterSamples multiHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        return Operation.multiHillshade(azimuths, options).compute(dem, window);
    }

    /**
     * Write one intensity band per azimuth in the supplied order.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMultiHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options, Path target) throws IOException {
        writeMultiHillshade(TerrainOutput.file(target), dem, window, azimuths, options);
    }

    /**
     * Write one intensity band per azimuth in the supplied order.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @throws IOException if reading or writing fails
     */
    public static void writeMultiHillshade(TerrainOutput target, ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        Operation.multiHillshade(azimuths, options).write(dem, window, target);
    }

    /**
     * Compute the equally weighted mean of 16 intensities at a solar elevation of 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(RasterSource dem, Window window) throws IOException {
        return meanHillshade(new ElevationBand(dem, 0), window);
    }

    /**
     * Write the equally weighted mean of 16 intensities at a solar elevation of 35 degrees.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(RasterSource dem, Window window, Path target) throws IOException {
        writeMeanHillshade(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Compute the equally weighted mean of 16 intensities at a solar elevation of 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(ElevationBand dem, Window window) throws IOException {
        return meanHillshade(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT);
    }

    /**
     * Write the equally weighted mean of 16 intensities at a solar elevation of 35 degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(ElevationBand dem, Window window, Path target) throws IOException {
        writeMeanHillshade(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT, target);
    }

    /**
     * Compute the equally weighted mean of the individual intensities.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(RasterSource dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        return meanHillshade(new ElevationBand(dem, 0), window, azimuths, options);
    }

    /**
     * Write the equally weighted mean of the individual intensities.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(RasterSource dem, Window window,
            List<Double> azimuths, HillshadeOptions options, Path target) throws IOException {
        writeMeanHillshade(new ElevationBand(dem, 0), window, azimuths, options, target);
    }

    /**
     * Compute the equally weighted mean of the individual intensities.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        return meanHillshade(dem, window, azimuths, Collections.nCopies(azimuths.size(), 1.0), options);
    }

    /**
     * Write the equally weighted mean of the individual intensities.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options, Path target) throws IOException {
        writeMeanHillshade(TerrainOutput.file(target), dem, window, azimuths, options);
    }

    /**
     * Write the equally weighted mean of the individual intensities.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param options illumination and gradient settings
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(TerrainOutput target, ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options) throws IOException {
        writeMeanHillshade(target, dem, window, azimuths, Collections.nCopies(azimuths.size(), 1.0), options);
    }

    /**
     * Compute the weighted mean of the individual intensities.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param weights one finite non-negative weight per direction with at least one positive weight
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(RasterSource dem, Window window,
            List<Double> azimuths, List<Double> weights, HillshadeOptions options) throws IOException {
        return meanHillshade(new ElevationBand(dem, 0), window, azimuths, weights, options);
    }

    /**
     * Write the weighted mean of the individual intensities.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param weights one finite non-negative weight per direction with at least one positive weight
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(RasterSource dem, Window window,
            List<Double> azimuths, List<Double> weights, HillshadeOptions options, Path target) throws IOException {
        writeMeanHillshade(new ElevationBand(dem, 0), window, azimuths, weights, options, target);
    }

    /**
     * Compute the weighted mean of the individual intensities.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param weights one finite non-negative weight per direction with at least one positive weight
     * @param options illumination and gradient settings
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples meanHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, List<Double> weights, HillshadeOptions options) throws IOException {
        return Operation.meanHillshade(azimuths, weights, options).compute(dem, window);
    }

    /**
     * Write the weighted mean of the individual intensities.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param weights one finite non-negative weight per direction with at least one positive weight
     * @param options illumination and gradient settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(ElevationBand dem, Window window,
            List<Double> azimuths, List<Double> weights, HillshadeOptions options, Path target) throws IOException {
        writeMeanHillshade(TerrainOutput.file(target), dem, window, azimuths, weights, options);
    }

    /**
     * Write the weighted mean of the individual intensities.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths distinct light directions in degrees, in calculation order
     * @param weights one finite non-negative weight per direction with at least one positive weight
     * @param options illumination and gradient settings
     * @throws IOException if reading or writing fails
     */
    public static void writeMeanHillshade(TerrainOutput target, ElevationBand dem, Window window,
            List<Double> azimuths, List<Double> weights, HillshadeOptions options) throws IOException {
        Operation.meanHillshade(azimuths, weights, options).write(dem, window, target);
    }

    /**
     * Compute height minus the square neighbourhood mean including the centre, in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slrm(RasterSource dem, Window window, double radiusMetres) throws IOException {
        return slrm(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Write height minus the square neighbourhood mean including the centre, in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlrm(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSlrm(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Compute height minus the square neighbourhood mean including the centre, in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slrm(ElevationBand dem, Window window, double radiusMetres) throws IOException {
        return slrm(dem, window, radiusMetres, SLRM_SHAPE);
    }

    /**
     * Write height minus the square neighbourhood mean including the centre, in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlrm(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSlrm(dem, window, radiusMetres, SLRM_SHAPE, target);
    }

    /**
     * Compute height minus the neighbourhood mean including the centre, in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param shape circle or square with the given radius as half its side
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slrm(RasterSource dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        return slrm(new ElevationBand(dem, 0), window, radiusMetres, shape);
    }

    /**
     * Write height minus the neighbourhood mean including the centre, in metres.
     * @param dem open source, using band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param shape circle or square with the given radius as half its side
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlrm(RasterSource dem, Window window,
            double radiusMetres, Shape shape, Path target) throws IOException {
        writeSlrm(new ElevationBand(dem, 0), window, radiusMetres, shape, target);
    }

    /**
     * Compute height minus the neighbourhood mean including the centre, in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param shape circle or square with the given radius as half its side
     * @return one value per cell in row-major order
     * @throws IOException if reading fails
     */
    public static RasterSamples slrm(ElevationBand dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        return Operation.slrm(radiusMetres, shape).compute(dem, window);
    }

    /**
     * Write height minus the neighbourhood mean including the centre, in metres.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param shape circle or square with the given radius as half its side
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSlrm(ElevationBand dem, Window window,
            double radiusMetres, Shape shape, Path target) throws IOException {
        writeSlrm(TerrainOutput.file(target), dem, window, radiusMetres, shape);
    }

    /**
     * Write height minus the neighbourhood mean including the centre, in metres.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius reaching at least one neighbour
     * @param shape circle or square with the given radius as half its side
     * @throws IOException if reading or writing fails
     */
    public static void writeSlrm(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, Shape shape) throws IOException {
        Operation.slrm(radiusMetres, shape).write(dem, window, target);
    }

    /** Default preferred sky direction in degrees clockwise from grid north. */
    public static final double ASVF_AZIMUTH = 315;
    /** Broad anisotropic weighting. */
    public static final int ANISOTROPY_LEVEL = 1;
    /** Default square SLRM radius in metres for Simple Red Relief. */
    public static final double RED_RELIEF_RADIUS = 20;

    /**
     * Horizon search along evenly spaced directions from grid north.
     * Sample every third of the shorter cell side, keeping distinct cell centres within the radius.
     * Every direction must contain a sample. Missing samples invalidate the result.
     * @param directions integer count from 3 to 65535
     * @param noise start at 0, 10, 20 or 40 percent of the radius for levels 0 through 3,
     *              rounded to the nearest short cell side (ties to even), at least one step
     * @param zFactor finite positive multiplier of height differences
     */
    public record SkyViewOptions(int directions, int noise, double zFactor) {
        /** Sixteen directions, no noise reduction, true heights. */
        public static final SkyViewOptions DEFAULT = new SkyViewOptions(16, 0, 1);

        /** Validate the horizon settings. */
        public SkyViewOptions {
            checkHorizon(directions, zFactor);
            if (noise < 0 || noise > 3) throw new IllegalArgumentException("Noise level must be 0 to 3");
        }
    }

    private static void checkHorizon(int directions, double zFactor) {
        if (directions < 3 || directions > 65535) {
            throw new IllegalArgumentException("Expected 3 to 65535 horizon directions");
        }
        Operation.requirePositive(zFactor, "Z factor");
    }

    /** VAT uses 16 directions, central differences and light from 315 degrees.
     * Radius multiples refer to the longer cell side. */
    public enum VatPreset {
        /** Sun elevation 35 degrees, radius 10, noise 0. */
        GENERAL(100),
        /** Sun elevation 15 degrees, radius 20, noise 3. */
        FLAT(0),
        /** Equal shares of general and flat. */
        COMBINED(50);

        private final int percent;

        VatPreset(int percent) {
            this.percent = percent;
        }
    }

    /**
     * Ambient light on vertical columns extending downwards. Full light gives 1.
     * Missing heights anywhere inside the search disk give NaN, even behind obstacles.
     */
    public sealed interface OcclusionOptions permits RaytracingOptions, HorizonOptions {
        /** {@return angular exponent, with 1 for cosine weighting} */
        double bias();
        /** {@return multiplier of elevation differences} */
        double zFactor();
    }

    /**
     * Deterministic samples tied to the source column and row. Diffuse reflections
     * share the primary ray's horizontal distance budget.
     * @param rays positive number of primary rays per cell
     * @param bounces maximum diffuse reflections, zero for direct light
     * @param reflectance retained light per reflection in (0, 1], must be 1 without reflections
     * @param bias finite positive exponent, larger values favour low primary rays
     * @param zFactor finite positive vertical exaggeration
     */
    public record RaytracingOptions(int rays, int bounces, double reflectance, double bias, double zFactor)
            implements OcclusionOptions {
        /** 128 primary rays, direct light only, cosine weighting and true heights. */
        public static final RaytracingOptions DEFAULT = new RaytracingOptions(128, 0, 1, 1, 1);

        /** Validate ray counts, weights and exaggeration. */
        public RaytracingOptions {
            if (rays < 1) throw new IllegalArgumentException("Rays must be positive");
            if (bounces < 0) throw new IllegalArgumentException("Bounces must be non-negative");
            if (!(reflectance > 0 && reflectance <= 1)) throw new IllegalArgumentException("Reflectance must be in (0, 1]");
            if (bounces == 0 && reflectance != 1) throw new IllegalArgumentException("Reflectance requires bounces");
            Operation.requirePositive(bias, "Bias");
            Operation.requirePositive(zFactor, "Z factor");
        }
    }

    /**
     * Direct light integrated above the column horizon at each sector midpoint.
     * @param directions positive number of equal azimuth sectors clockwise from grid north
     * @param bias finite positive exponent, larger values favour low rays
     * @param zFactor finite positive vertical exaggeration
     */
    public record HorizonOptions(int directions, double bias, double zFactor) implements OcclusionOptions {
        /** 32 sectors, cosine weighting and true heights. */
        public static final HorizonOptions DEFAULT = new HorizonOptions(32, 1, 1);

        /** Validate sector count, weighting and exaggeration. */
        public HorizonOptions {
            if (directions < 1) throw new IllegalArgumentException("Directions must be positive");
            Operation.requirePositive(bias, "Bias");
            Operation.requirePositive(zFactor, "Z factor");
        }
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops, 128 direct rays.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples ambientOcclusion(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return ambientOcclusion(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops, 128 direct rays.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAmbientOcclusion(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeAmbientOcclusion(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops, 128 direct rays.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples ambientOcclusion(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return ambientOcclusion(dem, window, radiusMetres, RaytracingOptions.DEFAULT);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops, 128 direct rays.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAmbientOcclusion(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeAmbientOcclusion(dem, window, radiusMetres, RaytracingOptions.DEFAULT, target);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param options raytracing or horizon settings
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples ambientOcclusion(RasterSource dem, Window window,
            double radiusMetres, OcclusionOptions options) throws IOException {
        return ambientOcclusion(new ElevationBand(dem, 0), window, radiusMetres, options);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param options raytracing or horizon settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAmbientOcclusion(RasterSource dem, Window window,
            double radiusMetres, OcclusionOptions options, Path target) throws IOException {
        writeAmbientOcclusion(new ElevationBand(dem, 0), window, radiusMetres, options, target);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param options raytracing or horizon settings
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples ambientOcclusion(ElevationBand dem, Window window,
            double radiusMetres, OcclusionOptions options) throws IOException {
        return AmbientOcclusion.operation(grid(dem), radiusMetres, options)
                .compute(dem, window);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param options raytracing or horizon settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAmbientOcclusion(ElevationBand dem, Window window,
            double radiusMetres, OcclusionOptions options, Path target) throws IOException {
        writeAmbientOcclusion(TerrainOutput.file(target), dem, window, radiusMetres, options);
    }

    /**
     * Ambient light fraction in [0, 1] on horizontal cell tops.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres horizontal path in metres, reaching inside a neighbouring cell
     * @param options raytracing or horizon settings
     * @throws IOException if reading or writing fails
     */
    public static void writeAmbientOcclusion(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, OcclusionOptions options) throws IOException {
        AmbientOcclusion.operation(grid(dem), radiusMetres, options)
                .write(dem, window, target);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1], default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples svf(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return svf(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1], default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSvf(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSvf(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1], default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples svf(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return svf(dem, window, radiusMetres, SkyViewOptions.DEFAULT);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1], default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSvf(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSvf(dem, window, radiusMetres, SkyViewOptions.DEFAULT, target);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples svf(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return svf(new ElevationBand(dem, 0), window, radiusMetres, options);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSvf(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writeSvf(new ElevationBand(dem, 0), window, radiusMetres, options, target);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples svf(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return Horizon.svf(grid(dem), radiusMetres, options)
                .compute(dem, window);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSvf(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writeSvf(TerrainOutput.file(target), dem, window, radiusMetres, options);
    }

    /**
     * Sky-view factor, mean visible fraction in [0, 1].
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @throws IOException if reading or writing fails
     */
    public static void writeSvf(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        Horizon.svf(grid(dem), radiusMetres, options)
                .write(dem, window, target);
    }

    /**
     * Anisotropic sky-view factor in [0, 1], defaults with 315 degrees and level 1.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples asvf(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return asvf(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Anisotropic sky-view factor in [0, 1], defaults with 315 degrees and level 1.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAsvf(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeAsvf(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Anisotropic sky-view factor in [0, 1], defaults with 315 degrees and level 1.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples asvf(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return asvf(dem, window, radiusMetres,
                SkyViewOptions.DEFAULT, ASVF_AZIMUTH, ANISOTROPY_LEVEL);
    }

    /**
     * Anisotropic sky-view factor in [0, 1], defaults with 315 degrees and level 1.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAsvf(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeAsvf(dem, window, radiusMetres,
                SkyViewOptions.DEFAULT, ASVF_AZIMUTH, ANISOTROPY_LEVEL, target);
    }

    /**
     * Anisotropic sky-view factor in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param azimuth preferred bearing in degrees clockwise from north in [0, 360)
     * @param anisotropyLevel 1 for broad weighting or 2 for stronger concentration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples asvf(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options, double azimuth, int anisotropyLevel) throws IOException {
        return asvf(new ElevationBand(dem, 0), window, radiusMetres, options, azimuth, anisotropyLevel);
    }

    /**
     * Anisotropic sky-view factor in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param azimuth preferred bearing in degrees clockwise from north in [0, 360)
     * @param anisotropyLevel 1 for broad weighting or 2 for stronger concentration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAsvf(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options, double azimuth, int anisotropyLevel, Path target) throws IOException {
        writeAsvf(new ElevationBand(dem, 0), window, radiusMetres, options, azimuth, anisotropyLevel, target);
    }

    /**
     * Anisotropic sky-view factor in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param azimuth preferred bearing in degrees clockwise from north in [0, 360)
     * @param anisotropyLevel 1 for broad weighting or 2 for stronger concentration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples asvf(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, double azimuth, int anisotropyLevel) throws IOException {
        return Horizon.asvf(grid(dem), radiusMetres, options, azimuth, anisotropyLevel)
                .compute(dem, window);
    }

    /**
     * Anisotropic sky-view factor in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param azimuth preferred bearing in degrees clockwise from north in [0, 360)
     * @param anisotropyLevel 1 for broad weighting or 2 for stronger concentration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeAsvf(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, double azimuth, int anisotropyLevel, Path target) throws IOException {
        writeAsvf(TerrainOutput.file(target), dem, window, radiusMetres, options, azimuth, anisotropyLevel);
    }

    /**
     * Anisotropic sky-view factor in [0, 1].
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param azimuth preferred bearing in degrees clockwise from north in [0, 360)
     * @param anisotropyLevel 1 for broad weighting or 2 for stronger concentration
     * @throws IOException if reading or writing fails
     */
    public static void writeAsvf(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, double azimuth, int anisotropyLevel) throws IOException {
        Horizon.asvf(grid(dem), radiusMetres, options, azimuth, anisotropyLevel)
                .write(dem, window, target);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation, default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples positiveOpenness(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return positiveOpenness(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation, default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePositiveOpenness(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writePositiveOpenness(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation, default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples positiveOpenness(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return positiveOpenness(dem, window, radiusMetres, SkyViewOptions.DEFAULT);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation, default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePositiveOpenness(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writePositiveOpenness(dem, window, radiusMetres, SkyViewOptions.DEFAULT, target);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples positiveOpenness(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return positiveOpenness(new ElevationBand(dem, 0), window, radiusMetres, options);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePositiveOpenness(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writePositiveOpenness(new ElevationBand(dem, 0), window, radiusMetres, options, target);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples positiveOpenness(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return Horizon.openness(grid(dem), radiusMetres, options, false)
                .compute(dem, window);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writePositiveOpenness(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writePositiveOpenness(TerrainOutput.file(target), dem, window, radiusMetres, options);
    }

    /**
     * Positive openness in degrees, 90 minus mean horizon elevation.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @throws IOException if reading or writing fails
     */
    public static void writePositiveOpenness(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        Horizon.openness(grid(dem), radiusMetres, options, false)
                .write(dem, window, target);
    }

    /**
     * Positive openness of the inverted terrain in degrees, default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples negativeOpenness(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return negativeOpenness(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Positive openness of the inverted terrain in degrees, default sky settings.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNegativeOpenness(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeNegativeOpenness(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Positive openness of the inverted terrain in degrees, default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples negativeOpenness(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return negativeOpenness(dem, window, radiusMetres, SkyViewOptions.DEFAULT);
    }

    /**
     * Positive openness of the inverted terrain in degrees, default sky settings.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNegativeOpenness(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeNegativeOpenness(dem, window, radiusMetres, SkyViewOptions.DEFAULT, target);
    }

    /**
     * Positive openness of the inverted terrain in degrees.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples negativeOpenness(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return negativeOpenness(new ElevationBand(dem, 0), window, radiusMetres, options);
    }

    /**
     * Positive openness of the inverted terrain in degrees.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNegativeOpenness(RasterSource dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writeNegativeOpenness(new ElevationBand(dem, 0), window, radiusMetres, options, target);
    }

    /**
     * Positive openness of the inverted terrain in degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples negativeOpenness(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        return Horizon.openness(grid(dem), radiusMetres, options, true)
                .compute(dem, window);
    }

    /**
     * Positive openness of the inverted terrain in degrees.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeNegativeOpenness(ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options, Path target) throws IOException {
        writeNegativeOpenness(TerrainOutput.file(target), dem, window, radiusMetres, options);
    }

    /**
     * Positive openness of the inverted terrain in degrees.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param options direction count, noise reduction and vertical exaggeration
     * @throws IOException if reading or writing fails
     */
    public static void writeNegativeOpenness(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyViewOptions options) throws IOException {
        Horizon.openness(grid(dem), radiusMetres, options, true)
                .write(dem, window, target);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1], equal shares of general and flat.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(RasterSource dem, Window window) throws IOException {
        return vat(new ElevationBand(dem, 0), window);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1], equal shares of general and flat.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(RasterSource dem, Window window, Path target) throws IOException {
        writeVat(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1], equal shares of general and flat.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(ElevationBand dem, Window window) throws IOException {
        return vat(dem, window, VatPreset.COMBINED);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1], equal shares of general and flat.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(ElevationBand dem, Window window, Path target) throws IOException {
        writeVat(dem, window, VatPreset.COMBINED, target);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param preset lighting, horizon and stretch preset
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(RasterSource dem, Window window,
            VatPreset preset) throws IOException {
        return vat(new ElevationBand(dem, 0), window, preset);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param preset lighting, horizon and stretch preset
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(RasterSource dem, Window window,
            VatPreset preset, Path target) throws IOException {
        writeVat(new ElevationBand(dem, 0), window, preset, target);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param preset lighting, horizon and stretch preset
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(ElevationBand dem, Window window,
            VatPreset preset) throws IOException {
        return vat(dem, window, preset.percent);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param preset lighting, horizon and stretch preset
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(ElevationBand dem, Window window,
            VatPreset preset, Path target) throws IOException {
        writeVat(TerrainOutput.file(target), dem, window, preset);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param preset lighting, horizon and stretch preset
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(TerrainOutput target, ElevationBand dem, Window window,
            VatPreset preset) throws IOException {
        writeVat(target, dem, window, preset.percent);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param generalOpacityPercent integer share of general from 0 to 100, with flat supplying the rest
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(RasterSource dem, Window window,
            int generalOpacityPercent) throws IOException {
        return vat(new ElevationBand(dem, 0), window, generalOpacityPercent);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param generalOpacityPercent integer share of general from 0 to 100, with flat supplying the rest
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(RasterSource dem, Window window,
            int generalOpacityPercent, Path target) throws IOException {
        writeVat(new ElevationBand(dem, 0), window, generalOpacityPercent, target);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param generalOpacityPercent integer share of general from 0 to 100, with flat supplying the rest
     * @return one Float64 value per cell
     * @throws IOException if reading fails
     */
    public static RasterSamples vat(ElevationBand dem, Window window,
            int generalOpacityPercent) throws IOException {
        return Archaeology.vat(grid(dem), generalOpacityPercent)
                .compute(dem, window);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param generalOpacityPercent integer share of general from 0 to 100, with flat supplying the rest
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(ElevationBand dem, Window window,
            int generalOpacityPercent, Path target) throws IOException {
        writeVat(TerrainOutput.file(target), dem, window, generalOpacityPercent);
    }

    /**
     * Visualisation for Archaeological Topography in [0, 1].
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param generalOpacityPercent integer share of general from 0 to 100, with flat supplying the rest
     * @throws IOException if reading or writing fails
     */
    public static void writeVat(TerrainOutput target, ElevationBand dem, Window window,
            int generalOpacityPercent) throws IOException {
        Archaeology.vat(grid(dem), generalOpacityPercent)
                .write(dem, window, target);
    }

    /**
     * Simple Red Relief from square SLRM and slope, 20 m radius.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @return pixel-interleaved UInt8 RGBA, transparent for missing data
     * @throws IOException if reading fails
     */
    public static RasterSamples simpleRedRelief(RasterSource dem, Window window) throws IOException {
        return simpleRedRelief(new ElevationBand(dem, 0), window);
    }

    /**
     * Simple Red Relief from square SLRM and slope, 20 m radius.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSimpleRedRelief(RasterSource dem, Window window, Path target) throws IOException {
        writeSimpleRedRelief(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Simple Red Relief from square SLRM and slope, 20 m radius.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return pixel-interleaved UInt8 RGBA, transparent for missing data
     * @throws IOException if reading fails
     */
    public static RasterSamples simpleRedRelief(ElevationBand dem, Window window) throws IOException {
        return simpleRedRelief(dem, window, RED_RELIEF_RADIUS);
    }

    /**
     * Simple Red Relief from square SLRM and slope, 20 m radius.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSimpleRedRelief(ElevationBand dem, Window window, Path target) throws IOException {
        writeSimpleRedRelief(dem, window, RED_RELIEF_RADIUS, target);
    }

    /**
     * Simple Red Relief from square SLRM and slope.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return pixel-interleaved UInt8 RGBA, transparent for missing data
     * @throws IOException if reading fails
     */
    public static RasterSamples simpleRedRelief(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return simpleRedRelief(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Simple Red Relief from square SLRM and slope.
     * @param dem open elevation source, band 0
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSimpleRedRelief(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSimpleRedRelief(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Simple Red Relief from square SLRM and slope.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @return pixel-interleaved UInt8 RGBA, transparent for missing data
     * @throws IOException if reading fails
     */
    public static RasterSamples simpleRedRelief(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return Archaeology.simpleRedRelief(grid(dem), radiusMetres)
                .compute(dem, window);
    }

    /**
     * Simple Red Relief from square SLRM and slope.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSimpleRedRelief(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSimpleRedRelief(TerrainOutput.file(target), dem, window, radiusMetres);
    }

    /**
     * Simple Red Relief from square SLRM and slope.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param radiusMetres finite positive radius in metres
     * @throws IOException if reading or writing fails
     */
    public static void writeSimpleRedRelief(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        Archaeology.simpleRedRelief(grid(dem), radiusMetres)
                .write(dem, window, target);
    }

    /** Relative sky luminance as a function of elevation above the horizon. */
    public enum SkyModel {
        /** Constant luminance. */
        UNIFORM,
        /** CIE overcast sky, three times brighter at zenith than at the horizon. */
        OVERCAST
    }

    /**
     * Diffuse light relative to a horizontal surface under open sky.
     * @param skyModel luminance distribution
     * @param directions equally spaced bearings from north, 3 to 65535
     * @param method gradient estimator for the surface normal
     * @param zFactor positive exaggeration for both surface and obstacles
     */
    public record SkyIlluminationOptions(SkyModel skyModel, int directions, GradientMethod method, double zFactor) {
        /** Overcast, 32 directions, central differences and true heights. */
        public static final SkyIlluminationOptions DEFAULT =
                new SkyIlluminationOptions(SkyModel.OVERCAST, 32, SlopeOptions.DEFAULT.method(), 1);

        /** Check the model and sampling parameters. */
        public SkyIlluminationOptions {
            Objects.requireNonNull(skyModel);
            Objects.requireNonNull(method);
            checkHorizon(directions, zFactor);
        }
    }

    /**
     * Optional binary sun visibility mixed with diffuse light.
     * @param sunAzimuth degrees clockwise from grid north in [0, 360)
     * @param sunElevation degrees above the horizon, 0 to 90
     * @param distanceMetres positive search distance along the sun bearing
     * @param weight visibility fraction strictly between 0 and 1
     */
    public record Shadow(double sunAzimuth, double sunElevation, double distanceMetres, double weight) {
        /**
         * Sun at 315 degrees and 35 degrees elevation with 20 percent weight.
         * @param distanceMetres horizontal range in metres
         */
        public Shadow(double distanceMetres) {
            this(SUN_AZIMUTH, HillshadeOptions.DEFAULT.sunElevation(), distanceMetres, 0.2);
        }

        /** Check the solar angles, distance and weight. */
        public Shadow {
            if (!(sunAzimuth >= 0 && sunAzimuth < 360)) throw new IllegalArgumentException("Sun azimuth must be in [0, 360)");
            checkSunElevation(sunElevation);
            Operation.requirePositive(distanceMetres, "Shadow distance");
            if (!(weight > 0 && weight < 1)) throw new IllegalArgumentException("Shadow weight must be in (0, 1)");
        }
    }

    /**
     * Sample min + j times step up to and including max if reached.
     * @param min first radius in metres, positive
     * @param max largest allowed radius in metres, at least min
     * @param step positive increment in metres
     */
    public record Radii(double min, double max, double step) {
        /** Check the interval and step. */
        public Radii {
            Operation.requirePositive(min, "Minimum radius");
            Operation.requirePositive(max, "Maximum radius");
            Operation.requirePositive(step, "Radius step");
            if (max < min) throw new IllegalArgumentException("Maximum radius must be at least the minimum");
        }
    }

    /**
     * Polar sampling for local dominance.
     * @param observerHeightMetres positive height above the centre
     * @param radii search distances in metres
     * @param angularResolution degree step from north, a positive divisor of 360 up to 180
     */
    public record LocalDominanceOptions(double observerHeightMetres, Radii radii, int angularResolution) {
        /** Observer at 1.7 m, 10 to 20 m by 1 m, every 15 degrees. */
        public static final LocalDominanceOptions DEFAULT = new LocalDominanceOptions(1.7, new Radii(10, 20, 1), 15);

        /** Check the observer and azimuth spacing. */
        public LocalDominanceOptions {
            Operation.requirePositive(observerHeightMetres, "Observer height");
            Objects.requireNonNull(radii);
            if (angularResolution <= 0 || angularResolution > 180 || 360 % angularResolution != 0) {
                throw new IllegalArgumentException("Angular resolution must divide 360 and be in [1, 180]");
            }
        }
    }

    /**
     * Structure widths for the multi-scale relief model.
     * @param featureMinMetres minimum width, at least zero, resolved down to the longer cell side
     * @param featureMaxMetres maximum width, larger than the minimum and the longer cell side
     * @param scalingFactor positive integer exponent of the radius series
     */
    public record MsrmOptions(double featureMinMetres, double featureMaxMetres, int scalingFactor) {
        /** Widths 1 to 20 m with quadratic spacing. */
        public static final MsrmOptions DEFAULT = new MsrmOptions(1, 20, 2);

        /** Check widths and exponent. */
        public MsrmOptions {
            if (!(featureMinMetres >= 0 && featureMaxMetres > featureMinMetres && Double.isFinite(featureMaxMetres))) {
                throw new IllegalArgumentException("Expected finite feature widths with 0 <= minimum < maximum");
            }
            if (scalingFactor < 1) throw new IllegalArgumentException("Scaling factor must be positive");
        }
    }

    /**
     * Increasing scale ranges for multi-scale topographic position. Boundaries may coincide.
     * @param localScale local radii in metres
     * @param mesoScale intermediate radii in metres
     * @param broadScale broad radii in metres
     */
    public record MstpOptions(Radii localScale, Radii mesoScale, Radii broadScale) {
        /** Radii 2, 4, 6 m then 8, 12, 16 m and 20, 30, 40 m. */
        public static final MstpOptions DEFAULT = new MstpOptions(
                new Radii(2, 6, 2), new Radii(8, 16, 4), new Radii(20, 40, 10));

        /** Check scale order. */
        public MstpOptions {
            if (localScale.max() > mesoScale.min() || mesoScale.max() > broadScale.min()) {
                throw new IllegalArgumentException("MSTP ranges must be ordered local, meso, broad without overlap");
            }
        }
    }

    /** Default multiplier of absolute standardised deviation for MSTP colour. */
    public static final double MSTP_LIGHTNESS = 0.9;

    /**
     * Sky illumination relative to a free horizontal surface with the default settings without cast shadows.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(RasterSource dem, Window window,
            double radiusMetres) throws IOException {
        return skyIllumination(new ElevationBand(dem, 0), window, radiusMetres);
    }

    /**
     * Sky illumination relative to a free horizontal surface with the default settings without cast shadows.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(RasterSource dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSkyIllumination(new ElevationBand(dem, 0), window, radiusMetres, target);
    }

    /**
     * Sky illumination relative to a free horizontal surface with the default settings without cast shadows.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(ElevationBand dem, Window window,
            double radiusMetres) throws IOException {
        return skyIllumination(dem, window, radiusMetres, SkyIlluminationOptions.DEFAULT);
    }

    /**
     * Sky illumination relative to a free horizontal surface with the default settings without cast shadows.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(ElevationBand dem, Window window,
            double radiusMetres, Path target) throws IOException {
        writeSkyIllumination(dem, window, radiusMetres, SkyIlluminationOptions.DEFAULT, target);
    }

    /**
     * Sky illumination relative to a free horizontal surface without cast shadows.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(RasterSource dem, Window window,
            double radiusMetres, SkyIlluminationOptions options) throws IOException {
        return skyIllumination(new ElevationBand(dem, 0), window, radiusMetres, options);
    }

    /**
     * Sky illumination relative to a free horizontal surface without cast shadows.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(RasterSource dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Path target) throws IOException {
        writeSkyIllumination(new ElevationBand(dem, 0), window, radiusMetres, options, target);
    }

    /**
     * Sky illumination relative to a free horizontal surface without cast shadows.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options) throws IOException {
        return Horizon.skyIllumination(grid(dem), radiusMetres, options, null)
                .compute(dem, window);
    }

    /**
     * Sky illumination relative to a free horizontal surface without cast shadows.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Path target) throws IOException {
        writeSkyIllumination(TerrainOutput.file(target), dem, window, radiusMetres, options);
    }

    /**
     * Sky illumination relative to a free horizontal surface without cast shadows.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options) throws IOException {
        Horizon.skyIllumination(grid(dem), radiusMetres, options, null)
                .write(dem, window, target);
    }

    /**
     * Sky illumination relative to a free horizontal surface.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param shadow sun direction, range and visibility weight
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(RasterSource dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Shadow shadow) throws IOException {
        return skyIllumination(new ElevationBand(dem, 0), window, radiusMetres, options, shadow);
    }

    /**
     * Sky illumination relative to a free horizontal surface.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param shadow sun direction, range and visibility weight
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(RasterSource dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Shadow shadow, Path target) throws IOException {
        writeSkyIllumination(new ElevationBand(dem, 0), window, radiusMetres, options, shadow, target);
    }

    /**
     * Sky illumination relative to a free horizontal surface.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param shadow sun direction, range and visibility weight
     * @return light fraction in [0, 1]
     * @throws IOException if reading fails
     */
    public static RasterSamples skyIllumination(ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Shadow shadow) throws IOException {
        return Horizon.skyIllumination(grid(dem), radiusMetres, options, Objects.requireNonNull(shadow))
                .compute(dem, window);
    }

    /**
     * Sky illumination relative to a free horizontal surface.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param shadow sun direction, range and visibility weight
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Shadow shadow, Path target) throws IOException {
        writeSkyIllumination(TerrainOutput.file(target), dem, window, radiusMetres, options, shadow);
    }

    /**
     * Sky illumination relative to a free horizontal surface.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param radiusMetres positive diffuse horizon range in metres
     * @param options sampling settings
     * @param shadow sun direction, range and visibility weight
     * @throws IOException if reading or writing fails
     */
    public static void writeSkyIllumination(TerrainOutput target, ElevationBand dem, Window window,
            double radiusMetres, SkyIlluminationOptions options, Shadow shadow) throws IOException {
        Horizon.skyIllumination(grid(dem), radiusMetres, options, Objects.requireNonNull(shadow))
                .write(dem, window, target);
    }

    /**
     * Local dominance with bilinearly sampled heights with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @return dimensionless dominance, 1 on level ground
     * @throws IOException if reading fails
     */
    public static RasterSamples localDominance(RasterSource dem, Window window) throws IOException {
        return localDominance(new ElevationBand(dem, 0), window);
    }

    /**
     * Local dominance with bilinearly sampled heights with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeLocalDominance(RasterSource dem, Window window,
            Path target) throws IOException {
        writeLocalDominance(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Local dominance with bilinearly sampled heights with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @return dimensionless dominance, 1 on level ground
     * @throws IOException if reading fails
     */
    public static RasterSamples localDominance(ElevationBand dem, Window window) throws IOException {
        return localDominance(dem, window, LocalDominanceOptions.DEFAULT);
    }

    /**
     * Local dominance with bilinearly sampled heights with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeLocalDominance(ElevationBand dem, Window window,
            Path target) throws IOException {
        writeLocalDominance(dem, window, LocalDominanceOptions.DEFAULT, target);
    }

    /**
     * Local dominance with bilinearly sampled heights.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @return dimensionless dominance, 1 on level ground
     * @throws IOException if reading fails
     */
    public static RasterSamples localDominance(RasterSource dem, Window window,
            LocalDominanceOptions options) throws IOException {
        return localDominance(new ElevationBand(dem, 0), window, options);
    }

    /**
     * Local dominance with bilinearly sampled heights.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeLocalDominance(RasterSource dem, Window window,
            LocalDominanceOptions options, Path target) throws IOException {
        writeLocalDominance(new ElevationBand(dem, 0), window, options, target);
    }

    /**
     * Local dominance with bilinearly sampled heights.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @return dimensionless dominance, 1 on level ground
     * @throws IOException if reading fails
     */
    public static RasterSamples localDominance(ElevationBand dem, Window window,
            LocalDominanceOptions options) throws IOException {
        return Landforms.localDominance(grid(dem), options)
                .compute(dem, window);
    }

    /**
     * Local dominance with bilinearly sampled heights.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeLocalDominance(ElevationBand dem, Window window,
            LocalDominanceOptions options, Path target) throws IOException {
        writeLocalDominance(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * Local dominance with bilinearly sampled heights.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @throws IOException if reading or writing fails
     */
    public static void writeLocalDominance(TerrainOutput target, ElevationBand dem, Window window,
            LocalDominanceOptions options) throws IOException {
        Landforms.localDominance(grid(dem), options)
                .write(dem, window, target);
    }

    /**
     * Multi-scale relief from nested square means with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @return signed relief in metres
     * @throws IOException if reading fails
     */
    public static RasterSamples msrm(RasterSource dem, Window window) throws IOException {
        return msrm(new ElevationBand(dem, 0), window);
    }

    /**
     * Multi-scale relief from nested square means with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMsrm(RasterSource dem, Window window,
            Path target) throws IOException {
        writeMsrm(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Multi-scale relief from nested square means with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @return signed relief in metres
     * @throws IOException if reading fails
     */
    public static RasterSamples msrm(ElevationBand dem, Window window) throws IOException {
        return msrm(dem, window, MsrmOptions.DEFAULT);
    }

    /**
     * Multi-scale relief from nested square means with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMsrm(ElevationBand dem, Window window,
            Path target) throws IOException {
        writeMsrm(dem, window, MsrmOptions.DEFAULT, target);
    }

    /**
     * Multi-scale relief from nested square means.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @return signed relief in metres
     * @throws IOException if reading fails
     */
    public static RasterSamples msrm(RasterSource dem, Window window,
            MsrmOptions options) throws IOException {
        return msrm(new ElevationBand(dem, 0), window, options);
    }

    /**
     * Multi-scale relief from nested square means.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMsrm(RasterSource dem, Window window,
            MsrmOptions options, Path target) throws IOException {
        writeMsrm(new ElevationBand(dem, 0), window, options, target);
    }

    /**
     * Multi-scale relief from nested square means.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @return signed relief in metres
     * @throws IOException if reading fails
     */
    public static RasterSamples msrm(ElevationBand dem, Window window,
            MsrmOptions options) throws IOException {
        return Landforms.msrm(grid(dem), options)
                .compute(dem, window);
    }

    /**
     * Multi-scale relief from nested square means.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMsrm(ElevationBand dem, Window window,
            MsrmOptions options, Path target) throws IOException {
        writeMsrm(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * Multi-scale relief from nested square means.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @throws IOException if reading or writing fails
     */
    public static void writeMsrm(TerrainOutput target, ElevationBand dem, Window window,
            MsrmOptions options) throws IOException {
        Landforms.msrm(grid(dem), options)
                .write(dem, window, target);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @return local, meso and broad deviations, interleaved
     * @throws IOException if reading fails
     */
    public static RasterSamples mstp(RasterSource dem, Window window) throws IOException {
        return mstp(new ElevationBand(dem, 0), window);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstp(RasterSource dem, Window window,
            Path target) throws IOException {
        writeMstp(new ElevationBand(dem, 0), window, target);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @return local, meso and broad deviations, interleaved
     * @throws IOException if reading fails
     */
    public static RasterSamples mstp(ElevationBand dem, Window window) throws IOException {
        return mstp(dem, window, MstpOptions.DEFAULT);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstp(ElevationBand dem, Window window,
            Path target) throws IOException {
        writeMstp(dem, window, MstpOptions.DEFAULT, target);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @return local, meso and broad deviations, interleaved
     * @throws IOException if reading fails
     */
    public static RasterSamples mstp(RasterSource dem, Window window,
            MstpOptions options) throws IOException {
        return mstp(new ElevationBand(dem, 0), window, options);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstp(RasterSource dem, Window window,
            MstpOptions options, Path target) throws IOException {
        writeMstp(new ElevationBand(dem, 0), window, options, target);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @return local, meso and broad deviations, interleaved
     * @throws IOException if reading fails
     */
    public static RasterSamples mstp(ElevationBand dem, Window window,
            MstpOptions options) throws IOException {
        return Landforms.mstp(grid(dem), options)
                .compute(dem, window);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstp(ElevationBand dem, Window window,
            MstpOptions options, Path target) throws IOException {
        writeMstp(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * Maximum absolute standardised deviation retaining its sign.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @throws IOException if reading or writing fails
     */
    public static void writeMstp(TerrainOutput target, ElevationBand dem, Window window,
            MstpOptions options) throws IOException {
        Landforms.mstp(grid(dem), options)
                .write(dem, window, target);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @return UInt8 RGBA, transparent for missing support
     * @throws IOException if reading fails
     */
    public static RasterSamples mstpColor(RasterSource dem, Window window) throws IOException {
        return mstpColor(new ElevationBand(dem, 0), window);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order with the default settings.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstpColor(RasterSource dem, Window window,
            Path target) throws IOException {
        writeMstpColor(new ElevationBand(dem, 0), window, target);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @return UInt8 RGBA, transparent for missing support
     * @throws IOException if reading fails
     */
    public static RasterSamples mstpColor(ElevationBand dem, Window window) throws IOException {
        return mstpColor(dem, window, MstpOptions.DEFAULT, MSTP_LIGHTNESS);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order with the default settings.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstpColor(ElevationBand dem, Window window,
            Path target) throws IOException {
        writeMstpColor(dem, window, MstpOptions.DEFAULT, MSTP_LIGHTNESS, target);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @param lightness positive colour multiplier, default 0.9
     * @return UInt8 RGBA, transparent for missing support
     * @throws IOException if reading fails
     */
    public static RasterSamples mstpColor(RasterSource dem, Window window,
            MstpOptions options, double lightness) throws IOException {
        return mstpColor(new ElevationBand(dem, 0), window, options, lightness);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order.
     * @param dem open source, band 0
     * @param window output window in source pixels
     * @param options sampling settings
     * @param lightness positive colour multiplier, default 0.9
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstpColor(RasterSource dem, Window window,
            MstpOptions options, double lightness, Path target) throws IOException {
        writeMstpColor(new ElevationBand(dem, 0), window, options, lightness, target);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param lightness positive colour multiplier, default 0.9
     * @return UInt8 RGBA, transparent for missing support
     * @throws IOException if reading fails
     */
    public static RasterSamples mstpColor(ElevationBand dem, Window window,
            MstpOptions options, double lightness) throws IOException {
        return Landforms.mstpColor(grid(dem), options, lightness)
                .compute(dem, window);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order.
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param lightness positive colour multiplier, default 0.9
     * @param target new GeoTIFF path
     * @throws IOException if reading or writing fails
     */
    public static void writeMstpColor(ElevationBand dem, Window window,
            MstpOptions options, double lightness, Path target) throws IOException {
        writeMstpColor(TerrainOutput.file(target), dem, window, options, lightness);
    }

    /**
     * MSTP magnitude in broad, meso and local RGB order.
     * @param target destination and TIFF settings
     * @param dem selected elevation band
     * @param window output window in source pixels
     * @param options sampling settings
     * @param lightness positive colour multiplier, default 0.9
     * @throws IOException if reading or writing fails
     */
    public static void writeMstpColor(TerrainOutput target, ElevationBand dem, Window window,
            MstpOptions options, double lightness) throws IOException {
        Landforms.mstpColor(grid(dem), options, lightness)
                .write(dem, window, target);
    }

    /**
     * Enhanced MSTP with true heights, central slope and two sky views.
     * @param scales ordered local, meso and broad radii
     * @param dominance local dominance sampling
     * @param radiusMetres positive near horizon radius for both openness layers and the first sky view
     * @param flatRadiusMetres larger horizon radius for the second sky view with noise level 3
     * @param directions 3 to 65535 evenly spaced bearings for both horizons
     * @param lightness positive multiplier for MSTP magnitudes
     * @param mstpOpacity overlay strength in percent from 0 to 100
     */
    public record E4MstpOptions(MstpOptions scales, LocalDominanceOptions dominance, double radiusMetres,
            double flatRadiusMetres, int directions, double lightness, int mstpOpacity) {
        /** Standard scales and dominance, 5 and 10 m horizons, 90 percent MSTP. */
        public static final E4MstpOptions DEFAULT = new E4MstpOptions(MstpOptions.DEFAULT,
                LocalDominanceOptions.DEFAULT, 5, 10, SkyViewOptions.DEFAULT.directions(), MSTP_LIGHTNESS, 90);

        /** Validate the recipe independently of cell spacing. */
        public E4MstpOptions {
            Objects.requireNonNull(scales);
            Objects.requireNonNull(dominance);
            Operation.requirePositive(radiusMetres, "Radius");
            if (!(flatRadiusMetres > radiusMetres && Double.isFinite(flatRadiusMetres))) {
                throw new IllegalArgumentException("Flat radius must be finite and exceed radius");
            }
            checkHorizon(directions, 1);
            Operation.requirePositive(lightness, "Lightness");
            checkOpacity(mstpOpacity);
        }
    }

    /**
     * Three coloured lights with inverted negative then positive openness.
     * @param radiusMetres positive horizon radius for both layers
     * @param sky horizon sampling and vertical exaggeration shared with shading
     * @param azimuths three distinct light bearings for red, green and blue
     * @param sunElevation degrees above the horizon from 0 to 90
     * @param method gradient estimator for shading
     * @param opennessOpacity percent from 0 to 100 applied to each overlay
     */
    public record EnhancedPrismaticOpennessOptions(double radiusMetres, SkyViewOptions sky,
            List<Double> azimuths, double sunElevation, GradientMethod method, int opennessOpacity) {
        /** 5 m radius, 16 horizon directions and two 50 percent overlays. */
        public static final EnhancedPrismaticOpennessOptions DEFAULT = new EnhancedPrismaticOpennessOptions(
                5, SkyViewOptions.DEFAULT, List.of(315.0, 22.5, 90.0), HillshadeOptions.DEFAULT.sunElevation(),
                HillshadeOptions.DEFAULT.method(), 50);

        /** Copy the light bearings and validate the recipe. */
        public EnhancedPrismaticOpennessOptions {
            Operation.requirePositive(radiusMetres, "Radius");
            azimuths = List.copyOf(azimuths);
            if (azimuths.size() != 3) throw new IllegalArgumentException("Expected three RGB azimuths");
            checkSunElevation(sunElevation);
            Objects.requireNonNull(sky);
            Objects.requireNonNull(method);
            for (int i = 0; i < 3; i++) {
                double angle = azimuths.get(i);
                if (!(angle >= 0 && angle < 360)) throw new IllegalArgumentException("Azimuth must be in [0, 360)");
                for (int j = 0; j < i; j++) {
                    if (angle == azimuths.get(j)) throw new IllegalArgumentException("Duplicate azimuth " + angle);
                }
            }
            checkOpacity(opennessOpacity);
        }
    }

    private static void checkOpacity(int opacity) {
        if (opacity < 0 || opacity > 100) throw new IllegalArgumentException("Opacity must be 0 to 100 percent");
    }

    /** Default number of leading hillshade components. */
    public static final int PCA_COMPONENTS = 3;
    /** Default half span in sample standard deviations for PCA colour. */
    public static final double PCA_CLIP_SIGMA = 2;

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples e4Mstp(RasterSource dem, Window window) throws IOException {
        return e4Mstp(new ElevationBand(dem, 0), window, E4MstpOptions.DEFAULT);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples e4Mstp(ElevationBand dem, Window window) throws IOException {
        return e4Mstp(dem, window, E4MstpOptions.DEFAULT);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples e4Mstp(RasterSource dem, Window window, E4MstpOptions options) throws IOException {
        return e4Mstp(new ElevationBand(dem, 0), window, options);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples e4Mstp(ElevationBand dem, Window window, E4MstpOptions options) throws IOException {
        return Archaeology.e4Mstp(grid(dem), options).compute(dem, window);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeE4Mstp(RasterSource dem, Window window, Path target) throws IOException {
        writeE4Mstp(TerrainOutput.file(target), new ElevationBand(dem, 0), window, E4MstpOptions.DEFAULT);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeE4Mstp(ElevationBand dem, Window window, Path target) throws IOException {
        writeE4Mstp(TerrainOutput.file(target), dem, window, E4MstpOptions.DEFAULT);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeE4Mstp(RasterSource dem, Window window, E4MstpOptions options, Path target) throws IOException {
        writeE4Mstp(TerrainOutput.file(target), new ElevationBand(dem, 0), window, options);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeE4Mstp(ElevationBand dem, Window window, E4MstpOptions options, Path target) throws IOException {
        writeE4Mstp(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * Enhanced MSTP with slope, two sky views, openness and dominance.
     * Complete neighbourhoods are required even at zero opacity.
     * @param target output settings and destination
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @throws IOException if raster access fails
     */
    public static void writeE4Mstp(TerrainOutput target, ElevationBand dem, Window window,
            E4MstpOptions options) throws IOException {
        Archaeology.e4Mstp(grid(dem), options).write(dem, window, target);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @return signed Float64 scores, unit 1
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshade(RasterSource dem, Window window) throws IOException {
        return pcaMultiHillshade(new ElevationBand(dem, 0), window, AZIMUTHS, HillshadeOptions.DEFAULT, PCA_COMPONENTS);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return signed Float64 scores, unit 1
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshade(ElevationBand dem, Window window) throws IOException {
        return pcaMultiHillshade(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT, PCA_COMPONENTS);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param components number of leading axes from 1 to the light count
     * @return signed Float64 scores, unit 1
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshade(RasterSource dem, Window window, List<Double> azimuths,
            HillshadeOptions options, int components) throws IOException {
        return pcaMultiHillshade(new ElevationBand(dem, 0), window, azimuths, options, components);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param components number of leading axes from 1 to the light count
     * @return signed Float64 scores, unit 1
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshade(ElevationBand dem, Window window, List<Double> azimuths,
            HillshadeOptions options, int components) throws IOException {
        return PcaHillshade.numeric(dem, window, azimuths, options, components).compute();
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshade(RasterSource dem, Window window, Path target) throws IOException {
        writePcaMultiHillshade(TerrainOutput.file(target), new ElevationBand(dem, 0), window,
                AZIMUTHS, HillshadeOptions.DEFAULT, PCA_COMPONENTS);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshade(ElevationBand dem, Window window, Path target) throws IOException {
        writePcaMultiHillshade(TerrainOutput.file(target), dem, window,
                AZIMUTHS, HillshadeOptions.DEFAULT, PCA_COMPONENTS);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param components number of leading axes from 1 to the light count
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshade(RasterSource dem, Window window, List<Double> azimuths,
            HillshadeOptions options, int components, Path target) throws IOException {
        writePcaMultiHillshade(TerrainOutput.file(target), new ElevationBand(dem, 0), window,
                azimuths, options, components);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param components number of leading axes from 1 to the light count
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshade(ElevationBand dem, Window window, List<Double> azimuths,
            HillshadeOptions options, int components, Path target) throws IOException {
        writePcaMultiHillshade(TerrainOutput.file(target), dem, window, azimuths, options, components);
    }

    /**
     * Signed principal component scores in descending variance order.
     * Every call scans the entire source once before projecting the window.
     * @param target output settings and destination
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param components number of leading axes from 1 to the light count
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshade(TerrainOutput target, ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options, int components) throws IOException {
        PcaHillshade.numeric(dem, window, azimuths, options, components).write(target);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshadeColor(RasterSource dem, Window window) throws IOException {
        return pcaMultiHillshadeColor(new ElevationBand(dem, 0), window,
                AZIMUTHS, HillshadeOptions.DEFAULT, PCA_CLIP_SIGMA);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshadeColor(ElevationBand dem, Window window) throws IOException {
        return pcaMultiHillshadeColor(dem, window, AZIMUTHS, HillshadeOptions.DEFAULT, PCA_CLIP_SIGMA);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param clipSigma positive half span in sample standard deviations
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshadeColor(RasterSource dem, Window window,
            List<Double> azimuths, HillshadeOptions options, double clipSigma) throws IOException {
        return pcaMultiHillshadeColor(new ElevationBand(dem, 0), window, azimuths, options, clipSigma);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param clipSigma positive half span in sample standard deviations
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples pcaMultiHillshadeColor(ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options, double clipSigma) throws IOException {
        return PcaHillshade.color(dem, window, azimuths, options, clipSigma).compute();
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshadeColor(RasterSource dem, Window window, Path target) throws IOException {
        writePcaMultiHillshadeColor(TerrainOutput.file(target), new ElevationBand(dem, 0), window,
                AZIMUTHS, HillshadeOptions.DEFAULT, PCA_CLIP_SIGMA);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshadeColor(ElevationBand dem, Window window, Path target) throws IOException {
        writePcaMultiHillshadeColor(TerrainOutput.file(target), dem, window,
                AZIMUTHS, HillshadeOptions.DEFAULT, PCA_CLIP_SIGMA);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param clipSigma positive half span in sample standard deviations
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshadeColor(RasterSource dem, Window window, List<Double> azimuths,
            HillshadeOptions options, double clipSigma, Path target) throws IOException {
        writePcaMultiHillshadeColor(TerrainOutput.file(target), new ElevationBand(dem, 0), window,
                azimuths, options, clipSigma);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param clipSigma positive half span in sample standard deviations
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshadeColor(ElevationBand dem, Window window, List<Double> azimuths,
            HillshadeOptions options, double clipSigma, Path target) throws IOException {
        writePcaMultiHillshadeColor(TerrainOutput.file(target), dem, window, azimuths, options, clipSigma);
    }

    /**
     * The first three hillshade components as RGB. Zero variance maps to 128.
     * Every call scans the entire source once before projecting the window.
     * @param target output settings and destination
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param azimuths 3 to 64 distinct light bearings in degrees
     * @param options illumination and source edge rule
     * @param clipSigma positive half span in sample standard deviations
     * @throws IOException if raster access fails
     */
    public static void writePcaMultiHillshadeColor(TerrainOutput target, ElevationBand dem, Window window,
            List<Double> azimuths, HillshadeOptions options, double clipSigma) throws IOException {
        PcaHillshade.color(dem, window, azimuths, options, clipSigma).write(target);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples enhancedPrismaticOpenness(RasterSource dem, Window window) throws IOException {
        return enhancedPrismaticOpenness(new ElevationBand(dem, 0), window, EnhancedPrismaticOpennessOptions.DEFAULT);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples enhancedPrismaticOpenness(ElevationBand dem, Window window) throws IOException {
        return enhancedPrismaticOpenness(dem, window, EnhancedPrismaticOpennessOptions.DEFAULT);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples enhancedPrismaticOpenness(RasterSource dem, Window window,
            EnhancedPrismaticOpennessOptions options) throws IOException {
        return enhancedPrismaticOpenness(new ElevationBand(dem, 0), window, options);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @return UInt8 RGBA with transparent black for missing support
     * @throws IOException if raster access fails
     */
    public static RasterSamples enhancedPrismaticOpenness(ElevationBand dem, Window window,
            EnhancedPrismaticOpennessOptions options) throws IOException {
        return Archaeology.enhancedPrismaticOpenness(grid(dem), options).compute(dem, window);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeEnhancedPrismaticOpenness(RasterSource dem, Window window, Path target) throws IOException {
        writeEnhancedPrismaticOpenness(TerrainOutput.file(target), new ElevationBand(dem, 0), window,
                EnhancedPrismaticOpennessOptions.DEFAULT);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeEnhancedPrismaticOpenness(ElevationBand dem, Window window, Path target) throws IOException {
        writeEnhancedPrismaticOpenness(TerrainOutput.file(target), dem, window,
                EnhancedPrismaticOpennessOptions.DEFAULT);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem open source, band 0
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeEnhancedPrismaticOpenness(RasterSource dem, Window window,
            EnhancedPrismaticOpennessOptions options, Path target) throws IOException {
        writeEnhancedPrismaticOpenness(TerrainOutput.file(target), new ElevationBand(dem, 0), window, options);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @param target new GeoTIFF path
     * @throws IOException if raster access fails
     */
    public static void writeEnhancedPrismaticOpenness(ElevationBand dem, Window window,
            EnhancedPrismaticOpennessOptions options, Path target) throws IOException {
        writeEnhancedPrismaticOpenness(TerrainOutput.file(target), dem, window, options);
    }

    /**
     * RGB hillshade with two openness overlays.
     * Complete neighbourhoods are required even at zero opacity.
     * @param target output settings and destination
     * @param dem selected elevation band
     * @param window output extent in source pixels
     * @param options sampling and colour settings
     * @throws IOException if raster access fails
     */
    public static void writeEnhancedPrismaticOpenness(TerrainOutput target, ElevationBand dem,
            Window window, EnhancedPrismaticOpennessOptions options) throws IOException {
        Archaeology.enhancedPrismaticOpenness(grid(dem), options).write(dem, window, target);
    }
}
