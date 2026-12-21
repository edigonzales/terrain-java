package ch.so.agi.terrain.internal;

import ch.so.agi.crs.CrsCatalog;
import ch.so.agi.crs.GeoKeys;
import ch.so.agi.raster.*;
import ch.so.agi.raster.RasterGrid.Window;
import ch.so.agi.terrain.TerrainOutput;
import java.io.IOException;
import java.util.OptionalDouble;
import java.util.concurrent.ExecutorService;

/** Window-local products of a completed flow accumulation. */
public final class HydroMetrics extends Calculation {
    private record Input(RasterGrid grid, int bytes, Drainage.Blocks blocks) {}

    private final Input area, slope;
    private final double minimum;

    private HydroMetrics(Input area, Input slope, double minimum) {
        this.area = area;
        this.slope = slope;
        this.minimum = minimum;
        if (slope == null) {
            requireMinimum(minimum);
        } else {
            requireSameGrid(area.grid, slope.grid, "TWI");
        }
    }

    static void requireSameGrid(RasterGrid a, RasterGrid b, String operation) {
        var x = a.reference();
        var y = b.reference();
        if (a.width() != b.width() || a.height() != b.height()
                || x.west() != y.west() || x.north() != y.north()
                || x.stepX() != y.stepX() || x.stepY() != y.stepY()
                || !a.geoKeys().shortValue(GeoKeys.RASTER).equals(b.geoKeys().shortValue(GeoKeys.RASTER))
                || !a.geoKeys().shortValue(3072).equals(b.geoKeys().shortValue(3072))) {
            throw new IllegalArgumentException(operation + " requires matching grids, horizontal CRS and pixel convention");
        }
    }

    public static void requireMinimum(double value) {
        if (!(value > 0 && Double.isFinite(value))) {
            throw new IllegalArgumentException("--min-area must be positive and finite");
        }
    }

    public static HydroMetrics streams(RasterSource area, int band, double minimum) throws IOException {
        return new HydroMetrics(input(area, band, "area"), null, minimum);
    }

    public static HydroMetrics streams(Drainage.Map area, double minimum) {
        return new HydroMetrics(new Input(area.grid(), 0, area.contributions(false)), null, minimum);
    }

    public static HydroMetrics twi(RasterSource sca, int scaBand, RasterSource slope, int slopeBand) throws IOException {
        return new HydroMetrics(input(sca, scaBand, "sca"), input(slope, slopeBand, "slope"), 0);
    }

    public static HydroMetrics twi(Drainage.Map sca, RasterSource slope, int slopeBand) throws IOException {
        return new HydroMetrics(new Input(sca.grid(), 0, sca.contributions(true)), input(slope, slopeBand, "slope"), 0);
    }

    private static Input input(RasterSource source, int band, String role) throws IOException {
        var m = source.metadata();
        if (band < 0 || band >= m.bandCount()) throw new IllegalArgumentException(role + " band outside raster");
        Elevation.checkNumericBand(m, band);
        var b = m.bands().get(band);
        String unit = b.unit().orElse("");
        boolean angle = role.equals("slope");
        String expected = angle ? "degree or percent" : role.equals("area") ? "m2" : "m";
        if (angle ? !unit.equals("degree") && !unit.equals("percent") : !unit.equals(expected)) {
            throw new IllegalArgumentException("Expected " + role + " band unit " + expected + ", found " + b.unit().orElse("none"));
        }
        double scale = b.scale().orElse(1), offset = b.offset().orElse(0);
        if (!Double.isFinite(scale) || !Double.isFinite(offset)) {
            throw new IllegalArgumentException(role + " scale and offset must be finite");
        }
        var crs = Elevation.projected(m, CrsCatalog.load());
        var grid = Elevation.horizontal(RasterGrid.from(m), new Window(0, 0, m.width(), m.height()),
                crs.horizontal().orElseThrow().epsg());
        boolean degrees = unit.equals("degree");
        return new Input(grid, m.sampleType().bytes() + (source.hasMask() ? 1 : 0), w -> {
            var raw = source.readBand(band, w.column(), w.row(), w.width(), w.height());
            byte[] mask = source.hasMask() ? source.readMask(w.column(), w.row(), w.width(), w.height()) : null;
            return i -> {
                double v = raw.value(i);
                if (mask != null && mask[i] == 0 || m.isNoData(v) || Double.isNaN(v)) return Double.NaN;
                v = v*scale + offset;
                if (!Double.isFinite(v) || v < 0 || !angle && v == 0 || degrees && v >= 90) {
                    throw invalid(role, w, i);
                }
                if (!angle) return v;
                if (v == 0) return Double.NaN;
                if (!degrees) return Math.log(v) - Math.log(100);
                double radians = Math.toRadians(v);
                if (radians == 0) throw invalid(role, w, i);
                return Math.log(Math.tan(radians));
            };
        });
    }

    private static IllegalArgumentException invalid(String role, Window w, int i) {
        return new IllegalArgumentException("Invalid " + role + " at column " + (w.column()+i%w.width())
                + ", row " + (w.row()+i/w.width()));
    }

    private void check(Window w) {
        if (w.right() > area.grid.width() || w.bottom() > area.grid.height()) {
            throw new IllegalArgumentException("Window exceeds contribution grid");
        }
    }

    public RasterSamples samples(Window w) throws IOException {
        check(w);
        return compute(w, null, 1);
    }

    static void checkStreamMarker(double marker) {
        if (marker == 0 || marker == 1) throw new IllegalArgumentException("NoData conflicts with stream class");
    }

    public void save(TerrainOutput target, Window w) throws IOException {
        check(w);
        if (slope == null) {
            if (target.writer().overview() != RasterWriter.Overview.NEAREST) {
                throw new IllegalArgumentException("Streams require --overview nearest");
            }
            checkStreamMarker(target.noData().orElse(Double.NaN));
        }
        write(target, w);
    }

    @Override RasterMetadata outputMetadata(Window w, double marker) {
        return RasterMetadata.numeric(Drainage.subset(area.grid, w), SampleType.Float64, OptionalDouble.of(marker),
                Operation.bands("1", slope == null ? "stream" : "topographic_wetness_index"));
    }

    @Override RasterSamples calculate(Window w, ExecutorService pool, int workers) throws IOException, InterruptedException {
        long cells = (long) w.width()*w.height();
        int bytes = area.bytes + (slope == null ? 0 : slope.bytes) + Double.BYTES;
        long retained = area.bytes == 0 ? 8L*area.grid.width()*area.grid.height() : 0;
        if (cells > Integer.MAX_VALUE-8 || cells > (Elevation.resultBudget()-retained)/bytes) {
            throw new IllegalArgumentException("Hydrology window exceeds heap budget, reduce window or tile size");
        }
        var a = area.blocks.read(w);
        var logGradient = slope == null ? null : slope.blocks.read(w);
        var result = new RasterSamples(SampleType.Float64, (int) cells);
        rows(pool, Math.min(workers, w.height()), 0, w.height(), (from, to) -> {
            for (int i = from*w.width(); i < to*w.width(); i++) {
                if ((i & 4095) == 0) checkInterrupted();
                double v = a.applyAsDouble(i);
                result.doubles()[i] = logGradient != null ? Math.log(v) - logGradient.applyAsDouble(i)
                        : Double.isNaN(v) ? Double.NaN : v >= minimum ? 1 : 0;
            }
        });
        return result;
    }
}
