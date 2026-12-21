package ch.so.agi.terrain.solar;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.SolarTerrain;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;
import ch.so.agi.terrain.morphometry.Morphometry.SlopeOptions;
import ch.so.agi.terrain.relief.Relief.SkyModel;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/**
 * Local geometric sunlight over a bilinear elevation surface. Keep the projected metre
 * source open and stable during calculation. Masks and NoData precede scale and offset.
 * Search from each cell centre to the full horizontal radius, even outside output windows.
 * Missing required heights give NaN. No curvature, refraction or solar disc correction.
 * Raster samples are row-major Float64 with components interleaved per cell.
 * Invalid arguments and requests exceeding the heap budget raise IllegalArgumentException.
 */
public final class Solar {
    private final SolarTerrain terrain;
    private static final Instant FIRST = Instant.parse("1900-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("2100-01-01T00:00:00Z");

    private Solar(SolarTerrain terrain) {
        this.terrain = terrain;
    }

    /** Reference location shared by the entire raster.
     * @param latitudeDegrees WGS 84 latitude, north positive, excluding the poles
     * @param longitudeDegrees WGS 84 longitude, east positive, from -180 to 180
     * @param gridConvergenceDegrees clockwise angle from true north to grid north, from -180 to 180
     */
    public record Site(double latitudeDegrees, double longitudeDegrees, double gridConvergenceDegrees) {
        /** Checks all three angles. */
        public Site {
            if (!(Math.abs(latitudeDegrees) < 90)) throw new IllegalArgumentException("--latitude must be in (-90, 90)");
            if (!(Math.abs(longitudeDegrees) <= 180)) throw new IllegalArgumentException("--longitude must be in [-180, 180]");
            if (!(Math.abs(gridConvergenceDegrees) <= 180)) {
                throw new IllegalArgumentException("--grid-convergence must be in [-180, 180]");
            }
        }

        /** Assumes grid north coincides with true north.
         * @param latitudeDegrees WGS 84 latitude
         * @param longitudeDegrees WGS 84 longitude
         */
        public Site(double latitudeDegrees, double longitudeDegrees) {
            this(latitudeDegrees, longitudeDegrees, 0);
        }
    }

    /** Approximate unrefracted solar centre. Vertical directions have NaN azimuths.
     * @param trueAzimuthDegrees clockwise from true north in [0, 360)
     * @param gridAzimuthDegrees clockwise from grid north in [0, 360)
     * @param elevationDegrees signed height above the horizontal in degrees
     */
    public record Position(double trueAzimuthDegrees, double gridAzimuthDegrees, double elevationDegrees) {}

    private static void checkTime(Instant time, boolean end) {
        if (time.getNano() != 0 || time.isBefore(FIRST) || time.isAfter(END) || !end && time.equals(END)) {
            throw new IllegalArgumentException("Expected whole seconds in 1900–2099 UTC (exclusive end may equal " + END + ")");
        }
    }

    /** Half-open UTC interval. Evaluate each section at its midpoint including a shorter final section.
     * @param start inclusive whole second in 1900–2099 UTC
     * @param end exclusive whole second no later than the start of 2100 UTC
     * @param stepSeconds positive maximum section length in seconds
     */
    public record Interval(Instant start, Instant end, int stepSeconds) {
        /** Checks the time range and step. */
        public Interval {
            checkTime(start, false);
            checkTime(end, true);
            if (!end.isAfter(start)) throw new IllegalArgumentException("--end must be after --start");
            if (stepSeconds <= 0) throw new IllegalArgumentException("--step-seconds must be positive");
        }
    }

    /** Open-sky inputs held constant during daylight. Output is per square metre of sloping surface.
     * @param dni direct normal irradiance in W/m², finite and nonnegative
     * @param dhi diffuse horizontal irradiance in W/m², finite and nonnegative
     * @param skyModel diffuse luminance distribution
     * @param directions equally spaced diffuse bearings from grid north, 3 to 65535
     * @param method gradient used for the surface normal
     */
    public record Radiation(double dni, double dhi, SkyModel skyModel, int directions, GradientMethod method) {
        /** Default diffuse distribution. */
        public static final SkyModel DEFAULT_SKY = SkyModel.UNIFORM;
        /** Default number of diffuse bearings. */
        public static final int DEFAULT_DIRECTIONS = 32;

        /** Checks the intensities and sampling options. */
        public Radiation {
            if (!(dni >= 0 && Double.isFinite(dni))) throw new IllegalArgumentException("--dni must be finite and nonnegative");
            if (!(dhi >= 0 && Double.isFinite(dhi))) throw new IllegalArgumentException("--dhi must be finite and nonnegative");
            Objects.requireNonNull(skyModel);
            Objects.requireNonNull(method);
            if (directions < 3 || directions > 65535) throw new IllegalArgumentException("Expected 3 to 65535 --directions");
            if (dhi == 0 && (skyModel != DEFAULT_SKY || directions != DEFAULT_DIRECTIONS)) {
                throw new IllegalArgumentException("Nondefault --sky-model or --directions requires positive --dhi");
            }
        }

        /** Uniform sky, 32 bearings and central differences.
         * @param dni direct normal irradiance in W/m²
         * @param dhi diffuse horizontal irradiance in W/m²
         */
        public Radiation(double dni, double dhi) {
            this(dni, dhi, DEFAULT_SKY, DEFAULT_DIRECTIONS, SlopeOptions.DEFAULT.method());
        }
    }

    /** Computes a solar direction using the USNO approximation with UTC as UT1.
     * @param site reference location
     * @param time whole second in 1900–2099 UTC
     * @return solar azimuths and elevation, including at night
     */
    public static Position position(Site site, Instant time) {
        checkTime(time, false);
        return SolarTerrain.position(site, time);
    }

    /** Uses elevation band zero.
     * @param dem open elevation source
     * @param radiusMetres positive finite horizontal search distance in metres
     * @return a view of the source
     * @throws IOException on catalogue errors
     */
    public static Solar on(RasterSource dem, double radiusMetres) throws IOException {
        return on(new ElevationBand(dem, 0), radiusMetres);
    }

    /** Uses the selected physical elevation band.
     * @param band open source and zero-based band
     * @param radiusMetres positive finite horizontal search distance in metres
     * @return a view of the source
     * @throws IOException on catalogue errors
     */
    public static Solar on(ElevationBand band, double radiusMetres) throws IOException {
        return new Solar(new SolarTerrain(band, radiusMetres));
    }

    /** Returns 1 for shadow including tangency and 0 for visible sun. Nearest overviews only.
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @return interleaved Float64 samples
     * @throws IOException on I/O errors or interruption
     */
    public RasterSamples shadowMask(Window window, double sunAzimuthDegrees, double sunElevationDegrees)
            throws IOException {
        return terrain.snapshot(sunAzimuthDegrees, sunElevationDegrees, null).samples(window);
    }

    /** Returns 1 for shadow including tangency and 0 for visible sun. Nearest overviews only.
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @param path new local GeoTIFF
     * @throws IOException on I/O errors or interruption
     */
    public void writeShadowMask(Window window, double sunAzimuthDegrees, double sunElevationDegrees, Path path)
            throws IOException {
        writeShadowMask(TerrainOutput.file(path), window, sunAzimuthDegrees, sunElevationDegrees);
    }

    /** Returns 1 for shadow including tangency and 0 for visible sun. Nearest overviews only.
     * @param output output destination and writing options
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @throws IOException on I/O errors or interruption
     */
    public void writeShadowMask(TerrainOutput output, Window window,
            double sunAzimuthDegrees, double sunElevationDegrees) throws IOException {
        terrain.snapshot(sunAzimuthDegrees, sunElevationDegrees, null).save(output, window);
    }

    /** Counts hours with the solar centre strictly above zero and the terrain horizon.
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @return interleaved Float64 samples
     * @throws IOException on I/O errors or interruption
     */
    public RasterSamples sunshineDuration(Window window, Site site, Interval interval) throws IOException {
        return terrain.series(site, interval, null).samples(window);
    }

    /** Counts hours with the solar centre strictly above zero and the terrain horizon.
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @param path new local GeoTIFF
     * @throws IOException on I/O errors or interruption
     */
    public void writeSunshineDuration(Window window, Site site, Interval interval, Path path) throws IOException {
        writeSunshineDuration(TerrainOutput.file(path), window, site, interval);
    }

    /** Counts hours with the solar centre strictly above zero and the terrain horizon.
     * @param output output destination and writing options
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @throws IOException on I/O errors or interruption
     */
    public void writeSunshineDuration(TerrainOutput output, Window window, Site site, Interval interval)
            throws IOException {
        terrain.series(site, interval, null).save(output, window);
    }

    /** Computes direct, diffuse and total surface irradiance in W/m², in that order.
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @param light open-sky daylight inputs
     * @return interleaved Float64 samples
     * @throws IOException on I/O errors or interruption
     */
    public RasterSamples irradiance(Window window,
            double sunAzimuthDegrees, double sunElevationDegrees, Radiation light) throws IOException {
        Objects.requireNonNull(light);
        return terrain.snapshot(sunAzimuthDegrees, sunElevationDegrees, light).samples(window);
    }

    /** Computes direct, diffuse and total surface irradiance in W/m², in that order.
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @param light open-sky daylight inputs
     * @param path new local GeoTIFF
     * @throws IOException on I/O errors or interruption
     */
    public void writeIrradiance(Window window,
            double sunAzimuthDegrees, double sunElevationDegrees, Radiation light, Path path) throws IOException {
        writeIrradiance(TerrainOutput.file(path), window, sunAzimuthDegrees, sunElevationDegrees, light);
    }

    /** Computes direct, diffuse and total surface irradiance in W/m², in that order.
     * @param output output destination and writing options
     * @param window output cells on the full source grid
     * @param sunAzimuthDegrees clockwise from grid north in [0, 360)
     * @param sunElevationDegrees above the horizontal from 0 to 90 degrees
     * @param light open-sky daylight inputs
     * @throws IOException on I/O errors or interruption
     */
    public void writeIrradiance(TerrainOutput output, Window window,
            double sunAzimuthDegrees, double sunElevationDegrees, Radiation light) throws IOException {
        Objects.requireNonNull(light);
        terrain.snapshot(sunAzimuthDegrees, sunElevationDegrees, light).save(output, window);
    }

    /** Integrates direct, diffuse and total surface energy in Wh/m², in that order.
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @param light open-sky daylight inputs
     * @return interleaved Float64 samples
     * @throws IOException on I/O errors or interruption
     */
    public RasterSamples irradiation(Window window, Site site, Interval interval, Radiation light) throws IOException {
        Objects.requireNonNull(light);
        return terrain.series(site, interval, light).samples(window);
    }

    /** Integrates direct, diffuse and total surface energy in Wh/m², in that order.
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @param light open-sky daylight inputs
     * @param path new local GeoTIFF
     * @throws IOException on I/O errors or interruption
     */
    public void writeIrradiation(Window window, Site site, Interval interval, Radiation light, Path path)
            throws IOException {
        writeIrradiation(TerrainOutput.file(path), window, site, interval, light);
    }

    /** Integrates direct, diffuse and total surface energy in Wh/m², in that order.
     * @param output output destination and writing options
     * @param window output cells on the full source grid
     * @param site shared reference location
     * @param interval midpoint integration interval
     * @param light open-sky daylight inputs
     * @throws IOException on I/O errors or interruption
     */
    public void writeIrradiation(TerrainOutput output, Window window,
            Site site, Interval interval, Radiation light) throws IOException {
        Objects.requireNonNull(light);
        terrain.series(site, interval, light).save(output, window);
    }
}
