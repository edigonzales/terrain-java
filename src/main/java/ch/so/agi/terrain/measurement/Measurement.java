package ch.so.agi.terrain.measurement;

import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.internal.Mesh;
import ch.so.agi.terrain.internal.Profile;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.util.List;

/**
 * Measurements at full resolution on a north-up projected metre grid. Keep the source
 * open and unchanged during the call. Missing band units imply metres. Masks and NoData
 * apply before band scale and offset. Ambiguous grid Z mappings, invalid arguments,
 * arithmetic overflow and oversized results raise IllegalArgumentException.
 * <p>Except for profiles, measurements span the outer cell centres of a window of
 * at least two rows and columns. Each complete rectangle forms four linear triangles
 * meeting at its mean height. One missing corner excludes the whole rectangle.
 */
public final class Measurement {
    private Measurement() {}

    /** A position in the source CRS.
     * @param x easting in metres
     * @param y northing in metres
     */
    public record Point(double x, double y) {
        /** Requires finite coordinates. */
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y)) {
                throw new IllegalArgumentException("Expected finite line coordinates");
            }
        }
    }

    /** A sample along a profile.
     * @param distanceMetres cumulative horizontal distance
     * @param x easting in metres
     * @param y northing in metres
     * @param elevationMetres physical height, NaN for a gap
     */
    public record Station(double distanceMetres, double x, double y, double elevationMetres) {}

    /** Profile sampling rule. */
    public enum Interpolation {
        /** Interpolate between centres. Every support with positive weight must be valid. */
        BILINEAR,
        /** Use the containing cell. Ties go east and south. */
        NEAREST
    }

    /** Surface measurement in square metres.
     * @param validAreaM2 horizontal area of complete rectangles
     * @param missingAreaM2 horizontal area of excluded rectangles
     * @param surfaceAreaM2 three-dimensional area of the valid triangles
     */
    public record Area(double validAreaM2, double missingAreaM2, double surfaceAreaM2) {}

    /** Volume above a plane in the same height system.
     * @param verticalEpsg vertical CRS code
     * @param validAreaM2 horizontal area of complete rectangles
     * @param missingAreaM2 horizontal area of excluded rectangles
     * @param aboveM3 integral of positive height differences in cubic metres
     */
    public record Volume(int verticalEpsg, double validAreaM2, double missingAreaM2, double aboveM3) {}

    /** Reference plane anchored in world coordinates, independent of the window.
     * @param x anchor easting in metres
     * @param y anchor northing in metres
     * @param z height at the anchor in metres
     * @param eastSlope rise per metre east
     * @param northSlope rise per metre north
     */
    public record Plane(double x, double y, double z, double eastSlope, double northSlope) {
        /** Requires finite coordinates and slopes. */
        public Plane {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || !Double.isFinite(eastSlope) || !Double.isFinite(northSlope)) {
                throw new IllegalArgumentException("Expected finite plane coordinates and slopes");
            }
        }

        /** Creates a horizontal plane.
         * @param z reference height in metres
         * @return plane with zero slopes
         */
        public static Plane horizontal(double z) {
            return new Plane(0, 0, z, 0, 0);
        }
    }

    /** A contour ending at a boundary or junction, or a closed ring.
     * @param elevationMetres level in the source height system
     * @param points immutable ordered vertices, first repeated at the end for a ring
     */
    public record Contour(double elevationMetres, List<Point> points) {
        /** Keeps an immutable copy of the vertices. */
        public Contour {
            points = List.copyOf(points);
        }
    }

    /**
     * Samples at multiples of the spacing and all vertices without restarting at bends.
     * Uses bilinear interpolation.
     * @param dem source, band zero
     * @param line at least two vertices with distinct neighbours
     * @param spacingMetres finite positive horizontal spacing in metres
     * @return immutable stations in traversal order
     * @throws IOException for input errors or interruption
     */
    public static List<Station> profile(RasterSource dem, List<Point> line, double spacingMetres) throws IOException {
        return profile(new ElevationBand(dem, 0), line, spacingMetres);
    }

    /**
     * Samples at multiples of the spacing and all vertices without restarting at bends.
     * Uses bilinear interpolation.
     * @param band selected elevation band
     * @param line at least two vertices with distinct neighbours
     * @param spacingMetres finite positive horizontal spacing in metres
     * @return immutable stations in traversal order
     * @throws IOException for input errors or interruption
     */
    public static List<Station> profile(ElevationBand band, List<Point> line, double spacingMetres) throws IOException {
        return profile(band, line, spacingMetres, Interpolation.BILINEAR);
    }

    /**
     * Samples at multiples of the spacing and all vertices without restarting at bends.
     * @param band selected elevation band
     * @param line at least two vertices with distinct neighbours
     * @param spacingMetres finite positive horizontal spacing in metres
     * @param interpolation profile sampling rule
     * @return immutable stations in traversal order
     * @throws IOException for input errors or interruption
     */
    public static List<Station> profile(ElevationBand band, List<Point> line, double spacingMetres, Interpolation interpolation)
            throws IOException {
        return Profile.sample(band, line, spacingMetres, interpolation);
    }

    /**
     * Sums the three-dimensional triangle areas.
     * @param dem source, band zero
     * @param window source window
     * @return horizontal coverage and sloping area
     * @throws IOException for input errors or interruption
     */
    public static Area surfaceArea(RasterSource dem, Window window) throws IOException {
        return surfaceArea(new ElevationBand(dem, 0), window);
    }

    /**
     * Sums the three-dimensional triangle areas.
     * @param band selected elevation band
     * @param window source window
     * @return horizontal coverage and sloping area
     * @throws IOException for input errors or interruption
     */
    public static Area surfaceArea(ElevationBand band, Window window) throws IOException {
        return new Mesh(band, window).surfaceArea();
    }

    /**
     * Clips each triangle at the plane and integrates the portion above it.
     * Requires a declared upward vertical CRS in metres.
     * @param dem source, band zero
     * @param window source window
     * @param plane reference in the height system of the DEM
     * @return coverage and volume above the plane
     * @throws IOException for input errors or interruption
     */
    public static Volume volume(RasterSource dem, Window window, Plane plane) throws IOException {
        return volume(new ElevationBand(dem, 0), window, plane);
    }

    /**
     * Clips each triangle at the plane and integrates the portion above it.
     * Requires a declared upward vertical CRS in metres.
     * @param band selected elevation band
     * @param window source window
     * @param plane reference in the height system of the DEM
     * @return coverage and volume above the plane
     * @throws IOException for input errors or interruption
     */
    public static Volume volume(ElevationBand band, Window window, Plane plane) throws IOException {
        return new Mesh(band, window).volume(plane, null);
    }

    /**
     * Clips each triangle at the plane and integrates the portion above it.
     * @param band selected elevation band
     * @param window source window
     * @param plane reference in the height system of the DEM
     * @param verticalEpsg upward metre CRS, must match any declared vertical CRS
     * @return coverage and volume above the plane
     * @throws IOException for input errors or interruption
     */
    public static Volume volume(ElevationBand band, Window window, Plane plane, int verticalEpsg) throws IOException {
        return new Mesh(band, window).volume(plane, verticalEpsg);
    }

    /**
     * Traces levels at integer intervals from the base. Equal vertices belong to the high side.
     * Uses a base of zero metres.
     * @param dem source, band zero
     * @param window source window
     * @param intervalMetres finite positive level spacing in metres
     * @return immutable lines by increasing level, split at junctions
     * @throws IOException for input errors or interruption
     */
    public static List<Contour> contours(RasterSource dem, Window window, double intervalMetres) throws IOException {
        return contours(new ElevationBand(dem, 0), window, intervalMetres);
    }

    /**
     * Traces levels at integer intervals from the base. Equal vertices belong to the high side.
     * Uses a base of zero metres.
     * @param band selected elevation band
     * @param window source window
     * @param intervalMetres finite positive level spacing in metres
     * @return immutable lines by increasing level, split at junctions
     * @throws IOException for input errors or interruption
     */
    public static List<Contour> contours(ElevationBand band, Window window, double intervalMetres) throws IOException {
        return contours(band, window, intervalMetres, 0);
    }

    /**
     * Traces levels at integer intervals from the base. Equal vertices belong to the high side.
     * @param band selected elevation band
     * @param window source window
     * @param intervalMetres finite positive level spacing in metres
     * @param baseMetres finite reference level in metres
     * @return immutable lines by increasing level, split at junctions
     * @throws IOException for input errors or interruption
     */
    public static List<Contour> contours(ElevationBand band, Window window, double intervalMetres, double baseMetres)
            throws IOException {
        return new Mesh(band, window).contours(intervalMetres, baseMetres);
    }
}
