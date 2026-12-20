package ch.so.agi.terrain.relief;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.SampleType;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;

final class Elevations {
    // The first band is flat. The second stores half metres relative to 100 m.
    static RasterReader open(Path dir, String name, double dx, IntBinaryOperator metres, int maskedX) throws IOException {
        var keys = GeoKeys.projected(2056, OptionalInt.empty());
        short[] entries = keys.sortedDirectoryValues();
        for (int i = 4; i < entries.length; i += 4) if (entries[i] == GeoKeys.RASTER) entries[i + 3] = 2;
        var grid = RasterGrid.of(51, 51, 2600000, 1200000, dx, -1,
                GeoKeys.of(entries, keys.parameterValues(), keys.asciiValues()));
        var scaled = new BandMetadata(Optional.empty(), OptionalDouble.of(0.5), OptionalDouble.of(100),
                Optional.of("m"), Optional.empty());
        var meta = RasterMetadata.numeric(grid, SampleType.Int16, OptionalDouble.of(-9998),
                List.of(BandMetadata.EMPTY, scaled));
        Path path = dir.resolve(name + ".tif");
        RasterWriter.write(path, meta, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Int16, w * h * 2);
            for (int i = 0; i < w * h; i++) {
                data.shorts()[2 * i + 1] = (short) (2 * metres.applyAsInt(x + i % w - 25, y + i / w - 25));
            }
            return data;
        }, (x, y, w, h) -> {
            byte[] mask = new byte[w * h];
            Arrays.fill(mask, (byte) 255);
            if (maskedX >= 0) mask[25 * w + 25 + maskedX] = 0;
            return mask;
        });
        return RasterReader.open(path);
    }
}
