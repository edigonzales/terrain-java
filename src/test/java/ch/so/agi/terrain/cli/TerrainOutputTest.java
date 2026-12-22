package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TerrainOutputTest {
    @TempDir Path dir;

    private Path input() { return dir.resolve("dem.tif"); }

    private void create(int width, int height, RasterWriter.Tiles values) throws IOException {
        var grid = RasterGrid.of(width, height, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(Double.NaN),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(input(), metadata, RasterWriter.Options.DEFAULT, values);
    }

    private void hill() throws IOException {
        create(97, 95, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < z.size(); i++) {
                int c = x + i % w, r = y + i / w;
                z.doubles()[i] = c == 42 && r == 43 ? Double.NaN : Math.sin(r * .1) + (c == 33 ? 10 : c * .1);
            }
            return z;
        });
    }

    private String run(int code, String command, Path output, String flags) {
        var args = new ArrayList<>(List.of(command.split(" ")));
        args.add(input().toString());
        args.add(output.toString());
        if (!flags.isEmpty()) args.addAll(List.of(flags.split(" ")));
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        assertEquals(code, TerrainCli.run(args.toArray(String[]::new), stream, stream), args + " " + log);
        return log.toString();
    }

    @ParameterizedTest
    @CsvSource({"5,5", "256,256", "257,256", "256,257"})
    void cogTempIsValidatedEvenWithoutOverviews(int width, int height) throws IOException {
        create(width, height, (x, y, w, h) -> new RasterSamples(SampleType.Float64, w * h));
        var output = dir.resolve("slope.tif");
        var window = new Window(0, 0, width, height);
        var flags = "--cog --tile 256,256";
        var scratch = Files.createDirectory(dir.resolve("scratch"));
        var direct = dir.resolve("direct.tif");
        run(0, "morphometry slope", direct, flags);
        try (var dem = RasterReader.open(input())) {
            var target = TerrainOutput.file(output).withWriter(new RasterWriter.Options(
                    RasterWriter.Container.BIGTIFF, true, TiffCompression.DEFLATE, 3, 256, 256,
                    RasterWriter.Overview.NEAREST, false));
            for (var invalid : List.of(dir.resolve("missing"), input())) {
                var bad = target.withCogTemp(invalid);
                var failure = assertThrows(IOException.class, () -> Morphometry.writeSlope(
                        bad, new ElevationBand(dem, 0), window, Morphometry.SlopeOptions.DEFAULT));
                var error = run(1, "morphometry slope", output, flags + " --cog-temp " + invalid);
                for (String message : List.of(failure.getMessage(), error)) {
                    assertTrue(message.contains("--cog-temp") && message.contains(invalid.toString()), message);
                }
                assertFalse(Files.exists(output));
            }
        }
        assertFalse(Files.exists(dir.resolve("missing")));
        run(0, "morphometry slope", output, flags + " --cog-temp " + scratch);
        assertEquals(-1, Files.mismatch(direct, output));
        try (var files = Files.list(scratch)) { assertEquals(0, files.count()); }
    }

    @Test
    void cogTempWithoutWritePermission() throws IOException {
        var scratch = Files.createDirectory(dir.resolve("readonly"));
        Assumptions.assumeTrue(scratch.toFile().setWritable(false, false));
        try {
            Assumptions.assumeFalse(Files.isWritable(scratch));
            hill();
            var output = dir.resolve("slope.tif");
            assertTrue(run(1, "morphometry slope", output, "--cog --cog-temp " + scratch).contains("--cog-temp"));
            assertFalse(Files.exists(output));
        } finally {
            scratch.toFile().setWritable(true);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "morphometry slope --compute-edges", "morphometry aspect", "morphometry normals",
        "morphometry profile-curvature", "morphometry plan-curvature", "morphometry tri",
        "morphometry geomorphons --radius 5", "morphometry tpi --scales 1,3,5",
        "morphometry tpi --radius 3", "morphometry roughness", "relief hillshade",
        "relief multi-hillshade --directions 4", "relief mean-hillshade", "relief slrm --radius 4",
        "relief svf --radius 3", "relief asvf --radius 3", "relief positive-openness --radius 3",
        "relief negative-openness --radius 3", "relief vat", "relief simple-red-relief --radius 3",
        "relief ambient-occlusion --radius 3 --rays 16 --bounces 1",
        "relief ambient-occlusion --radius 3 --method horizon",
        "relief sky-illumination --radius 4 --compute-shadow", "relief local-dominance",
        "relief msrm", "relief mstp", "relief mstp --color", "relief e4mstp --local-scale 1,2,1 "
                + "--meso-scale 3,4,1 --broad-scale 5,7,2 --radii 1,4,1 --radius 3 --flat-radius 6",
        "relief pca-multi-hillshade --components 5", "relief pca-multi-hillshade --color",
        "relief enhanced-prismatic-openness"
    })
    void sameResultsAcrossThreadsBlocksAndBothCogPaths(String request) throws IOException {
        hill();
        String[] split = request.split(" --", 2);
        String flags = "--window 1,2,87,89" + (split.length > 1 ? " --" + split[1] : "");
        Path reference = dir.resolve("plain.tif"), direct = dir.resolve("direct.tif"), staged = dir.resolve("staged.tif");
        run(0, split[0], reference, flags);
        String cog = flags + " --cog --tile 32,32";
        run(0, split[0], direct, cog + " --threads 2");
        run(0, split[0], staged, cog + " --threads 4 --cog-temp " + dir);
        assertEquals(-1, Files.mismatch(direct, staged));
        try (var a = RasterReader.open(reference); var b = RasterReader.open(direct)) {
            assertEquals(a.metadata().bands(), b.metadata().bands());
            assertEquals(a.metadata().geoReference(), b.metadata().geoReference());
            var full = a.readBands(0, 0, 87, 89);
            var test = b.readBands(0, 0, 87, 89);
            for (int i = 0; i < full.size(); i++) assertEquals(full.value(i), test.value(i));
            assertEquals(2, b.overviews().size());
            int bands = a.metadata().bandCount();
            for (int k = 0; k < 2; k++) {
                int step = 2 << k, w = Math.ceilDiv(87, step), h = Math.ceilDiv(89, step);
                var reduced = b.readOverview(k, 0, 0, w, h);
                for (int i = 0; i < w * h; i++) {
                    int src = (i / w * 87 + i % w) * step;
                    for (int j = 0; j < bands; j++) assertEquals(full.value(src * bands + j), reduced.value(i * bands + j));
                }
            }
        }
        try (var files = Files.list(dir)) { assertEquals(4, files.count()); }
    }

    @Test
    void scaledSecondBandMaskAndRecursiveAverage() throws IOException {
        var grid = RasterGrid.of(35, 33, 2600000, 1200000, 2, -3, GeoKeys.projected(2056, OptionalInt.empty()));
        var band = new RasterMetadata.BandMetadata(Optional.empty(), OptionalDouble.of(2), OptionalDouble.of(10));
        var metadata = RasterMetadata.numeric(grid, SampleType.Int16, OptionalDouble.of(-1),
                List.of(RasterMetadata.BandMetadata.EMPTY, band));
        RasterWriter.write(input(), metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var raw = new RasterSamples(SampleType.Int16, 2 * w * h);
            for (int i = 0; i < w * h; i++) raw.shorts()[2 * i + 1] = (short) (i % w == 10 ? -1 : i % w);
            return raw;
        }, (x, y, w, h) -> {
            byte[] mask = new byte[w * h];
            for (int i = 0; i < mask.length; i++) if (i % w < 16 || i % w >= 24) mask[i] = -1;
            return mask;
        });
        Path result = dir.resolve("out.tif");
        run(0, "morphometry slope", result, "--band 1 --cog --tile 16,16 --format bigtiff --compression zstd"
                + " --predictor 3 --zstd-level 1 --nodata -9999 --overview average --cog-temp " + dir);
        try (var r = RasterReader.open(result)) {
            assertTrue(r.storage().bigTiff());
            assertEquals(50000, r.storage().compression());
            assertEquals(3, r.storage().predictor());
            assertEquals(-9999, r.metadata().noData().orElseThrow());
            assertEquals(2, r.overviews().size());
            for (int k = 0; k <= 2; k++) {
                int step = 1 << k, w = Math.ceilDiv(35, step), h = Math.ceilDiv(33, step);
                var z = k == 0 ? r.readBands(0, 0, w, h) : r.readOverview(k - 1, 0, 0, w, h);
                for (int i = 0; i < z.size(); i++) {
                    boolean valid = false;
                    for (int x = i % w * step; x < (i % w + 1) * step; x++) {
                        if (x > 0 && x < 34 && Math.abs(x - 10) > 1 && (x < 15 || x > 24)) valid = true;
                    }
                    assertEquals(valid && i / w * step < 32 && (i / w + 1) * step > 1 ? 45 : -9999, z.value(i));
                }
            }
        }
    }

    @Test
    void partialExportPreservesIdsAndDoesNotSkipValidZeros() throws IOException {
        create(290, 242, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < z.size(); i++) {
                int c = x + i % w, r = y + i / w;
                if (c >= 100 && c < 200 && r >= 100 && r < 200 || c == 99 && r == 50) z.doubles()[i] = Double.NaN;
            }
            return z;
        });
        Path parts = Files.createDirectory(dir.resolve("parts")), collision = parts.resolve("00000003_tile_00000_00001.tif");
        Files.writeString(collision, "original");
        String flags = "--tile-files 100,100 --tile 64,64 --threads 4 --cog --nodata -1";
        assertTrue(run(1, "morphometry slope", parts, flags).contains("tile 3"));
        assertEquals("original", Files.readString(collision));
        Files.delete(collision);
        run(0, "morphometry slope", parts, flags + " --start-tile 3");
        try (var source = RasterReader.open(input())) {
            var expected = Morphometry.slope(source, new Window(0, 0, 290, 242));
            for (int i = 0; i < 9; i++) {
                Path path = parts.resolve(String.format(Locale.ROOT, "%08d_tile_%05d_%05d.tif", i, i % 3, i / 3));
                if (i == 4) {
                    assertFalse(Files.exists(path));
                    continue;
                }
                try (var tile = RasterReader.open(path)) {
                    int x = 100 * (i % 3), y = 100 * (i / 3);
                    int w = Math.min(100, 290 - x), h = Math.min(100, 242 - y);
                    assertEquals(w, tile.metadata().width());
                    assertEquals(h, tile.metadata().height());
                    var ref = tile.metadata().geoReference().orElseThrow();
                    assertEquals(2600000 + x, ref.west());
                    assertEquals(1200000 - y, ref.north());
                    var values = tile.readBands(0, 0, w, h);
                    for (int j = 0; j < w * h; j++) {
                        double z = expected.value((y + j / w) * 290 + x + j % w);
                        assertEquals(Double.isNaN(z) ? -1 : z, values.value(j));
                    }
                }
            }
        }
        run(1, "morphometry slope", parts, flags + " --start-tile 9");
        run(0, "morphometry aspect", dir.resolve("empty.tif"), "");
        assertTrue(Files.exists(dir.resolve("empty.tif")));
    }

    @Test
    void defaultsLayoutsAndInputProtection() throws Exception {
        hill();
        Path a = dir.resolve("a.tif"), b = dir.resolve("b.tif");
        run(0, "morphometry slope", a, "");
        run(0, "morphometry slope", b, "--format auto --compression deflate --tile 256,256 --threads 1 --nodata nan --predictor 1");
        assertEquals(-1, Files.mismatch(a, b));
        Path rectangular = dir.resolve("strip.tif");
        run(0, "morphometry slope", rectangular, "--format classic --tile 16,32 --compression none");
        try (var r = RasterReader.open(rectangular)) {
            assertFalse(r.storage().bigTiff());
            assertEquals(16, r.storage().blockWidth());
            assertEquals(32, r.storage().blockHeight());
            assertEquals(1, r.storage().compression());
        }
        byte[] original = Files.readAllBytes(input());
        for (Path path : List.of(input(), Files.createLink(dir.resolve("hard"), input()),
                Files.createSymbolicLink(dir.resolve("soft"), input()))) {
            run(1, "morphometry slope", path, "--cog --tile 16,16 --cog-temp " + dir);
            run(1, "morphometry slope", path, "");
            assertArrayEquals(original, Files.readAllBytes(path));
        }
        try (var reader = RasterReader.open(input()); var pool = Executors.newFixedThreadPool(2)) {
            var out = TerrainOutput.file(dir.resolve("race.tif"));
            var dem = new ElevationBand(reader, 0);
            java.util.concurrent.Callable<Boolean> writer = () -> {
                try {
                    Morphometry.writeSlope(out, dem, new Window(0, 0, 97, 95), SlopeOptions.DEFAULT);
                    return true;
                } catch (IOException collision) {
                    return false;
                }
            };
            var race = pool.invokeAll(List.of(writer, writer));
            assertNotEquals(race.get(0).get(), race.get(1).get());
            assertEquals(-1, Files.mismatch(a, out.path()));
        }
    }

    @Test
    void rejectsCollisionsThatOnlyOccurAtAnOverviewLevel() throws IOException {
        create(35, 35, (x, y, w, h) -> {
            var z = new RasterSamples(SampleType.Float64, w * h);
            for (int i = 0; i < z.size(); i++) z.doubles()[i] = i % w < 2 ? 0 : 2;
            return z;
        });
        // The two central differences across the step give 45 degrees. All other slopes are zero.
        String options = "--cog --tile 16,16 --overview average --nodata 22.5";
        for (String extra : List.of("", " --cog-temp " + dir)) {
            assertTrue(run(1, "morphometry slope", dir.resolve("invalid.tif"), options + extra).contains("Overview"));
            // At columns 2 and 3 the 1 m TPI values are 0.5 and 0. Their mean alone collides.
            assertTrue(run(1, "morphometry tpi", dir.resolve("invalid.tif"),
                    "--scales 1,2 --cog --tile 16,16 --overview average --nodata 0.25" + extra).contains("Overview"));
        }
        try (var files = Files.list(dir)) { assertEquals(List.of(input()), files.toList()); }
    }

    @Test
    void interruptedRaytracingClosesWorkersAndDeletesStagingFiles() throws Exception {
        hill();
        try (var watch = dir.getFileSystem().newWatchService()) {
            dir.register(watch, StandardWatchEventKinds.ENTRY_CREATE);
            var log = new ByteArrayOutputStream();
            var output = new PrintStream(log);
            var task = new java.util.concurrent.FutureTask<>(() -> TerrainCli.run(new String[]{"relief", "ambient-occlusion",
                    input().toString(), dir.resolve("interrupted.tif").toString(), "--threads", "4", "--radius", "4",
                    "--rays", "10000000", "--cog", "--tile", "32,32", "--cog-temp", dir.toString()}, output, output));
            var thread = Thread.ofPlatform().start(task);
            try {
                assertNotNull(watch.poll(5, TimeUnit.SECONDS));
            } finally {
                thread.interrupt();
            }
            assertEquals(1, task.get(5, TimeUnit.SECONDS), log.toString());
            thread.join();
        }
        try (var files = Files.list(dir)) { assertEquals(List.of(input()), files.toList()); }
    }

    @Test
    void colourTilesUseAlphaAndTheRequestedEncoding() throws IOException {
        hill();
        var parts = dir.resolve("colour");
        run(0, "relief simple-red-relief", parts,
                "--tile-files 16,16 --tile 16,16 --compression lzw --predictor 2 --radius 20");
        assertFalse(Files.exists(parts.resolve("00000000_tile_00000_00000.tif")));
        try (var tile = RasterReader.open(parts.resolve("00000008_tile_00001_00001.tif"))) {
            assertEquals(5, tile.storage().compression());
            assertEquals(2, tile.storage().predictor());
            assertEquals(0, tile.readBand(3, 0, 0, 1, 1).value(0));
            assertEquals(255, tile.readBand(3, 5, 5, 1, 1).value(0));
        }
    }

    @Test
    void stackLimitFollowsActualBlockSize() throws IOException {
        hill();
        Path out = dir.resolve("stack.tif");
        run(0, "relief multi-hillshade", out, "--window 2,2,1,1 --directions 4096 --tile 16,16");
        try (var stack = RasterReader.open(out)) { assertEquals(4096, stack.metadata().bandCount()); }
    }

    @Test
    void rejectsInvalidOptionsAndNoDataCollisionWithoutLeavingFiles() throws IOException {
        create(35, 35, (x, y, w, h) -> new RasterSamples(SampleType.Float64, w * h));
        var out = dir.resolve("bad.tif");
        for (String flags : List.of("--compression jpeg", "--format large", "--compression auto", "--tile 15,16",
                "--tile 16,16 --tile 32,32", "--tile 65536,65536", "--cog --tile 32,16", "--cog --tile 1040,1040",
                "--predictor 2", "--compression none --predictor 3", "--zstd-level 2", "--compression zstd --zstd-level 4",
                "--overview nearest", "--threads 0", "--threads -1", "--start-tile 0", "--nodata Infinity",
                "--cog-temp " + dir, "--nodata -0.0", "--cog --tile 16,16 --nodata 0 --cog-temp " + dir)) {
            run(1, "morphometry slope", out, flags);
        }
        for (String cmd : List.of("morphometry aspect", "morphometry normals", "relief simple-red-relief")) {
            run(1, cmd, out, "--cog --overview average");
        }
        run(1, "relief simple-red-relief", out, "--nodata NaN");
        run(1, "morphometry slope", out, "--tile-files 1,0");
        run(1, "morphometry slope", out, "--tile-files 1,2 --cog --cog-temp " + dir);
        assertThrows(IllegalArgumentException.class, () -> TerrainOutput.file(out).withWriter(RasterWriter.Options.DEFAULT.withSparse()));
        try (var files = Files.list(dir)) { assertEquals(List.of(input()), files.toList()); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"geomorphons --radius 5", "tpi --scales 1,2.5,5"})
    void blockSizesAcrossRidgeAndGap(String request) throws IOException {
        hill();
        String[] split = request.split(" ", 2);
        double[] reference = null;
        for (int size : new int[]{256, 64, 16}) {
            var path = dir.resolve(size + ".tif");
            run(0, "morphometry " + split[0], path, split[1] + " --tile " + size + "," + size
                    + " --threads " + (size == 256 ? 1 : 4));
            try (var reader = RasterReader.open(path)) {
                var values = reader.readBands(0, 0, 97, 95).doubles();
                if (reference == null) reference = values;
                else assertArrayEquals(reference, values);
            }
        }
    }

    @Test
    void partialScaleTilesSurviveResumeAndAveraging() throws IOException {
        create(35, 33, (x, y, w, h) -> new RasterSamples(SampleType.Float64, w*h));
        String flags = "--scales 1,5 --tile-files 3,3 --nodata -9999";
        var parts = dir.resolve("parts");
        run(0, "morphometry tpi", parts, flags+" --start-tile 1");
        var first = parts.resolve("00000000_tile_00000_00000.tif");
        assertFalse(Files.exists(first));
        assertTrue(run(1, "morphometry tpi", parts, flags).contains("tile 1"));
        try (var r = RasterReader.open(first)) {
            assertEquals(0, r.readBand(0, 1, 1, 1, 1).value(0));
            assertEquals(-9999, r.readBand(1, 1, 1, 1, 1).value(0));
        }
        var file = dir.resolve("avg.tif");
        run(0, "morphometry tpi", file, "--scales 1,5 --tile 16,16 --cog --overview average");
        try (var r = RasterReader.open(file)) {
            assertArrayEquals(new double[]{0, Double.NaN}, r.readOverview(0, 0, 0, 1, 1).doubles());
        }
        var bad = dir.resolve("bad.tif");
        run(1, "morphometry tpi", bad, "--scales 1,5 --nodata 0");
        assertFalse(Files.exists(bad));
    }
}
