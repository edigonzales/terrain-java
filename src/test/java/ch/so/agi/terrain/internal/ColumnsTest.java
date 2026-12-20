package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Columns.*;
import static org.junit.jupiter.api.Assertions.*;

import ch.so.agi.terrain.relief.Relief.HorizonOptions;
import ch.so.agi.terrain.relief.Relief.RaytracingOptions;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ColumnsTest {
    @Test
    void compareFirstContactWithIndependentSlabIntersections() {
        var random = new Random(1423);
        for (double dx : new double[]{1, 1.7}) {
            var columns = new Columns(dx, 1, 4, 4);
            for (int y = -4; y <= 4; y++) {
                for (int x = -4; x <= 4; x++) {
                    columns.set(x, y, x == 0 && y == 0 ? 0 : random.nextDouble(-2, 3));
                }
            }
            for (int i = 0; i < 1000; i++) {
                double a = random.nextDouble(2 * Math.PI);
                double z = i % 2 == 0 ? 0 : 3;
                var ray = new Ray(0, 0, z, Math.sin(a), -Math.cos(a), random.nextDouble(-2, 2));
                Hit expected = direct(columns, dx, ray);
                Hit actual = columns.first(ray, 4);
                if (expected == null) {
                    assertNull(actual);
                } else {
                    assertNotNull(actual);
                    assertEquals(expected.col(), actual.col());
                    assertEquals(expected.row(), actual.row());
                    assertEquals(expected.face(), actual.face());
                    // At most four grid crossings per axis, including rounding of the cell widths.
                    assertEquals(expected.distance(), actual.distance(), 16 * Math.ulp(4 * dx));
                }
            }
        }
    }

    // Intersect the ray with each independent rectangular column, open below its top.
    private static Hit direct(Columns columns, double dx, Ray r) {
        Hit nearest = null;
        for (int y = -4; y <= 4; y++) {
            for (int x = -4; x <= 4; x++) {
                double x0 = (x - 0.5) * dx / r.east(), x1 = (x + 0.5) * dx / r.east();
                double y0 = (y - 0.5) / r.south(), y1 = (y + 0.5) / r.south();
                double tx = Math.min(x0, x1), ty = Math.min(y0, y1);
                double enter = Math.max(0, Math.max(tx, ty));
                double exit = Math.min(4, Math.min(Math.max(x0, x1), Math.max(y0, y1)));
                double tz = (columns.at(x, y) - r.z()) / r.slope();
                if (r.slope() < 0) enter = Math.max(enter, tz);
                else exit = Math.min(exit, tz);
                if (enter >= exit || nearest != null && enter >= nearest.distance()) continue;
                Face normal = enter == tz ? Face.TOP : tx >= ty ? (x0 < x1 ? Face.WEST : Face.EAST)
                        : (y0 < y1 ? Face.NORTH : Face.SOUTH);
                nearest = new Hit(x, y, enter, normal);
            }
        }
        return nearest;
    }

    @Test
    void compareHorizonToDirectColumnSlopes() {
        var c = new Columns(1.5, 1, 3, 4);
        for (int y = -4; y <= 4; y++) {
            for (int x = -3; x <= 3; x++) c.set(x, y, (x * x - y) * 0.5);
        }
        double mean = 0;
        for (int i = 0; i < 32; i++) {
            double a = 2 * Math.PI * (i + 0.5) / 32;
            double east = Math.sin(a), south = -Math.cos(a);
            double slope = 0;
            for (int y = -4; y <= 4; y++) {
                for (int x = -3; x <= 3; x++) {
                    if (x == 0 && y == 0) continue;
                    double tx = x * 1.5 / east, hx = 0.75 / Math.abs(east);
                    double ty = y / south, hy = 0.5 / Math.abs(south);
                    double entry = Math.max(tx - hx, ty - hy);
                    double exit = Math.min(4, Math.min(tx + hx, ty + hy));
                    if (entry > 0 && entry < exit) slope = Math.max(slope, c.at(x, y) / entry);
                }
            }
            assertEquals(slope, c.horizon(east, south, 4), 16 * Math.ulp(slope));
            mean += Math.pow(Math.cos(Math.atan(slope)), 2) / 32;
        }
        assertEquals(mean, AmbientOcclusion.integrate(c, 4, HorizonOptions.DEFAULT), 1e-15);
    }

    @Test
    void openRadiusGrazingTopAndCorner() {
        var c = new Columns(1, 1, 4, 4);
        c.set(2, 0, 2);
        var low = new Ray(0, 0, 0, 1, 0, 0.5);
        assertNull(c.first(low, Math.nextDown(1.5)));
        assertNull(c.first(low, 1.5));
        assertEquals(new Hit(2, 0, 1.5, Face.WEST), c.first(low, Math.nextUp(1.5)));
        assertNull(c.first(new Ray(0, 0, 0, 1, 0, 2), 4));
        assertNull(c.first(new Ray(0, 0, 0, 1, 0, 2 / 1.5), 4));
        double v = Math.sqrt(0.5);
        var diagonal = new Ray(0, 0, 0, v, Math.nextDown(v), 1);
        c.set(1, 0, 10);
        assertNull(c.first(diagonal, 4));
        c.set(1, 1, 10);
        assertEquals(Face.WEST, c.first(diagonal, 4).face());
        c.set(1, 0, 0);
        assertEquals(Face.TOP, c.first(new Ray(0, 0, 0.5, 1, 0, -1), 4).face());
    }

    @Test
    void analyticEastWallAndSamplingAtSourcePixelFourFour() {
        var c = new Columns(1, 1, 4, 4);
        c.set(2, 0, 2);
        int[] counts = {1, 8, 15, 16, 17, 31, 128, 65536};
        int[] free = {1, 8, 14, 15, 16, 29, 120, 61296};
        for (int i = 0; i < counts.length; i++) {
            var opt = new RaytracingOptions(counts[i], 0, 1, 1, 1);
            assertEquals((double) free[i] / counts[i], AmbientOcclusion.trace(c, 4, opt, 4, 4));
        }
        double exact = 1 - (Math.atan(1.0 / 3) - 0.6 * Math.atan(0.2)) / Math.PI;
        assertEquals(exact, 61296 / 65536.0, 2.0 / 65536);
        // Four of the 32 sector midpoints see the wall at 1.5 / cos(offset) metres.
        assertEquals(0.9214217903248332, AmbientOcclusion.integrate(c, 4, HorizonOptions.DEFAULT), 1e-15);
        assertEquals(exact, AmbientOcclusion.integrate(c, 4, new HorizonOptions(65536, 1, 1)), 2.0 / 65536);
        assertEquals(1, AmbientOcclusion.integrate(c, 4, new HorizonOptions(4, 1, 1)));
        assertEquals(1, AmbientOcclusion.trace(c, 4, new RaytracingOptions(128, 0, 1, Double.MIN_VALUE, 1), 4, 4));
        assertTrue(AmbientOcclusion.trace(c, 4, new RaytracingOptions(128, 0, 1, Double.MAX_VALUE, 1), 4, 4) < 0.9375);
    }

    @Test
    void singleSectorLooksSouth() {
        var c = new Columns(2, 1, 1, 2);
        c.set(0, 1, 0.5);
        assertEquals(1, c.horizon(0, 1, 2));
        assertEquals(0.5, AmbientOcclusion.integrate(c, 2, new HorizonOptions(1, 1, 1)));
        assertEquals(1 - 1 / Math.sqrt(2), AmbientOcclusion.integrate(c, 2, new HorizonOptions(1, 2, 1)), 1e-15);
    }

    @Test
    void diffuseDirectionsAndRemainingDistance() {
        var c = new Columns(1, 1, 4, 4);
        c.set(1, 0, 3);
        c.set(-1, 0, 3);
        var primary = new Ray(0, 0, 0, 1, 0, 1);
        var wall = c.first(primary, 4);
        assertEquals(new Hit(1, 0, 0.5, Face.WEST), wall);
        var up = c.reflect(primary, wall, 0.25, 0.5);
        assertEquals(-1, up.east(), 1e-15);
        assertEquals(0, up.south(), 1e-15);
        assertEquals(1, up.slope(), 1e-15);
        assertNull(c.first(up, 0.9));
        var opposite = c.first(up, 1.1);
        assertEquals(Face.EAST, opposite.face());
        assertEquals(1, opposite.distance(), 1e-15);
        var down = c.reflect(primary, wall, 0.75, 0.5);
        var floor = c.first(down, 1);
        assertEquals(new Hit(0, 0, 0.5, Face.TOP), floor);
        var back = c.reflect(down, floor, 0.25, 0.5);
        assertEquals(1, back.east(), 1e-15);
        assertEquals(0, back.south(), 1e-15);
        assertEquals(1, back.slope(), 1e-15);
        assertEquals(Face.WEST, c.first(back, 1).face());
        assertNull(c.first(new Ray(0, 0, 1, 0, 0, Double.POSITIVE_INFINITY), 1));
        assertEquals(new Hit(0, 0, 0, Face.TOP), c.first(new Ray(0, 0, 1, 0, 0, Double.NEGATIVE_INFINITY), 1));
        assertEquals(0, AmbientOcclusion.light(c, down, 0.1, RaytracingOptions.DEFAULT, 0, 0));
    }

    @Test
    void pathBudgetAndEnergyInACanyon() {
        var c = new Columns(1, 1, 4, 4);
        for (int y = -4; y <= 4; y++) {
            c.set(-1, y, 3);
            c.set(1, y, 3);
        }
        var primary = new Ray(0, 0, 0, 1, 0, 1);
        var once = new RaytracingOptions(1, 1, 0.6, 1, 1);
        var twice = new RaytracingOptions(1, 2, 0.6, 1, 1);
        // Path 27 would meet the third wall at 4.19950 m total, 2.71614 m above ground.
        assertEquals(0, AmbientOcclusion.light(c, primary, 4.3, twice, 1423, 27));
        assertEquals(0, AmbientOcclusion.light(c, primary, 4, once, 1423, 27));
        assertEquals(0.36, AmbientOcclusion.light(c, primary, 4, twice, 1423, 27));
        var lossless = new RaytracingOptions(1, 2, 1, 1, 1);
        assertEquals(1, AmbientOcclusion.light(c, primary, 4, lossless, 1423, 27));
    }
}
