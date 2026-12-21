package ch.so.agi.terrain.hydrology;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterSource;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.Drainage;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Global topographic drainage on a north-up projected metre grid. Keep the source
 * open and stable until computation finishes. Missing elevation units imply metres.
 * Masks and NoData precede band scale and offset. No implicit depression treatment.
 * Every valid outer cell can drain. Diagonal neighbours count even across a corner.
 * Invalid inputs, overflow and requests exceeding the memory budget raise
 * IllegalArgumentException. Computations need the whole source in memory.
 * The budget is half the maximum heap less 2 MiB. Allow 24 bytes per cell for
 * depth, fill or routed directions, 16 for stopped directions, 37 for breach
 * and 21 for accumulation. Each additional retained result uses 8 bytes per cell.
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
        /** One cell. */ CELLS,
        /** Horizontal cell area in square metres. */ M2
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
        return flowAccumulation(directions, band, Unit.CELLS);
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
        return new Result(Drainage.accumulate(directions, band, Objects.requireNonNull(unit)));
    }

    /** Counts cells from a computed D8 map.
     * @param directions result of flowDirection
     * @return contributing cells
     * @throws IOException on interruption
     */
    public static Result flowAccumulation(Result directions) throws IOException {
        return flowAccumulation(directions, Unit.CELLS);
    }

    /** Accumulates contributions on the original full grid.
     * @param directions result of flowDirection
     * @param unit contribution per cell
     * @return upstream totals including each target itself
     * @throws IOException on interruption
     */
    public static Result flowAccumulation(Result directions, Unit unit) throws IOException {
        return new Result(Drainage.accumulate(directions.map, Objects.requireNonNull(unit)));
    }

    /** Immutable, source-independent full grid. Windows only select output cells.
     * Cropped direction files may lose inflows or point outside their bounds.
     * Use the complete direction grid for accumulation.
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

        /** Writes to a file or tile directory. Directions and accumulation require nearest overviews.
         * @param output destination and writer settings
         * @param window target cells
         * @throws IOException on output errors or interruption
         */
        public void write(TerrainOutput output, Window window) throws IOException {
            map.save(output, window);
        }
    }
}
