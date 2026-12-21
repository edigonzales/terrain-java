import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.measurement.Measurement.Point;
import ch.so.agi.terrain.solar.Solar;
import ch.so.agi.terrain.solar.Solar.*;
import ch.so.agi.terrain.visibility.Visibility;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.stream.IntStream;

public class Sunlight {
    // tag::settings[]
    static final Site SITE = new Site(47.21, 7.539243, 0.07354);
    static final Instant JUNE = Instant.parse("2026-06-21T00:00:00Z");
    static final Interval DAY = new Interval(JUNE, JUNE.plusSeconds(86400), 300);
    static final Radiation LIGHT = new Radiation(800, 100);
    static final Window AREA = new Window(113, 89, 65, 65);
    // end::settings[]
    static final int CENTRE = 32*65+32;
    record Sample(double[] shadow, double[] hours) {}
    record Results(double[] ridge, double[] flat, Sample dtm, Sample dsm, double[] steps,
                   double[] horizon, double[] low, double[] high, double[] energy) {}

    public static void main(String[] args) throws IOException {
        var r = run(Path.of("build"));
        System.out.println("Ridge " + Arrays.toString(r.ridge));
        System.out.println("Flat " + Arrays.toString(r.flat));
        for (var p : paths()) System.out.println(p[144]);
        for (var model : new Sample[]{r.dtm,r.dsm})
            System.out.println("Shadow " + model.shadow[121*290+145] + ", minutes " + model.hours[CENTRE]*60);
        System.out.println("Steps " + Arrays.toString(r.steps));
        for (double[] values : new double[][]{r.low, r.high, r.energy})
            System.out.println(Arrays.toString(Arrays.copyOfRange(values, CENTRE*3, CENTRE*3+3)));
    }

    // tag::paths[]
    static Position[][] paths() {
        var december = Instant.parse("2026-12-21T00:00:00Z");
        var paths = new Position[2][289];
        for (int i = 0; i <= 288; i++) {
            paths[0][i] = Solar.position(SITE, JUNE.plusSeconds(i*300L));
            paths[1][i] = Solar.position(SITE, december.plusSeconds(i*300L));
        }
        return paths;
    }
    // end::paths[]

    static Sample sample(RasterReader dem) throws IOException {
        // tag::mask[]
        var terrain = Solar.on(dem, 20);
        var shadow = terrain.shadowMask(new Window(0, 0, 290, 242), 180, 30);
        // end::mask[]
        // tag::hours[]
        var hours = terrain.sunshineDuration(AREA, SITE, DAY);
        // end::hours[]
        return new Sample(shadow.doubles(), hours.doubles());
    }

    static Results run(Path dir) throws IOException {
        // tag::tangent[]
        var ridge = dir.resolve("sun-ridge.tif");
        Lookout.write(ridge, 21, 1, 1, (x,y) -> x == 10 ? 110 : 100);
        double[] classes = new double[3];
        try (var dem = RasterReader.open(ridge)) {
            var first = new Window(0, 0, 1, 1);
            for (int i = 0; i < 3; i++)
                classes[i] = Solar.on(dem, 20).shadowMask(first, 90, 44+i).value(0);
        }
        // end::tangent[]
        // tag::plane[]
        var plane = dir.resolve("sun-plane.tif");
        Lookout.write(plane, 5, 5, 1, (x,y) -> 100);
        double[] flat;
        try (var dem = RasterReader.open(plane)) {
            flat = Solar.on(dem, 2).irradiance(new Window(2, 2, 1, 1), 180, 30, LIGHT).doubles();
        }
        // end::plane[]
        try (var dtm = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"));
             var dsm = RasterReader.open(Path.of("examples/fixtures/solothurn-dsm.tif"))) {
            // tag::steps[]
            var surface = Solar.on(dsm, 20);
            var centre = new Window(145, 121, 1, 1);
            double[] minutes = new double[3];
            int[] steps = {600, 300, 150};
            for (int i = 0; i < steps.length; i++) {
                var day = new Interval(JUNE, DAY.end(), steps[i]);
                minutes[i] = surface.sunshineDuration(centre, SITE, day).value(0)*60;
            }
            var observer = new Visibility.Observer(new Point(2607622.75, 1228789.25), 0);
            var angles = IntStream.range(0, 360).asDoubleStream().boxed().toList();
            var profile = Visibility.on(dsm, 20).horizon(observer, angles);
            // end::steps[]
            // tag::power[]
            var low = surface.irradiance(AREA, 180, 30, LIGHT);
            var high = surface.irradiance(AREA, 180, 60, LIGHT);
            // end::power[]
            // tag::energy[]
            var energy = surface.irradiation(AREA, SITE, DAY, LIGHT);
            // end::energy[]
            return new Results(classes, flat, sample(dtm), sample(dsm), minutes,
                    profile.stream().mapToDouble(Visibility.HorizonPoint::elevationDegrees).toArray(),
                    low.doubles(), high.doubles(), energy.doubles());
        }
    }
}
