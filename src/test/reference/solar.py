"""Optional solar reference run after installDist. Requires GDAL, SciPy and pvlib."""
from csv import DictReader
from datetime import datetime, timedelta, timezone
from io import StringIO
from math import atan, atan2, ceil, cos, degrees, fsum, hypot, pi, radians, sin, sqrt
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

import numpy as np
from osgeo import gdal
import pandas as pd
from pvlib.irradiance import beam_component
from pvlib.solarposition import spa_python
from scipy.integrate import quad
from scipy.interpolate import RegularGridInterpolator

gdal.UseExceptions()
terrain = Path("build/install/terrain/bin/terrain")
site = 47.21, 7.539243
gamma = .07354


def spa(times, lat, lon):
    ref = spa_python(pd.DatetimeIndex(times), lat, lon, altitude=0, pressure=0, delta_t=69)
    return ref[["azimuth", "elevation"]].to_numpy()


def positions(root):
    dates = [datetime(y, m, 15, h, tzinfo=timezone.utc) for y in (1900, 1950, 2000, 2026, 2050, 2099)
             for m in range(1, 13) for h in range(24)]
    sites = [site, (0, 0), (69.65, 18.96), (-33.86, 151.21), (21.31, -157.86)]
    samples = [(a, b, t) for a, b in sites for t in dates]
    days = {}
    for month, step in [(6, 600), (6, 300), (6, 150), (6, 60), (12, 300)]:
        start = datetime(2026, month, 21, tzinfo=timezone.utc)
        times = [start+timedelta(seconds=i+step/2) for i in range(0, 86400, step)]
        days[start, step] = times, len(samples)
        samples.extend((*site, t) for t in times)
    batch = root/"Positions.java"
    batch.write_text("""
        import ch.so.agi.terrain.solar.Solar;
        class Positions {
            public static void main(String[] args) throws Exception {
                var in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
                for (String line : in.lines().toList()) {
                    var v = line.split(" ");
                    var site = new Solar.Site(Double.parseDouble(v[0]), Double.parseDouble(v[1]));
                    var p = Solar.position(site, java.time.Instant.parse(v[2]));
                    System.out.println(p.trueAzimuthDegrees()+" "+p.elevationDegrees());
                }
            }
        }""")
    lines = "".join(f"{a} {b} {t.isoformat()}\n" for a, b, t in samples)
    result = run(["java", "-cp", "build/install/terrain/lib/*", batch], input=lines, text=True,
                 check=True, capture_output=True)
    actual = np.loadtxt(StringIO(result.stdout))
    ref = np.concatenate([spa(dates, *pair) for pair in sites])
    a, h = np.radians(actual[:len(ref)]).T
    b, e = np.radians(ref).T
    dot = np.sin(h)*np.sin(e) + np.cos(h)*np.cos(e)*np.cos(a-b)
    errors = np.degrees(np.arccos(np.clip(dot, -1, 1)))
    print(len(ref), "positions, max angle", errors.max(), samples[errors.argmax()])
    assert errors.max() < .02
    for (start, step), (times, index) in days.items():
        yield start, step, actual[index:index+len(times)], spa(times, *site) if step == 300 else None


def horizon(z, angle):
    # Independent bilinear profile. Fit each piece using both ends and the midpoint.
    interp = RegularGridInterpolator((np.arange(z.shape[0]), np.arange(z.shape[1])), z)
    for a in angle:
        u, v = sin(radians(a))/.5, -cos(radians(a))/.5
        grid = [0., 20.]
        for t in (u, v):
            grid.extend(i/abs(t) for i in range(1, ceil(20*abs(t))))
        grid.sort()
        x = np.array([0.] + [b for a, b in zip(grid, grid[1:]) if b-a > 1e-11])
        test = np.concatenate([x, (x[:-1]+x[1:])/2])
        y = interp(np.stack((121+v*test, 145+u*test), axis=-1)) - z[121, 145]
        h, mid = y[:len(x)], y[len(x):]
        delta = np.diff(x)
        qa = (2*(h[1:]+h[:-1])-4*mid)/delta**2
        qb = np.diff(h)/delta-qa*delta
        maximum = max(max(h[1:]/x[1:]), qb[0])
        for start, length, a, b, c in zip(x[:-1], delta, qa, qb, h[:-1]):
            if a >= 0 or start == 0:
                continue
            r2 = (c-b*start)/a + start**2
            if r2 > 0:
                t = sqrt(r2)-start
                if 0 < t < length:
                    maximum = max(maximum, (a*t*t+b*t+c)/(t+start))
        yield degrees(atan(maximum))


def diffuse(z, p, q, n, k):
    up = 1/hypot(1, p, q)
    az = np.arange(n)*360/n
    values = []
    for a, h in zip(az, horizon(z, az)):
        b = -up*(p*sin(radians(a))+q*cos(radians(a)))
        lower = max(0, radians(h), atan2(-b, up))
        values.append(quad(lambda r: (1+k*sin(r))*(up*sin(r)+b*cos(r))*cos(r), lower, pi/2)[0])
    return 100*fsum(values)/n/(.5+k/3)


def check(root, dem, days):
    with gdal.Open(str(dem)) as src:
        z = src.ReadAsArray().astype(float)
    p, q = z[121, 146]-z[121, 144], z[120, 145]-z[122, 145]
    tilt, bearing = degrees(atan(hypot(p, q))), degrees(atan2(-p, -q)) % 360

    def solar(command, options, expected):
        dest = root/"test.tif"
        run([terrain, "solar", command, dem, dest, "--window", "145,121,1,1", "--radius", "20",
             *options.split()], check=True)
        with gdal.Open(str(dest)) as src:
            actual = src.ReadAsArray().ravel()
        dest.unlink()
        if command == "shadow-mask":
            np.testing.assert_array_equal(actual, expected)
        elif command == "sunshine-duration":
            assert actual[0]*3600 == expected
        else:
            np.testing.assert_allclose(actual, expected, atol=1e-10, rtol=1e-10)
        return actual

    for k, model in [(0, "uniform"), (2, "overcast")]:
        for n in (16, 32, 64, 1440):
            sky = diffuse(z, p, q, n, k)
            if k == 0 and n == 32:
                default_sky = sky
            opts = f"--sun-azimuth 180 --sun-elevation 30 --dni 0 --dhi 100 --directions {n} --sky-model {model}"
            solar("irradiance", opts, [0, sky, sky])
            print(dem.stem, model, n, sky)
    south, = horizon(z, [180])
    for elevation in (30, 60):
        snapshot = f"--sun-azimuth 180 --sun-elevation {elevation}"
        solar("shadow-mask", snapshot, [int(elevation <= south)])
        direct = beam_component(tilt, bearing, 90-elevation, 180, 800) if elevation > south else 0
        solar("irradiance", snapshot+" --dni 800 --dhi 100", [direct, default_sky, direct+default_sky])
    for start, step, actual, reference in days:
        for angles in (actual, reference):
            if angles is None:
                continue
            a, h = angles[angles[:, 1] > 0].T
            a = (a-gamma) % 360
            heights = np.array(list(horizon(z, a)))
            visible = h > heights
            if step == 300:
                report = run([terrain, "visibility", "horizon", dem, "--xy", "2607622.75,1228789.25",
                              "--observer-height", "0", "--radius", "20", "--azimuths", ",".join(map(str, a))],
                             text=True, check=True, capture_output=True)
                t4 = [float(row["elevationDegrees"]) for row in DictReader(StringIO(report.stdout))]
                errors = np.abs(heights-t4)
                print(dem.stem, start.month, len(a), "rays, max error", max(errors), "at", a[errors.argmax()])
                assert max(errors) < 1e-9
                np.testing.assert_array_equal(h > t4, visible)
            if angles is reference:
                np.testing.assert_array_equal(actual_visible, visible)
                continue
            actual_visible = visible
            direct = fsum(beam_component(tilt, bearing, 90-h[visible], a[visible], 800))*step/3600
            diffuse_energy = default_sky*len(a)*step/3600
            end = start+timedelta(days=1)
            options = (f"--latitude {site[0]} --longitude {site[1]} --grid-convergence {gamma} "
                       f"--start {start.isoformat()} --end {end.isoformat()} --step-seconds {step}")
            seconds = int(visible.sum())*step
            solar("sunshine-duration", options, seconds)
            expected = [direct, diffuse_energy, direct+diffuse_energy]
            result = solar("irradiation", options+" --dni 800 --dhi 100", expected)
            print(start.month, step, seconds/60, result, "max Wh/m2 error", max(abs(result-expected)))


def main():
    with TemporaryDirectory() as directory:
        root = Path(directory)
        days = list(positions(root))
        for name in ("solothurn", "solothurn-dsm"):
            check(root, Path("examples/fixtures")/(name+".tif"), days)


if __name__ == "__main__":
    main()
