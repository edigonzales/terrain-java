# Elevation samples

`Slope.java` generates the synthetic hill. `solothurn.tif` is a lossless
290 × 242 pixel crop of [swissALTI3D 2025, tile 2607-1228](https://data.geo.admin.ch/ch.swisstopo.swissalti3d/swissalti3d_2025_2607-1228/swissalti3d_2025_2607-1228_0.5_2056_5728.tif)
at 0.5 m resolution. Source ©swisstopo. The [swisstopo terms of use](https://www.swisstopo.admin.ch/de/nutzungsbedingungen-kostenlose-geodaten-und-geodienste)
apply to this data. Keep the attribution with the data and figures.

The source file has SHA-256
`4025f005b7909fe7195024d2fc8a56bae9ed4f40b501d1a5569edb6b42d2603b`.
The crop was made once with Raster Java. Regenerating figures uses the
checked-in crop directly.

```sh
raster clip swissalti3d_2025_2607-1228_0.5_2056_5728.tif solothurn.tif --window 1100,300,290,242 --compression deflate
```

## Surface model

`solothurn-dsm.tif` is the matching lossless Float32 crop of
[swissSURFACE3D Raster 2023, tile 2607-1228](https://data.geo.admin.ch/ch.swisstopo.swisssurface3d-raster/swisssurface3d-raster_2023_2607-1228/swisssurface3d-raster_2023_2607-1228_0.5_2056_5728.tif)
at 0.5 m resolution in EPSG:2056. Source ©swisstopo, with the same terms
and attribution requirements linked above. SHA-256 of the source is
`0ceb792cc7be5a503beee808488d6cac040e68f8f87720608c4f4759b209a279`.
The checked-in crop has SHA-256
`45f344fc8c58c6e8b6d06a98fffa6906da6b0a4e2800ce161cc3c312864d4807`.

```sh
raster clip swisssurface3d-raster_2023_2607-1228_0.5_2056_5728.tif solothurn-dsm.tif --window 1100,300,290,242 --compression deflate
```

`Occlusion.java` generates the synthetic street locally.
