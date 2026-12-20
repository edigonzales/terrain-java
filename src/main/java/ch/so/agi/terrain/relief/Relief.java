package ch.so.agi.terrain.relief;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.internal.Operation;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Numeric relief on north-up projected metre grids. A plain source selects band 0.
 * Supply heights in metres after scale and offset. Keep the source open until return.
 * Windows limit output only. Missing support gives NaN in all bands.
 * Results are caller-owned Float64 values in row-major, pixel-interleaved order.
 * Writers create new tiled GeoTIFFs. Invalid settings cause IllegalArgumentException.
 * Azimuths point towards the light, clockwise from grid north in [0, 360) degrees.
 * Intensities range from 0 to 1 and exclude cast shadows.
 * Direction lists accept 1 to 65535 distinct azimuths. A stack must also fit a
 * default Float64 tile (at most 4095 bands before compression).
 */
public final class Relief {
    private Relief() {}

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
            if (!(sunElevation >= 0 && sunElevation <= 90)) {
                throw new IllegalArgumentException("Sun elevation must be in [0, 90]");
            }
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
        writeMeanHillshade(dem, window, azimuths, Collections.nCopies(azimuths.size(), 1.0), options, target);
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
        Operation.slrm(radiusMetres, shape).write(dem, window, target);
    }
}
