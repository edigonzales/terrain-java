"""Check the installed CLI with GDAL and NumPy. Add --relief for RVT-Py 2.2.1."""
from argparse import ArgumentParser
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
parser.add_argument("--relief", action="store_true", help="also check relief against RVT-Py 2.2.1")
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
                assert b.GetUnitType() == ("m" if command == "slrm" else "1")
                assert b.DataType == gdal.GDT_Float64 and np.isnan(b.GetNoDataValue())
                assert b.GetColorInterpretation() in (gdal.GCI_GrayIndex, gdal.GCI_Undefined)
                if bands > 1:
                    assert b.GetDescription() == f"hillshade_az_{90*i}"
            data = out.ReadAsArray()
            assert data.shape[-2:] == heights.shape
            valid = np.zeros_like(data, dtype=bool)
            valid[..., border:-border, border:-border] = True
            np.testing.assert_array_equal(np.isnan(data), ~valid)
            assert np.isfinite(data[valid]).all()
            if command != "slrm":
                assert data[valid].min() >= 0 and data[valid].max() <= 1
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


with TemporaryDirectory() as directory:
    derivatives(Path(directory))
    differences(Path(directory))
    relief(Path(directory), args.relief)
