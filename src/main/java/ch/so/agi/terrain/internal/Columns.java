package ch.so.agi.terrain.internal;

/** Local column tops relative to the emitting cell. X points east, Y south, Z up. */
final class Columns {
    enum Face { TOP, WEST, EAST, NORTH, SOUTH }
    record Hit(int col, int row, double distance, Face face) {}

    // Horizontal position in cell units, height and horizontal path length in metres.
    // (east, south) is a unit vector except for a vertical ray.
    record Ray(double x, double y, double z, double east, double south, double slope) {}

    private final double dx, dy;
    private final int width, centre;
    private final double[] tops;

    Columns(double dx, double dy, int rx, int ry) {
        this.dx = dx;
        this.dy = dy;
        width = 2 * rx + 1;
        centre = ry * width + rx;
        tops = new double[width * (2 * ry + 1)];
    }

    void set(int col, int row, double z) {
        tops[centre + row * width + col] = z;
    }

    double at(int col, int row) {
        return tops[centre + row * width + col];
    }

    /** Traverse positive-length intervals between successive grid lines (2D DDA). */
    private final class Walk {
        final Ray ray;
        final int sx, sy;
        final double stepX, stepY;
        int col, row;
        double tx, ty, entry;
        Face face;

        Walk(Ray ray) {
            this.ray = ray;
            sx = ray.east < 0 ? -1 : 1;
            sy = ray.south < 0 ? -1 : 1;
            col = (int) Math.floor(ray.x + 0.5);
            row = (int) Math.floor(ray.y + 0.5);
            stepX = dx / Math.abs(ray.east);
            stepY = dy / Math.abs(ray.south);
            tx = crossing(col, ray.x, sx, stepX);
            ty = crossing(row, ray.y, sy, stepY);
        }

        private static double crossing(int cell, double position, int sign, double step) {
            return Double.isInfinite(step) ? step : (0.5 + sign * (cell - position)) * step;
        }

        boolean advance(double limit) {
            entry = Math.min(tx, ty);
            if (entry >= limit) return false;
            double tie = entry + 8 * Math.ulp(entry);
            // Advance both at a corner. The X face wins a tie. A simultaneous
            // crossing right at the radius leaves no interval in the next cell.
            if (tx <= tie && ty <= tie && Math.max(tx, ty) >= limit) return false;
            if (ty <= tie) {
                row += sy;
                ty = crossing(row, ray.y, sy, stepY);
                face = sy > 0 ? Face.NORTH : Face.SOUTH;
            }
            if (tx <= tie) {
                col += sx;
                tx = crossing(col, ray.x, sx, stepX);
                face = sx > 0 ? Face.WEST : Face.EAST;
            }
            return true;
        }
    }

    Hit first(Ray ray, double limit) {
        var w = new Walk(ray);
        if (Double.isInfinite(ray.slope)) {
            return ray.slope > 0 ? null : new Hit(w.col, w.row, 0, Face.TOP);
        }
        do {
            double exit = Math.min(limit, Math.min(w.tx, w.ty));
            if (exit <= w.entry) continue;
            double top = at(w.col, w.row);
            double height = ray.z + w.entry * ray.slope;
            if (height < top) return new Hit(w.col, w.row, w.entry, w.face);
            if (ray.slope < 0) {
                double contact = (top - ray.z) / ray.slope;
                if (contact < exit) return new Hit(w.col, w.row, Math.max(w.entry, contact), Face.TOP);
            }
        } while (w.advance(limit));
        return null;
    }

    Ray reflect(Ray ray, Hit hit, double turn, double normalSquared) {
        double x = ray.x + hit.distance * ray.east / dx;
        double y = ray.y + hit.distance * ray.south / dy;
        double normal = Math.sqrt(normalSquared), radial = Math.sqrt(1 - normalSquared);
        double cos = Math.cos(2 * Math.PI * turn), sin = Math.sin(2 * Math.PI * turn);

        // Axis-aligned form of terrainvis RaySampler.orientToNormal. The tangent
        // is X cross Z on a roof and Z cross the outward normal on a wall.
        if (hit.face == Face.TOP) {
            return new Ray(x, y, Math.nextUp(at(hit.col, hit.row)), sin, -cos, normal / radial);
        }
        int nx = hit.face == Face.WEST ? -1 : hit.face == Face.EAST ? 1 : 0;
        int ny = hit.face == Face.NORTH ? -1 : hit.face == Face.SOUTH ? 1 : 0;
        if (nx != 0) x = Math.nextAfter(hit.col + 0.5 * nx, hit.col + nx);
        if (ny != 0) y = Math.nextAfter(hit.row + 0.5 * ny, hit.row + ny);
        double z = ray.z + hit.distance * ray.slope;
        double u = radial * cos, v = radial * sin;
        double horizontal = Math.hypot(normal, u);
        return new Ray(x, y, z, (nx * normal - ny * u) / horizontal,
                (ny * normal + nx * u) / horizontal, v / horizontal);
    }

    double horizon(double east, double south, double limit) {
        var w = new Walk(new Ray(0, 0, 0, east, south, 0));
        double max = 0;
        while (w.advance(limit)) max = Math.max(max, at(w.col, w.row) / w.entry);
        return max;
    }
}
