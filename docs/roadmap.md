# Terrain Java – Produktumfang und Etappen

**Stand vom 20. Dezember 2026** — T0, T1 und T2.1 sind auf der JVM unter macOS ARM64
[abgenommen](implementation-log.md). Die [Java-API und CLI](../README.md)
umfassen acht morphometrische und vier Reliefverfahren.
Nächste Etappe ist [T2.2](#t22--archäologische-reliefdarstellungen).
Es gelten die [Projektregeln](../AGENTS.md)
und vier Skills.

## Ziel und Grenzen

Terrain Java wertet digitale Gelände- und Oberflächenmodelle aus. Ein
Java-Programm soll eine Hangneigung berechnen können, ohne eine Datei zu
schreiben. Die CLI `terrain` verwendet dieselben Verfahren und Standardwerte.
Fachbegriffe bestimmen die Gliederung unter `ch.so.agi.terrain` und in der CLI.
RVT ist eine fachliche Referenz. Eine Befehlsfamilie `rvt` entfällt.

| Projekt | Verantwortung |
|---|---|
| `terrain-java` | Geländegrössen, Reliefverfahren und fachlich definierte Kombinationen wie VAT, Veränderung, Vermessung, Sichtbarkeit, topografischer Abfluss und Besonnung. |
| `raster-java` | Rastermodell, Fenster, GeoTIFF und COG, HTTP, Ausrichtung, allgemeine Rasterarithmetik. Generische Farbgebung und Ebenenmischung sind dort ein möglicher Ausbau. |
| `crs-java` | Koordinatensysteme, Einheiten und Höhenbezug über die gemeinsamen CRS-Typen. |
| `pointcloud-java` | LAS, LAZ und die Ableitung von Höhenmodellen aus Punkten. Terrain erhält das fertige Raster. |

Keine eigene Formatbibliothek, Reprojektion, GUI, 3D-Engine, allgemeine
Fernerkundung, hydraulische Simulation oder Skriptsprache. Keine vollständige
Nachbildung eines GIS. Änderungen an den Nachbarprojekten sind separate Aufträge.

## Reihenfolge

T0 liefert die erste nutzbare Version. Bis T2.5 haben die bestehenden
Geländeverfahren und die archäologischen Produkte Vorrang. Danach lassen
sich die Fachgebiete einzeln beauftragen. Die Tabelle nennt jeweils den
fachlichen Ausgangspunkt. Eine spätere Etappe erzeugt heute keinen Bedarf
für zusätzliche Klassen oder Module.

| Etappe | Ergebnis | Baut auf |
|---|---|---|
| B0 | Projektregeln, Skills, Bestandsanalyse und Etappenplan | – |
| [T0](#t0--vom-höhenmodell-zur-hangneigung) | Java-Bibliothek, CLI und Hangneigung vom DEM bis zum GeoTIFF | B0 |
| [T1](#t1--grundlegende-geländeanalyse) | Wählbare Gradienten, Exposition, Normalen, Krümmung, TRI, TPI mit Radius und Rauheit | T0 |
| [T2.1](#t21--schummerung-und-lokales-relief) | Einzelschummerung, Richtungsstapel, gewichtetes Mittel und lokales Relief | T1 |
| [T2.2](#t22--archäologische-reliefdarstellungen) | Sky-View Factor, Openness, VAT und Simple Red Relief | T2.1 |
| [T2.3](#t23--ambient-occlusion) | Ambient Occlusion mit Raytracing und Horizontnäherung | T0 |
| [T2.4](#t24--weitere-reliefverfahren) | Himmelsbeleuchtung, lokale Dominanz und Mehrskalenrelief | T2.1, T2.2 |
| [T2.5](#t25--raster-integration-grosse-daten-und-distribution) | Grosse Daten, parallele Berechnung, COG und Migrationsabnahme | T0–T2.4 |
| [T3.1](#t31--geländeveränderung-abtrag-und-auftrag) | DEM of Difference, Abtrag und Auftrag | T0 |
| [T3.2](#t32--vermessung) | Profile, Flächen, Volumen und Höhenlinien | T1, T3.1 |
| [T4](#t4--sichtbarkeit) | Horizontprofil, Sichtlinie und Viewshed | T2.2, T2.3 |
| [T5.1](#t51--senken-und-abfluss) | Senken, Abflussrichtung und D8-Akkumulation | T0 |
| [T5.2](#t52--einzugsgebiete-und-gewässernetz) | Einzugsgebiete, Gewässernetz und Nässeindex | T1, T5.1 |
| [T6.1](#t61--geomorphons-und-geländemassstäbe) | Geomorphons und Mehrskalenanalyse | T1, T2.2 |
| [T6.2](#t62--erweiterte-hydrologie) | HAND und verteilte Abflussrichtungen | T5.2 |
| [T7](#t7--schatten-und-solarenergie) | Schatten, potenzielle Sonnenscheindauer und Einstrahlung | T1, T4 |

## Was aus terrainvis bleibt

Grundlage sind die lokalen Quellstände
[terrainvis 1869a98](https://github.com/edigonzales/terrainvis/tree/1869a9892fa5512038cd0e3e4a2706c2f4a09359)
und [raster-java b33806c](https://github.com/edigonzales/raster-java/tree/b33806cc31a166cb126abc96a8e27e1ea15164f6).
Die Zuordnung folgt den Aufrufen ab `MainCommand`, den Rechenkernen,
Schreibpfaden und zugehörigen Tests. Der alte Java-17-Build bleibt separat.
Prüfe vor der Übernahme die konkrete Revision und bewahre erforderliche
Lizenzhinweise. Zeige bei der Migration für jeden alten Beispielaufruf
den neuen Weg durch die Java-API und CLI oder benenne die Lücke.

| Bestand | Entscheidung |
|---|---|
| `MainCommand`, `CliSupport`, `RvtCommands`, `OcclusionCommands` | Parameter und Beispiele als Migrationshilfe verwenden. Den parallelen alten Einstieg `OcclusionCommand`, Pflicht-BBOX und die verschachtelten Laufkonfigurationen weglassen. |
| `GeoToolsCogRasterSource`, `RasterMetadata`, `TilePlanner` | GeoTools, ImageIO-Ext, JAI und eigene Reader-Sitzungen durch Raster Java ersetzen. Die Unterscheidung zwischen Ausgabefenster und gepufferter Eingabe bewahren. |
| `RvtRenderer`, `RvtDefaults`, `RvtParameters` | Alle 13 Produkte unten zuordnen. Numerische Kerne, Streckung und fachliche Komposition trennen. Gemeinsame Zwischenergebnisse innerhalb einer Berechnung wiederverwenden. |
| `ExactTileProcessor`, `CpuBvh`, `RaySampler`, `LightingModel` | Säulengeometrie, Strahltests, deterministisches Sampling und Beleuchtungsmodell in T2.3 prüfen und übernehmen. |
| `HorizonApproxProcessor` | Distanzstufen und Maximalhöhenpyramide als Näherung bewerten. Richtungsprofil und Beleuchtung getrennt prüfen. |
| `RvtPipeline`, `OcclusionPipeline`, `RenderPipeline` | Begrenzte Zahl laufender Berechnungen erhalten. Eigene Thread-Pools je Verfahren, vollständige Kachellisten und eigene Fortschrittsinfrastruktur entfallen. |
| `SingleFileAccumulator`, `SingleFileRasterAccumulator`, beide `DiskBackedFloat…`-Klassen und `GeoTiffSupport` | Den Writer von Raster Java verwenden. Der alte UInt8-Einzeldateipfad lädt mit `readAllBands()` das ganze Ergebnis. Für teure COG-Ausgaben in T2.5 eine begrenzte Zwischenablage gegen erneutes Rechnen messen. |
| `render align-grid`, `GridAlignment` | Gegen `RasterOperations.align` mit `MAX` prüfen. Der Einzelbefehl verlangt identischen Ausschnitt, die Komposition erlaubt teilweise Überdeckung. Beide Fälle getrennt testen. |
| `render compose`, `RenderRamp`, `RenderComposer` | JSON-Stile, Farbstopps, Alpha und `normal`/`multiply` bleiben vorerst in terrainvis. Raster Java hat am geprüften Stand keinen gleichwertigen Stilbefehl. Die Varianten A–C mit Vegetation und Gebäuden sind Vergleichsfälle für einen separaten Raster-Auftrag. |

### Messungen am alten Rechenkern

Direkte Java-Aufrufe von `RvtRenderer.renderTile` und `TileProcessor.process`
mit JDK 21, ohne Datei-I/O. Für die Metadatentypen kam lokal GeoTools 35.2
mit einem CRS-Platzhalter zum Einsatz. Der alte Build deklariert 34.2.
Diese Stichproben belegen Verhalten des Rechenkerns. Eine vollständige
CLI- oder Referenzabnahme steht aus.

Alle Fälle verwenden ein 9×9-Raster mit 1 m Zellweite, Höhen in Metern,
NoData −9999, Überhöhung 1 und nullbasierten Indizes. Gemessen wird bei
(4, 4). Beim Fenstervergleich bleiben alle 81 Eingabewerte und die Kachel-ID
0 gleich. Nur der Ausgabekern wechselt von 9×9 auf die mittlere Zelle.

| Eingabe und Verfahren | Beobachtung | Konsequenz |
|---|---|---|
| Höhe `100 + Spalte`, danach (3, 4) auf NoData | Neigung 45°, danach 26,565052°. Am linken Rand ebenfalls 26,565052°. | `shiftedValue` ersetzt fehlende Nachbarn durch den Zentralwert und begrenzt Randindizes. Randregel in T0 ausdrücklich festlegen. |
| Nur die Mitte hat Höhe 100, 16 Richtungen, Radius 3 Zellen, Rauschstufe 0 | SVF 1, positive und negative Openness je 179,9427°. | `computeSkyView` startet mit Steigung −1000. Ohne gültige Probe bleibt dieser Wert stehen. T2.2 muss eine fehlende Richtung erkennen. |
| Ebene 100, (5, 4) auf 110, VAT mit 50 % Gewicht für `general` | `general` 0,6755742, `flat` 0,9301269, `combined` 0,80285054. | T2.2 prüft Einzelwerte und Mischung. Der alte End-to-End-Test prüft hier nur Ausgabedatei, Grösse und vorhandene Daten. |
| Dieselbe Erhebung, `sky-illumination`, `overcast`, 16 Richtungen, Radius 3, ohne Schatten | 0,4261251 für das ganze Fenster, 0,7915395 für den Einzelkern. | `normalizeByMax` verwendet das Maximum des jeweiligen Kerns. In T2.4 eine kachelunabhängige Normierung wählen. |
| Ebene 100, nur (6, 4) auf 102, `exact`, 128 Strahlen, nur Himmelslicht, Bias 1, keine Reflexion | 0,9375 für das ganze Fenster, 0,9296875 für den Einzelkern. | `RaySampler` nutzt Kachel-ID und lokalen Pixelindex. T2.3 bindet die Stichprobe an die Quellzelle. |

Die Altwerte dienen der Diagnose. Fachlich erwartete Ergebnisse stammen
aus analytischen Beispielen und unabhängigen Vergleichen. Abweichungen
vom Vorgänger sind mit Ursache und Auswirkung zu dokumentieren.

### CLI und Migration

Ein Aufruf hat die Form `terrain <Fachgebiet> <Verfahren> <Eingaben> <Ziel>`.
Hangneigung, Schummerungen und SLRM sind verfügbar. VAT und Ambient
Occlusion sind für T2.2 und T2.3 geplant.

| Bisher | Aufruf in Terrain Java |
|---|---|
| `rvt slope` | `terrain morphometry slope dem.tif slope.tif` |
| `rvt hillshade` | `terrain relief hillshade dem.tif hillshade.tif` |
| `rvt multi-hillshade --directions 4` | `terrain relief multi-hillshade dem.tif four.tif --directions 4` |
| `rvt slrm --radius-cells 20` bei 0,5 m Zellweite | `terrain relief slrm dem.tif local.tif --radius 10` |
| `rvt vat --terrain combined` | `terrain relief vat dem.tif vat.tif --preset combined` |
| `occlusion exact` | `terrain relief ambient-occlusion dsm.tif ao.tif --method raytracing` |
| `occlusion horizon` | `terrain relief ambient-occlusion dsm.tif ao.tif --method horizon` |

## Gemeinsame Abnahme

Für jede beauftragte Etappe gelten die folgenden Punkte im betroffenen
Umfang. Die Etappen nennen die zusätzlichen fachlichen Nachweise.

- **Parameter.** Die Tabellen ab T2.2 beschreiben den geplanten Umfang.
  Ergänze bei der Detailplanung jeder Etappe die noch offenen Werte.
  Halte pro Parameter Bedeutung, Java- und CLI-Namen, Einheit, Wertebereich,
  Kombinationen und Vorgabe oder Pflichtangabe fest. Dokumentiere feste
  Regeln und die wirksamen Werte jedes Presets. Prüfe je Option die
  Gleichheit von impliziter und expliziter Vorgabe, einen Fall mit messbarer
  Wirkung sowie ungültige Eingaben. Übernimm Vorgaben aus der Java-API.
- **CLI.** Gleiche gemeinsame Parameter mit `RasterCli` in `raster-java`
  ab. Übernimm Schreibweise, Vorgaben und Werteformat. Neue Optionen
  folgen demselben Muster wie `--valid-only` und `--zstd-level`.
  Für Ausschnitte `--bounds` oder `--window` verwenden. Alle Indizes
  beginnen bei 0.
- **Eingabebänder und Ränder.** Verwende ab T1 die [Bandwahl und
  Randregeln](#bandwahl-und-randregeln) bei allen passenden Verfahren.
  Bei mehreren DEMs die Auswahl eindeutig je Quelle benennen. Bei festen
  Mehrbandprodukten wie Normalen die erforderliche Bandfolge prüfen.
  Die Randoption gilt nur für ausdrücklich aufgeführte Verfahren.

- **Java und CLI.** Verwende den Gradle Wrapper, JUnit und die Standardberichte.
  Ab T0 laufen `./gradlew clean check installDist` und ein Beispiel gegen das
  gebaute JAR und die installierte CLI. Prüfe auch einen ungültigen Aufruf,
  verständliche Fehler auf stderr, Exit-Code und unverändertes Ausgabeziel.
  Öffentliche Methoden, Einheiten, Standardwerte und Beispiele stimmen mit
  Javadoc und CLI-Hilfe überein.
- **Handbuch.** Führe je Algorithmus ein bis drei bebilderte Rezepte
  gemäss [Projektregeln](../AGENTS.md#dokumentation-und-beispiele) nach.
  Prüfe den lokalen Biblios-Build und die Ergebnisse der Beispiele.
- **Werte.** Berechne kleine Sollfälle unabhängig. Vergleiche Grid,
  Zellzentren, Bandfolge, Einheit und Gültigkeit vor den Zahlenwerten.
  Klassen und Zählwerte müssen exakt stimmen. Begründe bei Gleitkommazahlen
  die Toleranz aus Verfahren und Ausgabetyp vor dem Vergleich. Berichte
  Anzahl abweichender Zellen und grösste Abweichung mit Position.
- **Fenster.** Vergleiche den ganzen Ausschnitt mit verschiedenen
  Kachelgrössen, ungeraden Randfenstern und mehreren Threadzahlen, sobald
  parallel gerechnet wird. Teste eine Naht durch ein Hindernis und ein
  NoData-Loch. Die BBOX begrenzt die Ausgabe. Die Nachbarschaft reicht
  bei Bedarf über die BBOX bis an den Rand der Quelle.
- **Referenzen.** Prüfe übernommene Verfahren gegen den alten Quellstand
  und die unten genannte unabhängige Referenz. Gleiche Formel, Methode,
  Einheit, Radius und Randregeln ab. Wo die Definition abweicht, belege
  den Unterschied mit einem analytischen Beispiel. GIS-Werkzeuge und
  grosse Referenzdatensätze gehören ausschliesslich in die gesonderten
  Vergleichsläufe.
- **Abschluss.** Vereinfache den Diff nach [AGENTS.md](../AGENTS.md).
  Halte ab der ersten Implementierung Befehle, Revisionen, Referenzversionen,
  Eingaben, tatsächliche Ergebnisse und Lücken kurz in
  `docs/implementation-log.md` fest. Aktualisiere den Stand oben erst nach
  der Abnahme. Eine offene Prüfung bleibt sichtbar.

## T0 – Vom Höhenmodell zur Hangneigung

**Ziel** — Ein Java-Aufrufer erhält die Neigung eines beliebigen Fensters
direkt im Speicher. Die CLI schreibt mit demselben Rechenkern ein lokales
GeoTIFF, wahlweise für einen Ausschnitt. T0 umfasst genau ein Verfahren.
T1 ergänzt Horn. HTTP, COG-Ausgabe und parallele Berechnung folgen in T2.5.

**Umgesetzt und geprüft** — Der Plan berücksichtigt `terrainvis@1869a98`,
`raster-java@27c205c` und `crs-java@df66bd8`. Gegenüber der Bestandsanalyse
sind in Raster Java unter anderem interne Gültigkeitsmasken hinzugekommen.
Die folgenden Schritte und die [gemeinsame Abnahme](#gemeinsame-abnahme)
sind im [Etappenprotokoll](implementation-log.md) nachgewiesen.

| Hangneigung | Stand T0 | Stand T1 |
|---|---|---|
| `Window` / `--window` oder `--bounds` | Java verlangt ein gültiges Pixelfenster. CLI ohne Ausschnitt verwendet die ganze Quelle. | Unverändert, nur Ausgabe begrenzen. |
| Höhenband | Genau ein Band, fest | `--band` ab 0, Standard 0 auch bei mehreren Bändern. |
| Gradient | Zevenbergen–Thorne, fest | Bleibt Standard, Horn wählbar. |
| Ausgabe | Grad, fest | Bleibt Standard, Prozent wählbar. |
| Überhöhung | Faktor 1, fest | Bleibt Standard, `-e` aus terrainvis wird `--z-factor`. |
| Rand und Lücken | Zentrum und vier direkte Nachbarn erforderlich | Strenger Standard bleibt. Am Quellrand optional extrapolieren. |

**Bewertung** — Der Ausschnitt ist die einzige öffentliche Wahl in T0.
T1 ergänzt die Methodenwahl für Referenzvergleiche, Prozent für
Gefälleangaben, die Überhöhung aus `terrainvis` sowie Bandwahl und
Berechnung am Quellrand. Innere Lücken bleiben erhalten.
Zellweiten und Bandskalierung ergeben sich aus dem DEM. Zusätzliche
Schalter dafür würden widersprüchliche Angaben ermöglichen.
Die [Parameterprüfung](implementation-log.md#parameterprüfung-vor-t1)
belegt den Stand vor T1.

### 1. Build und Abhängigkeiten

- `settings.gradle`, `build.gradle`, Gradle Wrapper und `.gitignore` anlegen.
  Ein Projekt `terrain-java` mit `java-library` und `application`, Startskript
  `terrain`. Wie in Raster Java mit Gradle 9.9.3 und JDK 25 bauen, mit
  `--release 21` kompilieren und JUnit Jupiter verwenden.
- `ch.so.agi:raster-java:0.1.0-SNAPSHOT` als `api` einbinden, weil seine
  Typen in den öffentlichen Signaturen stehen. `crs-java` kommt transitiv.
  Für beide Module das SOGEO-Snapshot-Repository mit überschreibbarer
  `sogeoSnapshotsUrl` wie in Raster Java nutzen. Bei fehlendem oder älterem
  Snapshot zuerst CRS und dann Raster in dasselbe isolierte lokale
  Maven-Verzeichnis publizieren. Die tatsächlich aufgelösten Artefakte
  prüfen. Keine festen Pfade zu Nachbarprojekten im Build.
- **Prüfung** — Mit `./gradlew dependencies --configuration runtimeClasspath`
  die Laufzeitabhängigkeiten kontrollieren. Die aufgelöste API muss
  `snapAndClip`, `hasMask`, `readMask` und `RasterWriter.Tiles` bieten.

### 2. Java-API und Höhenmodell

Unter `ch.so.agi.terrain.morphometry` zunächst zwei statische Methoden
in `Morphometry` vorsehen, beide mit `throws IOException`.

```java
RasterSamples slope(RasterSource dem, RasterGrid.Window window)
void writeSlope(RasterSource dem, RasterGrid.Window window, Path target)
```

`slope` liefert ein eigenes, zeilenweise angeordnetes Float64-Band der
Fenstergrösse. `writeSlope` berechnet nacheinander die vom Writer verlangten
Kacheln. Der Aufrufer hält die Quelle bis zur Rückkehr offen und unverändert.
Die Bibliothek schliesst keine übergebene Quelle. Im Dateipfad Metadaten
und CRS einmal pro Auftrag prüfen. Beide Methoden verwenden denselben
internen Fensteraufruf.

- `RasterGrid.from(dem.metadata())` und `CrsCatalog.load().identify` verwenden.
  Ein numerisches Höhenband, nordorientiertes Grid, aufgelöstes projiziertes
  CRS und metrische Achsen verlangen. Fenster ausserhalb der Quelle,
  fehlende Georeferenzierung und unvereinbare Einheiten vor der Berechnung
  mit verständlicher Meldung ablehnen.
- T0 setzt Höhen in Metern voraus. Explizite Bandeinheit und gegebenenfalls
  vertikale Einheit prüfen. Eine abweichende Angabe wie `ft` ist ein Fehler.
  Fehlt die Bandeinheit, die Meterannahme in Javadoc und Hilfe festhalten
  und beim CLI-Aufruf auf stderr nennen. Ein horizontales Meter-CRS allein
  belegt die Höheneinheit nicht.
- **Prüfung** — Lokale Testdateien mit EPSG:2056, mit und ohne EPSG:5728,
  sowie Gegenproben mit EPSG:4326, unbekanntem CRS, Fuss und zwei Bändern.
  Nach dem API-Aufruf muss der Reader weiter nutzbar sein.

### 3. Fenster und Rechenkern

1. Das Ausgabefenster je Seite um eine Zelle erweitern und nur am echten
   Quellrand begrenzen. Grössen und Indexaddition vor Überlauf schützen.
   Das gepufferte Fenster mit `readBand(0, …)` lesen, bei `hasMask()` auch
   `readMask` für dasselbe Fenster. Keine Kopie in eine zweite Höhenmatrix.
2. Ein Sample ist gültig, wenn die Maske es freigibt und
   `RasterMetadata.isValidSample(raw)` zutrifft. Gültige Rohwerte einmal
   mit `z = raw × scale + offset` in Meter überführen. Standardwerte sind
   1 und 0. Die Z-Abbildung der Georeferenzierung ist keine Bandskalierung.
   Nicht endliche Rechenergebnisse und Lesefehler als Fehler melden.
3. Zentrum und vier direkte Nachbarn müssen gültig sein. Sonst NaN
   schreiben. Die Diagonalen spielen keine Rolle. Für positive Zellbreite
   `dx = stepX` und Zellhöhe `dy = −stepY` gilt bei nach Süden wachsenden
   Zeilennummern folgende Rechnung.

```text
gx = (Ost − West) / (2 × dx)
gy = (Nord − Süd) / (2 × dy)
Neigung = toDegrees(atan(hypot(gx, gy)))
```

**Prüfung** — Zuerst die [analytischen Fälle](#t0-prüffälle) am
Fensteraufruf belegen. Für die Migration `RvtRenderer.slopeAspect` und
`shiftedValue` bei Überhöhung 1 vergleichen. Die alte Ersetzung fehlender
Nachbarn durch den Zentralwert entfällt. Es gibt dafür keinen Legacy-Modus.

### 4. GeoTIFF schreiben

- Das Zielgrid aus `edgeX(window.column())`, `edgeY(window.row())`,
  Zellschritten und Fenstergrösse bilden. Horizontales CRS und
  Pixelkonvention erhalten. Ein Winkelergebnis erhält weder Höhen-CRS
  noch Z-Abbildung, Band-Scale oder Band-Offset. `GeoKeys.projected`
  erzeugt PixelIsArea. Für PixelIsPoint den Rastertyp über `GeoKeys.of`
  ausdrücklich erhalten und die Zellzentren nach dem Schreiben prüfen.
- `RasterMetadata.numeric` mit `SampleType.Float64`, einem Band
  `slope`, Einheit `degree` und NaN als NoData verwenden. Fehlende Werte
  einschliesslich maskierter Zellen werden durch NaN repräsentiert.
- `RasterWriter.write` mit `Options.DEFAULT` und `Tiles` verwenden.
  Die Zielkoordinaten jeder Kachel um den Ursprung des Ausgabefensters
  im Quellraster verschieben. Für die Nachbarschaft immer auf die
  ursprüngliche Quelle zugreifen. Speicherbedarf auf die aktuelle Kachel
  samt Rand, Maske und Ergebnis begrenzen.
- **Prüfung** — Bei bestehendem Ziel, identischem Pfad, Hardlink und
  Symlink bleibt die Quelle unverändert. Einen Lesefehler nach der ersten
  Kachel erzwingen. Der Lauf muss scheitern, ohne eine Teildatei zu
  veröffentlichen. Raster Java übernimmt die atomare Dateiausgabe.

### 5. CLI und Nutzung

`ch.so.agi.terrain.cli.TerrainCli` liest lokale Pfade und den optionalen
Ausschnitt, öffnet den Reader mit `try`-with-resources und ruft `writeSlope` auf.
Ohne Ausschnitt das ganze Grid verwenden. Für `--bounds` wählt
`RasterGrid.snapAndClip` alle Zellen mit positiver Überdeckung.
Ein leerer Schnitt ist ein Fehler. `--window` erwartet ein vollständig
innerhalb der Quelle liegendes Pixelfenster mit nullbasiertem Ursprung.
Hilfe und Erfolg liefern Exit-Code 0, Fehler eine Meldung auf stderr und
Exit-Code 1. Die CLI braucht für T0 keine zusätzliche Bibliothek.

```sh
terrain --help
terrain morphometry slope --help
terrain morphometry slope dem.tif slope.tif
terrain morphometry slope dem.tif subset.tif --bounds 2600002,1199994,2600006,1199998
terrain morphometry slope dem.tif pixels.tif --window 2,2,4,4
```

```java
try (var dem = RasterReader.open(Path.of("dem.tif"))) {
    var window = new RasterGrid.Window(2, 2, 4, 4);
    double[] degrees = Morphometry.slope(dem, window).doubles();
}
```

**Prüfung** — Auf einem 9×9-Raster mit Nordwestecke (2600000, 1200000)
und 1 m Zellweite bezeichnen beide CLI-Ausschnitte und das Java-Fenster dieselben 16 Zellen.
Sie müssen auf der ungestörten Ost-Rampe alle 45° liefern, einschliesslich
der vier Ecken. Prüfe auch angeschnittene Zellen, eine BBOX ausserhalb
der Quelle, fehlende Argumente und unbekannte Optionen.

### T0-Prüffälle

Die lokalen JUnit-Tests erzeugen die kleinen Eingaben im temporären
Verzeichnis. Erwartungswerte unabhängig vom Produktcode bestimmen.

| Eingabe | Erwartung |
|---|---|
| 9×9, 1 m, konstante Höhe | 49 gültige Innenzellen mit 0°, 32 Randzellen mit NaN. |
| `z = 100 + Spalte`, 1 m | Innen 45°. Am echten Rand NaN, wo der Vorgänger 26,565052° liefert. |
| Dieselbe Rampe, eine innere Lücke bei (3, 3) | 44 gültige Zellen. Die Lücke und vier direkte Nachbarn fallen aus. (4, 4) bleibt bei 45°. Numerischen Sentinel, NaN und interne Maske einzeln prüfen. |
| 2 m × 1 m, `z = 2 × Spalte + Zeile` | Beide Gradientbeträge sind 1. Die Neigung beträgt rund 54,735610317245346°. |
| Rohwert gleich Spaltenindex, Scale 2, Offset 10, Zellbreite 2 m | 45°. Ein deklarierter Sentinel bleibt auch dann ungültig, wenn sein skalierter Wert plausibel wäre. |
| Float64, `z = 100000000 + Spalte`, 1 m | 45° trotz grossem Höhenoffset. Eine Verengung auf Float32 fällt auf. |
| 515×259 mit Lücke an einer 256er-Kachelnaht | Einzelaufruf, ungleich aufgeteilte Fenster und Datei ergeben dieselben Werte und NaN-Positionen bis zur letzten Randkachel. |
| Breite oder Höhe kleiner als 3 in der Quelle | Keine vollständige Nachbarschaft, alle Ergebnisse NaN. Ein 1×1-Ausgabefenster mitten in einer grösseren Quelle bleibt berechenbar. |

### 6. Unabhängige Abnahme

1. `./gradlew clean check installDist` mit JDK 25. Ein externes Programm
   mit Java 21 gegen die gelieferten JARs kompilieren und ausführen.
   Die installierte CLI unter Java 21 mit denselben Eingaben prüfen.
   README und Javadoc anhand der ausgeführten Aufrufe aktualisieren.
2. Einen unskalierten, metrischen Referenzfall mit
   `gdaldem slope dem.tif reference.tif -alg ZevenbergenThorne -s 1`
   ohne Randinterpolation vergleichen. Für die einfachen analytischen
   Fälle höchstens 10⁻¹² Grad absolute Abweichung zulassen. Beim
   Float32-Referenzbild höchstens 10⁻⁵ Grad für gut konditionierte
   Testdaten zulassen, um die Rundung auf Float32 abzudecken.
3. Der Vorversuch mit GDAL 3.13.3 auf der 9×9-Rampe ergab bei einer
   einzelnen Lücke bei (3, 3) noch 40 gültige Zellen. GDAL
   verwirft auch die vier diagonalen Nachbarn. Die vier Abweichungen
   gegenüber T0 einzeln nachweisen. Für gemeinsame gültige Zellen die
   Zahlenwerte vergleichen. Keine pauschale Ausnahme für NoData.
4. Das Terrain-GeoTIFF unabhängig mit GDAL öffnen. Datentyp, Einheit,
   NoData, horizontales CRS, fehlenden Höhenbezug, Pixelkonvention,
   Ausdehnung und Werte kontrollieren. Ergebnisse und verbleibende
   Unterschiede im Etappenprotokoll festhalten.

## T1 – Grundlegende Geländeanalyse

**Umgesetzt** — [Abnahme und Abweichungen](implementation-log.md#t1--grundlegende-geländeanalyse)
und [Beispiele mit Realdaten](recipes/morphometry/local-terrain.adoc).

**Ziel** — Die T0-Aufrufe erhalten und sieben weitere Geländegrössen
anbieten. Für Neigung, Exposition, Normalen, Krümmungen, TRI und Rauheit
genügt eine Randzelle. Nur TPI kann in T1 eine grössere Umgebung benötigen.

### 1. Parameter und Java-API

Zuerst die [T0-Prüffälle](#t0-prüffälle) unverändert ausführen. Die
folgenden Optionen gelten für Java-Fenster, Dateiausgabe und CLI.
`--bounds` oder `--window` bleiben für alle Verfahren wie in T0 verfügbar.

| Verfahren | Java / CLI | Zulässige Werte und Bedeutung | Standard |
|---|---|---|---|
| Alle DEM-Verfahren | `band` / `--band` | Ganzzahliger Bandindex von 0 bis Bandanzahl − 1 | 0 |
| `slope`, `aspect`, `normals` | `Edges` / `--compute-edges` | `STRICT` oder mit Schalter `EXTRAPOLATE` am äusseren Quellrand | `STRICT` |
| `slope`, `aspect`, `normals` | `GradientMethod` / `--method` | `zevenbergen-thorne` oder `horn` für die ersten Ableitungen | `zevenbergen-thorne` |
| `slope` | `SlopeUnit` / `--unit` | `degree` oder `percent` für Wert und Bandeinheit | `degree` |
| `slope`, `normals` | `zFactor` / `--z-factor` | Endlicher dimensionsloser Faktor > 0 für die vertikale Überhöhung | 1 |
| `tri` | `TriMethod` / `--method` | `riley` oder `wilson` für das Mass der Geländerauheit | `riley` |
| `tpi` | `radiusMetres` / `--radius` | Endlicher Radius > 0 m, der wenigstens einen Nachbarn einschliesst | Ohne Angabe die acht Nachbarn im 3×3-Fenster |
| `tpi` mit Radius | `Shape` / `--shape` | `circle` oder `square`, Quadrat mit halber Seitenlänge gleich Radius | `circle` |

`profileCurvature`, `planCurvature` und `roughness` haben je eine feste
Definition gemäss Schritt 3 bzw. 4. Die CLI nennt sie `profile-curvature`,
`plan-curvature` und `roughness`.

In [Morphometry](../src/main/java/ch/so/agi/terrain/morphometry/Morphometry.java)
nach der Grösse benannte statische Methoden mit `throws IOException`
verwenden. Der Standardaufruf braucht nur Quelle und Fenster. Die Beispiele
zeigen die zusätzlichen Varianten.

```java
Morphometry.slope(dem, window);
Morphometry.slope(dem, window, GradientMethod.HORN);
var options = new SlopeOptions(GradientMethod.HORN, SlopeUnit.PERCENT, 1.5, Edges.STRICT);
Morphometry.writeSlope(new ElevationBand(dem, 1), window, options, target);
Morphometry.aspect(dem, window, GradientMethod.HORN);
Morphometry.normals(dem, window, GradientMethod.HORN, 1.5, Edges.EXTRAPOLATE);
Morphometry.tri(dem, window, TriMethod.WILSON);
Morphometry.tpi(dem, window, 25.0);
Morphometry.tpi(dem, window, 25.0, Shape.SQUARE);
```

Die Methoden für Ergebnisse im Speicher liefern `RasterSamples`.
Das passende `write…` nimmt dieselben Parameter und zuletzt `Path target`.
Für `slope` bündelt ein kleiner Record die vier Optionen. `aspect` und
`normals` erlauben auch die Methodenwahl allein. Standardwerte einmal
in Java festlegen. Bestehende Signaturen
von `slope` und `writeSlope` erhalten. Fenster und Writer verwenden
dieselbe Berechnung und Validierung. Keine Produktnamen je Kombination.
Zuerst die fehlenden Optionen für `slope` umsetzen. Standardaufruf
und explizite Vorgaben müssen dieselben T0-Werte, NaN-Positionen und
Metadaten liefern. Dann Exposition und Normalen ergänzen.

### Bandwahl und Randregeln

**Bandwahl** — `ElevationBand(RasterSource source, int band)` bindet
den Index an die Quelle. Wie bei `raster sample` verwenden Kurzaufrufe
und die CLI ohne `--band` den Index 0, auch bei mehreren Bändern.
`--band 1` wählt das zweite Band. Den Index unverändert an `readBand`
und `bands().get` übergeben. Ersetze in T1 den bisherigen T0-Test,
der Mehrbandquellen pauschal ablehnt, durch die Auswahltests unten.

Nur Rolle, Einheit, Scale und Offset des ausgewählten Bands auswerten.
Maske und gemeinsamen NoData-Wert vor der Skalierung prüfen. Die CLI
meldet die Meterannahme für das ausgewählte Band. Ungültige Indizes
und Farb- oder Alphakanäle vor der Ausgabe ablehnen. Keine Suche nach
dem ersten vermeintlich passenden Band.

**Quellrand** — Standardmässig ergibt jeder fehlende benötigte Nachbar
NaN. `--compute-edges` erlaubt für die ersten Ableitungen eine lineare
Fortsetzung um genau eine Zelle ausserhalb der Quelle. Am Westrand gilt
`W = 2 C − E`, entsprechend an den anderen Seiten. Für Horn zuerst jede
benötigte Zeile horizontal fortsetzen, dann vertikal. In der Nordwestecke
ergibt sich `NW = 4 C − 2 E − 2 S + SE`. Eine ebene Rampe behält damit ihr
Gefälle. Bei fehlender Stützzelle, ungültigem Zentrum oder Breite bzw.
Höhe unter zwei Zellen bleibt das Ergebnis NaN.

Die Option füllt weder NoData noch Maskenlöcher. BBOX und Kacheln
begrenzen nur die Ausgabe. Krümmungen, TRI, TPI und Rauheit lehnen
die Option ab, weil künstliche Höhen die zweite Ableitung bzw. die
Nachbarschaftsstatistik verändern. Für spätere Schummerungen dieselbe
Wahl über den verwendeten Gradienten anbieten.

### 2. Neigung, Exposition und Normale

Zuerst die gemeinsamen ersten Ableitungen prüfen. `C` ist die Mitte,
`E` Osten, `N` Norden. Spalten wachsen nach Osten, Zeilen nach Süden.
`dx = stepX` und `dy = −stepY` sind positive Abstände in Metern.
`p` und `q` bezeichnen den Anstieg nach Osten und Norden.

```text
Zevenbergen–Thorne (Standard)
p = (E − W) / (2 dx)
q = (N − S) / (2 dy)

Horn
p = ((NE − NW) + 2(E − W) + (SE − SW)) / (8 dx)
q = ((NW − SW) + 2(N − S) + (NE − SE)) / (8 dy)

g                  = hypot(p, q)
Neigung in Grad    = toDegrees(atan(f × g))
Neigung in Prozent = 100 × (f × g)
Exposition         = toDegrees(atan2(−p, −q)) auf [0°, 360°) normiert
Normale            = (−f × p, −f × q, 1) / hypot(1, f × g)
```

`f` ist der Z-Faktor. Er wirkt einmal auf die Ableitungen nach der
Umrechnung der Rohwerte in Meter. Die Bandeinheit des DEM bleibt
unverändert. Prozentwerte können 100 überschreiten. Die Exposition
bleibt bei positiver Überhöhung gleich, deshalb entfällt dort die Option.

Die Gewichte −1/2 und +1/2 auf den direkten Nachbarn entsprechen
exakt T0. Für Zevenbergen–Thorne diesen Rechenweg behalten. Horn
mittelt drei parallele Differenzen mit den Gewichten 1/4, 1/2, 1/4.

Die Exposition gibt die Fallrichtung im Uhrzeigersinn ab Gitternord an.
Nord als 0° ausgeben, auch bei negativer Null oder Rundung auf 360°.
Bei `g = 0` gelten 0° Neigung, NaN für die Exposition und (0, 0, 1)
für die Normale. Kleine von null verschiedene Gradienten bleiben gültig.

**Migration** — `RvtRenderer.slopeAspect` aus `terrainvis@1869a98`
verwendet bei Überhöhung 1 die Komponenten `−p` und `−q` und intern
Radiant. Für den Vergleich in Grad umrechnen und normieren. Die Ersetzung
von `dzdy = 0` durch `10⁻⁸` entfällt. Eine flache Zelle erhält damit
keine künstliche Nordrichtung. Die T0-Regel für fehlende Höhen bleibt.

### 3. Profil- und Plankrümmung

Für beide Grössen die zentralen Differenzen aus Schritt 2 verwenden.
Die [Profilkrümmung](https://pro.arcgis.com/en/pro-app/latest/tool-reference/spatial-analyst/how-surface-parameters-works.htm)
beschreibt den vertikalen Schnitt in Hangrichtung,
die Plankrümmung die Höhenlinie in der horizontalen Ebene. Die gewählte
Konvention ergibt positive Werte an konvexen Kuppenflanken und negative
an konkaven Muldenflanken. Bei `g = 0` sind beide Richtungen undefiniert.
Vor der Division für beide NaN liefern.

```text
r = ((E − C) + (W − C)) / dx²
s = ((NE − NW) − (SE − SW)) / (4 dx dy)
t = ((N − C) + (S − C)) / dy²
u = p / g
v = q / g

Profil = −(r u² + 2 s u v + t v²) / hypot(1, g)³
Plan   = −(r v² − 2 s u v + t u²) / g
```

### 4. Höhenunterschiede und Suchradius

Für jeden gewählten Nachbarn `i` die Differenz `dᵢ = zᵢ − C` in Metern
bilden. TRI und Rauheit verwenden die acht Nachbarn im 3×3-Fenster.

- **TRI nach Riley** — `√(Σ dᵢ²)`. Die Norm über `hypot` bilden, damit
  das Quadrieren grosser Differenzen keinen unnötigen Überlauf erzeugt.
- **TRI nach Wilson** — `Σ abs(dᵢ) / 8`.
- **TPI** — `−Σ dᵢ / n`, Zentralhöhe minus Mittel der `n` Nachbarn.
- **Rauheit** — `max(|dᵢ|)`, die grösste Abweichung vom Zentrum.

TPI ohne Radius behält genau acht Nachbarn, auch bei rechteckigen
Zellen. Bei Radius `R` zählen alle Zellzentren ausser `C` mit metrischen
Abständen `a = |ΔSpalte| × dx` und `b = |ΔZeile| × dy`, für die
`hypot(a, b) ≤ R` (Kreis) bzw. `max(a, b) ≤ R` (Quadrat) gilt.
`R < min(dx, dy)` vor dem Lesen ablehnen. Puffer je Achse aus dem
grössten eingeschlossenen Versatz ableiten. Grössen vor der Allokation
prüfen. Den Kreis auch am Rand nach derselben Distanzregel auswerten.

### 5. Fenster, Datei und CLI durchgängig prüfen

- Je Fenster Höhenband und gegebenenfalls Maske einmal gepuffert lesen.
  Die T0-Prüfung von Rohwert, Maske, Scale und Offset wiederverwenden.
  Für die drei Produkte mit Zevenbergen–Thorne genügen Zentrum und vier
  direkte Nachbarn. Horn, beide Krümmungen, TRI, Rauheit und Standard-TPI
  verlangen alle neun Zellen. TPI mit Radius verlangt Zentrum und alle
  gewählten Nachbarn, auch jenseits der BBOX. Eine Lücke ausserhalb
  des Kreises bleibt folgenlos. Nach Anwendung der Randregel ergeben
  fehlende benötigte Werte NaN in allen Ausgabebändern. Numerischen
  Überlauf als Fehler melden.
- Nur das angeforderte Produkt berechnen. Das Ergebnis zeilenweise als
  Float64 ablegen. Bei Normalen stehen die drei Komponenten je Zelle
  direkt hintereinander. Die Länge mit `Math.multiplyExact` absichern.
  `RasterMetadata.numeric` und den vorhandenen Kachelschreiber verwenden.
  Für Normalen drei numerische Bänder `normal_east`, `normal_north`,
  `normal_up` mit Einheit `1` ohne RGB- oder Alpha-Zuordnung schreiben.
  Sonst ein Band mit dem CLI-Namen und Unterstrich statt Bindestrich.
  Neigung trägt `degree` oder `percent`, Exposition `degree`, beide
  Krümmungen `1/m`, TRI, TPI und Rauheit `m`.
  Grid, horizontales CRS, Pixelkonvention und Zielschutz aus T0 bewahren.
- In [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  den festen Argumentzähler durch das Lesen der Optionen nach dem
  Ziel ersetzen. `--compute-edges` braucht keinen Wert. Optionen in
  beliebiger Reihenfolge zulassen. `--bounds` und `--window` schliessen sich aus.
  Fehlende Werte, doppelte, unbekannte oder unpassende Optionen wie
  `--shape` ohne `--radius` vor dem Schreiben ablehnen.

```sh
terrain morphometry slope stack.tif slope.tif --band 1 --method horn --unit percent --z-factor 1.5
terrain morphometry slope dem.tif edges.tif --compute-edges
terrain morphometry aspect dem.tif aspect.tif --method horn --bounds 2600002,1199994,2600006,1199998
terrain morphometry normals dem.tif normals.tif
terrain morphometry profile-curvature dem.tif profile.tif
terrain morphometry tri dem.tif tri.tif --method wilson
terrain morphometry tpi dem.tif tpi.tif --radius 25 --shape circle
```

### T1-Prüffälle

`MorphometryTest` und `TerrainCliTest` erweitern. Für die folgenden
kleinen analytischen Fälle 10⁻¹² absolute Abweichung in der jeweiligen
Einheit für Float64-Rundung zulassen. Gültigkeit und Bandfolge exakt
prüfen. Bei Winkeln im Zielintervall den kürzeren Kreisbogen vergleichen.
`x` und `y` sind lokale Ost- und Nordkoordinaten in Metern. Ohne weitere
Angabe gilt 1 m Zellweite.

| Eingabe | Erwartung im Inneren |
|---|---|
| Konstante Höhe | Neigung, TRI, TPI und Rauheit null, Normale (0, 0, 1), Exposition und beide Krümmungen NaN. |
| `z = x`, `−x`, `y`, `−y` | 45° Neigung, Fallrichtung 270°, 90°, 180°, 0°. Beide Krümmungen null. |
| `z = x`, Faktor 1 bzw. 2 | 100 % bzw. 200 %, in Grad 45° bzw. `toDegrees(atan(2))`. Bei Faktor 2 Normale (−2, 0, 1)/√5. Mit `scale = 2` und 2 m Zellbreite bei Rohwert Spalte wiederholen. |
| `z = ±0,001 x − y` | Exposition knapp unter 360° bzw. über 0°, Abstand zu Nord jeweils `toDegrees(atan(0,001))`. |
| 2 m × 1 m, `z = 2 × Spalte + Zeile` | Beide Methoden ergeben 315° und die Einheitsnormale (−1, 1, 1)/√3. |
| Nur NE liegt 8 m über der Nullebene | Standard 0° Neigung, NaN-Exposition und Normale (0, 0, 1). Horn ergibt `p = q = 1`, rund 54,73561° Neigung, 225° Exposition und Normale (−1, −1, 1)/√3. |
| `z = x² + y²` bei (1, 0) | Profil −2/(5√5), Plan −1. Bei negierten Höhen wechseln beide Vorzeichen. Am Scheitel jeweils NaN. |
| `z = x² − y²` bei (1, 0) | Profil −2/(5√5), Plan +1. |
| `z = x + y + xy` bei (0, 0) | Profil −1/(3√3), Plan +1/√2. Auch mit rechteckigen Zellen prüfen, um Fehler bei `s` zu erkennen. |
| Mitte 8 m, acht Nullen | TRI Riley 8√8 m, Wilson 8 m, TPI und Rauheit je 8 m. Bei invertierter Spitze wechselt nur TPI das Vorzeichen. |
| Nur NE auf 8 m, sonst 0 m | TPI ohne Radius −1 m. Bei 1 m Radius Kreis 0 m, Quadrat −1 m. Bei 2 m Radius Kreis −2/3 m aus zwölf Nachbarn. |
| 2 m × 1 m, nur E auf 6 m | TPI im Kreis mit 1,99 m Radius 0 m, mit 2 m Radius −1 m aus sechs Nachbarn. |
| `E = 4`, `W = −2`, sonst 0 m | TRI √20 m, TPI −0,25 m, Rauheit 4 m. |

Für Faktor und Radius die Werte 0, negative Zahlen, NaN und Unendlich ablehnen.
Auch `tri --method horn`, `aspect --z-factor 2`, `normals --unit percent`
und zu kleine Radien prüfen. Vergleiche die Standardaufrufe mit allen
expliziten Vorgaben. Für TPI ohne Radius auf dem 1-m-Grid ist das
Vergleichsfenster ein Quadrat mit 1 m Radius. Prüfe grössere Radien
über Kachelnähte, BBOX und NoData hinweg.

Auf der 9×9-Ost-Rampe mit Lücke bei (3, 3) bleiben bei 3×3 je nach Verfahren
44 oder 40 gültige Innenzellen. Sentinel, NaN und Maske einzeln prüfen.

| Zusätzliche Prüfung für `slope` | Erwartung |
|---|---|
| 9×9-Ost-Rampe ohne Lücke, beide Methoden | Standard 49 gültige Zellen. Mit `--compute-edges` alle 81 bei 45°, auch die Ecken. |
| Gleiche Rampe mit Lücke (3, 3), Randoption aktiv | 76 gültige Zellen bei zentralen Differenzen, 72 bei Horn. Lücke und benötigte Nachbarn bleiben NaN. |
| Nordrampe, fehlende Stützzelle am Rand und 1×9-Quelle | Nordrampe ohne Lücke auch am Rand 45°. Ohne ausreichende Stütze NaN. |
| Band 0 konstant, Band 1 Rohwert Spalte mit Scale 2 und Offset 10, Zellbreite 2 m | Standard und `--band 0` ergeben 0°, `--band 1` ergibt 45°. Einheit `ft` oder eine Lücke nur in Band 0 beeinflussen Band 1 nicht. |
| Zwei Bänder, Index −1 oder 2, doppelte Angabe `--band 0 --band 1`, Kurzform oder Unterstrich im Optionsnamen | Verständlicher Fehler, keine Ausgabe. |

Die [T0-Prüffälle](#t0-prüffälle) für Skalierung, grossen Höhenoffset,
Einzelzelle und Kachelnaht auf die neuen Verfahren übertragen. Für jedes
Produkt Java-Fenster, geschriebene Datei und CLI-Ausschnitt vergleichen.

### 6. Unabhängige Abnahme von T1

1. Die [gemeinsame Abnahme](#gemeinsame-abnahme) mit JDK 25 und einem
   externen Java-21-Aufrufer durchführen. Für Normalen zusätzlich Länge,
   positive Aufwärtskomponente und die drei Bandbeschreibungen nach dem
   erneuten Öffnen mit GDAL prüfen. Das [Rezept zur Hangneigung](recipes/morphometry/slope.adoc)
   um einen Methodenvergleich und ein Beispiel zur Bandwahl mit
   Randberechnung erweitern. Ordne die neuen Rezepte unter
   Morphometrie nach Hangrichtung und Normalen, Krümmung und lokalen
   Höhenunterschieden. Zeige bei TPI dieselbe Fläche mit zwei Radien.
2. Den [Referenzlauf](../src/test/reference/verify.py) auf unskalierten
   metrischen DEMs um [gdaldem](https://gdal.org/en/stable/programs/gdaldem.html)
   für `slope` und `aspect` mit `-alg ZevenbergenThorne` und `-alg Horn`,
   `slope -p`, `TRI` mit `-alg Riley` und `-alg Wilson` sowie Standard-`TPI`
   erweitern. Die strenge Variante ohne Randinterpolation und bei
   mehreren Bändern das entsprechende Band vergleichen. Nur im
   Referenzskript für [GDAL](https://gdal.org/en/stable/programs/gdaldem.html)
   zum Terrain-Index 1 addieren. Für Faktor 2 zusätzlich
   ein DEM mit verdoppelten Höhen als unabhängige Referenz verwenden.
   Für gut konditionierte Testfälle mit ganzzahligen Höhenunterschieden
   bis 8 m wegen Float32-Rundung 10⁻⁵ Grad für Neigung, 5 × 10⁻⁵ Grad
   für Exposition bis 360° und 10⁻⁵ m für TRI und TPI zulassen.
   Für Prozentwerte bis 200 % höchstens 2 × 10⁻⁵ Prozentpunkte zulassen.
3. Den Randfall separat prüfen. Im Vorversuch mit GDAL 3.13.3
   (`DEMProcessing`, `computeEdges=True`, Zevenbergen–Thorne, Skalierung 1)
   ergab die 9×9-Ost-Rampe oben links 26,56505° und am linken Rand
   bei (0, 4) 45°. Bei der Lücke (3, 3) blieben 80 Zellen gültig,
   darunter (4, 3) mit 26,56505°. Terrain behält dort NaN. Diese
   Definitionsunterschiede gezielt belegen.
4. Zwei Vorversuche mit `gdaldem` 3.13.3 auf 9×9-GeoTIFFs (EPSG:2056,
   Float64, Mitte bei Spalte und Zeile 4) als eigene Gegenproben behalten.
   Auf der 2 m × 1 m-Rampe ergab `aspect` für beide Methoden 296,56506°,
   entsprechend der Rechnung in Pixelkoordinaten. Terrain muss 315°
   liefern. Den direkten Winkelvergleich mit GDAL auf quadratischen
   Zellen durchführen. Im Fall `E = 4`, `W = −2` ergab `roughness`
   6 m, die Spannweite. Terrain muss 4 m liefern. An der isolierten
   8-m-Spitze stimmen beide Definitionen überein. Diese Unterschiede und
   die [T0-Lückenregel](implementation-log.md#gdal-vergleich) einzeln
   prüfen und bei der Abnahme protokollieren.

## T2.1 – Schummerung und lokales Relief

**Umgesetzt** — [Abnahme](implementation-log.md#t21--schummerung-und-lokales-relief),
[Java-API](../src/main/java/ch/so/agi/terrain/relief/Relief.java) und
[bebilderte Rezepte](recipes/relief/relief.adoc).

Vier numerische Verfahren unter `terrain relief`. Die
Einzelschummerung liefert die Beleuchtung einer Fläche, `multi-hillshade`
bewahrt jede Lichtrichtung als Band, `mean-hillshade` fasst sie zu einem
gewichteten Mittel zusammen. Das Simple Local Relief Model (`slrm`) zeigt
kleine Höhenabweichungen in Metern. T2.2 verwendet die Einzelschummerung
für VAT. Schlagschatten, Himmelsbeleuchtung, PCA, Farbrampen, Streckung
und Byte-Ausgabe gehören nicht zu T2.1.

### 1. Bestand und Migration

Geprüft an [terrainvis 1869a98](https://github.com/edigonzales/terrainvis/tree/1869a9892fa5512038cd0e3e4a2706c2f4a09359).
`RvtCommands` übergibt `RvtParameters` und `-e` an `RvtRunConfig`.
`RvtDefaults.requiredBufferPixels` fordert eine Zelle bzw. den SLRM-Radius.
`RvtPipeline.executeTile` liest das gepufferte Fenster und ruft
`RvtRenderer.renderTile` auf. Für Vergleiche dessen Float32-Ergebnis vor
`normalizeForByte` abgreifen.

| Bisher in `terrainvis rvt` | Entscheidung für T2.1 |
|---|---|
| `hillshade --sun-azimuth 315 --sun-elevation 35 -e 1` | Winkel und Vorgaben übernehmen. `--z-factor` wie in T1. Die alte Eingabe 360° durch 0° ersetzen. |
| `multi-hillshade --directions 4 --sun-elevation 35` | Vier Bänder ab Nord im Uhrzeigersinn. Der alte End-to-End-Test prüft nur die Bandzahl. Neu auch Richtung, Werte, Metadaten und Gültigkeit prüfen. |
| `slopeAspect` speichert Winkel in Float32, ersetzt fehlende Nachbarn durch die Mitte und Nord-Süd-Differenz null durch einen kleinen Wert | Direkt mit der T1-Normalen in Float64 rechnen. Die [Randregeln aus T1](#bandwahl-und-randregeln) gelten auch für Schummerungen. |
| `slrm --radius-cells 20` | Quadrat mit Zentrum, bei 0,5 m Rasterweite `--radius 10`, bei 2 m `--radius 40`. Bei rechteckigen Zellen lässt sich ein Pixelquadrat im Allgemeinen nicht durch ein metrisches Quadrat nachbilden. |
| `IntegralStats.mean` verkleinert das Fenster am Rand und überspringt NaN. `slrm` ignoriert `-e`. | Alle gewählten Zellen müssen gültig sein. Fehlende Stützung ergibt NaN. Kein Z-Faktor für die Höhendifferenz. |
| `--bbox`, `--output-data-type uint8` und feste Streckung auf 0…1 bzw. −2…2 m | `--bounds` oder `--window` wie in T1. Auch SLRM-Werte ausserhalb von ±2 m unverändert ausgeben. |

### 2. Öffentliche Parameter

Alle Aufrufe verwenden `terrain relief <Verfahren> <DEM> <Ziel> [Optionen]`.
Gemeinsame Optionen mit `RasterCli` aus `raster-java@7789c33` und
[TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
abgeglichen. Alle Zahlen müssen endlich sein. Winkel in Grad, Azimute
im Uhrzeigersinn ab Gitternord zur Lichtquelle. Listen als ein
kommagetrenntes Argument mit Dezimalpunkt, in Eingabereihenfolge.

| Verfahren | Java / CLI | Werte und Wirkung | Vorgabe |
|---|---|---|---|
| Alle | `ElevationBand` / `--band` | Index des Höhenbands ab 0 | 0 |
| Alle | `Window` / `--window` oder `--bounds` | Pixelfenster oder Quellkoordinaten wie T1. Nur Ausgabe begrenzen. | Java verlangt ein Fenster, CLI ganze Quelle |
| Drei Schummerungen | `method` / `--method` | `zevenbergen-thorne` oder `horn` | `zevenbergen-thorne` |
| Drei Schummerungen | `zFactor` / `--z-factor` | Überhöhung > 0, einmal auf den metrischen Gradienten anwenden | 1 |
| Drei Schummerungen | `edges` / `--compute-edges` | Nur den echten Quellrand linear fortsetzen | Streng |
| Drei Schummerungen | `sunElevation` / `--sun-elevation` | 0° am Horizont bis 90° im Zenit, beide eingeschlossen | 35° |
| `hillshade` | `sunAzimuth` / `--sun-azimuth` | Ein Azimut in [0°, 360°) | 315° |
| `multi-hillshade`, `mean-hillshade` | `evenAzimuths(n)` / `--directions` | Positive ganze Zahl, Winkel `360 × i / n` für `i = 0 … n−1` | 16, also 0°, 22,5° … 337,5° |
| Dieselben zwei | `azimuths` / `--azimuths` | Alternativ eine nicht leere Liste verschiedener Winkel in [0°, 360°). Reihenfolge beibehalten. | Gleichverteilung wie oben |
| `mean-hillshade` | `weights` / `--weights` | Je Azimut ein Gewicht ≥ 0, mindestens eines positiv. Reihenfolge wie bei den Azimuten. | Gleich gewichtet |
| `slrm` | `radiusMetres` / `--radius` | Radius in Metern > 0, muss wenigstens einen Nachbarn erreichen | Pflicht |
| `slrm` | `shape` / `--shape` | `square` mit halber Seitenlänge gleich Radius oder `circle` | `square`, bei TPI mit Radius weiterhin `circle` |

`--directions` und `--azimuths` schliessen sich aus. Ohne beide
Optionen beziehen sich explizite Gewichte auf die 16 Vorgaberichtungen.
Die Richtungszahl ist auf 65 535 beschränkt, beim Stapel zusätzlich
auf höchstens 4095 Float64-Bänder pro 256 × 256-Kachel vor Kompression.
Ein einzelner Listeneintrag ist zulässig und muss dieselbe Intensität wie `hillshade`
liefern. Im Zenit hat die Richtung keinen Einfluss. Keine implizite
Sortierung, Winkelmodulo, Zusammenlegung oder Ergänzung von Gewichten.

### 3. Java-API und Reihenfolge der Änderungen

`ch.so.agi.terrain.relief.Relief` erhält vier benannte Methoden mit
`RasterSamples` als Ergebnis und jeweils ein `write…` mit abschliessendem
`Path target`. Alle werfen `IOException` wie in T1. Als erstes Argument
`RasterSource` für Band 0 oder `Morphometry.ElevationBand` akzeptieren.
`GradientMethod`, `Edges` und `Shape` aus `Morphometry` weiterverwenden.

```java
Relief.hillshade(dem, window);
Relief.multiHillshade(dem, window);
Relief.meanHillshade(dem, window);
Relief.slrm(dem, window, 10.0);

var light = new Relief.HillshadeOptions(30, GradientMethod.HORN, 1.5, Edges.EXTRAPOLATE);
var band = new ElevationBand(dem, 1);
var angles = List.of(270.0, 90.0);
Relief.writeHillshade(band, window, 315.0, light, target);
Relief.multiHillshade(band, window, Relief.evenAzimuths(4), light);
Relief.meanHillshade(band, window, angles, List.of(3.0, 1.0), light);
Relief.slrm(band, window, 10.0, Shape.CIRCLE);
```

Bündle nur Sonnenhöhe, Methode, Überhöhung und Randregel in
`HillshadeOptions.DEFAULT`. Azimut bzw. `List<Double>` mit Richtungen
separat übergeben. Für das Mittel einen Aufruf mit Richtungen und Optionen
ohne explizite Gewichte anbieten. Die CLI übernimmt dieselben Vorgaben
und nutzt `evenAzimuths`. Listen vor der Berechnung prüfen und kopieren.

1. Die 47 bisherigen Tests mit `./gradlew check` als Ausgangspunkt
   sichern. `Terrain` und `Operation` sind paketprivat. Damit beide
   Fachpakete denselben Rechenkern nutzen, die beiden Klassen nach
   `ch.so.agi.terrain.internal` verschieben. `Terrain` und `Tile`
   paketprivat lassen. `Operation` als interne Klasse mit privatem
   Konstruktor, benannten Fabrikmethoden, `compute(dem, window)` und
   `write(dem, window, target)` verwenden. Die gemeinsame Prüfung
   positiver Werte aus `Morphometry.requirePositive` mitnehmen.
   Öffentliche T1-Signaturen bewahren. T1 vor den neuen Verfahren erneut
   prüfen.
2. In `Operation.derivative` die vorhandene Berechnung der Normalen
   gemeinsam nutzen. Lichtvektoren einmal je Auftrag vorberechnen.
   Zuerst eine Richtung samt Datei und CLI durchgängig fertigstellen.
   Keine Zwischenraster für Neigung, Exposition oder Normalen erzeugen.
3. Anschliessend Bandstapel und Mittel mit derselben Berechnung
   ergänzen. Pro Zelle eine Normale, pro Richtung ein Skalarprodukt.
   Beim Mittel nur eine laufende Summe halten. Beim Stapel direkt in
   das verschachtelte Zielarray schreiben. Keine erneute DEM-Lektüre
   je Richtung. Bandzahl, Arraylänge und Kachelgrösse vor der Allokation
   gegen die Java- und RasterWriter-Grenzen prüfen, auch vor dem
   Erzeugen einer grossen Richtungsliste.
4. SLRM mit `Operation.meanDifference` und `Terrain.padding` umsetzen.
   Die bestehende Summe der Höhendifferenzen nutzen. Für SLRM ändert
   sich der Divisor, für TPI bleiben auch die bisherigen Vorgaben
   erhalten. Zunächst keine zweite Mittelwertberechnung mit Integralbildern.
5. In `TerrainCli` die Befehle nach Fachgebiet zuordnen. Öffnen,
   Bandauswahl, Fensterauswahl und Fehlerausgabe einmal behalten.
   Globale Hilfe, `terrain relief --help` und Verfahrenshilfe prüfen.
   Die bisherigen `morphometry`-Aufrufe bleiben unverändert.

### 4. Berechnung und Ausgabe

Die [T1-Normale](#2-neigung-exposition-und-normale) zeigt nach oben
und hat die Komponenten Ost, Nord, Aufwärts. `a` und `h` bezeichnen
Azimut und Sonnenhöhe im Bogenmass. Negative Skalarprodukte bedeuten
eine abgewandte Fläche mit gültiger Intensität 0.

```text
L(a,h) = (sin(a) cos(h), cos(a) cos(h), sin(h))
I(a,h) = clamp(dot(N, L(a,h)), 0, 1)
M      = Σ wᵢ I(aᵢ,h) / Σ wᵢ
```

Erst je Richtung auf [0, 1] begrenzen, dann mitteln. Für grosse endliche
Gewichte vor der Summation alle durch das Maximum teilen. Auch das Mittel
gegen Rundungsfehler auf [0, 1] begrenzen. Die Gewichtung ist räumlich
konstant. `gdaldem hillshade -multidirectional` verwendet ein anderes
Verfahren und dient nicht als Sollwert für `mean-hillshade`.

Für SLRM die [metrische Nachbarschaft von TPI](#4-höhenunterschiede-und-suchradius)
verwenden. Bei `n` Nachbarn, Zentralhöhe `C` und Höhen `zᵢ` gilt

```text
SLRM = C − (C + Σ zᵢ) / (n + 1) = Σ (C − zᵢ) / (n + 1)
TPI  = Σ (C − zᵢ) / n
```

Nur Zellzentren innerhalb der gewählten Form einschliesslich ihrer
Grenze berücksichtigen. Keine Renormierung bei Lücken. Bei ungültigem
Zentrum oder fehlenden benötigten Werten in allen Bändern NaN schreiben.
Horizontales Grid, Pixelkonvention, NaN-NoData, Zielschutz und
Float64-Ausgabe wie in T1.

| Verfahren | Bänder und Beschreibung | Einheit |
|---|---|---|
| `hillshade` | Ein Band `hillshade` | `1` |
| `multi-hillshade` | Je Richtung `hillshade_az_<Grad>`, z. B. `hillshade_az_0`, `hillshade_az_22.5`. Dezimalpunkt, keine localeabhängige Rundung, keine überflüssigen Endnullen. | `1` |
| `mean-hillshade` | Ein Band `mean_hillshade` | `1` |
| `slrm` | Ein Band `slrm`, positiv über dem Trend und negativ darunter | `m` |

Im Stapel ist `i` der nullbasierte Bandindex. Wert an lokaler Spalte `x`
und Zeile `y` über `(y × Breite + x) × Bandanzahl + i` lesen. Auch bei
drei oder vier Richtungen numerische Bänder ohne RGB- oder Alpharolle
schreiben.

```sh
terrain relief hillshade dem.tif shade.tif
terrain relief hillshade stack.tif east.tif --band 1 --sun-azimuth 90 --sun-elevation 30 --method horn --z-factor 1.5 --compute-edges
terrain relief multi-hillshade dem.tif four.tif --directions 4 --sun-elevation 30
terrain relief mean-hillshade dem.tif mean.tif --azimuths 270,90 --weights 3,1 --sun-elevation 30
terrain relief slrm dem.tif local.tif --radius 10
terrain relief slrm dem.tif circle.tif --radius 5 --shape circle --window 30,30,40,40
```

### 5. T2.1-Prüffälle

`ReliefTest` für analytische Werte und `TerrainCliTest` für Ausgabedateien
und Parameter erweitern. Alle kleinen Sollfälle mit 10⁻¹² absoluter
Toleranz für Float64-Rechnung und trigonometrische Rundung prüfen.
Gültigkeit, Bandfolge und Grid exakt vergleichen. Ohne weitere Angaben
beträgt die Zellweite 1 m. `x` und `y` wachsen nach Osten und Norden.

| Eingabe im Inneren | Erwartung |
|---|---|
| Horizontale Fläche, Höhe der Sonne 0°, 30°, 90° | 0, 0,5 und 1 für jeden Azimut, auch bei undefinierter Exposition. SLRM null. |
| `z = x`, Azimut 315°, Höhe 35° | Standardaufruf 0,815155809817135. Bei 90° Sonnenhöhe 1/√2. |
| `z = x`, Höhe 30°, vier Richtungen | Nord, Ost, Süd, West ergeben `[1/(2√2), 0, 1/(2√2), cos(15°)]`. Ungewichtetes Mittel 0,418258151868904. |
| Dieselbe Rampe, Liste 270°, 90°, Gewichte 3 und 1 | Erst West, dann Ost. Mittel 0,724444369716801. Mit 6 und 2 identisch. Mit 0 und 1 gültige Null. |
| `z = y`, Sonne aus Süden auf 45° | 1, aus Norden auf 45° null. Die Zeilenrichtung muss stimmen. |
| Nur NE auf 8 m, Sonne im Zenit | Zentral 1, Horn 1/√3. Mit Horn und Faktor 2 ergibt sich 1/3. |
| 2 m × 1 m, Rohwert Spalte, Scale 2, Offset 10 | Wie `z = x`. Faktor 2 und Zenit ergeben 1/√5. |
| Mitte 9 m, sonst null, Radius 1 m | Quadrat 8 m, Kreis 7,2 m, TPI jeweils 9 m. Negierte Höhen kehren das Vorzeichen um. Mit 10⁸ m Höhenoffset wiederholen. |
| 2 m × 1 m, nur Ost auf 6 m | SLRM im Kreis bei 1,99 m null, bei 2 m −6/7 m. |
| Ost-Rampe 9 × 9, Lücke in (3, 3) | Bei strenger Schummerung je Band 44 gültige Zellen, Horn 40. Mit Randoption 76 bzw. 72. SLRM bei 1 m mit Quadrat 40, mit Kreis 44. |

- Für jede Option Vorgabe gegen expliziten Wert und einen wirksamen
  Alternativwert prüfen. Jede Stapelschicht mit ihrer Einzelschummerung
  vergleichen. Das Mittel unabhängig aus dem gelesenen Stapel berechnen.
  Auch 16 Richtungen, nicht sortierte Bruchteile eines Grades und die
  Gewichte `Double.MAX_VALUE` paarweise prüfen.
- Sentinel, NaN und Maske einzeln testen. Eine fehlende Diagonale darf
  zentrale Differenzen und einen Kreis mit 1 m Radius auf dem 1-m-Grid
  nicht verändern. Teste die fehlende Stützzelle am echten Quellrand.
  Mit `--compute-edges` muss eine vollständige Rampe bis in die Ecken
  denselben Wert liefern.
- Bei allen vier Verfahren das zweite Band einer Mehrbandquelle über
  `--band 1` wählen. Wie in T1 die Gesamtdatei mit Java-Fenstern,
  `--bounds` und `--window` vergleichen. 515 × 259 Zellen, Ausschnitt
  `3,1,511,258`, Hindernis und Lücke an der 256er-Naht. Für SLRM
  zusätzlich ein kleines nahtüberschreitendes Fenster mit Radius 20 m
  prüfen. Einzelzelle und anders aufgeteilte Fenster mitprüfen.
- Die CLI muss negative oder nicht endliche Winkel, Azimut
  360°, Sonnenhöhe > 90°, Faktor ≤ 0, leere oder doppelte Azimute,
  `--directions 0`, gleichzeitig Anzahl und Liste, falsche Gewichtszahl,
  negative Gewichte oder Gewichtssumme null, nicht endliche
  Zahlen und unzulässige Optionen ablehnen. Insbesondere `multi-hillshade --weights`,
  `hillshade --unit` und `slrm` ohne Radius, mit zu kleinem Radius,
  `--compute-edges` oder `--z-factor` testen. Auch alte Schreibweisen
  `-e` und `--radius-cells` ablehnen. Exit-Code 1, stderr, Ziel unverändert.

### 6. Referenzen und Vorversuche für T2.1

Vorversuche vom 20. Dezember 2026 unter macOS ARM64. Die Ergebnisse
der anschliessenden [Abnahme](implementation-log.md#t21--schummerung-und-lokales-relief)
bestätigen die folgenden Vergleichsregeln. Der [Referenzlauf](../src/test/reference/verify.py)
lädt RVT-Py nur mit `--relief`, damit der GDAL-Lauf unabhängig bleibt.

1. **Vorgänger.** `RvtRenderer.renderTile` aus `1869a98` wurde direkt
   mit Java 21, GeoTools 35.2 und CRS-Platzhalter auf 41 × 41 Zellen
   mit 1 m Auflösung ausgeführt. Für `100 + Spalte` ergab die
   Standardschummerung in der Mitte 0,8151558, am Westrand 0,772061.
   Terrain soll dort streng NaN und mit Randoption den Innenwert
   liefern. Bei einer isolierten 9-m-Spitze war SLRM mit Radius 1
   gleich 8 m, mit fehlendem Westnachbarn 7,875 m. Terrain soll im
   zweiten Fall NaN liefern. Für vollständige Innenfenster mit den
   unten begründeten Float32-Toleranzen vergleichen.
2. **GDAL 3.13.3.** [gdaldem hillshade](https://gdal.org/en/stable/programs/gdaldem.html)
   mit `-alg Horn` und `-alg ZevenbergenThorne`, `-az 315 -alt 35 -s 1 -z 1`
   ohne Randnäherung und mit passendem Band ausführen. Byte 0 ist NoData.
   Für gültige Zellen `abs(Byte − (1 + 254 × I)) ≤ 0,5001` prüfen.
   Das entspricht einem halben Quantisierungsschritt plus Rechenreserve.
   Keine PNGs vergleichen. Die Ost-Rampe ergibt 208, die horizontale
   Fläche bei 30° Sonnenhöhe 128, die abgewandte Ostbeleuchtung der
   Rampe 1. Lücken separat gemäss [T0](implementation-log.md#gdal-vergleich)
   abgleichen.
3. **[RVT-Py 2.2.1](https://pypi.org/project/rvt-py/2.2.1/).**
   [`rvt.vis`](https://rvt-py.readthedocs.io/en/latest/rvt.vis.html)
   mit zentralen Differenzen, Faktor 1 und gleichen Winkeln verwenden.
   `hillshade` und `multi_hillshade` auf vollständigen Innenzellen mit
   10⁻⁶ absolut vergleichen. Das deckt die Rundung von Neigung und
   Exposition auf Float32-Radiant ab. Auf dem
   [Solothurner Ausschnitt](../examples/fixtures/README.md) von
   ©swisstopo (290 × 242) ergab `multi_hillshade` bei vier Richtungen
   und 30° ein Array `(4, 240, 288)`. In dieser Version entspricht
   `[i, 0, 0]` der Quellzelle (1, 1). Form vor dem Vergleich prüfen,
   jedes Band zusätzlich gegen `hillshade` desselben Azimuts testen.
   Terrain behält die volle Ausgabegrösse.
4. **SLRM.** Für `rvt.vis.slrm` auf demselben 0,5-m-Grid `radius_cell=20`
   gegen `--radius 10 --shape square` prüfen. Nur die 250 × 202
   vollständigen Innenzellen vergleichen. Bei Höhen von 439 bis 455 m
   entspricht ein Float32-Schritt rund 3,05 × 10⁻⁵ m. Für das gerundete
   Mittel und die Differenz 4 × 10⁻⁵ m zulassen. Die Quellgrenze
   separat zeigen. Bei der 41 × 41-Ost-Rampe ergab der westliche
   Rand mit Radius 20 in `terrainvis` −10 m durch Kürzen, bei RVT-Py
   −5,121948 m durch Randwiederholung. Terrain bleibt dort bei NaN.
   Kreise und rechteckige Zellen mit direkten analytischen Summen prüfen.

Zur Gegenprobe auf dem Solothurner Ausschnitt wurden die vorhandenen
T1-Normalen mit NumPy beleuchtet und der 41 × 41-Mittelwert direkt in
Float64 berechnet. Kein GDAL-Wert der 69 120 Innenzellen je Methode
wich um mehr als ein halbes Byte ab. Gegen RVT-Py betrugen die maximalen
Differenzen 9,02 × 10⁻⁸ für 315°/35°, 1,11 × 10⁻⁷ für vier Richtungen
bei 30° und 1,53 × 10⁻⁵ m für SLRM. Bei der Umsetzung je Vergleich
auch Position des Maximums, Gültigkeitsunterschiede und Zahl der
Toleranzüberschreitungen im [Etappenprotokoll](implementation-log.md) festhalten.

### 7. Handbuch und Abschluss

Im englischen Biblios-Handbuch `Relief` als eigenes Fachgebiet mit
Referenz und gegenseitig verlinkten Rezepten ergänzen. Je Rezept das
ausführbare Java-Beispiel aus `examples/relief/` einbinden, den CLI-Aufruf,
den Datenursprung und einen überprüfbaren Zellwert angeben.

| Rezept | Abbildung und Kontrolle |
|---|---|
| Einfallsrichtung verstehen | Synthetischer Hügel aus T1 mit 315° und 135° bei 35° Sonnenhöhe. Am Gipfel beide Male `sin(35°)`. |
| Richtungen getrennt lesen | Solothurn, vier Bänder bei 30°. Ost und West aus Band 1 und 3 auf derselben Skala zeigen. |
| Lichtrichtungen gewichten | Dieselben Richtungen wie im Stapel. Gleichgewichtung mit `0,1,0,3` vergleichen und an einer Zelle aus den vier Bandwerten nachrechnen. |
| Lokales Relief nach Massstab | Solothurn, quadratische Radien 5 und 10 m auf gemeinsamer symmetrischer Meterskala. Bei 10 m ergibt (145, 121) rund +0,73955 m. |

Den [Bildgenerator](../examples/DocImages.java) um `docs/images/relief/`
ergänzen. `./gradlew docImages` erzeugt weiterhin alle Bilder in einem
Lauf. Zwei Läufe per SHA-256 vergleichen. Schummerungen auf einer
festen Skala von 0 bis 1 zeigen, NaN optisch von gültiger Null trennen.
Die [gemeinsame Abnahme](#gemeinsame-abnahme) einschliesslich
`./gradlew clean check installDist javadoc docImages` durchführen.
Die externen Java-21- und CLI-Beispiele ausführen und das
[lokale Handbuch](../README.md#handbuch) prüfen.
README, Javadoc, Hilfe, Handbuch, Etappenprotokoll und Roadmap abgleichen.

## T2.2 – Archäologische Reliefdarstellungen

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| SVF und Openness | Radius in m, Anzahl Richtungen, Rauschstufe 0–3 | Radius erforderlich, 16 Richtungen, Stufe 0. Altfall 10 Pixel bei bekannter Auflösung prüfen. |
| ASVF | Zusätzlich Vorzugsrichtung [0°, 360°) und Anisotropiestufe 1 oder 2 | 315° und Stufe 1 |
| VAT | `--preset general`, `flat` oder `combined`, Anteil `general` in Prozent | `combined`, 50 %. Anteil 0–100 nur für `combined`. |
| Simple Red Relief | Einzelkomponenten separat berechenbar | Rezept und feste Werte vor Übernahme belegen. |

Für VAT die wirksamen Werte beider Presets tabellarisch ausweisen,
einschliesslich Einheiten und Zwischenstufen. Eigene Kombinationen über
die Einzelverfahren ermöglichen. Geänderte Vorgaben gegenüber terrainvis
an denselben Eingaben mit RVT-Py vergleichen.

1. `svf`, `asvf`, `positive-openness` und `negative-openness` aus den
   Richtungswinkeln ableiten. Richtungszahl, Distanz, Rauschfilter und
   anisotrope Gewichtung angeben. Negative Openness am invertierten
   Höhenmodell prüfen. Ohne verwertbare Richtung ist das Ergebnis NoData.
   Bei teilweise fehlenden Richtungen die verwendete Regel ausweisen.
2. VAT aus Neigung, Hillshade, SVF und positiver Openness zusammensetzen.
   Für `general` und `flat` zuerst Azimute, Sonnenhöhen, Radien, Streckungen,
   Reihenfolge und Deckkraft aus `RvtDefaults` und `vatSingle` gegen RVT-Py
   prüfen. `combined` mischt beide Resultate mit einstellbarem Gewicht.
   CVAT und `combined` erst nach Prüfung des Rezepts gleichsetzen.
3. Simple Red Relief als eigenes, nachvollziehbares Rezept liefern.
   Komponenten, Wertebereiche und Farbumsetzung mit einer benannten
   Referenz festlegen. Keine allgemeine Stil-Engine für ein einzelnes Rezept.

**Abnahme.** Auf der ungestörten Ebene im Inneren gelten SVF 1 und
Openness 90°. Prüfe Graben, Wall, invertierte Fläche und isolierte Zelle.
Vergleiche die vier VAT-Komponenten und beide Presets getrennt. 0 %, 50 %
und 100 % Anteil `general` ergeben `flat`, das Mittel und `general`.
Prüfe das Endbild zusätzlich an einem festen swissALTI3D-Ausschnitt.
Dokumentiere numerische Unterschiede zu RVT-Py und sichtbare Artefakte.

## T2.3 – Ambient Occlusion

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Beide Methoden | `--method raytracing` oder `horizon`, Suchradius in m | Raytracing, Radius > 0 erforderlich. Lesepuffer intern ableiten. |
| Raytracing | Strahlenzahl > 0, Reflexionen ≥ 0 | Zunächst reines Himmelslicht ohne Reflexionen. Strahlzahl anhand von Fehler und Laufzeit festlegen. |
| Horizont | Anzahl Richtungen > 0 | Auflösung gegen Raytracing prüfen. Strahlen- und Reflexionsoptionen ablehnen. |

- `terrain relief ambient-occlusion` bietet Raytracing und die
  Horizontnäherung als getrennt benannte Methoden an. Definiere den
  Ausgabewert eindeutig. Im bisherigen reinen Himmelslicht bedeutet 1
  freie Sicht. Zusätzliche Lichtquellen können Werte über 1 erzeugen.
- Prüfe die BVH für Säulen, Schattenstrahlen, Reflexionen und Eigenkontakte.
  Die alte Unterkante bei z = 0 erfordert einen Test mit negativen Höhen.
  Verwende stabile Quellkoordinaten und Strahlindex für die Stichprobe.
  Prüfe auch Strahlzahlen unter 16 und ohne ganzzahlige Teilung durch 16.
- Lege die Suchweite fachlich fest. Im Altcode begrenzen gepufferte
  Kacheln die Strahlen, beim Horizont ohne Radius beeinflusst die
  Fenstergrösse die Suche. Trenne den Radius in Metern vom Lesepuffer.
  Richte Pyramidenstufen am Quellgrid aus. Die Näherung unterstützt
  zunächst nur den Fall ohne Reflexionen.

**Abnahme.** Vergleiche kleine Szenen mit einem direkten Test aller
Säulen ohne BVH. Prüfe freie Ebene, Einzelhindernis, Häuserschlucht,
konstante Höhenverschiebung und Hindernis knapp innerhalb und ausserhalb
des Radius. Wiederhole den Fenstervergleich aus der Bestandsanalyse.
Miss bei gleicher Reichweite Fehler und Zeit der Horizontnäherung
gegenüber Raytracing auf einem festen Ausschnitt aus swissSURFACE3D Raster.

## T2.4 – Weitere Reliefverfahren

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| `sky-illumination` | Himmelsmodell, Richtungszahl, Schlagschatten mit Azimut, Höhe und Reichweite in m | Bedeckt, 32 Richtungen, Schatten aus. Schattenparameter nur bei aktiviertem Schatten. |
| `local-dominance` | Beobachterhöhe, Suchintervall und Schritt in m, Winkelschritt in Grad | 1,7 m und 15° wie in terrainvis. Höhe und Schritte positiv. |
| `msrm` und `mstp` | Strukturbereich in m und Skalierungsfaktor bzw. Radien je Skala in m | Aufsteigende Skalen, Minimum, Maximum und Schritt je Bereich dokumentieren. Farbgebung getrennt. |

- `sky-illumination` mit gleichförmigem und bedecktem Himmel sowie optionalem
  Schlagschatten prüfen. Normiere mit einem fachlich definierten Bezugswert.
  Falls ein Rezept eine Statistik über die gesamte Ausgabe verlangt,
  ermittle sie einmal über den definierten Ausschnitt.
- `local-dominance` mit Beobachterhöhe und Suchdistanzen in konsistenten
  Einheiten liefern. Beim alten Verfahren stehen Pixelradien und Höhenwerte
  in derselben Formel. Prüfe die Wirkung unterschiedlicher Auflösungen.
  Bei Beobachterhöhe null wird der alte Nenner null. Lehne diesen Fall
  für die bisherige Formel ab.
- `msrm` und `mstp` übernehmen. Leite den Puffer aus den tatsächlich
  besuchten Radien aller Skalen ab. Trenne die signierten Abweichungen
  vom MSTP-Farbbild mit breiter, mittlerer und lokaler Skala in R, G und B.
  Prüfe e4MSTP als eigenständige Erweiterung am selben Beispiel.

**Abnahme.** Wiederhole den Test für bedeckten Himmel mit mehreren
Kachelgrössen. Vergleiche lokale Statistiken mit direkt summierten
Fenstern, auch bei grossem Höhenoffset und kleinem Relief. Prüfe eine
schmale und eine breite Struktur bei 0,5 m und 2 m Auflösung. Vergleiche
mit RVT-Py bei übereinstimmenden Verfahren. Erweiterte prismatische
Openness und PCA-Multi-Hillshade bleiben mögliche spätere Ergänzungen.

## T2.5 – Raster-Integration, grosse Daten und Distribution

| Bereich | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Ausgabe | `--cog`, `--format`, `--compression`, `--tile Breite,Höhe`, `--nodata` und `--overview` | Schreiboptionen wie in Raster Java, soweit für das jeweilige Ergebnis zulässig. |
| Verarbeitung | `--threads` bei nachgewiesenem Nutzen | Serielle Referenz erhalten. Kachelgrösse und Threadzahl dürfen die Geländegrössen nicht verändern. |

Diese Etappe liefert den Terrain-Anwendungsfall für
[R10 in Raster Java](https://github.com/edigonzales/raster-java/blob/b33806cc31a166cb126abc96a8e27e1ea15164f6/docs/roadmap.md#reihenfolge).
Die bisherigen Versuche mit überlappenden Fenstern und Alignment decken
noch keinen vollständigen Terrain-Lauf ab.

1. Lokale und HTTP(S)-Eingaben, einzelne GeoTIFFs, BigTIFF und COG über
   Raster Java prüfen. Nötige Schreiboptionen für Kompression, Kachelgrösse,
   NoData und Overviews zugänglich machen. Prüfe Kacheldateien am bisherigen
   Arbeitsablauf. Überspringe vollständig ungültige Kerne nur bei separaten
   Kacheldateien. Ein Wiederanlauf darf keine lückenhafte Einzeldatei freigeben.
2. Am geprüften Stand ist `RasterSource` versiegelt. Der parallele Writer
   nimmt eine solche Quelle an. Der öffentliche Callback `RasterWriter.Tiles`
   läuft seriell und kennt seine Eingabepfade nicht. Teste deshalb
   Quellschutz, begrenzte parallele Vorberechnung und Ressourcenfreigabe.
   Prüfe die dann verfügbare Raster-API erneut. Belege einen allfälligen
   Erweiterungsbedarf mit dem kleinsten externen Java-Aufruf.
3. Ein COG mit Overviews kann die berechneten Werte zweimal anfordern.
   Vergleiche erneute Berechnung mit einer temporären verlustfreien Ablage
   bei Neigung und Raytracing. Miss CPU-Zeit, I/O und Plattenbedarf
   für reale Aufträge. Kein Cache auf Vorrat.
4. Liefere JAR, Quellen, Javadoc und CLI-ZIP. Prüfe mit `./gradlew distZip`,
   einem lokalen Maven-Verbraucher und der entpackten Distribution. Native
   Image und externe Veröffentlichung sind eigene Entscheidungen.

**Abnahme.** Kleiner lokaler HTTP-Range-Server mit Teilabrufen, defekten
Antworten und Abbruch. Vergleiche lokales und entferntes Ergebnis, jede
Overview, Randzellen und Gültigkeitsmasken mit GDAL. Teste einen
Schreibabbruch und die Entfernung temporärer Dateien. Vergleiche eine
serielle und eine parallele Ausführung bei gleichem Ergebnis auf
swissALTI3D und swissSURFACE3D Raster. Dokumentiere Ausschnitt, Auflösung,
JDK, Hardware, Heap, Worker, Warm-up, Wiederholungen, Streuung, Laufzeit,
Zellen pro Sekunde, Spitzen-RSS, übertragene Bytes und temporären Platz.
Zeige an einem Raster grösser als der Heap, dass die lokale Verarbeitung
mit begrenztem Speicher auskommt.

## T3.1 – Geländeveränderung, Abtrag und Auftrag

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Differenz | Reihenfolge alt, neu, `--old-band` und `--new-band` sowie bei fehlenden Angaben expliziter Höhenbezug | Beide Epochen erforderlich. Je DEM Bandwahl wie T1. Widersprüchliche Angaben ablehnen. |
| Abtrag und Auftrag | Unsicherheitsschwelle ≥ 0 m | Standard 0. Nur Beträge oberhalb der Schwelle zählen. Rohdifferenz erhalten. |

- `terrain change difference alt.tif neu.tif delta.tif` liefert
  `neu − alt` in Metern. Prüfe Grid, Auflösung, Pixelkonvention,
  horizontales CRS, Höhenbezug und Einheiten vor der Differenz.
  Unklare Höhenbezüge offenlegen und eine bewusste Festlegung verlangen.
  Ein nötiges Alignment bleibt ein expliziter Schritt in Raster Java.
- Berücksichtige nur gemeinsam gültige Zellen. Gib die rohe Differenz
  getrennt von der Auswertung mit Unsicherheitsschwelle aus. Summiere
  Auftrag und Abtrag als positive Beträge über die horizontale Zellfläche.
  Berichte auch Nettoänderung, ausgewertete und fehlende Fläche.

**Abnahme.** Vier Zellen von je 2 m × 2 m mit Differenzen
`+2, −1, +0,25, NoData` ergeben 9 m³ Auftrag, 4 m³ Abtrag und 5 m³ netto.
Mit einer Schwelle von 0,5 m verbleiben 8 m³ und 4 m³. Die fehlende
Fläche beträgt 4 m². Prüfe die Schwelle selbst, vertauschte Epochen,
ein versetztes Grid und widersprüchliche Höhenbezüge. Vergleiche die
rohe Differenz zusätzlich mit `raster calc`.

## T3.2 – Vermessung

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Profil | Linie, Stationsabstand in m, Interpolation | Linie und positiver Abstand erforderlich. Interpolation an einer Rampe prüfen. |
| Volumen und Fläche | Gebiet, für Volumen zusätzlich Referenzebene | Bezugshöhen in m angeben. Triangulation und Lückenregel festlegen. |
| Höhenlinien | Intervall und Basishöhe in m | Positives Intervall erforderlich, Basishöhe 0 m |

- `measurement` liefert Längs- und Querprofile mit Stationierung und
  dokumentierter Interpolation. Bestimme Geländeoberfläche und Volumen
  über einer Referenzebene. Lege für Flächen die Zerlegung in Dreiecke
  und die Behandlung unvollständiger Zellen fest.
- Höhenlinien mit Intervall und Basishöhe ausgeben. Prüfe die Verbindung
  von Segmenten an Kachelgrenzen und die Behandlung von Sattelpunkten.
  Nutze zunächst einfache Koordinatenfolgen in der API. Eine hypsometrische
  Kurve kann auf der kumulierten Fläche je Höhenklasse aufbauen.

**Abnahme.** Eine Rampe mit Steigung 1 hat über einer horizontalen
Bezugsfläche von 100 m² eine Oberfläche von `100 × √2 m²`. Eine 2 m
höhere horizontale Fläche über demselben Gebiet ergibt 200 m³. Prüfe
Profilstationen, exakte Schnittpunkte der Höhenlinien, Lücken und
Segmente über Kachelgrenzen.

## T4 – Sichtbarkeit

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Horizont und Sichtbarkeit | Beobachterposition, Höhe über DEM in m, Reichweite in m | Beobachter angeben, Höhe ≥ 0, Reichweite > 0. Beim Horizont Azimute angeben. |
| Sichtlinie und Viewshed | Zielhöhe über DEM in m, Erdkrümmung und Refraktionskoeffizient | Zielhöhe 0 m, ebene Geometrie als Standard. Refraktion nur mit Erdkrümmung. |

1. Ein Horizontprofil je Beobachter mit Azimut, Höhenwinkel und Reichweite
   liefern. Für die Sichtlinie Beobachter- und Zielhöhe über dem Raster,
   Abtastung, tangierende Treffer und NoData definieren.
2. `visibility viewshed` berechnet die sichtbaren Zellen. Unterscheide
   sichtbar, verdeckt, unbekannt und ausserhalb der Reichweite. Die
   Horizontnäherung aus T2.3 nur bei belegter Genauigkeit übernehmen.
3. Kumulative Sichtbarkeit als Anzahl sichtbarer Beobachter berechnen.
   Minimale sichtbare Zielhöhe und visuelle Exposition sind Erweiterungen
   für konkrete Planungsfälle.

**Abnahme.** Ein 10 m höheres Hindernis in 10 m horizontaler Distanz
ergibt 45° Höhenwinkel. Prüfe die Sicht diesseits und jenseits eines
Kamms, einen Beobachter ausserhalb der Ausgabekachel und ein unbekanntes
Zwischenstück. Vergleiche mit GRASS GIS bei gleicher Geometrie und
gleichen Annahmen zu Erdkrümmung und Refraktion.

## T5.1 – Senken und Abfluss

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Senken | Auffüllen oder Durchbrechen, maximale Eingriffstiefe in m | Separater Aufruf, keine automatische Änderung vor D8. Grenze ≥ 0. |
| Abfluss | Richtung und Akkumulation separat, Ausgabe als Zellzahl oder Fläche in m² | Zunächst D8, eigene Zelle mitzählen. Bei gleichem Gefälle feste Reihenfolge. |

Hier entsteht erstmals ein Bedarf für eine globale Verarbeitung des
Abflussgebiets. Beginne mit einem nachvollziehbaren Verfahren im Speicher.
Prüfe den Platzbedarf vor der Allokation. Ergänze eine plattenbasierte
Variante erst für eine belegte Grössengrenze.

1. Senken erkennen. Auffüllen und Durchbrechen als getrennte Verfahren
   auf einem neuen Höhenraster anbieten. Offene Ränder, echte Senken,
   NoData und erlaubte Eingriffstiefe festlegen.
2. D8-Richtung nach stärkstem Gefälle mit korrekter Diagonaldistanz
   ermitteln. Richtungscodes, Gleichstände, Ebenen, Auslässe und Senken
   dokumentieren. Zyklen in übergebenen Richtungsrastern erkennen.
3. Beiträge in Abflussreihenfolge akkumulieren. Zellenzahl einschliesslich
   der eigenen Zelle und Einzugsfläche unterscheiden. Für eine BBOX die
   ausserhalb zufliessenden Beiträge erhalten oder die fachliche
   Begrenzung auf ein Teilgebiet explizit ausweisen.

**Abnahme.** Eine isolierte 1 m tiefe Senke mit 4 m² Grundfläche benötigt
4 m³ Füllvolumen. Prüfe dieselbe Senke mit offenem Auslass. Eine Kette
aus fünf Zellen über drei Kacheln liefert am Ende 5. Zwei je zwei Zellen
lange Äste mit gemeinsamem Auslass liefern ebenfalls 5. Vergleiche mit
WhiteboxTools nach Angleichung der Richtungscodes und Zählweise.

## T5.2 – Einzugsgebiete und Gewässernetz

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Einzugsgebiet | Auslasspunkte und Suchdistanz in m | Standard 0 m, Auslass bleibt am angegebenen Ort. |
| Gewässernetz | Mindestfläche in m² | Positive Schwelle erforderlich, Gleichheit einschliessen. |
| TWI | Spezifische Einzugsfläche und Neigung mit dokumentierten Einheiten | Eingaberaster erforderlich. Formel und Verhalten bei Neigung null festlegen. |

- Auslasspunkte einem Rasterfeld zuordnen und deren Einzugsgebiet
  abgrenzen. Ein Verschieben auf das Gewässernetz erfordert eine
  explizite Suchdistanz. Gewässer über eine Mindestfläche ableiten.
- Topografischen Nässeindex (TWI) aus spezifischer Einzugsfläche und
  Neigung berechnen. Bezugsbreite, Logarithmus und Umgang mit ebenen
  Zellen dokumentieren. Die Daten erlauben keine Überflutungsprognose.

**Abnahme.** Vergleiche die Fläche des abgegrenzten Gebiets mit der
Akkumulation am Auslass. Prüfe zwei benachbarte Gebiete, einen Auslass am
Rand und den Beginn des Gewässers genau an der Schwelle. Vergleiche TWI
mit einer Handrechnung und vergleichbare Netze mit WhiteboxTools.

## T6.1 – Geomorphons und Geländemassstäbe

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Geomorphons | Suchradius und Nahzone in m, Winkelschwelle in Grad | Radius > 0, Nahzone standardmässig 0 und kleiner als der Radius. Klassenwerte fest. |
| Multiskalenanalyse | Radien in m | Positive, aufsteigende Radien. TPI aus T1 je Massstab verwenden. |

Die Klassifikation verwendet je Richtung den Blick nach oben und unten.
Lege Suchradius, übersprungene Nahzone, Winkelschwelle und Klassenwerte
fest. Liefere zehn fachlich benannte Klassen mit stabilen Codes und
separatem NoData. Nutze mehrere Radien zur gezielten Analyse von
Talböden, Rücken und Kleinformen. Eine Farbpalette bleibt Darstellung.

**Abnahme.** Prüfe Ebene, Gipfel, Senke, Hang, Rücken und Tal auf
synthetischen Flächen. Vergleiche alle zehn Klassen mit GRASS GIS bei
gleichen Parametern. Zeige die Verwechslungen je Klasse und die Wirkung
des Radius auf mindestens zwei unterschiedlich breite Strukturen.

## T6.2 – Erweiterte Hydrologie

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| HAND | Abflussrichtungen und Gewässernetz | Beide Raster erforderlich, zunächst D8. |
| MFD | Mehrfachabfluss als explizite Alternative zu D8 | Gewichtungsformel und etwaige Verteilungsparameter anhand des Referenzverfahrens festlegen. |

- HAND als Höhenunterschied zum entlang des Abflusswegs erreichten
  Gewässerpunkt berechnen. Zunächst das eindeutige D8-Netz verwenden.
- Mehrfachabfluss (MFD) mit normierten Gewichten getrennt ergänzen.
  D-Infinity, Strahler-Ordnung, Fliessweglänge, Senkenspeicher und
  Einbrennen eines Gewässernetzes bleiben bei konkretem Bedarf möglich.

**Abnahme.** Prüfe HAND mit einem räumlich näheren Gewässer im falschen
Einzugsgebiet. Gewässerzellen erhalten 0, unerreichbare Ziele NoData.
Bei MFD müssen sich die Gewichte je abfliessender Zelle zu 1 und die
Beiträge aller Auslässe zur zugeführten Menge summieren.

## T7 – Schatten und Solarenergie

| Verfahren | Wählbar in Java und CLI | Vorgaben und Grenzen |
|---|---|---|
| Schatten | Sonnenazimut und Höhenwinkel in Grad | Beide erforderlich, Winkelkonvention wie T2.1 |
| Sonnenstand und Sonnenscheindauer | Ort, Zeitpunkt bzw. Zeitraum und Zeitschritt | Eindeutige Zeitbasis, Ende nach Beginn, positiver Schritt in Sekunden |
| Einstrahlung | Modell und benötigte physikalische Eingaben | Erst nach Wahl des Modells Wertebereiche und Vorgaben festlegen. |

1. Geometrische Schattenmaske für gegebenen Sonnenazimut und Höhenwinkel
   aus dem Horizont ableiten. Reliefschummerung und Schlagschatten
   getrennt anbieten.
2. Sonnenstand für Ort und Zeitpunkt und daraus die potenzielle
   Sonnenscheindauer für ein Zeitintervall berechnen. Zeitbasis,
   Zeitschritt und Behandlung des Horizontdurchgangs dokumentieren.
3. Direkte und diffuse Einstrahlung erst mit definiertem Strahlungsmodell
   und nachvollziehbaren Eingaben ergänzen. Momentanleistung in W/m² von
   integrierter Energie in Wh/m² trennen. Wetter und Ertragsprognosen für
   konkrete Solaranlagen liegen ausserhalb des Umfangs.

**Abnahme.** Prüfe die Maske mit dem 45°-Hindernis aus T4 bei 44° und 46°.
Vergleiche Sonnenstände mit einer unabhängigen Referenz für dieselben
Zeitpunkte. Prüfe den Tagesverlauf mit halbiertem Zeitschritt sowie die
Summe von direktem und diffusem Anteil auf einer unverschatteten Ebene.
