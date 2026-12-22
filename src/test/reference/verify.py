"""Check the installed CLI with GDAL and NumPy. Add --relief for RVT-Py 2.2.1 or 2.2.3."""
from argparse import ArgumentParser
from math import lcm
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

import numpy as np
from osgeo import gdal, osr

gdal.UseExceptions()
terrain = Path("build/install/terrain/bin/terrain").resolve()


def compare(name, heights, convention, gap=False):
    print(name, flush=True)
    with TemporaryDirectory() as directory:
        root = Path(directory)
        dem, result, reference = (root / f"{stem}.tif" for stem in ("dem", "slope", "reference"))
        rows, cols = heights.shape
        crs = osr.SpatialReference()
        crs.SetFromUserInput("EPSG:2056+5728")
        transform = (2600000, 1, 0, 1200000, 0, -1)
        with gdal.GetDriverByName("GTiff").Create(str(dem), cols, rows, 1, gdal.GDT_Float64,
                                                 options=["GEOTIFF_VERSION=1.1"]) as src:
            src.SetSpatialRef(crs)
            src.SetGeoTransform(transform)
            src.SetMetadataItem("AREA_OR_POINT", convention)
            band = src.GetRasterBand(1)
            band.SetUnitType("m")
            band.SetNoDataValue(-9999)
            band.WriteArray(heights)

        run([terrain, "morphometry", "slope", dem, result], check=True)
        run(["gdaldem", "slope", dem, reference, "-alg", "ZevenbergenThorne", "-s", "1", "-q"], check=True)
        with gdal.Open(str(result)) as out, gdal.Open(str(reference)) as ref:
            assert (out.RasterXSize, out.RasterYSize, out.RasterCount) == (cols, rows, 1)
            assert out.GetGeoTransform() == transform
            assert out.GetMetadataItem("AREA_OR_POINT") == convention
            assert out.GetSpatialRef().GetAuthorityCode(None) == "2056"
            assert not out.GetSpatialRef().IsCompound()
            slope = out.GetRasterBand(1)
            assert slope.DataType == gdal.GDT_Float64 and slope.GetUnitType() == "degree"
            assert slope.GetDescription() == "slope" and np.isnan(slope.GetNoDataValue())
            assert slope.GetScale() is None and slope.GetOffset() is None
            actual = slope.ReadAsArray()
            expected = ref.ReadAsArray()
            valid = expected != ref.GetRasterBand(1).GetNoDataValue()
            extra = {(int(x), int(y)) for y, x in np.argwhere(np.isfinite(actual) & ~valid)}
            print("valid (Terrain, GDAL)", np.isfinite(actual).sum(), valid.sum(), "extra (x,y)", sorted(extra))
            assert extra == ({(2, 2), (2, 4), (4, 2), (4, 4)} if gap else set())
            assert np.isnan(actual[~np.isfinite(actual)]).all()
            assert np.isfinite(actual[valid]).all()
            np.testing.assert_array_equal(slope.GetMaskBand().ReadAsArray() != 0, np.isfinite(actual))
            diff = np.where(valid, np.abs(actual - expected), -1)
            y, x = np.unravel_index(diff.argmax(), diff.shape)
            print(f"max error {diff[y, x]:.12g} degrees at ({x},{y}), above tolerance {(diff > 1e-5).sum()}")
            assert diff.max() <= 1e-5
            if gap:
                assert np.isfinite(actual).sum() == 44
                np.testing.assert_allclose(actual[np.isfinite(actual)], 45, rtol=0, atol=1e-12)


parser = ArgumentParser(description=__doc__)
parser.add_argument("--relief", action="store_true", help="also check relief against RVT-Py 2.2.1 or 2.2.3")
parser.add_argument("--solar", action="store_true", help="also check solar geometry and radiation with SciPy and pvlib")
args = parser.parse_args()
print(gdal.VersionInfo("--version"))
ramp = np.tile(np.arange(9, dtype=float) + 100, (9, 1))
compare("ramp", ramp, "Area")
ramp[3, 3] = -9999
compare("gap", ramp, "Point", gap=True)
y, x = np.indices((259, 515))
compare("tile boundaries", 100 + (x * x + 3 * y) / 512, "Area")


def derivatives(root):
    """Exercise the zero-based band choice on exactly representable metric heights."""
    source = root / "stack.tif"
    y, x = np.indices((33, 47))
    z = (x + 2 * y + (x * y) % 5).astype(float)
    crs = osr.SpatialReference()
    crs.ImportFromEPSG(2056)
    transform = (2600000, 1, 0, 1200000, 0, -1)
    with gdal.GetDriverByName("GTiff").Create(str(source), 47, 33, 3, gdal.GDT_Float64) as dem:
        dem.SetSpatialRef(crs)
        dem.SetGeoTransform(transform)
        for index, values in enumerate((x * 0, z, 2 * z), start=1):
            band = dem.GetRasterBand(index)
            band.SetUnitType("m")
            band.SetNoDataValue(-9999)
            band.WriteArray(values)

    def calculate(name, *options):
        result = root / f"{name}.tif"
        result.unlink(missing_ok=True)
        run([terrain, "morphometry", name, source, result, "--band", "1", *options], check=True)
        return gdal.Open(str(result))

    def check(name, unit, options, reference, tolerance, band=2):
        with calculate(name, *options) as out, gdal.DEMProcessing(
                "", gdal.Open(str(source)), name, format="MEM", band=band, **reference) as ref:
            assert out.GetGeoTransform() == transform and out.RasterCount == 1
            assert out.GetSpatialRef().IsSame(crs)
            result = out.GetRasterBand(1)
            assert result.GetUnitType() == unit and result.GetDescription() == name
            expected = ref.ReadAsArray()
            valid = expected != ref.GetRasterBand(1).GetNoDataValue()
            actual = result.ReadAsArray()
            np.testing.assert_array_equal(np.isnan(actual), ~valid)
            d = np.abs(actual[valid] - expected[valid])
            if name == "aspect":
                d = np.minimum(d, 360 - d)
                assert np.all((actual[valid] >= 0) & (actual[valid] < 360))
            row, col = np.argwhere(valid)[d.argmax()]
            print(name, *options, f"n={d.size} max={d.max():.9g} {unit} at ({col},{row}) above={(d > tolerance).sum()}")
            assert d.max() <= tolerance

    for method, alg in [("zevenbergen-thorne", "ZevenbergenThorne"), ("horn", "Horn")]:
        check("slope", "degree", ["--method", method], dict(alg=alg, scale=1), 1e-5)
        check("aspect", "degree", ["--method", method], dict(alg=alg), 5e-5)
    check("slope", "percent", ["--unit", "percent", "--z-factor", "0.25"],
          dict(alg="ZevenbergenThorne", scale=4, slopeFormat="percent"), 2e-5)
    check("slope", "degree", ["--z-factor", "2"], dict(alg="ZevenbergenThorne", scale=1), 1e-5, band=3)
    for method in ["Riley", "Wilson"]:
        check("tri", "m", ["--method", method.lower()], dict(alg=method), 1e-5)
    check("tpi", "m", [], {}, 1e-5)
    with calculate("normals") as out:
        assert out.RasterCount == 3 and out.GetGeoTransform() == transform
        for i, name in enumerate(["normal_east", "normal_north", "normal_up"], start=1):
            b = out.GetRasterBand(i)
            assert b.GetDescription() == name and b.GetUnitType() == "1"
            assert b.DataType == gdal.GDT_Float64 and np.isnan(b.GetNoDataValue())
            assert b.GetColorInterpretation() in (gdal.GCI_GrayIndex, gdal.GCI_Undefined)
        data = out.ReadAsArray()
        valid = np.zeros(z.shape, dtype=bool)
        valid[1:-1, 1:-1] = True
        assert np.isnan(data[:, ~valid]).all() and (data[2, valid] > 0).all()
        dy, dx = np.gradient(z)
        expected = np.stack((-dx, dy, np.ones_like(z)))
        expected /= np.linalg.norm(expected, axis=0)
        delta = np.abs(data - expected)
        np.testing.assert_allclose(np.linalg.norm(data[:, valid], axis=0), 1, atol=1e-12, rtol=0)
        component, row, col = np.unravel_index(np.nanargmax(delta), delta.shape)
        print(f"normals max={np.nanmax(delta):.9g} at ({col},{row}) component={component} above={(delta > 1e-12).sum()}")
        np.testing.assert_allclose(data[:, valid], expected[:, valid], atol=1e-12, rtol=0)


def differences(root):
    """Keep known differences in definitions separate from the accuracy tests."""
    crs = osr.SpatialReference()
    crs.ImportFromEPSG(2056)

    def pair(name, heights, dx=1, options=(), **reference):
        source, target = root / "input.tif", root / "output.tif"
        with gdal.GetDriverByName("GTiff").Create(str(source), 9, 9, 1, gdal.GDT_Float64) as dem:
            dem.SetSpatialRef(crs)
            dem.SetGeoTransform((2600000, dx, 0, 1200000, 0, -1))
            band = dem.GetRasterBand(1)
            band.SetUnitType("m")
            band.SetNoDataValue(-9999)
            band.WriteArray(heights)
        target.unlink(missing_ok=True)
        run([terrain, "morphometry", name, source, target, *options], check=True)
        with gdal.Open(str(target)) as out, gdal.DEMProcessing(
                "", str(source), name, format="MEM", **reference) as ref:
            values = ref.ReadAsArray()
            values[values == ref.GetRasterBand(1).GetNoDataValue()] = np.nan
            return out.ReadAsArray(), values

    y, x = np.indices((9, 9))
    for method, alg in [("horn", "Horn"), ("zevenbergen-thorne", "ZevenbergenThorne")]:
        a, b = pair("aspect", 2 * x + y, dx=2, options=("--method", method), alg=alg)
        np.testing.assert_allclose([a[4, 4], b[4, 4]], [315, 296.56506], rtol=0, atol=5e-5)
    z = np.zeros((9, 9))
    z[4, 3], z[4, 5] = -2, 4
    a, b = pair("roughness", z)
    assert a[4, 4] == 4 and b[4, 4] == 6
    z.fill(0)
    z[4, 4] = 8
    a, b = pair("roughness", z)
    assert a[4, 4] == b[4, 4] == 8
    z = 100 + x
    z[3, 3] = -9999
    a, b = pair("slope", z, options=("--compute-edges",), alg="ZevenbergenThorne", scale=1, computeEdges=True)
    assert np.isfinite(a).sum() == 76 and np.isnan(a[3, 4]) and np.isfinite(b).sum() == 80
    np.testing.assert_allclose([a[0, 0], a[4, 0], b[0, 0], b[4, 0], b[3, 4]],
                               [45, 45, 26.56505, 45, 26.56505], rtol=0, atol=1e-5)
    print("rectangular cells, roughness and edge differences confirmed")


def relief(root, with_rvt):
    if with_rvt:
        from importlib.metadata import version
        from rvt import vis
        print("RVT-Py", version("rvt-py"))
    source = Path("examples/fixtures/solothurn.tif")
    with gdal.Open(str(source)) as dem:
        heights = dem.ReadAsArray()
        transform = dem.GetGeoTransform()
        crs = dem.GetSpatialRef()

    def compute(command, *options, bands=1, border=1):
        path = root / f"{command}.tif"
        path.unlink(missing_ok=True)
        run([terrain, "relief", command, source, path, *options], check=True)
        with gdal.Open(str(path)) as out:
            assert out.GetGeoTransform() == transform and out.GetSpatialRef().IsSame(crs)
            assert out.RasterCount == bands
            for i in range(bands):
                b = out.GetRasterBand(i + 1)
                assert b.GetUnitType() == ("m" if command in ("slrm", "msrm") else "degree" if command.endswith("openness") else "1")
                assert b.DataType == gdal.GDT_Float64 and np.isnan(b.GetNoDataValue())
                assert b.GetColorInterpretation() in (gdal.GCI_GrayIndex, gdal.GCI_Undefined)
                if command == "mstp":
                    assert b.GetDescription() == ("mstp_local", "mstp_meso", "mstp_broad")[i]
                elif command == "pca-multi-hillshade":
                    assert b.GetDescription() == f"pc_{i+1}"
                elif bands > 1:
                    assert b.GetDescription() == f"hillshade_az_{360*i/bands:g}"
            data = out.ReadAsArray()
            assert data.shape[-2:] == heights.shape
            valid = np.zeros_like(data, dtype=bool)
            valid[..., border:-border, border:-border] = True
            np.testing.assert_array_equal(np.isnan(data), ~valid)
            assert np.isfinite(data[valid]).all()
            if command not in ("slrm", "msrm", "mstp", "local-dominance", "pca-multi-hillshade"):
                assert data[valid].min() >= 0 and data[valid].max() <= (180 if command.endswith("openness") else 1)
            return data[..., border:-border, border:-border]

    def check(name, actual, expected, tolerance, border=1):
        assert actual.shape == expected.shape and np.isfinite(expected).all()
        error = np.abs(actual - expected)
        pos = np.unravel_index(error.argmax(), error.shape)
        row, col = pos[-2:]
        print(name, f"n={error.size} max={error.max():.10g} at ({col+border},{row+border})",
              f"band={int(pos[0]) if error.ndim == 3 else 0} above={(error > tolerance).sum()}")
        assert error.max() <= tolerance

    for method, alg in [("horn", "Horn"), ("zevenbergen-thorne", "ZevenbergenThorne")]:
        shade = compute("hillshade", "--method", method)
        with gdal.DEMProcessing("", str(source), "hillshade", format="MEM", alg=alg,
                                scale=1, zFactor=1, azimuth=315, altitude=35) as ref:
            byte = ref.ReadAsArray()
            assert np.count_nonzero(byte) == shade.size and byte[1:-1, 1:-1].min() > 0
            check("GDAL " + method, 1 + 254 * shade, byte[1:-1, 1:-1], 0.5001)
        if with_rvt and method == "zevenbergen-thorne":
            check("RVT single", shade, vis.hillshade(heights, 0.5, 0.5, 315, 35)[1:-1, 1:-1], 1e-6)

    options = ["--directions", "4", "--sun-elevation", "30"]
    stack = compute("multi-hillshade", *options, bands=4)
    check("mean", compute("mean-hillshade", *options), stack.mean(axis=0), 1e-12)
    weighted = compute("mean-hillshade", *options, "--weights", "0,1,0,3")
    check("weighted", weighted, (stack[1] + 3 * stack[3]) / 4, 1e-12)
    local = compute("slrm", "--radius", "10", border=20)
    windows = np.lib.stride_tricks.sliding_window_view(heights, (41, 41))
    direct = heights[20:-20, 20:-20] - windows.mean(axis=(-2, -1), dtype=np.float64)
    check("NumPy SLRM", local, direct, 1e-12, 20)
    if with_rvt:
        # RVT-Py 2.2.1 already removes a one-cell border on each side of the stack.
        reference = vis.multi_hillshade(heights, 0.5, 0.5, 4, 30)
        check("RVT stack", stack, reference, 1e-6)
        for i, azimuth in enumerate(range(0, 360, 90)):
            single = vis.hillshade(heights, 0.5, 0.5, azimuth, 30)
            check(f"RVT {azimuth}", stack[i], single[1:-1, 1:-1], 1e-6)
        check("RVT SLRM", local, vis.slrm(heights, 20)[20:-20, 20:-20], 4e-5, 20)

        # T2.4. Compare only fully supported inner cells, in metres and in signed bands.
        z = heights.astype(np.float64)
        squares = np.lib.stride_tricks.sliding_window_view(z, (51, 51))
        msrm = compute("msrm", border=25)
        check("NumPy MSRM", msrm, (z[25:-25, 25:-25] - squares.mean(axis=(-2, -1))) / 5, 1e-12, 25)
        check("RVT MSRM", msrm, vis.msrm(heights, 0.5, 1, 20, 2)[25:-25, 25:-25], 4e-6, 25)

        # Bilinear interpolation using SciPy at metre offsets. RVT rounds to pixel centres.
        from scipy.ndimage import map_coordinates
        ld = compute("local-dominance", border=40)
        rows, cols = np.mgrid[40:z.shape[0]-40, 40:z.shape[1]-40]
        total = weight = 0
        for a in np.deg2rad(np.arange(0, 360, 15)):
            for r in range(10, 21):
                sample = map_coordinates(z, [rows - 2*r*np.cos(a), cols + 2*r*np.sin(a)], order=1)
                total += (2 + 1/r) * np.maximum(0, z[40:-40, 40:-40] + 1.7 - sample)
                weight += 2 + 1/r
        check("SciPy dominance", ld, total / (1.7 * weight), 1e-12, 40)
        rounded = vis.local_dominance(heights, 20, 40, 2, 15, 1.7)[40:-40, 40:-40]
        print("RVT dominance, different sampling, maximum difference", np.max(np.abs(rounded - ld)))

        position = compute("mstp", bands=3, border=80)
        for band, scale in enumerate(((4, 12, 4), (16, 32, 8), (40, 80, 20))):
            best = np.zeros_like(position[band])
            for r in range(scale[0], scale[1] + 1, scale[2]):
                windows = np.lib.stride_tricks.sliding_window_view(z, (2*r+1, 2*r+1))
                for y, row in enumerate(best):
                    # Limit the temporary storage of the two-pass standard deviation to one row.
                    samples = windows[80-r+y, 80-r:80-r+row.size]
                    dev = (z[80+y, 80:-80] - samples.mean(axis=(1, 2))) / samples.std(axis=(1, 2))
                    row[:] = np.where(np.abs(dev) > np.abs(row), dev, row)
            check(f"NumPy MSTP {band}", position[band], best, 1e-11, 80)
            ref = vis.max_elevation_deviation(z, *scale)[80:-80, 80:-80]
            print("RVT MSTP with 1e-6 m denominator offset", band, np.max(np.abs(ref - best)))
        path = root / "position-color.tif"
        run([terrain, "relief", "mstp", source, path, "--color"], check=True)
        with gdal.Open(str(path)) as result:
            color = result.ReadAsArray()
        expected = np.zeros_like(color)
        expected[:3, 80:-80, 80:-80] = np.floor(255 * (1 - np.exp(-0.9 * np.abs(position[::-1]))) + 0.5)
        expected[3, 80:-80, 80:-80] = 255
        np.testing.assert_array_equal(color, expected)
        print("MSTP", color.size, "identical bytes")

        from rvt import blend_func
        slope_path = root / "vat-slope.tif"
        run([terrain, "morphometry", "slope", source, slope_path], check=True)
        with gdal.Open(str(slope_path)) as out:
            slope = out.ReadAsArray()
        check("RVT slope", slope[1:-1, 1:-1],
              vis.slope_aspect(heights, 0.5, 0.5, "degree")["slope"][1:-1, 1:-1], 1e-4)
        presets = []
        for name, radius, noise, elevation, max_slope, min_op, min_svf in (
                ("general", 10, 0, 35, 50, 68, 0.7), ("flat", 20, 3, 15, 15, 85, 0.9)):
            inner = np.s_[radius:-radius, radius:-radius]
            args = ("--radius", str(radius / 2), "--noise", str(noise))
            # RVT rolls the input east, which samples the west. Reflect its preferred bearing.
            sky = vis.sky_view_factor(heights, 0.5, True, True, True, 16, radius, noise, 45)
            inverse = vis.sky_view_factor(-heights, 0.5, False, True, False, 16, radius, noise)
            for command, ref in (("svf", sky["svf"]), ("asvf", sky["asvf"]),
                                 ("positive-openness", sky["opns"]), ("negative-openness", inverse["opns"])):
                result = compute(command, *args, border=radius)
                check(f"RVT {name} {command}", result, ref[inner],
                      1e-4 if command.endswith("openness") else 1e-6, radius)
            light = compute("hillshade", "--sun-elevation", str(elevation))[radius-1:1-radius, radius-1:1-radius]
            check(f"RVT {name} hillshade", light, vis.hillshade(heights, 0.5, 0.5, 315, elevation)[inner], 1e-6, radius)
            base = (light + 1 - np.clip(slope[inner] / max_slope, 0, 1)) / 2
            op = np.clip((sky["opns"][inner] - min_op) / (93 - min_op), 0, 1)
            svf = np.clip((sky["svf"][inner] - min_svf) / (1 - min_svf), 0, 1)
            # blend_overlay modifies the background. Keep the original for the 50% blend.
            overlay = blend_func.blend_overlay(op, base.copy())
            mixed = blend_func.render_images(overlay, base, 50)
            expected = blend_func.render_images(mixed * svf, mixed, 25)
            actual = compute("vat", "--preset", name, border=radius)
            check(f"VAT {name}", actual, expected, 1e-6, radius)
            presets.append(actual)
        combined = compute("vat", border=20)
        check("Combined VAT", combined, (presets[0][10:-10, 10:-10] + presets[1]) / 2, 1e-12, 20)

        # Independent colour calculation on the common valid interior, using NumPy interpolation.
        red_path = root / "red.tif"
        run([terrain, "relief", "simple-red-relief", source, red_path], check=True)
        with gdal.Open(str(red_path)) as out:
            assert out.GetGeoTransform() == transform and out.GetSpatialRef().IsSame(crs)
            assert out.RasterCount == 4
            for i, role in enumerate((gdal.GCI_RedBand, gdal.GCI_GreenBand, gdal.GCI_BlueBand, gdal.GCI_AlphaBand)):
                b = out.GetRasterBand(i + 1)
                assert b.DataType == gdal.GDT_Byte and b.GetNoDataValue() is None and b.GetColorInterpretation() == role
            actual = out.ReadAsArray()
        expected = np.zeros_like(actual)
        core = np.s_[40:-40, 40:-40]
        squares = np.lib.stride_tricks.sliding_window_view(heights, (81, 81))
        local = heights[core] - squares.mean(axis=(-2, -1), dtype=np.float64)
        for i, (low, high, steep) in enumerate(((0, 254, 182), (158, 255, 39), (162, 172, 0))):
            channel = np.interp(local, [-7.79, -1, 8.42], [low, 138, high])
            adjusted = np.clip((channel / 255 - 0.5) * 1.44 + 0.5 + 40 / 255, 0, 1)
            expected[i][core] = np.floor(adjusted * np.interp(slope[core], [0, 50], [255, steep]) + 0.5)
        expected[3][core] = 255
        np.testing.assert_array_equal(actual, expected)
        print("Simple Red Relief", actual.size, "identical bytes")

        # T8.1. Combine the independently checked numeric layers without intermediate byte rounding.
        def rgba(command, rgb, margin, *flags):
            path = root / f"{command}-rgba.tif"
            run([terrain, "relief", command, source, path, *flags], check=True)
            with gdal.Open(str(path)) as image:
                assert image.GetGeoTransform() == transform and image.GetSpatialRef().IsSame(crs)
                assert image.RasterCount == 4
                for i, role in enumerate((gdal.GCI_RedBand, gdal.GCI_GreenBand, gdal.GCI_BlueBand, gdal.GCI_AlphaBand)):
                    b = image.GetRasterBand(i + 1)
                    assert b.DataType == gdal.GDT_Byte and b.GetNoDataValue() is None and b.GetColorInterpretation() == role
                actual = image.ReadAsArray()
            expected = np.zeros_like(actual)
            expected[:3, margin:-margin, margin:-margin] = np.floor(255 * np.clip(rgb, 0, 1) + .5)
            expected[3, margin:-margin, margin:-margin] = 255
            check(command + " RGBA", actual.astype(float), expected, 0, 0)

        def norm(x, lo, hi):
            return np.clip((x - lo) / (hi - lo), 0, 1)

        def overlay(base, layer, opacity):
            # RVT mutates the background. Retain the original for the opacity step.
            top = blend_func.blend_overlay(layer.copy(), base.copy())
            return opacity * top + (1 - opacity) * base

        pos = compute("positive-openness", "--radius", "5", border=10)
        neg = compute("negative-openness", "--radius", "5", border=10)
        near = compute("svf", "--radius", "5", border=10)
        far = compute("svf", "--radius", "10", "--noise", "3", border=20)
        sky = (norm(near[70:-70, 70:-70], .7, 1) + norm(far[60:-60, 60:-60], .9, 1)) / 2
        detail = (norm((pos-neg)[70:-70, 70:-70], -15, 15) + norm(ld[40:-40, 40:-40], .5, 1.8)) / 2
        from matplotlib import colormaps
        reds = colormaps["Reds"].resampled(9)(np.arange(9))[:, :3]
        base = np.stack([np.interp(slope[80:-80, 80:-80], np.linspace(0, 55, 9), channel) for channel in reds.T])
        base *= detail * (.75 + .25 * norm(sky, -.5, .5))
        layer = 1 - np.exp(-.9 * np.abs(position[::-1]))
        rgba("e4mstp", np.stack([overlay(b, a, .9) for b, a in zip(base, layer)]), 80)

        stack = compute("multi-hillshade", bands=16)
        matrix = stack.reshape(16, -1).T
        centred = matrix - matrix.mean(axis=0)
        u, singular, vt = np.linalg.svd(centred, full_matrices=False)
        signs = np.sign(vt[np.arange(3), np.argmax(abs(vt[:3]), axis=1)])
        scores = ((u[:, :3] * singular[:3] * signs).T).reshape(3, *stack.shape[1:])
        check("SVD scores", compute("pca-multi-hillshade", bands=3), scores, 1e-8)
        sigma = singular[:3] / np.sqrt(len(matrix) - 1)
        rgba("pca-multi-hillshade", .5 + scores / (4 * sigma[:, None, None]), 1, "--color")

        prism = []
        for azimuth in ("315", "22.5", "90"):
            h = compute("hillshade", "--sun-azimuth", azimuth)[9:-9, 9:-9]
            prism.append(overlay(overlay(h, 1 - norm(neg, 68, 93), .5), norm(pos, 68, 93), .5))
        rgba("enhanced-prismatic-openness", np.stack(prism), 10)


def visibility(root):
    """Independent exact check for the two complete 0.5 m Solothurn grids."""
    a, b = "2607610.25,1228789.75", "2607630.25,1228789.75"
    # Represent the local Float32 heights and 1.7 m eye height as integers.
    unit = 10 * 2**16
    eye = 17 * (unit // 10)

    def sight(x, i, j):
        dx, dy = i - x, j - 120
        if dx*dx + dy*dy > 40**2:
            return -1
        if dx == dy == 0:
            return 1
        # Common denominator for crossings and midpoints, independent of traversal order.
        n, m = abs(dx) or 1, abs(dy) or 1
        d = 2 * lcm(n, m)
        knots = sorted(set(range(0, d+1, d//n)) | set(range(0, d+1, d//m)))

        def excess(k):
            u, r = divmod(k*dx, d)
            v, s = divmod(k*dy, d)
            u += x
            v += 120
            top = (d-r)*z[v][u] + r*z[v][u+1]
            bottom = (d-r)*z[v+1][u] + r*z[v+1][u+1]
            line = (d-k)*(z[120][x]+eye) + k*z[j][i]
            return (d-s)*top + s*bottom - d*line

        left = -eye*d*d
        for p, q in zip(knots, knots[1:]):
            right = excess(q)
            middle = excess((p+q)//2)
            # Fit a quadratic to three samples. Compare its vertex without division.
            quad = 2*(left + right - 2*middle)
            slope = right - left - quad
            if right > 0 or (0 < slope < -2*quad and slope*slope > 4*quad*left):
                return 0
            left = right
        return 1

    for name in ("solothurn", "solothurn-dsm"):
        source = Path("examples/fixtures", name + ".tif")
        with gdal.Open(str(source)) as dem:
            band = dem.GetRasterBand(1)
            assert band.GetMaskBand().ReadAsArray().all()
            scaled = band.ReadAsArray().astype(float) * unit
            np.testing.assert_array_equal(scaled, np.rint(scaled))
            z = scaled.astype(np.int64).tolist()
        first, second = (np.array([[sight(x, i, j) for i in range(100, 181)]
                                  for j in range(80, 161)]) for x in (120, 160))
        counts = np.where(np.maximum(first, second) < 0, -1, (first == 1).astype(int) + (second == 1))
        for site, expected in ((a, first), (b, second), (a + "," + b, counts)):
            output = root / f"{name}-{site}.tif"
            command, option = ("viewshed", "--xy") if site in (a, b) else ("cumulative-viewshed", "--observers")
            run([terrain, "visibility", command, source, output, option, site, "--radius", "20",
                 "--window", "100,80,81,81", "--tile", "16,16", "--threads", "3"], check=True)
            with gdal.Open(str(output)) as result:
                np.testing.assert_array_equal(result.ReadAsArray(), expected)
            print(name, site, expected.size, "identical visibility values")


def hydrology(root):
    """Full source, open perimeter. Derive spill levels by repeated relaxation."""
    from collections import deque
    from heapq import heapify, heappop, heappush
    from math import hypot, inf

    source = Path("examples/fixtures/solothurn.tif")
    with gdal.Open(str(source)) as dem:
        transform = dem.GetGeoTransform()
        crs = dem.GetSpatialRef()
        assert dem.GetRasterBand(1).GetMaskBand().ReadAsArray().all()
        z = dem.ReadAsArray().astype(float)
    rows, cols = z.shape
    assert (cols, rows) == (290, 242) and transform == (2607550, .5, 0, 1228850, 0, -.5)
    z = z.ravel()
    steps = [(1,-1), (1,0), (1,1), (0,1), (-1,1), (-1,0), (-1,-1), (0,-1)]
    neighbours = [[(i + y*cols+x, 1 << k, hypot(.5*x, .5*y)) for k, (x, y) in enumerate(steps)
                   if 0 <= i%cols+x < cols and 0 <= i//cols+y < rows] for i in range(z.size)]
    edge = [i for i, nb in enumerate(neighbours) if len(nb) < 8]
    level = np.full(z.size, inf)
    level[edge] = z[edge]
    pending = deque(edge)
    while pending:
        i = pending.popleft()
        for j, _, _ in neighbours[i]:
            candidate = max(level[i], z[j])
            if candidate < level[j]:
                level[j] = candidate
                pending.append(j)

    def groups(mask, heights):
        remaining = set(np.flatnonzero(mask).tolist())
        while remaining:
            group = [remaining.pop()]
            for i in group:
                for j, _, _ in neighbours[i]:
                    if j in remaining and heights[i] == heights[j]:
                        group.append(j)
                        remaining.remove(j)
            yield group

    def check(name, command, path, expected, description, unit, *flags):
        if command in ("fill-depressions", "breach-depressions"):
            print(name, "changed", np.count_nonzero(expected != z), "volume", abs(expected-z).sum()*.25)
        target = root / ("hydro-" + name + ".tif")
        inputs = path if isinstance(path, tuple) else (path,)
        run([terrain, "hydrology", command, *inputs, target, *flags], check=True)
        with gdal.Open(str(target)) as result:
            assert result.GetGeoTransform() == transform and result.GetSpatialRef().IsSame(crs)
            band = result.GetRasterBand(1)
            assert result.RasterCount == 1 and band.DataType == gdal.GDT_Float64
            assert np.isnan(band.GetNoDataValue())
            np.testing.assert_array_equal(band.GetMaskBand().ReadAsArray().ravel() != 0, np.isfinite(expected))
            assert band.GetDescription() == description and band.GetUnitType() == unit
            assert band.GetScale() is None and band.GetOffset() is None
            actual = band.ReadAsArray().ravel()
            if command in ("twi", "mfd-accumulation"):
                diff = abs(actual-expected)
                peak = np.nanargmax(diff)
                print(name, "different", np.count_nonzero(diff > 0), "max", diff[peak], "at", peak%cols, peak//cols)
                np.testing.assert_array_equal(np.isnan(actual), np.isnan(expected))
                different = np.flatnonzero(diff > 1e-12*np.maximum(1, abs(expected)))
            else:
                different = np.flatnonzero((actual != expected) & ~(np.isnan(actual) & np.isnan(expected)))
            if different.size:
                i = different[0]
                diff = abs(actual-expected)
                peak = np.nanargmax(diff)
                raise AssertionError((name, different.size, "first", i%cols, i//cols,
                                      "maximum", diff[peak], peak%cols, peak//cols))
            print("hydrology", name, actual.size, "within tolerance" if command in ("twi", "mfd-accumulation") else "identical", flush=True)
        return target

    def flow(heights, route=True):
        # Strict downhill steps first, then shortest paths on equal-height components.
        codes = np.zeros(z.size)
        targets = [-1] * z.size
        distance = np.full(z.size, -1)
        for i, nb in enumerate(neighbours):
            slope, code, target = max((((heights[i]-heights[j])/d, c, j) for j, c, d in nb),
                                      key=lambda item: item[0])
            if slope > 0:
                codes[i], targets[i], distance[i] = code, target, 0
        distance[edge] = 0
        if route:
            layer = set(np.flatnonzero(distance == 0))
            while layer:
                following = set()
                for i in layer:
                    for j, _, _ in neighbours[i]:
                        if distance[j] < 0 and heights[j] == heights[i]:
                            distance[j] = distance[i]+1
                            following.add(j)
                layer = following
            for i in np.flatnonzero(distance > 0):
                targets[i], codes[i] = next((j, c) for j, c, _ in neighbours[i]
                                             if heights[j] == heights[i] and distance[j] == distance[i]-1)
        # Walk the entire downstream path from every start, without counting incoming links.
        counts = np.zeros(z.size)
        for i in range(z.size):
            while i >= 0:
                counts[i] += 1
                i = targets[i]
        assert counts[codes == 0].sum() == z.size
        return codes, counts, distance < 0, targets

    def catchments(arrows, targets, counts, area_file):
        area = counts*.25
        for threshold, size in [(100, 2178), (500, 821)]:
            streams = (area >= threshold).astype(float)
            assert streams.sum() == size
            assert all(targets[i] < 0 or streams[targets[i]] for i in np.flatnonzero(streams))
            check("streams"+str(threshold), "streams", area_file, streams, "stream", "1",
                  "--min-area", str(threshold))

        # Exhaustive centre search and separate path walk from each cell.
        origin = 121*cols + 145
        nearest = min(np.flatnonzero(area >= 100),
                      key=lambda i: (hypot(i%cols-145, i//cols-121), -area[i], i))
        assert nearest == 115*cols+152
        south, west = 241*cols+210, 241*cols+62
        for name, outlets, sizes in [("pair", [south, west], [35280, 6676]),
                                     ("nested", [nearest, south], [3239, 32041]),
                                     ("direct", [origin], [1]), ("snap", [nearest], [3239])]:
            labels = np.full(z.size, -1)
            for i in range(z.size):
                j = i
                while j >= 0 and j not in outlets:
                    j = targets[j]
                if j >= 0:
                    labels[i] = outlets.index(j)
            assert np.bincount(labels[labels >= 0]).tolist() == sizes
            points = [origin] if name == "snap" else outlets
            xy = ",".join(f"{transform[0]+(i%cols+.5)*.5},{transform[3]-(i//cols+.5)*.5}" for i in points)
            options = ["--snap-distance", "5", "--min-area", "100"] if name == "snap" else []
            check(name, "watershed", arrows, labels, "watershed_id", "1",
                  "--xy" if len(points) == 1 else "--outlets", xy, *options)

        sca = check("specific", "flow-accumulation", arrows, area/.5, "specific_contributing_area",
                    "m", "--unit", "m")
        check("wide", "flow-accumulation", arrows, area, "specific_contributing_area",
              "m", "--unit", "m", "--flow-width", "1")
        slope = root / "hydro-slope.tif"
        run([terrain, "morphometry", "slope", source, slope], check=True)
        # Central differences span exactly one metre. Avoid the round trip via degrees.
        dem = z.reshape(rows, cols)
        gradient = np.hypot(dem[1:-1, 2:]-dem[1:-1, :-2], dem[:-2, 1:-1]-dem[2:, 1:-1])
        twi = np.full_like(dem, np.nan)
        twi[1:-1, 1:-1] = np.log((area.reshape(dem.shape)[1:-1, 1:-1]/.5) / gradient)
        with gdal.Open(str(slope)) as grade:
            angles = grade.ReadAsArray()
        from_slope = np.log(area.reshape(dem.shape) / .5 / np.tan(np.deg2rad(angles)))
        np.testing.assert_allclose(twi, from_slope, rtol=1e-12, atol=1e-12)
        check("twi", "twi", (sca, slope), twi.ravel(), "topographic_wetness_index", "1")

    def drainage():
        from math import fsum
        streams = root / "hydro-streams100.tif"
        mask = flow(level)[1] >= 400
        for name, path, heights, route in [("raw-stop", source, z, False),
                                           ("filled-stop", filled, level, False),
                                           ("filled-route", filled, level, True)]:
            codes, _, _, targets = flow(heights, route)
            arrows = root / ("hydro-" + name + ".tif")
            # Follow each full path independently, remembering only the first stream.
            first = np.full(z.size, -1)
            steps = np.zeros(z.size, dtype=int)
            for i in range(z.size):
                j = i
                while j >= 0:
                    if first[i] < 0 and mask[j]:
                        first[i] = j
                    j = targets[j]
                    steps[i] += 1
            for dem, values in ([(filled, level), (source, z)] if route else [(path, heights)]):
                expected = np.where(first >= 0, values-values[first], np.nan)
                key = "hand-" + name + "-" + dem.stem
                print(key, "reached", np.isfinite(expected).sum(), "negative", (expected < 0).sum())
                check(key, "hand", (dem, arrows, streams), expected, "height_above_drainage", "m")

            # Sort by elevation and remaining path length. Use unscaled powers and accurate sums.
            order = sorted(range(z.size), key=lambda i: (heights[i], steps[i]), reverse=True)
            ends = codes == 0
            for exponent in ([1.1] if route else [1.1, 2]):
                cells = np.ones(z.size)
                for i in order:
                    lower = [(j, ((heights[i]-heights[j])/d)**exponent)
                             for j, _, d in neighbours[i] if heights[i] > heights[j]]
                    if lower:
                        total = fsum(weight for _, weight in lower)
                        assert abs(fsum(weight/total for _, weight in lower)-1) <= 1e-14
                        for j, weight in lower:
                            cells[j] += cells[i]*(weight/total)
                    elif targets[i] >= 0:
                        cells[targets[i]] += cells[i]
                flags = ["--exponent", str(exponent), "--flats", "route" if route else "stop"]
                for unit, factor, description, symbol in [("cells", 1, "equivalent_cells", "1"),
                                                           ("m2", .25, "contributing_area", "m2")]:
                    key = f"mfd-{name}-{exponent}-{unit}"
                    result = check(key, "mfd-accumulation", path, cells*factor, description, symbol,
                                   "--unit", unit, *flags)
                    with gdal.Open(str(result)) as ds:
                        balance = fsum(ds.ReadAsArray().ravel()[ends])
                    print(key, "ends", ends.sum(), "balance", balance)
                    assert abs(balance-z.size*factor) <= 1e-12*z.size*factor

    def network(name, path, heights, route=True):
        codes, counts, closed, targets = flow(heights, route)
        end = np.argmax(counts)
        print(name, "ends", (codes == 0).sum(), "interior", (codes == 0).sum() - (codes[edge] == 0).sum(),
              "peak", counts[end], "at", end%cols, end//cols)
        arrows = check(name, "flow-direction", path, codes, "d8_direction", "1",
                       *([] if route else ["--flats", "stop"]))
        for mode, values, band, unit in [("cells", counts, "contributing_cells", "1"),
                                         ("m2", counts*.25, "contributing_area", "m2")]:
            result = check(name+mode, "flow-accumulation", arrows, values, band, unit, "--unit", mode)
            if name == "filled-route" and mode == "m2":
                catchments(arrows, targets, counts, result)
        if name == "filled-route":
            for key, value in [("--window", "210,241,1,1"), ("--bounds", "2607655,1228729,2607655.5,1228729.5")]:
                target = root / (name + key + ".tif")
                run([terrain, "hydrology", "flow-accumulation", arrows, target, "--unit", "m2", key, value], check=True)
                with gdal.Open(str(target)) as result:
                    assert result.GetGeoTransform() == (2607655, .5, 0, 1228729.5, 0, -.5)
                    np.testing.assert_array_equal(result.ReadAsArray(), [[8820]])
                    assert counts[241*cols+210] == 35280
        return closed

    closed = network("raw", source, z)
    check("depth", "depression-depth", source, level-z, "depression_depth", "m")
    filled = check("filled", "fill-depressions", source, level, "filled_elevation", "m")
    network("filled-route", filled, level)
    network("filled-stop", filled, level, False)
    network("raw-stop", source, z, False)
    drainage()
    limited = z.copy()
    for group in groups(level > z, level):
        if max(level[group]-z[group]) <= .25:
            limited[group] = level[group]
    path = check("limited", "fill-depressions", source, limited, "filled_elevation", "m", "--max-depth", ".25")
    network("limited-route", path, limited)

    # Reconstruct the proposed paths from independently known spill levels.
    order = dict(zip(edge, range(len(edge))))
    parent = {}
    heap = [(level[i], order[i], i) for i in edge]
    heapify(heap)
    while heap:
        _, _, i = heappop(heap)
        for j, _, d in neighbours[i]:
            if j not in order:
                order[j] = len(order)
                parent[j] = i, d
                heappush(heap, (level[j], order[j], j))
    paths = []
    for floor in groups(closed, z):
        start = i = min(floor, key=order.get)
        path, length = [], 0
        while i in parent and z[i] >= z[start]:
            i, d = parent[i]
            length += d
            path.append(i)
        paths.append((path, z[start], length))
    for name, depth, length in [("cut", inf, inf), ("shallow", .25, inf), ("short", .25, 2)]:
        result = z.copy()
        for path, base, distance in reversed(paths):
            if distance <= length and max(z[path])-base <= depth:
                result[path] = np.minimum(result[path], base)
        options = [] if depth == inf else ["--max-depth", str(depth)]
        if length != inf:
            options.extend(["--max-length", str(length)])
        path = check(name, "breach-depressions", source, result, "breached_elevation", "m", *options)
        network(name+"-route", path, result)


def landforms(root):
    """Independent profiles and circular means on the complete 0.5 m Solothurn grid."""
    from math import hypot, radians

    source = Path("examples/fixtures/solothurn.tif")
    with gdal.Open(str(source)) as dem:
        z = dem.ReadAsArray().astype(float)
        transform = dem.GetGeoTransform()
        assert transform[1] == .5 and transform[5] == -.5
        assert dem.GetRasterBand(1).GetMaskBand().ReadAsArray().all()
    rows, cols = z.shape

    def calculate(name, command, names, unit, *options):
        path = root / f"{name}.tif"
        run([terrain, "morphometry", command, source, path, *options], check=True)
        with gdal.Open(str(path)) as out:
            assert out.GetGeoTransform() == transform and out.RasterCount == len(names)
            assert out.GetSpatialRef().GetAuthorityCode(None) == "2056"
            for i, label in enumerate(names, 1):
                band = out.GetRasterBand(i)
                assert band.DataType == gdal.GDT_Float64 and np.isnan(band.GetNoDataValue())
                assert band.GetDescription() == label and band.GetUnitType() == unit
            return out.ReadAsArray()

    def shifted(pad, x, y):
        return z[pad+y:rows-pad+y, pad+x:cols-pad+x]

    # GRASS class codes observed at the 45 possible (lower, higher) counts.
    codes = np.zeros((9, 9), int)
    for i, row in enumerate([[1, 1, 1, 8, 8, 9, 9, 9, 10], [1, 1, 8, 8, 8, 9, 9, 9],
                             [1, 4, 6, 6, 7, 7, 9], [4, 4, 6, 6, 6, 7], [4, 4, 5, 6, 6],
                             [3, 3, 5, 5], [3, 3, 3], [3, 3], [2]]):
        codes[i, :len(row)] = row
    for radius, inner, flat in [(2, 0, 1), (5, 0, 1), (10, 0, 1), (5, 0, 3), (5, 1, 1)]:
        pad = 2*radius-1
        centre = shifted(pad, 0, 0)
        lower = np.zeros(centre.shape, int)
        higher = np.zeros_like(lower)
        for x, y in [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]:
            angles = [np.zeros_like(centre)]
            for k in range(1, pad+1):
                d = hypot(k*x, k*y)/2
                if inner < d < radius:
                    angles.append(np.arctan2(shifted(pad, k*x, k*y)-centre, d))
            up, down = np.max(angles, axis=0), -np.min(angles, axis=0)
            higher += up > np.maximum(down, radians(flat))
            lower += down > np.maximum(up, radians(flat))
        expected = np.full_like(z, np.nan)
        expected[pad:-pad, pad:-pad] = codes[lower, higher]
        actual = calculate(f"geo-{radius}-{inner}-{flat}", "geomorphons", ["geomorphon"], "1",
                           "--radius", str(radius), "--inner-radius", str(inner), "--flat-angle", str(flat))
        np.testing.assert_array_equal(actual, expected)
        print("geomorphons", radius, inner, flat, "matches", centre.size)

    stack = calculate("scales", "tpi", ["tpi_1m", "tpi_5m", "tpi_10m"], "m", "--scales", "1,5,10")
    for band, radius in zip(stack, (1, 5, 10)):
        single = calculate(f"tpi-{radius}", "tpi", ["tpi"], "m", "--radius", str(radius))
        np.testing.assert_array_equal(band, single)
        pad = 2*radius
        centre = shifted(pad, 0, 0)
        neighbours = np.zeros_like(centre)
        count = 0
        for x in range(-pad, pad+1):
            for y in range(-pad, pad+1):
                if 0 < hypot(x, y) <= pad:
                    neighbours += shifted(pad, x, y)
                    count += 1
        expected = np.full_like(z, np.nan)
        expected[pad:-pad, pad:-pad] = centre-neighbours/count
        np.testing.assert_array_equal(np.isnan(band), np.isnan(expected))
        error = np.abs(band-expected)
        y, x = np.unravel_index(np.nanargmax(error), error.shape)
        above = (error > 1e-12*np.maximum(1, np.abs(expected))).sum()
        print("TPI", radius, "m", centre.size, "max error (m)", error[y, x], "at", (x, y), "above", above)
        assert above == 0


with TemporaryDirectory() as directory:
    derivatives(Path(directory))
    differences(Path(directory))
    relief(Path(directory), args.relief)
    visibility(Path(directory))
    hydrology(Path(directory))
    landforms(Path(directory))

if args.solar:
    import solar
    solar.main()
