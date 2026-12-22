# Terrain Java

Terrain Java berechnet Hangneigung, Exposition, Oberflächennormalen,
Profil- und Plankrümmung, TRI, TPI, Rauheit und Geomorphons aus digitalen Höhenmodellen.
Zum Relief gehören Schummerungen, das lokale Reliefmodell (SLRM),
Sky-View Factor, Openness, VAT, Simple Red Relief, Ambient Occlusion,
Himmelsbeleuchtung, lokale Dominanz, MSRM, MSTP, e4MSTP,
PCA-Multi-Hillshade und Enhanced Prismatic Openness.
Für ein Höhenmodell liefert Terrain Profile, Geländeoberfläche, Volumen über einer Ebene und Höhenlinien.
Für einen oder mehrere Standorte berechnet Terrain Horizont, Sichtlinien und Sichtbarkeitskarten.
Die Solarverfahren berechnen Sonnenstand, Schatten, Sonnenscheindauer, Strahlungsleistung und Energie.
Die Hydrologie ermittelt Senkentiefen, füllt oder durchbricht Senken und berechnet D8-Richtung und Abflussakkumulation.
Sie berechnet auch die Höhe über dem ersten erreichten Gewässer (HAND) und verteilt Beiträge auf mehrere Nachbarn (MFD).
Sie grenzt Einzugsgebiete ab und liefert ein potenzielles Gewässernetz sowie den topografischen Nässeindex (TWI).
Für zwei Aufnahmen berechnet Terrain die Höhenänderung sowie Abtrag und Auftrag.
Die Java-API liefert die Werte eines Fensters im Speicher oder schreibt
GeoTIFF, BigTIFF und COG in Kacheln. Die CLI `terrain` verwendet dieselben Verfahren.

## Handbuch

Das englische [Handbuch](https://edigonzales.github.io/terrain-java/terrain/main/) enthält die
[Kommandoreferenz](https://edigonzales.github.io/terrain-java/terrain/main/#command-reference)
mit CLI-Parametern und Java-Aufrufen für Morphometrie, Relief, Geländeveränderungen, Vermessung, Sichtbarkeit, Hydrologie und Solarenergie sowie
[bebilderte Rezepte](docs/recipes/index.adoc). Die Beispiele zeigen einen
[synthetischen Hügel](docs/recipes/morphometry/slope.adoc) sowie Ausschnitte aus
[swissALTI3D](docs/recipes/morphometry/local-terrain.adoc) und
[swissSURFACE3D Raster](docs/recipes/relief/ambient-occlusion.adoc) in Solothurn (©swisstopo).

Der [Pages-Workflow](.github/workflows/pages.yml) baut das Handbuch bei Änderungen
an Dokumentation, Beispielen oder Workflow und veröffentlicht es auf `main`.

Alle Abbildungen aus dem Projektverzeichnis neu erzeugen (JDK 25) mit

```sh
./gradlew docImages
```

Der [Generator](examples/DocImages.java) führt die Beispiele aus und
schreibt die PNGs nach `docs/images/`. Die [Eingabedaten](examples/fixtures/README.md)
liegen lokal vor. Für bytegleiche Dateien dieselbe JDK-Version und
Schriftumgebung verwenden. Java2D verwendet die Systemschrift `SansSerif`.

Für die lokale Vorschau auf `main` setze `BIBLIOS_JAR` auf das ausführbare
`thoth-biblios-…-all.jar`. Der Build liest auch uncommittete Änderungen.

```sh
mkdir -p build
sed "s|https://github.com/edigonzales/terrain-java.git|file://$PWD|" docs/biblios.yml > build/biblios.local.yml
java -jar "$BIBLIOS_JAR" build --config build/biblios.local.yml --use-local-working-tree --output build/docs-site
```

Öffne `build/docs-site/terrain/main/index.html`.

## Bauen

Zum Bauen brauchst du JDK 25. Die Bibliothek und die CLI laufen ab Java 21.

```sh
./gradlew clean check installDist
build/install/terrain/bin/terrain --help
```

Der Build bezieht `raster-java` und darüber `crs-java` als
`0.1.0-SNAPSHOT` aus dem SOGEO-Snapshot-Repository. Mit
`-PsogeoSnapshotsUrl=/pfad/zum/maven-repository` kannst du ein lokales
Repository mit beiden Artefakten verwenden. Die Tests erzeugen ihre
Eingaben lokal. Der [GDAL-Vergleich](docs/implementation-log.md) läuft separat.
Der [Solarvergleich](src/test/reference/solar.py) prüft nach `installDist`
Sonnenstände, Horizonte und Energiebilanzen mit `python3 src/test/reference/solar.py`.
Dafür werden GDAL mit Python-Bindings, SciPy und pvlib benötigt.

Wie bei Raster Java nutzt Gradle für Plugins und Abhängigkeiten zuerst den
[SOGEO-Mirror](https://jars.sogeo.services/maven-all/), wenn
`sogeoMirrorUsername` und `sogeoMirrorPassword` in `~/.gradle/gradle.properties`
gesetzt sind. Ohne beide Werte verwendet Gradle das Plugin Portal und Maven
Central. Für `raster-java` und `crs-java` gilt immer das oben genannte
Snapshot-Repository.

## CI und Snapshots

[GitHub Actions](.github/workflows/ci.yml) baut und testet mit JDK 25
und vergleicht die CLI unter Java 21 mit GDAL. Pull Requests laufen ohne
SOGEO-Zugangsdaten. Reine Markdown-Änderungen lösen keinen Lauf aus.

Nach erfolgreichem Push-Build oder manuellem Lauf auf `main` publiziert
die CI Versionen mit der Endung `-SNAPSHOT` als
[`ch.so.agi:terrain-java`](https://jars.sogeo.services/snapshots/ch/so/agi/terrain-java/).
Sie lädt Bibliothek, Quellen, Javadoc, CLI-ZIP (`bindist`), POM und
Gradle-Modulmetadaten wieder herunter und vergleicht sie mit dem Build.

## Kommandozeile

Mit `terrain --help` erhältst du die Gesamtübersicht. `terrain relief --help`
zeigt die Verfahren einer Gruppe. `terrain relief svf --help` beschränkt
sich auf die Eingaben und Optionen für den Sky-View Factor.

```sh
build/install/terrain/bin/terrain morphometry slope dem.tif slope.tif
build/install/terrain/bin/terrain morphometry slope dem.tif subset.tif --bounds 2600002,1199994,2600006,1199998
build/install/terrain/bin/terrain morphometry slope dem.tif pixels.tif --window 2,2,4,4
build/install/terrain/bin/terrain morphometry geomorphons dem.tif forms.tif --radius 5
build/install/terrain/bin/terrain morphometry tpi dem.tif position.tif --scales 1,5,10
```

Ersetze `slope` durch `aspect`, `normals`, `profile-curvature`,
`plan-curvature`, `tri`, `tpi`, `roughness` oder `geomorphons` (mit `--radius`). Die Auswahl des
Höhenbands beginnt wie bei Raster Java mit `--band 0` (Standard).
`--band 1` wählt das zweite Band. Wie bei `raster clip` wählst du höchstens einen Ausschnitt.

- `--bounds West,Süd,Ost,Nord` verwendet Quellkoordinaten und wählt
  jede Zelle mit positiver Überdeckung.
- `--window Spalte,Zeile,Breite,Höhe` zählt ab 0. Das Pixelfenster
  muss vollständig im Raster liegen.

Auch Nachbarn ausserhalb des Ausschnitts fliessen in die Berechnung ein. Ein leerer Schnitt,
eine ungültige Eingabe oder ein bestehendes Ziel führen zu einer Meldung
auf stderr und Exit-Code 1. Hilfe und Erfolg liefern 0.

### Grosse Raster und Ausgabe

Alle Rasterverfahren lesen auch HTTP(S)-Quellen mit Byte-Range-Unterstützung.
Die [Ausgabeoptionen](docs/output.adoc) gelten für Rasterausgaben in Java und CLI.

```sh
terrain morphometry slope dem.tif slope-cog.tif --cog --tile 512,512 --overview average --nodata -9999
terrain relief ambient-occlusion dsm.tif light.tif --radius 10 --threads 4 --cog --cog-temp .
terrain morphometry slope dem.tif parts --tile-files 2000,2000
```

`--tile` bestimmt die internen TIFF-Blöcke. `--tile-files` schreibt
separate georeferenzierte Dateien und lässt vollständig ungültige Kerne aus.
Nur dabei kannst du mit `--start-tile` ab einer bestimmten ID fortsetzen.
Bei lokalen Verfahren mit COG-Übersichten vermeidet `--cog-temp` die zweite
Berechnung durch eine temporäre BigTIFF-Datei im angegebenen Verzeichnis.
Das Verzeichnis muss auch dann existieren und beschreibbar sein, wenn
das Ergebnis in einen Block passt. In diesem Fall entfällt die Zwischendatei.

## Java-API

Dieses Beispiel liest ein 4×4-Fenster ab Spalte 2 und Zeile 2. Beide Indizes
beginnen oben links bei 0. Speichere es als `Example.java` neben `dem.tif`.

```java
import ch.so.agi.raster.RasterGrid;
import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.morphometry.Morphometry;
import java.nio.file.Path;

public class Example {
    public static void main(String[] args) throws Exception {
        try (var dem = RasterReader.open(Path.of("dem.tif"))) {
            var window = new RasterGrid.Window(2, 2, 4, 4);
            double[] degrees = Morphometry.slope(dem, window).doubles();
            System.out.println(degrees[0]);
            Morphometry.writeSlope(dem, window, Path.of("api.tif"));
        }
    }
}
```

```sh
java -cp 'build/install/terrain/lib/*' Example.java
```

`slope` liefert ein eigenes Array in Zeilenreihenfolge. Das Fenster samt
dem benötigten Rand muss in den Speicher passen. Für grosse Ausschnitte
kannst du direkt `writeSlope` verwenden. Die Methode berechnet kachelweise
und veröffentlicht das Ergebnis erst nach erfolgreichem Schreiben.
Der Aufrufer hält die Quelle bis zur Rückkehr offen und unverändert.

## Voraussetzungen und Ergebnis

- Ein nordorientiertes GeoTIFF (lokal oder über HTTP(S)) mit numerischem Höhenband. Je nach Hydrologieverfahren dienen D8-Richtungen, Gewässermasken, Flächen oder Neigungen als Eingabe.
  Das projizierte CRS muss im Katalog von `crs-java` als metrisch bekannt
  sein, etwa EPSG:2056. Ein deklarierter Höhenbezug muss auflösbar sein
  und Meter verwenden. Terrain setzt diese Einheiten voraus.
- Höhen nach Anwendung von Band-Scale und -Offset müssen in Metern vorliegen.
  Fehlt die Bandeinheit, nehmen API und CLI Meter an. Die CLI meldet dies
  auf stderr. NoData und interne Masken gelten vor der Skalierung.
- Fehlende benötigte Nachbarn ergeben bei numerischen Ergebnissen NaN. Bei Neigung, Exposition,
  Normalen und allen drei Schummerungen setzt `--compute-edges` das
  Gelände am äusseren Quellrand linear fort. Datenlücken bleiben erhalten.
- Numerische Rasterausgaben enthalten Float64-Werte mit standardmässig NaN als NoData.
  Simple Red Relief, `mstp --color`, e4MSTP, PCA-Farbe und Enhanced Prismatic
  Openness liefern UInt8-RGBA mit transparenten Lücken. Das horizontale
  CRS und die Pixelkonvention bleiben erhalten. Nur aufgefüllte und durchbrochene Höhenmodelle behalten den Höhenbezug.

## Geländeveränderung, Abtrag und Auftrag

```sh
terrain change difference alt.tif neu.tif delta.tif
terrain change cut-fill alt.tif neu.tif --threshold 0.5
```

[`difference`](docs/change/difference.adoc) schreibt `neu − alt` in Metern.
[`cut-fill`](docs/change/cut-fill.adoc) meldet Abtrag, Auftrag und
Nettoänderung in m³ sowie gültige und fehlende Fläche in m² auf stdout.
Nur Beträge über der Schwelle (Standard 0 m) zählen zum Volumen.
In Java liefert `Change.between(oldDem, newDem)` das geprüfte Paar für
`difference(window)`, `writeDifference(window, path)` und `cutFill(window, 0.5)`.

Beide Raster müssen dasselbe Gitter und denselben Höhenbezug haben.
`--old-band` und `--new-band` wählen die Höhenbänder einzeln ab 0 (Standard 0).
Fehlt der Höhenbezug, bestätige ihn nach Prüfung der Quelldaten mit
`--vertical-epsg`, etwa `5728` für LN02. Widersprüche führen zum Abbruch.
Bei Einzelbändern mit abweichender Z-Abbildung ohne Bandskalierung
verlangt Terrain eindeutige Bandangaben oder metrische Höhen auf einem
2D-Gitter. Die [Beispiele](docs/recipes/change/earthworks.adoc) zeigen vier Zellen
und simulierte Erdarbeiten in Solothurn.

## Vermessung

```sh
dem=examples/fixtures/solothurn.tif
terrain measurement profile "$dem" --line 2607552.5,1228789.5,2607692.5,1228789.5 --spacing 5
terrain measurement surface-area "$dem"
terrain measurement volume "$dem" --reference-height 446 --vertical-epsg 5728
terrain measurement contours "$dem" --interval 2
```

[`Measurement`](src/main/java/ch/so/agi/terrain/measurement/Measurement.java)
liefert `profile` und `contours` als unveränderliche Listen, `surfaceArea` und
`volume` als Berichte. Die CLI schreibt CSV bzw. `name=value` auf stdout.
Profile enthalten alle Knicke und behalten Lücken als NaN. Standard ist
bilineare Interpolation, `--interpolation nearest` liest die enthaltende Zelle.

Die übrigen Verfahren messen zwischen den äussersten Zellzentren des
Ausschnitts. Jedes Rechteck braucht vier gültige Höhen. Für das Volumen
gilt der Höhenbezug des DEM, hier LN02 laut Originalkachel. Die
[Beispiele](docs/recipes/measurement/survey.adoc) zeigen auch eine
angeschnittene Rampe und einen Sattel.

## Senken und Abfluss

```sh
dem=examples/fixtures/solothurn.tif
terrain hydrology depression-depth "$dem" depth.tif
terrain hydrology fill-depressions "$dem" filled.tif
terrain hydrology breach-depressions "$dem" breached.tif --max-depth 0.25 --max-length 2
terrain hydrology flow-direction filled.tif direction.tif
terrain hydrology flow-accumulation direction.tif cells.tif
terrain hydrology flow-accumulation direction.tif area.tif --unit m2
terrain hydrology streams area.tif streams.tif --min-area 100
terrain hydrology hand filled.tif direction.tif streams.tif hand.tif
terrain hydrology mfd-accumulation filled.tif equivalents.tif
terrain hydrology mfd-accumulation filled.tif spread.tif --flats route --unit m2
terrain hydrology watershed direction.tif basins.tif --outlets 2607655.25,1228729.25,2607581.25,1228729.25
terrain hydrology flow-accumulation direction.tif specific.tif --unit m
terrain morphometry slope "$dem" grade.tif
terrain hydrology twi specific.tif grade.tif wetness.tif
```

Die [Java-API](src/main/java/ch/so/agi/terrain/hydrology/Hydrology.java)
verknüpft fertige Ergebnisse direkt. D8 verwendet genau das übergebene
Höhenmodell. Auffüllen und Durchbrechen sind unabhängige Eingriffe.
Alle gültigen Randzellen können entwässern. `--nodata-edge outlet`
öffnet zusätzlich Zellen neben Datenlücken. Standard ist `barrier`.
Auf Ebenen führt `--flats route` über die wenigsten Schritte zum Gefälle
oder offenen Rand. `stop` beendet den Weg ohne tieferen Nachbarn.

Für die D8-Akkumulation das gesamte unskalierte Richtungsband verwenden.
Die Codes beginnen im Nordosten bei 1 und verdoppeln sich im Uhrzeigersinn
bis 128 im Norden. 0 ist ein gültiges Ende. Jede Zelle zählt sich selbst mit.
Am Beispielauslass sind es 35 280 Zellen oder 8820 m² innerhalb der Quelle.

`watershed` vergibt ab 0 die ID des ersten erreichten Auslasses, sonst −1.
Für einen Punkt genügt `--xy x,y`. Mit `--snap-distance 5 --min-area 100`
zählt das nächste Zellzentrum innerhalb von 5 m mit mindestens 100 m²
Einzugsfläche. Dieselbe inklusive Schwelle gilt für `streams`.

Für `twi` teilt `flow-accumulation --unit m` die horizontale Fläche durch
die mittlere Zellweite oder eine explizite `--flow-width` in Metern.
Die Neigung stammt hier aus dem ursprünglichen DTM. Auf ebenen Zellen
ist der Index undefiniert.

`hand` folgt den D8-Pfeilen bis zur ersten Gewässerzelle. Beide Höhen
stammen aus demselben DEM. Ein Weg ohne Treffer ergibt NoData.
Negative Differenzen bleiben erhalten. Gitter und gültige Zellen
müssen übereinstimmen. Die drei Bandindizes `--dem-band`,
`--direction-band` und `--stream-band` beginnen bei 0.

`mfd-accumulation` verteilt den Beitrag auf alle tieferen Nachbarn
proportional zum Gefälle hoch `--exponent` (Standard 1,1).
Ohne Gefälle endet der Weg standardmässig (`--flats stop`).
`--flats route` nutzt dort die D8-Ebenenführung. Die Einheiten und
`--flow-width` entsprechen D8. Zelläquivalente dürfen Bruchteile sein.

Nur `streams` und `twi` lesen ihre Eingaben fensterweise. Die übrigen
Hydrologieverfahren benötigen das ganze Quellraster im Speicher.
Für D8, Akkumulation, Gebiete und Gewässermasken gilt `--overview nearest`.
Die Rezepte zeigen [Senken und Abfluss](docs/recipes/hydrology/runoff.adoc),
[Einzugsgebiete und Vernässung](docs/recipes/hydrology/catchments.adoc)
sowie [HAND und Mehrfachabfluss](docs/recipes/hydrology/drainage.adoc).

## Sichtbarkeit

```sh
dem=examples/fixtures/solothurn.tif
a=2607610.25,1228789.75
b=2607630.25,1228789.75
terrain visibility horizon "$dem" --xy "$a" --radius 20 --azimuths 0,90,180,270
terrain visibility line-of-sight "$dem" --xy "$a" --target "$b" --radius 20
terrain visibility viewshed "$dem" visible.tif --xy "$a" --radius 20 --window 100,80,81,81
terrain visibility cumulative-viewshed "$dem" count.tif --observers "$a,$b" --radius 20 --window 100,80,81,81
```

[`Visibility.on(dem, 20)`](src/main/java/ch/so/agi/terrain/visibility/Visibility.java)
prüft bis einschliesslich 20 m auf der bilinearen Oberfläche zwischen Zellzentren.
Die Augenhöhe beträgt 1,7 m, die Zielhöhe 0 m über der Oberfläche.
`--observer-height` und `--target-height` ändern diese Höhen in Metern.
Die Rechnung ist eben. `--earth-radius` aktiviert die Krümmungskorrektur,
`--refraction-coefficient` kompensiert einen Anteil davon.
Die [Beispiele](docs/recipes/visibility/lookout.adoc) vergleichen unter anderem
Gelände- und Oberflächenmodell am selben Standort.

Horizont und Sichtlinie liefern CSV bzw. einen Bericht auf stdout.
Die Karten zählen sichtbare Beobachter. 0 bedeutet verdeckt, −1 ausser
Reichweite und NoData unbekannt. Das Fenster beschränkt nur die Ziele.
Für Klassen und Anzahlen gilt `--overview nearest`.

## Schatten und Solarenergie

Die [Java-API](src/main/java/ch/so/agi/terrain/solar/Solar.java)
und `terrain solar` verwenden dieselben Parameter. Der Sonnenstand braucht
nur Ort und Zeit. Die übrigen Verfahren verwenden ein Höhenraster und
einen horizontalen Suchradius in Metern.

```sh
dem=examples/fixtures/solothurn-dsm.tif
terrain solar position --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --time 2026-06-21T12:00:00Z
terrain solar shadow-mask "$dem" shadow.tif --radius 20 --sun-azimuth 180 --sun-elevation 30
terrain solar sunshine-duration "$dem" hours.tif --radius 20 \
  --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --start 2026-06-21T00:00:00Z --end 2026-06-22T00:00:00Z --step-seconds 300
terrain solar irradiance "$dem" power.tif --radius 20 --sun-azimuth 180 --sun-elevation 30 \
  --dni 800 --dhi 100
terrain solar irradiation "$dem" energy.tif --radius 20 \
  --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --start 2026-06-21T00:00:00Z --end 2026-06-22T00:00:00Z --step-seconds 300 \
  --dni 800 --dhi 100
```

Azimute zählen im Uhrzeigersinn ab Gitternord. `position` liefert zusätzlich
den geografischen Azimut. Der gemeinsame WGS-84-Ort und die Gitterkonvergenz
gelten für das ganze Raster. Bei Schatten oder Tangente ist die Maske 1,
bei Sonne 0. Ein unvollständiger benötigter Strahl ergibt NoData.
Die Dauer in Stunden zählt Sicht zum Sonnenmittelpunkt je Schrittmitte.

Leistung (W/m²) und Energie (Wh/m²) enthalten je drei Bänder für direkte,
diffuse und gesamte Einstrahlung auf die geneigte Fläche. Die
[acht Beispiele](docs/recipes/solar/sunlight.adoc) vergleichen unter anderem
Boden und Oberfläche in Solothurn. Die Rechnung hält direkte Normalstrahlung
(`--dni`) und diffuse Horizontalstrahlung (`--dhi`) tagsüber konstant.
Wetter, Bodenreflexion und Anlagenertrag bleiben unberücksichtigt.

## Verfahren und Optionen

| Verfahren | Einstellung |
|---|---|
| [Neigung](docs/morphometry/slope.adoc), Exposition, Normalen | `--method zevenbergen-thorne` (Standard) verwendet vier direkte Nachbarn, `--method horn` alle acht. |
| Neigung, Normalen | `--z-factor` überhöht das Gelände mit einem positiven Faktor (Standard 1). |
| Neigung | `--unit degree` (Standard) oder `--unit percent`. Ein Anstieg von 1 m pro Meter ergibt 45° oder 100 %. |
| [Exposition](docs/morphometry/aspect.adoc), [Normalen](docs/morphometry/normals.adoc) | Fallrichtung ab Gitternord im Uhrzeigersinn bzw. Einheitsvektor in der Bandfolge Ost, Nord, Aufwärts. |
| Profil- und Plankrümmung | In 1/m, positiv an konvexen Hängen. Auf ebenen Flächen sind beide Krümmungen und die Exposition undefiniert. |
| TRI | `--method riley` (Standard) bildet die Wurzel der Summe der quadrierten Höhendifferenzen, `--method wilson` die mittlere absolute Differenz. |
| [TPI](docs/morphometry/tpi.adoc) | Zentralhöhe minus Nachbarmittel in m. Standard sind acht Nachbarn. Mit `--radius` oder `--scales 1,5,10` gilt `--shape circle` (Standard) oder `square`. Je Radius ein Band mit eigener Gültigkeit, Rand eingeschlossen. |
| [Geomorphons](docs/morphometry/geomorphons.adoc) | Zehn [Geländeformen](docs/recipes/morphometry/forms.adoc) aus acht Profilen. `--radius` in m ist Pflicht. Nur Zellen strikt zwischen `--inner-radius` (Standard 0 m) und Radius zählen. `--flat-angle` (Standard 1°) steuert die Winkeltoleranz. Nur nächste Nachbarn für Übersichten. |
| Rauheit | Grösste absolute Höhendifferenz zum Zentrum in Metern. |

## Relief

```sh
terrain relief hillshade dem.tif shade.tif
terrain relief multi-hillshade dem.tif four.tif --directions 4 --sun-elevation 30
terrain relief mean-hillshade dem.tif mean.tif --azimuths 270,90 --weights 3,1
terrain relief slrm dem.tif local.tif --radius 10
```

`terrain` steht hier für `build/install/terrain/bin/terrain`.
Die Standardbeleuchtung kommt aus Nordwesten (315°) bei 35° Sonnenhöhe.
`--sun-azimuth` und `--sun-elevation` ändern die Winkel. Die drei
Schummerungen unterstützen `--method`, `--z-factor` und `--compute-edges`.
Sie liefern Intensitäten von 0 bis 1. `multi-hillshade` schreibt ein Band
pro Richtung, `mean-hillshade` deren Mittel. Beide verwenden standardmässig
16 gleichmässig verteilte Richtungen ab Nord.

SLRM zieht das lokale Mittel einschliesslich der Mitte von der Höhe ab.
`--radius` in Metern ist erforderlich, `--shape` ist standardmässig
`square`. Die [Reliefrezepte](docs/recipes/relief/relief.adoc) zeigen
alle vier Verfahren mit Java und CLI.

### Horizont und archäologische Reliefdarstellungen

```sh
terrain relief svf dem.tif sky.tif --radius 5
terrain relief asvf dem.tif east.tif --radius 12 --azimuth 90 --anisotropy-level 2
terrain relief positive-openness dem.tif positive.tif --radius 10
terrain relief negative-openness dem.tif negative.tif --radius 10
terrain relief vat dem.tif vat.tif --preset combined --general-opacity 50
terrain relief simple-red-relief dem.tif red.tif --radius 20
```

Die vier Horizontverfahren benötigen einen Radius in Metern. Sie verwenden
standardmässig 16 Richtungen, Rauschstufe 0 und Überhöhung 1. SVF und ASVF
liefern Werte von 0 bis 1, Openness Winkel in Grad. Alle benötigten Zellen
müssen gültig sein. `--compute-edges` ist hier und bei den beiden Rezepten
ausgeschlossen.

VAT mischt standardmässig `general` und `flat` zu gleichen Teilen.
Simple Red Relief kombiniert Neigung und SLRM mit 20 m Radius.
Die [Referenz](https://edigonzales.github.io/terrain-java/terrain/main/#relief) beschreibt alle Parameter
und festen Werte. Die [Beispiele](docs/recipes/relief/archaeology.adoc)
zeigen die Ergebnisse am synthetischen Wall und in Solothurn.

### Ambient Occlusion

```sh
terrain relief ambient-occlusion dsm.tif direct.tif --radius 10
terrain relief ambient-occlusion dsm.tif horizon.tif --radius 10 --method horizon
terrain relief ambient-occlusion dsm.tif diffuse.tif --radius 10 --bounces 1 --reflectance 0.6
```

`Relief.ambientOcclusion(dsm, window, 10)` schätzt den Anteil des
Himmelslichts auf der horizontalen Zelloberseite. 1 bedeutet volle
Beleuchtung, 0 Dunkelheit. Der horizontale Radius in Metern ist Pflicht.
Fehlende Höhen im Suchkreis ergeben NaN. Es gibt keine Randfortsetzung.

Raytracing verwendet standardmässig 128 Strahlen ohne Reflexionen.
Die Horizontnäherung integriert das direkte Licht in 32 Richtungen.
Die [Referenz](docs/relief/ambient-occlusion.adoc) beschreibt die
Parameter und Formeln. Die [drei Beispiele](docs/recipes/relief/ambient-occlusion.adoc)
vergleichen die Verfahren und zeigen den Einfluss reflektierten Lichts.

## Himmelsbeleuchtung und Mehrskalenrelief

```sh
terrain relief sky-illumination dsm.tif light.tif --radius 10
terrain relief local-dominance dem.tif dominance.tif
terrain relief msrm dem.tif relief.tif
terrain relief mstp dem.tif position.tif
terrain relief mstp dem.tif color.tif --color
```

[Sky Illumination](docs/relief/sky-illumination.adoc) bezieht die Neigung
der Fläche ein. `--compute-shadow` mischt die direkte Sicht zur Sonne bei.
[Lokale Dominanz](docs/relief/local-dominance.adoc) ergibt auf ebener
Fläche 1. [MSRM](docs/relief/msrm.adoc) misst Relief in Metern.
[MSTP](docs/relief/mstp.adoc) liefert drei vorzeichenbehaftete,
standardisierte Abweichungen. `--color` zeigt deren Beträge in umgekehrter
Bandfolge als RGB mit Alpha. Die [acht Beispiele](docs/recipes/relief/scales.adoc)
zeigen auch den Einfluss von Auflösung und Beobachterhöhe.

### Erweiterte archäologische Reliefdarstellungen

```sh
terrain relief e4mstp dem.tif enhanced.tif
terrain relief pca-multi-hillshade dem.tif scores.tif
terrain relief pca-multi-hillshade dem.tif pc-rgb.tif --color
terrain relief enhanced-prismatic-openness dem.tif prism.tif
```

[e4MSTP](docs/relief/e4mstp.adoc) kombiniert die drei MSTP-Skalen mit
Neigung, Dominanz und zwei Horizontweiten.
[PCA-Multi-Hillshade](docs/relief/pca-multi-hillshade.adoc) verdichtet
16 Beleuchtungsrichtungen auf standardmässig drei Hauptkomponenten.
Jeder Aufruf liest zuerst das ganze gewählte Höhenband, auch bei
`--window`, `--bounds` und `--start-tile`. So bleibt die Farbskala über
Kachelgrenzen hinweg gleich.
[Enhanced Prismatic Openness](docs/relief/enhanced-prismatic-openness.adoc)
überlagert drei farbige Schummerungen mit negativer und positiver Openness.
Die [drei Beispiele](docs/recipes/relief/advanced.adoc) zeigen die Wirkung
am gleichen Geländeausschnitt.

Der [Etappenplan](docs/roadmap.md) beschreibt den weiteren Ausbau.
