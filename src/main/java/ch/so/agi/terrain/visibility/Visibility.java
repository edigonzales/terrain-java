package ch.so.agi.terrain.visibility;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.SightLines;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Sight over a bilinear surface between cell centres on a north-up projected metre grid.
 * Keep the source open and unchanged during use. Missing height units imply metres.
 * Masks and NoData apply before band scale and offset. Missing support anywhere along
 * a ray makes it unknown. A tangent is visible. The horizontal radius includes its boundary.
 * Invalid inputs, unrepresentable calculations and oversized requests raise IllegalArgumentException.
 * <p>Raster results are single-band Float64 samples in row order. Values are the number of
 * visible observers, -1 when none are in range and NaN if any in-range result is unknown.
 * Output windows limit targets only. File output requires nearest overviews.
 */
public final class Visibility {
    private final SightLines lines;

    private Visibility(SightLines lines) {
        this.lines = lines;
    }

    /** A location and an eye height above the sampled surface.
     * @param position source easting and northing in metres
     * @param heightMetres finite nonnegative height in metres
     */
    public record Observer(Point position, double heightMetres) {
        /** Checks the observer height. */
        public Observer {
            Objects.requireNonNull(position);
            if (!(heightMetres >= 0 && Double.isFinite(heightMetres))) {
                throw new IllegalArgumentException("--observer-height must be finite and nonnegative");
            }
        }

        /** Uses an eye height of 1.7 m.
         * @param position source position in metres
         */
        public Observer(Point position) {
            this(position, 1.7);
        }
    }

    /** Result for one observer and one target. */
    public enum State {
        /** Beyond the horizontal radius. */ OUT_OF_RANGE,
        /** Required surface heights are missing. */ UNKNOWN,
        /** Terrain rises above the line of sight. */ BLOCKED,
        /** Clear or tangential line of sight. */ VISIBLE
    }

    /** One visibility determination.
     * @param state visibility class
     * @param distanceMetres horizontal distance, even outside the radius
     */
    public record Sight(State state, double distanceMetres) {}

    /** Highest apparent terrain in one direction. Missing support gives NaN for angle and distance.
     * @param azimuthDegrees clockwise from grid north
     * @param elevationDegrees signed angle above the horizontal
     * @param distanceMetres nearest distance attaining the maximum, zero for the limit at the eye
     */
    public record HorizonPoint(double azimuthDegrees, double elevationDegrees, double distanceMetres) {}

    /** Uses band zero and flat geometry.
     * @param dem open elevation source
     * @param radiusMetres finite positive horizontal radius
     * @return a view of the source
     * @throws IOException on catalogue errors
     */
    public static Visibility on(RasterSource dem, double radiusMetres) throws IOException {
        return on(new ElevationBand(dem, 0), radiusMetres);
    }

    /** Uses the selected band and flat geometry.
     * @param band selected elevation band
     * @param radiusMetres finite positive horizontal radius
     * @return a view of the source
     * @throws IOException on catalogue errors
     */
    public static Visibility on(ElevationBand band, double radiusMetres) throws IOException {
        return new Visibility(new SightLines(band, radiusMetres));
    }

    /** Applies curvature without refraction.
     * @param earthRadiusMetres finite positive Earth radius in metres
     * @return a new view with the same search radius
     */
    public Visibility withCurvature(double earthRadiusMetres) {
        return withCurvature(earthRadiusMetres, 0);
    }

    /** Lowers terrain and targets at distance s by (1-k) s² / (2R).
     * @param earthRadiusMetres finite positive Earth radius R in metres
     * @param refractionCoefficient dimensionless k in [0,1]
     * @return a new view with the same search radius
     */
    public Visibility withCurvature(double earthRadiusMetres, double refractionCoefficient) {
        return new Visibility(lines.curved(earthRadiusMetres, refractionCoefficient));
    }

    /** Finds the horizon along each full-radius ray.
     * @param observer eye position
     * @param azimuths distinct directions in [0,360), clockwise from grid north
     * @return immutable results in input order
     * @throws IOException for input errors or interruption
     */
    public List<HorizonPoint> horizon(Observer observer, List<Double> azimuths) throws IOException {
        return lines.horizon(observer, azimuths);
    }

    /** Tests a target on the surface.
     * @param observer eye position
     * @param target position in source metres
     * @return visibility and horizontal distance
     * @throws IOException for input errors or interruption
     */
    public Sight lineOfSight(Observer observer, Point target) throws IOException {
        return lineOfSight(observer, target, 0);
    }

    /** Tests a target above the surface.
     * @param observer eye position
     * @param target position in source metres
     * @param targetHeightMetres finite nonnegative height above the target surface
     * @return visibility and horizontal distance
     * @throws IOException for input errors or interruption
     */
    public Sight lineOfSight(Observer observer, Point target, double targetHeightMetres) throws IOException {
        return lines.sight(observer, target, targetHeightMetres);
    }

    /** Computes visibility classes for targets on the surface.
     * @param observer eye position
     * @param window target cells in the source grid
     * @return one Float64 band, -1 outside the radius and NaN for unknown
     * @throws IOException for I/O errors or interruption
     */
    public RasterSamples viewshed(Observer observer, Window window) throws IOException {
        return viewshed(observer, window, 0);
    }

    /** Computes visibility classes for elevated targets.
     * @param observer eye position
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @return one Float64 band, -1 outside the radius and NaN for unknown
     * @throws IOException for I/O errors or interruption
     */
    public RasterSamples viewshed(Observer observer, Window window, double targetHeightMetres)
            throws IOException {
        return lines.raster(List.of(observer), window, targetHeightMetres, false);
    }

    /** Writes visibility classes for targets on the surface.
     * @param observer eye position
     * @param window target cells in the source grid
     * @param path new GeoTIFF path
     * @throws IOException for I/O errors or interruption
     */
    public void writeViewshed(Observer observer, Window window, Path path) throws IOException {
        writeViewshed(TerrainOutput.file(path), observer, window, 0);
    }

    /** Writes visibility classes for elevated targets.
     * @param observer eye position
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @param path new GeoTIFF path
     * @throws IOException for I/O errors or interruption
     */
    public void writeViewshed(Observer observer, Window window, double targetHeightMetres, Path path)
            throws IOException {
        writeViewshed(TerrainOutput.file(path), observer, window, targetHeightMetres);
    }

    /** Writes visibility classes for targets on the surface.
     * @param output file or tile destination
     * @param observer eye position
     * @param window target cells in the source grid
     * @throws IOException for I/O errors or interruption
     */
    public void writeViewshed(TerrainOutput output, Observer observer, Window window) throws IOException {
        writeViewshed(output, observer, window, 0);
    }

    /** Writes visibility classes for elevated targets.
     * @param output file or tile destination
     * @param observer eye position
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @throws IOException for I/O errors or interruption
     */
    public void writeViewshed(TerrainOutput output, Observer observer,
            Window window, double targetHeightMetres)
            throws IOException {
        lines.writeRaster(output, List.of(observer), window, targetHeightMetres, false);
    }

    /** Computes visible observer counts for targets on the surface.
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @return one Float64 band, -1 outside the radius and NaN for unknown
     * @throws IOException for I/O errors or interruption
     */
    public RasterSamples cumulativeViewshed(List<Observer> observers, Window window) throws IOException {
        return cumulativeViewshed(observers, window, 0);
    }

    /** Computes visible observer counts for elevated targets.
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @return one Float64 band, -1 outside the radius and NaN for unknown
     * @throws IOException for I/O errors or interruption
     */
    public RasterSamples cumulativeViewshed(List<Observer> observers,
            Window window, double targetHeightMetres)
            throws IOException {
        return lines.raster(observers, window, targetHeightMetres, true);
    }

    /** Writes visible observer counts for targets on the surface.
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @param path new GeoTIFF path
     * @throws IOException for I/O errors or interruption
     */
    public void writeCumulativeViewshed(List<Observer> observers, Window window, Path path) throws IOException {
        writeCumulativeViewshed(TerrainOutput.file(path), observers, window, 0);
    }

    /** Writes visible observer counts for elevated targets.
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @param path new GeoTIFF path
     * @throws IOException for I/O errors or interruption
     */
    public void writeCumulativeViewshed(List<Observer> observers,
            Window window, double targetHeightMetres, Path path)
            throws IOException {
        writeCumulativeViewshed(TerrainOutput.file(path), observers, window, targetHeightMetres);
    }

    /** Writes visible observer counts for targets on the surface.
     * @param output file or tile destination
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @throws IOException for I/O errors or interruption
     */
    public void writeCumulativeViewshed(TerrainOutput output, List<Observer> observers, Window window)
            throws IOException {
        writeCumulativeViewshed(output, observers, window, 0);
    }

    /** Writes visible observer counts for elevated targets.
     * @param output file or tile destination
     * @param observers nonempty list of distinct positions with eye heights
     * @param window target cells in the source grid
     * @param targetHeightMetres finite nonnegative target height above the surface
     * @throws IOException for I/O errors or interruption
     */
    public void writeCumulativeViewshed(TerrainOutput output, List<Observer> observers,
            Window window, double targetHeightMetres)
            throws IOException {
        lines.writeRaster(output, observers, window, targetHeightMetres, true);
    }
}
