package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.bands;

import ch.so.agi.raster.RasterMetadata.BandMetadata;
import ch.so.agi.raster.RasterWriter;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

/** Fixed light vectors shared by all pixels and tiles of one shading request. */
record Illumination(List<BandMetadata> output, Sun[] lights, double[] weights, double total) {
    private record Sun(double east, double north, double up) {
        static Sun at(double azimuth, double elevation) {
            if (!(azimuth >= 0 && azimuth < 360)) {
                throw new IllegalArgumentException("Sun azimuth must be in [0, 360)");
            }
            double a = Math.toRadians(azimuth);
            double h = Math.toRadians(elevation);
            double horizontal = elevation == 90 ? 0 : Math.cos(h);
            return new Sun(Math.sin(a) * horizontal, Math.cos(a) * horizontal, Math.sin(h));
        }

        double intensity(double e, double n, double u) {
            return Math.clamp(e * east + n * north + u * up, 0, 1);
        }
    }

    static Illumination single(double azimuth, double elevation) {
        return new Illumination(bands("1", "hillshade"), new Sun[]{Sun.at(azimuth, elevation)}, null, 0);
    }

    static Illumination stack(List<Double> angles, double elevation) {
        var tile = RasterWriter.Options.DEFAULT;
        long bytesPerBand = (long) tile.tileWidth() * tile.tileHeight() * Double.BYTES;
        if (angles.size() > (Integer.MAX_VALUE - 8) / bytesPerBand) {
            throw new IllegalArgumentException("Too many directions for a Float64 output tile");
        }
        var azimuths = List.copyOf(angles);
        Sun[] lights = directions(azimuths, elevation);
        String[] names = new String[lights.length];
        for (int i = 0; i < lights.length; i++) {
            names[i] = "hillshade_az_" + BigDecimal.valueOf(azimuths.get(i)).stripTrailingZeros().toPlainString();
        }
        return new Illumination(bands("1", names), lights, null, 0);
    }

    static Illumination mean(List<Double> angles, List<Double> weights, double elevation) {
        Operation.checkDirectionCount(angles.size());
        if (angles.size() != weights.size()) {
            throw new IllegalArgumentException("Expected one weight per azimuth");
        }
        Sun[] lights = directions(List.copyOf(angles), elevation);
        double[] scaled = new double[lights.length];
        double max = 0;
        int i = 0;
        for (double weight : weights) {
            if (!Double.isFinite(weight) || weight < 0) {
                throw new IllegalArgumentException("Weights must be finite and non-negative");
            }
            scaled[i++] = weight;
            max = Math.max(max, weight);
        }
        if (max == 0) throw new IllegalArgumentException("At least one weight must be positive");
        double total = 0;
        for (i = 0; i < scaled.length; i++) {
            scaled[i] /= max;
            total += scaled[i];
        }
        return new Illumination(bands("1", "mean_hillshade"), lights, scaled, total);
    }

    private static Sun[] directions(List<Double> angles, double elevation) {
        if (angles.isEmpty()) throw new IllegalArgumentException("At least one azimuth is required");
        var seen = new HashSet<Double>();
        var lights = new Sun[angles.size()];
        for (int i = 0; i < lights.length; i++) {
            double angle = angles.get(i);
            if (!seen.add(angle == 0 ? 0 : angle)) {
                throw new IllegalArgumentException("Duplicate azimuth " + angle);
            }
            lights[i] = Sun.at(angle, elevation);
        }
        return lights;
    }

    void shade(double east, double north, double up, double[] out, int index) {
        if (weights == null) {
            for (Sun sun : lights) out[index++] = sun.intensity(east, north, up);
        } else {
            double sum = 0;
            for (int i = 0; i < lights.length; i++) {
                sum += weights[i] * lights[i].intensity(east, north, up);
            }
            out[index] = Math.clamp(sum / total, 0, 1);
        }
    }
}
