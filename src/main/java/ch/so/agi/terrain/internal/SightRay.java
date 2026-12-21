package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

import ch.so.agi.raster.RasterGrid;
import ch.so.agi.terrain.visibility.Visibility.HorizonPoint;
import ch.so.agi.terrain.visibility.Visibility.State;
import java.io.IOException;

/** Walk centre-grid lines, keeping just one quadratic section of the surface at a time. */
final class SightRay {
    private final Surface surface;
    private final double x, y, ground, eye, q;

    SightRay(Surface surface, double x, double y, double eye, double q) throws IOException {
        this.surface = surface;
        this.x = x;
        this.y = y;
        this.ground = surface.at(x, y);
        this.eye = eye;
        this.q = q;
    }

    State sight(double endX, double endY, double distance, double targetHeight) throws IOException {
        if (Double.isNaN(ground)) return State.UNKNOWN;
        if (distance == 0) return State.VISIBLE;
        double target = surface.at(endX, endY);
        if (Double.isNaN(target)) return State.UNKNOWN;
        double rise = finite((target - ground) + (targetHeight - eye));
        return walk(endX, endY, distance, rise, targetHeight, null);
    }

    // Pixel offsets depend on the grid and direction, not the ray origin.
    record Bearing(double angle, double col, double row) {
        static Bearing at(RasterGrid grid, double radius, double angle) {
            double radians = Math.toRadians(angle);
            double e = angle == 0 || angle == 180 ? 0 : radius * Math.sin(radians);
            double n = angle == 90 || angle == 270 ? 0 : radius * Math.cos(radians);
            if (angle % 90 == 45) {
                e = Math.copySign(radius / Math.sqrt(2), e);
                n = Math.copySign(radius / Math.sqrt(2), n);
            }
            return new Bearing(angle, finite(e / grid.reference().stepX()), finite(n / grid.reference().stepY()));
        }
    }

    HorizonPoint horizon(Bearing bearing, RasterGrid grid, double radius) throws IOException {
        double angle = bearing.angle;
        double endX = finite(x + bearing.col), endY = finite(y + bearing.row);
        if (endX < 0 || endY < 0 || endX > grid.width()-1 || endY > grid.height()-1) {
            return new HorizonPoint(angle, Double.NaN, Double.NaN);
        }
        if (endX == x && endY == y) throw new IllegalArgumentException("Unrepresentable --radius");
        var maximum = new Maximum();
        if (Double.isNaN(ground) || walk(endX, endY, radius, 0, 0, maximum) == State.UNKNOWN) {
            return new HorizonPoint(angle, Double.NaN, Double.NaN);
        }
        return new HorizonPoint(angle, Math.toDegrees(Math.atan(maximum.slope)), maximum.distance);
    }

    private static final class Maximum {
        double slope = Double.NEGATIVE_INFINITY;
        double distance;

        void consider(double s, double gradient) {
            if (finite(gradient) > slope || gradient == slope && s < distance) {
                slope = gradient;
                distance = s;
            }
        }

        // Height above eye on this interval is c + b*r + a*r², r in [0,1].
        // At an interior maximum of the slope, derivative times distance equals height.
        void section(double start, double end, double a, double b, double c, double right) {
            double length = end - start;
            if (start == 0 && c == 0) consider(0, b / length);
            if (a < 0) {
                double offset = start / length;
                double delta = (c - b * offset) / a;
                if (delta > 0 && delta < 2 * offset + 1) {
                    double r = delta / (Math.sqrt(offset * offset + delta) + offset);
                    consider(Math.fma(r, length, start), (b + 2 * a * r) / length);
                }
            }
            consider(end, right / end);
        }
    }

    private State walk(double endX, double endY, double distance, double rise, double targetHeight,
            Maximum maximum) throws IOException {
        double dx = endX - x, dy = endY - y;
        int sx = Double.compare(endX, x), sy = Double.compare(endY, y);
        int col = sx > 0 ? (int) x + 1 : (int) Math.ceil(x) - 1;
        int row = sy > 0 ? (int) y + 1 : (int) Math.ceil(y) - 1;
        boolean centres = x == (int) x && y == (int) y && endX == (int) endX && endY == (int) endY;
        double left = -eye, u = x, v = y, start = 0;
        State state = State.VISIBLE;
        int steps = 0;
        while (start < distance) {
            if ((steps++ & 255) == 0) Elevation.checkInterrupted();
            double tx = sx == 0 ? Double.POSITIVE_INFINITY : (col - x) / dx;
            double ty = sy == 0 ? Double.POSITIVE_INFINITY : (row - y) / dy;
            int order = centres && sx != 0 && sy != 0
                    ? Long.compare((long) Math.abs(col - x) * (long) Math.abs(dy),
                                   (long) Math.abs(row - y) * (long) Math.abs(dx))
                    : Double.compare(tx, ty);
            double t = Math.min(tx, ty);
            boolean last = t >= 1;
            double nextX = last ? endX : order <= 0 ? col : Math.fma(t, dx, x);
            double nextY = last ? endY : order >= 0 ? row : Math.fma(t, dy, y);
            double end = last ? distance : t * distance;
            int i = sx > 0 ? col - 1 : col, j = sy > 0 ? row - 1 : row;
            if (order <= 0) col += sx;
            if (order >= 0) row += sy;
            if (end <= start) continue;
            double length = end - start;
            double a = -q * length * length;
            if (dx != 0 && dy != 0) {
                double mixed = surface.mixed(i, j);
                if (Double.isNaN(mixed)) return State.UNKNOWN;
                a += finite(mixed) * (nextX - u) * (nextY - v);
            }
            // In both cases the quadratic term includes the same curvature correction.
            double right;
            if (maximum != null) {
                right = (surface.at(nextX, nextY) - ground) - eye - q * end * end;
            } else if (last) {
                right = -targetHeight;
            } else {
                right = centres ? crossing(dx, dy, nextX, nextY, order, rise)
                        : (surface.at(nextX, nextY) - ground) - eye - t * rise;
                right += q * end * (distance - end);
            }
            if (Double.isNaN(right)) return State.UNKNOWN;
            double b = finite(finite(right) - left - finite(a));
            if (maximum != null) {
                maximum.section(start, end, a, b, left, right);
            } else if (right > 0 || a < 0 && b > 0 && b < -2 * a && Math.fma(-0.25 * (b / a), b, left) > 0) {
                // A later missing support still takes precedence over this obstruction.
                state = State.BLOCKED;
            }
            left = right;
            u = nextX;
            v = nextY;
            start = end;
        }
        return state;
    }

    // Keep the common denominator through the subtraction. A rounded fraction such
    // as 1/3 can otherwise turn an inclined plane into a series of obstructions.
    private double crossing(double dx, double dy, double u, double v, int order, double rise) throws IOException {
        long n = (long) Math.abs(order <= 0 ? dx : dy);
        long k = (long) Math.abs(order <= 0 ? u - x : v - y);
        long shift = k * (long) (order <= 0 ? dy : dx);
        long offset = Math.floorDiv(shift, n);
        long remainder = shift - offset * n;
        int col = (int) (order <= 0 ? u : x + offset);
        int row = (int) (order <= 0 ? y + offset : v);
        double low = surface.at(col, row) - ground;
        double high = remainder == 0 ? low
                : surface.at(order <= 0 ? col : col + 1, order <= 0 ? row + 1 : row) - ground;
        return ((n - remainder) * low + remainder * high - (eye * n + k * rise)) / n;
    }
}
