package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterMetadata;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterSamples;
import ch.so.agi.raster.RasterWriter;
import ch.so.agi.raster.SampleType;
import ch.so.agi.terrain.morphometry.Morphometry;
import ch.so.agi.terrain.morphometry.Morphometry.*;
import ch.so.agi.terrain.relief.Relief;
import ch.so.agi.terrain.relief.Relief.HillshadeOptions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TerrainCliTest {
    @TempDir Path dir;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        out.reset();
        err.reset();
        return TerrainCli.run(args, new PrintStream(out), new PrintStream(err));
    }

    private String ramp() throws IOException {
        return ramp(9);
    }

    private String ramp(int size) throws IOException {
        var input = dir.resolve("ramp.tif");
        var grid = RasterGrid.of(size, size, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Int16, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(input, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var samples = new RasterSamples(SampleType.Int16, w * h);
            for (int i = 0; i < samples.size(); i++) samples.shorts()[i] = (short) (100 + x + i % w);
            return samples;
        });
        return input.toString();
    }

    @Test
    void helpAndUsageErrors() {
        assertEquals(0, run("--help"));
        assertTrue(out.toString().contains("morphometry slope"));
        assertEquals(0, run("morphometry", "slope", "--help"));
        assertTrue(out.toString().contains("--bounds"));
        assertTrue(out.toString().contains("--window"));
        assertEquals(0, err.size());
        assertEquals(1, run());
        assertEquals(1, run("morphometry", "slope", "input.tif"));
        assertEquals(1, run("morphometry", "slope", "input.tif", "--unknown"));
        assertEquals(0, out.size());
        assertTrue(err.toString().contains("Usage"));
    }

    @Test
    void eachCommandDocumentsExactlyItsOptions() {
        assertEquals(0, run("--help"));
        var commands = Pattern.compile("(?m)^terrain ([a-z]+) ([a-z0-9-]+) ").matcher(out.toString());
        var option = Pattern.compile("--[a-z][a-z0-9-]*");
        var names = new HashSet<String>();
        while (commands.find()) {
            String group = commands.group(1), command = commands.group(2);
            assertTrue(names.add(group + " " + command));
            assertEquals(0, run(group, command, "--help"));
            assertEquals(0, err.size());
            var text = out.toString();
            assertTrue(text.startsWith("terrain " + group + " " + command + " "), text);
            var documented = option.matcher(text).results().map(m -> m.group()).collect(Collectors.toSet());
            assertEquals(TerrainCli.allowedOptions(group, command), documented, command);
        }
        assertEquals(52, names.size());
    }

    @Test
    void helpDistinguishesCommandsAndOverviewFilters() {
        assertEquals(0, run("morphometry", "aspect", "--help"));
        assertFalse(out.toString().contains("--unit"));
        assertFalse(out.toString().contains("--z-factor"));
        assertEquals(0, run("relief", "svf", "--help"));
        assertFalse(out.toString().contains("--weights"));
        assertFalse(out.toString().contains("--rays"));
        assertEquals(1, out.toString().lines().filter(line -> line.contains("--radius")).count());
        assertEquals(0, run("relief", "mean-hillshade", "--help"));
        assertTrue(out.toString().contains("--weights"));
        assertEquals(0, run("solar", "shadow-mask", "--help"));
        assertTrue(out.toString().contains("--overview nearest"));
        assertFalse(out.toString().contains("average"));
        assertEquals(0, run("solar", "irradiance", "--help"));
        assertTrue(out.toString().contains("--overview nearest|average"));
    }

    @ParameterizedTest
    @CsvSource({"morphometry,tpi,--radius,nonsense", "morphometry,slope,--z-factor,Infinity",
            "relief,svf,--directions,1.5", "relief,multi-hillshade,--azimuths,'0,bad,180'",
            "morphometry,slope,--tile,'16,x'", "morphometry,slope,--start-tile,21474836480000000000",
            "morphometry,slope,--nodata,invalid", "morphometry,slope,--threads,1e0"})
    void malformedNumberNamesOptionAndBadValue(String group, String command, String key, String value) throws IOException {
        var target = dir.resolve("bad.tif");
        var args = new ArrayList<>(List.of(group, command, ramp(), target.toString(), key, value));
        if (command.equals("svf")) args.addAll(List.of("--radius", "2"));
        assertEquals(1, run(args.toArray(String[]::new)));
        var message = err.toString();
        String invalid = switch (key) {
            case "--azimuths" -> "bad";
            case "--tile" -> "x";
            default -> value;
        };
        assertTrue(message.contains(key) && message.contains("found " + invalid), message);
        assertEquals(0, out.size());
        assertFalse(Files.exists(target));
    }

    @Test
    void syntaxErrorsPrecedeInputAccess() {
        assertEquals(1, run("relief", "svf", "missing.tif", "output.tif"));
        assertTrue(err.toString().contains("--radius"));
        for (var options : List.of("--weights 1", "--radius --band 1", "--radius 3 --radius 4", "--rays 3")) {
            var args = ("relief svf missing.tif output.tif " + options).split(" ");
            assertEquals(1, run(args));
            assertTrue(err.toString().contains(args[4]), err.toString());
            assertFalse(err.toString().contains("missing.tif"));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "--bounds, '2600002,1199994,2600006,1199998'",
            "--bounds, '2600002.2,1199994.1,2600005.9,1199997.9'",
            "--window, '2,2,4,4'"
    })
    void subsetPreservesNeighbours(String option, String value) throws IOException {
        String input = ramp();
        var target = dir.resolve("subset.tif");
        assertEquals(0, run("morphometry", "slope", input, target.toString(), option, value));
        assertTrue(err.toString().contains("assuming metres"));
        try (var result = RasterReader.open(target)) {
            var grid = RasterGrid.from(result.metadata());
            assertEquals(4, grid.width());
            assertEquals(4, grid.height());
            assertEquals(2600002, grid.edgeX(0));
            assertEquals(1199998, grid.edgeY(0));
            for (double angle : result.readBands(0, 0, 4, 4).doubles()) assertEquals(45, angle, 1e-12);
        }
    }

    @Test
    void badBoundsAndUnknownOptionsLeaveNoFile() throws IOException {
        String input = ramp();
        var output = dir.resolve("bad.tif");
        for (String bounds : List.of("0,0,1,1", "0,1,2", "a,b,c,d", "0,0,NaN,1", "1,1,0,0")) {
            assertEquals(1, run("morphometry", "slope", input, output.toString(), "--bounds", bounds));
            assertFalse(err.toString().isBlank());
        }
        for (String window : List.of("-1,0,1,1", "0,0,1,0", "0,0,10,1", "1.5,0,1,1", "0,1,2")) {
            assertEquals(1, run("morphometry", "slope", input, output.toString(), "--window", window));
        }
        assertEquals(1, run("morphometry", "slope", input, output.toString(), "--window", "0,0,1,1",
                "--bounds", "2600002,1199994,2600006,1199998"));
        assertEquals(1, run("morphometry", "slope", input, output.toString(), "--bbox", "2600002,1199994,2600006,1199998"));
        assertEquals(1, run("morphometry", "slope", input, output.toString(), "--other", "value"));
        assertFalse(Files.exists(output));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "slope --method horn --unit percent --z-factor 1.5 --compute-edges",
            "aspect --compute-edges --method horn", "normals --z-factor 2",
            "profile-curvature", "plan-curvature", "tri --method wilson",
            "tpi --shape circle --radius 2", "roughness", "tpi --scales 1,2.5,5 --shape square",
            "geomorphons --radius 5 --inner-radius 1 --flat-angle 3",
            "hillshade --sun-azimuth 110 --sun-elevation 30 --method horn --compute-edges --z-factor 2",
            "multi-hillshade --azimuths 270,1.25,90,0",
            "mean-hillshade --directions 4 --weights 0,1,0,3", "slrm --radius 2 --shape circle",
            "svf --radius 3 --directions 5", "positive-openness --radius 4", "negative-openness --radius 3",
            "asvf --radius 6 --directions 7 --noise 3 --azimuth 90 --anisotropy-level 2 --z-factor 2",
            "vat --general-opacity 30", "simple-red-relief --radius 3",
            "ambient-occlusion --radius 3 --rays 8 --bias 1.5 --bounces 2 --reflectance 0.6",
            "ambient-occlusion --radius 3 --directions 7 --method horizon --z-factor 2"
    })
    void apiAndTiledCliAgree(String command) throws IOException {
        Path source = dir.resolve("two.tif");
        var grid = RasterGrid.of(515, 259, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float64, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY, RasterMetadata.BandMetadata.EMPTY));
        RasterWriter.write(source, metadata, RasterWriter.Options.DEFAULT, (x, y, w, h) -> {
            var data = new RasterSamples(SampleType.Float64, w * h * 2);
            for (int i = 0; i < w * h; i++) {
                int col = x + i % w, row = y + i / w;
                data.doubles()[2*i + 1] = col == 259 && row == 255 ? Double.NaN
                        : 1e8 + (col * col - col * row + row * row) / 512.0 + (col == 256 ? 8 : 0);
            }
            return data;
        });
        var fields = List.of(command.split(" "));
        String name = fields.getFirst();
        String group = switch (name) {
            case "slope", "aspect", "normals", "profile-curvature", "plan-curvature", "tri", "tpi", "roughness", "geomorphons" -> "morphometry";
            default -> "relief";
        };
        var args = new ArrayList<>(List.of(group, name, source.toString(),
                dir.resolve("whole.tif").toString(), "--band", "1"));
        args.addAll(fields.subList(1, fields.size()));
        assertEquals(0, run(args.toArray(String[]::new)), err.toString());
        assertTrue(err.toString().contains("band 1"));
        args.set(3, dir.resolve("part.tif").toString());
        args.addAll(List.of("--window", "3,1,511,258"));
        assertEquals(0, run(args.toArray(String[]::new)), err.toString());
        args.set(3, dir.resolve("bounds.tif").toString());
        args.set(args.size() - 2, "--bounds");
        args.set(args.size() - 1, "2600003,1199741,2600514,1199999");
        assertEquals(0, run(args.toArray(String[]::new)), err.toString());
        try (var input = RasterReader.open(source);
             var whole = RasterReader.open(dir.resolve("whole.tif"));
             var bounds = RasterReader.open(dir.resolve("bounds.tif"));
             var part = RasterReader.open(dir.resolve("part.tif"))) {
            var b = new ElevationBand(input, 1);
            var w = new RasterGrid.Window(3, 1, 511, 258);
            var expected = switch (name) {
                case "slope" -> Morphometry.slope(b, w, new SlopeOptions(GradientMethod.HORN,
                        SlopeUnit.PERCENT, 1.5, Edges.EXTRAPOLATE));
                case "aspect" -> Morphometry.aspect(b, w, GradientMethod.HORN, Edges.EXTRAPOLATE);
                case "normals" -> Morphometry.normals(b, w, GradientMethod.ZEVENBERGEN_THORNE, 2, Edges.STRICT);
                case "profile-curvature" -> Morphometry.profileCurvature(b, w);
                case "plan-curvature" -> Morphometry.planCurvature(b, w);
                case "tri" -> Morphometry.tri(b, w, TriMethod.WILSON);
                case "geomorphons" -> Morphometry.geomorphons(b, w, new GeomorphonOptions(5, 1, 3));
                case "tpi" -> fields.contains("--scales") ? Morphometry.tpi(b, w, List.of(1.,2.5,5.), Shape.SQUARE)
                        : Morphometry.tpi(b, w, 2);
                case "roughness" -> Morphometry.roughness(b, w);
                case "hillshade" -> Relief.hillshade(b, w, 110,
                        new HillshadeOptions(30, GradientMethod.HORN, 2, Edges.EXTRAPOLATE));
                case "multi-hillshade" -> Relief.multiHillshade(b, w,
                        List.of(270.0, 1.25, 90.0, 0.0), HillshadeOptions.DEFAULT);
                case "mean-hillshade" -> Relief.meanHillshade(b, w, Relief.evenAzimuths(4),
                        List.of(0.0, 1.0, 0.0, 3.0), HillshadeOptions.DEFAULT);
                case "slrm" -> Relief.slrm(b, w, 2, Shape.CIRCLE);
                case "svf" -> Relief.svf(b, w, 3, new Relief.SkyViewOptions(5, 0, 1));
                case "positive-openness" -> Relief.positiveOpenness(b, w, 4);
                case "negative-openness" -> Relief.negativeOpenness(b, w, 3);
                case "asvf" -> Relief.asvf(b, w, 6, new Relief.SkyViewOptions(7, 3, 2), 90, 2);
                case "ambient-occlusion" -> Relief.ambientOcclusion(b, w, 3, fields.contains("horizon")
                        ? new Relief.HorizonOptions(7, 1, 2) : new Relief.RaytracingOptions(8, 2, 0.6, 1.5, 1));
                case "vat" -> Relief.vat(b, w, 30);
                case "simple-red-relief" -> Relief.simpleRedRelief(b, w, 3);
                default -> throw new AssertionError(name);
            };
            if (name.equals("simple-red-relief")) {
                assertArrayEquals(expected.bytes(), whole.readBands(3, 1, 511, 258).bytes());
                assertArrayEquals(expected.bytes(), part.readBands(0, 0, 511, 258).bytes());
                assertArrayEquals(expected.bytes(), bounds.readBands(0, 0, 511, 258).bytes());
                assertEquals(2, part.metadata().photometricInterpretation());
                assertEquals(RasterMetadata.Alpha.UNASSOCIATED, part.metadata().alpha());
                assertEquals(SampleType.UInt8, part.metadata().sampleType());
                assertTrue(part.metadata().noData().isEmpty());
                assertEquals(List.of("Red", "Green", "Blue", "Alpha"), part.metadata().bands().stream()
                        .map(band -> band.colorInterpretation().orElseThrow()).toList());
                return;
            }
            assertArrayEquals(expected.doubles(), whole.readBands(3, 1, 511, 258).doubles());
            assertArrayEquals(expected.doubles(), part.readBands(0, 0, 511, 258).doubles());
            assertArrayEquals(expected.doubles(), bounds.readBands(0, 0, 511, 258).doubles());
            assertEquals(part.metadata().geoReference(), bounds.metadata().geoReference());
            var unit = switch (name) {
                case "slope" -> "percent";
                case "aspect", "positive-openness", "negative-openness" -> "degree";
                case "svf", "asvf", "vat", "ambient-occlusion", "geomorphons" -> "1";
                case "normals", "hillshade", "multi-hillshade", "mean-hillshade" -> "1";
                case "profile-curvature", "plan-curvature" -> "1/m";
                default -> "m";
            };
            var names = switch (name) {
                case "geomorphons" -> List.of("geomorphon");
                case "tpi" -> fields.contains("--scales") ? List.of("tpi_1m","tpi_2.5m","tpi_5m") : List.of("tpi");
                case "normals" -> List.of("normal_east", "normal_north", "normal_up");
                case "multi-hillshade" -> List.of("hillshade_az_270", "hillshade_az_1.25",
                        "hillshade_az_90", "hillshade_az_0");
                default -> List.of(name.replace('-', '_'));
            };
            assertEquals(names.size(), part.metadata().bandCount());
            assertEquals(1, part.metadata().photometricInterpretation());
            assertEquals(RasterMetadata.Alpha.NONE, part.metadata().alpha());
            assertEquals(SampleType.Float64, part.metadata().sampleType());
            assertTrue(Double.isNaN(part.metadata().noData().orElseThrow()));
            if (name.equals("slrm")) {
                var across = Relief.slrm(b, new RasterGrid.Window(253, 80, 8, 3), 20);
                for (int i = 0; i < across.size(); i++) {
                    var cell = new RasterGrid.Window(253 + i % 8, 80 + i / 8, 1, 1);
                    assertEquals(across.value(i), Relief.slrm(b, cell, 20).value(0));
                }
            }
            for (int i = 0; i < names.size(); i++) {
                var band = part.metadata().bands().get(i);
                assertEquals(names.get(i), band.description().orElseThrow());
                assertEquals(unit, band.unit().orElseThrow());
            }
        }
    }

    @Test
    void reliefDefaultsMatchExplicitOptions() throws IOException {
        String input = ramp();
        for (String name : List.of("hillshade", "multi-hillshade", "mean-hillshade", "slrm")) {
            Path file = dir.resolve(name + ".tif");
            Path explicit = dir.resolve(name + "-explicit.tif");
            var args = new ArrayList<>(List.of("relief", name, input, file.toString()));
            if (name.equals("slrm")) args.addAll(List.of("--radius", "1"));
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            args.set(3, explicit.toString());
            args.addAll(List.of("--band", "0"));
            if (name.equals("slrm")) {
                args.addAll(List.of("--shape", "square"));
            } else {
                args.addAll(List.of("--method", "zevenbergen-thorne", "--sun-elevation", "35", "--z-factor", "1"));
                if (name.equals("hillshade")) args.addAll(List.of("--sun-azimuth", "315"));
                else args.addAll(List.of("--directions", "16"));
                if (name.equals("mean-hillshade")) args.addAll(List.of("--weights", "1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1"));
            }
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            try (var a = RasterReader.open(file); var b = RasterReader.open(explicit)) {
                assertEquals(a.metadata().bands(), b.metadata().bands());
                assertArrayEquals(a.readBands(0, 0, 9, 9).doubles(), b.readBands(0, 0, 9, 9).doubles());
            }
        }
    }

    @Test
    void archaeologicalDefaultsMatchExplicitOptions() throws IOException {
        String input = ramp(51);
        for (String name : List.of("svf", "asvf", "positive-openness", "negative-openness", "vat", "simple-red-relief")) {
            assertEquals(0, run("relief", name, "--help"));
            assertTrue(out.toString().contains(name));
            Path a = dir.resolve(name + ".tif"), b = dir.resolve(name + "-explicit.tif");
            var args = new ArrayList<>(List.of("relief", name, input, a.toString(), "--window", "25,25,1,1"));
            boolean red = name.equals("simple-red-relief");
            boolean vat = name.equals("vat");
            if (!red && !vat) args.addAll(List.of("--radius", "5"));
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            args.set(3, b.toString());
            args.addAll(List.of("--band", "0"));
            if (red) args.addAll(List.of("--radius", "20"));
            else if (vat) args.addAll(List.of("--preset", "combined", "--general-opacity", "50"));
            else {
                args.addAll(List.of("--directions", "16", "--noise", "0", "--z-factor", "1"));
                if (name.equals("asvf")) args.addAll(List.of("--azimuth", "315", "--anisotropy-level", "1"));
            }
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            try (var first = RasterReader.open(a); var second = RasterReader.open(b)) {
                var expected = first.readBands(0, 0, 1, 1);
                var actual = second.readBands(0, 0, 1, 1);
                assertTrue(Double.isFinite(actual.value(0)));
                if (red) assertEquals(255, actual.value(3));
                for (int i = 0; i < expected.size(); i++) assertEquals(expected.value(i), actual.value(i));
            }
        }
    }

    @Test
    void reliefHelpAndRejectedCombinations() throws IOException {
        for (var args : List.of("--help", "relief --help", "relief multi-hillshade --help")) {
            assertEquals(0, run(args.split(" ")));
            assertTrue(out.toString().contains("--azimuths"));
        }
        assertEquals(1, run("morphometry", "slrm", "--help"));
        assertEquals(1, run("relief", "slope", "--help"));
        String input = ramp();
        Path file = dir.resolve("bad.tif");
        for (String call : List.of("hillshade --sun-azimuth 360", "hillshade --sun-elevation 91",
                "hillshade --sun-azimuth NaN", "hillshade --z-factor 0", "hillshade --unit degree",
                "hillshade -e 2", "hillshade --sun_azimuth 0", "hillshade --directions 1",
                "multi-hillshade --weights 1", "multi-hillshade --directions 0",
                "multi-hillshade --directions 2 --azimuths 0,180", "multi-hillshade --azimuths 10,10",
                "multi-hillshade --azimuths 1,", "multi-hillshade --azimuths 0,-2",
                "mean-hillshade --weights 1,2", "mean-hillshade --azimuths 0,10 --weights 0,0",
                "mean-hillshade --directions 2 --weights 1,-1", "mean-hillshade --sun-azimuth 45",
                "slrm", "slrm --radius-cells 20", "slrm --radius 0.1", "slrm --radius 1 --compute-edges",
                "svf", "svf --radius 2 --noise 4", "svf --radius 2 --azimuth 90",
                "asvf --radius 2 --azimuth 360", "asvf --radius 2 --anisotropy-level 0",
                "positive-openness --radius 3 --compute-edges", "negative-openness --radius 3 --directions 2",
                "svf --radius 2 --radius 3", "svf --svf-radius-px 10", "asvf --radius 3 --asvf_direction 30",
                "vat --preset general --general-opacity 0", "vat --general-opacity 50 --preset flat",
                "vat --general-opacity 101", "vat --general-opacity 0.1", "vat --preset cvat",
                "vat --terrain combined", "vat --z-factor 2", "vat --radius 3", "vat --compute-edges",
                "simple-red-relief --radius NaN", "simple-red-relief --shape circle", "simple-red-relief --compute-edges",
                "slrm --radius 1 --z-factor 1", "slrm --radius 1 --shape ellipse")) {
            var args = new ArrayList<>(List.of(call.split(" ")));
            args.addAll(1, List.of(input, file.toString()));
            args.addFirst("relief");
            assertEquals(1, run(args.toArray(String[]::new)), call);
            assertFalse(err.toString().isBlank());
            assertEquals(0, out.size());
            assertFalse(Files.exists(file));
        }
    }

    @Test
    void explicitSlopeDefaultsPreserveValuesAndMetadata() throws IOException {
        String input = ramp();
        Path a = dir.resolve("default.tif"), b = dir.resolve("explicit.tif");
        assertEquals(0, run("morphometry", "slope", input, a.toString()));
        assertEquals(0, run("morphometry", "slope", input, b.toString(), "--band", "0",
                "--unit", "degree", "--method", "zevenbergen-thorne", "--z-factor", "1e0", "--nodata", "NaN"));
        var percent = dir.resolve("percent.tif");
        assertEquals(0, run("morphometry", "slope", input, percent.toString(), "--unit", "percent"));
        try (var first = RasterReader.open(a); var second = RasterReader.open(b); var ratio = RasterReader.open(percent)) {
            assertEquals(45, first.readBands(4, 4, 1, 1).value(0), 1e-12);
            assertEquals(100, ratio.readBands(4, 4, 1, 1).value(0), 1e-12);
            assertEquals("percent", ratio.metadata().bands().getFirst().unit().orElseThrow());
            assertArrayEquals(first.readBands(0, 0, 9, 9).doubles(), second.readBands(0, 0, 9, 9).doubles());
            assertEquals(first.metadata().bands(), second.metadata().bands());
            assertEquals(first.metadata().geoReference(), second.metadata().geoReference());
            assertEquals(first.metadata().noData(), second.metadata().noData());
        }
    }

    @Test
    void rejectsInapplicableOrMalformedOptions() throws IOException {
        String input = ramp();
        Path output = dir.resolve("invalid.tif");
        for (String call : List.of("tri --method horn", "aspect --z-factor 2", "normals --unit percent",
                "plan-curvature --compute-edges", "roughness --compute-edges", "tpi --radius NaN",
                "tpi --shape square", "tpi --radius 0.2", "slope --band 1", "slope --band -1",
                "slope --band 0 --band 0", "slope -b 0", "slope --compute_edges", "slope --unit",
                "slope --z-factor 0", "normals --z-factor Infinity", "slope --z-factor NaN",
                "aspect --compute-edges --compute-edges", "tri --method --band 0")) {
            var fields = List.of(call.split(" "));
            var args = new ArrayList<>(List.of("morphometry", fields.getFirst(), input, output.toString()));
            args.addAll(fields.subList(1, fields.size()));
            assertEquals(1, run(args.toArray(String[]::new)), call);
            assertFalse(err.toString().isBlank());
            assertFalse(Files.exists(output));
        }
    }

    @Test
    void ambientDefaultsAndErrors() throws IOException {
        String input = ramp();
        String name = "ambient-occlusion";
        assertEquals(0, run("relief", name, "--help"));
        assertTrue(out.toString().contains("--reflectance"));
        for (String method : List.of("raytracing", "horizon")) {
            var file = dir.resolve(method + ".tif");
            var args = new ArrayList<>(List.of("relief", name, input, file.toString(), "--radius", "3"));
            if (method.equals("horizon")) args.addAll(List.of("--method", method));
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            var other = dir.resolve(method + "-explicit.tif");
            args.set(3, other.toString());
            args.addAll(List.of("--band", "0", "--bias", "1", "--z-factor", "1"));
            if (method.equals("horizon")) args.addAll(List.of("--directions", "32"));
            else args.addAll(List.of("--method", method, "--rays", "128", "--bounces", "0"));
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            try (var a = RasterReader.open(file); var b = RasterReader.open(other)) {
                assertArrayEquals(a.readBands(0, 0, 9, 9).doubles(), b.readBands(0, 0, 9, 9).doubles());
            }
        }
        var target = dir.resolve("old.tif");
        assertEquals(1, run("relief", name, input, target.toString()));
        assertTrue(err.toString().contains("--radius"));
        for (String invalid : List.of("--method exact", "--method horizon --rays 128",
                "--method horizon --bounces 0", "--method horizon --reflectance 1", "--directions 32",
                "--reflectance 1", "--bounces 1 --reflectance NaN", "--bounces -1", "--bias Infinity",
                "--method horizon --directions 0", "--z-factor 0", "--rays 2147483648", "--rays 0",
                "--compute-edges", "--noise 0", "--azimuths 45", "-r 8", "--z_factor 2", "--band 1")) {
            var args = new ArrayList<>(List.of("relief", name, input, target.toString(), "--radius", "3"));
            args.addAll(List.of(invalid.split(" ")));
            assertEquals(1, run(args.toArray(String[]::new)), invalid);
            assertFalse(err.toString().isBlank());
            assertFalse(Files.exists(target));
        }
        Files.writeString(target, "original");
        assertEquals(1, run("relief", name, input, target.toString(), "--radius", "3"));
        assertEquals("original", Files.readString(target));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "sky-illumination;--radius 4;--sky-model overcast --directions 32 --method zevenbergen-thorne --z-factor 1",
            "sky-illumination;--radius 4 --compute-shadow;--sun-azimuth 315 --sun-elevation 35 --shadow-weight 0.2 --shadow-distance 4",
            "local-dominance;'';--radii 10,20,1 --angular-resolution 15 --observer-height 1.7",
            "msrm;'';--feature-min 1 --feature-max 20 --scaling-factor 2",
            "mstp;'';--local-scale 2,6,2 --meso-scale 8,16,4 --broad-scale 20,40,10",
            "mstp;--color;--lightness 0.9",
            "e4mstp;'';--local-scale 2,6,2 --meso-scale 8,16,4 --broad-scale 20,40,10 --lightness 0.9 "
                    + "--mstp-opacity 90 --radii 10,20,1 --observer-height 1.7 --angular-resolution 15 "
                    + "--radius 5 --flat-radius 10 --directions 16",
            "pca-multi-hillshade;'';--directions 16 --method zevenbergen-thorne --z-factor 1 --sun-elevation 35 --components 3",
            "pca-multi-hillshade;--color;--clip-sigma 2",
            "enhanced-prismatic-openness;'';--radius 5 --directions 16 --noise 0 --z-factor 1 --method zevenbergen-thorne "
                    + "--sun-elevation 35 --azimuths 315,22.5,90 --openness-opacity 50"
    })
    void reliefDefaultsAndExtents(String command, String required, String defaults) throws IOException {
        var input = ramp(91);
        var a = dir.resolve("implicit.tif");
        var b = dir.resolve("explicit.tif");
        var first = new ArrayList<>(List.of("relief", command, input, a.toString(), "--window", "43,43,5,5"));
        var second = new ArrayList<>(List.of("relief", command, input, b.toString(), "--band", "0",
                "--bounds", "2600043,1199952,2600048,1199957"));
        if (!required.isEmpty()) {
            first.addAll(List.of(required.split(" ")));
            second.addAll(List.of(required.split(" ")));
        }
        second.addAll(List.of(defaults.split(" ")));
        assertEquals(0, run(first.toArray(String[]::new)), err.toString());
        assertEquals(0, run(second.toArray(String[]::new)), err.toString());
        assertEquals(-1, Files.mismatch(a, b));
        assertEquals(0, run("relief", command, "--help"));
        assertTrue(out.toString().contains(defaults.split(" ")[0]));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sky-illumination", "sky-illumination --radius 5 --sun-elevation 35",
            "sky-illumination --radius 2 --compute-shadow --shadow-weight 1",
            "sky-illumination --radius 2 --sky-model cloudy", "sky-illumination --radius 2 --directions 2",
            "sky-illumination --radius 2 --compute-shadow --shadow-distance NaN",
            "local-dominance --radii 1,2", "local-dominance --radii 2,1,1", "local-dominance --observer-height 0",
            "local-dominance --angular-resolution 7", "local-dominance --radii 1,2,0",
            "msrm --feature-min 21", "msrm --scaling-factor 0", "msrm --feature-max Infinity",
            "msrm --compute-edges", "mstp --local-scale 1,10,2", "mstp --lightness 1", "mstp --color --lightness 0",
            "e4mstp --radius 10", "e4mstp --flat-radius 4", "e4mstp --mstp-opacity -1", "e4mstp --lightness 0",
            "e4mstp --local-scale 2,10,1", "e4mstp --radii 1,2,0", "e4mstp --directions 2", "e4mstp --noise 1",
            "e4mstp --observer-height -1", "e4mstp --angular-resolution 7", "e4mstp --compute-edges", "e4mstp --color",
            "e4mstp --nodata 0", "pca-multi-hillshade --directions 65", "pca-multi-hillshade --directions 2",
            "pca-multi-hillshade --directions 4 --components 5", "pca-multi-hillshade --components 0",
            "pca-multi-hillshade --clip-sigma 2", "pca-multi-hillshade --color --components 3",
            "pca-multi-hillshade --color --clip-sigma 0", "pca-multi-hillshade --color --nodata 1",
            "pca-multi-hillshade --azimuths 0,1,2 --directions 3", "pca-multi-hillshade --azimuths 5,6,6",
            "enhanced-prismatic-openness --compute-edges", "enhanced-prismatic-openness --azimuths 1,2",
            "enhanced-prismatic-openness --azimuths 1,1,2", "enhanced-prismatic-openness --azimuths 1,2,360",
            "enhanced-prismatic-openness --openness-opacity 101", "enhanced-prismatic-openness --noise 4",
            "enhanced-prismatic-openness --radius 0", "enhanced-prismatic-openness --sun-elevation -1",
            "enhanced-prismatic-openness --z-factor 0", "enhanced-prismatic-openness --directions 1",
            "enhanced-prismatic-openness --nodata 0", "enhanced-prismatic-openness --cog --overview average",
            "mstp --color --color", "mstp --radius 1", "mstp --band 1", "mstp --broad_scale 30,50,10"})
    void invalidReliefParametersLeaveNoFile(String invocation) throws IOException {
        var parts = invocation.split(" ");
        var target = dir.resolve("out.tif");
        var args = new ArrayList<>(List.of("relief", parts[0], ramp(), target.toString()));
        args.addAll(List.of(parts).subList(1, parts.length));
        assertEquals(1, run(args.toArray(String[]::new)));
        assertTrue(err.toString().contains("terrain:"));
        assertFalse(Files.exists(target));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "e4mstp;--local-scale 1,4,1;--meso-scale 7,15,1;--broad-scale 18,35,5;--lightness 1.5;"
                + "--mstp-opacity 0;--radii 2,5,1;--observer-height 3;--angular-resolution 45;"
                + "--radius 2;--flat-radius 20;--directions 4",
            "enhanced-prismatic-openness;--radius 3;--noise 3;--directions 4;--z-factor 2;"
                + "--method horn;--sun-elevation 10;--azimuths 90,180,270;--openness-opacity 0",
            "pca-multi-hillshade;--components 1;--directions 64;--azimuths 0,180,270;--sun-elevation 60;"
                + "--method horn;--z-factor 2;--compute-edges;--color",
            "pca-multi-hillshade --color;--clip-sigma 4"
    })
    void eachRecipeOptionChangesTheOutput(String invocation) throws IOException {
        String[] variants = invocation.split(";");
        String[] split = variants[0].split(" ");
        var input = "examples/fixtures/solothurn.tif";
        var baseline = dir.resolve("default.tif");
        for (int i = 0; i < variants.length; i++) {
            var file = i == 0 ? baseline : dir.resolve(i + ".tif");
            var args = new ArrayList<>(List.of("relief", split[0], input, file.toString(), "--window", "120,97,33,33"));
            if (split.length == 2) args.add(split[1]);
            if (i > 0) args.addAll(List.of(variants[i].split(" ")));
            assertEquals(0, run(args.toArray(String[]::new)), err.toString());
            if (i > 0) assertNotEquals(-1, Files.mismatch(baseline, file), variants[i]);
        }
    }

    @Test
    void landformDefaultsAndErrors() throws IOException {
        var input = ramp(21);
        for (String operation : List.of("geomorphons", "tpi")) {
            boolean forms = operation.equals("geomorphons");
            String option = forms ? "--radius" : "--scales", value = forms ? "5" : "1,2";
            var a = dir.resolve(operation+".tif");
            var b = dir.resolve(operation+"-explicit.tif");
            assertEquals(0, run("morphometry", operation, "--help"));
            assertTrue(out.toString().contains(forms ? "--inner-radius" : "--scales"));
            assertFalse(out.toString().contains("--compute-edges"));
            assertEquals(0, run("morphometry", operation, input, a.toString(), option, value));
            var args = new ArrayList<>(List.of("morphometry", operation, input, b.toString(), option, value, "--band", "0"));
            args.addAll(forms ? List.of("--inner-radius", "0", "--flat-angle", "1") : List.of("--shape", "circle"));
            assertEquals(0, run(args.toArray(String[]::new)));
            assertEquals(-1, Files.mismatch(a, b));
            assertEquals(1, run("morphometry", operation, input, a.toString(), option, value));
            assertEquals(-1, Files.mismatch(a, b));
        }
        var target = dir.resolve("bad.tif");
        for (String request : List.of("geomorphons", "geomorphons --radius 1", "geomorphons --radius NaN",
                "geomorphons --radius 5 --inner-radius 5", "geomorphons --radius 5 --flat-angle 90",
                "geomorphons --radius 5 --compute-edges", "geomorphons --radius 5 --flat_angle 1",
                "geomorphons --radius 5 --cog --overview average", "geomorphons --radius 5 --shape circle",
                "geomorphons --radius 5 --nodata 10", "geomorphons --radius 5 --band 1",
                "tpi --scales 1,2 --radius 3", "tpi --scales 1", "tpi --scales 1,1", "tpi --scales 2,1",
                "tpi --scales 1,,2", "tpi --scales 1,NaN", "tpi --scales 0.5,2", "tpi --scales 1,2 --band 1",
                "tpi --scales 1,2 --scales 3,4", "tpi --scales 1,2 --compute-edges", "tpi --shape square")) {
            var fields = List.of(request.split(" "));
            var args = new ArrayList<>(List.of("morphometry", fields.getFirst(), input, target.toString()));
            args.addAll(fields.subList(1, fields.size()));
            assertEquals(1, run(args.toArray(String[]::new)), request);
            assertFalse(Files.exists(target));
        }
    }
}
