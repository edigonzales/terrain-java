package ch.so.agi.terrain;

import ch.so.agi.raster.RasterWriter.Options;
import ch.so.agi.raster.RasterWriter.Overview;
import ch.so.agi.raster.TiffCompression;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Immutable destination for any terrain calculation. Existing files are never replaced.
 * Start with {@link #file} or {@link #tileFiles}. Keep the source stable until writing completes.
 * @param path local output file or directory for separate tiles
 * @param writer lossless TIFF layout, compression and overview settings
 * @param noData optional numeric output marker in result units, absent for the native NaN or alpha
 * @param threads maximum number of computing workers, at least one
 * @param cogTemp optional directory for a lossless single-file COG staging pass
 * @param parts separate output files if present
 */
public record TerrainOutput(Path path, Options writer, OptionalDouble noData, int threads,
        Optional<Path> cogTemp, Optional<Parts> parts) {
    /**
     * File grid relative to the requested output window. Each core must fit in memory.
     * @param width nominal core width in cells
     * @param height nominal core height in cells
     * @param startTile first zero-based row-major ID to process
     */
    public record Parts(int width, int height, long startTile) {
        /** Checks the core size and ID. */
        public Parts {
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("Expected positive tile file dimensions");
            if (startTile < 0) throw new IllegalArgumentException("Negative start tile");
        }
    }

    /** Checks shared settings. Output type and extent are checked by the calculation. */
    public TerrainOutput {
        Objects.requireNonNull(path);
        Objects.requireNonNull(noData);
        Objects.requireNonNull(cogTemp);
        Objects.requireNonNull(parts);
        if (threads < 1) throw new IllegalArgumentException("Expected a positive thread count");
        if (Double.isInfinite(noData.orElse(Double.NaN))) throw new IllegalArgumentException("Expected finite NoData or NaN");
        if (writer.replaceExisting() || writer.sparse() || writer.compression() == TiffCompression.JPEG) {
            throw new IllegalArgumentException("Terrain requires new, dense, lossless TIFFs");
        }
        if (!writer.cog() && writer.overview() != Overview.NEAREST) {
            throw new IllegalArgumentException("Overview filter requires COG output");
        }
        if (writer.cog() && (writer.tileWidth() != writer.tileHeight() || writer.tileWidth() > 1024)) {
            throw new IllegalArgumentException("COG requires square blocks up to 1024 pixels");
        }
        if (cogTemp.isPresent() && (!writer.cog() || parts.isPresent())) {
            throw new IllegalArgumentException("--cog-temp requires single-file COG output");
        }
    }

    /**
     * Choose a single file.
     * @param path new local GeoTIFF
     * @return serial output using Raster Java defaults
     */
    public static TerrainOutput file(Path path) {
        return new TerrainOutput(path, Options.DEFAULT, OptionalDouble.empty(), 1, Optional.empty(), Optional.empty());
    }

    /**
     * Skip entirely invalid cores. Write each remaining core atomically, preserving earlier files on failure.
     * @param directory local output directory
     * @param width core width in cells, independent of TIFF blocks
     * @param height core height in cells
     * @return serial output starting at tile zero
     */
    public static TerrainOutput tileFiles(Path directory, int width, int height) {
        return new TerrainOutput(directory, Options.DEFAULT, OptionalDouble.empty(), 1, Optional.empty(),
                Optional.of(new Parts(width, height, 0)));
    }

    /**
     * Set the block layout and encoding.
     * @param options lossless writer options. Aspect, normals, geomorphons, visibility, shadow masks, D8 directions, accumulation, watersheds, streams and colour require nearest overviews.
     * @return output with the specified TIFF settings
     */
    public TerrainOutput withWriter(Options options) {
        return new TerrainOutput(path, options, noData, threads, cogTemp, parts);
    }

    /**
     * Set the missing value on disk without changing the calculation.
     * @param marker finite missing value or NaN for all numeric bands. Collisions abort the write.
     * @return output with the specified marker
     */
    public TerrainOutput withNoData(double marker) {
        return new TerrainOutput(path, writer, OptionalDouble.of(marker), threads, cogTemp, parts);
    }

    /**
     * Share a buffered input block between workers.
     * @param count positive worker limit, capped by available processors and rows
     * @return output with the specified worker limit
     */
    public TerrainOutput withThreads(int count) {
        return new TerrainOutput(path, writer, noData, count, cogTemp, parts);
    }

    /**
     * Compute each COG base block only once. The writer validates the directory even
     * when the output fits in one block and no temporary file is needed.
     * @param directory existing writable scratch directory
     * @return single-file COG output with temporary BigTIFF storage
     */
    public TerrainOutput withCogTemp(Path directory) {
        return new TerrainOutput(path, writer, noData, threads, Optional.of(directory), parts);
    }

    /**
     * Start a partial export. Keep source, extent and settings unchanged when resuming.
     * @param id first tile to process. Earlier IDs are neither checked nor modified.
     * @return separate files starting at the given ID
     */
    public TerrainOutput withStartTile(long id) {
        var p = parts.orElseThrow(() -> new IllegalArgumentException("--start-tile requires --tile-files"));
        return new TerrainOutput(path, writer, noData, threads, cogTemp, Optional.of(new Parts(p.width(), p.height(), id)));
    }
}
