package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import ch.so.agi.terrain.internal.Illumination.Sun;
import ch.so.agi.terrain.internal.SightRay.Bearing;
import ch.so.agi.terrain.morphometry.Morphometry.ElevationBand;
import ch.so.agi.terrain.morphometry.Morphometry.GradientMethod;
import ch.so.agi.terrain.relief.Relief.SkyModel;
import ch.so.agi.terrain.solar.Solar.*;
import java.io.IOException;
import java.time.Instant;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;

/** Fixed solar geometry shared by all output windows of a request. */
public final class SolarTerrain {
    private final Elevation dem;
    private final RasterGrid grid;
    private final double radius, dx, dy;

    public SolarTerrain(ElevationBand band, double radius) throws IOException {
        Operation.requirePositive(radius, "--radius");
        dem = Elevation.survey("DEM", band, CrsCatalog.load());
        grid = dem.grid;
        this.radius = radius;
        dx = grid.reference().stepX();
        dy = -grid.reference().stepY();
    }

    private static double wrap(double angle) {
        double value = angle % 360;
        if (value < 0) value += 360;
        return value == 360 ? 0 : value + 0.0;
    }

    // https://aa.usno.navy.mil/faq/sun_approx and /faq/alt_az. UTC approximates UT1.
    public static Position position(Site site, Instant time) {
        long seconds = time.getEpochSecond();
        double fraction = time.getNano() * 1e-9;
        double days = (seconds - 946728000L + fraction) / 86400;
        double g = Math.toRadians(357.529 + .98560028 * days);
        double q = 280.459 + .98564736 * days;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + .020 * Math.sin(2*g));
        double e = Math.toRadians(23.439 - .00000036 * days);
        double ra = Math.toDegrees(Math.atan2(Math.cos(e)*Math.sin(l), Math.cos(l)));
        double dec = Math.asin(Math.sin(e)*Math.sin(l));
        double lat = Math.toRadians(site.latitudeDegrees());
        double utc = Math.floorMod(seconds, 86400) + fraction;
        double hour = Math.toRadians(wrap(utc/240 - 180 + site.longitudeDegrees() + q - ra));
        double east = -Math.cos(dec)*Math.sin(hour);
        double north = Math.cos(lat)*Math.sin(dec) - Math.sin(lat)*Math.cos(dec)*Math.cos(hour);
        double up = Math.sin(lat)*Math.sin(dec) + Math.cos(lat)*Math.cos(dec)*Math.cos(hour);
        double horizontal = Math.hypot(east, north);
        double elevation = Math.toDegrees(Math.atan2(up, horizontal));
        double azimuth = Math.abs(elevation) == 90 ? Double.NaN : wrap(Math.toDegrees(Math.atan2(east, north)));
        return new Position(azimuth, wrap(azimuth - site.gridConvergenceDegrees()), elevation);
    }

    public Request snapshot(double azimuth, double elevation, Radiation light) throws IOException {
        if (!(azimuth >= 0 && azimuth < 360)) throw new IllegalArgumentException("--sun-azimuth must be in [0, 360)");
        if (!(elevation >= 0 && elevation <= 90)) throw new IllegalArgumentException("--sun-elevation must be in [0, 90]");
        var request = new Request(light, false, 1);
        request.add(azimuth, elevation, 3600);
        return request;
    }

    public Request series(Site site, Interval period, Radiation light) throws IOException {
        Objects.requireNonNull(site);
        long duration = period.end().getEpochSecond() - period.start().getEpochSecond();
        var request = new Request(light, true, 1 + (duration-1) / period.stepSeconds());
        for (long i = 0; i < duration; i += period.stepSeconds()) {
            Elevation.checkInterrupted();
            int length = (int) Math.min(duration-i, period.stepSeconds());
            Instant middle = period.start().plusSeconds(i).plusMillis(500L * length);
            var sun = position(site, middle);
            request.add(sun.gridAzimuthDegrees(), sun.elevationDegrees(), length);
        }
        return request;
    }

    private record Beam(Bearing bearing, Sun sun, double height, int seconds) {}
    private record Sky(Bearing bearing, double east, double north) {}

    public final class Request extends Calculation {
        private final Radiation light;
        private final boolean timed;
        private final Beam[] beams;
        private final Sky[] sky;
        private final long reserved;
        private int count;
        private long daylight;

        private Request(Radiation light, boolean timed, long sections) throws IOException {
            this.light = light;
            this.timed = timed;
            int directions = light == null || light.dhi() == 0 ? 0 : light.directions();
            // Include array references and the three records per time step even if every step is sunny.
            long slots = light != null && light.dni() == 0 ? 0 : sections;
            reserved = slots * 160 + directions * 112L + 256;
            long budget = Elevation.resultBudget();
            if (sections > Integer.MAX_VALUE-8 || reserved > budget) {
                throw new IllegalArgumentException(sections + " solar steps need " + reserved + " bytes, budget "
                        + budget + ", maximum " + (Integer.MAX_VALUE-8) + " steps. Increase --step-seconds or shorten interval");
            }
            beams = new Beam[(int) slots];
            sky = new Sky[directions];
            for (int i = 0; i < directions; i++) {
                if ((i & 255) == 0) Elevation.checkInterrupted();
                double a = i * 360.0 / directions;
                var direction = Sun.at(a, 0);
                sky[i] = new Sky(Bearing.at(grid, radius, a), direction.east(), direction.north());
            }
        }

        private void add(double angle, double height, int seconds) {
            if (height <= 0) return;
            daylight += seconds;
            if (beams.length == 0) return;
            double a = height == 90 ? 0 : angle;
            var bearing = height == 90 ? null : Bearing.at(grid, radius, a);
            beams[count++] = new Beam(bearing, Sun.at(a, height), height, seconds);
        }

        private boolean mask() {
            return !timed && light == null;
        }

        public RasterSamples samples(Window window) throws IOException {
            dem.checkWindow(window);
            return compute(window, null, 1);
        }

        public void save(TerrainOutput target, Window window) throws IOException {
            dem.checkWindow(window);
            double marker = target.noData().orElse(Double.NaN);
            if (mask() && target.writer().overview() != RasterWriter.Overview.NEAREST) {
                throw new IllegalArgumentException("Shadow mask requires --overview nearest");
            }
            if (mask() && (marker == 0 || marker == 1)) throw new IllegalArgumentException("NoData conflicts with shadow class");
            if (marker == 0) throw new IllegalArgumentException("Zero is a valid solar result");
            write(target, window);
        }

        @Override RasterMetadata outputMetadata(Window w, double marker) throws IOException {
            String quantity = timed ? "irradiation" : "irradiance";
            var bands = light == null ? (timed ? Operation.bands("h","sunshine_duration") : Operation.bands("1","shadow_mask"))
                    : Operation.bands(timed ? "Wh/m2" : "W/m2", "direct_"+quantity,"diffuse_"+quantity,"total_"+quantity);
            return RasterMetadata.numeric(dem.horizontal(w),SampleType.Float64,OptionalDouble.of(marker),bands);
        }

        @Override RasterSamples calculate(Window w, ExecutorService pool, int workers) throws IOException, InterruptedException {
            int bands = light == null ? 1 : 3;
            int threads = Math.min(workers, w.height());
            long cells = (long) w.width()*w.height();
            long budget = Runtime.getRuntime().maxMemory()/2 - reserved;
            if (cells > (Integer.MAX_VALUE-8)/bands || cells > (budget - threads*Elevation.BLOCK_BUDGET)/(8*bands)) {
                throw new IllegalArgumentException(cells + " solar cells with " + bands + " bands and " + threads
                        + " workers exceed the array limit or available budget of " + budget
                        + " bytes. Reduce --window, --tile or --threads");
            }
            int size = (int) cells*bands;
            var result = new RasterSamples(SampleType.Float64, size);
            var values = result.doubles();
            var input = support(w);
            long available = (budget - 8L*size) / dem.bytesPerCell();
            var shared = (long) input.width()*input.height() <= Math.min(available, Integer.MAX_VALUE-8)
                    ? new Surface(dem, input) : null;
            rows(pool, threads, w.row(), w.bottom(), (from, to) -> {
                var surface = shared == null ? new Surface(dem) : shared;
                for (int y = from; y < to; y++) {
                    checkInterrupted();
                    int i = (y-w.row())*w.width()*bands;
                    for (int x = w.column(); x < w.right(); x++, i+=bands) {
                        try {
                            cell(surface, x, y, values, i);
                        } catch (IllegalArgumentException e) {
                            throw new IllegalArgumentException("Solar calculation at column " + x + ", row " + y
                                    + ": " + e.getMessage(), e);
                        }
                    }
                }
            });
            return result;
        }

        private Window support(Window w) {
            if (daylight == 0 || count == 0 && sky.length == 0) return w;
            int px = (int) Math.max(1, Math.ceil(radius/dx));
            int py = (int) Math.max(1, Math.ceil(radius/dy));
            int left = Math.max(0,w.column()-px), top = Math.max(0,w.row()-py);
            int right = w.right() + Math.min(px,grid.width()-w.right());
            int bottom = w.bottom() + Math.min(py,grid.height()-w.bottom());
            return new Window(left,top,right-left,bottom-top);
        }

        private void cell(Surface surface, int x, int y, double[] out, int i) throws IOException {
            if (Double.isNaN(surface.at(x,y))) {
                out[i] = Double.NaN;
                if (light != null) out[i+1] = out[i+2] = Double.NaN;
                return;
            }
            if (daylight == 0 || count == 0 && sky.length == 0) {
                if (mask()) out[i] = 1;
                return;
            }
            var ray = new SightRay(surface,x,y,0,0);
            if (light == null) {
                long seconds = 0;
                for (int j = 0; j < count; j++) {
                    if ((j & 255) == 0) checkInterrupted();
                    var beam = beams[j];
                    double h = horizon(ray,beam);
                    if (Double.isNaN(h)) {
                        out[i] = Double.NaN;
                        return;
                    }
                    if (beam.height > h) seconds += beam.seconds;
                }
                out[i] = timed ? seconds / 3600.0 : seconds == 0 ? 1 : 0;
                return;
            }
            var n = normal(surface,x,y,light.method());
            out[i] = direct(ray,n);
            out[i+1] = diffuse(ray,n);
            double sum = out[i]+out[i+1];
            out[i+2] = Double.isNaN(sum) ? Double.NaN : finite(sum);
        }

        private double horizon(SightRay ray, Beam beam) throws IOException {
            // Only positive solar elevations are stored. At zenith no horizontal support is required.
            return beam.bearing == null ? 0 : ray.horizon(beam.bearing,grid,radius).elevationDegrees();
        }

        private double direct(SightRay ray, Normal n) throws IOException {
            var energy = new CompensatedSum();
            for (int j = 0; j < count; j++) {
                if ((j & 255) == 0) checkInterrupted();
                var beam = beams[j];
                double projection = n == null ? Double.NaN : beam.sun.intensity(n.east,n.north,n.up);
                if (projection == 0) continue;
                double h = horizon(ray,beam);
                if (beam.height <= h) continue;
                if (n == null || Double.isNaN(h)) return Double.NaN;
                energy.add(finite(light.dni() * projection * (beam.seconds / 3600.0)));
            }
            return energy.value();
        }

        private double diffuse(SightRay ray, Normal n) throws IOException {
            if (sky.length == 0) return 0;
            if (n == null) return Double.NaN;
            double k = light.skyModel() == SkyModel.UNIFORM ? 0 : 2;
            double sum = 0;
            for (int j = 0; j < sky.length; j++) {
                if ((j & 255) == 0) checkInterrupted();
                var sector = sky[j];
                double h = ray.horizon(sector.bearing,grid,radius).elevationDegrees();
                if (Double.isNaN(h)) return Double.NaN;
                double b = n.east*sector.east + n.north*sector.north;
                sum += Horizon.irradiance(b,n.up,Math.toRadians(h),k);
            }
            double factor = sum / sky.length / (.5 + k/3);
            return finite(light.dhi() * Math.max(0,factor) * (daylight/3600.0));
        }
    }

    private record Normal(double east, double north, double up) {}

    private Normal normal(Surface s, int x, int y, GradientMethod method) throws IOException {
        if (x == 0 || y == 0 || x == grid.width()-1 || y == grid.height()-1) return null;
        double e = s.at(x+1,y), w = s.at(x-1,y), n = s.at(x,y-1), south = s.at(x,y+1);
        var g = method == GradientMethod.HORN
                ? Operation.Gradient.horn(e,w,n,south,s.at(x+1,y-1),s.at(x-1,y-1),s.at(x+1,y+1),s.at(x-1,y+1),dx,dy)
                : Operation.Gradient.central(e,w,n,south,dx,dy);
        double slope = g.magnitude();
        if (Double.isNaN(slope)) return null;
        double up = 1 / Math.hypot(finite(slope), 1);
        return new Normal(-g.east()*up,-g.north()*up,up);
    }
}
