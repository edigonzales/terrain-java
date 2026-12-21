package ch.so.agi.terrain.hydrology;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.Drainage;
import ch.so.agi.terrain.internal.HydroMetrics;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Topographic drainage on a north-up projected metre grid. Keep the source
 * open and stable until computation finishes. Missing elevation units imply metres.
 * Masks and NoData precede band scale and offset. No implicit depression treatment.
 * Every valid outer cell can drain. Diagonal neighbours count even across a corner.
 * Invalid inputs, overflow and requests exceeding the memory budget raise
 * IllegalArgumentException. Only windowed streams and TWI can run without the entire source in memory.
 * The budget is half the maximum heap less 2 MiB. Allow 24 bytes per cell for
 * depth, fill or routed directions, 16 for stopped directions, 37 for breach
 * and 21 for D8 accumulation or watershed (plus 80 bytes per outlet). MFD needs 21 bytes per cell
 * with STOP or 29 with ROUTE. HAND needs 29 bytes per cell with a stream file or 37 with a stream result.
 * A full stream mask needs 16 bytes per cell including the area. Each extra retained result uses 8 bytes per cell.
 */
public final class Hydrology {
    private final Drainage drainage;

    private Hydrology(Drainage drainage) {
        this.drainage = drainage;
    }

    /** Treatment of gaps. Invalid cells never receive flow. */
    public enum NoDataEdge {
        /** Only the outer grid edge is open. */ BARRIER,
        /** Valid cells adjoining gaps are also open. */ OUTLET
    }

    /** Treatment of cells without a lower neighbour. */
    public enum Flats {
        /** Route to a lower slope or open edge by fewest equal-height steps. */ ROUTE,
        /** End every path at the first such cell. */ STOP
    }

    /** Contribution per valid cell, including the target itself. */
    public enum Unit {
        /** Cell count for D8, fractional cell equivalents for MFD. */ CELLS,
        /** Horizontal cell area in square metres. */ M2,
        /** Specific contributing area in metres, using the mean cell spacing as flow width. */ M;

        /** Default contribution unit for D8 and multiple flow. */
        public static final Unit DEFAULT = CELLS;
    }

    /** Inclusive limits on a complete proposed cut. Empty means unlimited.
     * @param maxDepthMetres greatest lowering of any one cell, finite and nonnegative
     * @param maxLengthMetres total horizontal path length, finite and positive
     */
    public record BreachLimits(OptionalDouble maxDepthMetres, OptionalDouble maxLengthMetres) {
        /** Validates both limits. */
        public BreachLimits {
            maxDepthMetres.ifPresent(Hydrology::checkDepth);
            maxLengthMetres.ifPresent(length -> {
                if (!(length > 0 && Double.isFinite(length))) {
                    throw new IllegalArgumentException("--max-length must be positive and finite");
                }
            });
        }
    }

    private static void checkDepth(double depth) {
        if (!(depth >= 0 && Double.isFinite(depth))) {
            throw new IllegalArgumentException("--max-depth must be nonnegative and finite");
        }
    }

    /** Uses band zero with gaps as barriers.
     * @param dem open elevation source
     * @return drainage calculations
     * @throws IOException on catalogue errors
     */
    public static Hydrology on(RasterSource dem) throws IOException {
        return on(dem, NoDataEdge.BARRIER);
    }

    /** Uses band zero.
     * @param dem open elevation source
     * @param edge treatment of gaps
     * @return drainage calculations
     * @throws IOException on catalogue errors
     */
    public static Hydrology on(RasterSource dem, NoDataEdge edge) throws IOException {
        return on(new ElevationBand(dem, 0), edge);
    }

    /** Treats gaps as barriers.
     * @param band selected elevation band
     * @return drainage calculations
     * @throws IOException on catalogue errors
     */
    public static Hydrology on(ElevationBand band) throws IOException {
        return on(band, NoDataEdge.BARRIER);
    }

    /** Uses a selected band and gap rule.
     * @param band selected elevation band
     * @param edge treatment of gaps
     * @return drainage calculations
     * @throws IOException on catalogue errors
     */
    public static Hydrology on(ElevationBand band, NoDataEdge edge) throws IOException {
        return new Hydrology(new Drainage(band, Objects.requireNonNull(edge)));
    }

    /** Retains the gap rule of an elevation result.
     * @param dem filled or breached heights
     * @return drainage calculations
     */
    public static Hydrology on(Result dem) {
        return on(dem, dem.map.edge());
    }

    /** Uses calculated heights directly.
     * @param dem filled or breached heights
     * @param edge treatment of gaps
     * @return drainage calculations
     */
    public static Hydrology on(Result dem, NoDataEdge edge) {
        return new Hydrology(new Drainage(dem.map, Objects.requireNonNull(edge)));
    }

    /** Computes the rise needed to reach the lowest spill to an open edge.
     * @return nonnegative depths in metres, zero outside depressions
     * @throws IOException on input errors or interruption
     */
    public Result depressionDepth() throws IOException {
        return new Result(drainage.depth());
    }

    /** Raises every depression to its spill height.
     * @return filled heights in metres
     * @throws IOException on input errors or interruption
     */
    public Result fillDepressions() throws IOException {
        return new Result(drainage.fill(Double.POSITIVE_INFINITY));
    }

    /** Skips a whole connected depression if its greatest depth exceeds the limit.
     * A group consists of eight-connected cells of positive depth at one spill level.
     * @param maxDepthMetres inclusive, finite and nonnegative
     * @return filled heights in metres
     * @throws IOException on input errors or interruption
     */
    public Result fillDepressions(double maxDepthMetres) throws IOException {
        checkDepth(maxDepthMetres);
        return new Result(drainage.fill(maxDepthMetres));
    }

    /** Cuts a level channel from each closed floor without depth or length limits.
     * @return breached heights in metres
     * @throws IOException on input errors or interruption
     */
    public Result breachDepressions() throws IOException {
        return breachDepressions(new BreachLimits(OptionalDouble.empty(), OptionalDouble.empty()));
    }

    /** Follows the first Priority-Flood path to lower ground or an open edge.
     * Seed open cells in row order and process equal spills in insertion order.
     * Use the first reached cell of each closed flat as its start. Reject a path
     * exceeding either limit without searching for an alternative. Overlapping cuts
     * keep the lowest proposed height. This does not minimise excavation volume.
     * @param limits limits measured on the original surface
     * @return breached heights in metres
     * @throws IOException on input errors or interruption
     */
    public Result breachDepressions(BreachLimits limits) throws IOException {
        return new Result(drainage.breach(Objects.requireNonNull(limits)));
    }

    /** Computes steepest downhill directions and routes across drainable flats.
     * @return D8 directions
     * @throws IOException on input errors or interruption
     */
    public Result flowDirection() throws IOException {
        return flowDirection(Flats.ROUTE);
    }

    /** Codes and tie order are NE 1, E 2, SE 4, S 8, SW 16, W 32, NW 64, N 128.
     * Zero ends a path at an outlet or sink. A lower neighbour takes priority even at the edge.
     * @param flats treatment of cells without a lower neighbour
     * @return D8 directions
     * @throws IOException on input errors or interruption
     */
    public Result flowDirection(Flats flats) throws IOException {
        return new Result(drainage.direction(Objects.requireNonNull(flats)));
    }

    /** Counts cells using band zero.
     * @param directions open source of complete D8 directions
     * @return contributing cells
     * @throws IOException on input errors or interruption
     */
    public static Result flowAccumulation(RasterSource directions) throws IOException {
        return flowAccumulation(directions, 0);
    }

    /** Counts cells in a selected direction band.
     * @param directions open source of complete D8 directions
     * @param band zero-based direction band
     * @return contributing cells
     * @throws IOException on input errors or interruption
     */
    public static Result flowAccumulation(RasterSource directions, int band) throws IOException {
        return flowAccumulation(directions, band, Unit.DEFAULT);
    }

    /** Validates the full network and accumulates contributions downstream.
     * Codes must be dimensionless (unit absent or 1), scale 1, offset 0.
     * Any code used as a NoData marker, broken link or cycle invalidates the input.
     * @param directions open source of complete unscaled D8 directions in the order of {@link #flowDirection(Flats)}
     * @param band zero-based direction band
     * @param unit contribution per cell
     * @return upstream totals including each target itself
     * @throws IOException on input errors or interruption
     */
    public static Result flowAccumulation(RasterSource directions, int band, Unit unit) throws IOException {
        Objects.requireNonNull(unit);
        return new Result(Drainage.directions(directions, band, 0).accumulate(unit, OptionalDouble.empty()));
    }

    /** Counts cells from a computed D8 map.
     * @param directions result of flowDirection
     * @return contributing cells
     * @throws IOException on interruption
     */
    public static Result flowAccumulation(Result directions) throws IOException {
        return flowAccumulation(directions, Unit.DEFAULT);
    }

    /** Accumulates contributions on the original full grid.
     * @param directions result of flowDirection
     * @param unit contribution per cell
     * @return upstream totals including each target itself
     * @throws IOException on interruption
     */
    public static Result flowAccumulation(Result directions, Unit unit) throws IOException {
        return new Result(directions.map.accumulate(unit, OptionalDouble.empty()));
    }

    /** Multiple flow to all lower neighbours in proportion to slope raised to the exponent.
     * @param exponent positive finite power, larger values favour steeper paths
     * @param flats STOP retains contributions without descent. ROUTE follows a single D8 flat step there if possible.
     */
    public record MfdOptions(double exponent, Flats flats) {
        /** Strict downslope FD8 with exponent 1.1. */
        public static final MfdOptions DEFAULT = new MfdOptions(1.1, Flats.STOP);

        /** Checks the exponent and flat rule. */
        public MfdOptions {
            if (!(exponent > 0 && Double.isFinite(exponent))) {
                throw new IllegalArgumentException("--exponent must be positive and finite");
            }
            Objects.requireNonNull(flats);
        }
    }

    /** Accumulates multiple flow directly from heights with {@link MfdOptions#DEFAULT}.
     * @return fractional cell equivalents including each target
     * @throws IOException on I/O errors or interruption
     */
    public Result mfdAccumulation() throws IOException {
        return mfdAccumulation(Unit.DEFAULT);
    }

    /** Accumulates multiple flow with {@link MfdOptions#DEFAULT}.
     * @param unit cell equivalents, horizontal area or specific area
     * @return contributions including each target
     * @throws IOException on I/O errors or interruption
     */
    public Result mfdAccumulation(Unit unit) throws IOException {
        return mfdAccumulation(unit, MfdOptions.DEFAULT);
    }

    /** Splits each contribution between all lower neighbours using normalised powers of gradient.
     * A cell without a receiver retains its entire contribution. The gap rule only affects routed flats.
     * @param unit cell equivalents, horizontal area or specific area using mean cell spacing
     * @param options slope exponent and flat rule
     * @return contributions including each target
     * @throws IOException on I/O errors or interruption
     */
    public Result mfdAccumulation(Unit unit, MfdOptions options) throws IOException {
        return new Result(drainage.mfd(Objects.requireNonNull(unit), OptionalDouble.empty(), options));
    }

    /** Divides multiple-flow contributing area by a fixed width.
     * @param flowWidthMetres positive finite width in metres
     * @param options slope exponent and flat rule
     * @return specific contributing area in metres
     * @throws IOException on I/O errors or interruption
     */
    public Result mfdSpecificContributingArea(double flowWidthMetres, MfdOptions options) throws IOException {
        return new Result(drainage.mfd(Unit.M, width(flowWidthMetres), options));
    }

    /** Builds a full stream mask for use with {@link #hand(Result, Result)}.
     * @param area horizontal contributing area in square metres
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @return stream 1, background 0, NaN for gaps
     * @throws IOException on interruption
     */
    public static Result streams(Result area, double minAreaM2) throws IOException {
        return new Result(area.map.streams(minAreaM2));
    }

    /** Height above the first stream reached along each D8 path, using band 0 in both sources.
     * @param directions complete D8 grid
     * @param streams binary stream mask on the same grid and valid cells
     * @return signed metres, zero on streams and NaN without a reachable stream
     * @throws IOException on I/O errors or interruption
     */
    public Result hand(RasterSource directions, RasterSource streams) throws IOException {
        return hand(directions, 0, streams, 0);
    }

    /** Subtracts the elevation of the first connected stream cell from each source elevation.
     * Both heights come from this DEM. A path derived from a different surface can give negative values.
     * @param directions complete D8 grid
     * @param directionBand zero-based direction index
     * @param streams binary stream mask on the same grid and valid cells
     * @param streamBand zero-based mask index
     * @return signed metres, zero on streams and NaN without a reachable stream
     * @throws IOException on I/O errors or interruption
     */
    public Result hand(RasterSource directions, int directionBand, RasterSource streams, int streamBand) throws IOException {
        return new Result(drainage.hand(directions, directionBand, streams, streamBand));
    }

    /** Height above the first connected stream from band 0.
     * @param directions result of flowDirection
     * @param streams binary stream mask on the same grid and valid cells
     * @return signed metres, zero on streams and NaN without a reachable stream
     * @throws IOException on I/O errors or interruption
     */
    public Result hand(Result directions, RasterSource streams) throws IOException {
        return hand(directions, streams, 0);
    }

    /** Height above the first connected stream from a selected band.
     * @param directions result of flowDirection
     * @param streams binary stream mask on the same grid and valid cells
     * @param streamBand zero-based mask index
     * @return signed metres, zero on streams and NaN without a reachable stream
     * @throws IOException on I/O errors or interruption
     */
    public Result hand(Result directions, RasterSource streams, int streamBand) throws IOException {
        return new Result(drainage.hand(directions.map, streams, streamBand));
    }

    /** Height above the first stream reached along each D8 path.
     * @param directions result of flowDirection
     * @param streams full mask from {@link #streams(Result, double)} on the same grid and valid cells
     * @return signed metres, zero on streams and NaN without a reachable stream
     * @throws IOException on I/O errors or interruption
     */
    public Result hand(Result directions, Result streams) throws IOException {
        return new Result(drainage.hand(directions.map, streams.map));
    }

    /** Search for the nearest stream centre within a circle around each requested point.
     * @param distanceMetres inclusive positive finite radius in metres
     * @param minAreaM2 inclusive positive finite contributing area threshold in square metres
     */
    public record Snap(double distanceMetres, double minAreaM2) {
        /** Checks both limits. */
        public Snap {
            if (!(distanceMetres > 0 && Double.isFinite(distanceMetres))) {
                throw new IllegalArgumentException("--snap-distance must be positive and finite for a stream search");
            }
            HydroMetrics.requireMinimum(minAreaM2);
        }
    }

    /** A selected outlet on the full grid.
     * @param requested original point in the source CRS
     * @param column zero-based source column
     * @param row zero-based source row
     * @param distanceMetres distance to the selected centre in metres, zero without a search
     */
    public record Outlet(Point requested, int column, int row, double distanceMetres) {}

    /** Each valid cell takes the ID of the first selected outlet on its downstream path.
     * @param basins zero-based outlet index, -1 outside, NaN for missing directions
     * @param outlets selected outlets in input order
     */
    public record Watershed(Result basins, List<Outlet> outlets) {
        /** Retains an immutable list of selected outlets. */
        public Watershed {
            outlets = List.copyOf(outlets);
        }
    }

    private static OptionalDouble width(double metres) {
        if (!(metres > 0 && Double.isFinite(metres))) {
            throw new IllegalArgumentException("--flow-width must be positive and finite");
        }
        return OptionalDouble.of(metres);
    }

    private static int outletCount(List<Point> points) {
        if (points.isEmpty()) throw new IllegalArgumentException("Expected at least one outlet");
        return points.size();
    }

    private static Watershed delineate(Drainage.Map directions, List<Point> points, Snap snap) throws IOException {
        var selected = new ArrayList<Outlet>();
        var basins = directions.watershed(points, snap, selected);
        return new Watershed(new Result(basins), selected);
    }

    /** Divides accumulated horizontal area by a constant flow width.
     * @param directions full D8 directions
     * @param flowWidthMetres finite positive flow width in metres
     * @return specific area in metres
     * @throws IOException on I/O errors or interruption
     */
    public static Result specificContributingArea(RasterSource directions, double flowWidthMetres) throws IOException {
        return specificContributingArea(directions, 0, flowWidthMetres);
    }

    /** Divides accumulated horizontal area by a constant flow width.
     * @param directions full D8 directions
     * @param band zero-based input band
     * @param flowWidthMetres finite positive flow width in metres
     * @return specific area in metres
     * @throws IOException on I/O errors or interruption
     */
    public static Result specificContributingArea(RasterSource directions, int band, double flowWidthMetres) throws IOException {
        var breadth = width(flowWidthMetres);
        return new Result(Drainage.directions(directions, band, 0).accumulate(Unit.M, breadth));
    }

    /** Divides accumulated horizontal area by a constant flow width.
     * @param directions full D8 directions
     * @param flowWidthMetres finite positive flow width in metres
     * @return specific area in metres
     * @throws IOException on I/O errors or interruption
     */
    public static Result specificContributingArea(Result directions, double flowWidthMetres) throws IOException {
        var breadth = width(flowWidthMetres);
        return new Result(directions.map.accumulate(Unit.M, breadth));
    }

    /** Uses the containing cells directly. Interior edges select east and south.
     * @param directions full D8 directions
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(RasterSource directions, List<Point> points) throws IOException {
        return watershed(directions, 0, points);
    }

    /** Uses the containing cells directly. Interior edges select east and south.
     * @param directions full D8 directions
     * @param band zero-based input band
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(RasterSource directions, int band, List<Point> points) throws IOException {
        return delineate(Drainage.directions(directions, band, outletCount(points)), points, null);
    }

    /** Uses the containing cells directly. Interior edges select east and south.
     * @param directions full D8 directions
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(Result directions, List<Point> points) throws IOException {
        outletCount(points);
        return delineate(directions.map, points, null);
    }

    /** Selects centres within the search radius, even from a gap inside the grid.
     * @param directions full D8 directions
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @param snap nearest stream search, ties prefer larger area then smaller row and column
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(RasterSource directions, List<Point> points, Snap snap) throws IOException {
        return watershed(directions, 0, points, snap);
    }

    /** Selects centres within the search radius, even from a gap inside the grid.
     * @param directions full D8 directions
     * @param band zero-based input band
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @param snap nearest stream search, ties prefer larger area then smaller row and column
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(RasterSource directions, int band, List<Point> points, Snap snap) throws IOException {
        Objects.requireNonNull(snap);
        return delineate(Drainage.directions(directions, band, outletCount(points)), points, snap);
    }

    /** Selects centres within the search radius, even from a gap inside the grid.
     * @param directions full D8 directions
     * @param points nonempty outlet list in source coordinates, one distinct selected cell per point
     * @param snap nearest stream search, ties prefer larger area then smaller row and column
     * @return basins and selected outlets in list order
     * @throws IOException on I/O errors or interruption
     */
    public static Watershed watershed(Result directions, List<Point> points, Snap snap) throws IOException {
        Objects.requireNonNull(snap);
        outletCount(points);
        return delineate(directions.map, points, snap);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param area horizontal contributing area in m2
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @return one for streams, zero for background, NaN for gaps
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples streams(RasterSource area, Window window, double minAreaM2) throws IOException {
        return streams(area, 0, window, minAreaM2);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param area horizontal contributing area in m2
     * @param band zero-based input band
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @return one for streams, zero for background, NaN for gaps
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples streams(RasterSource area, int band, Window window, double minAreaM2) throws IOException {
        return HydroMetrics.streams(area, band, minAreaM2).samples(window);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param area horizontal contributing area in m2
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @param target new local output file or tile destination
     * @throws IOException on I/O errors or interruption
     */
    public static void writeStreams(RasterSource area, Window window, double minAreaM2, Path target) throws IOException {
        writeStreams(TerrainOutput.file(target), area, 0, window, minAreaM2);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param target new local output file or tile destination
     * @param area horizontal contributing area in m2
     * @param band zero-based input band
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @throws IOException on I/O errors or interruption
     */
    public static void writeStreams(TerrainOutput target, RasterSource area, int band, Window window,
            double minAreaM2) throws IOException {
        HydroMetrics.streams(area, band, minAreaM2).save(target, window);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param area horizontal contributing area in m2
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @return one for streams, zero for background, NaN for gaps
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples streams(Result area, Window window, double minAreaM2) throws IOException {
        return HydroMetrics.streams(area.map, minAreaM2).samples(window);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param area horizontal contributing area in m2
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @param target new local output file or tile destination
     * @throws IOException on I/O errors or interruption
     */
    public static void writeStreams(Result area, Window window, double minAreaM2, Path target) throws IOException {
        writeStreams(TerrainOutput.file(target), area, window, minAreaM2);
    }

    /** Marks cells at or above the minimum contributing area.
     * @param target new local output file or tile destination
     * @param area horizontal contributing area in m2
     * @param window output window on the original grid
     * @param minAreaM2 inclusive positive finite threshold in square metres
     * @throws IOException on I/O errors or interruption
     */
    public static void writeStreams(TerrainOutput target, Result area, Window window, double minAreaM2) throws IOException {
        HydroMetrics.streams(area.map, minAreaM2).save(target, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param window output window on the original grid
     * @return Float64 wetness index, NaN for flat or missing cells
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples twi(RasterSource sca, RasterSource slope, Window window) throws IOException {
        return twi(sca, 0, slope, 0, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param scaBand zero-based specific area band
     * @param slope coincident slope raster in degrees or percent
     * @param slopeBand zero-based slope band
     * @param window output window on the original grid
     * @return Float64 wetness index, NaN for flat or missing cells
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples twi(RasterSource sca, int scaBand, RasterSource slope, int slopeBand,
            Window window) throws IOException {
        return HydroMetrics.twi(sca, scaBand, slope, slopeBand).samples(window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param window output window on the original grid
     * @param target new local output file or tile destination
     * @throws IOException on I/O errors or interruption
     */
    public static void writeTwi(RasterSource sca, RasterSource slope, Window window, Path target) throws IOException {
        writeTwi(TerrainOutput.file(target), sca, 0, slope, 0, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param target new local output file or tile destination
     * @param sca specific contributing area in metres
     * @param scaBand zero-based specific area band
     * @param slope coincident slope raster in degrees or percent
     * @param slopeBand zero-based slope band
     * @param window output window on the original grid
     * @throws IOException on I/O errors or interruption
     */
    public static void writeTwi(TerrainOutput target, RasterSource sca, int scaBand, RasterSource slope,
            int slopeBand, Window window) throws IOException {
        HydroMetrics.twi(sca, scaBand, slope, slopeBand).save(target, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param window output window on the original grid
     * @return Float64 wetness index, NaN for flat or missing cells
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples twi(Result sca, RasterSource slope, Window window) throws IOException {
        return twi(sca, slope, 0, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param slopeBand zero-based slope band
     * @param window output window on the original grid
     * @return Float64 wetness index, NaN for flat or missing cells
     * @throws IOException on I/O errors or interruption
     */
    public static RasterSamples twi(Result sca, RasterSource slope, int slopeBand, Window window) throws IOException {
        return HydroMetrics.twi(sca.map, slope, slopeBand).samples(window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param window output window on the original grid
     * @param target new local output file or tile destination
     * @throws IOException on I/O errors or interruption
     */
    public static void writeTwi(Result sca, RasterSource slope, Window window, Path target) throws IOException {
        writeTwi(TerrainOutput.file(target), sca, slope, 0, window);
    }

    /** Natural log of specific area in metres divided by slope gradient. Flat cells give NaN.
     * @param target new local output file or tile destination
     * @param sca specific contributing area in metres
     * @param slope coincident slope raster in degrees or percent
     * @param slopeBand zero-based slope band
     * @param window output window on the original grid
     * @throws IOException on I/O errors or interruption
     */
    public static void writeTwi(TerrainOutput target, Result sca, RasterSource slope, int slopeBand,
            Window window) throws IOException {
        HydroMetrics.twi(sca.map, slope, slopeBand).save(target, window);
    }

    /** Immutable, source-independent full grid. Windows only select output cells.
     * Cropped direction files may lose inflows or point outside their bounds.
     * Use the complete direction grid for accumulation, watersheds and HAND.
     */
    public static final class Result {
        private final Drainage.Map map;

        private Result(Drainage.Map map) {
            this.map = map;
        }

        /** {@return geometry of the full result} */
        public RasterGrid grid() {
            return map.grid();
        }

        private Window full() {
            return new Window(0, 0, grid().width(), grid().height());
        }

        /** {@return a mutable copy of the full Float64 band, NaN for missing cells}
         * @throws IOException on interruption
         */
        public RasterSamples samples() throws IOException {
            return samples(full());
        }

        /** Copies selected values in row order.
         * @param window target cells on the original grid
         * @return one mutable Float64 band, NaN for missing cells
         * @throws IOException on interruption
         */
        public RasterSamples samples(Window window) throws IOException {
            return map.samples(window);
        }

        /** Writes the full result.
         * @param path new GeoTIFF path
         * @throws IOException on output errors or interruption
         */
        public void write(Path path) throws IOException {
            write(full(), path);
        }

        /** Writes a subset of the completed result.
         * @param window target cells
         * @param path new GeoTIFF path
         * @throws IOException on output errors or interruption
         */
        public void write(Window window, Path path) throws IOException {
            write(TerrainOutput.file(path), window);
        }

        /** Writes to a file or tile directory. Directions, accumulation, streams and watersheds require nearest overviews.
         * @param output destination and writer settings
         * @param window target cells
         * @throws IOException on output errors or interruption
         */
        public void write(TerrainOutput output, Window window) throws IOException {
            map.save(output, window);
        }
    }
}
