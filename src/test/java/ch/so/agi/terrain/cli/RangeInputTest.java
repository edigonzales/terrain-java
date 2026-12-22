package ch.so.agi.terrain.cli;

import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RangeInputTest {
    @TempDir Path dir;
    private HttpServer server;
    private byte[] data;
    private String url;
    private boolean sawOverview;
    private volatile boolean secondPass;
    private final AtomicInteger bytes = new AtomicInteger();
    private final AtomicInteger requests = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        var grid = RasterGrid.of(512, 512, 2600000, 1200000, 1, -1, GeoKeys.projected(2056, OptionalInt.empty()));
        var metadata = RasterMetadata.numeric(grid, SampleType.Float32, OptionalDouble.empty(),
                List.of(RasterMetadata.BandMetadata.EMPTY));
        var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, true, TiffCompression.NONE,
                1, 64, 64, RasterWriter.Overview.NEAREST, false);
        var input = dir.resolve("source.tif");
        RasterWriter.write(input, metadata, options, (x, y, w, h) -> {
            var values = new RasterSamples(SampleType.Float32, w * h);
            for (int i = 0; i < w * h; i++) values.floats()[i] = x + i % w + (y + i / w) % 7;
            return values;
        });
        data = Files.readAllBytes(input);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::respond);
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private void respond(HttpExchange exchange) throws IOException {
        try (exchange) {
            var mode = exchange.getRequestURI().getPath();
            if (mode.equals("/timeout")) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return;
            }
            var range = exchange.getRequestHeaders().getFirst("Range");
            if (range == null || mode.equals("/whole")) {
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            requests.incrementAndGet();
            var bounds = range.substring("bytes=".length()).split("-");
            int start = Integer.parseInt(bounds[0]), end = Math.min(data.length - 1, Integer.parseInt(bounds[1]));
            int length = end - start + 1;
            var headers = exchange.getResponseHeaders();
            headers.set("Content-Range", mode.equals("/bad") ? "bytes 1-2/3" : "bytes " + start + "-" + end + "/" + data.length);
            // The writer closes its temporary overview files before the second base pass.
            if (mode.equals("/second")) {
                try (var files = Files.list(dir)) {
                    boolean reducing = files.anyMatch(p -> p.getFileName().toString().startsWith(".raster-overview-"));
                    if (reducing) sawOverview = true;
                    else if (sawOverview) secondPass = true;
                }
            }
            boolean changed = mode.equals("/changed") && start > 0 || mode.equals("/second") && secondPass;
            headers.set("ETag", changed ? "\"v2\"" : "\"v1\"");
            exchange.sendResponseHeaders(206, length);
            if (mode.equals("/short")) length--;
            bytes.addAndGet(length);
            exchange.getResponseBody().write(data, start, length);
        }
    }

    private void slope(int code, String input, String output, boolean full) {
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        String[] args = {"morphometry", "slope", input, dir.resolve(output).toString(),
                "--window", full ? "0,0,512,512" : "193,129,65,51", "--threads", "2", "--tile", "64,64", "--cog"};
        assertEquals(code, TerrainCli.run(args, stream, stream), log.toString());
        assertFalse(log.toString().contains("secret"));
    }

    @Test
    void readsOnlyRequiredRangesAndRejectsUnstableOrIncompleteInputs() throws IOException {
        slope(0, dir.resolve("source.tif").toString(), "local.tif", false);
        slope(0, url + "/ok", "remote.tif", false);
        assertTrue(requests.get() > 1);
        assertTrue(bytes.get() > 0 && bytes.get() < data.length);
        assertEquals(-1, Files.mismatch(dir.resolve("local.tif"), dir.resolve("remote.tif")));
        for (String mode : List.of("whole", "bad", "short", "changed", "second", "bad url")) {
            bytes.set(0);
            slope(1, url + "/" + mode + "?key=secret", "failed.tif", mode.equals("second"));
        }
        assertTrue(secondPass);
        try (var files = Files.list(dir)) { assertEquals(3, files.count()); }
    }

    @Test
    void pcaScansOnceAcrossOutputBlocksAndCleansUpOnSourceChanges() throws IOException {
        var target = dir.resolve("pca.tif");
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        int single = 0;
        for (String block : List.of("128,128", "32,32")) {
            bytes.set(0);
            String[] args = {"relief", "pca-multi-hillshade", url + "/ok", target.toString(),
                    "--window", "1,1,96,96", "--directions", "3", "--tile", block};
            assertEquals(0, TerrainCli.run(args, stream, stream), log.toString());
            if (single == 0) {
                single = bytes.get();
                assertTrue(single >= 512*512*4);
            } else {
                // Nine output blocks may reread their margins, never nine copies of the whole DEM.
                assertTrue(bytes.get() < 2*single, bytes + " vs " + single);
            }
            Files.delete(target);
        }
        for (String mode : List.of("changed", "second")) {
            String[] args = {"relief", "pca-multi-hillshade", url + "/" + mode, target.toString(),
                    "--directions", "3", "--tile", "128,128", "--cog"};
            assertEquals(1, TerrainCli.run(args, stream, stream), log.toString());
            assertFalse(Files.exists(target));
        }
        assertTrue(secondPass);
        try (var files = Files.list(dir)) { assertEquals(1, files.count()); }
    }

    @Test
    void pairedRemoteInputsAndFailedSecondSurvey() throws IOException {
        var report = new ByteArrayOutputStream();
        var log = new ByteArrayOutputStream();
        for (String input : List.of(dir.resolve("source.tif").toString(), url + "/ok")) {
            report.reset();
            String[] args = {"change", "cut-fill", input, url + "/ok", "--vertical-epsg", "5728"};
            assertEquals(0, TerrainCli.run(args, new PrintStream(report), new PrintStream(log)), log.toString());
            assertTrue(report.toString().contains("validCells=262144"));
            assertTrue(report.toString().contains("netM3=0.0"));
            report.reset();
            args[3] = url + "/changed?key=secret";
            assertEquals(1, TerrainCli.run(args, new PrintStream(report), new PrintStream(log)));
            assertEquals(0, report.size());
            assertFalse(log.toString().contains("secret"));
        }
        try (var files = Files.list(dir)) { assertEquals(1, files.count()); }
    }

    @Test
    void reportsOnlyPrintAfterSuccessfulRemoteRead() {
        for (String command : List.of("measurement profile %s --line 2600001,1199999,2600510,1199490 --spacing 2",
                "measurement surface-area %s", "measurement volume %s --reference-height 4 --vertical-epsg 5728", "measurement contours %s --interval 128",
                "visibility horizon %s --xy 2600256.5,1199743.5 --radius 10 --azimuths 90",
                "visibility line-of-sight %s --xy 2600256.5,1199743.5 --radius 10 --target 2600257,1199744")) {
            for (String mode : List.of("ok", "changed")) {
                var report = new ByteArrayOutputStream();
                var errors = new ByteArrayOutputStream();
                String args = command.formatted(url + "/" + mode + "?key=secret");
                int result = TerrainCli.run(args.split(" "), new PrintStream(report), new PrintStream(errors));
                assertEquals(mode.equals("ok") ? 0 : 1, result, errors.toString());
                assertEquals(mode.equals("ok"), report.size() > 0);
                assertFalse(errors.toString().contains("secret"));
            }
        }
    }

    @Test
    void changedSourceLeavesNoViewshed() {
        var errors = new ByteArrayOutputStream();
        var destination = dir.resolve("incomplete.tif");
        String[] args = {"visibility", "viewshed", url + "/changed?key=secret", destination.toString(),
                "--xy", "2600256.5,1199743.5", "--radius", "10", "--threads", "2"};
        assertEquals(1, TerrainCli.run(args, System.out, new PrintStream(errors)));
        assertFalse(errors.toString().contains("secret"));
        assertFalse(Files.exists(destination));
    }

    @Test
    void timeoutClosesTheRequest() {
        assertThrows(IOException.class, () -> RasterReader.open(URI.create(url + "/timeout"), Duration.ofMillis(50)));
    }

    @Test
    void drainageReadsTheFullStableGridBeforeWriting() throws IOException {
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        String input = dir.resolve("source.tif").toString();
        String d8 = dir.resolve("d8.tif").toString();
        String area = dir.resolve("area.tif").toString();
        String net = dir.resolve("streams.tif").toString();
        assertEquals(0,TerrainCli.run(new String[]{"hydrology","flow-direction",input,d8},stream,stream));
        assertEquals(0,TerrainCli.run(new String[]{"hydrology","flow-accumulation",d8,area,"--unit","m2"},stream,stream));
        assertEquals(0,TerrainCli.run(new String[]{"hydrology","streams",area,net,"--min-area","10"},stream,stream));
        for (String command : List.of("flow-direction","hand","mfd-accumulation")) {
            for (String mode : List.of("local", "ok", "changed")) {
                String source = mode.equals("local") ? input : url + "/" + mode;
                var target = dir.resolve(command+mode+".tif");
                var args = command.equals("hand")
                        ? new String[]{"hydrology",command,source,d8,net,target.toString(),"--window","1,1,17,19"}
                        : new String[]{"hydrology",command,source,target.toString(),"--window","1,1,17,19"};
                assertEquals(mode.equals("changed") ? 1 : 0, TerrainCli.run(args, stream, stream), log.toString());
                if (mode.equals("changed")) assertFalse(Files.exists(target));
            }
            assertEquals(-1, Files.mismatch(dir.resolve(command+"local.tif"), dir.resolve(command+"ok.tif")));
        }
    }

    @Test
    void localHydrologyReadsOnlyTheWindowAndDetectsSourceChanges() throws IOException {
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        String input = dir.resolve("source.tif").toString();
        for (String unit : List.of("m","m2")) {
            var path = dir.resolve("area-"+unit+".tif");
            var d8 = dir.resolve("d8-"+unit+".tif");
            assertEquals(0,TerrainCli.run(new String[]{"hydrology","flow-direction",input,d8.toString()},stream,stream));
            assertEquals(0,TerrainCli.run(new String[]{"hydrology","flow-accumulation",d8.toString(),path.toString(),
                    "--unit",unit,"--compression","none","--tile","64,64"},stream,stream));
            data = Files.readAllBytes(path);
            boolean wet = unit.equals("m");
            var slope = dir.resolve("slope.tif");
            if (wet) assertEquals(0,TerrainCli.run(new String[]{"morphometry","slope",input,slope.toString()},stream,stream));
            for (String mode : List.of("local","ok","changed")) {
                bytes.set(0);
                var source = mode.equals("local") ? path.toString() : url+"/"+mode;
                var target = dir.resolve(unit+mode+".tif");
                var args = wet ? new String[]{"hydrology","twi",source,slope.toString(),target.toString(),"--window","129,257,17,19"}
                        : new String[]{"hydrology","streams",source,target.toString(),"--min-area","10","--window","129,257,17,19"};
                assertEquals(mode.equals("changed") ? 1 : 0,TerrainCli.run(args,stream,stream),log.toString());
                if (mode.equals("ok")) assertTrue(bytes.get() > 0 && bytes.get() < data.length);
                if (mode.equals("changed")) assertFalse(Files.exists(target));
            }
            assertEquals(-1,Files.mismatch(dir.resolve(unit+"local.tif"),dir.resolve(unit+"ok.tif")));
        }
    }

    @Test
    void bufferedTerrainReadsSubsetsAndRejectsChangedSources() throws IOException {
        var log = new ByteArrayOutputStream();
        var stream = new PrintStream(log);
        for (String operation : List.of("geomorphons", "tpi", "shadow-mask")) {
            for (String mode : List.of("local", "ok", "changed")) {
                bytes.set(0);
                boolean forms = operation.equals("geomorphons");
                var source = mode.equals("local") ? dir.resolve("source.tif").toString() : url+"/"+mode;
                var target = dir.resolve(operation+mode+".tif");
                var args = operation.equals("shadow-mask")
                        ? new String[]{"solar",operation,source,target.toString(),"--window","129,257,17,19",
                                "--radius","5","--sun-azimuth","155","--sun-elevation","35"}
                        : new String[]{"morphometry", operation, source, target.toString(), "--window", "129,257,17,19",
                        forms ? "--radius" : "--scales", forms ? "5" : "1,5,10"};
                assertEquals(mode.equals("changed") ? 1 : 0, TerrainCli.run(args, stream, stream), log.toString());
                if (mode.equals("ok")) assertTrue(bytes.get() > 0 && bytes.get() < data.length);
                if (mode.equals("changed")) assertFalse(Files.exists(target));
            }
            assertEquals(-1, Files.mismatch(dir.resolve(operation+"local.tif"), dir.resolve(operation+"ok.tif")));
        }
    }
}
