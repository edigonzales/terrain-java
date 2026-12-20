package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.terrain.change.Change;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangeCliTest {
    @TempDir Path dir;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private String run(int code, String... args) {
        out.reset();
        err.reset();
        int result = TerrainCli.run(args, new PrintStream(out), new PrintStream(err));
        assertEquals(code, result, Arrays.toString(args) + " " + err);
        if (code != 0) {
            assertEquals(0, out.size());
            assertFalse(err.toString().isBlank());
        }
        return out.toString();
    }

    // Interleaved bands. Different storage blocks, masks, markers, scales and offsets.
    private Path input(boolean old) throws IOException {
        Path path = dir.resolve(old ? "old.tif" : "new.tif");
        var grid = RasterGrid.of(37, 35, 100, 200, 2, -3, GeoKeys.projected(2056, OptionalInt.empty()));
        var selected = new RasterMetadata.BandMetadata(Optional.empty(),
                OptionalDouble.of(old ? 0.5 : 2), OptionalDouble.of(old ? 10 : 20));
        double marker = old ? -777 : -999;
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.of(marker),
                List.of(RasterMetadata.BandMetadata.EMPTY, selected));
        int tile = old ? 16 : 32;
        var options = new RasterWriter.Options(RasterWriter.Container.AUTO, false, TiffCompression.DEFLATE,
                1, tile, tile, RasterWriter.Overview.NEAREST, false);
        RasterWriter.write(path, metadata, options, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, 2 * w * h);
            for (int i = 0; i < w * h; i++) {
                int col = x + i % w, row = y + i / w;
                double raw = old ? col * 2 + 20 : col;
                if (row == 1 && col == (old ? 2 : 1)) raw = marker;
                if (row == 3 && col == 3 && old) raw = Double.NaN;
                data.doubles()[2 * i + 1] = raw;
            }
            return data;
        }, (x, y, w, h) -> {
            var mask = new byte[w * h];
            for (int i = 0; i < mask.length; i++) {
                int col = x + i % w;
                if (col != 18 && col != (old ? 16 : 17)) mask[i] = -1;
            }
            return mask;
        });
        return path;
    }

    private String change(int code, Path a, Path b, Path target, String flags) {
        var args = new ArrayList<>(List.of("change", target == null ? "cut-fill" : "difference", a.toString(), b.toString()));
        if (target != null) args.add(target.toString());
        if (!flags.isEmpty()) args.addAll(List.of(flags.split(" ")));
        return run(code, args.toArray(String[]::new));
    }

    @Test
    void usageAndBadOptions() throws IOException {
        assertTrue(run(0, "--help").contains("change cut-fill"));
        assertTrue(run(0, "change", "--help").contains("change difference"));
        assertFalse(run(0, "change", "cut-fill", "--help").contains("--tile"));
        assertFalse(run(0, "change", "difference", "--help").contains("--threshold"));
        run(1, "change", "difference", "a", "b");
        Path a = input(true), b = input(false), target = dir.resolve("out.tif");
        change(1, a, b, null, "");
        assertTrue(err.toString().contains("--vertical-epsg"));
        String base = "--vertical-epsg 5728 ";
        for (String flag : List.of("--band 0", "--new-band -1", "--old-band 2", "--new-band 1 --new-band 0",
                "--z-factor 1", "--compute-edges", "--bounds 100,195,104,200 --window 1,1,1,1", "--vertical-epsg 5729")) {
            change(1, a, b, target, base + flag);
            change(1, a, b, null, base + flag);
        }
        for (String flag : List.of("--threads 1", "--cog", "--nodata 0", "--threshold NaN",
                "--threshold -1", "--threshold Infinity", "extra.tif")) {
            change(1, a, b, null, base + flag);
        }
        change(1, a, b, target, base + "--threshold 1");
        change(1, a, b, target, base + "--nodata 0");
        assertFalse(Files.exists(target));
        var alias = Files.createSymbolicLink(target, b);
        for (Path file : List.of(a, b, alias)) change(1, a, b, file, base.strip());
        assertTrue(Files.isSymbolicLink(alias));
        try (var files = Files.list(dir)) { assertEquals(3, files.count()); }
    }

    @Test
    void reportAndPartiallyCoveredBounds() throws IOException {
        Path a = input(true), b = input(false);
        String base = "--vertical-epsg 5728 --window 0,0,3,2";
        String zeros = change(0, a, b, null, base);
        assertTrue(err.toString().contains("old has no vertical CRS, using EPSG 5728"));
        assertTrue(err.toString().contains("new band 0"));
        assertEquals(zeros, change(0, a, b, null, base + " --old-band 0 --new-band 0 --threshold 0"));
        assertTrue(zeros.contains("validCells=6"));
        assertTrue(zeros.contains("netM3=0.0"));
        String bands = " --old-band 1 --new-band 1 --threshold 1";
        String report = change(0, a, b, null, base + bands);
        assertEquals("""
                verticalEpsg=5728
                thresholdMetres=1.0
                validCells=4
                missingCells=2
                validAreaM2=24.0
                missingAreaM2=12.0
                cutM3=0.0
                fillM3=12.0
                netM3=12.0
                """, report);
        assertEquals(report, change(0, a, b, null, "--vertical-epsg 5728 --bounds 101,195,105,199" + bands));
        assertTrue(change(0, a, a, null, base + " --old-band 1").contains("cutM3=624.0"));
        assertTrue(change(0, b, b, null, base + " --new-band 1").contains("fillM3=660.0"));
    }

    @Test
    void masksBlocksCogsAndSeparateFiles() throws IOException {
        Path a = input(true), b = input(false);
        String base = "--vertical-epsg 5728 --old-band 1 --new-band 1 --window 1,1,35,33";
        var window = new RasterGrid.Window(1, 1, 35, 33);
        Path api = dir.resolve("api.tif"), cli = dir.resolve("cli.tif");
        try (var old = RasterReader.open(a); var current = RasterReader.open(b)) {
            var pair = Change.between(new ElevationBand(old, 1), new ElevationBand(current, 1), 5728);
            var delta = pair.difference(window);
            for (int i = 0; i < delta.size(); i++) {
                int col = 1 + i % 35;
                boolean missing = i < 2 || i == 72 || col >= 16 && col <= 18;
                assertEquals(missing ? Double.NaN : col, delta.value(i));
            }
            assertEquals(102, pair.cutFill(window).missingCells());
            pair.writeDifference(window, api);
        }
        change(0, a, b, cli, base);
        assertEquals(-1, Files.mismatch(api, cli));
        for (var method : List.of("nearest", "average")) {
            Path direct = dir.resolve(method + ".tif"), staged = dir.resolve(method + "-temp.tif");
            String cog = base + " --cog --tile 16,16 --nodata -333 --overview " + method;
            change(0, a, b, direct, cog + " --threads 1");
            change(0, a, b, staged, cog + " --threads 4 --cog-temp " + dir);
            assertEquals(-1, Files.mismatch(direct, staged));
            try (var r = RasterReader.open(staged); var reference = RasterReader.open(api)) {
                var full = r.readBands(0, 0, 35, 33);
                var expected = reference.readBands(0, 0, 35, 33);
                for (int i = 0; i < full.size(); i++) {
                    assertEquals(Double.isNaN(expected.value(i)) ? -333 : expected.value(i), full.value(i));
                }
                assertEquals(2, r.overviews().size());
                assertEquals(method.equals("nearest") ? -333 : 1.5, r.readOverview(0, 0, 0, 1, 1).value(0));
                assertEquals(method.equals("nearest") ? 33 : 34.25, r.readOverview(1, 8, 8, 1, 1).value(0));
                assertEquals(102, RasterGrid.from(r.metadata()).edgeX(0));
                assertEquals(197, RasterGrid.from(r.metadata()).edgeY(0));
            }
        }
        var parts = dir.resolve("parts");
        change(0, a, b, parts, base + " --tile-files 3,17 --threads 4");
        try (var files = Files.list(parts)) { assertEquals(22, files.count()); }
        assertFalse(Files.exists(parts.resolve("00000005_tile_00005_00000.tif")));
        try (var r = RasterReader.open(parts.resolve("00000023_tile_00011_00001.tif"))) {
            assertEquals(35, r.readBand(0, 1, 15, 1, 1).value(0));
        }
    }
}
