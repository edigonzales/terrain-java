# Terrain Java – Produktumfang und Etappen

**Stand vom 22. Dezember 2026** — T0, T1, T2.1, T2.2, T2.3, T2.4, T2.5, T3.1, T3.2, T4, T5.1, T5.2, T6.1, T6.2 und T7 sind auf der JVM unter macOS ARM64
[abgenommen](implementation-log.md). Die [Java-API und CLI](../README.md)
umfassen neun morphometrische Verfahren, achtzehn Reliefverfahren,
Höhendifferenz, Volumenbilanz, je vier Verfahren für Vermessung und Sichtbarkeit
sowie zehn Verfahren für [Senken und Abfluss](#t51--senken-und-abfluss),
[Einzugsgebiete, Gewässernetz und Nässeindex](#t52--einzugsgebiete-und-gewässernetz)
sowie [HAND und Mehrfachabfluss](#t62--erweiterte-hydrologie).
[T6.1](#t61--geomorphons-und-geländemassstäbe) ergänzt Geomorphons und TPI für mehrere Radien.
[T7](#t7--schatten-und-solarenergie) ergänzt fünf Verfahren für Sonnenstand,
Schatten, potenzielle Sonnenscheindauer, Strahlungsleistung und Energie.
[T8.0](#t80--konsolidierung) ist für alle 49 Verfahren
[abgenommen](implementation-log.md#t80--konsolidierung).
[T8.1](#t81--erweiterte-archäologische-reliefdarstellungen) ist
[abgenommen](implementation-log.md#t81--erweiterte-archäologische-reliefdarstellungen).
Die CLI umfasst damit 52 Verfahren.
T8.2 bis T8.4 beschreiben den weiteren Ausbau.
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
| [T2.2](#t22--archäologische-reliefdarstellungen) | SVF, ASVF, positive und negative Openness, VAT und Simple Red Relief | T2.1 |
| [T2.3](#t23--ambient-occlusion) | Ambient Occlusion mit Raytracing und Horizontnäherung | T2.2 |
| [T2.4](#t24--weitere-reliefverfahren) | Himmelsbeleuchtung, lokale Dominanz und Mehrskalenrelief | T2.1, T2.2 |
| [T2.5](#t25--raster-integration-grosse-daten-und-distribution) | Grosse Daten, parallele Berechnung, COG und Migrationsabnahme | T0–T2.4 |
| [T3.1](#t31--geländeveränderung-abtrag-und-auftrag) | DEM of Difference, Abtrag und Auftrag | T0 |
| [T3.2](#t32--vermessung) | Profile, Flächen, Volumen und Höhenlinien | T1, T3.1 |
| [T4](#t4--sichtbarkeit) | Horizontprofil, Sichtlinie, einfache und kumulative Sichtbarkeit | T2.2, T2.3, T2.5, T3.2 |
| [T5.1](#t51--senken-und-abfluss) | Senkentiefe, Auffüllen, Durchbrechen, D8-Richtung und Akkumulation | T0, T2.5, T3.2 |
| [T5.2](#t52--einzugsgebiete-und-gewässernetz) | Einzugsgebiete, Gewässernetz und Nässeindex | T1, T5.1 |
| [T6.1](#t61--geomorphons-und-geländemassstäbe) | Geomorphons und Mehrskalenanalyse | T1, T2.2 |
| [T6.2](#t62--erweiterte-hydrologie) | Höhe über dem Gewässer (HAND) und Mehrfachabfluss (MFD) | T5.1, T5.2 |
| [T7](#t7--schatten-und-solarenergie) | Schatten, Sonnenstand, potenzielle Sonnenscheindauer und Einstrahlung | T1, T2.1, T2.4, T4 |
| [T8.0](#t80--konsolidierung) | Java-API und CLI vereinfachen, Parameter, Ausgabe und Dokumentation prüfen | T0–T7 |
| [T8.1](#t81--erweiterte-archäologische-reliefdarstellungen) | e4MSTP, PCA-Multi-Hillshade und Enhanced Prismatic Openness | T8.0, T2.1, T2.2, T2.4 |
| [T8.2](#t82--gewässerlinien-strahler-ordnung-und-fliessweglänge) | Gewässerlinien, Strahler-Ordnung und Fliessweglänge aus D8 | T8.0, T5.1, T5.2 |
| [T8.3](#t83--erweiterte-sichtbarkeit) | Minimale sichtbare Zielhöhe und visuelle Exposition | T8.0, T4 |
| [T8.4](#t84--globale-hydrologie-für-grosse-datenbestände) | D8-Akkumulation mit begrenztem Arbeitsspeicher und temporären Dateien | T8.0, T5.1 |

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
| `ExactTileProcessor`, `CpuBvh`, `RaySampler`, `LightingModel` | Säulengeometrie und Himmelslicht in T2.3 übernehmen. Treffer direkt im Raster suchen, Stichprobe an die Quellzelle binden. |
| `HorizonApproxProcessor` | Diffuse Sichtbarkeit aus den Richtungswinkeln ableiten. Die erste Version verwendet die Originalzellen ohne lokale Maximalhöhenpyramide. |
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
Alle Verfahren der Morphometrie und Reliefdarstellung unterstützen die [gemeinsamen Ausgabeoptionen](output.adoc).

| Bisher | Aufruf in Terrain Java |
|---|---|
| `rvt slope` | `terrain morphometry slope dem.tif slope.tif` |
| `rvt hillshade` | `terrain relief hillshade dem.tif hillshade.tif` |
| `rvt multi-hillshade --directions 4` | `terrain relief multi-hillshade dem.tif four.tif --directions 4` |
| `rvt slrm --radius-cells 20` bei 0,5 m Zellweite | `terrain relief slrm dem.tif local.tif --radius 10` |
| `rvt svf --svf-radius-px 10` bei 0,5 m Zellweite | `terrain relief svf dem.tif sky.tif --radius 5` |
| `rvt vat --terrain combined` | `terrain relief vat dem.tif vat.tif --preset combined` |
| `occlusion exact` | `terrain relief ambient-occlusion dsm.tif ao.tif --method raytracing --radius 10` |
| `occlusion horizon --horizon-radius-m 10` | `terrain relief ambient-occlusion dsm.tif ao.tif --method horizon --radius 10` |

## Gemeinsame Abnahme

Für jede beauftragte Etappe gelten die folgenden Punkte im betroffenen
Umfang. Die Etappen nennen die zusätzlichen fachlichen Nachweise.

- **Parameter.** Ergänze bei der Detailplanung jeder Etappe die noch offenen Werte.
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

**[Umgesetzt und geprüft](implementation-log.md#t22--archäologische-reliefdarstellungen).**
Vier Messgrössen beschreiben den
Horizont einer Zelle. Zwei feste Rezepte machen feines Relief sichtbar.
Alle sechs Verfahren liegen unter `Relief` und `terrain relief`. Für eigene
Kombinationen bleiben Neigung, Schummerung, SLRM und die vier Messgrössen
einzeln abrufbar. Ambient Occlusion ist Teil von T2.3, das Horizontprofil gehört zu T4.

### 1. Bestand und fachliche Entscheidungen

Geprüft an [terrainvis 1869a98](https://github.com/edigonzales/terrainvis/tree/1869a9892fa5512038cd0e3e4a2706c2f4a09359).
`RvtCommands` setzt die Vorgaben in `RvtParameters`. `RvtDefaults`
bestimmt Puffer und Presets. `RvtRenderer.renderTile` ruft
`computeSkyView` bzw. `vatSingle` auf. Für den Vergleich die Float32-Werte
vor `normalizeForByte` verwenden.

| Bisher | Entscheidung für T2.2 |
|---|---|
| `--svf-radius-px 10`, `--svf-directions 16`, `--svf-noise 0` | Radius der Einzelverfahren in Metern angeben. 10 Pixel entsprechen bei 0,5 m Zellweite 5 m, bei 2 m Zellweite 20 m. Richtungszahl und Rauschstufe beibehalten. |
| `--asvf-direction 315`, `--asvf-level 1` auch bei anderen Verfahren möglich | Nur ASVF akzeptiert beide Werte. Nord als 0° angeben. |
| `-e` bleibt bei `computeSkyView` wirkungslos, verändert bei VAT nur Neigung und Schummerung | Überhöhung bei den vier Einzelverfahren auf die Höhendifferenz anwenden. Beide Rezepte verwenden durchgehend Faktor 1. |
| Ganze Pixelschritte, Distanz zum Sollpunkt, Steigung −1000 bei fehlenden Proben | Feinere Abtastung wie in RVT-Py, Abstand zum getroffenen Zellzentrum, vollständige Stützung. Die [isolierte Zelle](#messungen-am-alten-rechenkern) ergibt NoData. |
| `vat --terrain combined --general-opacity 50` | `--preset combined` und Anteil in Prozent. Steile Hänge wie in RVT-Py dunkler darstellen. Die deklarierte Deckkraft der Openness von 50 % einhalten. |

### 2. Öffentliche Parameter

`terrain relief <Verfahren> <DEM> <Ziel> [Optionen]` übernimmt Band und
Ausschnitt wie in [T1](#bandwahl-und-randregeln), abgeglichen mit
`RasterCli` in `raster-java@fa94f99`. Alle Zahlen müssen endlich sein.

| Verfahren | Java / CLI | Bedeutung und gültige Werte | Vorgabe |
|---|---|---|---|
| Alle sechs | `ElevationBand` / `--band` | Höhenband ab 0 | 0 |
| Alle sechs | `Window` / `--window` oder `--bounds` | `col,row,width,height` in Pixeln oder `west,south,east,north` in Quellkoordinaten. Nur Ausgabe begrenzen. | Java verlangt ein Fenster, CLI ganze Quelle |
| `svf`, `asvf`, `positive-openness`, `negative-openness` | `radiusMetres` / `--radius` | Suchradius R in m > 0. Jede Richtung muss mindestens ein Zellzentrum erreichen. | Pflicht |
| Dieselben vier | `directions` / `--directions` | Ganzzahl 3…65 535. Gleichmässig ab Nord verteilen. Mindestens drei Richtungen, damit die Stichprobe über eine Achse hinausgeht. | 16 |
| Dieselben vier | `noise` / `--noise` | Stufen 0, 1, 2, 3 verschieben den Suchbeginn auf 0, 10, 20, 40 % des Radius, gerundet wie unten | 0 |
| Dieselben vier | `zFactor` / `--z-factor` | Dimensionslose Überhöhung > 0 | 1 |
| `asvf` | `azimuth` / `--azimuth` | Am stärksten gewichtete Blickrichtung, [0°, 360°), im Uhrzeigersinn ab Gitternord | 315° |
| `asvf` | `anisotropyLevel` / `--anisotropy-level` | 1 für breite, 2 für stärkere Bündelung | 1 |
| `vat` | `preset` / `--preset` | `general`, `flat` oder `combined` | `combined` |
| `vat` | `generalOpacityPercent` / `--general-opacity` | Ganzzahlig 0…100 %, nur bei wirksamem `combined` | 50 % |
| `simple-red-relief` | `radiusMetres` / `--radius` | Halbe Seitenlänge des SLRM-Quadrats in m > 0, mindestens ein Nachbar. Bestimmt den Massstab der herausgehobenen Strukturen. | 20 m |

`--compute-edges` für alle sechs ablehnen. Eine lineare Fortsetzung der
ersten Ableitung liefert keinen beobachteten Horizont und kein vollständiges
SLRM. Auch fremde, doppelte und alte Optionen ablehnen. Bei VAT sind Methode,
Radius, Licht und Streckung Bestandteil des gewählten Rezepts.

### 3. Java und CLI

[Relief](../src/main/java/ch/so/agi/terrain/relief/Relief.java) um `svf`,
`asvf`, `positiveOpenness`, `negativeOpenness`, `vat` und `simpleRedRelief`
mit zugehörigen `write…`-Methoden erweitern. Wie in T2.1 wahlweise
`RasterSource` für Band 0 oder `ElevationBand` übergeben, dann `Window`,
Verfahrensparameter und beim Schreiben zuletzt `Path`. Die Quelle bleibt
beim Aufrufer. Im Speicher liefert jede Methode direkt `RasterSamples`.

`SkyViewOptions(directions, noise, zFactor)` fasst die gemeinsamen
Wahlparameter zusammen. Der Pflichtwert Radius bleibt sichtbar. Nur ASVF
ergänzt Azimut und Stufe. `VatPreset` benennt die drei Varianten. Ein zusätzlicher
Aufruf `vat(dem, window, generalOpacityPercent)` wählt implizit
`COMBINED`. So kann Java keinen Anteil mit `FLAT` oder `GENERAL` verbinden.
Vorgaben und Prüfungen zentral in Java halten.

```java
Relief.svf(dem, window, 5);
Relief.vat(dem, window);
Relief.simpleRedRelief(dem, window);

var band = new ElevationBand(dem, 1);
var options = new Relief.SkyViewOptions(32, 1, 1.5);
Relief.asvf(band, window, 10, options, 90, 2);
Relief.vat(band, window, Relief.VatPreset.FLAT);
Relief.writeVat(band, window, 30, target);
```

```sh
terrain relief svf dem.tif sky.tif --radius 5
terrain relief asvf dem.tif east.tif --band 1 --radius 10 --directions 32 --noise 1 --z-factor 1.5 --azimuth 90 --anisotropy-level 2
terrain relief vat dem.tif vat.tif
terrain relief vat dem.tif mix.tif --band 1 --preset combined --general-opacity 30
terrain relief simple-red-relief dem.tif red.tif --radius 12
```

### 4. Ein Horizont für vier Messgrössen

1. Für Zellbreite `dx` und Zellhöhe `dy` in Metern sei `h = min(dx, dy)`.
   Nutze `Relief.evenAzimuths(n)`. Ab `max(1, rint(R × Anteil / h)) × h`
   in Schritten von `h / 3` bis R abtasten, R selbst einschliessen.
   `rint` rundet halbe Werte zur geraden Ganzzahl. Die Rauschstufe
   bestimmt den ersten Abtastpunkt. Sie glättet keine Höhen.
2. Für Azimut `a` und Entfernung `t` die Offsets
   `(rint(t sin(a) / dx), rint(−t cos(a) / dy))` bilden. Je Richtung
   jedes Zentrum einmal verwenden. Nur tatsächliche Abstände
   `0 < d = hypot(Δcol × dx, Δrow × dy) ≤ R` zulassen. RVT-Py kann durch
   Runden weiter reichen, etwa auf der Diagonale bei R = 1 Zelle.
   Bleibt eine Richtung geometrisch leer, Radius und Zellweiten im Fehler
   nennen. Ein kleines Ausgabefenster ist weiterhin zulässig. Vor der
   Allokation wird die maximale Probenzahl mit 48 Byte je Probe gegen
   den kleineren Wert aus halbem JVM-Heap und knapp 2 GiB geprüft.
3. Für jede Richtung den grössten Winkel
   `θ = max atan2(zFactor × (Nachbar − Mitte), d)` bestimmen. Für negative
   Openness das Vorzeichen der Höhendifferenz wechseln. Negative Winkel
   bis zur Berechnung der jeweiligen Grösse erhalten.
4. Fehlt die Mitte oder auch nur eine benötigte Probe am echten Quellrand
   oder in einer Datenlücke, bleibt die Zelle ungültig. Ein Loch abseits
   der Strahlen bleibt ohne Wirkung. Niemals fehlende Richtungen als
   freien Himmel zählen oder die Gewichte auf übrige Richtungen umlegen.

| Ausgabe | Auswertung über alle Richtungen | Einheit und Bereich |
|---|---|---|
| `svf` | Mittel von `s = 1 − sin(max(θ, 0))` | `1`, 0…1 |
| `asvf` | `Σ(w × s) / Σw` mit `w = m + (1−m) × cos((a−azimuth)/2)^p`. Stufe 1 verwendet `m = 0.4, p = 4`, Stufe 2 `m = 0.1, p = 8`. | `1`, 0…1 |
| `positive-openness` | `90° − degrees(mean(θ))` | Grad, 0…180° |
| `negative-openness` | Positive Openness der invertierten Fläche | Grad, 0…180° |

Trigonometrie intern in Radiant. Die vier Messgrössen und VAT liefern
je ein Float64-Band mit NaN für NoData. Die Openness-Werte bleiben auch
oberhalb von 90° erhalten.

### 5. VAT Schritt für Schritt

Die [RVT-Beispiele](https://github.com/EarthObservation/RVT_py/tree/57f820d5c1883406e93b60e44fee6cf33ae91972/examples/tiled_processing)
legen in `default_1.json`, `default_2.json` und `tiled_multiprocess.py`
die Lichtwinkel, Radien, Rauschstufen und Streckungen fest. Diese Werte
stimmen mit `RvtDefaults.vatPreset` überein.
Für die beiden rasterbezogenen Presets entspricht ein Schritt bei
quadratischen Zellen der Zellweite, bei rechteckigen Zellen wählen wir
die längere Seite `b = max(dx, dy)`. Damit reicht die Suche auf beiden
Achsen mindestens gleich viele Zellen weit wie im quadratischen Fall.
Die effektiven Meterwerte im Handbuch zeigen.

| Komponente in Rechenreihenfolge | `general` | `flat` | Verarbeitung |
|---|---|---|---|
| Gradient | Zevenbergen–Thorne | Zevenbergen–Thorne | T1, Meter, Faktor 1 |
| Hillshade H | 315° Azimut, 35° Höhe | 315° Azimut, 15° Höhe | T2.1, 0…1, Basis 100 % |
| Neigung S | 0…50° | 0…15° | Invertierte Helligkeit, 50 % |
| Horizont für O und V | 16 Richtungen, R = 10 × b, Stufe 0 | 16 Richtungen, R = 20 × b, Stufe 3 | Auf dem Solothurner Raster 5 bzw. 10 m |
| Positive Openness O | 68…93° | 85…93° | Overlay, 50 % |
| SVF V | 0,7…1 | 0,9…1 | Multiplikation, 25 % |

Jede angegebene Spanne linear auf 0…1 abbilden und begrenzen. Die
Neigung danach invertieren. Keine vom Bildausschnitt abhängige Streckung.

1. `B = (H + S) / 2` mit der bereits invertierten Neigung.
2. Für `B ≤ 0.5` gilt `L = 2 × B × O`, sonst `L = 1 − 2 × (1−B) × (1−O)`.
   Den bisherigen Wert für `C = (B + L) / 2` erhalten.
3. `VAT = C × (0.75 + 0.25 × V)`, dimensionslos von 0 bis 1.
4. Bei `combined` erst die fertigen Bilder mit `a = generalOpacityPercent / 100.0`
   mischen. `a × general + (1−a) × flat` braucht beide gültigen Werte.
   Bei 0 bzw. 100 % nur `flat` bzw. `general` berechnen, einschliesslich
   Puffer und Gültigkeit. Kein zusätzlicher Name `cvat`, solange die
   Gleichheit mit dem Referenzergebnis nicht belegt ist.

### 6. Simple Red Relief

Grundlage ist Luke Auld-Thomas,
[A Recipe for Simple Red Relief](https://ancientmayasettlement.com/2022/02/12/a-recipe-for-simple-red-relief/).
Quellenhinweis auch im Handbuch. SLRM aus T2.1 und Neigung aus T1
getrennt prüfen. Das hier verwendete Rezept kommt ohne Openness aus.

| Eingabe | Stützstellen mit Rot, Grün, Blau auf der Skala 0…255 |
|---|---|
| SLRM in Metern, Quadrat mit Zentrum | −7,79 → (0,158,162), −1 → (138,138,138), +8,42 → (254,255,172) |
| Neigung in Grad, Zevenbergen–Thorne, Faktor 1 | 0 → (255,255,255), 50 → (182,39,0) |

Zwischen den Stützstellen jeden Kanal linear interpolieren, ausserhalb
den Endwert nehmen. Für SLRM Helligkeit +40 und Kontrast +20 bei Gamma 1
nach dem [QGIS-Filter](https://github.com/qgis/QGIS/blob/release-3_40/src/core/raster/qgsbrightnesscontrastfilter.cpp#L131-L172)
anwenden. Für Kanalwert `c` ergibt das
`u = clamp((c − 127.5) × 1.44 + 127.5 + 40, 0, 255)`.
Mit entsprechendem Neigungskanal `v` multiplizieren. Terrain Java rundet
erst am Ende mit `round(u × v / 255)`. Abweichungen durch frühere
Ganzzahlrundung in Bildprogrammen separat ausweisen.

In Java und GeoTIFF vier UInt8-Kanäle in der Reihenfolge R, G, B, A.
Gültige Zellen haben Alpha 255, fehlende Komponenten ergeben (0,0,0,0).
`RasterWriter` mit Photometric RGB und `Alpha.UNASSOCIATED` verwenden.
Kein numerischer NoData-Wert, damit ein gültiger Nullkanal erhalten bleibt.
Die Farbumsetzung bleibt auf dieses Rezept beschränkt.

### 7. Voruntersuchung und Referenzvergleich

Gemessen vor der Implementierung am [Solothurner DEM](../examples/fixtures/README.md)
mit 290 × 242 Zellen, 0,5 m, EPSG:2056. Verglichen wurden der alte
Java-Kern und [RVT-Py 2.2.1](https://pypi.org/project/rvt-py/2.2.1/)
mit den oben verlinkten VAT-Ebenen. Werte an Spalte 145, Zeile 121,
Indizes ab 0. Die letzte Spalte zeigt das Maximum der Absolutdifferenz
über die 50 500 Zellen nach Ausschluss von 20 Randzellen auf jeder Seite.

| Grösse | terrainvis | RVT-Py | Max. Differenz |
|---|---|---|---|
| SVF, 10 Zellen, Stufe 0 | 0,662077 | 0,653372 | 0,098004 |
| Positive Openness, gleiches Fenster | 83,548584° | 83,142144° | 8,038205° |
| Negative Openness, gleiches Fenster | 78,776830° | 78,845847° | 7,343196° |
| VAT `general` | 0,457356 | 0,050530 | 0,750000 |
| VAT `flat` | 0,241837 | 0 | 0,799806 |
| VAT 50 % | 0,349596 | 0,025265 | 0,750000 |

Diese Zahlen dienen der Fehlersuche. Die [Abnahme](implementation-log.md#t22--archäologische-reliefdarstellungen)
trennt drei Unterschiede.

- **ASVF.** Bei vier Richtungen und einem um 1 m erhöhten Ostnachbarn
  in 1 m Abstand liefert RVT-Py für 90° den Wert 0,886863, für 270°
  den Wert 0,717157. `numpy.roll` spiegelt hier die Ost-West-Richtung.
  Für den Vergleich mit Terrain Java in RVT-Py `(360 − azimuth) mod 360`
  verwenden. Den ungespiegelten Fall als Gegenprobe erhalten.
- **Neigung.** `terrainvis` mischt die ansteigende lineare Skala.
  `rvt.blend_func.normalize_image` invertiert die Neigung. Am Prüfpunkt
  beträgt sie 51,7176°, also nach Begrenzung in beiden Presets 1 vor
  und 0 nach der Inversion.
- **Deckkraft.** `blend_overlay` verändert in RVT-Py 2.2.1 das
  Hintergrundarray vor dem Mischen. Mit denselben vier Eingangsebenen
  weicht die unabhängige Rechnung mit 100 % Overlay um höchstens
  1,5 × 10⁻⁷ ab, mit den deklarierten 50 % um bis zu 0,24955.
  Für die Sollwerte 50 % auf einer Kopie nachrechnen. Den unveränderten
  Referenzlauf daneben protokollieren.

### 8. Reihenfolge und Abnahme

1. **Horizont und erste Ausgabe.** Zuerst `svf` von [Relief](../src/main/java/ch/so/agi/terrain/relief/Relief.java)
   über [Operation](../src/main/java/ch/so/agi/terrain/internal/Operation.java)
   und [Terrain](../src/main/java/ch/so/agi/terrain/internal/Terrain.java)
   bis zur CLI durchziehen. Offsets und Abstände einmal je Grid und
   Parametersatz bestimmen. Speicherbedarf und Indexprodukte vor der
   Allokation prüfen. Die maximalen tatsächlichen Offsets je Seite für
   Puffer und Randprüfung verwenden, auch bei ungerader Richtungszahl.
2. **Übrige Messgrössen.** ASVF und beide Openness-Varianten aus
   derselben Abtastung ableiten. Keine Strahlenlisten pro Ausgabezelle
   und keine Zwischenraster für alle Richtungen anlegen.
3. **VAT.** Bestehende Gradienten- und Lichtrechnung gemeinsam verwenden.
   Je Preset SVF und positive Openness in einem Durchgang bestimmen.
   Die grösste benötigte Reichweite der beteiligten Komponenten genügt.
   Die beiden Rezepte jeweils mit ihrem eigenen Suchbeginn auswerten.
4. **Simple Red Relief.** SLRM und Neigung aus demselben gepufferten
   Fenster berechnen. SLRM behält seinen eigenen Radius, auch wenn der
   Gradient auf einer Achse einen grösseren Puffer braucht. Erst bei der
   Ausgabe in RGBA umsetzen. Den numerischen Schreibpfad unverändert testen.
5. **Vergleich und Dokumentation.** Den [Referenzlauf](../src/test/reference/verify.py)
   unter `--relief` erweitern. Externe Programme bleiben optional.
   Die [gemeinsame Abnahme](#gemeinsame-abnahme) gilt für jeden Schritt.

**Unabhängige JUnit-Fälle.** Für die folgenden kleinen Sollfälle höchstens
10⁻¹² absolut in der Ausgabeeinheit für Float64-Rundung zulassen.
Mit ungerundeten Sollwerten rechnen. Tabellenwerte dienen der Orientierung.
Masken, Bandfolge und Bytes exakt prüfen.

| Eingabe | Erwartung im vollständig gestützten Inneren |
|---|---|
| Horizontale Ebene | SVF und ASVF 1, beide Openness 90°. VAT `general` 0,867808695269, `flat` 0,675733332232. Simple Red Relief (200,201,188,255). |
| 1-m-Grid, vier Richtungen, R = 1 m, nur Ostnachbar um 1 m höher | SVF `1 − √2 / 8`, positive Openness 78,75°, negative 101,25°. ASVF Stufe 1 bei 90° `1 − √2 / 5`, bei 270° `1 − 2√2 / 25`. |
| Wall, Graben, invertiertes DEM | Positive und negative Openness tauschen beim Invertieren. Bei grösserem Radius kann hinter dem Graben wieder die Ebene sichtbar sein. |
| Hindernis nah und fern, rechteckige Zellen | Abstand in Metern, Radius direkt unter, auf und über dem Zellzentrum. Wirkung aller vier Rauschstufen, beider Anisotropiestufen, von Richtungszahl und Überhöhung isolieren. |
| Fehlende Mitte, isolierte Zelle, Lücke auf oder neben einem Strahl | NaN bzw. Alpha 0 genau bei fehlender Stützung. Auch die alte 9×9-VAT-Probe ist für die festen Radien zu klein. |
| VAT aus einzeln berechneten Komponenten | Streckungsgrenzen, beide Overlay-Zweige, beide Presets sowie 0, 30, 50 und 100 % prüfen. Wo nur `general` gültig ist, bleibt 100 % gültig. |
| SLRM und Neigung an den Farbstopps und dazwischen | Endwerte, Begrenzung, Rundung und Alpha prüfen. Bei −1 m und 0° ergibt sich (183,183,183,255). |

Für alle sechs Verfahren Band 0 und 1 mit verschiedenen Masken,
Scale und Offset prüfen. NoData am Rohwert erkennen. Gesamtbild,
Einzelzelle, `--bounds` und `--window` über einer Naht mit Wall und
Datenlücke vergleichen. PixelIsPoint, Zellzentren und horizontalen CRS
beim Wiederöffnen prüfen. Unzulässige Kombinationen, nicht endliche Werte,
zu kleine Radien und Überläufe müssen vor dem Schreiben scheitern.

Auf dem Solothurner Raster zuerst die tatsächlich getroffenen Zellen
vergleichen. Bei gleicher Stützung und Konvention für Float32-Referenzen
10⁻⁶ für Faktoren und Licht, 10⁻⁴ Grad für Winkel vorsehen. Für VAT die
Mischung aus identischen Eingangswerten separat auf 10⁻⁶ prüfen.
Abweichende Abtastung, Randspiegelung und die obigen Rezeptunterschiede
gesondert mit Anzahl, Maximum und Position ausweisen. Die Bilder zusätzlich
auf Nähte, Richtungsartefakte und zugelaufene Flächen prüfen.

### 9. Handbuch und Bilder

Die englische Reliefreferenz und die Rezepte unter `docs/recipes/relief/`
gegenseitig verlinken. Je Zeile ein ausführbares Beispiel unter
`examples/relief/` mit gleichwertigem CLI-Aufruf und prüfbarem Zellwert.

| Gruppe | Rezept und Abbildung |
|---|---|
| Horizont | SVF in Solothurn bei 5 und 10 m auf derselben Skala 0…1. |
| Horizont | ASVF am synthetischen Wall mit Vorzugsrichtung Ost und West. |
| Horizont | Positive und negative Openness am selben Wall und Graben mit gemeinsamer Gradskala um 90°. |
| Archäologische Darstellungen | VAT auf derselben Fläche als `combined`, `general` und `flat`. Die vier Einzelkomponenten eines Presets daneben zeigen. |
| Archäologische Darstellungen | Simple Red Relief aus Neigung und SLRM in Solothurn. 20 m und 12 m auf demselben gültigen Ausschnitt vergleichen. |

[DocImages](../examples/DocImages.java) erzeugt alle Abbildungen aus den
tatsächlichen Ergebnissen unter `docs/images/relief/`. Legenden, Einheiten,
Alt-Texte und Herkunft ergänzen. `./gradlew clean check installDist javadoc docImages`
ausführen, alle Bilddateien nach erneutem `./gradlew docImages --rerun-tasks`
per SHA-256 vergleichen. Java- und CLI-Beispiele ausführen, das
[Thoth-Biblios-Handbuch](../README.md#handbuch) lokal prüfen und README,
Hilfe, Javadoc, Roadmap und [Etappenprotokoll](implementation-log.md) nachführen.

## T2.3 – Ambient Occlusion

**[Umgesetzt und geprüft](implementation-log.md#t23--ambient-occlusion).**
[Referenz](relief/ambient-occlusion.adoc) und
[drei Rezepte](recipes/relief/ambient-occlusion.adoc).
`terrain relief ambient-occlusion`
liefert ein dimensionsloses Float64-Band `ambient_occlusion` mit Einheit
`1` und NaN für fehlende Stützung. Es schätzt, welcher Anteil des
Himmelslichts die horizontale Oberseite einer Rasterzelle erreicht.
**1 bedeutet volle Beleuchtung, 0 kein Licht.** Ohne Reflexionen zählt
nur der direkt sichtbare Himmel. Keine Streckung, Gamma-Korrektur oder
Normalisierung pro Fenster.

[Raytracing und Horizontnäherung](../src/main/java/ch/so/agi/terrain/internal/AmbientOcclusion.java)
verwenden
dieselben Säulen, denselben Radius und dieselben Gültigkeitsregeln.
Sonnenlicht, Schlagschatten und Himmelsmodelle folgen separat in T2.4
und T7. Parallelisierung und COG-Ausgabe gehören zu T2.5.

### 1. Migration und Befunde

Geprüft an [terrainvis 1869a98](https://github.com/edigonzales/terrainvis/tree/1869a9892fa5512038cd0e3e4a2706c2f4a09359).
`OcclusionCommands` übergibt die Optionen über `OcclusionJobConfig` an
`RunConfig`. `OcclusionPipeline` plant die gepufferten Fenster.
`TileProcessor` wählt `ExactTileProcessor` oder `HorizonApproxProcessor`.
Die MIT-Lizenz und der Copyright-Vermerk stimmen mit Terrain Java überein.
Bei einer Übernahme die Herkunft und den Vermerk erhalten.

| Bisher | Entscheidung für T2.3 |
|---|---|
| `occlusion exact -r 1024 -B 0` | `--method raytracing`, `--rays 128` und `--bounces 0`. 1024 bleibt für feinere Abtastung wählbar. `exact` suggeriert eine exakte Integration trotz endlicher Stichprobe. |
| `occlusion horizon --horizon-directions 32 --horizon-radius-m 10` | `--method horizon --directions 32 --radius 10`. Richtungen in die Mitte gleich breiter Sektoren legen. |
| `--buffer-m`, `--buffer-px`, sonst ein Drittel der Kachelbreite | Verbindlicher Radius in Metern für beide Methoden. Die alte Raytracing-Reichweite hing von der Position im Puffer ab. Es gibt keine exakte Umrechnung. |
| `-e 1` und `--bias 1` | `--z-factor 1` ändert die Geometrie, `--bias 1` die Winkelgewichtung. Beide unabhängig halten. |
| `LightingModel` mit `--sky-power 1`, `--ambient-power 0` und `--sun-power 0` | Diese drei Werte sind fest. Die alten Sonnenparameter und Lichtstärken entfallen. Der alte Sonnenkegel im Raytracing und die interpolierte Sonnensicht im Horizontverfahren sind verschiedene Grössen. |
| `LightingParameters.materialReflectance()` fest 1 | Bei Reflexionen den pro Treffer verbleibenden Anteil explizit wählen können. Keine verdeckte Abdunklung. |
| `--bbox`, Byte-Ausgabe, einzelne Kacheldateien | Gemeinsame Optionen und numerische Ausgabe wie in T2.2. |

**Bestandsprobe.** Den [9 × 9-Fall](#messungen-am-alten-rechenkern)
mit `TileProcessor.process`, Java 21, einem Thread und Kachel-ID 0
wiederholt. Der Puffer enthält immer alle 81 Zellen. Bei (6, 4) steht
ein 2 m hohes Hindernis, ausgewertet wird (4, 4).

| Grundhöhe und Verfahren | Ganzes Fenster | Nur die Mitte |
|---|---:|---:|
| +100 m, `exact`, 8 Strahlen | 1 | 0,875 |
| +100 m, `exact`, 31 Strahlen | 0,67741936 | 0,7419355 |
| +100 m, `exact`, 128 Strahlen | 0,9375 | 0,9296875 |
| −100 m, `exact`, 128 Strahlen | 0,1328125 | 0,125 |
| ±100 m, `horizon`, 32 Richtungen, 4 m | 0,953125 | 0,953125 |

`RaySampler` verteilt ganzzahlige Gruppen auf 16 Sektoren. Bei acht
Strahlen bleibt eine Himmelshälfte leer, bei 31 landen 16 im letzten
Sektor. Kachel-ID und lokaler Index ändern zusätzlich die Stichprobe.
`CpuBvh.intersectNodeDistance` setzt die Unterkante immer auf Höhe 0.
Ein nach Osten gerichteter Strahl mit Steigung 2 läuft bei +100 m frei
und trifft nach der Verschiebung um −200 m fälschlich eine Säule.

### 2. Parameter und Aufrufe

Gemeinsame Optionen mit `RasterCli` in `raster-java@e70d7da` und
[TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
abgeglichen. Alle Zahlen müssen endlich sein. Zählwerte sind ganze
Java-`int`-Werte. Ungültige oder wirkungslose Kombinationen vor dem
Schreiben ablehnen.

| Gilt für | Java / CLI | Bedeutung und gültige Werte | Vorgabe |
|---|---|---|---|
| Beide | `ElevationBand` / `--band` | Index des Höhenbands ab 0 | 0 |
| Beide | `Window` / `--window` oder `--bounds` | `col,row,width,height` in Pixeln bzw. `west,south,east,north` in Quellkoordinaten. Nur Ausgabe begrenzen. | Java verlangt ein Fenster, CLI ganze Quelle |
| Beide | Optionstyp / `--method` | `raytracing` oder `horizon` | `raytracing` |
| Beide | `radiusMetres` / `--radius` | Horizontaler Suchradius R in Metern > 0. Muss mindestens eine Nachbarfläche mit positiver Breite erreichen. | Pflicht |
| Beide | `zFactor` / `--z-factor` | Faktor > 0 auf Höhendifferenzen | 1 |
| Beide | `bias` / `--bias` | Exponent > 0. Grössere Werte gewichten flache Strahlen stärker. | 1 |
| Raytracing | `rays` / `--rays` | Primärstrahlen je Zelle > 0, auch einzelne und ungerade Anzahlen | 128 |
| Raytracing | `bounces` / `--bounces` | Maximale Anzahl diffuser Reflexionen ≥ 0 | 0 |
| Raytracing | `reflectance` / `--reflectance` | Anteil pro Reflexion in (0, 1]. CLI nur bei `--bounces` > 0, Java ohne Reflexionen nur Vorgabewert. | 1 |
| Horizont | `directions` / `--directions` | Anzahl gleich breiter Azimutsektoren > 0. Sehr wenige Sektoren können schmale Hindernisse verfehlen. | 32 |

Kein `--compute-edges`. Die lineare Fortsetzung des Quellrands würde
erfundene Hindernisse erzeugen. Auch `--noise`, `--azimuths` und alte
Kurzformen ablehnen. Bei `horizon` sind selbst `--bounces 0` und
`--rays 128` unzulässig, bei Raytracing ist `--directions` unzulässig.

[Relief](../src/main/java/ch/so/agi/terrain/relief/Relief.java) bietet
`ambientOcclusion` und `writeAmbientOcclusion`. Den Radius immer direkt
angeben. Zwei kleine Records `RaytracingOptions` und `HorizonOptions`
implementieren `OcclusionOptions` und tragen die jeweils wirksamen
Einstellungen und ihre `DEFAULT`-Werte.
Die CLI liest diese Vorgaben aus Java. Kein zweiter Methodenschalter in
Java. Der Aufrufer behält die offene Quelle und erhält `RasterSamples`
oder übergibt als letztes Argument den Zielpfad.

```java
Relief.ambientOcclusion(dem, window, 10);
var band = new ElevationBand(dem, 1);
var horizon = new Relief.HorizonOptions(64, 1.0, 1.0); // directions, bias, zFactor
Relief.writeAmbientOcclusion(band, window, 10, horizon, target);

// rays, bounces, reflectance, bias, zFactor
var reflected = new Relief.RaytracingOptions(256, 1, 0.6, 1.0, 1.0);
Relief.ambientOcclusion(band, window, 10, reflected);
```

```sh
terrain relief ambient-occlusion dsm.tif sky.tif --radius 10
terrain relief ambient-occlusion dsm.tif fast.tif --band 1 --radius 10 --method horizon --directions 64
terrain relief ambient-occlusion dsm.tif indirect.tif --band 1 --radius 10 --rays 256 --bounces 1 --reflectance 0.6
```

### 3. Geometrie und Fenster

1. [Terrain](../src/main/java/ch/so/agi/terrain/internal/Terrain.java)
   validiert Grid und Band wie bisher. Maske und NoData am Rohwert vor
   Scale und Offset prüfen. Zellbreite `dx`, Zellhöhe `dy` und Höhe
   in Metern. Jede Zelle ist eine senkrechte, nach unten unbegrenzte
   Säule mit ihrer vollständigen rechteckigen Grundfläche. Ursprung ist
   die Mitte der horizontalen Deckfläche. Im lokalen System ist ihre
   Höhe null. Für alle Säulen gilt `z = zFactor × (Höhe − Ursprungshöhe)`.
2. R misst die horizontale Strecke ab dem Ursprung. Eine Säule mit
   Offset `(i,j)` gehört zur Stützung, falls
   `hypot(max(0, |i|−0.5) × dx, max(0, |j|−0.5) × dy) < R`.
   Reine Berührung am Kreis reicht nicht. Bei 1 m Zellweite beginnt
   die zweite östliche Säule unmittelbar nach 1,5 m. Das Zellzentrum
   bei 2 m ist für diese Grenze unerheblich.
3. Für [Operation.Padding](../src/main/java/ch/so/agi/terrain/internal/Operation.java)
   die maximale Reichweite je Achse mit `max(0, ceil(R / Zellweite − 0.5))`
   berechnen und an der tatsächlichen Kante in Metern nachprüfen.
   Grössen und Indexprodukte vor Allokationen auf Überlauf prüfen.
   Für jede betroffene Zeile reicht ein horizontaler Indexbereich.
   Eine fehlende Zelle innerhalb dieser Stützung ergibt NaN bei beiden
   Methoden, unabhängig von Strahlzahl, Abschattung und Reflexionen.
   Unbenutzte Pufferecken dürfen fehlen.
4. Die Kachel behält die Quellposition ihres gepufferten Fensters.
   Zur Stichprobe die **absoluten Pixelindizes der Quelle** verwenden.
   Dieselbe Quelle mit anderer Ausgabe-BBOX muss dieselben Werte liefern.
   Ein neu zugeschnittenes Eingaberaster hat eigene Pixelindizes.
   Reader, Ausgabemetadaten und gekachelten Writer von T2.2 verwenden.
   Kein eigener Scheduler, keine Zwischendateien.

### 4. Strahltest und Horizont

[Columns](../src/main/java/ch/so/agi/terrain/internal/Columns.java)
durchläuft die geschnittenen Zellen in Distanzreihenfolge (2D-DDA). Die nächste vertikale oder
horizontale Gitterlinie bestimmt den Eintritt in die nächste Säule.
Für die erste Grenze gelten `dx / (2 × |sin a|)` und `dy / (2 × |cos a|)`,
danach die vollen Zellweiten entlang des Strahls. Nullkomponenten haben
unendliche Grenzdistanz. Azimut `a` ab Gitternord im Uhrzeigersinn,
Spalten nach Osten, Zeilen nach Süden.

- Nur Intervalle mit positiver Länge vor R zählen. Bei Eckdurchgang
  beide Achsen weiterschalten. Rundungsdifferenzen bis acht ULP der
  kleineren Eintrittsdistanz als Gleichstand behandeln. Keine seitlich
  bloss berührte Säule testen. Bei gleicher Höhe an der Eintrittskante
  bleibt ein ansteigender Strahl frei. Ein echter Eintritt unter die
  Deckfläche blockiert. Die Startsäule blockiert den Primärstrahl nie.
- Raytracing ohne Reflexion bricht beim ersten Treffer ab. Für den
  Horizont die grösste positive Steigung `s = max(0, z / Eintrittsdistanz)`
  je Richtung bestimmen. Beide Wege nutzen denselben Zellendurchlauf.
  Die BVH des Vorgängers bleibt ein Vergleichsfall. Ihr Aufbau und die
  zweite Geometriedarstellung entfallen im ersten Produktionspfad.
- Die alte Maximalhöhenpyramide gruppiert ab dem lokalen Pufferrand
  und kann Höhen ausserhalb des Radius einbeziehen. Die erste Version
  arbeitet nur auf Originalzellen. Eine spätere Beschleunigung muss
  Blöcke an (0, 0) der Quelle ausrichten, Randblöcke exakt auflösen
  und gegen den direkten Durchlauf Zeitgewinn und Fehler belegen.
- [Horizon aus T2.2](../src/main/java/ch/so/agi/terrain/internal/Horizon.java)
  misst Winkel zu Zellzentren. SVF verwendet `1 − sin(θ)`. Hier zählt
  der Eintritt in die Säule und bei Bias 1 der Anteil `cos²(θ)`.
  Ein Horizont von 45° ergibt in dieser Richtung 0,5 für Ambient
  Occlusion und rund 0,293 für SVF. Den SVF-Kern unverändert lassen.

### 5. Stichprobe, Gewichtung und Reflexionen

**Primärstrahlen.** Für `N = rays` und `i = 0 … N−1` die Verteilung
der Höhenwinkel in N gleich wahrscheinliche Intervalle teilen. Den
Azimut je Strahl um rund 222,49° erhöhen. Zwei feste Verschiebungen `a, b`
je Quellzelle vermeiden ein gemeinsames Strahlenmuster im ganzen Bild.
Der Vorversuch verwendet folgende reproduzierbare Folge.

```text
key = 1423L XOR ((long) col << 32) XOR row
a = unit(key)
b = unit(key + 0x9E3779B97F4A7C15L)
azimut = 2π × frac(a + i × 0.6180339887498949)
u = (i + b) / N
sin²(Höhenwinkel) = u^bias
```

`unit(k)` verwendet die oberen 53 Bits nach dem Mischschritt aus
`RaySampler.mix` **ohne** dessen anfängliche Addition.
Im Detail zweimal XOR mit logischem Rechtsschub (30 bzw. 27 Bits)
und danach Multiplikation mit `0xBF58476D1CE4E5B9L` bzw.
`0x94D049BB133111EBL`, zum Schluss XOR mit Rechtsschub um 31 Bits.
Java-`long` mit Überlauf verwenden. `((mix(k) >>> 11) + 0.5) × 2⁻⁵³`
auf das offene Einheitsintervall begrenzen. `frac` ist der gebrochene
Anteil. Keine gemeinsam fortgeschriebene Zufallsquelle.
Bei Bias 1 ist die Verteilung kosinusgewichtet. Jeder freie Primärstrahl
zählt einmal, jeder blockierte null. Durch N teilen. Für sehr kleine
oder grosse Exponenten horizontale und vertikale Grenzfälle explizit
behandeln. Kein NaN aus einer Division durch null.

**Horizont.** Für `D = directions` die Sektormitten
`a = 2π × (i + 0.5) / D` abtasten. Bei 32 Richtungen liegt die erste
bei 5,625°. So liegen die Standardstrahlen zwischen den Gitterachsen
und den exakten Diagonalen. Die Winkelverteilung der Primärstrahlen
in der Höhe analytisch integrieren. Für `θ = atan(s)` gilt pro Richtung
`1 − sin(θ)^(2 / bias)`, bei Bias 1 vereinfacht `1 / (1 + s²)`.
Die Beiträge gleich gewichtet mitteln. Bei 32 Richtungen fiel im
Vorversuch die mittlere absolute Abweichung gegenüber Raytracing mit
8 192 Strahlen von 0,00806 bei Start im Norden auf 0,00477 mit Sektormitten.

**Optionale Reflexionen.** Erst nach Abnahme des direkten Falls
`--bounces` > 0 implementieren. Ab dann immer den nächsten echten Eintritt
samt getroffener Fläche bestimmen. Bei fallenden Strahlen zusätzlich
den Schnitt mit der Deckfläche innerhalb des Zellintervalls prüfen.

- Vom Treffer aus einen diffus kosinusverteilten Folgestrahl um die
  äussere Flächennormale ziehen. `bias` gewichtet nur den Primärstrahl.
  Für den nullbasierten Reflexionsindex `k` den Schlüssel
  `q = key XOR mix(((long) i << 32) + k)` verwenden. Aus
  `unit(q + 100)` den Azimutanteil und aus `unit(q + 101)` das
  Quadrat der Normalkomponente gewinnen. Die lokale Basis wie in
  `RaySampler.orientToNormal` über Kreuzprodukte bilden und mit
  festen Testvektoren absichern.
- Vom Kontakt in den freien Halbraum starten, etwa mit `Math.nextAfter`
  entlang der Normale. Die eben verlassene Fläche bei Distanz null
  ausschliessen. Spätere echte Rücktreffer zählen. Bei gleichzeitigen
  Eintrittsflächen zuerst die Deckfläche, dann die X- und schliesslich
  die Y-Fläche wählen. Die Reihenfolge mit dem direkten Schnitt prüfen.
- Die verbrauchte horizontale Strecke aller Segmente von R abziehen.
  Jeder Pfad bleibt im ursprünglichen Lesepuffer. Bei freiem Austritt
  nach oben trägt ein Pfad nach k Reflexionen `reflectance^k` bei.
  Ein weiterer Treffer nach Ausschöpfen der Reflexionen und ein Austritt
  unterhalb des Horizonts tragen null bei. Keine Himmelshelligkeit von
  unten. Bei `bounces = 0` muss der direkte Pfad bitgleich bleiben.

### 6. Vorversuch und Wahl der Vorgaben

Temporärer Java-21-Versuch ausserhalb des Produktcodes mit
[swissSURFACE3D Raster 2023, Kachel 2607-1228](https://data.geo.admin.ch/ch.swisstopo.swisssurface3d-raster/swisssurface3d-raster_2023_2607-1228/swisssurface3d-raster_2023_2607-1228_0.5_2056_5728.tif)
von ©swisstopo, EPSG:2056, 0,5 m, 2 000 × 2 000 Zellen.
SHA-256 der Quelle
`0ceb792cc7be5a503beee808488d6cac040e68f8f87720608c4f4759b209a279`.
Der Ausschnitt `--window 1100,300,290,242` deckt dieselbe Fläche wie
das [Geländemodell aus T2.2](../examples/fixtures/README.md) ab.
Seine 70 180 Höhen sind gültig und reichen von 439,78 bis 483,93 m.

Die **zugeschnittene Datei** ist die Quelle für die Pixelindizes.
Messfenster `120,100,48,48` darin, 2 304 Zellen, R = 10 m, beide
Faktoren 1, keine Reflexion. Apple M5, macOS ARM64, Java 21, ein Thread,
128 MiB Heap. Ein Aufwärmlauf je Variante, danach fünf Rechenläufe auf
denselben bereits geladenen Float32-Höhen mit Double-Arithmetik.
Alle Wiederholungen waren identisch. Zeiten als Median und Spannweite.
Fehler als Mittel und 95. Perzentil der absoluten Differenzen gegenüber
8 192 Primärstrahlen je Zelle.

| Methode | Anzahl | Mittlerer Fehler | P95 | Maximum bei Spalte, Zeile | ms je Fenster |
|---|---:|---:|---:|---|---|
| Raytracing | 64 | 0,01307 | 0,03186 | 0,06506 bei 120,144 | 6,67 (6,59–6,85) |
| Raytracing | **128** | **0,00742** | **0,01831** | 0,04102 bei 141,131 | 13,03 (12,99–13,13) |
| Raytracing | 256 | 0,00441 | 0,01086 | 0,02100 bei 126,102 | 25,95 (25,79–26,02) |
| Raytracing | 1 024 | 0,00149 | 0,00378 | 0,00708 bei 128,122 | 100,85 (100,64–109,05) |
| Horizont | 16 | 0,01022 | 0,02911 | 0,07388 bei 120,145 | 1,45 (1,44–1,47) |
| Horizont | **32** | **0,00477** | **0,01258** | 0,03438 bei 123,101 | 2,92 (2,90–2,97) |
| Horizont | 64 | 0,00225 | 0,00616 | 0,01687 bei 121,127 | 6,01 (5,82–6,09) |

Als Planungsziel für diesen Ausschnitt gelten ein mittlerer Fehler
unter 0,01 und P95 unter 0,02. **128 Strahlen und 32 Richtungen**
sind jeweils die kleinsten getesteten Anzahlen, die beides erreichen.
Die Vorgaben direkt miteinander verglichen ergeben 0,00908 mittlere
absolute Differenz und maximal 0,05745 bei (123, 101). Am Punkt
(145, 121) ergaben sich 0,4765625, 0,4801904 und mit 8 192 Strahlen
0,4788818. Die Referenz mit 8 192 Strahlen ist ebenfalls eine Stichprobe. Ihr
mittlerer Abstand zum Horizont mit 4 096 Richtungen lag bei 0,000285.
Beide verwenden denselben Zellendurchlauf. Unabhängige Geometrieprüfungen
bleiben deshalb erforderlich.

Diese Messung umfasst nur die beiden Rechenkerne auf lückenlosen Daten.
Lesen, Gültigkeitsprüfung, Schreiben und Reflexionen sind ausgeklammert.
Bei der Umsetzung den Vergleich mit der installierten Version wiederholen.
Für den ganzen Ausschnitt Einlesen, Berechnung und Schreiben getrennt
angeben. Rechenzeit, Zellen pro Sekunde, Spitzenspeicher, JVM, Cache,
Aufwärmung und Streuung im [Etappenprotokoll](implementation-log.md)
festhalten. Aus dem kleinen Fenster keine allgemeine Beschleunigung ableiten.

### 7. Implementierungsreihenfolge und Abnahme

1. **Geometrie vor Sampling.** Einen unabhängigen JUnit-Vergleich
   erstellen, der für kleine Fenster jede Säule einzeln gegen den
   Strahl schneidet. Dazu die zulässigen Parameterintervalle für X,
   Y und die Höhenobergrenze schneiden. Kein DDA-Code und keine BVH
   im Sollwert. Treffer, erste Distanz, Zelle und Normale prüfen.
   Abstandstoleranz aus ULP und Gitterweite begründen. Die BVH am
   gleichen Fall diagnostisch mitprüfen, inklusive negativer Höhen.
2. **Raytracing durchgängig.** Stabile Stichprobe, vollständige Stützung,
   `Relief`, CLI und Float64-Datei zusammen prüfen. Kleine Testfälle in
   JUnit ohne Downloads oder GeoTools. Das Ergebnis einer Zelle muss
   in Gesamtbild, verschobenem Teilfenster und Einzelabruf bitgleich sein.
3. **Horizont.** Erst die Beiträge einzelner Richtungen, dann das Mittel
   gegen den direkten Säulenschnitt und die hoch aufgelöste Stichprobe
   prüfen. Quantisierung bei schmalen Hindernissen sichtbar machen.
4. **Reflexionen.** Zuerst kontrollierte Folgerichtungen und Flächen,
   dann deterministische Mehrfachtreffer in einer Häuserschlucht prüfen.
   Bei senkrechten Strahlen bleibt die horizontale Reststrecke gleich.
   Ein Strahl nach oben erreicht den Himmel, einer nach unten prüft
   die Deckfläche direkt unter dem Startpunkt. Die Reflexionszahl
   begrenzt die Pfadlänge in Treffern auch in diesem Fall.
5. **Messung und Dokumentation.** Vorversuch reproduzieren, Altwerte
   und beabsichtigte Änderungen ausweisen. Für jede Option Vorgabe,
   explizite Vorgabe, messbare Änderung und Fehlereingabe testen.
   Die [gemeinsame Abnahme](#gemeinsame-abnahme) gilt zusätzlich.

| Prüfaufbau | Erwartung |
|---|---|
| Vollständige Ebene bei +100, 0 und −100 m | Für beide Verfahren exakt 1. Keine Selbsttreffer, auch mit Reflexionen. |
| Einzelhindernis der Bestandsprobe, R = 4 m, Bias 1 | Bei 1, 8, 15, 16, 17, 31, 128 Strahlen genau 1, 8, 14, 15, 16, 29, 120 freie Strahlen. Unverändert nach −200 m Verschiebung. |
| Dieselbe Szene mit vielen Strahlen | Aus dem Öffnungswinkel folgt `1 − (atan(1/3) − 0.6 × atan(0.2)) / π ≈ 0,93528339`. Im Vorversuch 61 296 freie von 65 536, jeder Treffer mit direktem Schnitt durch die Ostwand geprüft. |
| Oststrahl, Steigung 0,5 bzw. 2 | Bei 1,5 m Eintritt liegt die Strahlhöhe 0,75 bzw. 3 m über Grund. Die 2 m hohe Säule blockiert nur den ersten. Bei R = 1,5 m ist die Säule noch ausserhalb. `nextDown` und `nextUp` prüfen. |
| Horizont mit Steigung 1 in einer Richtung | Bei Bias 1 trägt diese Richtung 0,5 bei, bei Bias 2 genau `1 − 1/√2`. Bei Bias 1 und doppelter Überhöhung sinkt der Beitrag auf 0,2. |
| Rechteckige Zellen, schmaler Wall, diagonal berührte Ecke | Tatsächliche Zellseiten und Eintrittsdistanzen prüfen. Keine zusätzliche Säule durch einen blossen Eckkontakt. |
| Häuserschlucht und Reflexion | Gegenüberliegende Wände, fallender Strahl auf Deckfläche und Rücktreffer. Ein frei austretender Pfad mit zwei Reflexionen bei 0,6 trägt 0,36 bei. Ohne Restbudget für den zweiten Treffer null. |
| Maske, Rohwert-NoData, Quelle mit zwei unterschiedlich skalierten Bändern | Fehlende Mitte oder Lücke im Suchkreis ergibt NaN, auch hinter einer Wand. Ein Loch nur in der Pufferecke hat keine Wirkung. |
| Quelle über 256 Zellen breit, Hindernis auf der Naht | Vollbild, ungerade Fenster, `--window` und `--bounds` vergleichen. Band 0 und 1, PixelIsPoint, horizontales CRS, Einheit und NaN nach Wiederöffnung prüfen. |
| Fehlender Radius, unzulässige Optionen, nicht endliche Zahlen, übergrosse Fenster | Verständlicher Fehler, CLI-Exit 1, bestehendes Ziel unverändert. Keine Überläufe bei grossen Zählwerten. |

### 8. Handbuch und Bilder

Die englische Reliefreferenz mit den drei Rezepten unter
`docs/recipes/relief/` in beide Richtungen verlinken. Jeweils ausführbares
Java-Beispiel unter `examples/relief/`, identischen CLI-Aufruf, Datenquelle,
Kontrollwert und Abbildung aus dem tatsächlichen Ergebnis liefern.

| Rezept | Abbildung und Kontrolle |
|---|---|
| Himmelslicht in Solothurn | Raytracing mit 128 Strahlen und 10 m Radius. Oberflächenmodell und Lichtanteil nebeneinander zeigen. Den Prüfpunkt (145, 121) markieren. |
| Horizontnäherung beurteilen | Gleicher Ausschnitt und Radius, 32 Richtungen gegen 128 Strahlen. Beide auf 0…1, Differenz mit eigener beschrifteter Skala. Dunkle gültige Zellen von NoData trennen. |
| Indirektes Licht in der Häuserschlucht | Synthetische Szene mit gleicher Primärstichprobe, null und eine Reflexion bei 0,6. Einen aufgehellten Kontrollpunkt und die weiterhin freie Dachfläche angeben. |

Der [verlustfreie Ausschnitt](../examples/fixtures/README.md#surface-model)
liegt mit Herkunft, Prüfsumme, ©swisstopo, Nutzungsbedingungen und
Schnittbefehl unter `examples/fixtures/`.
[DocImages](../examples/DocImages.java) erzeugt alle Bilder ohne Netz.
`./gradlew clean check installDist javadoc docImages` und einen zweiten
Bildlauf mit SHA-256-Vergleich ausführen. Java-21-Beispiele, CLI-Hilfe,
Javadoc, README und [lokales Thoth-Biblios-Handbuch](../README.md#handbuch)
prüfen.

## T2.4 – Weitere Reliefverfahren

**Umgesetzt und geprüft** — [Prüfprotokoll T2.4](implementation-log.md#t24--weitere-reliefverfahren)
und [acht Beispiele](recipes/relief/scales.adoc).

Vier Verfahren ergänzen `terrain relief`. Sky Illumination
beschreibt die Himmelsbeleuchtung einer geneigten Fläche. Local Dominance
misst die relative Höhe eines Beobachters gegenüber seiner Umgebung.
MSRM zeigt Höhenunterschiede in Metern, MSTP die standardisierte Lage im
lokalen, mittleren und grossräumigen Relief. Nur MSTP erhält zusätzlich
eine eigene Farbdarstellung. e4MSTP bleibt ein separater Vergleich.

### 1. Migration und Befunde

In `terrainvis@1869a98` den Weg von `RvtCommands` über `RvtParameters`,
`RvtDefaults.requiredBufferPixels` und `RvtRenderer.renderTile` bis zur
Ausgabe verfolgt. Die folgenden Stichproben stammen aus dem alten
Java-Kern vor der Byte-Streckung, mit JDK 21 und GeoTools 35.2 wie bei
den [Bestandsmessungen](#messungen-am-alten-rechenkern).

| Verfahren | Befund und Konsequenz |
|---|---|
| `sky-illumination` | `--shadow-distance-px 100` begrenzt auch ohne Schatten den diffusen Horizont. `--radius` wird dafür Pflicht. Die Sonnenrichtung erhält einen eigenen Strahl und bei Bedarf eine eigene Reichweite. `--shadow-azimuth` und `--shadow-elevation` übernehmen die Namen von Hillshade. Der Höhenfaktor gilt auch für Hindernisse. |
| `local-dominance` | `--min-radius-px 10 --max-radius-px 20 --radius-inc-px 1` wird bei 1 m zu `--radii 10,20,1`, bei 0,5 m zu `--radii 5,10,0.5`. Die Zahlen der Vorgabe gelten künftig in Metern. `--angular-resolution` und `--observer-height` bleiben. Gerundete Zellpositionen und übersprungene Lücken bei vollem Nenner verfälschen den Vergleich. |
| `msrm` | `--feature-min-m` und `--feature-max-m` bezeichnen Strukturbreiten. Die neuen Namen folgen der Einheitenkonvention von `--radius`. Der alte Puffer aus der Maximalbreite kann kleiner sein als der letzte Filterradius. |
| `mstp` | Die bisherigen Tripel `1,5,1`, `5,50,5` und `50,500,50` sind Pixelradien. Zur Migration alle drei Zahlen je Tripel mit der Zellweite multiplizieren. Die neuen Vorgaben decken auf den 0,5- und 2-m-Testgittern je drei verschiedene Fenster pro Skala ab. Der alte RGB-Test prüft nur die Bandzahl. |

Für alle vier Verfahren die Rohwerte erhalten. Die bisherigen
Darstellungsgrenzen für Dominanz (0,5…1,8) und MSRM (−2,5…2,5 m)
sowie die Perzentilstreckung der Himmelsbeleuchtung entfallen im Kern.
Für Vergleichsbilder die Skala explizit angeben.

### 2. Parameter und Aufrufe

`terrain relief <Verfahren> <DEM> <Ziel> [Optionen]`. Gemeinsame
Optionen mit `RasterCli` und der Hilfe von `raster-java@cd952ab`
abgeglichen. Alle Zahlen endlich, Zählwerte ganzzahlig. Winkel ab
Gitternord im Uhrzeigersinn, Höhenwinkel über der Horizontalen.

| Verfahren | Java / CLI | Bedeutung und gültige Werte | Vorgabe |
|---|---|---|---|
| Alle | `ElevationBand` / `--band` | Höhenband ab Index 0 | 0 |
| Alle | `Window` / `--window` oder `--bounds` | `col,row,width,height` in Pixeln oder `west,south,east,north` in Quellkoordinaten. Begrenzt nur die Ausgabe. | Java verlangt ein Fenster, CLI ganze Quelle |
| `sky-illumination` | `radiusMetres` / `--radius` | Diffuser Horizont in m > 0. Jede Richtung muss einen Nachbarn erreichen. | Pflicht |
| | `skyModel` / `--sky-model` | `overcast` oder `uniform` | `overcast` |
| | `directions` / `--directions` | 3…65 535 gleich verteilte Azimute | 32 |
| | `method` / `--method` | Gradient wie bei Hillshade, `zevenbergen-thorne` oder `horn` | `zevenbergen-thorne` |
| | `zFactor` / `--z-factor` | Überhöhung > 0 für Gradienten und beide Horizonte | 1 |
| | `Shadow` / `--compute-shadow` | Zusätzlicher Anteil für direkte Sicht zur Sonne | aus |
| Nur mit Schatten | `sunAzimuth` / `--sun-azimuth` | [0°, 360°) | 315° |
| | `sunElevation` / `--sun-elevation` | 0…90° | 35° |
| | `distanceMetres` / `--shadow-distance` | Suchstrecke in m > 0, muss auf dem Sonnenstrahl einen Nachbarn erreichen | Wert von `--radius` |
| | `weight` / `--shadow-weight` | Anteil der binären Sichtbarkeit, 0 < w < 1 | 0,2 |
| `local-dominance` | `observerHeightMetres` / `--observer-height` | Beobachterhöhe H in m > 0 | 1,7 m |
| | `radii` / `--radii` | Minimum, Maximum und Schritt in m | `10,20,1` |
| | `angularResolution` / `--angular-resolution` | Ganzer Gradschritt, positiver Teiler von 360, höchstens 180° | 15° |
| `msrm` | `featureMinMetres` / `--feature-min` | Kleinste Strukturbreite in m ≥ 0 | 1 m |
| | `featureMaxMetres` / `--feature-max` | Grösste Breite in m, grösser als Minimum und gröbere Zellweite | 20 m |
| | `scalingFactor` / `--scaling-factor` | Ganzzahliger Exponent p ≥ 1 der Radiusfolge | 2 |
| `mstp` | `localScale` / `--local-scale` | Lokale Radien in m | `2,6,2` |
| | `mesoScale` / `--meso-scale` | Mittlere Radien in m | `8,16,4` |
| | `broadScale` / `--broad-scale` | Grossräumige Radien in m | `20,40,10` |
| | `mstpColor` / `--color` | RGBA aus den drei Abweichungen | aus |
| Nur mit Farbe | `lightness` / `--lightness` | Helligkeitsfaktor > 0 | 0,9 |

`Radii(min, max, step)` steht für drei positive Meterwerte mit `min ≤ max`.
Besuche `min + j × step` für ganze j ab 0 bis einschliesslich max,
falls erreicht. Keine zusätzliche Probe am Ende. Gleiches Minimum und
Maximum erlaubt genau einen Radius. Grenzen an Dezimalwerten prüfen,
z. B. `0.1,0.3,0.1`. Anzahl und letzte Probe vorab bestimmen, keine
fortgesetzte Gleitkommaaddition. MSTP verlangt aufsteigende Bereiche
(`local.max ≤ meso.min` und `meso.max ≤ broad.min`), ein gemeinsamer
Grenzradius wie im Altbestand ist zulässig. Jede Skala muss mindestens
ein eigenes Fenster beitragen. Leere Nachbarschaften und unbrauchbare
Skalen am konkreten Grid mit ihrer Ursache melden.

[Relief](../src/main/java/ch/so/agi/terrain/relief/Relief.java) erhält
`skyIllumination`, `localDominance`, `msrm`, `mstp` und `mstpColor` mit
`write…`-Gegenstücken. Wie in T2.2 folgen auf `RasterSource` oder
`ElevationBand` das `Window`, die Parameter und beim Schreiben zuletzt
`Path`. Die Quelle bleibt beim Aufrufer. Die Kurzformen liefern
`RasterSamples` mit den `DEFAULT`-Werten aus `SkyIlluminationOptions`,
`LocalDominanceOptions`, `MsrmOptions` und `MstpOptions`. Bei Sky bleibt
der Radius direkt sichtbar. Nur der Aufruf mit zusätzlichem `Shadow`
aktiviert die Mischung. Nur `mstpColor` nimmt eine Helligkeit an.

```java
Relief.skyIllumination(dem, window, 10);
Relief.localDominance(dem, window);
Relief.msrm(dem, window);
Relief.mstp(dem, window);

var band = new ElevationBand(dem, 1);
var sun = new Relief.Shadow(90, 25, 20, 0.3);
Relief.writeSkyIllumination(band, window, 10, Relief.SkyIlluminationOptions.DEFAULT, sun, target);
Relief.writeLocalDominance(band, window,
        new Relief.LocalDominanceOptions(2, new Relief.Radii(2, 4, 2), 90), dominance);
Relief.writeMsrm(band, window, new Relief.MsrmOptions(1, 19, 2), relief);
Relief.writeMstpColor(band, window, Relief.MstpOptions.DEFAULT, 1.2, color);
```

```sh
terrain relief sky-illumination dem.tif sky.tif --radius 10
terrain relief local-dominance dem.tif dominance.tif
terrain relief msrm dem.tif msrm.tif
terrain relief mstp dem.tif mstp.tif

terrain relief sky-illumination dem.tif sun.tif --band 1 --radius 10 --compute-shadow \
  --sun-azimuth 90 --sun-elevation 25 --shadow-distance 20 --shadow-weight 0.3
terrain relief local-dominance dem.tif near.tif --band 1 --observer-height 2 --radii 2,4,2 --angular-resolution 90
terrain relief msrm dem.tif small.tif --band 1 --feature-max 19
terrain relief mstp dem.tif color.tif --band 1 --color --lightness 1.2
```

### 3. Himmelsbeleuchtung und Schlagschatten

Im Altversuch (41 × 41 Zellen, 1 m, Höhe 100 m, direkter Ostnachbar
der Mitte 110 m, 16 Richtungen, 3 m, bedeckt, ohne Schatten) liefert
`normalizeByMax` für die Mitte **0,4261251 im Vollbild und 0,7915395
im Einzelabruf**. Künftig bezieht sich die Beleuchtung immer auf eine
freie horizontale Fläche unter demselben Himmel. Kein Histogramm oder
Maximum der Kachel, des Ausschnitts oder der Quelle erforderlich.

1. Aus [Horizon](../src/main/java/ch/so/agi/terrain/internal/Horizon.java)
   die Abtastung eines einzelnen Azimuts und dessen maximalen Höhenwinkel
   wiederverwenden. Wie T2.2 ab der ersten Nachbarzelle, ohne Rauschfilter.
   Den Winkel jeder Richtung direkt auswerten. Der gemittelte SVF reicht
   hierfür nicht. Für die Normale die Gradientenermittlung von Hillshade
   teilen. Bestehende T2.1- und T2.2-Werte unverändert testen.
2. Für den Einheitsnormalenvektor `n = normalize(−zFactor × east, −zFactor × north, 1)`
   und Azimut a setze `A = nx sin(a) + ny cos(a)`, `B = nz`. Die untere
   Grenze `t = max(0, Horizontwinkel, atan2(−A, B))` schliesst Licht von
   unterhalb des Horizonts und von der Rückseite aus. Intern im Bogenmass.
3. Für die Himmelshöhe θ verwende die relative Leuchtdichte
   `1 + k sin(θ)` mit k = 0 für gleichförmigen Himmel und k = 2 für den
   [bedeckten CIE-Himmel](https://colour.readthedocs.io/en/latest/_modules/colour/phenomena/sky/cie2003.html).
   Integriere `(A cos(θ) + B sin(θ)) cos(θ) (1 + k sin(θ))` von t bis π/2.
   Den Mittelwert der folgenden Richtungsbeiträge durch `1/2 + k/3`
   teilen. Das ergibt den dimensionslosen diffusen Anteil D.

```text
F = A (π/4 − t/2 − sin(2t)/4) + B cos²(t)/2
  + k (A cos³(t) + B (1 − sin³(t))) / 3
```

4. Optional den Horizont im angegebenen Sonnenazimut bis zur eigenen
   Distanz bestimmen, unabhängig von der Richtungszahl. Sichtbarkeit
   V = 1 genau wenn die Sonnenhöhe über `max(0, Horizontwinkel)` liegt.
   Bei Gleichstand ist V = 0. Das Ergebnis `(1 − w) D + w V` ist ein
   Reliefbildwert von 0 bis 1. Der binäre Anteil beschreibt die freie
   Sicht zur Sonne. Er erlaubt keine Aussage über die Leistung in W/m².

**Sollwerte.** Freie Ebene 1. Bei waagrechter Fläche und konstant 45°
hohem Horizont liefert `uniform` 0,5 und `overcast` rund 0,5836837768.
Im Vorversuch stimmte F in 1 440 Fällen bis auf 4,45 × 10⁻¹⁶ mit
numerischer Integration über die Himmelshöhe überein (SciPy `quad`,
beide Modelle, Neigungen 0/12/30/70/85°, relative Azimute alle 15°,
Horizont −5/0/8/35/45/80°). Für die Java-Abnahme auch die Richtung der
Normalen am DEM prüfen. Den Sonnenstrahl bei 90° zwischen drei
diffusen Richtungen durch eine einzelne Mauer sperren. Reichweite,
Gleichstand, Schattengewicht, Überhöhung und Gradient getrennt variieren.

### 4. Lokale Dominanz

Beobachterhöhe H und Geländehöhen in Metern. Für jedes Paar aus Radius r
und Azimut a ab Nord die Höhe bei `(r sin(a)/dx, −r cos(a)/dy)` relativ
zur Mitte bilinear interpolieren. Spalten wachsen nach Osten, Zeilen
nach Süden. Achsenrichtungen exakt behandeln und Rundungsreste an ganzen
Zellpositionen ausschliessen. Nur Ecken mit positivem Gewicht verlangen.
Jede Winkel- und Distanzprobe zählt, auch bei gemeinsamen Stützzellen.

```text
w(r) = (2r + step) / r
LD   = Σ w(r) max(0, H + (zMitte − zProbe)) / (H Σ w(r))
```

Beide Summen laufen über alle Paare. H = 0 macht den Nenner null und
ist unzulässig. Das Ergebnis ist dimensionslos und nach oben offen.
Höhere Proben können den Beitrag auf null senken. Eine Prüfung der
Sichtlinie findet dabei nicht statt. Ein gemeinsamer Faktor für r und
Schritt kürzt sich im Gewicht heraus. Die räumliche Lage der Proben
entscheidet, welche Höhen in die Summe eingehen.

**Sollwerte.** Ebene 1. Auf einem Kegel `z = 100 − Distanz in m` am
Scheitel mit H = 1,7 m, `2,4,2` und 90° folgt
`1 + (3 × 2 + 2,5 × 4) / (1,7 × 5,5) ≈ 2,71122995`.
Der alte Kern liefert 2,71123 auf 0,5-, 1- und 2-m-Gittern mit passend
umgerechneten Pixelradien. Eine schräge Rampe mit abgeschnittenen
negativen Beiträgen prüft die Interpolation auf rechteckigen Zellen.
Eine maskierte Ecke bei Gewicht null muss wirkungslos bleiben.

### 5. MSRM mit zwei Mittelwerten

Sei `h = max(dx, dy)` die gröbere Zellweite. Die kleinste auflösbare
Strukturbreite ist h. Die Wahl von h hält den ersten positiven Radius
auf beiden Achsen wirksam. Auf quadratischen Gittern gilt die Folge aus
`terrainvis` und RVT-Py. Für rechteckige Zellen ersetzt h die bisherige
mittlere Zellweite. Den Radius in Metern je Achse in Zellen umrechnen.

```text
i = floor(((max(featureMin, h) − h) / (2h)) ^ (1/p))
n = ceil (((featureMax − h) / (2h)) ^ (1/p))
R(j) = h × j^p
MSRM = (M(i) − M(n)) / (n − i)
```

M(j) mittelt alle Zellzentren im Quadrat mit Halbachse R(j) inklusive
Mitte. R(0) bedeutet nur die Mitte. Dafür `Terrain.padding(0, step)`
vermeiden, da es bei festen Ableitungen eine Randzelle liefert. Die
alten Differenzen aufeinanderfolgender Mittelwerte heben sich in der
Summe bis auf die beiden Enden auf. Der Divisor bleibt die Anzahl
der Differenzen. Nur die beiden Endfenster auswerten. Bei vollständiger
Stützung enthält das äussere Fenster sämtliche Zwischenfenster.

Die Indizes gegen die tatsächliche Breite `h + 2 R(j)` nachprüfen.
Bei h = 1 m und p = 2 benötigt eine maximale Breite von 19 m einen
Radius von 9 m, der nächste grössere darstellbare Wert bereits 16 m.
Bei 20 m und p = 3 sind es 27 m. Immer den letzten **tatsächlichen**
Radius puffern. Leere Folgen und Überläufe vor dem Lesen abweisen.

**Sollwerte.** Konstante Fläche und Rampe ergeben 0 m. Bei einer
einzelnen 1-m-Spitze über 100 m auf dem 1-m-Gitter ergeben die
Vorgaben Radien von 0, 1, 4, 9 und 16 Zellen. Die Mitte hat
`(1 − 1/1089) / 4 ≈ 0,24977043 m`, im alten Float32-Kern 0,24977112 m.
Im Test unabhängig alle Mittelwerte und Differenzen direkt ausrechnen,
auch für i > 0 und invertierte Höhen.

### 6. MSTP als Messung und als Farbbild

Für jedes besuchte Quadrat mit N Zellzentren inklusive Mitte den
Mittelwert μ und die Populationsstandardabweichung σ bilden. Bei
konstantem Fenster ist die Abweichung 0, sonst `(zMitte − μ) / σ`.
Je Skala die Abweichung mit dem grössten Betrag **mit Vorzeichen**
behalten. Bei exaktem Gleichstand gewinnt der kleinere besuchte Radius.
Gleiche diskrete Fenster innerhalb einer Skala einmal auswerten.
Den Term `+ 10⁻⁶ m` aus dem alten Nenner weglassen. So bleibt die
standardisierte Abweichung bei positiver Skalierung der Höhen gleich.

| Ausgabe | Reihenfolge und Werte |
|---|---|
| `mstp` | Drei Float64-Bänder `mstp_local`, `mstp_meso`, `mstp_broad`, Einheit `1`. Positive Werte liegen über dem jeweiligen Mittel. |
| `mstp --color` | Rot grossräumig, Grün mittel, Blau lokal. Kanalwert `round(255 × (−expm1(−lightness × abs(dev))))`, Alpha 255. Ungültig als vier Nullbytes, gültiges Schwarz bleibt deckend. |

Die Farbfunktion erhält die drei berechneten Werte direkt. Den
RGBA-Schreibweg von Simple Red Relief nutzen. Keine Zwischendateien
oder zweite Statistik für das Farbbild.

**Sollwerte.** Eine einzelne Erhöhung bzw. Vertiefung über ebener
Umgebung ergibt in der Mitte `±√(N − 1)`. Für 1, 2 und 3 Zellen Radius
lieferte der alte Kern bei ±1 m über 100 m jeweils dieselben RGB-Werte
(0,99804103, 0,9878334, 0,92157215). Bei +0,125 m über 100 000 m
ergab er (1, 1, 1). Die Quadrate der absoluten Höhen wurden bereits
in Float32 gebildet. Im neuen Test müssen sich die Vorzeichen korrekt
umkehren und die Beträge auch nach einem Offset von 10⁹ m bei exakt
darstellbaren Höhenstufen gleich bleiben. Einen Vorzeichenwechsel
zwischen zwei Radien und einen Betragsgleichstand gezielt konstruieren.

### 7. Fenster, Genauigkeit und Speicher

- `Operation`, `Terrain.Tile`, `Edges.STRICT` und `RasterWriter.Tiles`
  beibehalten. Pro Auftrag Strahlpositionen, Interpolationsgewichte
  bzw. Fenstergrenzen vorberechnen. `Operation.Padding` aus allen
  tatsächlich benötigten Zellversätzen je Seite bilden. Bei Sky die
  Vereinigung aus Gradient, diffusen Strahlen und optionalem Sonnenstrahl
  verwenden. Bei Dominanz die äussersten beteiligten Interpolationsecken
  einbeziehen. Bei MSRM und MSTP je Achse alle Zentren bis einschliesslich
  Radius mit `Terrain.padding` erfassen.
- Rohwert-NoData und Maske vor Scale und Offset prüfen. Fehlende Mitte
  oder eine fehlende benötigte Probe macht den Ausgabepixel ungültig,
  bei MSTP für alle drei Skalen zusammen. Unbenutzte Pufferecken
  ignorieren. Kein `--compute-edges` für diese Verfahren. Ausserhalb
  der Quelle fehlen beobachtete Höhen für Horizont und Statistik.
- Numerische Ausgaben als Float64 mit NaN. Sky und Dominanz je ein Band
  mit Einheit `1`, MSRM ein Band in `m`. Die Eingabe bleibt auf dem
  projizierten Metergitter. Fenster, Bandwahl und Wiederöffnung nach
  [T1](#bandwahl-und-randregeln) prüfen.
- Für MSRM und MSTP zuerst verschachtelte Fenster von innen nach
  aussen in fester Reihenfolge erweitern. Nur neu hinzukommende Zellen
  besuchen. Differenzen zur Mitte in Float64 akkumulieren, für MSTP
  auch deren Quadrate. Je Ausgabezelle höchstens ein Durchgang
  über das grösste Quadrat. Für den unabhängigen Test jede Skala separat
  mit zentrierter Zweipassrechnung prüfen. Summenbilder erst bei
  gemessenem Bedarf prüfen, inklusive Auslöschung und Kachelgrenzen.
- Probenzahlen, Potenzen, Offsets, Flächen und Speicherbedarf vor
  Allokationen prüfen. Keine Arrays über die ganze Quelle für die
  Dateiausgabe. Parallelität und COG bleiben in T2.5.

### 8. Vorversuche und externe Referenzen

Die folgenden Messungen dienen der Planung. Die [Abnahme](implementation-log.md#t24--weitere-reliefverfahren)
enthält die Ergebnisse mit Terrain Java. Für die Vorversuche lief
[RVT-Py 2.2.3](https://rvt-py.readthedocs.io/en/latest/releases_rvtpy.html)
mit NumPy 2.5.3 unter Python 3.14.7 ausserhalb der deklarierten
Python-Versionen (`<3.12`). Für die Abnahme unter Python 3.11 wiederholt.
Den bisherigen Vergleich mit 2.2.1 in
[verify.py](../src/test/reference/verify.py) getrennt nachvollziehbar halten.

**MSRM.** Zwei mittige, durchgehende Streifen von 4 und 16 m Breite,
je 1 m über einer Ebene von 100 m, Gitter 129 × 129. Zellzentren auf
der Grenze zählen mit. Vorgaben 1…20 m und p = 2. Werte in Metern
an der Mitte, jeweils direkte Endfenster / RVT-Py.

| Zellweite | Radien in Zellen | Streifen 4 m | Streifen 16 m |
|---|---|---|---|
| 0,5 m | 0, 1, 4, 9, 16, 25 | 0,16470588 / 0,16470642 | 0,07058824 / 0,07058868 |
| 2 m | 0, 1, 4, 9 | 0,28070175 / 0,28070068 | 0,17543860 / 0,17543793 |

**Realdaten.** [Solothurn](../examples/fixtures/README.md), `solothurn.tif`,
0,5 m, Prüfpunkt (Spalte 145, Zeile 121). Bei den MSTP-Vorgaben bleiben
130 × 82 vollständig gestützte Zellen. Die drei Pixeltripel für RVT-Py
sind `4,12,4`, `16,32,8` und `40,80,20`.

| Grösse | Direkte Rechnung in Float64 | RVT-Py 2.2.3 |
|---|---|---|
| MSRM | 0,18244953 m | 0,18245239 m. Maximum der absoluten Fehler über 240 × 192 innere Zellen rund 0,000003051 m. |
| MSTP lokal, mittel, grossräumig | 0,16297301 / 0,29482772 / 0,72055905 | `max_elevation_deviation` 0,16297236 / 0,29482716 / 0,72055900 |
| Dominanz, H = 1,7 m, 15° | 2,26306686 mit bilinearer Abtastung | 2,26824881 mit gerundeten Zellpositionen und `20,40,2` Pixeln |

**Himmel.** Auf der freien 41 × 41-Ebene bei 1 m, 10 m Radius und 32
Richtungen ergab RVT-Py für `uniform` ohne Schatten rund 1 und mit
Schatten rund 2,71327. Bei `overcast` beide Male 1. Die feste
Normierung und Mischung aus Abschnitt 3 gegen analytische Sollwerte
prüfen. Vergleiche mit RVT-Py auf übereinstimmende Teilschritte begrenzen.

**e4MSTP.** Die [Erweiterung](https://rvt-py.readthedocs.io/en/latest/listofvis_emstp.html)
kombiniert zusätzlich Neigung, zwei SVF, Openness und Dominanz.
`rvt.blend.e4mstp` scheiterte am Solothurn-Array beim Maskieren mit
`dem['mstp_1']` (`IndexError`, `blend.py` Zeile 1495). Separat die drei
Mischfunktionen aus dem [RVT-Kachelbeispiel](https://github.com/EarthObservation/RVT_py/blob/57f820d5c1883406e93b60e44fee6cf33ae91972/examples/tiled_processing/tiled_multiprocess.py)
mit vorbereiteten Arrays im Speicher ausgeführt. Neigung in Grad,
SVF mit 16 Richtungen bei 10/20 Zellen und Rauschstufe 0/3, beide
Openness bei 10 Zellen und Stufe 0, Dominanz und Skalen wie oben,
Helligkeit 0,9. Am Prüfpunkt ergab RVT-Py für MSTP RGB (122, 59, 34),
für das separate Rezept (90, 2, 3). Bei der Abnahme auch den Bildausschnitt,
die Zwischenebenen und die gültige gemeinsame Fläche vergleichen.
[T8.1](#t81--erweiterte-archäologische-reliefdarstellungen) greift die
Klärung des Referenzrezepts, PCA-Multi-Hillshade und erweiterte
prismatische Openness auf.

### 9. Reihenfolge und Abnahme

1. **Sky Illumination.** Die Richtungsprobe aus T2.2 isolieren, bisherige
   Ergebnisse absichern, dann diffuse Integration und Sonnenstrahl ergänzen.
   Den alten Ostnachbarfall bei 1 × 1, 7 × 11, 16 × 16 und gesamtem
   Fenster bitgleich wiederholen. Horizont und Ergebnis bei 16, 32, 64
   Richtungen mit einer feineren Winkelstichprobe vergleichen.
2. **Local Dominance.** Die metrische Radiusfolge mit den Grenzfällen
   prüfen. Achsen, Zwischenwinkel, Loch im Suchbereich, H = 0, Einzelradius
   und nicht erreichte Obergrenze durch Java und CLI testen.
3. **MSRM.** Zuerst die vollständige Folge als unabhängigen Test bauen.
   Dann die zwei Endfenster implementieren. Tests an Breiten direkt auf,
   unter und über der Grenze und mit einem Hindernis im äussersten Ring.
4. **MSTP.** Erst die drei Messbänder, danach die RGBA-Umsetzung prüfen.
   Die beiden Streifen aus Abschnitt 8 auch als Gräben für MSTP verwenden.
   Je Auflösung und Skala den gewinnenden Radius durch direkte Fenster
   ermitteln. Farbkanäle und Alpha bytegenau prüfen.
5. **Durchgehend prüfen.** Je Verfahren im selben Schritt Java-API, CLI,
   Tests und Rezept liefern. Implizite und explizite Vorgaben, Wirkung
   jeder Wahl und Fehlereingaben prüfen. Zwei unterschiedlich skalierte
   Bänder, PixelIsPoint, Quelle breiter als 256 Zellen, Naht durch
   Hindernis und Maske, verschobene Fenster und gleiche `--bounds`
   einbeziehen. Gültigkeit und Werte in Speicher, Einzelabruf und
   wieder geöffnetem GeoTIFF vergleichen. Bei fremden, doppelten oder
   wirkungslosen Optionen, Überlauf und Schreibfehler Exit 1, Meldung
   auf stderr und unverändertes Ziel prüfen.
6. **Messen und abschliessen.** Die [gemeinsame Abnahme](#gemeinsame-abnahme)
   anwenden. Für kleine analytische Fälle vorab absolute Fehlergrenzen
   aus Rundung und Rechenschritten ableiten. Für RVT-Py den Float32-Anteil
   gesondert ausweisen. Abweichende Definitionen wie die Interpolation
   separat vergleichen. Auf den lokalen Solothurn-Daten für die Vorgaben
   und eine grössere Reichweite mit ausreichendem Innenbereich Laufzeit
   und Speicher messen. Lesen, Rechnen und Schreiben, gelesene Zellen
   pro Ausgabezelle, Aufwärmen, Wiederholungen und Streuung protokollieren.
   Ergebnisse und offene Punkte ins [Prüfprotokoll](implementation-log.md)
   aufnehmen.

### 10. Handbuch und Bilder

Im englischen Handbuch je Befehl eine Referenz unter `docs/relief/` in
`docs/master.adoc` einbinden. Unter `docs/recipes/relief/` nach Aufgabe
gruppieren, über `docs/recipes/index.adoc` einbinden und beidseitig
verlinken. Pro Rezept Java unter `examples/relief/`, denselben CLI-Aufruf,
Eingabe mit Herkunft, Kontrollpunkt und ein Bild mit Alt-Text, Legende
und Einheit liefern.

| Verfahren | Erstes Rezept | Vertiefung |
|---|---|---|
| Sky Illumination | Bedeckter Himmel über dem Solothurner Oberflächenmodell bei 10 m | Gleichförmiger Himmel und gerichteter Schatten an einer Mauer auf gemeinsamer Skala 0…1 |
| Local Dominance | Erhöhte Standorte im Geländemodell, Ebene bei 1 markieren | Einfluss der Beobachterhöhe am gleichen Profil |
| MSRM | Kleinrelief um 0 m mit symmetrischer Skala | Schmaler und breiter Wall bei 0,5 und 2 m mit denselben Darstellungsgrenzen |
| MSTP | Drei signierte Skalen für denselben Solothurner Ausschnitt | RGB-Zuordnung am selben Prüfpunkt und Vorzeichenverlust an Kuppe und Senke |

[DocImages](../examples/DocImages.java) um die tatsächlichen Ausgaben
erweitern. Alle Bilder offline mit `./gradlew docImages` erzeugen und
zwei Läufe per SHA-256 vergleichen. Bei der Umsetzung
`./gradlew clean check installDist javadoc docImages` mit JDK 25,
Beispiele und installierte CLI auch mit Java 21 sowie den separaten
Referenzvergleich ausführen. README, Hilfe, Javadoc und das
[lokal gebaute Thoth-Biblios-Handbuch](../README.md#handbuch) auf
Werte, Abbildungen, Navigation und Anker prüfen.

## T2.5 – Raster-Integration, grosse Daten und Distribution

**Umgesetzt und geprüft** — [Prüfprotokoll T2.5](implementation-log.md#t25--raster-integration-grosse-daten-und-distribution)
und [Ausgabeoptionen](output.adoc).

Alle 23 Verfahren lesen lokale und entfernte Höhenmodelle
fensterweise und schreiben wahlweise GeoTIFF, BigTIFF oder COG.
Der kurze Aufruf bleibt erhalten. T2.5 ändert weder Formeln noch fachliche
Vorgaben. Die Abnahme liefert den Terrain-Fall für
[R10 in Raster Java](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/docs/roadmap.md#reihenfolge).

### 1. Ausgangslage und erster Versuch

[Terrain.write](../src/main/java/ch/so/agi/terrain/internal/Terrain.java)
übergab vor T2.5 `RasterWriter.Options.DEFAULT` und einen synchronen
`RasterWriter.Tiles`-Callback. Dieser verschiebt jedes Fenster um den
Ursprung der Ausgabe. `compute` liest das gewählte Höhenband samt Maske
und verfahrensabhängigem Puffer aus der Originalquelle. Diesen Weg für
Einzeldatei, COG und Kacheldateien beibehalten. Die CLI öffnete bisher
ausschliesslich `Path`.

Die installierte Distribution von `terrain-java@9c85116` enthält noch
[den Raster-Stand aus T0](implementation-log.md) mit JAR-Prüfsumme
`422e0ea7877d…`. Im Nachbarprojekt `raster-java@cd952ab` hat das JAR
`3fa1d74243e3…`. Beide tragen die Version `0.1.0-SNAPSHOT`. Die hier benötigten
öffentlichen Signaturen und CLI-Optionen stimmen überein. Die Codecs und
Laufzeitabhängigkeiten unterscheiden sich. Vor der Umsetzung die tatsächlich
aufgelösten Raster- und CRS-Artefakte, SHA-256, `raster --help` und
öffentliche API erneut prüfen. Für einen lokalen Vergleich über
`-PsogeoSnapshotsUrl=…` beide Bibliotheken aus demselben Testrepository beziehen.

**Vorversuch mit der öffentlichen API.** [Solothurn](../examples/fixtures/README.md),
je 290 × 242 Zellen zu 0,5 m. `Morphometry.slope` auf swissALTI3D und
`Relief.ambientOcclusion` auf swissSURFACE3D Raster mit 10 m und 128 Strahlen.
COG mit DEFLATE, Predictor 1, 128 × 128 und `nearest`. Je Callback das
entsprechende Quellfenster berechnet. Für die Zwischenablage zuerst ein
ungepacktes BigTIFF geschrieben, wieder geöffnet, mit einem Writer-Thread
als COG ausgegeben und das BigTIFF gelöscht. Bei vier Arbeitern pro Callback
vier disjunkte Zeilenbereiche mit eigenem gepuffertem Lesezugriff berechnet.

| Auftrag | Ablage | Arbeiter | Berechnete Blöcke | Laufzeit in ms, Median [Min–Max] | CPU in ms, Median | Zusätzliches BigTIFF in Byte |
|---|---|---:|---:|---:|---:|---:|
| Neigung | direkt | 1 | 12 | 33,9 [32,8–38,9] | 46,2 | 0 |
| Neigung | temporär | 1 | 6 | 26,7 [25,3–33,3] | 31,4 | 787168 |
| Neigung | temporär | 4 | 6 | 27,7 [25,8–73,1] | 61,4 | 787168 |
| Raytracing | direkt | 1 | 12 | 1299,0 [1286,4–1301,1] | 1304,1 | 0 |
| Raytracing | temporär | 1 | 6 | 672,1 [649,8–715,6] | 676,8 | 787176 |
| Raytracing | temporär | 4 | 6 | 239,0 [236,3–255,2] | 752,8 | 787176 |

Apple M5, macOS 27.0.1 ARM64, Temurin 21.0.10, `-Xmx256m`, Raster-JAR
`3fa1d74243e3…`. Offene lokale Quelle, warmer Cache, zwei Aufwärmrunden
und fünf abwechselnde Messrunden je Variante. Gemessen vom Schreibbeginn
bis einschliesslich Aufräumen, Prozess-CPU über `ProcessHandle`. Nach jedem
Lauf die Basiswerte gegen das ganze Fenster und beide Overviews (145 × 121,
73 × 61) gegen die jeweils linke obere Zelle geprüft. Keine Abweichung,
auch beim zweiten Durchlauf mit dem Raster-JAR aus T0 (Raytracing 1295,4 / 658,6 /
238,6 ms). Die Grössenangabe umfasst nur die zusätzliche Basisdatei.
Die [Messungen mit grösseren Daten](implementation-log.md#laufzeit-io-und-speicher)
bestätigen den Vorteil der Zwischenablage für Raytracing.
Der serielle Direktlauf bleibt die Vorgabe.

### 2. Java-API und CLI

Die 104 bisherigen `write…`-Methoden in `Morphometry` und `Relief`
bleiben verfügbar. Die Varianten mit `ElevationBand` und expliziten
Fachoptionen nehmen auch ein gemeinsames Ausgabeziel `TerrainOutput`
entgegen. Dazu gehören VAT mit Preset und die mittlere Schummerung
mit gleichen Gewichten. Alle führen über 26 Aufrufe zu `Operation.write`.
Das Ziel an erster Stelle vermeidet mehrdeutige bisherige Aufrufe mit
`null` am Ende. `TerrainOutput.file(path)` kapselt die heutigen Vorgaben.
Für besondere Ausgaben die geprüften `RasterWriter.Options` übernehmen.
Die CLI reicht dasselbe Ziel und dieselben Fachoptionen weiter.
Methoden mit Rückgabe `RasterSamples` bleiben frei von Dateioptionen.

| Java | CLI | Bedeutung, Vorgabe und Grenzen |
|---|---|---|
| `RasterReader.open(Path)` oder `open(URI)`, `ElevationBand`, `Window` | `<file-or-url>`, `--band`, `--bounds` oder `--window` | Lokale Datei oder HTTP(S), Band 0, ganze Quelle in Originalauflösung. [Bandwahl und Randregeln](#bandwahl-und-randregeln) bleiben gleich. Der Java-Aufrufer schliesst seine Quelle, die CLI ihre eigene. |
| `TerrainOutput.file(path)` | `<output>` | Neue lokale Einzeldatei. Vorhandene Ziele bleiben unberührt. |
| `Options.container` | `--format auto\|classic\|bigtiff` | `auto` wählt anhand der Grössenobergrenze. Erzwungenes Classic TIFF bei Überlauf abbrechen. |
| `Options.cog` | `--cog` | Standard aus. Cloud-Layout mit internen Overviews, sobald das Ergebnis grösser als ein TIFF-Block ist. |
| `Options.tileWidth`, `tileHeight` | `--tile <width>,<height>` | Interne Blockgrösse in Pixeln, 256,256. Positive Vielfache von 16, für COG quadratisch bis 1024. |
| `Options.compression` | `--compression none\|deflate\|lzw\|zstd` | Verlustfrei, Vorgabe `deflate`. |
| `Options.predictor` | `--predictor 1\|2\|3` | 1 ohne Vorhersage. Bei Kompression zusätzlich 2 für UInt8 oder 3 für Float64. |
| `Options.zstdLevel` | `--zstd-level 1\|2\|3` | Nur mit `zstd`, Vorgabe 3. Sonst intern 0. |
| `TerrainOutput.noData` | `--nodata <value>` | Numerische Ausgabe in der Einheit des Ergebnisses. `NaN` oder endlicher Float64-Wert für alle Bänder. Vorgabe `NaN`. Für RGBA ausschliesslich Alpha. |
| `Options.overview` | `--overview nearest\|average` | Nur für die COG-Ausgabe. Vorgabe `nearest`. `average` bandweise für stetige skalare Werte, auch für Intensitätsstapel und numerisches MSTP. Bei Exposition, Normalen und RGBA nur `nearest`. |
| `TerrainOutput.threads` | `--threads <count>` | Positive ganze Zahl, Vorgabe 1 wie in `raster translate`. Obergrenze für gleichzeitig rechnende Arbeiter. |
| `TerrainOutput.cogTemp` | `--cog-temp <directory>` | Optionales beschreibbares Verzeichnis für die einmal berechnete Basis einer COG-Einzeldatei. Ohne Angabe direkt schreiben. Passt die Basis in einen Block, entfällt die Zwischenablage. |
| `TerrainOutput.tileFiles(directory, width, height)` | `<directory> --tile-files <width>,<height>` | Separate Dateien. Zwei positive ganze Zellzahlen pro Kern, unabhängig von `--tile`. |
| `TerrainOutput.withStartTile(id)` | `--start-tile <id>` | Nur mit `--tile-files`. Erste zu bearbeitende ID, ab 0, kleiner als die Kachelzahl. Vorgabe 0. |

Die letzten drei Optionen sind Terrain-spezifisch. Gemeinsame Optionen mit
`raster translate` und für `--nodata` mit `raster mosaic` abgleichen.
Doppelte, unbekannte und wirkungslose Kombinationen ablehnen. Keine
Überschreibung, externe Ausgabemaske, Sparse-Blöcke oder verlustbehaftete
JPEG-Ausgabe. `--compression auto` und `--profile` benötigen eine
Stichprobe der berechneten Quelle und bleiben ausserhalb von T2.5.
Die Grenzen auch für direkt übergebene Java-Optionen prüfen.

Die beiden Java-Aufrufe verwenden dasselbe Band und Fenster. Der zweite
schreibt ein COG mit gemittelten Übersichten und eigenem NoData-Wert.

```java
try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
    var window = new Window(0, 0, 290, 242);
    Morphometry.writeSlope(dem, window, Path.of("default.tif"));

    var writer = new RasterWriter.Options(RasterWriter.Container.AUTO, true,
            TiffCompression.DEFLATE, 1, 128, 128, RasterWriter.Overview.AVERAGE, false);
    var output = TerrainOutput.file(Path.of("slope.tif")).withWriter(writer).withNoData(-9999);
    Morphometry.writeSlope(output, new ElevationBand(dem, 0), window, SlopeOptions.DEFAULT);
}
```

Für die Abnahme sind folgende Aufrufe mit den lokalen Beispieldaten
und einem vorhandenen temporären Verzeichnis `work` vorgesehen.

```sh
terrain morphometry slope examples/fixtures/solothurn.tif default.tif
terrain morphometry slope examples/fixtures/solothurn.tif slope.tif \
  --cog --tile 128,128 --overview average --nodata -9999
terrain relief ambient-occlusion examples/fixtures/solothurn-dsm.tif ao.tif \
  --radius 10 --threads 4 --cog --tile 128,128 --cog-temp work
terrain morphometry slope examples/fixtures/solothurn.tif parts \
  --tile-files 100,100 --tile 64,64
```

### 3. Schreiben und Gültigkeit

1. An `slope` zuerst den ganzen Weg von der CLI bis zur wieder geöffneten
   Datei umsetzen. `Terrain.outputMetadata` für das jeweilige Kernfenster
   verwenden. Zellzentren, `PixelIsPoint`, projiziertes Gitter, Bandfolge,
   Einheiten und Alpha erhalten. Danach die übrigen Schreibpfade anschliessen.
2. Rohwert-NoData und Maske weiterhin vor Scale und Offset prüfen.
   `--nodata` ändert ausschliesslich die Kodierung der Ausgabe. Erst am
   Writer NaN ersetzen und denselben Wert in den Metadaten setzen. Bei
   Kollision mit einem gültigen Wert, auch ±0 oder einem Overview-Mittel,
   abbrechen. Gültige schwarze Pixel bleiben deckend.
3. Raster Java halbiert die Abmessungen aufgerundet bis zum ersten
   passenden Block. Jede Stufe entsteht aus der vorigen. `nearest` übernimmt
   links oben einschliesslich ungültiger Zellen. `average` mittelt pro Band
   die gültigen Werte jeder 2 × 2-Gruppe, auch am ungeraden Rand. Eine
   leere Gruppe bleibt ungültig. Das sind Übersichten des Ergebnisses.
   Eine Neigung aus einem vergröberten DEM wäre eine andere Berechnung.
4. Beim direkten COG mit Overviews kann jeder Basisblock zweimal in
   unterschiedlicher Reihenfolge angefordert werden. Die Quelle muss über
   den Auftrag stabil bleiben. Mit `--cog-temp` eine private Ablage unter
   dem angegebenen Pfad erzeugen. Einmal verlustfrei als BigTIFF mit
   `NONE`, Predictor 1 und gleicher Blockgrösse schreiben. Die Datei über
   `RasterReader` und `RasterWriter.write(target, source, options, 1)`
   umpacken. Temporärer Basisbedarf mindestens auf ganze Blöcke gerundete
   Pixelzahl × Bandzahl × Bytes je Wert zuzüglich TIFF-Struktur.
   Writer-Zieldatei und Overview-Dateien separat berücksichtigen.
5. Vorhandene Ziele einschliesslich Quelle, Hardlink und Symlink schützen.
   Der Callback kennt die Quellpfade nicht. `replaceExisting=false`
   durchsetzen und die atomare Freigabe dem Raster-Writer überlassen.
   Bei Konkurrenz darf nur ein Writer gewinnen. Fehler beim Lesen, Rechnen,
   Komprimieren oder Aufräumen weitergeben. Eigene Reader vor dem Löschen
   schliessen, nur eigene temporäre Dateien entfernen. Ein Aufräumfehler
   nach erfolgreicher Freigabe muss den Zustand des Ziels klar benennen.

### 4. Begrenzte Parallelität

`RasterSource` ist versiegelt. Nur das Schreiben einer solchen Quelle
hat eine öffentliche Variante mit Workerzahl. Der fünfte Parameter der
Callback-Variante ist `MaskTiles`. Mit dem synchronen Callback beginnen.

- Pro Block Höhen und Maske mit dem gesamten benötigten Rand einmal
  lesen. Im Unterschied zum Vorversuch die gelesenen Daten gemeinsam
  verwenden. Die Ausgabe in disjunkte zusammenhängende Zeilenbereiche
  teilen. Jeder Arbeiter schreibt direkt an seinen Bandversatz im selben
  Ergebnisarray. Erst nach Abschluss aller Bereiche an den Writer zurückgeben.
- `Terrain.Tile.x/y` und die von
  [AmbientOcclusion.operation](../src/main/java/ch/so/agi/terrain/internal/AmbientOcclusion.java)
  eingefangenen veränderlichen `Columns` getrennt je Arbeiter halten.
  Unveränderliche Geometrie teilen. Quellkoordinaten für die Strahlenfolge
  und Reihenfolge der Summanden je Zelle erhalten. Auch Horizont, Reflexionen,
  VAT und Mehrskalenverfahren auf veränderliche Arbeitsfelder prüfen.
- Bei einem Arbeiter direkt rechnen. Sonst einen begrenzten Pool pro
  Auftrag nutzen, höchstens so viele Arbeiter wie angefordert, verfügbare
  Prozessoren und Blockzeilen. Keine verschachtelten Pools. Bei Fehler
  oder Interrupt laufende Arbeiten stoppen, alle abwarten, ursprünglichen
  Fehler und Interrupt erhalten. Auch lange Strahlläufe abbrechbar machen.
- Vor der Allokation mit überlaufgeprüften Grössen rechnen. Pufferfenster,
  Maske, Ausgabebänder, Arbeitsfelder **je Arbeiter**, Codec und bei
  Kacheldateien einen Kern berücksichtigen. Bei unzulässiger Grösse den
  massgebenden Parameter nennen. `Illumination.stack` prüfte früher gegen
  256 × 256. Für Dateien die tatsächliche TIFF-Blockgrösse und die
  Codecgrenze prüfen. Speicheraufrufe unabhängig davon testen.
- Die einfache synchrone Lösung behalten, wenn die Messung den Nutzen
  bestätigt. Fehlt eine öffentliche Raster-Funktion, einen minimalen externen
  Java-Aufruf samt Ergebnis und Auswirkung für R10 festhalten. Keine
  zweite TIFF-Implementierung oder eigene Warteschlange für COG-Pässe.

### 5. Kacheldateien und Migration

Bei `terrainvis@1869a98` führen `CliSupport`, `TilePlanner` und die
beiden Pipelines zu `TiledTileWriter` bzw. `TiledRasterWriter`.
Die frühere Vorgabe `--output-mode tile-files --tile-size 2000`
entspricht `--tile-files 2000,2000`. Die Einzeldatei bleibt in Terrain Java
der Normalfall. Alte Werte wie 1000 sind als Dateibreite zulässig,
als interne TIFF-Blockbreite unzulässig.

- Das angeforderte Ausgabefenster links oben verankern. Kerne fortlaufend
  zeilenweise ab 0 bestimmen, rechts und unten kürzen. Bei `C` Spalten
  gilt `id = row × C + column`. Namen wie bisher mit
  `%08d_tile_%05d_%05d.tif` für ID, Spalte, Zeile erzeugen. Keine Liste
  aller Fenster anlegen. Pro Datei nur den Kern georeferenzieren.
- Einen Kern samt nötiger Nachbarschaft berechnen. Nur falls alle
  Ergebniswerte NaN bzw. alle Alpha-Werte 0 sind, die Datei auslassen.
  Die ID bleibt vergeben. Einen gültigen Kern blockweise aus dem
  berechneten Ergebnis schreiben, auch bei COG. Speicher folgt hier der
  gewählten Dateigrösse. Eine vollständig ungültige Einzeldatei bleibt
  ein vollständiges georeferenziertes Raster.
- `--start-tile` bezeichnet einen expliziten Teillauf. Vorherige IDs
  bleiben unangetastet. Vorhandene Namen im gewählten Bereich sind Fehler,
  auch für leere Kerne. Abbruch lässt nur bereits vollständig freigegebene
  Dateien zurück. Die nächste zu prüfende ID melden. Vor dem Fortsetzen
  müssen Quelle, Fenster, Kerngrösse und Parameter übereinstimmen.
  Frühere Dateien werden dabei nicht automatisch geprüft. Kein Fortsetzen
  einer Einzeldatei, auch nicht über den alten Akkumulator.
- Beispieltest mit 290 × 242 und 100 × 100. Neun Positionen, letzte
  `00000008_tile_00002_00002.tif` mit 90 × 42. Eine leere mittlere Kachel,
  gültige Nullen, deckendes Schwarz und eine Lücke auf einer Naht einbauen.
  Nach Abbruch und Fortsetzung die Basisdaten wieder zusammensetzen und
  samt Gültigkeit gegen die Einzeldatei prüfen. Overviews gehören zur
  jeweiligen Datei und beginnen an ihrem eigenen Ursprung.

Die [Migrationsbeispiele](#cli-und-migration) gegen die alten README-Aufrufe
ausführen. `--bbox` wird `--bounds`, `--threads 0` entfällt. Bei
`occlusion exact` den alten Lesepuffer von 25 m und die neue fachliche Reichweite
auseinanderhalten. 128 Strahlen und acht Arbeiter mit 512er Kacheldateien
prüfen. Bei `horizon` 32 Richtungen und 50 m, bei VAT `combined` prüfen.
Die bisherige Byte-Streckung bleibt ausserhalb der numerischen Ausgabe.
`render align-grid` gegen `RasterOperations.align` und `raster align … max`
bei gleicher und teilweiser Deckung prüfen. Offene `render compose`-Fälle
A–C für Raster Java benennen. Für jeden Fall Java-Aufruf, CLI, Ergebnis
und beabsichtigte Abweichung oder verbleibende Lücke festhalten.

### 6. Reihenfolge und Abnahme

| Schritt | Nachweis vor dem nächsten Schritt |
|---|---|
| 1. Referenz und Ausgabeziel | Aufgelösten Raster-Stand festhalten. Alte Aufrufe kompilieren und mit expliziten Vorgaben vergleichen. `slope`, dann alle 23 Verfahren über Java und CLI schreiben. Jede Option mit Vorgabe, messbarer Wirkung und Fehlerfall prüfen. |
| 2. Formate und COG | Classic TIFF, BigTIFF und COG lesen und schreiben. Rechteckige Blöcke, ungerade Abmessungen, einzelne und mehrere Bänder, Masken, endliches NoData, NaN und RGBA abdecken. Direkten und temporären Lauf vergleichen. Ohne Overviews darf keine Basisdatei entstehen. |
| 3. HTTP(S) und Fehler | `RasterReader.open(URI)` nutzen. Lokalen Range-Server, Teilabrufe und Fehlerfälle prüfen. Quellschutz, konkurrierende Ziele, Schreibabbruch und Aufräumen für beide COG-Wege nachweisen. |
| 4. Arbeiter und Kacheldateien | Serielle Referenz mit 2 und 4 Arbeitern, verschiedenen Blöcken und versetzten Fenstern wiederholt vergleichen. Kacheldateien und Wiederanlauf prüfen. Migration und Lastmessungen abschliessen. |
| 5. Distribution und Dokumentation | Auslieferung ausserhalb des Quellbaums ausführen. Handbuch, Hilfe, Beispiele und Prüfprotokoll mit den tatsächlich unterstützten Optionen abschliessen. |

**Korrektheit.** Kleine JUnit-Fälle offline. Analytische Ebene, flache
Exposition, 359°/1°, Quelle mit ungleichen Zellweiten, Band 1 mit
Scale/Offset, Hindernis hinter der Fenstergrenze, NoData-Loch und
Quellrand mit und ohne `--compute-edges` bei passenden Verfahren.
Bei identischen fachlichen Eingaben exakt gleiche gültige Basiswerte und
Gültigkeit unabhängig von Block, Threadzahl, Ablage und Transport fordern.
Mit GDAL die COG-Struktur, Gitter, Typen, Einheiten, Masken, Alpha und
jede Übersicht lesen. Sollwerte für die Reduktion unabhängig stufenweise
bilden. Randgruppen und ausschliesslich ungültige Gruppen einschliessen.
Abweichungen mit Anzahl, Maximum und Position protokollieren.

**Fernzugriff und Fehler.** Ein lokaler Server liefert eine Datei grösser
als der Lesecache. Für einen kleinen Ausschnitt echte `Range`-Anfragen,
`206`, Bereiche, Anzahl und übertragene Bytes prüfen. Weniger als die ganze
Datei übertragen. Ergebnis mit lokaler Quelle vergleichen. HTTPS mit
geprüftem Zertifikat separat abnehmen. Volle `200`-Antwort, falschen
`Content-Range`, geänderten ETag, abgeschnittene Antwort, Timeout und
Abbruch während eines zweiten Passes simulieren. Keine vertraulichen
URL-Teile in Fehlermeldungen. Bei Fehler Exit-Code 1 und Meldung auf
stderr prüfen. Keine offenen Reader, Worker, Teilziele oder temporären
Dateien nach dem Lauf. Auch eine schreibgeschützte bzw. volle Ablage testen.

**Last.** Ein synthetisches unkomprimiertes Float32-Raster von
8193 × 8195 Zellen blockweise erzeugen. Neigung mit `-Xmx128m` schreiben
und stichprobenweise samt Rand prüfen. Bei grösserer Fläche und gleichem
Block den Speicherverlauf vergleichen. Auf grösseren festen Ausschnitten
von swissALTI3D und swissSURFACE3D Raster zunächst direkt und temporär mit
einem Arbeiter vergleichen, dann die Arbeiterzahl bei identischem Schreibweg
variieren. Auch direkt parallel messen. Je Lauf Eingabe mit Prüfsumme,
Fenster, Auflösung, Parameter, Hardware, JDK, Heap, Block, aktive Threads,
Cache-Zustand, Aufwärmphase und Wiederholungen festhalten. Lese-, Rechen-
und Schreibzeit trennen. Median und Streuung, CPU, Zellen/s, Spitzen-RSS,
gleichzeitig gehaltene Fenster, Verhältnis gelesener zu ausgegebenen Zellen,
I/O- und HTTP-Bytes, Ergebnisgrösse und temporären Spitzenbedarf berichten.
Parallelität nur mit reproduzierbarem Zeitgewinn bei gleicher Ausgabe und
begrenztem Speicher ausliefern.

**Auslieferung.** Die vorhandenen Aufgaben in [build.gradle](../build.gradle)
verwenden. Mit JDK 25 für Java 21 bauen.

```sh
./gradlew clean check installDist javadoc docImages distZip
repo="$(mktemp -d)"
./gradlew publishMavenJavaPublicationToMavenLocal -Dmaven.repo.local="$repo"
```

- In einem isolierten lokalen Maven-Repository JAR, Quellen, Javadoc,
  POM, Gradle-Metadaten und ZIP mit Klassifikator `bindist` prüfen.
  Ein separates Maven-Projekt mit Java 21 und nur `ch.so.agi:terrain-java`
  als direkter Fachabhängigkeit mit demselben `-Dmaven.repo.local="$repo"`
  kompilieren und ausführen. Die benötigten
  Raster- und CRS-Snapshots über das geprüfte Repository auflösen.
- ZIP in einen frischen Pfad mit Leerzeichen entpacken. Lizenz, Startskripte
  und Laufzeit-JARs prüfen. Hilfe, Neigung, COG und einen Fehlerfall mit
  installierter und entpackter CLI ausserhalb des Projekts ausführen.
  Ergebnisse mit dem Java-Verbraucher vergleichen. Native Image und
  externe Veröffentlichung bleiben separat.
- Gemeinsame Optionen einmal im englischen Handbuch dokumentieren und aus
  den Fachseiten verlinken. Vorhandene Rezepte für Neigung und Occlusion
  um ausführbare Java- und CLI-Varianten erweitern. Den Vergleich von
  Basis und Übersicht mit fester Skala aus lokalen Daten bebildern.
  Pro Algorithmus ein bis drei Beispiele beibehalten. README, Javadoc,
  CLI-Hilfe und Navigation abgleichen. Alle Bilder zweimal mit
  `./gradlew docImages` erzeugen, SHA-256 vergleichen und den
  [Biblios-Build](../README.md#handbuch) prüfen. Ergebnisse und offene
  Punkte in [implementation-log.md](implementation-log.md) festhalten.

## T3.1 – Geländeveränderung, Abtrag und Auftrag

**[Umgesetzt und geprüft](implementation-log.md#t31--geländeveränderung-abtrag-und-auftrag).**
Zwei Aufnahmen derselben Oberfläche auf demselben Gitter
liefern zwei getrennt nutzbare Ergebnisse. `difference` zeigt für jede
Zelle die Höhenänderung in Metern. `cut-fill` bilanziert Abtrag und
Auftrag über ein Fenster. Beide lesen die Höhenmodelle in der Reihenfolge
**alt, neu**. Die Reihenfolge bestimmt das Vorzeichen. Eine Schwelle
betrifft ausschliesslich die Bilanz.

### 1. Befunde aus T2.5 und Raster Java

- [Terrain](../src/main/java/ch/so/agi/terrain/internal/Terrain.java)
  prüft in T2.5 ein Höhenband und liest gepufferte Nachbarschaften.
  `padding(0, step)` bedeutet eine Randzelle. Die Differenz braucht exakt
  die beiden Werte an derselben Position. Auch die vier Ecken und ein
  1 × 1-Raster müssen ohne Randoption funktionieren.
- [TerrainWriter](../src/main/java/ch/so/agi/terrain/internal/TerrainWriter.java)
  kann für COGs denselben Block zweimal berechnen. Kacheldateien können
  leere Kerne auslassen oder erst mit einer späteren ID beginnen.
  Eine dort mitgeführte Volumensumme wäre vom Ausgabeformat abhängig.
  Die Bilanz bekommt einen eigenen, einmaligen Durchlauf über die Basisdaten.
- [RasterOperations.calc](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/src/main/java/ch/so/agi/raster/RasterOperations.java#L132-L208)
  vergleicht die Gitter und rechnet mit Rohwerten. Fehlende vertikale
  Angaben sind dort zulässig. Nicht endliche Rechenergebnisse werden NaN.
  Terrain prüft den Höhenbezug beider Epochen, wendet die jeweilige
  Skalierung an und meldet einen Rechenüberlauf. Für den Vergleich mit
  `raster calc` die physikalische Umrechnung in der Formel ausschreiben.
- Die [Solothurner Ausschnitte](../examples/fixtures/README.md) haben
  dasselbe Gitter und keinen vertikalen EPSG-Code im GeoTIFF.
  swissALTI3D 2025 ist ein Geländemodell, swissSURFACE3D Raster 2023
  ein Oberflächenmodell. Gebäude und Vegetation würden die Bilanz
  verfälschen. Für reproduzierbare Beispiele eine zweite Aufnahme auf
  Basis von swissALTI3D simulieren. Die Vergleichbarkeit der Oberfläche,
  Aufnahmemethode und Lage bleibt fachlich zu beurteilen.

### 2. Aufrufe und Parameter

```sh
terrain change difference alt.tif neu.tif delta.tif
terrain change cut-fill alt.tif neu.tif

terrain change difference alt.tif neu.tif ausschnitt.tif \
  --old-band 1 --new-band 0 --vertical-epsg 5728 --window 20,30,256,128 \
  --cog --tile 128,128 --threads 4
terrain change cut-fill alt.tif neu.tif \
  --old-band 1 --new-band 0 --vertical-epsg 5728 --window 20,30,256,128 --threshold 0.5
```

In `ch.so.agi.terrain.change` bündelt `Change.between` die beiden
geprüften Eingaben. Die Java-API verwendet das bestehende
`Morphometry.ElevationBand`. Ein Aufrufer kann mehrere Ausschnitte oder
Schwellen mit demselben Paar prüfen. Er hält beide Quellen bis zum letzten
Aufruf offen und unverändert. Der Aufrufer schliesst die Quellen selbst.

```java
var pair = Change.between(oldDem, newDem);
RasterSamples delta = pair.difference(window);
pair.writeDifference(window, Path.of("delta.tif"));
Change.CutFill balance = pair.cutFill(window);
```

```java
var pair = Change.between(new ElevationBand(oldDem, 1),
        new ElevationBand(newDem, 0), 5728);
var window = new Window(20, 30, 256, 128);
var writer = new RasterWriter.Options(RasterWriter.Container.AUTO, true,
        TiffCompression.DEFLATE, 1, 128, 128, RasterWriter.Overview.NEAREST, false);
var target = TerrainOutput.file(Path.of("ausschnitt.tif")).withWriter(writer).withThreads(4);
pair.writeDifference(target, window);
var balance = pair.cutFill(window, 0.5);
```

| Gilt für | Java | CLI | Bedeutung, Vorgabe und Grenzen |
|---|---|---|---|
| Beide | `between(oldDem, newDem)` | `<old> <new>` | Zwei offene `RasterSource` bzw. lokale Dateien oder HTTP(S)-URLs, Pflicht. Die erste Quelle ist die Ausgangslage. Keine Sortierung anhand von Dateinamen oder Zeitstempeln. |
| Beide | `between(oldBand, newBand)` mit je einem `ElevationBand` | `--old-band <index>`, `--new-band <index>` | Pro Quelle unabhängig ab 0, Vorgabe jeweils 0. Auch zwei verschiedene Bänder derselben Quelle sind zulässig. |
| Beide | `between(oldBand, newBand, int verticalEpsg)` | `--vertical-epsg <code>` | Gemeinsamer bestätigter vertikaler EPSG-Code als positive ganze Zahl. Pflicht, wenn er auf mindestens einer Seite fehlt. Ohne Vorgabe aus den zwei eindeutigen Deklarationen bestimmen. |
| Beide | `RasterGrid.Window` | `--window <col>,<row>,<width>,<height>` oder `--bounds <west>,<south>,<east>,<north>` | Java verlangt das Ausgabefenster, CLI verwendet standardmässig das ganze Gitter. T1-Regeln für positive Überdeckung und gültige Indizes. Beide Quellen verwenden dasselbe Fenster. |
| `difference` | `difference(window)`, `writeDifference(window, path)`, `writeDifference(target, window)` | `<output>` | In Java wahlweise Speicher oder Datei. Die CLI verlangt ein neues lokales Ziel. Ein Float64-Band `elevation_difference` in `m`. |
| `difference` | `TerrainOutput` | [Ausgabeoptionen aus T2.5](output.adoc) | Alle Optionen für numerische Raster einschliesslich `--threads` und `--cog-temp` mit ihren bisherigen Vorgaben. `average` mittelt gültige Differenzen. `--nodata` gilt nur auf der Ausgabeseite. |
| `cut-fill` | `cutFill(window)`, `cutFill(window, double thresholdMetres)` | `--threshold <metres>` | Endliche absolute Schwelle ≥ 0 m, Vorgabe 0 m. Nur Änderungen mit `abs(delta) > threshold` tragen ihr volles Volumen bei. |
| `cut-fill` | `Change.CutFill` | stdout | Ein Bericht für das gesamte gewählte Fenster. Kein Ausgabepfad, keine TIFF- oder Workeroptionen. T3.1 summiert seriell in fester Reihenfolge. |

`--vertical-epsg` und `--threshold` sind neue fachliche Optionen.
Ein vertikaler EPSG-Code gilt für beide Epochen.
`--band` wäre bei zwei Quellen mehrdeutig. Dieses Flag sowie
`--compute-edges`, `--z-factor`, eine Schwelle für `difference` und
Schreiboptionen für `cut-fill` mit einer konkreten Meldung ablehnen.
Keine implizite Ausrichtung, Umprojektion oder vertikale Transformation.

### 3. Welche Höhen dürfen verglichen werden?

Beide Quellen vor der ersten Zellberechnung und vor dem Anlegen von
Ausgabedateien prüfen. Fehlermeldungen nennen `old` oder `new`, das
betroffene Merkmal und bei einem Konflikt beide Werte.

1. Je Band die [T1-Prüfungen](#bandwahl-und-randregeln) anwenden.
   Nur numerische Höhenbänder, endliche Scale und Offset, Höhen in Metern.
   Fehlt die Bandeinheit, wie bisher Meter annehmen und in der CLI
   mit Epoche und Band auf stderr melden. Eine fehlende Einheit und ein fehlender
   Höhenbezug sind zwei verschiedene Fälle.
   Beim GDAL-Vergleich zeigte sich eine zusätzliche Mehrdeutigkeit.
   Hat ein Einzelband weder Scale noch Offset, aber eine Z-Abbildung
   mit einem Faktor ausserhalb von 0 und 1 oder einem Offset ungleich 0,
   bricht T3.1 ab. Die Z-Abbildung ersetzt keine Bandskalierung.
2. Beide Gitter mit `RasterGrid.from` prüfen. Ein nordorientiertes
   projiziertes Gitter in Metern und `MATCH` der horizontalen Komponenten
   über `CrsCatalog` verlangen. Breite, Höhe, `rasterType`, westliche
   und nördliche Aussenkante sowie beide vorzeichenbehafteten Schritte
   müssen wie bei `raster calc` exakt übereinstimmen. Die abgeleiteten
   Aussenkanten validiert `RasterGrid`. Keine Toleranz in Zellbruchteilen.
   Ein kleiner gemeinsamer Ausschnitt heilt kein unterschiedliches
   Quellgitter. Bei Bedarf zuerst explizit mit `raster clip` oder
   `raster align` vorbereiten und die gewählte Interpolation dokumentieren.
3. Den Höhenbezug mit `CrsCatalog.identify(geoKeys)` je Quelle auflösen.
   `verticalDeclared()` und `vertical()` getrennt auswerten.
   Für eine explizite Angabe `resolve(code)`, `Kind.VERTICAL`, Meter
   und nach oben gerichtete Achse prüfen. Der verwendete eingebaute
   [Katalog](https://github.com/edigonzales/crs-java/blob/df66bd8cbdd48e504a1a6c6a5541cd9f51c4a1c7/src/main/resources/ch/so/agi/crs/crs.tsv)
   kennt dafür derzeit EPSG 5728 (LN02) und 5729 (LHN95).
   Keine hart codierte Liste in Terrain.
4. Einen vorhandenen GeoKey 4099 für die vertikale Einheit auch ohne
   CRS-Code prüfen. Abweichende oder fehlerhafte Einheiten ablehnen.
   Bei isoliertem Datum (4098) ohne auflösbare Zuordnung oder einem
   benutzerdefinierten, unauflösbaren CRS die Quelldaten berichtigen
   lassen. Ein Dateiname, ein Freitext oder eine blosse Meterangabe
   belegen kein gemeinsames Datum.

| Alt | Neu | Angabe | Entscheidung |
|---|---|---|---|
| 5728 | 5728 | fehlt oder 5728 | zulässig |
| 5728 | fehlt | fehlt | Fehler mit Hinweis auf `--vertical-epsg` |
| fehlt | 5728 | 5728 | zulässig, Annahme für `old` melden |
| fehlt | fehlt | 5728 | zulässig, Annahme für beide melden |
| 5728 | 5729 | beliebig | Fehler, auch bei gleicher Einheit |
| 5728 | fehlt oder 5728 | 5729 | Fehler, vorhandene Deklaration bleibt verbindlich |
| deklariert, aber unbekannt oder widersprüchlich | beliebig | beliebig | Fehler, auch bei expliziter Angabe |

Die Regeln gelten symmetrisch. Bei erfolgreicher Ergänzung die betroffenen
Epochen und den wirksamen Code auf stderr nennen. Beide Methoden verwenden
dieselbe Prüfung. Das Differenzraster behält das horizontale Gitter und die
Pixelkonvention. Als relative Höhenänderung hat es keinen vertikalen
CRS-Code, keine geerbte Skalierung und keinen geerbten Offset.

### 4. Differenz und Volumenbilanz

`delta = (rawNew × scaleNew + offsetNew) − (rawOld × scaleOld + offsetOld)`
in Float64. Scale ist standardmässig 1, Offset 0. Je Quelle die Maske und
`metadata.isValidSample(raw)` vor der Umrechnung prüfen. Sobald eine Seite
fehlt, ist die Differenz NaN. Gültige Nullen bleiben erhalten. Nicht endliche
Ergebnisse aus gültigen Eingaben als Rechenfehler melden. Dieselbe Funktion
für Speicher, Schreiben und Bilanz verwenden.

Die horizontale Zellfläche ist `A = stepX × (−stepY)` in m².
Auch bei rechteckigen Zellen und bei `--bounds` zählt jede ausgewählte
Zelle ganz. Bei zwei `PixelIsPoint`-Gittern repräsentiert jeder Messpunkt
die um sein Zentrum liegende volle Rasterzelle. Diese Näherung im Handbuch
erläutern. Ein gemischtes Paar aus `PixelIsPoint` und `PixelIsArea` ablehnen.
Es geht um die projizierte Fläche. Hangneigung und Oberflächenvergrösserung
bleiben ausserhalb der Rechnung.

| Fall bei Schwelle `t` | Fläche | Volumenbeitrag |
|---|---|---|
| Eine oder beide Höhen fehlen | fehlend | keiner |
| `−t ≤ delta ≤ t` | ausgewertet | 0 |
| `delta > t` | ausgewertet | Auftrag `delta × A` |
| `delta < −t` | ausgewertet | Abtrag `−delta × A` |

Die Schwelle ist eine vom Anwender gesetzte Ausschlussgrenze. Sie wird weder
von der Differenz abgezogen noch automatisch aus der Rasterauflösung oder
der Messgenauigkeit geschätzt. Der Vergleich verwendet den ungerundeten
Wert ohne Epsilon. Die Bilanz liest immer die Basisauflösung.

`Change.CutFill` liefert folgende Werte. In der CLI nach erfolgreichem
Abschluss jeweils eine Zeile `name=value` in der Reihenfolge der Tabelle
ausgeben, mit Dezimalpunkt und ohne Rundung für die Darstellung.
Hinweise und Fehler gehen auf stderr. Bei Fehler Exit-Code 1 und kein
Teilbericht auf stdout.

| Feld in Java und CLI | Bedeutung |
|---|---|
| `verticalEpsg` | Bestätigter Höhenbezug der Eingaben |
| `thresholdMetres` | Verwendete Schwelle in m |
| `validCells`, `missingCells` | Gemeinsam gültige bzw. fehlende Zellen als `long` |
| `validAreaM2`, `missingAreaM2` | Jeweilige Anzahl × A in m² |
| `cutM3`, `fillM3` | Nichtnegative Volumen für Abtrag und Auftrag in m³ |
| `netM3` | Vorzeichenbehaftete Änderung in m³, positiv bei überwiegendem Auftrag |

`validCells + missingCells = (long) width × height`. Bei vollständig
fehlender Überdeckung sind `validCells`, ausgewertete Fläche und alle
Volumen 0, die gesamte Auswahl ist fehlend. Damit ist der Fall von einer
unveränderten gültigen Oberfläche unterscheidbar.

Für Abtrag, Auftrag und Nettoänderung je eine kompensierte Summe
(z. B. Neumaier) über die Beiträge führen. Netto direkt mit Vorzeichen
akkumulieren. Bei grossen fast gleichen Beträgen kann die Subtraktion der
beiden gerundeten Endsummen eine kleine Restmenge verlieren. Fläche,
Produkte und Summen auf Überlauf prüfen. Eine nicht positive oder nicht
endliche Zellfläche ist ungültig. Negative Null im Bericht als 0 ausgeben.

### 5. Implementierungsreihenfolge

1. **Eingaben prüfen.** In `internal` die tatsächlich gemeinsamen
   Bandprüfungen und die Umrechnung aus `Terrain` herauslösen.
   Ein einzelnes Höhenband soll wie bisher auch ohne Höhenbezug für
   eine Neigung verwendbar sein. Nur das Paar verlangt einen bestätigten
   gemeinsamen Bezug. Zunächst `Change.between` und `difference(window)`
   mit kleinen analytischen JUnit-Fällen umsetzen.
2. **Blöcke rechnen.** Je Fenster zweimal `readBand` und bei vorhandenen
   Masken je einmal `readMask` mit identischer Lage und Grösse aufrufen.
   Die Eingaben dürfen unterschiedliche Dateiformate, Blockgrössen,
   Datentypen, NoData-Marker und Skalierungen besitzen. Pro Index genau
   eine Differenz berechnen. Einen Ergebnisblock in Zeilenreihenfolge
   zurückgeben. Kein Puffer, kein Zugriff auf Nachbarn oder Overviews.
3. **Bilanz bilden.** Dasselbe Ergebnis blockweise vor jeder Kodierung
   auswerten. Mit festen 256 × 256 Zellen beginnen, Blöcke zeilenweise
   ab der linken oberen Ecke des gewählten Fensters besuchen. Letzte
   Zeile und Spalte kürzen. Jeweils beide Eingaben, Masken und höchstens
   einen Ergebnisblock halten. Nur Zähler und Summen überleben den Block.
   Eingaben dürfen grösser als der Heap sein. Bei Abbruch oder Lesefehler
   keine Teilsumme zurückgeben.
4. **Datei schreiben.** `TerrainWriter` braucht Blockberechnung und
   Ausgabemetadaten. Diese beiden Aufgaben intern von der bisherigen
   Ein-DEM-Operation trennen, sobald die Differenz sie ebenfalls braucht.
   Typ und Bandzahl aus den Ergebnisdaten ableiten. Die vorhandenen
   Methoden für horizontales Teilgitter, Aufgabenverteilung über Zeilen,
   Abbruch und Speicherprüfung gemeinsam verwenden. Beide Eingabeblöcke
   in der Speicherprüfung berücksichtigen. Schreibpfad, NoData-Kollisionen,
   Quellschutz, Kacheldateien und COG-Ablage an einer Stelle belassen.
   Keine zweite Implementierung von `TerrainWriter`.
5. **CLI anschliessen.** [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
   setzt in T2.5 eine Quelle und einen Zielpfad voraus. Für `change` die
   zwei Quellargumente und den nur bei `difference` vorhandenen Zielpfad
   getrennt lesen. `open`, Fensterauswahl und Ausgabeverarbeitung aus T2.5
   wiederverwenden. Beide Reader mit `try`-with-resources schliessen, auch
   wenn das Öffnen der zweiten Quelle scheitert. `terrain --help`,
   Gruppenhilfe und beide Einzelhilfen mit den richtigen Argumentfolgen
   prüfen. Java-Methoden setzen die fachlichen Vorgaben.
6. **Dokumentieren und abnehmen.** Die [gemeinsame Abnahme](#gemeinsame-abnahme)
   einschliesslich der bestehenden T0–T2.5-Verfahren ausführen.
   Befehle, Prüfsummen, Versionen, Abweichungen und offene Punkte in
   [implementation-log.md](implementation-log.md) protokollieren.
   Flächen an geneigten Oberflächen und Volumen über einer Bezugsebene
   folgen in T3.2.

### 6. Vorversuch mit Raster Java

Unter Temurin 21.0.10 mit den in T2.5 geprüften JARs von
`raster-java@cd952ab` und `crs-java@df66bd8` zwei 2 × 2-GeoTIFFs
mit 2 m Zellweite, EPSG 2056 und 5728 angelegt. Im alten DEM liegt die
Höhe auf Band 1, Band 0 enthält andere Werte. Die Bandnummern im
Rasterausdruck beginnen ebenfalls bei 0. Beide Dateien verwenden
`-9999` als NoData-Marker.

| Band | Rohwerte in Zeilenreihenfolge | Scale | Offset | Höhen in m |
|---|---|---:|---:|---|
| `A[1]` alt | `[100, 100, 100, 100]` | 0,5 | 10 | `[60, 60, 60, 60]` |
| `N[0]` neu | `[84, 78, 80.5, -9999]` | 0,5 | 20 | `[62, 59, 60.25, NoData]` |

```sh
raster calc raw.tif 'N[0] - A[1]' A=alt.tif N=neu.tif
raster calc physical.tif '(N[0] * 0.5 + 20) - (A[1] * 0.5 + 10)' A=alt.tif N=neu.tif
```

Der erste Lauf ergab `[−16, −22, −19.5, NaN]`, der zweite
`[2, −1, 0.25, NaN]`. Beide Ergebnisse enthielten weder Bandeinheit
noch vertikales CRS. Gegenüber einem Raster mit EPSG 5728 akzeptierte
`RasterOperations.calc` eine fehlende Deklaration sowie 5728. Es lehnte
5729 und den hier unbekannten Code 5773 ab. In T3.1 die fehlende
Deklaration ausdrücklich bestätigen lassen.

### 7. Sollwerte und Abnahme

Für die vier Zellen des Vorversuchs sind 12 m² ausgewertet und 4 m²
fehlend. Diese Flächen ändern sich mit der Schwelle nicht.

| Eingabe | Schwelle in m | Abtrag in m³ | Auftrag in m³ | Netto in m³ |
|---|---:|---:|---:|---:|
| alt, neu | 0 | 4 | 9 | 5 |
| alt, neu | 0,25 | 4 | 8 | 4 |
| alt, neu | 0,5 | 4 | 8 | 4 |
| alt, neu | 1 | 0 | 8 | 8 |
| alt, neu | 2 | 0 | 0 | 0 |
| neu, alt mit vertauschter Bandwahl | 0 | 9 | 4 | −5 |

- **Werte und Schwellen.** Die Tabelle einschliesslich identischer
  Rohdifferenzen für alle Schwellen prüfen. Zusätzlich positive und
  negative Werte direkt auf, knapp unter und knapp über der Grenze
  (`Math.nextDown`, `Math.nextUp`). Negative, unendliche und NaN-Schwellen
  ablehnen. Bei gleicher Eingabe nur gültige Nullen oder fehlende Zellen.
  Eine gültige 1 × 1-Zelle von 2 × 3 m mit +1,5 m ergibt 9 m³ Auftrag.
- **Präzision.** Für die exakt binär darstellbaren Fälle bitgleiche
  gültige Werte, gleiche Gültigkeit und exakte Summen verlangen.
  Bei Zellfläche 1 m² und `[2^54, 1, −2^54]` muss netto 1 m³ verbleiben.
  Für weitere Fälle mit nicht exakt darstellbaren Flächen die gerundeten
  Float64-Beiträge unabhängig mit `BigDecimal` exakt summieren.
  Vorab höchstens zwei ULP des einmal auf Float64 gerundeten Referenzwerts
  als Summationsfehler zulassen. Rechenüberlauf separat provozieren.
- **Gitter und Höhenbezug.** Jeden Fall der Entscheidungstabelle testen.
  Verschiebung um eine halbe Zelle und um eine ULP, andere Zellweite,
  Abmessung, horizontales CRS, unaufgelöste Vertikale, Fuss und
  `PixelIsArea` gegen `PixelIsPoint` ablehnen. Bei zwei Punktgittern
  Zellzentren und Fläche nach erneutem Öffnen kontrollieren. Gleiche
  CRS mit unterschiedlichem beschreibendem Text akzeptieren.
- **Gültigkeit.** Maske nur alt, nur neu und beidseits. Getrennte Marker,
  NaN, gültige Null, ungültige Bandindizes, unbenutztes Farb- oder
  Fremdeinheitenband, ganze Lücke und ein nur teilweise gültiges Fenster.
  Ein Lesefehler ist ein Fehler des Auftrags. Keine stillen Nullhöhen.
- **Ausgabe.** `difference` in Java im Speicher, als Datei und über die
  CLI auf identischen Ausschnitten vergleichen. `--window` und `--bounds`,
  zwei ungleiche Quellblockgrössen, 1 und 4 Arbeiter, normale Datei,
  COG direkt und temporär, separate Kerne und endliches NoData prüfen.
  Bei `average` nur gemeinsam gültige Differenzen mitteln. Einen Fall mit
  disjunkten Lücken beider Quellen wählen. Niemals die beiden Epochen
  getrennt mitteln und erst dann subtrahieren.
- **Fehler und Fernzugriff.** Abwechselnd eine und beide Quellen über
  den lokalen HTTP-Range-Server aus T2.5 öffnen. Den zweiten Abruf
  während der Bilanz abbrechen. Beide Eingaben als mögliche Ausgabeziele,
  aliasierte Pfade und vorhandene Dateien schützen. Exit-Code, stdout,
  stderr und Aufräumen prüfen.
- **Last.** Zwei lokal erzeugte Raster grösser als `-Xmx128m` mit
  vorgegebener konstanter Differenz und Lücke über eine Blockgrenze
  verwenden. Bilanz und Dateiausgabe getrennt messen. Gegenprobe mit
  doppelter Fläche bei gleichem Block. Gelesene Zellen pro Quelle,
  gleichzeitig gehaltene Fenster, Laufzeit und Spitzen-RSS festhalten.
  Die Bilanz besucht jede ausgewählte Position je Epoche genau einmal.

### 8. Handbuch und reproduzierbare Beispiele

Die englische Referenz um `change` mit `difference` und `cut-fill`
ergänzen. In `docs/master.adoc` die neue Gruppe einbinden. In
`docs/output.adoc` die Ausgabeoptionen auf Verfahren mit Rasterausgabe
beschränken. README, CLI-Hilfe, Javadoc und Rezepte
gemeinsam nachführen. Je Verfahren zwei verknüpfte Beispiele mit
ausführbarem Java-Code unter `examples/change/` und passenden CLI-Aufrufen.

1. **Vier Zellen nachrechnen.** Zuerst zwei bereits metrische Einzelbänder
   mit bekanntem Höhenbezug und den obigen Höhen verwenden. Die
   Differenz als beschriftetes 2 × 2-Gitter mit Nullpunkt und eigener
   NoData-Farbe zeigen. Daneben Abtrag und Auftrag für 0 und 0,5 m
   auf derselben Volumenskala vergleichen.
2. **Simulierte Erdarbeiten in Solothurn.** Das lokale `solothurn.tif`
   unverändert lassen. Aus den 290 × 242 gültigen Höhen in Float64 eine
   zweite Datei erzeugen. Im gemeinsamen Raster für das Beispiel LN02
   explizit als EPSG 5728 bestätigen. Die Originaldatei von swisstopo
   nennt den Code im [Dateinamen der Quelle](../examples/fixtures/README.md).
   Die erste Aufnahme als reales Geländemodell und die zweite als
   Simulation kennzeichnen. Die folgenden Bereiche verwenden
   `Spalte,Zeile,Breite,Höhe` ab 0. Ausserhalb bleibt die Höhe gleich.

| Fenster | Änderung | Zellzahl | Fläche |
|---|---|---:|---:|
| `40,60,80,80` | −1 m | 6400 | 1600 m² |
| `120,60,60,80` | +0,25 m | 4800 | 1200 m² |
| `180,60,80,80` | +2 m | 6400 | 1600 m² |
| `140,180,20,20` | NoData in der zweiten Datei | 400 | 100 m² |

Im Vorversuch ergaben `raster calc sim-ref.tif 'N - A' A=solothurn.tif N=sim.tif`
und erneutes Einlesen genau diese vier Zellzahlen sowie 52 180 gültige
Nullen. `raster stats` bestätigte 69 780 gültige Zellen, also 17 445 m².
Ohne Schwelle ergeben sich 1600 m³ Abtrag, 3500 m³ Auftrag und 1900 m³
netto. Bei 0,5 m bleiben 1600 m³ Abtrag, 3200 m³ Auftrag und 1600 m³
netto. Den Streifen von +0,25 m in der Differenz sichtbar lassen und
in der Bilanzgrafik zeigen, weshalb sein Beitrag von 300 m³ entfällt.

Alle Abbildungen aus den wirklichen Ergebnissen mit `./gradlew docImages`
erzeugen. Höhenänderung mit einer divergierenden Skala um 0 m darstellen,
Lücken und unter der Schwelle liegende Zellen unterscheidbar halten.
©swisstopo und den simulierten Charakter der zweiten Epoche angeben.
Zwei Läufe per SHA-256 vergleichen. Java- und CLI-Ergebnisse sowie die
gerenderte Biblios-Seite, Links, Einheiten und Navigation prüfen.

## T3.2 – Vermessung

**[Umgesetzt und geprüft](implementation-log.md#t32--vermessung).**
Vier Verfahren in [`Measurement`](../src/main/java/ch/so/agi/terrain/measurement/Measurement.java)
werten ein einzelnes Höhenmodell aus. `profile` liefert Höhen entlang
einer Linie, `surface-area` die geneigte Geländeoberfläche, `volume` das
Volumen oberhalb einer Bezugsebene und `contours` zusammenhängende
Höhenlinien. Wer zwei Aufnahmen vergleichen will, verwendet weiterhin
[`change`](#t31--geländeveränderung-abtrag-und-auftrag).

### 1. Was sich aus dem Bestand übernehmen lässt

- [`Elevation`](../src/main/java/ch/so/agi/terrain/internal/Elevation.java)
  prüft Höhenband, Einheit und projiziertes Metergitter. `Block.valid`
  berücksichtigt Maske und NoData am Rohwert, `Block.metres` wendet
  Scale und Offset einmal an. Die Prüfung der mehrdeutigen Z-Abbildung
  liegt für `change` und `measurement` gemeinsam in `Elevation.survey`. Das Verhalten der
  bisherigen Morphometrie- und Reliefverfahren bleibt erhalten.
- [`RasterGrid`](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/src/main/java/ch/so/agi/raster/RasterGrid.java#L135-L214)
  liefert Zentren, die Zelle zu einer Weltkoordinate und das Fenster
  zu einer BBOX. [`RasterOperations.sample`](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/src/main/java/ch/so/agi/raster/RasterOperations.java#L233-L255)
  liest einen Rohwert der enthaltenden Zelle. Das eignet sich als
  Gegenprobe für `nearest`. [`align`](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/src/main/java/ch/so/agi/raster/RasterOperations.java#L549-L585)
  normiert bilineare Gewichte über die gültigen Nachbarn neu. Im Profil
  sollen Lücken erkennbar bleiben. Dafür die vier Stützwerte direkt
  im gelesenen Fenster prüfen.
- [`Change.cutFill`](../src/main/java/ch/so/agi/terrain/change/Change.java)
  zeigt die blockweise Reduktion mit kompensierten Summen. Die
  Neumaier-Summe liegt gemeinsam in `CompensatedSum`. T3.2 integriert
  zwischen den Messpunkten. Deshalb kann die Fläche desselben Fensters
  kleiner sein als bei der Zellbilanz in T3.1.
- [`TerrainCli`](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  verwendet bei Rasterausgaben mindestens zwei Positionsargumente nach dem Befehl.
  Für `measurement` genügt eine Quelle. `open`, `extent`, Bandwahl und
  Zahlenparser wiederverwenden. Das bestehende TIFF-Schreiben über
  `TerrainOutput` und `TerrainWriter` bleibt unberührt.

### 2. Aufrufe und Parameter

```sh
terrain measurement profile dem.tif --line 100,200,103,200,103,204 --spacing 2
terrain measurement surface-area dem.tif --window 0,0,11,11
terrain measurement volume dem.tif --window 0,0,11,11 --reference-height 500
terrain measurement contours dem.tif --interval 5
```

Für das zweite Band eines Stapels und einen kleineren Ausschnitt
gelten beispielsweise folgende Varianten.

```sh
terrain measurement profile stack.tif --band 1 --line 100,200,110,200 \
  --spacing 0.5 --interpolation nearest
terrain measurement surface-area stack.tif --band 1 --bounds 100,190,110,200
terrain measurement volume stack.tif --band 1 --plane 100,200,500,0.02,0 \
  --vertical-epsg 5728 --bounds 100,190,110,200
terrain measurement contours stack.tif --band 1 --interval 2 --base 0.5
```

Java verwendet `Measurement` mit kleinen verschachtelten Werttypen.
In den Beispielen sind diese importiert. `dem` und `stack` sind offene
`RasterSource`. Der Aufrufer hält die Quellen bis zur Rückkehr offen und
unverändert. Die Ergebnisse benötigen danach keinen Reader.

```java
var line = List.of(new Point(100, 200), new Point(103, 200), new Point(103, 204));
var window = new Window(0, 0, 11, 11);

List<Station> stations = Measurement.profile(dem, line, 2);
Area area = Measurement.surfaceArea(dem, window);
Volume volume = Measurement.volume(dem, window, Plane.horizontal(500));
List<Contour> lines = Measurement.contours(dem, window, 5);
```

```java
var band = new ElevationBand(stack, 1);
var section = List.of(new Point(100, 200), new Point(110, 200));
var extent = RasterGrid.from(stack.metadata()).snapAndClip(new Bounds(100, 190, 110, 200));
var stations = Measurement.profile(band, section, 0.5, Interpolation.NEAREST);
var area = Measurement.surfaceArea(band, extent);
var volume = Measurement.volume(band, extent, new Plane(100, 200, 500, 0.02, 0), 5728);
var lines = Measurement.contours(band, extent, 2, 0.5);
```

| Gilt für | Java | CLI | Bedeutung, Grenzen und Vorgabe |
|---|---|---|---|
| Alle | `RasterSource` oder `Morphometry.ElevationBand` | `<file-or-url>`, `--band <index>` | Eine lokale oder HTTP(S)-Quelle ist Pflicht. Höhenband ab 0 innerhalb der Bandzahl, Standard 0. Immer Basisauflösung. |
| Fläche, Volumen, Höhenlinien | `RasterGrid.Window` | `--window <col>,<row>,<width>,<height>` oder `--bounds <west>,<south>,<east>,<north>` | In Java Pflicht, CLI standardmässig ganzes Raster. Höchstens eine Auswahl. BBOX wie bei `raster clip` auf Zellen mit positiver Überdeckung zuschneiden. Mindestens zwei Spalten und zwei Zeilen nach der Auswahl. |
| Profil | `List<Point> line` | `--line <x0>,<y0>,<x1>,<y1>[,...]` | Pflicht. Mindestens zwei endliche XY-Paare in Quellkoordinaten (m), in Laufrichtung. Benachbarte Punkte müssen verschieden sein. |
| Profil | `double spacingMetres` | `--spacing <metres>` | Pflicht, endlich und > 0 m. Horizontale Stationierung entlang der ganzen Linie. |
| Profil | `Interpolation` | `--interpolation bilinear` oder `--interpolation nearest` | Vorgabe `BILINEAR`. `NEAREST` liest die enthaltende Zelle. |
| Volumen | `Plane.horizontal(z)` | `--reference-height <metres>` | Endliche Höhe im Höhenbezug des DEM. Genau eine der beiden Formen der Ebene ist Pflicht. |
| Volumen | `new Plane(x, y, z, eastSlope, northSlope)` | `--plane <x>,<y>,<z>,<eastSlope>,<northSlope>` | Alternative für geneigte Ebenen. Endlicher Bezugspunkt in m und zwei endliche Anstiege in m/m nach Osten und Norden. Der Punkt darf ausserhalb des Ausschnitts liegen. |
| Volumen | `int verticalEpsg` als letztes Argument | `--vertical-epsg <code>` | Bestätigt den gemeinsamen Bezug von DEM und Ebene. Positiver Code für ein bekanntes, aufwärts gerichtetes metrisches Höhen-CRS. Pflicht bei fehlender Deklaration, sonst muss die Angabe mit der Quelle übereinstimmen. |
| Höhenlinien | `double intervalMetres` | `--interval <metres>` | Pflicht, endlich und > 0 m. Senkrechter Abstand zwischen Niveaus. |
| Höhenlinien | `double baseMetres` | `--base <metres>` | Endlicher Bezug der Höhenfolge im System des DEM, auch negativ. Standard 0 m. |

Kurze Überladungen für `RasterSource` delegieren an die Bandvariante.
Alle optionalen Fachparameter lassen sich auch beim gewählten Band
weglassen. Die CLI verwendet dafür die kurzen Java-Aufrufe. Gleiche
Schreibweise wie bei [`RasterCli`](https://github.com/edigonzales/raster-java/blob/cd952ab980176dec102e66c2f844008a1e1a5f2c/src/main/java/ch/so/agi/raster/RasterCli.java#L21-L40)
für Band, Ausschnitt und die Werte `nearest` und `bilinear`.
`--line` erweitert die Schreibweise eines XY-Paars auf eine Zahlenfolge.
`--profile` ist in Raster Java bereits ein Kompressionsprofil.

Die Linie bestimmt allein den Profilverlauf. `--window` und `--bounds`
beim Profil ablehnen. Keine Schalter für TIFF, Threads, Randfortsetzung
oder Überhöhung. Doppelte, unpassende und unvollständige Optionen mit
Befehls- und Optionsnamen melden. Die Hilfe der Gruppe und jedes
Unterbefehls zeigt die jeweils gültigen Argumente.

### 3. Ergebnisse und gemeinsame Regeln

- `profile` liefert eine unveränderliche Liste von
  `Station(distanceMetres, x, y, elevationMetres)` in Laufrichtung.
  Die CLI gibt CSV mit Kopfzeile
  `distanceMetres,x,y,elevationMetres` aus. Fehlende Höhe ist `NaN`.
  Eine solche Station bleibt in der Folge.
- `surface-area` liefert `Area(validAreaM2, missingAreaM2, surfaceAreaM2)`.
  Die ersten beiden Werte sind horizontale Flächen. Der dritte ist die
  geneigte Oberfläche über dem gültigen Anteil.
- `volume` liefert `Volume(verticalEpsg, validAreaM2, missingAreaM2, aboveM3)`.
  `aboveM3` ist der nichtnegative Rauminhalt oberhalb der Ebene.
  Beide Berichte erscheinen wie `cut-fill` mit einer Zeile `name=value`
  je Feld in der angegebenen Reihenfolge.
- `contours` liefert eine Liste von `Contour(elevationMetres, List<Point> points)`.
  Beide Listen sind unveränderlich. `Point(x, y)` enthält Meter im Quell-CRS.
  CSV-Kopf `lineId,elevationMetres,vertexIndex,x,y`. Eine Zeile je Punkt.
  Beide Indizes ab 0, `lineId` über alle Niveaus fortlaufend.
  Geschlossene Linien wiederholen den ersten Punkt am Ende.
  Keine Treffer ergeben eine leere Liste bzw. nur die Kopfzeile.

Die CLI schreibt das Ergebnis erst auf stdout, wenn die Berechnung
abgeschlossen und die Quelle geschlossen ist. Dezimalpunkt, keine
Rundung für die Anzeige und keine Tausendertrennzeichen. Hinweise
und Fehler auf stderr. Bei ungültigen Eingaben, Lesefehlern,
Überlauf oder Abbruch der Rechnung Exit-Code 1 und kein
Teilresultat. Keine eigene Vektorbibliothek, Dateioption oder
Geometriesprache. Die Ausgabe kann in eine Datei umgeleitet werden.

Ein fehlender Band-Eintrag für die Einheit bedeutet wie in T1 Meter
mit CLI-Hinweis. Für Profil, Fläche und Höhenlinien gelten die Höhen
der Quelle. Einen fehlenden Höhenbezug offenlegen. `volume` vergleicht
mit einer externen Bezugshöhe und übernimmt die strengere Prüfung
aus T3.1, einschliesslich widersprüchlicher GeoKeys. Keine automatische
Umrechnung zwischen LN02 und LHN95.

### 4. Längs- und Querprofile

Die Punktfolge gibt die Achse vor. Für ein Querprofil legt der Aufrufer
die Linie quer zur interessierenden Richtung. Die Länge jedes Abschnitts
ist `hypot(Δx, Δy)` in der Horizontalen. Start bei 0 m. Alle ganzzahligen
Vielfachen des Abstands bis zur Gesamtlänge, sämtliche Stützpunkte und
den Endpunkt in aufsteigender Stationierung ausgeben. Den Takt am
Knick beibehalten. Fällt eine Station genau auf einen Stützpunkt, dessen
Originalkoordinaten einmal übernehmen. Bei einer Schleife dürfen dieselben
Koordinaten mit anderer Stationierung wiederkehren.

Die Station aus `k × spacingMetres` bilden. Keine wiederholte Addition
des Abstands. Segmentlängen kumulieren, mit den regulären Stationen
in einem Durchgang zusammenführen und zwischen den Endpunkten linear
interpolieren. Nicht darstellbare Fortschritte, überlaufende Distanzen
und nicht in eine Java-Liste passende Folgen vor der Allokation ablehnen.

- **Nearest.** `RasterGrid.column(x)` und `row(y)` verwenden. West und
  Nord sind enthalten, Ost und Süd ausgeschlossen. Auf inneren Kanten
  gewinnt die östliche bzw. südliche Zelle.
- **Bilinear.** Zwischen den einschliessenden Zellzentren entlang X
  und Y interpolieren. Die vier Produkte der linearen Gewichte beziehen
  sich auf metrische Höhen. Nur bei positivem Gewicht muss die Stütze
  vorhanden und gültig sein. Am Zentrum reicht ein Wert, auf einer
  Verbindung zweier Zentren reichen zwei. Ausserhalb des von den
  Zentren aufgespannten Rechtecks ist die Höhe unbekannt. Keine
  Extrapolation und kein Auffüllen einer Lücke durch Neugewichtung.
- **Ausserhalb der Quelle.** Für beide Methoden `NaN` bei unveränderter
  Distanz und Lage. Eine teilweise ausserhalb verlaufende Linie wird
  weder abgeschnitten noch neu stationiert. Auch ein durchgehend
  fehlendes Profil behält seine Stationen.

Für aufeinanderfolgende Stationen das zuletzt gelesene Fenster
wiederverwenden. Mit 256 × 256 Zellen beginnen. Die nordwestliche
benötigte Stütze bestimmt den Block im festen Blockraster. Bei
bilinearer Interpolation für östliche und südliche Nachbarn je eine
Zelle mitlesen. Am Quellrand begrenzen. Eine diagonale Linie durch ein
grosses DEM darf keine Kopie ihres umschliessenden Rechtecks erfordern.

### 5. Eine Fläche für drei Verfahren

**Messgebiet.** Für `surface-area`, `volume` und `contours` bilden die
Zentren im gewählten Fenster das Stützpunktgitter. Das Gebiet reicht
vom ersten bis zum letzten Zentrum, auch bei `PixelIsArea`. Bei
`w × h` Stützpunkten und `dx = stepX`, `dy = −stepY` sind es
`(w − 1) × (h − 1)` Rechtecke mit je `A = dx × dy`. Die äusseren
halben Pixel werden nicht extrapoliert. Bei `--bounds` ist dieses
Gebiet aus dem resultierenden Pixelfenster zu bestimmen. Es gibt keinen
zusätzlichen geometrischen Zuschnitt an der BBOX. Für frei geformte
Gebiete kann eine vorhandene Maske die Stützpunkte einschränken.

**Vollständigkeit.** Jedes Rechteck benötigt alle vier Höhen. Bei einer
Lücke zählt einmal `A` zu `missingAreaM2`. Das ganze Rechteck entfällt
für Oberfläche, Volumen und Höhenlinien. Ein fehlender innerer Messpunkt
betrifft bis zu vier Rechtecke. `validAreaM2 + missingAreaM2` deckt die
gesamte horizontale Messfläche ab. Bei ausschliesslich fehlenden Daten
sind gültige Fläche und Messwerte null. Dieses Ergebnis und ein Gebiet
unter der Ebene lassen sich über `validAreaM2` unterscheiden.

**Dreiecke.** Die vier Ecken im Uhrzeigersinn ab Nordwest mit dem
Rechteckmittelpunkt verbinden. Seine Höhe ist das arithmetische Mittel
der vier metrischen Höhen. Die vier Dreiecke haben horizontal je `A/4`.
So erhält keine Diagonale Vorrang. Auch auf einem symmetrischen Sattel
bleibt das Ergebnis unter Spiegelung gleich. Die Interpolation innerhalb
eines Dreiecks ist linear. Auf unebenen Rechtecken kann ein bilineares
Profil zwischen denselben Messpunkten davon abweichen. Dies im Handbuch
an einem Sattel zeigen.

**Oberfläche.** Für die drei lokalen 3D-Punkte `P, Q, M` eines Dreiecks
ist sein Flächenbeitrag `0.5 × norm((Q − P) × (M − P))`. Mit lokalen
Abständen und Höhendifferenzen rechnen. Die Norm mit `Math.hypot`
bilden. Auf einer Ebene `z = a x + b y + c` muss sich über der gültigen
Horizontalfläche `F` exakt die mathematische Fläche
`F × √(1 + a² + b²)` ergeben.

**Volumen.** Die Ebene ist in Weltkoordinaten verankert.
`p(x,y) = z0 + eastSlope × (x − x0) + northSlope × (y − y0)`.
Positive Nordsteigung bedeutet steigende Höhe bei abnehmender Rasterzeile.
Bei einem Teilfenster bleibt der Anker unverändert. Über jedem Dreieck
das positive Stück der Differenz `d = z − p` integrieren.

1. Sind alle drei Differenzen ≤ 0, beträgt das Volumen 0. Sind alle
   ≥ 0, ist es `(A/4) × (d1 + d2 + d3) / 3`.
2. Bei Vorzeichenwechsel das Dreieck an `d = 0` schneiden. Auf einer
   Kante von `i` nach `j` liegt der Schnitt bei `t = di / (di − dj)`.
   Punkte auf der Ebene nur einmal aufnehmen. Es bleibt ein Dreieck
   oder ein Viereck. Das Viereck in zwei Dreiecke teilen.
3. Je Teil die tatsächliche horizontale Teilfläche mit dem Mittel der
   drei Differenzen multiplizieren. An den Schnittpunkten ist `d = 0`.
   Einfach die negativen Eckhöhen auf null zu setzen überschätzt das
   Volumen. Bei einer Ebene, die eine Rampe halbiert, muss nur der
   obere Keil zählen.

Alle Beiträge in Float64 kompensiert summieren. Gültige und fehlende
Rechtecke als `long` zählen, dann mit `A` multiplizieren. Nichtpositive
oder nicht endliche Zellflächen, nicht darstellbare Beiträge und Summen
als Fehler behandeln. Die Referenzhöhe ist keine Unsicherheitsschwelle.

**Blockgrenzen.** Das nordwestliche Zentrum bestimmt den Besitzer
eines Rechtecks. Blöcke von zunächst 256 × 256 Rechtecken in
Zeilenreihenfolge besuchen, jeweils genau eine weitere Stützspalte
rechts und eine Stützzeile unten mitlesen. Letzte Blöcke kürzen.
Die äusseren Zentren der Auswahl sind die Grenze des Messgebiets.
Beispiel für 257 × 257 Rechtecke mit vier Blöcken und überlappenden
Lesefenstern von 257 × 257, 2 × 257, 257 × 2 und 2 × 2 Werten.
Die 66 049 Rechtecke werden genau einmal ausgewertet. Keine
Dreiecksliste für das gesamte DEM anlegen.

### 6. Höhenlinien ohne Kachelnähte

1. **Niveaus.** Für jede ganze Zahl `k` gilt
   `L = baseMetres + k × intervalMetres`. Negative Indizes zulassen.
   Pro gültigem Dreieck nur Kandidaten mit `min(z) < L ≤ max(z)`
   prüfen. Indexgrenzen aus den Höhen ableiten und an den tatsächlich
   berechneten Niveaus kontrollieren. `Math.fma` mit exakt als double
   darstellbarem Index verwenden. Bei nicht unterscheidbaren Niveaus,
   Indexüberlauf oder zu grossem Ergebnis früh mit Hinweis auf
   Intervall und Ausschnitt abbrechen. Keine Schleife mit `L += interval`.
2. **Schnitte.** Eine Ecke mit `z = L` gehört zur oberen Seite.
   Schneide nur Kanten mit einer Höhe unter `L` und der anderen auf
   oder über `L`. Liegt ein Ende genau auf dem Niveau, dessen Koordinate
   direkt übernehmen. Sonst linear bei `t = (L − zi) / (zj − zi)`
   schneiden. Bei zwei verschiedenen Treffern ein Segment erzeugen.
   Ein einzelner Berührpunkt erzeugt keine Linie. Eine horizontale
   Kante auf dem Niveau erscheint genau einmal, wenn wenigstens
   eines der angrenzenden gültigen Dreiecke tiefer liegt. Konstante
   Flächen bleiben leer. Auf der tiefen Seite eines Plateaus entsteht
   dessen Rand. Fehlende Rechtecke erzeugen keine künstliche Böschung.
3. **Identität.** Gitterpunkte über globale Spalte und Zeile kennzeichnen,
   Mittelpunkte über die nordwestliche Ecke mit eigener Kennung.
   Einen Schnitt durch Niveauindex und geordnetes Paar der beiden
   Endpunktkennungen identifizieren. Bei einem exakten Ecktreffer
   zählt die Punktkennung allein innerhalb des Niveaus. Kanten in
   fester Richtung auswerten. Doppelte ungerichtete Segmente und
   Nullsegmente entfernen. Weltkoordinaten weder runden noch mit
   einem frei gewählten Fangradius verbinden.
4. **Linien.** Pro Niveau an Knoten mit Grad ungleich zwei beginnen.
   Jede unbenutzte Kante einmal verfolgen und nur an Grad zwei
   weitergehen. Am nächsten End- oder Verzweigungspunkt stoppen.
   Ein symmetrischer Sattel auf dem Niveau liefert vier Äste mit
   gemeinsamem Endpunkt. Bei einem höheren oder tieferen Mittelpunkt
   bestimmt das Dreiecksnetz die beiden Durchgänge. Übrige Kanten zu
   Ringen schliessen. Kachelgrenzen spielen beim Verbinden keine Rolle.
5. **Reihenfolge.** Niveaus aufsteigend, Punktkennungen in fester
   Reihenfolge (Zeile, Spalte, Punktart), Schnittkennungen nach ihren
   Endpunkten. Bei Verzweigungen ausgehende Nachbarn sortieren.
   Reine Ringe am kleinsten Schlüssel und in Richtung des kleineren
   Nachbarn beginnen. Alle Dreiecksschnitte behalten. Keine Glättung
   oder Vereinfachung. So sind Punktfolgen und IDs unabhängig von
   Blockgrösse und Reihenfolge einer Hash-Tabelle.

Profile benötigen Speicher für das Ergebnis und ein Lesefenster.
Fläche und Volumen benötigen ein Lesefenster und wenige Summen.
Höhenlinien brauchen zusätzlich Speicher für die tatsächlich erzeugten
Knoten, Segmente und Ergebnislisten. Für die erste Fassung den Graphen
im Speicher verbinden und die Grösse beim Einfügen kontrollieren.
Vor der ersten grossen Allokation und während des Wachstums
Einzelgrössen und Gesamtbudget prüfen. Wie in T2.5 höchstens die
Hälfte des JVM-Heaps für die Berechnung ansetzen. Den Platzbedarf
der gewählten Datenstruktur mit einem dichten Testfall unter kleinem
Heap überprüfen. Bei zu grosser Auswahl eine kleinere BBOX oder
grössere Äquidistanz empfehlen. Kein stilles
Abschneiden von Linien und keine externe Sortierinfrastruktur.

### 7. Vorversuch und überprüfbare Sollwerte

Für die Planung den [Solothurner Ausschnitt](../examples/fixtures/README.md)
mit `raster-java@cd952ab` und separat mit GDAL 3.13.3 und NumPy 2.5.3
gelesen. SHA-256 der lokalen Datei
`9bb8459a28eefa01d4ccaa105d389433fef634da416c69495303e034940e1569`.
Die folgenden Werte dienten als Referenzen für die Java-Abnahme.

```sh
dem=examples/fixtures/solothurn.tif
raster info "$dem"
raster stats "$dem" --window 0,0,290,242 --valid-only
raster sample-world "$dem" --xy 2607622.5,1228789.5 --band 0
raster sample "$dem" --col 91 --row 64 --band 0
```

**Profil.** Von `(2607552.5, 1228789.5)` bis `(2607692.5, 1228789.5)`
mit Abstand 5 m entstehen 29 Stationen. Die Linie verläuft genau
zwischen zwei Rasterzeilen. Bei 70 m liegt der Punkt zwischen den
Spalten 144 und 145 sowie den Zeilen 120 und 121.
`raster sample-world` meldete dort `451.1485` als Float32-Text.
Die Tabelle verwendet die eingelesenen Float32-Werte in Float64.

| Station in m | Nearest in m | Bilinear in m |
|---:|---:|---:|
| 0 | 446,87359619140625 | 446,86720275878906 |
| 70 | 451,14849853515625 | 451,3101577758789 |
| 140 | 444,26806640625 | 444,27410888671875 |

**Fläche und Volumen.** Alle 70 180 Werte sind gültig. Die 289 × 241
Rechtecke zu 0,25 m² ergeben 17 412,25 m² horizontal. Bei voller
Zellzählung wie in T3.1 wären es 17 545 m². Im Vorversuch die
Oberfläche unabhängig über die beiden Steigungen jedes Dreiecks
und die positive Teilmenge über ähnliche Dreiecke berechnet.

| Messgrösse | Referenz |
|---|---:|
| Geneigte Oberfläche | 19 221,11676763081 m² |
| Volumen über 446 m LN02 | 34 443,12937123786 m³ |
| Kontrollwert unter 446 m | 26 204,11162717353 m³ |
| Vorzeichenbehaftetes Integral zur Kontrolle | 8 239,017744064331 m³ |

Für die unabhängige Volumenprobe die drei Differenzen sortieren
(`a ≤ b ≤ c`). Bei `a < 0`, `b ≤ 0` und `c > 0` ist das Volumen
je horizontaler Dreiecksfläche `c³ / (3 × (c − a) × (c − b))`.
Bei `a < 0 < b` zum Mittel der drei Werte den Betrag des negativen
Keils `(−a)³ / (3 × (b − a) × (c − a))` addieren. Zur Kontrolle
das Vorzeichen aller Differenzen umkehren und beide Volumen
subtrahieren. Das vorzeichenbehaftete Integral entspricht hier der Summe von
`A × (Mittelpunktshöhe − 446)` aller Rechtecke.

**Linien.** Für 2 m Intervall und Basis 0 die Kanten des gesamten
Ausschnitts in einem separaten Python-Versuch ohne Kachelung gezählt.
Bei 446 m gibt es 2507 verschiedene Segmente, vier Pfade zwischen
End- oder Verzweigungspunkten und 14 reine Ringe. Vier punktförmige
Treffer entfallen. Ein Knoten vom Grad vier liegt in Spalte 91,
Zeile 64 bei `(2607595.75, 1228817.75)`. `raster sample` bestätigt
exakt 446 m. Bei 450 m ergeben sich 1809 Segmente, zwei offene
Linien und zwei Ringe. Diese Zahlen gelten vor jeder Vereinfachung.

### 8. Reihenfolge der Umsetzung und Abnahme

1. **Eingaben und Profil.** Gemeinsame Höhenprüfung gezielt aus
   `Difference` lösen. Alle Tests der T3.1-Z-Abbildung beibehalten.
   `Point`, `Station`, Stationierung und beide Interpolationen umsetzen.
   Erst an einer analytischen Rampe prüfen, dann `measurement profile`
   bis zur CSV-Ausgabe anschliessen.
2. **Oberfläche.** Ausgewähltes Stützpunktfenster in Blöcken lesen.
   Zunächst die geneigte Fläche über die vier Dreiecke bestimmen.
   Zählung von Lücken und Auswahl über `--bounds` mitprüfen.
3. **Volumen.** Auf derselben Zerlegung die Differenzen zur Ebene
   integrieren. Die Prüfung des vertikalen CRS aus T3.1 wiederverwenden.
   Keine zweite konstante DEM-Datei erzeugen.
4. **Höhenlinien.** Erst Niveaus und Einzelsegmente je Dreieck prüfen,
   dann Verbindungen, Ringe und Sättel über Blockgrenzen. Die gemeinsame
   Zerlegung auf die tatsächlich benutzten Schritte beschränken.
   Keine öffentliche Netz- oder Graphen-API.
5. **Dokumentation und Abnahme.** Jedes Verfahren mit den zugehörigen
   Beispielen und Tests abschliessen. Die [gemeinsame Abnahme](#gemeinsame-abnahme)
   einschliesslich der bestehenden Verfahren ausführen. Versionen,
   tatsächliche Abweichungen, Messwerte und offene Punkte im
   [Etappenprotokoll](implementation-log.md) nachführen.

| Prüffall | Erwartetes Ergebnis |
|---|---|
| Profil der obigen 3 m + 4 m langen Linie, Abstand 2 m, `z = (x − 100) + 2(y − 200)` | Stationen `[0, 2, 3, 4, 6, 7]` m mit bilinearen Höhen `[0, 2, 3, 5, 9, 11]` m. Der Knick kommt einmal vor. |
| Abstand gleich oder grösser als die Länge eines geraden Abschnitts | Start und Ende genau einmal. Zusätzlich geschlossene Linie, umgekehrte Richtung, doppelte Nachbarpunkte, NaN und nicht darstellbaren Abstand prüfen. |
| Profil auf Zentrum, Kante und in der äusseren halben Zelle | Stützen mit Gewicht 0 beeinflussen das Ergebnis nicht. Ein fehlender Wert mit positivem Gewicht ergibt NaN. Bei `nearest` Rohwert mit `raster sample-world` vergleichen, dann Bandumrechnung anwenden. |
| 11 × 11 Zentren, Schritt 1 m, `z = x` | 100 m² horizontal und `100 × √2` m² Oberfläche. Dieselbe Rampe um 90° drehen und um eine konstante Höhe verschieben. |
| Dieselbe Auswahl, konstante Höhe 502 m, Bezugshöhe 500 m | 200 m³. Gleiche Höhe und durchgehend tieferes Gelände ergeben je 0 m³ bei 100 m² gültiger Fläche. |
| 3 × 3 konstante Höhen, Schritt 2 × 3 m | 24 m². Eine fehlende Ecke lässt 18 m² gültig und 6 m² fehlend. Bei fehlender Mitte fehlen alle 24 m². |
| Ein Rechteck 2 × 3 m, Westhöhe −1 m, Osthöhe +1 m, Bezug 0 m | 6 m² horizontal, `6 × √2` m² Oberfläche, 1,5 m³ oberhalb der Ebene. Die Nulllinie liegt auf halber Breite. |
| Geneigte Ebene und dazu paralleles DEM 2 m höher | Über 100 m² genau 200 m³. Getrennte Ost- und Nordsteigungen, anderer Anker derselben Ebene und versetzte Teilfenster prüfen. Teilfenster teilen jeweils die letzte Stützzeile oder -spalte. |
| Einheitssattel `[+1, −1 / −1, +1]`, 1 m Schritt | `√5` m² Oberfläche und `1/6` m³ über 0. Vier Äste von den Seitenmitten zum Zentrum. Bei +0,5 und −0,5 m jeweils zwei Pfade mit wechselnder Verbindung. |
| Einzelner Gipfel 2 m im 3 × 3-Gitter, sonst 0 m | Niveau 1 m ergibt einen Ring mit acht Segmenten und neun Punkten. Auf Gipfelhöhe keine Linie. |
| Ebene Rampe über mehrere Blöcke, auch negative Höhen | Schnittposition analytisch lösen. Mit verschobener Basis und festen Intervallen prüfen. Gleiche Linien, IDs und Punktreihenfolge über alle internen Blockgrössen. |
| Plateau, gemeinsame waagrechte Kante, NoData-Streifen und leeres Niveau | Keine doppelten Segmente, kein Sprung über die Lücke, keine künstliche Linie am Rasterrand. Ein konstantes DEM ergibt nur den CSV-Kopf. |

Für das synthetische Profil ein Gitter mit Zellweite 1 m und Zentren
von `(99, 205)` bis `(111, 189)` verwenden. Die Linie liegt vollständig
im interpolierbaren Bereich. Die Linie um 0,25 m nach Osten verschieben.
Die bilinearen Höhen steigen um 0,25 m, die Höhen bei `nearest` bleiben
an allen sechs Stationen gleich.

Die API und die installierte CLI je Verfahren mit Vorgaben, expliziten
Vorgaben, geänderten Parametern und Fehlern vergleichen. Ein skaliertes
zweites Band, Masken, verschiedene NoData-Marker, rechteckige Pixel,
beide Pixelkonventionen, Bandgrenzen, fehlende und widersprüchliche
Höhenbezüge, `--window` gegen `--bounds` und abgebrochene HTTP-Lesevorgänge
abdecken. Dieselben Eingaben mit mehreren TIFF-Blockgrössen schreiben.
Im Test die internen Rechenblöcke unabhängig davon variieren, etwa
1, 7 und 256 Rechtecke pro Seite. Keine öffentliche Option dafür.

**Toleranzen vor der Implementierung.** Stationen auf Eingabepunkten,
binär exakte Sollfälle, Gültigkeit, Zählwerte und Verbindungen exakt.
Für interpolierte XY-Werte höchstens vier ULP je Weltkoordinate bei
den oben gewählten Gittern. Für die Profilhöhen in den Beispielen
höchstens `10⁻⁹ m`, für Flächen und Volumen
`10⁻¹¹ × max(1, Betrag des Sollwerts)` in m² bzw. m³.
Diese Grenzen erlauben unterschiedliche Rechenreihenfolgen der
Referenz und der Java-Berechnung. Sie gelten ausschliesslich im
Vergleichstest. Weder die Zuordnung zu einem Niveau noch das Verbinden
von Linien verwendet einen Toleranzradius.

**Last.** Mit `-Xmx128m` und einem lokal erzeugten Float64-DEM grösser
als der Heap ein langes diagonales Profil, Fläche und Volumen einer
Rampe sowie wenige durchgehende Niveaus messen. Die Fläche bei gleicher
Blockgrösse verdoppeln. Separat ein dichtes Schachbrett mit kleinem
Intervall bis zur kontrollierten Grössenmeldung prüfen. Logische
Lesefenster, mitgelesene Stützen, Zahl der Stationen, Segmente und
Linien, Laufzeit, Spitzen-RSS und Heapgrenze getrennt ausweisen.
Unterbrechung zwischen Blöcken und in langen Schleifen prüfen.
Die erste Fassung arbeitet seriell.

### 9. Handbuch und Beispiele

Die englische Fachreferenz unter `docs/measurement/` und die Rezepte
unter `docs/recipes/measurement/` gegenseitig verlinken. `docs/master.adoc`,
`docs/recipes/index.adoc`, Einstieg, README, Javadoc und CLI-Hilfe
gemeinsam aktualisieren. Java unter `examples/measurement/` und CLI
mit denselben Eingaben und Auswahlen zeigen. Je Verfahren zwei
bebilderte Anwendungen, nach Aufgabe gruppiert.

| Rezept | Fachliche Frage und Darstellung |
|---|---|
| Profil an einer Rampe | Wie bleiben die Stationen am Knick erhalten? Grundriss mit der Linie und Längsschnitt mit beiden Interpolationen, eine Lücke sichtbar lassen. |
| Fläche und Volumen auf einer Ebene | Warum 100 m² Grundfläche, aber `100 × √2` m² Oberfläche? Messpunkte und Dreiecke zeigen, daneben den angeschnittenen Keil über der Bezugsebene. |
| Höhenlinien am Sattel | Drei Niveaus unterhalb, auf und oberhalb des Sattels mit den tatsächlichen Schnittpunkten und verbundenen Ästen zeigen. |
| Solothurn messen | Das Profil von West nach Ost und die 2-m-Höhenlinien auf demselben Ausschnitt darstellen. In einer zweiten Abbildung Grundfläche, geneigte Fläche und Volumen über 446 m LN02 zuordnen. |

Alle Bilder aus den berechneten Werten und Punktfolgen mit
`./gradlew docImages` erzeugen. Für Solothurn die lokale Quelle mit
©swisstopo und den aus den Quelldaten bestätigten Höhenbezug nennen.
Zwei Läufe per SHA-256 vergleichen, das Handbuch mit Thoth Biblios
bauen und Abbildungen, Einheiten, Anker und Navigation prüfen.

**Abgrenzung.** Eine hypsometrische Kurve bleibt eine mögliche
Erweiterung. Dafür wäre die kumulierte horizontale Fläche oberhalb
jeder Höhenklasse zu bilden. Die Schnittpolygone der Volumenrechnung
liefern bei horizontaler Ebene die benötigten Teilflächen. Ein eigener
Befehl, Polygonimport, automatische Querprofilserien und Vektorformate
gehören nicht zu den vier Abnahmefällen dieser Etappe.

## T4 – Sichtbarkeit

**[Umgesetzt und geprüft](implementation-log.md#t4--sichtbarkeit).**
Vier Verfahren in [`Visibility`](../src/main/java/ch/so/agi/terrain/visibility/Visibility.java)
beantworten vier Fragen.

| Verfahren | Frage | Ergebnis |
|---|---|---|
| `horizon` | Wie hoch erscheint das Gelände in jeder gewünschten Richtung und wie weit ist der bestimmende Punkt entfernt? | Liste bzw. CSV |
| `line-of-sight` | Ist das Ziel von diesem Standort aus sichtbar? | Zustand und horizontale Entfernung |
| `viewshed` | Welche Zellzentren sind von einem Standort aus sichtbar? | Raster mit Sichtbarkeitsklassen |
| `cumulative-viewshed` | Von wie vielen Standorten ist jedes Zellzentrum sichtbar? | Raster mit der Anzahl |

Alle vier verwenden dieselbe Geländeoberfläche und dieselbe Geometrie.
Die Einzelabfrage muss für jedes Zellzentrum die Klasse des Viewsheds
reproduzieren. Die kumulative Rechnung muss sich aus den Einzelrastern
erklären lassen. Minimale sichtbare Zielhöhe und visuelle Exposition
folgen in [T8.3](#t83--erweiterte-sichtbarkeit). Sonnenstand und
Schattenmasken gehören zu [T7](#t7--schatten-und-solarenergie).

### 1. Bestand und Entscheidung für das Geländemodell

- [`Elevation.survey`](../src/main/java/ch/so/agi/terrain/internal/Elevation.java)
  wie in T3.2 einsetzen. Projektion, metrische Einheiten, Bandrolle und
  eindeutige Z-Abbildung prüfen. Maske und NoData gelten vor Scale und
  Offset. Höhen über der lokalen Oberfläche benötigen keinen zweiten
  Höhenbezug. In der CLI fehlende Einheit und fehlenden Höhenbezug
  offenlegen. Ein DOM enthält bereits Gebäude und Vegetation.
- [`Horizon`](../src/main/java/ch/so/agi/terrain/internal/Horizon.java)
  rundet für Reliefverfahren Richtungsproben auf Zellzentren.
  [`Columns.horizon`](../src/main/java/ch/so/agi/terrain/internal/Columns.java)
  verwendet die Eintrittsdistanz in eine Säule und begrenzt negative
  Steigungen auf null. Ein 10 m höherer Messpunkt in 10 m Abstand
  auf einem 1-m-Gitter ergibt 45°. Seine Säule beginnt schon bei 9,5 m.
  Beide Modelle bleiben für ihre bisherigen Produkte unverändert.
  Aus T2.3 die Idee des schrittweisen Gitterdurchlaufs übernehmen.
  Keine Sichtentscheidung durch den nächstgelegenen Azimutsektor.
- Die bilineare Oberfläche zwischen Zentren entspricht der Vorgabe von
  [`Profile`](../src/main/java/ch/so/agi/terrain/internal/Profile.java).
  Die Wahl der Stützen und deren Gültigkeit gemeinsam nutzen, soweit
  die konkrete Implementierung identisch ist. Ein gleichmässig
  abgetastetes Profil kann einen schmalen Grat zwischen zwei Stationen
  verfehlen. T4 prüft deshalb jeden durchlaufenen Abschnitt einschliesslich
  möglicher Extremwerte im Innern. Es gibt keinen Schrittweitenparameter.
  Das Dreiecksnetz von T3.2 bleibt auf Fläche, Volumen und Höhenlinien
  beschränkt.
- [`Calculation`](../src/main/java/ch/so/agi/terrain/internal/Calculation.java),
  [`TerrainWriter`](../src/main/java/ch/so/agi/terrain/internal/TerrainWriter.java)
  und [`TerrainOutput`](../src/main/java/ch/so/agi/terrain/TerrainOutput.java)
  für beide Rasterausgaben verwenden. Der Beobachter bleibt in
  Quellkoordinaten fest, auch ausserhalb der Ausgabekachel. Eine
  zellzentrierte `Operation` mit symmetrischem Radiuspuffer würde oft
  grosse unbenutzte Teile der Quelle einlesen.

### 2. Bedienung und Parameter

Aufrufe für den lokalen Solothurner Ausschnitt und ein Mehrbandraster.

```sh
dem=examples/fixtures/solothurn.tif
a=2607610.25,1228789.75
b=2607630.25,1228789.75
terrain visibility horizon "$dem" --xy "$a" --radius 20 --azimuths 0,90,180,270
terrain visibility line-of-sight "$dem" --xy "$a" --target 2607615.25,1228789.75 --radius 20
terrain visibility viewshed "$dem" visible.tif --xy "$a" --radius 20 --window 100,80,81,81
terrain visibility cumulative-viewshed "$dem" count.tif --observers "$a,$b" --radius 20 --window 100,80,81,81
```

```sh
terrain visibility viewshed stack.tif mast.tif --band 1 --xy "$a" --observer-height 12 \
  --target-height 2 --radius 8000 --earth-radius 6378137 --refraction-coefficient 0.13 \
  --bounds 2607600,1228769.5,2607640.5,1228810 --threads 2
terrain visibility cumulative-viewshed "$dem" towers.tif --observers "$a,$b" \
  --observer-height 12,8 --target-height 2 --radius 20
```

Wie bei `Change.between` hält ein kleines unveränderliches Objekt die
geprüfte Quelle und die gemeinsamen Einstellungen. Der Aufrufer hält
die Quelle bis zur letzten Berechnung offen und unverändert.
`Point` ist [`Measurement.Point`](../src/main/java/ch/so/agi/terrain/measurement/Measurement.java),
`ElevationBand` kommt aus `Morphometry`. Neue Ergebnistypen und
`Observer` in `Visibility` verschachteln.

```java
var a = new Observer(new Point(2607610.25, 1228789.75));
var b = new Observer(new Point(2607630.25, 1228789.75));
var target = new Point(2607615.25, 1228789.75);
var window = new Window(100, 80, 81, 81);
var view = Visibility.on(dem, 20);

List<HorizonPoint> skyline = view.horizon(a, List.of(0.0, 90.0, 180.0, 270.0));
Sight sight = view.lineOfSight(a, target);
RasterSamples visible = view.viewshed(a, window);
RasterSamples count = view.cumulativeViewshed(List.of(a, b), window);
view.writeViewshed(a, window, Path.of("visible.tif"));
view.writeCumulativeViewshed(List.of(a, b), window, Path.of("count.tif"));
```

```java
var mast = new Observer(a.position(), 12);
var curved = Visibility.on(new ElevationBand(stack, 1), 8000).withCurvature(6378137, 0.13);
var elevated = curved.lineOfSight(mast, target, 2);
var output = TerrainOutput.file(Path.of("mast.tif")).withThreads(2);
curved.writeViewshed(output, mast, window, 2);
view.writeCumulativeViewshed(List.of(mast, new Observer(b.position(), 8)),
        new Window(0, 0, 290, 242), 2, Path.of("towers.tif"));
```

| Verfahren | Java | CLI | Bedeutung, Gültigkeit und Vorgabe |
|---|---|---|---|
| Alle | `Visibility.on(RasterSource, radiusMetres)` oder `on(ElevationBand, radiusMetres)` | `<file-or-url>`, `--band` | Eine lokale oder HTTP(S)-Quelle in Basisauflösung. Höhenband ab 0, Standard 0. |
| Alle | `double radiusMetres` | `--radius` | Pflicht, endlich und > 0 m. Horizontaler Suchradius um jeden Standort, Rand eingeschlossen. |
| Einzelstandort | `Observer(Point position)` | `--xy x,y` | Pflicht. Endliche Ost- und Nordkoordinate in m, innerhalb der äussersten Zellzentren. Kein Einrasten. |
| Kumulativ | `List<Observer>` | `--observers x1,y1,x2,y2,...` | Mindestens ein XY-Paar wie bei `--xy`. Eindeutige Positionen, auch bei abweichender Höhe. Kein zusätzliches `--xy`. |
| Alle | `Observer(Point position, double heightMetres)` | `--observer-height` | Endliche Augenhöhe ≥ 0 m über dem DEM, Standard 1,7 m wie bei lokaler Dominanz. Kumulativ ein Wert für alle oder je ein Wert pro Standort in Eingabereihenfolge, durch Kommas getrennt. |
| Sichtlinie | `Point target` | `--target x,y` | Pflicht. Zielposition in m mit denselben Lagegrenzen wie der Standort. |
| Sichtlinie und beide Raster | `double targetHeightMetres` | `--target-height` | Endlich und ≥ 0 m über der Zieloberfläche, Standard 0. Für alle Zellen und Beobachter gleich. |
| Horizont | `List<Double> azimuths` | `--azimuths a,b,...` | Pflicht, mindestens ein endlicher, eindeutiger Winkel in [0°, 360°), im Uhrzeigersinn ab Gitternord. Reihenfolge erhalten. |
| Alle | `withCurvature(double earthRadiusMetres)` | `--earth-radius` | Ohne Angabe ebene Rechnung. Ein endlicher positiver Radius in m aktiviert die Krümmungskorrektur. Keine automatische Ellipsoidwahl. |
| Alle | `withCurvature(double earthRadiusMetres, double refractionCoefficient)` | `--refraction-coefficient` | Dimensionslos, endlich in [0, 1], Standard 0. Nur mit Erdradius erlaubt. 1 kompensiert die Krümmung vollständig. |
| Beide Raster | `RasterGrid.Window` | `--window` oder `--bounds` | Java verlangt das Zielfenster, CLI standardmässig ganze Quelle. Höchstens eine Auswahl, BBOX wie bei `raster clip`. |
| Beide Raster | `Path` oder `TerrainOutput` | `<output>` und [Schreiboptionen](output.adoc) | Neues lokales Ziel erforderlich. Standards wie T2.5. Für beide Raster nur `--overview nearest`. |

Die kurzen Java-Methoden delegieren mit den genannten Vorgaben.
Bei beiden Rasterverfahren die Zielhöhe nach dem Fenster ergänzen.
Die einfache Schreibform hat den Pfad zuletzt, die konfigurierbare
Form `TerrainOutput` zuerst. Die CLI ruft bei fehlenden Angaben die
kurzen Überladungen auf. `withCurvature` gibt eine neue Sicht auf
dieselbe Quelle zurück. Im [CRS-Katalog](https://github.com/edigonzales/crs-java/blob/df66bd8cbdd48e504a1a6c6a5541cd9f51c4a1c7/src/main/java/ch/so/agi/crs/CrsCatalog.java#L47)
ist keine grosse Halbachse Teil von `Definition`. Der explizite
Erdradius vermeidet eine versteckte Festlegung für alle Projektionen.

Bei [`RasterCli`](https://github.com/edigonzales/raster-java/blob/ba8ecb92335bad54bd3f3643e2f097885fd9e738/src/main/java/ch/so/agi/raster/RasterCli.java)
und in der lokalen Hilfe sind `--xy`, `--band`, `--window` und
`--bounds` geprüft. `--azimuths`, `--radius` und `--observer-height`
folgen den vorhandenen Terrain-Befehlen. [`TerrainCli`](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
muss die beiden Berichte mit einer und die Rasterbefehle mit zwei
Pfadpositionen erkennen. Die bestehende Optionstabelle enthält bereits
zehn Einträge. Beim Erweitern `Map.ofEntries` verwenden. Keine zweite
Kommandozeilenbibliothek. Gruppen- und Befehlshilfe, doppelte Optionen,
fehlende Werte und ungeeignete Kombinationen prüfen. Keine Überhöhung,
Randfortsetzung, Sektornäherung oder Glättung.

### 3. Gemeinsame Sichtgeometrie

**Koordinaten.** Mit `RasterGrid` von Weltkoordinaten in lokale
Zellkoordinaten wechseln. Positive Nordrichtung bedeutet abnehmende
Rasterzeile. `dx = stepX`, `dy = −stepY` getrennt verwenden. Horizontale
Abstände in Metern mit `hypot` berechnen. Rasterziele liegen immer auf
dem Originalzentrum. Bei freier Lage nur Stützen mit positivem bilinearem
Gewicht verlangen. Auf einer Verbindung zweier Zentren genügen deren
beide Werte, am Zentrum nur einer. Keine Extrapolation bis zum Pixelrand.

**Durchlauf.** Vom Beobachter bis zum Ziel bzw. Radius entlang einer
Geraden laufen. Für den Horizont ist der Richtungsvektor in Ost/Nord
`(sin α, cos α)`. Die vier Hauptachsen exakt setzen. Die Strecke an allen
durchquerten Zeilen und Spalten des *Zentrenrasters* teilen. Beim
Eckdurchgang beide Achsen zugleich fortschalten, Berührungen ohne
Abschnittslänge auslassen. Achsenparallele Strahlen dürfen keine
seitlichen Stützen mit Gewicht null voraussetzen. Nächsten Schnitt
aus der ursprünglichen Strecke und dem ganzzahligen Gitterindex bilden.
Bei Zentrum-zu-Zentrum-Verbindungen die Reihenfolge der Schnittparameter
über ganzzahlige Kreuzprodukte vergleichen. Bei freier Lage Rundungsfälle
am Eckdurchgang mit Tests knapp beidseits absichern.

**Höhe.** Die vier Eckhöhen eines Rechtecks liefern für lokale
Bruchteile u nach Osten und v nach Süden die bilineare Höhe

```text
z = (1−u)(1−v) NW + u(1−v) NE + (1−u)v SW + uv SE
```

Entlang der Geraden sind u und v linear. Die Geländehöhe ist deshalb
pro Abschnitt höchstens quadratisch. In lokalen Distanzen und relativ
zur Augenhöhe rechnen. Weder alle Schnittpunkte noch ein ganzes Profil
pro Ziel speichern. Fehlende erforderliche Stützen auf einem Abschnitt
machen die gesamte Aussage unbekannt, auch hinter einem bekannten
Hindernis. Ein früher Abbruch allein beim ersten Hindernis wäre falsch.

**Krümmung.** Für die horizontale Entfernung s in Metern vom Beobachter
`q = (1 − k) / (2R)` setzen, im ebenen Fall `q = 0`.
Die korrigierte Höhe ist `Z(s) = z(s) − q s²`. Die Korrektur gilt für
Gelände und Ziel. Die Augenhöhe `H = z(0) + observerHeight` bleibt
unverändert. Die quadratische Korrektur entspricht der lokalen Näherung in
[GRASS, adjust_for_curvature](https://github.com/OSGeo/grass/blob/main/raster/r.viewshed/grass.cpp#L44-L70).
Keine geodätische Fernsicht oder wetterabhängige Strahlverfolgung.
Nicht darstellbare Strecken, Koeffizienten oder Ergebnisse als Fehler
melden.

**Sichtlinie.** Für die Strecke D > 0 die Differenz zwischen Oberfläche
und Verbindungsgerade prüfen. Eine numerisch günstige Form mit `t=s/D`
lautet

```text
F(s) = z(s) − ((1−t) H + t (z(D) + targetHeight)) + q s (D−s)
```

Pro Abschnitt mit lokalem Parameter r von 0 bis 1 ist
`F = a r² + b r + c`. Die beiden Endwerte und bei `a < 0` den
Scheitel `−b/(2a)` im offenen Intervall prüfen. Die Differenzen an
den beiden äusseren Enden sind exakt die negativen Zusatzhöhen.
Nur ein **positiver** Überstand verdeckt. Eine reine Tangente bleibt
sichtbar. Bei gleichen XY ist die Entfernung null und die Verbindung
bei gültiger Höhe sichtbar. Keine frei gewählte Sicherheitshöhe und
kein Vergleich gerundeter Winkel. Ein Viewshed führt dieselbe Prüfung
für jedes erreichbare Zielzentrum aus.

**Horizont.** Über `0 < s ≤ radiusMetres` die grösste Steigung
`(Z(s) − H) / s` bestimmen. Negative Horizonte erhalten. Für
`Z(s) − H = A s² + B s + C` liegen Kandidaten an den Abschnittsenden
und bei `s = √(C/A)`, falls A ungleich null, C/A positiv und die
Entfernung im Abschnitt liegt. Alternativ lokal die Gleichung
`s Z′(s) − (Z(s) − H) = 0` lösen. Bei s = 0 und positiver Augenhöhe
ist der Grenzwert negativ unendlich. Bei Augenhöhe null die rechtsseitige
Steigung als Grenzwert mit Entfernung 0 berücksichtigen. Bei gleicher
Steigung die kleinste Entfernung wählen. Erst das Ergebnis mit `atan`
in Grad umrechnen. Die Entfernung bezeichnet den bestimmenden Punkt,
der angeforderte Radius die geprüfte Strecke. Fehlt ein Teil bis zum
Radius, sind Winkel und Entfernung dieser Richtung unbekannt. Andere
Richtungen bleiben davon unabhängig.

### 4. Ergebnis und Gültigkeit

- `horizon` liefert eine unveränderliche Liste von
  `HorizonPoint(azimuthDegrees, elevationDegrees, distanceMetres)`.
  CSV-Kopf `azimuthDegrees,elevationDegrees,distanceMetres`. Eine
  Zeile je Azimut, fehlende Zahlen als `NaN`.
- `line-of-sight` liefert `Sight(state, distanceMetres)`. Die CLI
  schreibt zwei Zeilen `state=...` und `distanceMetres=...` wie bei
  `measurement`. Die horizontale Entfernung bleibt auch für unbekannte
  oder zu weit entfernte Ziele erhalten.
- Beide Berichte ohne Ausgabepfad, Ausschnitt, Threads oder TIFF-Optionen.
  Erst nach erfolgreicher Berechnung und Schliessen der CLI-Quelle
  ausgeben. Dezimalpunkt, keine Anzeigerundung, Hinweise auf stderr.
- Beide Raster mit einem Float64-Band, Einheit `1`, Beschreibung
  `visibility` bzw. `visible_observers`. Horizontales Gitter, Pixelkonvention
  und Fenster erhalten, vertikales CRS wie bei `Elevation.horizontal`
  entfernen. Keine Mittelwertpyramiden für Klassen oder Zählwerte.

| Prüfung in dieser Reihenfolge | Java `State` | CLI `state` | Viewshed |
|---|---|---|---:|
| D > Radius | `OUT_OF_RANGE` | `out-of-range` | −1 |
| Erforderliche Höhe am Standort, unterwegs oder am Ziel fehlt | `UNKNOWN` | `unknown` | NaN |
| Mindestens ein positiver Überstand | `BLOCKED` | `blocked` | 0 |
| Sonst, auch am Standort selbst | `VISIBLE` | `visible` | 1 |

Koordinaten ausserhalb des Zentrenrechtecks sind Eingabefehler.
Ein Standort auf einer Datenlücke ist lagegültig, seine Strahlen sind
unbekannt. Bei einem Horizont am Quellrand fehlt möglicherweise nur
ein Teil der Richtungen. Eine Ausgabekante ist nie eine Sichtgrenze.

**Kumulativ.** Für jede Zelle nur Beobachter innerhalb des Radius
berücksichtigen. Ist keiner in Reichweite, lautet das Ergebnis −1.
Ist wenigstens eine erforderliche Sichtlinie unbekannt, bleibt die
Gesamtzahl unbekannt. Sonst die sichtbaren Beobachter zählen, einschliesslich
der möglichen Anzahl null. Beispiele für die Einzelwerte zweier Standorte
an derselben Zielzelle.

| A | B | Anzahl |
|---:|---:|---:|
| −1 | −1 | −1 |
| −1 | 0 | 0 |
| −1 | 1 | 1 |
| 0 | 1 | 1 |
| 1 | 1 | 2 |
| 1 | NaN | NaN |

NaN ist im Speicher immer unbekannt. Bei Dateiausgabe darf
`--nodata` nur diesen Wert ersetzen. Marker −1 und ganzzahlige Marker
zwischen 0 und der maximalen Anzahl einschliesslich vorab ablehnen.
Gültige reine −1- und Nullkacheln müssen auch bei `--tile-files`
geschrieben werden. Nur vollständig unbekannte Kacheln entfallen.

### 5. Fenster, Speicher und Laufzeit

1. Für Horizont und Sichtlinie ein festes Lesefenster wie bei
   `Profile` wiederverwenden. Mit 256 × 256 Zentren plus östlicher
   und südlicher Stütze beginnen. Keine Allokation über das umschliessende
   Rechteck einer langen Diagonale. Gitterdurchlauf und Auswertung
   benötigen pro Strahl nur den laufenden Abschnitt und das Ergebnis.
2. Für die Raster einen gemeinsamen internen Rechenkern auf
   `Calculation` aufbauen. Je Ausgabeblock die Beobachter nacheinander
   abarbeiten und das Ergebnis direkt im selben Array fortschreiben.
   Startwert −1. Unbekannt bleibt unbekannt. Keine Sammlung vollständiger
   Einzelviewsheds. Einen Standort überspringen, wenn sein Abstand zum
   nächsten Punkt des Zielrechtecks den Radius übersteigt. Für verbleibende
   Ziele die tatsächlichen Distanzen prüfen.
3. Als ersten einfachen Lesepfad pro aktivem Standort den Ausgabeblock
   mit dem umschliessenden Quadrat des Suchkreises schneiden. Das
   benötigte Eingaberechteck umfasst diesen Schnitt und den Beobachter,
   nach aussen bis zu den bilinearen Stützen erweitert. Alle Verbindungen
   liegen darin. Einmal pro Block und Standort lesen und zwischen den
   Zeilenarbeitern teilen. Den Kreis am Quellrand begrenzen, Wege bis zum
   Beobachter auch ausserhalb von `--bounds` vollständig berücksichtigen.
4. Vor dem Lesen Dimensionen, Arraygrenzen und Speicher mit geprüfter
   `long`-Arithmetik prüfen. Ausgabe, Rohband, Maske und etwaige
   metrische Kopie zusammen auf die halbe Heapgrenze begrenzen. Für
   lange diagonale Verbindungen, deren Rechteck das Budget überschreitet,
   denselben fensterweisen Lesepfad wie bei der Sichtlinie einsetzen.
   Pro aktivem Arbeiter dessen Puffer berücksichtigen. Leseausnahmen
   aus Arbeitern bis zum Aufrufer weiterreichen. Fehlt schon Platz für
   Ausgabe und Arbeitspuffer, mit Grössenangabe und Hinweis auf kleinere
   Ausgabe oder weniger Threads abbrechen. Interrupts auch innerhalb
   langer Strahlen prüfen. Keine still gekürzte Sichtweite.
5. Korrektheit zuerst mit einem Arbeiter sichern, danach
   `Calculation.rows` nutzen. Arbeit pro Sichtlinie proportional zur
   Zahl durchlaufener Rechtecke. Auf quadratischem Gitter kann bei
   doppeltem Radius die Zahl der Ziele etwa um Faktor vier und die
   Arbeit um Faktor acht wachsen. Das ist ein zu messender Aufwand.
   Keine Winkelquantisierung, globale Indexstruktur oder zweite
   Sichtmethode ohne Genauigkeits- und Lastvergleich.

### 6. Vorversuch mit den lokalen Realdaten

Am 21. Dezember 2026 separat mit GDAL 3.13.3 und NumPy 2.5.3 gerechnet.
Beide [Solothurner Ausschnitte](../examples/fixtures/README.md) stammen
von ©swisstopo. 290 × 242 Werte, EPSG 2056, Schritt 0,5 m, Band 0,
keine Lücken. Die Datensätze stammen aus verschiedenen Jahren.
Der Unterschied zeigt die Wirkung der gewählten Oberfläche und erlaubt
keine isolierte Aussage über die Ursache eines Hindernisses.

| Eingabe | SHA-256 |
|---|---|
| `solothurn.tif`, swissALTI3D | `9bb8459a28eefa01d4ccaa105d389433fef634da416c69495303e034940e1569` |
| `solothurn-dsm.tif`, swissSURFACE3D Raster | `45f344fc8c58c6e8b6d06a98fffa6906da6b0a4e2800ce161cc3c312864d4807` |

A liegt in Spalte 120, Zeile 120, B in Spalte 160, Zeile 120.
Koordinaten wie in Abschnitt 2. Augenhöhe 1,7 m, Zielhöhe 0 m,
Radius 20 m, ebene Geometrie. `raster sample` bestätigt für A
454,0329 bzw. 454,04 m in der Float32-Textausgabe.

**Unabhängige Rechnung.** Für Verbindungen zwischen Zentren alle
Schnittparameter als Brüche mit gemeinsamem Nenner aus den beiden
ganzzahligen Indexdifferenzen bilden, sortieren und Duplikate entfernen.
Auf jedem Teilstück die Geländehöhe am Anfang, in der Mitte und am Ende
bilinear bestimmen. Die Differenzen zur Sichtlinie seien L, M und U.
Das Vergleichspolynom hat `a = 2(L + U − 2M)`, `b = U − L − a`,
`c = L`. Endwerte und inneres Maximum auswerten. Für die vier
achsparallelen Horizonte genügen in der ebenen Rechnung die 40
Zentren je Richtung, da die Höhe dazwischen linear verläuft.

| Azimut ab A | Geländemodell, Winkel / Distanz | Oberflächenmodell, Winkel / Distanz |
|---:|---:|---:|
| 0° | −4,113117258166° / 20 m | 24,998927865779° / 17,5 m |
| 90° | −7,425833120916° / 9 m | 66,605047432087° / 3,5 m |
| 180° | −5,221363177264° / 19,5 m | −5,215671892396° / 19,5 m |
| 270° | −5,105922093867° / 20 m | 31,971044187214° / 12 m |

Das Ziel in Spalte 130, Zeile 120 liegt 5 m östlich von A. Auf dem
Geländemodell ist das Ziel sichtbar. Auf dem Oberflächenmodell ragt
die Oberfläche bei 3,5 m um 8,873987426758 m über die Sichtlinie.
Die Verbindung A–B ist auf beiden Modellen verdeckt und liegt genau
auf der Radiusgrenze.

**Sollzahlen für `--window 100,80,81,81`.** Jede Zeile umfasst
6561 Zielzentren einschliesslich des jeweiligen Standorts. Die
BBOX in Abschnitt 2 wählt dieselben Zellen aus. Kein unbekanntes Ziel.

| Raster | Standort | Ausserhalb | 0 | 1 | 2 |
|---|---|---:|---:|---:|---:|
| Geländemodell | A | 2486 | 1202 | 2873 | – |
| Geländemodell | B | 2486 | 1670 | 2405 | – |
| Geländemodell | A und B | 380 | 929 | 5226 | 26 |
| Oberflächenmodell | A | 2486 | 2081 | 1994 | – |
| Oberflächenmodell | B | 2486 | 2499 | 1576 | – |
| Oberflächenmodell | A und B | 380 | 2614 | 3564 | 3 |

[`verify.py`](../src/test/reference/verify.py) prüft alle 39 366 Rasterwerte
gegen eine unabhängige Rechnung mit ganzzahligen Zählern und Nennern.
Die Abnahme korrigiert die westliche Horizontdistanz des DOM auf 12 m.

### 7. Umsetzung und Abnahme

Die Schritte bauen innerhalb von T4 aufeinander auf. Je Schritt zuerst
den analytischen Test, dann Java, CLI und das passende Rezept ergänzen.

1. **Sichtlinie.** Lage, Einheiten, Höhen und Bereich prüfen. Mit
   geraden Profilen starten, den Durchlauf für schräge Strecken und die
   quadratische Prüfung ergänzen. Krümmung und Refraktion anschliessen.
   Vor dem Rasterlauf das Verhalten bei fehlenden Stützen festschreiben.
2. **Horizont.** Den gleichen Durchlauf mit Steigungsmaximum auswerten.
   Azimutfolge, negative Winkel, gleiche Maxima, echte Quellränder und
   den Grenzwert am Standort prüfen. CSV nach dem Muster von T3.2.
3. **Viewshed.** Rasterziele an dieselbe Sichtlinie anschliessen.
   Zunächst fensterweise im Speicher, dann als Datei mit den Schreibwegen
   von T2.5. Jeder Klassenwert muss mit dem Einzelaufruf übereinstimmen.
4. **Kumulative Sichtbarkeit.** Dieselbe Schleife für mehrere Beobachter
   verwenden. Die Reihenfolge darf keine Zelle ändern. Bei einem Standort
   muss das Ergebnis einschliesslich der Gültigkeit dem Viewshed entsprechen.
5. **Gesamtabnahme.** [Gemeinsame Abnahme](#gemeinsame-abnahme),
   Referenzvergleich, Last, Handbuch und [Protokoll](implementation-log.md).
   Erst dann den Stand oben anpassen.

| Analytischer Prüffall | Erwartung |
|---|---|
| Ebene, Radius 10 m, Augenhöhe 1,7 m | Horizont `atan(−1,7/10)` in Grad am Radius. Alle gültigen Ziele im Kreis sichtbar. Bei Augenhöhe 0 ergibt sich 0° mit Grenzdistanz 0. |
| Auge bei 100 m, Grat bei 110 m in 10 m Entfernung, sonst 100 m | 45° bei 10 m. Diesseits und auf dem Grat sichtbar, dahinter am Boden verdeckt. In 20 m Abstand Zielhöhe 20 m tangierend sichtbar, 19 m verdeckt, 21 m sichtbar. |
| Zwei gleich hohe Winkel bei 5 und 10 m | Der nähere Punkt bestimmt die Horizontdistanz. Bei verkürztem Radius nur das erreichte Teilstück verwenden. |
| Einheitsquadrat mit Nordwest und Südost 0 m, übrige Ecken 2 m | Auf der Diagonale ist `z(t) = 4t(1−t)`. Zwei Endhöhen von 0,75 m sind trotz tiefer Eckwerte verdeckt. Bei 1 m reine Tangente. |
| Ebene, beide Endhöhen 1 m, D = 8000 m, R = 6 400 000 m | Eben sichtbar. Mit k = 0 beträgt die Wölbung in der Mitte 1,25 m, verdeckt. Mit k = 0,25 sind es 0,9375 m, sichtbar. Mit k = 1 wie eben. |
| Dieselbe Ebene, Horizont bis 8000 m bei k = 0 | Das Maximum liegt bei `√(2R)` = 3577,708764 m und −0,032029311117°. Es muss auch zwischen zwei Zentren gefunden werden. |
| 2 × 3 m Zellschritte, je ein Schritt nach Osten und Norden | Zielentfernung `√13` m, Azimut `atan2(2,3)`. Genau auf dem Radius eingeschlossen, unmittelbar darunter ausser Reichweite. |
| Lücke am Auge, unterwegs, hinter einem Grat, am Ziel oder neben einer Achse | Innerhalb des Radius unbekannt bei benötigter Stütze. Eine seitliche Lücke mit Gewicht null bleibt wirkungslos. Ausserhalb des Radius stets −1. |
| Teilfenster rechts eines ausserhalb liegenden Beobachters und Kamms | Bitgleich zum Ausschnitt des Vollrasters. Die Kachelung darf den Kamm nicht entfernen. |
| Zwei Standorte mit ungleichen Höhen | Einzelkarten von Hand zusammenzählen. Alle Fälle aus Abschnitt 4 und eine Umkehr der Standortreihenfolge prüfen. |

**Toleranzen vorab.** Klassen, Zählwerte, Gültigkeit, Reihenfolge
und ganzzahlige Abstände der Achsentests exakt. Für Winkel 10⁻⁹ Grad,
für interpolierte Entfernungen `10⁻⁹ × max(1, D in m)` Meter.
Die Toleranzen decken Rundung der Referenztabellen und die Auswertung
in Float64 ab. Keine Toleranz zur Änderung einer Sichtklasse.
Fälle mit knapper Entscheidung zusätzlich über lokal verschobene
Koordinaten und eine hochpräzise Rechnung prüfen.

**Parameter und Dateipfade.** Je Verfahren Standardaufruf, explizite
Vorgaben, Varianten mit messbarer Wirkung und Fehler in Java und
installierter CLI prüfen. Insbesondere freie Positionen, ein und mehrere
Azimute, 0°/360°, negative oder nicht endliche Höhen und Radien,
Refraktion ohne Krümmung, doppelte Standorte, falsche Höhenanzahl,
Bandgrenzen und unerlaubte Optionen. Skaliertes zweites Band, beide
Pixelkonventionen, interne Masken und unterschiedliche NoData-Marker.
`--bounds` gegen `--window`, TIFF-Blöcke mit 16, 64 und 256 Pixeln,
ungerade Teilfenster, mehrere Threadzahlen, COG direkt und mit
`--cog-temp`, Einzelkacheln und Wiederaufnahme. Alle Bänder, CRS,
Einheiten, Marker und Werte erneut lesen. Geänderte HTTP-Quelle,
Abbruch und bestehendes Ausgabeziel wie in T3.2 absichern.

**GRASS GIS.** Separater Vergleich mit
[`r.viewshed`](https://grass.osgeo.org/grass-stable/manuals/r.viewshed.html).
Der [Vergleich mit GRASS 8.6.0](implementation-log.md#t4--sichtbarkeit)
dokumentiert Abweichungen bei schrägen Sichtlinien. GRASS-Version,
Projekt-CRS, Region, Auflösung und tatsächliche Optionen protokollieren.
Ein quadratisches, lückenloses Raster in Metern mit Standort im Zentrum
einer Zelle verwenden. Die Region bleibt für alle Läufe auf der vollen
Quelle. Erst nach der Rechnung den gemeinsamen Ausschnitt auswerten.

```sh
g.region raster=dem
r.viewshed -b input=dem output=flat coordinates=2607610.25,1228789.75 \
  observer_elevation=1.7 target_elevation=0 max_distance=20
r.viewshed -bcr input=dem output=curved coordinates=2607610.25,1228789.75 \
  observer_elevation=1 target_elevation=1 max_distance=8000 refraction_coeff=0.13
```

Für den zweiten Lauf vorab ein ausreichend grosses Testgitter um denselben
Standort als `dem` laden und `g.region raster=dem` wiederholen. Dieselbe grosse Halbachse als `--earth-radius`
angeben. Zusätzlich nur Krümmung mit `-bc` prüfen. Beim binären
Vergleich die gemeinsame Reichweite und Gültigkeit separat maskieren.
Zuerst die nicht tangierenden Achsenfälle auf Ebene und Kamm exakt
prüfen. Bei schrägen Strahlen auf Realdaten die vollständige
Kreuztabelle, Anzahl und Position abweichender Zellen berichten.
Unterschiede durch Interpolation oder Gleichstandsregeln an den
konkreten Strahlen nachrechnen. Offene Abweichungen benennen.

**Last.** Auf einem lokal erzeugten grösseren Float64-Gitter unter
`-Xmx128m` eine lange diagonale Sichtlinie und einen
entfernten Beobachter ausserhalb des Kerns prüfen. Für Radien 64, 128
und 256 Zellen mit einem und zwei Beobachtern auf ebenem und bewegtem
Gelände messen. Rechenzeit und Schreiben getrennt, je ein Warmlauf und
drei Wiederholungen. Zahl der Ziele im Radius, durchlaufene Abschnitte,
logische Lesefenster und Werte, Durchsatz, Heap und Spitzen-RSS angeben.
Fensterwechsel und Laufzeit für einen und mehrere Arbeiter vergleichen.
Bei wiederholten Fernzugriffen erst messen, dann über weitere gepufferte
Fenster entscheiden. Keine Laufzeitabhängigkeit von GRASS oder GDAL.

### 8. Handbuch und Beispiele

Englische Referenz pro Verfahren unter `docs/visibility/`, gemeinsame
Regeln unter `[[visibility]]` und Aufgaben unter
`docs/recipes/visibility/`. Referenz und Rezepte gegenseitig verlinken.
`docs/master.adoc`, `docs/recipes/index.adoc`, `docs/getting-started.adoc`,
`docs/output.adoc`, README, Javadoc und CLI-Hilfe gemeinsam nachführen.
Java unter `examples/visibility/` mit denselben Eingaben wie die CLI.
Die folgenden vier Rezepte ergeben je zwei Anwendungen pro Verfahren.

| Aufgabe | Verfahren und Abbildung aus dem tatsächlichen Lauf |
|---|---|
| Über den Kamm blicken | Horizont und Sichtlinie. Profil mit Auge, 45°-Hindernis, verdecktem und tangierendem Ziel. Winkel und Entfernungen beschriften. |
| Gelände und Oberfläche in Solothurn vergleichen | Horizont und Viewshed ab A. Gleiche Achsen für beide Horizontkurven, dieselbe Klassenlegende für beide Karten. ©swisstopo, beide Aufnahmejahre und Modellarten angeben. |
| Zwei Standorte beurteilen | Viewshed und kumulative Sichtbarkeit. Karten A, B und Summe nebeneinander. Standorte markieren, unbekannt und ausser Reichweite separat darstellen. |
| Reichweite und Erdkrümmung prüfen | Sichtlinie und kumulative Sichtbarkeit. Auf dem 8-km-Testgitter den Höhenunterschied zur Sichtlinie und die Zählwerte für ebene und korrigierte Geometrie zeigen. |

Alle Abbildungen mit `./gradlew docImages` aus lokalen Eingaben erzeugen.
Zwei Läufe über SHA-256 und die mit Thoth Biblios gerenderte Seite auf
identische Bilddateien, Anker, Navigation, Beschriftungen und Einheiten
prüfen. Für T4 waren keine Änderungen an Nachbarprojekten nötig.

## T5.1 – Senken und Abfluss

**[Umgesetzt und geprüft](implementation-log.md#t51--senken-und-abfluss).** Die erste
globale Berechnung in Terrain Java behandelt ein vollständiges
Höhenraster. Eine Aufbereitung ist eine fachliche Entscheidung.
Ein gefülltes Gewässer, ein durchbrochener Damm und eine unveränderte
Mulde können drei verschiedene Abflussnetze ergeben. Die Originalhöhen
bleiben bei allen Aufrufen erhalten.

| Verfahren in `terrain hydrology` | Eingabe | Ergebnisband | Einheit |
|---|---|---|---|
| `depression-depth` | DEM | `depression_depth` — nötige Anhebung bis zum Überlauf, sonst 0 | m |
| `fill-depressions` | DEM | `filled_elevation` — auf Überlaufhöhe angehobenes DEM | m |
| `breach-depressions` | DEM | `breached_elevation` — DEM mit eingeschnittenen Abflusswegen | m |
| `flow-direction` | unverändertes, gefülltes oder durchbrochenes DEM | `d8_direction` — ein Zielnachbar oder 0 | 1 |
| `flow-accumulation` | vollständiges D8-Richtungsraster | `contributing_cells` oder `contributing_area` einschliesslich der Zielzelle | 1 oder m² |

Die positive Tiefe identifiziert Senken. Das Binärbild folgt aus
`depth > 0`. Füllvolumen ist die Summe der Tiefen mal Zellfläche.
Für einen begrenzten Eingriff die **tatsächlichen** Höhenänderungen
summieren. Keine automatische Korrektur vor D8, kein implizites
Auffüllen nach einem Durchbruch. Abfluss über die Geländeoberfläche
beschreibt weder Wassermengen noch Überflutungstiefen. Einzugsgebiete,
Netze und TWI behandelt [T5.2](#t52--einzugsgebiete-und-gewässernetz),
verteilte Abflüsse in [T6.2](#t62--erweiterte-hydrologie).

### 1. Bedienung und Parameter

Die ersten drei Befehle lesen unabhängig dasselbe DEM.
Die letzten beiden verwenden bewusst die vollständig gefüllte Variante.

```sh
dem=examples/fixtures/solothurn.tif
terrain hydrology depression-depth "$dem" depth.tif
terrain hydrology fill-depressions "$dem" filled.tif
terrain hydrology breach-depressions "$dem" breached.tif --max-depth 0.25 --max-length 2
terrain hydrology flow-direction filled.tif direction.tif
terrain hydrology flow-accumulation direction.tif cells.tif
terrain hydrology flow-accumulation direction.tif area.tif --unit m2 --window 210,241,1,1
```

Java-API in [`Hydrology`](../src/main/java/ch/so/agi/terrain/hydrology/Hydrology.java).
Die fünf Berechnungen liefern jeweils ein fertiges `Hydrology.Result`.
Java kann damit ohne temporäre Dateien weiterrechnen.

```java
var terrain = Hydrology.on(dem);
var depth = terrain.depressionDepth();
var filled = terrain.fillDepressions();
var directions = Hydrology.on(filled).flowDirection();
var counts = Hydrology.flowAccumulation(directions);
RasterSamples outlet = counts.samples(new Window(210, 241, 1, 1));
directions.write(Path.of("direction.tif"));
counts.write(TerrainOutput.file(Path.of("cells.tif")).withThreads(2), window);
```

```java
var terrain = Hydrology.on(new ElevationBand(stack, 1), NoDataEdge.OUTLET);
var limited = terrain.fillDepressions(0.25);
var cut = terrain.breachDepressions(new BreachLimits(OptionalDouble.of(0.25), OptionalDouble.of(2)));
var raw = terrain.flowDirection(Flats.STOP);
var area = Hydrology.flowAccumulation(directionFile, 0, Unit.M2);
area.write(window, Path.of("area.tif"));
```

| Verfahren | Java | CLI | Bedeutung, gültige Werte, Vorgabe |
|---|---|---|---|
| DEM-Verfahren | `on(RasterSource)`, `on(ElevationBand)` | `<file-or-url> --band <index>` | Lokale oder HTTP(S)-Quelle in Basisauflösung. Höhenband ab 0, Standard 0. |
| Senken und D8 mit Weiterleitung über Ebenen | zusätzlich `NoDataEdge` bei `on` | `--nodata-edge barrier\|outlet` | `barrier` schliesst Lücken gegen Abfluss ab. `outlet` öffnet gültige Nachbarzellen zur Lücke hin. Standard `barrier`. |
| Auffüllen | `fillDepressions(double maxDepthMetres)` | `--max-depth` | Grösste erlaubte Anhebung in m je zusammenhängender Senke. Endlich ≥ 0, ohne Angabe unbegrenzt. |
| Durchbrechen | `BreachLimits.maxDepthMetres()` | `--max-depth` | Grösste erlaubte Absenkung einer Zelle je vorgeschlagenem Weg in m. Endlich ≥ 0, ohne Angabe unbegrenzt. |
| Durchbrechen | `BreachLimits.maxLengthMetres()` | `--max-length` | Gesamter horizontaler Weg in m vom Start bis zum Ziel. Endlich > 0, ohne Angabe unbegrenzt. Beide Grenzen unabhängig kombinierbar. |
| Richtung | `flowDirection(Flats)` | `--flats route\|stop` | `route` leitet über gleiche Höhen zu einem Gefälle oder offenen Rand weiter. `stop` beendet jeden Weg ohne tieferen Nachbarn. Standard `route`. |
| Akkumulation | `flowAccumulation(RasterSource, int band, Unit)` oder `flowAccumulation(Result, Unit)` | `<file-or-url> --band <index>` | D8-Codes ab Band 0, Standard 0. Keine Höheneinheit, Skalierung oder automatische Erkennung des Eingabetyps. |
| Akkumulation | `Unit.CELLS`, `Unit.M2` | `--unit cells\|m2` | Zellzahl als Standard oder horizontale Einzugsfläche in m². |
| Alle | `Result.samples(Window)`, `write(Window, Path)`, `write(TerrainOutput, Window)` | `--window` oder `--bounds`, `<output>` | Nur Ausgabe begrenzen. Ohne Auswahl ganze Quelle. Für die gesamte Karte `samples()` und `write(Path)`. |
| Alle Dateien | `TerrainOutput` | [Schreiboptionen](output.adoc) | Neue Datei oder Kachelverzeichnis. Für Richtungen und Akkumulation nur `--overview nearest`. |

Die Kurzformen setzen die Vorgaben in Java. Für die Akkumulation
genügen `flowAccumulation(directionFile)` bzw. `flowAccumulation(directions)`.
Alle drei Varianten von `on` haben eine Form mit Randregel als letztem
Argument. `BreachLimits` enthält zwei `OptionalDouble`.
`breachDepressions()` setzt beide leer.
Grenzen einschliesslich Gleichheit prüfen. Tiefe 0 lässt das DEM
unverändert. Eine Tiefengrenze gilt ausschliesslich beim Eingriff.
`depression-depth` zeigt stets den ganzen Befund. Bei `stop` endet
auch eine Zelle neben einer Lücke ohne Gefälle mit Code 0, unabhängig
von der Randregel. Keine Option für einen konstanten künstlichen
Höhenversatz, keine Richtungsauswahl ausser D8 und kein `--compute-edges`.

`on` bindet eine geprüfte Quelle. Sie bleibt bis zum Abschluss der
Berechnung offen und unverändert. Das fertige Ergebnis hat ein eigenes
Gitter und eigene Werte. `on(Result)` akzeptiert ausschliesslich
aufbereitete Höhen, `flowAccumulation(Result)` ausschliesslich Richtungen.
Ohne explizite Wahl die Randregel des Höhenergebnisses übernehmen.
Bei Dateiübergabe die gewünschte Randregel erneut angeben.
`samples` liefert eine veränderbare Kopie in Zeilenfolge.
Eine Ausgabe oder Änderung dieser Kopie darf die nächste Rechnung
nicht beeinflussen. Keine allgemeine Verarbeitungskette oder
weitere Implementierung von `RasterSource`.

### 2. Anschluss an den vorhandenen Code

- [`Elevation.survey`](../src/main/java/ch/so/agi/terrain/internal/Elevation.java)
  prüft DEM, Bandrolle, metrische Projektion, Höhenbezug und eindeutige
  Z-Abbildung. Maske und NoData am Rohwert prüfen, dann Scale und Offset
  genau einmal anwenden. Fehlende Höheneinheit und fehlendes vertikales
  CRS wie in T4 auf stderr melden. Ungültige Zellen bleiben ungültig.
- Für Richtungsdaten den Rohwert des gewählten Bandes lesen. Nur
  numerisches, dimensionsloses Band (Einheit fehlt oder `1`),
  Scale 1, Offset 0, kein RGB oder Alpha. Projektion, Meter und
  Gitterlage wie beim DEM prüfen. Den gemeinsamen Teil der Band-
  und Gitterprüfung aus `Elevation` erst beim zweiten Aufrufer lösen.
  Keine Annahme «fehlende Höhenangabe bedeutet Meter» für Codes.
- Ein Float64-Band je Ausgabe, intern NaN für fehlende Werte.
  Bei den beiden neuen **Höhenmodellen** den vorhandenen Höhenbezug
  und die Pixelkonvention erhalten. Mit `RasterGrid.of` die Lage des
  Ausgabefensters neu bilden. Keine alte Z-Skalierung oder Bandumrechnung
  mitschreiben. Für Tiefe, Richtungen und Akkumulation wie bei
  `Elevation.horizontal` nur das horizontale CRS übernehmen.
  Bandnamen gemäss Tabelle, Flächeneinheit im Dateiband `m2`.
- [`TerrainCli`](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  um Gruppe, fünf Befehle, Einzelhilfe und passende `OPTIONS` ergänzen.
  Bei `flow-accumulation` gehört `--unit` in den befehlsspezifischen
  Eintrag, damit der bisherige Parser für `SlopeUnit` unberührt bleibt.
  Vor der lokalen Geländeberechnung verzweigen. `open`, `extent`,
  `output`, `decimal` und die Auswahl von Enum-Werten weiterverwenden.
  Argumentfolge und Schreibweise von `--band`, `--window`, `--bounds`
  und den gemeinsamen Schreiboptionen mit der lokalen Hilfe und
  [`RasterCli` bei `ba8ecb9`](https://github.com/edigonzales/raster-java/blob/ba8ecb92335bad54bd3f3643e2f097885fd9e738/src/main/java/ch/so/agi/raster/RasterCli.java)
  abgeglichen. Terrain behält seine dokumentierten Schreibvorgaben.
  Alle Indizes beginnen bei 0. Keine Aliasse.
- [`Calculation`](../src/main/java/ch/so/agi/terrain/internal/Calculation.java)
  und [`TerrainWriter`](../src/main/java/ch/so/agi/terrain/internal/TerrainWriter.java)
  bekommen für die Ausgabe das **bereits berechnete** Gesamtergebnis.
  `calculate` kopiert nur den angeforderten Block. Der Writer ersetzt
  NaN beim Kodieren direkt im Puffer. Daher nie das Originalarray
  herausgeben. Auch beim zweiten Lesedurchlauf eines direkten COGs,
  bei `--cog-temp`, `--tile-files` und `--start-tile` bleibt es bei einer
  globalen Rechnung je Aufruf. Ein fester Puffer um die Ausgabekachel
  kann das Einzugsgebiet nicht erfassen.

**Ausschnitte.** An derselben Zelle müssen Zellzahl und Einzugsfläche
bei Vollbild, Fenster und BBOX übereinstimmen. Ein ausgeschnittenes Richtungsraster
kann Pfeile über seinen Rand und unerkannte Zuflüsse von aussen haben.
Beim CLI-Export solcher Ausschnitte oder Einzelkacheln auf stderr darauf
hinweisen. Für die Weiterverarbeitung die vollständige Richtungskarte
verwenden und erst die Akkumulation zuschneiden. Ein vorher mit
`raster clip` ausgeschnittenes DEM definiert ein neues Rechengebiet
mit eigenem offenem Rand. Verlorene Zuflüsse lassen sich daraus
nicht rekonstruieren.

### 3. Senken erkennen und behandeln

**Rechengebiet.** Die acht Nachbarn eines Zentrums in fester Reihenfolge
durchlaufen, auch diagonal über eine Ecke. Kein Umbruch zur nächsten
Zeile. Jede gültige Zelle am echten Quellrand kann ausleiten. Bei
`--nodata-edge outlet` gilt das zusätzlich für jede gültige Zelle mit
mindestens einem ungültigen Nachbarn. In beiden Fällen fliesst kein
Pfeil in eine ungültige Zelle. Bei `barrier` kann eine gültige Insel
ganz ohne Auslass bleiben. Für die drei Senkenverfahren dann mit
Quellspalte und -zeile sowie Hinweis auf die Randregel abbrechen.
Ein vollständig ungültiges DEM ergibt ein vollständig ungültiges
Raster. Eine einzeilige oder einspaltige Quelle besteht nur aus Rand.

**Überlaufhöhe.** Für jede gültige Zelle i mit Höhe zᵢ ist Fᵢ das
kleinste mögliche Maximum der Höhen entlang eines Wegs zu einem
offenen Rand. Die Tiefe ist Fᵢ − zᵢ. Das erfasst auch verschachtelte
Mulden. Die Tiefe gibt die vollständige Anhebung bis zur Entwässerung
des Gebiets an. Ein lokaler Sattel kann tiefer liegen.

1. [Priority-Flood nach Barnes, Lehman und Mulla](https://arxiv.org/abs/1511.04463)
   an allen gültigen offenen Zellen starten. Diese in Zeilenfolge
   mit F = z einfügen. Kleinste F zuerst entnehmen, bei Gleichstand
   früheste Einfügung. Die Reihenfolge ist für den Durchbruch relevant.
2. Jeden noch unbesuchten gültigen Nachbarn j in D8-Reihenfolge mit
   Fⱼ = max(Fᵢ, zⱼ) einfügen und sofort als besucht markieren.
   Das erste Erreichen genügt, weil spätere Entnahmen kein kleineres
   F haben können. Für Durchbrüche den Vorgänger i und die
   Einfügereihenfolge behalten. Die Vorgänger führen immer zu einer
   früher eingefügten Zelle. Keine rekursive Suche.
3. Erreichte und gültige Zellen zählen. Erst nach erfolgreicher Prüfung
   Tiefe, Füllung oder Durchbruch ableiten. Für die Tiefe genügen
   Subtraktion und Überlaufprüfung. Bereiche mit Tiefe 0 bleiben gültig.

**Auffüllen.** Unbegrenzt direkt F ausgeben. Mit Tiefengrenze jede
achtfach zusammenhängende Gruppe positiver Tiefe auf demselben
Überlaufniveau betrachten. Nur wenn ihre grösste Tiefe höchstens
`--max-depth` beträgt, die **ganze** Gruppe auf F anheben. Sonst
unverändert lassen. Kein Abschneiden einzelner Tiefen, keine Neigung
auf den entstandenen Ebenen. Die Ebenenregel von D8 übernimmt die
Weiterleitung.

**Durchbrechen.** Ein deterministischer Einschnitt entlang des
Überlaufwegs. Die Entscheidung minimiert die höchste zu überwindende
Geländehöhe zum offenen Rand. Sie garantiert weder den kürzesten Weg
noch das kleinste Aushubvolumen.

1. Auf dem ursprünglichen DEM zusammenhängende Bereiche exakt gleicher
   Höhe suchen. Hat ein Bereich weder tieferen Nachbarn noch offenen
   Rand, bildet er einen Senkenboden. Auch eine einzelne Tiefstelle zählt. Die zuerst von Priority-Flood erreichte Bodenzelle
   bestimmt den Start. Damit entsteht je Boden ein Weg.
2. Den Vorgängern bis zur **ersten ursprünglich tieferen** Zelle oder
   bis zum offenen Rand folgen. Das zuerst erreichte Ziel einschliessen.
   Auf der ganzen Strecke die Höhe höchstens auf die Starthöhe absenken.
   Bereits tiefere Stellen bleiben erhalten. Ein ebenes Gerinne genügt
   für `--flats route`.
3. Vor der Änderung am Originalprofil die grösste nötige Absenkung und
   die Summe der horizontalen Schrittlängen bis einschliesslich Ziel
   prüfen. Überschreitet der Weg eine Grenze, entfällt er vollständig.
   Keine Suche nach einem Ersatzweg. Zugelassene Wege im Ergebnis
   über das Minimum kombinieren. Überschneidungen ändern die Prüfung
   der anderen Kandidaten nicht. Jeder Eingriff bezieht sich auf das
   Original. Eine abgewiesene Senke kann durch einen anderen zulässigen
   Weg mitentwässert werden.
4. Nach unbegrenzter Aufbereitung muss bei `route` auf jedem gültigen
   Weg ein offener Auslass erreichbar sein. Bei gesetzten Grenzen
   verbleibende Senken ausweisen, etwa durch erneute Tiefenberechnung.
   Die künstliche Rinne beschreibt eine Modellannahme. Durchlässe und
   tatsächliche Gewässerlagen sind aus dem DEM allein nicht bekannt.

### 4. D8-Richtung und Akkumulation

**Kodierung und Gleichstand.** Die Reihenfolge beginnt im Nordosten und
läuft im Uhrzeigersinn. Der zuerst geprüfte Nachbar gewinnt bei exakt
gleichem positivem Gefälle. Die Codes entsprechen der Standardbelegung
von [WhiteboxTools D8Pointer](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/d8_pointer.rs).
Keine automatische Umschaltung auf die ebenfalls gebräuchliche
ESRI-Belegung. Dieselben Zahlen können dort andere Nachbarn bezeichnen.

| NW | N | NE |
|---:|---:|---:|
| 64 | 128 | 1 |
| 32 (W) | 0 (Ende) | 2 (O) |
| 16 (SW) | 8 (S) | 4 (SO) |

1. Für jede gültige Zelle das grösste **positive** Gefälle
   `(zᵢ − zⱼ) / Distanz` unter gültigen Nachbarn wählen. Horizontal
   gilt `stepX`, vertikal `−stepY`, diagonal `hypot(stepX, −stepY)`.
   Das gilt auch am offenen Rand. Nur ohne tieferen Nachbarn endet
   der Weg dort mit Code 0. Bei `stop` gilt das überall.
2. Bei `route` alle Zellen mit positivem Gefälle und alle offenen
   Randzellen als Startzellen mit Abstand 0 markieren. Über gleich hohe
   gültige Nachbarn per Breitensuche die kleinste **Zahl der D8-Schritte**
   zu einer solchen Zelle ermitteln. Die Distanz auf einer Ebene ist
   topologisch. Für jede Zelle mit Abstand d > 0 in einem zweiten
   Durchlauf den ersten gleich hohen Nachbarn mit Abstand d − 1 wählen.
   Damit hängt die Richtung bei mehreren Abläufen allein von der
   dokumentierten Reihenfolge ab. Höhen exakt in konvertierten Metern
   vergleichen. Keine Toleranz oder Rundung der Höhen.
3. Hat eine Ebene keinen Ablauf, erhalten alle ihre Zellen 0. Ein
   solches Ende im Innern speichert seine Beiträge. Es entsteht kein
   künstlicher Sammelpunkt. Code 0 an einem offenen Rand steht für
   einen Auslass. In einer gültigen Insel ohne offenen Rand kann D8
   weiterhin die Wege bis zu den lokalen Enden bestimmen. Jeder Schritt
   verringert entweder die Höhe oder bei gleicher Höhe den Abstand
   zum Ablauf. Damit ist der erzeugte Graph zyklenfrei.
4. Vor der Akkumulation das gesamte ausgewählte Richtungsband prüfen.
   Nur 0 und die acht obigen Codes sind gültig. Maske und deklariertes
   NoData zuerst anwenden. Mehrdeutige NoData-Marker aus der Codetabelle,
   nicht deklarierte unendliche Werte, Bruchwerte, kombinierte Richtungen, Pfeile aus dem Quellgitter
   oder in eine Lücke ablehnen. Fehler mit Spalte, Zeile und problematischem
   Wert melden. Ein eingelesener Code 0 ist auch im Innern ein gültiges Ende.
5. Je gültiger Zelle einen Beitrag 1 und die Anzahl direkter Zuflüsse
   initialisieren. Alle Zellen ohne Zufluss in eine FIFO-Warteschlange
   legen. Beim Entnehmen den gesamten Zähler einmal zum Ziel addieren
   und dessen offene Zuflüsse um eins vermindern. Bei 0 einreihen.
   Endzellen behalten ihren Zähler. Falls weniger Zellen verarbeitet
   wurden als gültig sind, einen Zyklus mit einer beteiligten
   Quellposition melden. Keine Teilausgabe, auch wenn der Zyklus
   ausserhalb des angeforderten Fensters liegt.
6. Die Summe aller Endzähler muss der gültigen Zellzahl entsprechen.
   Die *eigene* Zelle zählt mit. Für `m2` erst nach der Akkumulation
   mit `stepX × (−stepY)` multiplizieren. Die horizontale Zellfläche
   gilt auch bei PixelIsPoint. Ein Beitrag ist immer eine volle
   Rasterzelle. Keine Umrechnung in Durchfluss oder spezifische Fläche.

### 5. Speicher und Grenzen

Eine globale Rechnung je Verfahren im Hauptspeicher. Höhe und Ergebnis
liegen in Zeilenfolge. Aus der Quelle blockweise das eine Band und
bei Bedarf die Maske lesen. Kein vollständiges zusätzliches Rohbild.
Die aufwendige globale Reihenfolge bleibt seriell. `--threads` begrenzt
wie bisher die Zeilenarbeiter bei der Ausgabe über `Calculation.rows`.
Schreibblöcke ändern weder Reihenfolge noch Grenzen des Rechengebiets.

- Vor dem ersten grossen Lesezugriff mit geprüfter `long`-Arithmetik
  `N = Breite × Höhe` der **gesamten Quelle** berechnen, je Array
  höchstens `Integer.MAX_VALUE − 8` Elemente. Rohfenster, gleichzeitig
  lebende Arrays, Masken und Zielpuffer je Phase auflisten. Für die
  Berechnung höchstens den halben JVM-Heap verplanen. Arrayköpfe,
  Einlesepuffer und Ersatzpuffer reservieren. Bei einem übergebenen
  Ergebnis dessen Speicher berücksichtigen. Vom Aufrufer zusätzlich
  festgehaltene Raster in der Dokumentation erwähnen.
- Planungswerte pro Zelle bei primitiven Arrays. Höhe und Überlaufhöhe
  je 8 Byte, Index-Heap und Einfügereihenfolge je 4 Byte. Das ergibt
  24 Byte für Priority-Flood. Für Durchbrüche zusätzlich 4 Byte für
  den Vorgänger und 8 Byte für das Ergebnis. Den geleerten Index-Heap
  als Warteschlange für die Bodensuche verwenden. Mit Besuchsmarkierung
  rund 37 Byte je Zelle. Vergleiche Schlüssel im Heap über F und
  Einfügereihenfolge. Keine Objekte je Rasterzelle. Für die Richtung
  genügen Höhen, Ergebnis, Abstand und Warteschlange (24 Byte).
  Akkumulation mit Float64-Codes und Zählern, einem Byte Zuflusszahl
  und einer Indexwarteschlange benötigt 21 Byte. Alle möglichen
  Zellzahlen sind unter der Arraygrenze in Float64 exakt.
- Beispiel 2000 × 2000 bei 37 Byte pro Zelle ergeben schon 148 MB
  vor Reserven. Unter `-Xmx128m` muss ein solcher Auftrag vorab
  mit Verfahren, Dimensionen, Bedarf und Budget scheitern. Mehr Heap
  oder ein bewusst neu abgegrenztes Quellgebiet nennen. Ein kleineres
  Ausgabefenster spart nur Ausgabespeicher. Bei der Dateiausgabe
  zusätzlich die tatsächliche Grösse von `--tile-files` prüfen.
  Unterbrechung auch im Heap, auf langen Wegen und in den
  Warteschlangen abfragen. Nicht darstellbare Höhen, Differenzen,
  Distanzen, Gefälle und Flächen als Fehler melden.
- Richtungs- und Akkumulationslauf sind linear in N. Priority-Flood
  benötigt höchstens O(N log N). Für den Durchbruch kommt die Summe
  aller verfolgten Weglängen in Schritten hinzu. Viele Böden können
  dieselben langen Abschnitte berühren. Diesen Fall eigens messen.
  Eine Plattenlösung, eine zusätzliche Suchstruktur oder parallele
  Abflussberechnung erst bei nachgewiesenem Bedarf planen.

### 6. Vorversuch am Solothurner Geländemodell

Am 21. Dezember 2026 lokal mit Python, GDAL 3.13.3 und NumPy 2.5.3.
[swissALTI3D 2025](../examples/fixtures/README.md), ©swisstopo,
`examples/fixtures/solothurn.tif`, SHA-256
`9bb8459a28eefa01d4ccaa105d389433fef634da416c69495303e034940e1569`.
EPSG 2056, West 2607550, Nord 1228850, 290 × 242 gültige Zellen
à 0,5 × 0,5 m, Band 0. Offener Quellrand, D8 mit `route`, soweit
nicht anders vermerkt. Alle Positionen als Spalte/Zeile ab 0.

**Rechenweg für Sollwerte.** Für F am Rand mit den Originalhöhen,
im Innern mit unendlich beginnen. Verbesserungen von i nach j über
`max(Fᵢ, zⱼ)` in einer einfachen Warteschlange bis zum Stillstand
weitergeben. Zellen dürfen dabei mehrfach besucht werden. Alle
Überlaufhöhen stimmten mit einem zweiten Durchlauf über einen stabilen
Prioritäts-Heap überein. Der zweite Lauf bestimmte die Vorgänger für
den Durchbruch. Für die Akkumulation von jeder gültigen Startzelle
den ganzen Weg einzeln verfolgen und an jeder besuchten Zelle 1
addieren. Diese Rechnung ist unabhängig von der
Akkumulation in Zuflussreihenfolge. Für die konkrete Durchbruchwahl
verwenden Vorversuch und Java-Kern dieselbe Regel.

**Senken.** 2173 zusammenhängende Füllbereiche und 2773 geschlossene
Böden. Ein Füllbereich kann mehrere Böden enthalten. Grösste Tiefe
0,759124755859375 m bei 77/135. Dort steigt die Höhe von
450,81671142578125 auf 451,575836181640625 m. Für den Durchbruch
insgesamt 11 375 geprüfte Wegschritte, höchstens 64 je Kandidat.

| Eingriff | Zugelassene Bereiche bzw. Wege | Geänderte Zellen | Betrag des Volumens in m³ |
|---|---:|---:|---:|
| Auffüllen | 2173 | 7382 | 45,271690368652344 |
| Auffüllen bis 0,25 m | 2170 | 7064 | 33,57395935058594 |
| Durchbrechen | 2773 | 4850 | 32,001495361328125 |
| Durchbrechen bis 0,25 m | 2769 | 4780 | 22,961769104003906 |
| Durchbrechen bis 0,25 m und 2 m Weg | 1849 | 2227 | 4,5561981201171875 |

| Höhenraster | Endzellen gesamt | Davon innen | Grösste Zellzahl | Position |
|---|---:|---:|---:|---|
| Unverändert | 2909 | 2778 | 1158 | 66/241 |
| Aufgefüllt | 147 | 0 | 35280 | 210/241 |
| Aufgefüllt mit `--flats stop` | 7549 | 7402 | 1160 | 66/241 |
| Aufgefüllt bis 0,25 m | 158 | 11 | 34083 | 210/241 |
| Durchbrochen | 150 | 0 | 35217 | 210/241 |
| Durchbrochen bis 0,25 m | 154 | 4 | 35000 | 210/241 |
| Durchbrochen bis 0,25 m und 2 m Weg | 1074 | 925 | 1878 | 224/226 |

Die Endzähler summieren sich in jeder Variante zu 70 180.
Am Auslass 210/241 ergibt das gefüllte Modell 8820 m². Das muss
auch für `--window 210,241,1,1` und
`--bounds 2607655,1228729,2607655.5,1228729.5` gelten. Die Fläche
erfasst nur den Beitrag **innerhalb der gelieferten Quelle**. Der kleine
Ausschnitt erlaubt keine Aussage über das vollständige natürliche
Einzugsgebiet. Der [Referenzlauf](../src/test/reference/verify.py) bestätigt alle Tabellenwerte der Ergebnisraster.

### 7. Umsetzung und Abnahme

Die fünf Schritte einzeln mit einem Handbeispiel beginnen. Jeweils
Berechnung, Java-Aufruf, CLI, Fehlermeldungen und Referenz gemeinsam
fertigstellen. Die [gemeinsame Abnahme](#gemeinsame-abnahme) gilt
zusätzlich. Nur T5.1 bearbeiten.

1. **Senkenbefund.** Den globalen Leseweg, Budgetprüfung und Ausgabe
   für `depression-depth` anlegen. Priority-Flood auf kleinen Rastern
   gegen die Erreichbarkeit vom Rand bei jeder vorkommenden Höhenstufe
   prüfen. Eine Zelle erhält F bei der ersten Stufe, auf der sie
   über gleich hohe oder tiefere Zellen erreichbar wird.
2. **Füllung.** Aus F das neue DEM bilden, Gruppengrenze anwenden.
   Unbegrenzte Füllung ist idempotent, die anschliessende Tiefe überall
   0 auf gültigen Zellen. Physische Höhen und Höhenbezug nach dem
   Schreiben erneut prüfen.
3. **D8 und Akkumulation.** Zuerst alle acht Richtungen und Gleichstände,
   dann Ebenen und Enden prüfen. Den vollständigen Graphen validieren
   und die beiden Einheiten aus denselben Zählern ableiten. Eine
   Kette über die Java-Ergebnisse und über erneut geöffnete Dateien
   muss dieselben Resultate liefern.
4. **Durchbruch.** Vorgänger nur hier speichern. Auswahl, Grenzen und
   gemeinsame Wege am Original messen. Die erzeugten Höhen dürfen
   nirgends steigen. Mit Tiefe, D8 und Akkumulation nachprüfen, ob
   die beabsichtigten Abläufe funktionieren. Nach unbegrenztem
   Durchbruch muss die erneute Senkentiefe überall 0 sein.
5. **Gesamtabnahme.** Realdaten, WhiteboxTools, Speicher, Distribution
   und Handbuch prüfen. Ergebnisse und verbleibende Abweichungen im
   [Etappenprotokoll](implementation-log.md) festhalten. Erst danach
   den Stand am Anfang der Roadmap aktualisieren.

| Analytischer Test | Erwartung |
|---|---|
| 6 × 6 Zellen à 1 m², alle 11 m, mittlere 2 × 2 auf 10 m | Vier Tiefen von 1 m, sonst 0. Füllvolumen 4 m³. Bei Grenze 1 m vollständig füllen, direkt darunter gar nicht. |
| Dieselbe Mulde, zusätzlich 2/1 und 2/0 auf 10 m | Offener Auslass. Tiefe, Füllung und Durchbruch ergeben keine Änderung. |
| Ein Bodenpixel auf 9 m in der geschlossenen Mulde | Bei 1 m Grenze bleibt die ganze Gruppe unverändert. Bei 2 m Grenze sind es 5 m³ Füllung. |
| 5 × 5 auf 14 m, 2/2 auf 10 m, 2/1 auf 11 m, 2/0 auf 9 m, Zellschritt 1 m | Füllung hebt nur 2/2 auf 11 m. Durchbruch senkt nur 2/1 auf 10 m. Weg 2 m, Absenkung 1 m. Jede Grenze einzeln knapp unterschreiten und auf Gleichheit prüfen. |
| Zwei gleich hohe Überläufe, verschachtelte Mulden und zwei Böden mit gemeinsamem Weg | Vorgänger und Start von Hand bestimmen. Gleiche Ausgabe bei umgekehrter Bearbeitung der Böden. Absenkungen nie addieren. |
| Lücke neben der Mulde, gültige Insel hinter geschlossenem NoData-Ring | `barrier` bewahrt die Mulde und meldet die auslasslose Insel bei Senkenverfahren. `outlet` öffnet beide. Maske und Rohmarker gleich behandeln. |
| Zentrum 10 m, Ost 8 m, Süd 7,5 m, übrige Nachbarn 10 m, Zellschritte 2 × 3 m | Ost gewinnt mit 1 gegen 2,5/3. Bei Süd 7 m gewinnt ebenfalls Ost durch Reihenfolge. Nordost 6 m gewinnt mit 4/√13. |
| Ebene mit zwei Abläufen, isolierter Flachboden und reine Ebene bis zum Rand | Kleinste Schrittzahl und feste Richtung bei Gleichstand. Innen ohne Ablauf 0. Auf der offenen Ebene erreicht jeder Weg den Rand. Bei `stop` überall 0 auf der reinen Ebene. |
| Fünf fallende Zellen in einer Zeile, `--tile-files 2,1` | Codes 2,2,2,2,0. Drei Dateien mit 1,2 / 3,4 / 5. Zusätzlich 33 fallende Zellen über drei interne 16er-Blöcke. |
| Zwei Äste zu je zwei Zellen, gemeinsames Ende, 2 × 3 m Zellschritt | Codes je Zeile `8,NaN,8`, `4,NaN,16`, `NaN,0,NaN`. Am Ende 5 Zellen bzw. 30 m², auch bei Ausgabe nur dieser Zelle. |
| Pfeil zum Nachbarn über den Zeilenrand, in eine Lücke, Code 3, 1,5, Zyklen aus zwei oder mehr Zellen | Fehler vor der Ausgabe. Auch einen vom Fensterausschnitt getrennten Zyklus und einen gültigen Zulauf zum Zyklus testen. |

**Genauigkeit.** Gültigkeit, Zellzahlen, Richtungen und geänderte
Positionen exakt vergleichen. Überlauf- und Eingriffshöhen werden aus
Eingabehöhen ausgewählt. Für die binär exakt darstellbaren Testfälle
auch Tiefen und Flächen exakt prüfen. Sonst bei abweichender
Gleitkommareihenfolge für abgeleitete Grössen höchstens
`10⁻¹² × max(1, |Referenzwert|)` in der jeweiligen Einheit.
Entscheidungen an Grenzen, Gefällegleichstände und Ebenen immer ohne
Epsilon prüfen. In [`verify.py`](../src/test/reference/verify.py)
die komplette Solothurner Rechnung aus Abschnitt 6 mit allen
Rasterwerten, Masken und Metadaten nachstellen. Je Raster Zahl,
Betrag und erste Position der Abweichungen melden.

**Ausgabe und Fehler.** Je Parameter Standard, explizite Vorgabe,
wirksame Variante und ungültige Eingabe in Java und installierter CLI.
Zweites skaliertes Höhenband und zweites unskaliertes Richtungsband,
beide Pixelkonventionen, vertikales CRS, internes Maskenloch, NaN,
endliches NoData, negative Höhen und ein vollständig ungültiges Raster prüfen.
Richtungscode 0 und gültige Nulltiefen müssen in Einzelkacheln erhalten
bleiben. Für Richtungsdateien alle neun Codes als NoData-Marker
vorab ausschliessen, auch wenn ein Code im Ausschnitt nicht vorkommt.
Weitere NoData-Kollisionen vor dem Publizieren erkennen, bei
Einzeldateien vor dem ersten Teilbild über das gewählte Ausgabefenster
prüfen. TIFF-Blöcke 16, 64, 256, ungerade Fenster, mehrere Threadgrenzen,
COG direkt und temporär, Einzelkacheln samt Wiederaufnahme, lokale und
veränderte HTTP-Quelle, Interrupt und bestehendes Ziel abdecken.
Die Summe aller Endzähler am vollständigen Raster kontrollieren.

**WhiteboxTools.** Der separate [Vergleich mit v2.4.0](implementation-log.md#whiteboxtools-240)
belegt den Einfluss der offenen Ränder und der Weiterleitung auf Ebenen.
Für eine Wiederholung die gleichen Eingaben und Optionen verwenden.

- [FillDepressions](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/fill_depressions.rs)
  ohne künstliches Gefälle mit der unbegrenzten Füllung vergleichen.
  Tiefe aus der Differenz zum Original bilden. Dateipräzision vor dem
  Vergleich angleichen.
- `D8Pointer` in Standardbelegung gegen `--flats stop` prüfen.
  Bei `route` abweichende Wege über Ebenen separat lokalisieren.
  Anschliessend **derselbe** vollständige Richtungsdatensatz in beiden
  Werkzeugen. [D8FlowAccumulation](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/d8_flow_accum.rs)
  mit `--pntr`, einmal `--out_type=cells`, einmal
  `--out_type="catchment area"`. Kein Logarithmus, kein Clipping.
  Zählweise zuerst an den fünf Zellen bestätigen. So bleibt ein
  Unterschied der Richtungswahl von einem Zählfehler unterscheidbar.
- [BreachDepressions](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/breach_depressions.rs)
  verwendet eine eigene Durchbruch- und Füllstrategie. Am eindeutigen
  Auslass Verlauf, maximale Absenkung, Volumen und verbleibende
  Senken prüfen. Optionale Höheninkremente und Füllschritte offenlegen.
  Unterschiede am konkreten Profil erklären. Für die exakten Terrain-Werte
  gelten der Handfall und die definierte Vorgängerwahl.

**Last.** Zuerst die Werte prüfen. Dann auf dem lokalen DTM und
erzeugten Float64-Gittern mit Gefälle, grosser Ebene und vielen
gemeinsamen Durchbruchwegen messen. Unter `-Xmx128m` mit 1024 × 1024
beginnen, Ablehnung oberhalb des Budgets und grösseren Lauf mit
ausreichendem Heap prüfen. Lesen, globale Rechnung und Schreiben
getrennt messen. Ein Warmlauf, drei Wiederholungen, Median, Streuung,
Zellen pro Sekunde, Heap, Spitzen-RSS, Zahl gelesener Fenster und
Werte, maximale Warteschlange und verfolgte Wegschritte protokollieren.
Denselben Auslass im Einzelpixel und im Vollbild vergleichen.
Mehrere Kachelgrössen, Threadgrenzen und beide COG-Wege dürfen
keine wiederholte globale Berechnung auslösen.

### 8. Handbuch und Beispiele

Englische Referenz unter `docs/hydrology/` mit gemeinsamer Codetabelle,
Skizze der acht Nachbarn, Bedeutung von 0 und NoData, Randregeln,
Speichergrenze und Hinweis zur Gebietsabgrenzung. Referenz und Rezepte
unter `docs/recipes/hydrology/` gegenseitig verlinken. README, Javadoc,
Hilfe, `docs/master.adoc`, Einstieg, Ausgabe und Rezeptindex gemeinsam
nachführen. Vier Aufgaben ergeben je zwei bebilderte Beispiele pro Verfahren.

| Aufgabe | Verfahren und prüfbares Bild |
|---|---|
| Eine Mulde vermessen | `depression-depth`, `fill-depressions`. Geschlossene und offene Mulde, Höhen und Fülltiefe in m, 4 m³ gegenüber 0 m³. |
| Einen Damm behandeln | `fill-depressions`, `breach-depressions`. Profil vor und nach beiden Eingriffen mit identischen Achsen. Wirkung der Tiefen- und Weggrenze. |
| Zwei Äste zusammenführen | `flow-direction`, `flow-accumulation`. Synthetisches Gefälle mit beschrifteten D8-Pfeilen, Zellzahlen und Fläche am Auslass. |
| Einen Abflussweg in Solothurn verfolgen | `depression-depth`, `breach-depressions`, `flow-direction`, `flow-accumulation`. Senkentiefen, Einschnitte und vergleichbare Karten der Akkumulation vor und nach dem Durchbruch. Auslass und Quellrand markieren. ©swisstopo 2025. |

Je Rezept ausführbares Java unter `examples/hydrology/`, gleiche
CLI-Eingabe, erwartete Werte, Einheit, Bildlegende und Alt-Text.
Abbildungen aus den tatsächlichen Läufen über `./gradlew docImages`
erzeugen, zweimal auf identische SHA-256 prüfen und mit Thoth Biblios
die gerenderte Seite einschliesslich Navigation kontrollieren.
Die [vier Rezepte](recipes/hydrology/runoff.adoc) laufen ohne zusätzliche
Laufzeitabhängigkeiten oder Änderungen in Nachbarprojekten.

## T5.2 – Einzugsgebiete und Gewässernetz

**[Umgesetzt und geprüft](implementation-log.md#t52--einzugsgebiete-und-gewässernetz).** Drei neue
Befehle in `terrain hydrology` und eine weitere Einheit für
`flow-accumulation`. Ausgangspunkt ist das vollständige D8-Netz aus
[T5.1](#t51--senken-und-abfluss). Ob das DEM zuvor aufbereitet wird,
entscheiden die Aufrufenden. Kein automatisches Füllen oder Durchbrechen.

| Verfahren | Eingabe | Ergebnisband | Einheit |
|---|---|---|---|
| `watershed` | D8-Richtungen und ein oder mehrere Auslässe | `watershed_id` — Index des zuerst erreichten Auslasses, −1 ausserhalb | 1 |
| `streams` | Horizontale Einzugsfläche A und Mindestfläche | `stream` — 1 auf dem potenziellen Gewässernetz, sonst 0 | 1 |
| `flow-accumulation --unit m` | D8-Richtungen | `specific_contributing_area` — spezifische Einzugsfläche a = A / b | m |
| `twi` | Spezifische Einzugsfläche a und lokale Hangneigung β | `topographic_wetness_index` — natürlicher Logarithmus des normierten Quotienten | 1 |

Das Netz ist ein Raster potenzieller Abflusswege. Die Schwelle entscheidet,
wo ein Gerinne beginnt. Der TWI beschreibt die topografische Neigung zur
Vernässung. Daraus lassen sich weder Abflussmengen noch Überflutungstiefen
ableiten. HAND und Mehrfachabfluss gehören zu [T6.2](#t62--erweiterte-hydrologie),
Gewässerlinien und Strahler-Ordnung zu
[T8.2](#t82--gewässerlinien-strahler-ordnung-und-fliessweglänge).

### 1. Aufrufe und Parameter

Die beiden Auslässe liegen am Südrand des lokalen Beispiels. Für die
Abflusswege das gefüllte Modell wählen. Für die lokale Neigung das
Original verwenden, damit die Füllung keine künstlichen Ebenen in die
Neigung einführt. Die Wahl beider Grundlagen im Rezept ausweisen.

```sh
dem=examples/fixtures/solothurn.tif
terrain hydrology fill-depressions "$dem" filled.tif
terrain hydrology flow-direction filled.tif d8.tif
terrain hydrology watershed d8.tif basin.tif --xy 2607655.25,1228729.25
terrain hydrology watershed d8.tif pair.tif --outlets 2607655.25,1228729.25,2607581.25,1228729.25
terrain hydrology flow-accumulation d8.tif area.tif --unit m2
terrain hydrology streams area.tif network.tif --min-area 100
terrain hydrology watershed d8.tif upstream.tif --xy 2607622.75,1228789.25 --snap-distance 5 --min-area 100
terrain hydrology flow-accumulation d8.tif sca.tif --unit m
terrain morphometry slope "$dem" slope.tif
terrain hydrology twi sca.tif slope.tif wetness.tif
```

Java-Aufrufe mit [`Hydrology`](../src/main/java/ch/so/agi/terrain/hydrology/Hydrology.java),
`Measurement.Point`, einem offenen DEM, einem geöffneten Neigungsraster
und einem Ausgabefenster auf demselben Gitter.

```java
var filled = Hydrology.on(dem).fillDepressions();
var d8 = Hydrology.on(filled).flowDirection();
var south = new Point(2607655.25, 1228729.25);
var west = new Point(2607581.25, 1228729.25);
var pair = Hydrology.watershed(d8, List.of(south, west));
pair.basins().write(Path.of("pair.tif"));
var area = Hydrology.flowAccumulation(d8, Unit.M2);
var network = Hydrology.streams(area, window, 100);
var sca = Hydrology.flowAccumulation(d8, Unit.M);
var wetness = Hydrology.twi(sca, slope, window);
```

```java
var survey = new Point(2607622.75, 1228789.25);
var snapped = Hydrology.watershed(d8, List.of(survey), new Snap(5, 100));
var selected = snapped.outlets().getFirst();
var wider = Hydrology.specificContributingArea(d8, 1.0);
Hydrology.writeTwi(TerrainOutput.file(output), wider, slope, 0, window);
```

| Verfahren | Java | CLI | Werte, Einheit, Kombinationen und Vorgabe |
|---|---|---|---|
| `watershed`, `flow-accumulation` | `Result` oder `RasterSource` mit Bandindex | `<d8> --band <index>` | Vollständige unskalierte D8-Codes nach T5.1. Standard Band 0. |
| `watershed` | `List<Point>` | `--xy x,y` oder `--outlets x1,y1,x2,y2,...` | Genau eine Angabe. Ein Punkt mit `--xy`, mindestens zwei mit `--outlets`. Endliche Ost- und Nordwerte in m im Quell-CRS. Listenposition ab 0 bestimmt die ID. |
| `watershed` | ohne `Snap` oder `Snap.distanceMetres()` | `--snap-distance` | Endlicher Suchradius ≥ 0 m. Standard 0 behält die getroffene Zelle. Ein explizites `Snap` beschreibt eine aktive Suche und verlangt > 0 m. |
| `watershed` mit Suche | `Snap.minAreaM2()` | `--min-area` | Pflicht genau bei positiver Suchdistanz. Endlich > 0 m², dieselbe inklusive Schwelle wie bei `streams`. |
| `streams` | `Result` aus `Unit.M2` oder `RasterSource` mit Bandindex | `<area> --band <index>` | Horizontale Fläche in m² einschliesslich der Zelle selbst. Standard Band 0. |
| `streams` | `double minAreaM2` | `--min-area` | Endlich > 0 m², Pflicht. A ≥ Mindestfläche. |
| `flow-accumulation` | `Unit.CELLS`, `Unit.M2`, neu `Unit.M` | `--unit cells\|m2\|m` | Standard `cells`. Nur `m` liefert die spezifische Einzugsfläche. |
| `flow-accumulation` mit `m` | `specificContributingArea(..., double flowWidthMetres)` | `--flow-width` | Endlich > 0 m. Ohne Angabe mittlere Zellweite. Bei `cells` oder `m2` unzulässig. |
| `twi` | `Result` aus `Unit.M` oder `RasterSource` mit `int scaBand` | `<sca> --sca-band <index>` | Spezifische Einzugsfläche in m, Pflichtquelle, Band 0 als Vorgabe. |
| `twi` | `RasterSource` mit `int slopeBand` | `<slope> --slope-band <index>` | Neigung aus T1 in Grad oder Prozent gemäss Bandeinheit. Pflichtquelle, Band 0 als Vorgabe. Kein gemeinsames `--band`. |
| Alle | `Window`, `Path`, `TerrainOutput` | `<output>`, `--window` oder `--bounds`, [Schreiboptionen](output.adoc) | Neue lokale Ausgabe. Ohne Auswahl ganze Quelle. Für IDs, Netz und Akkumulation nur nächste Nachbarn. TWI erlaubt zusätzlich gemittelte Übersichten. |

Für neue Aufrufe mit einer Rasterquelle die Kurzform ohne Index für
Band 0 anbieten. Für `flowAccumulation(source, band, unit)` die vorhandene
Signatur und die bisherigen Kurzformen beibehalten.
Bei `twi` die zwei Dateiindizes jeweils direkt hinter ihre Quelle setzen.
Ein fertiges `Result` hat genau ein Band und braucht keinen Index.
`watershed` liefert `Watershed(Result basins, List<Outlet> outlets)`.
`Outlet` hält angefragten Punkt, gewählte Quellspalte und -zeile sowie
die Verschiebung in m fest. Liste unveränderlich in Eingabereihenfolge.
Bei aktiver Suche die Entscheidung pro ID mit Zielzentrum und Distanz
auf stderr melden. Das Raster behält auch beim Ausschnitt die ursprünglichen IDs.

Für `streams` und `twi` dem Muster von `Morphometry` folgen.
Berechnung als `RasterSamples` für ein Fenster, `writeStreams` und
`writeTwi` mit abschliessendem `Path` im Standardfall bzw. führendem
`TerrainOutput` für explizite Optionen. Dasselbe Verfahren für ein
geöffnetes Band und für eine fertige Akkumulation. Keine temporäre
Datei für den Übergang von T5.1. Das Neigungsraster bleibt eine eigene
Eingabe. Weder Gradientenverfahren noch Randoptionen im TWI duplizieren.

### 2. Einzugsgebiet und Auslasssuche

1. **Gebiet prüfen.** Die vollständige gewählte D8-Karte lesen. Wie bei
   T5.1 alle Codes, Marker, Pfeilziele und Zyklen prüfen, auch ausserhalb
   des Ausgabefensters und abseits der verlangten Auslässe. Für eine
   abgeschnittene Richtungskarte sind fehlende Zuflüsse nicht rekonstruierbar.
   Eine gültige Auslasszelle darf selbst weiterfliessen oder Code 0 haben.
2. **Punkte zuordnen.** Für jeden Punkt `RasterGrid.column(x)` und
   `row(y)` benutzen. West und Nord gehören dazu, Ost und Süd liegen
   ausserhalb. Innere Kanten gehen nach Osten bzw. Süden. Das gilt
   nach Normalisierung auf Aussenkanten auch für PixelIsPoint. Punkte
   ausserhalb immer ablehnen. Ohne Suche muss die getroffene Zelle
   gültig sein. Keine Verschiebung zum nächsten Zentrum, Distanz 0.
3. **Auf Wunsch suchen.** Bei positivem Radius aus genau dieser D8-Karte
   einmal die horizontale Akkumulation A bilden. Nur gültige Zentren
   mit A ≥ Mindestfläche und `hypot(cx − x, cy − y) ≤ Radius` sind
   Kandidaten. Suche vom Originalpunkt in einem je Achse begrenzten
   Rechteck, dann exakter Kreistest. Auch der Punkt in einer Lücke
   darf so eine gültige Zelle erreichen. Kleinste Distanz gewinnt,
   bei Gleichstand grösste Fläche, danach kleinste Zeile und Spalte.
   Die Suche ist rein geometrisch und kann eine Wasserscheide überqueren.
   Kein Treffer, leere Punktliste oder zwei auf dieselbe Zelle
   fallende Auslässe ergeben einen Fehler mit den betroffenen IDs.
4. **Zellen beschriften.** Die ausgewählten Zellen mit ihrer ID markieren.
   Die topologische Reihenfolge aus T5.1 rückwärts durchlaufen. Eine
   gesetzte ID bleibt stehen. Jede übrige gültige Zelle übernimmt die
   bereits bekannte ID ihres Ziels, ein unmarkiertes Ende erhält −1.
   Lücken bleiben NaN. Jeder Auslass zählt sich selbst mit. Ein
   einzelnes Gebiet hat innen den Wert 0 und aussen −1.
5. **Verschachtelung offenlegen.** Bei mehreren Auslässen erhält jede
   Zelle die erste ID auf ihrem Weg flussabwärts. Liegt Auslass A vor B,
   enthält die Klasse B nur den zusätzlichen Zustrom. Für das gesamte
   Gebiet von B diesen allein auswählen. Bei getrennten Gebieten und
   jedem Einzelauslass gilt `Anzahl × Zellfläche = A am Auslass`.
   Bei verschachtelten Auslässen zählt dafür die Vereinigung der zu B
   entwässernden Teilgebiete. Ein Tausch der Listenreihenfolge ändert
   ausschliesslich die IDs. Fenster oder Dateikacheln erst danach auswählen.

### 3. Gewässernetz, Bezugsbreite und Nässeindex

**Gewässernetz.** Ein gültiger Flächenwert A > 0 ergibt genau dann 1,
wenn A ≥ `--min-area`, sonst 0. Die Schwelle direkt in m² vergleichen,
ohne Rundung auf ganze Zellzahlen oder Toleranz. Dieselbe Prüfung bei
der Auslasssuche verwenden. Null im Ergebnis ist gültiger Hintergrund.
Eine fehlende Eingabe bleibt NoData. Keine Linienbildung, Glättung oder
Verbindung über Lücken. Bei einer T5.1-Akkumulation wächst A entlang
jedes Pfeils. Ab der ersten Gewässerzelle bleibt der Weg im Netz bis
zum Ende. Diese Eigenschaft als Test verwenden.

**Spezifische Einzugsfläche.** Aus den bestehenden T5.1-Zählern n je
Zelle mit positiven Zellweiten dx und dy berechnen. Die Zielzelle
ist enthalten, auch an einer Endzelle oder bei diagonalem Abfluss.

```text
A = n × (dx × dy)              [m²]
b = (dx + dy) / 2              [m]   oder explizite Abflussbreite
a = A / b                      [m]
```

Die konstante Breite ist eine Näherung, auch für rechteckige Zellen.
Die Vorgabe entspricht [WhiteboxTools D8FlowAccumulation 2.4.0](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/d8_flow_accum.rs).
Eine Verdopplung der Breite halbiert a. Die Gewässerschwelle bezieht
sich immer auf A. Bei Bedarf kann ein extern berechnetes Raster a mit
örtlich variabler Breite direkt in `twi` eingehen. Die vorhandenen
Ergebnisse `cells` und `m2` samt Reihenfolge der Multiplikation erhalten.
Die Umrechnung in m am Ende im selben Zählerarray vornehmen.

**TWI.** a > 0 in m und β in Grad mit 0 ≤ β < 90 oder Steigung p ≥ 0
in Prozent. Der Bezugswert 1 m legt die Zahlenskala im Logarithmus fest.

```text
g   = tan(toRadians(β))        bei Grad
g   = p / 100                  bei Prozent
TWI = ln((a / 1 m) / g)        für g > 0
```

Natürlicher Logarithmus. In Java als Differenz der Logarithmen
auswerten, um Überlauf des Quotienten zu vermeiden. Bei Prozent direkt
`log(p) − log(100)` für den zweiten Term verwenden. Exakt horizontale
Zellen ergeben NoData. Keinen Mindestwinkel und kein Epsilon einsetzen.
Eine sehr kleine positive Neigung bleibt positiv. Unterlauf bei der
Umrechnung in Radiant erkennen. Negative und verschwindende Indexwerte
sind gültig. Negative Neigungen, Winkel ab 90°, nichtpositive gültige
Flächen, nicht deklarierte unendliche Eingaben und nicht darstellbare
Rechenergebnisse mit Quelle und Quellposition ablehnen.

**Rastervertrag.** Für A, a und Neigung numerische Bänder mit
ausgewiesenen Einheiten `m2`, `m` bzw. `degree` oder `percent`
verlangen. Fehlende oder widersprüchliche Einheiten melden. So scheitert
die versehentliche Eingabe von Zellzahlen oder m² als a. Bei
`Hydrology.Result` die Ergebnisart direkt prüfen. Bei Dateien zuerst
Maske, NoData und NaN am Rohwert beachten, dann endliche Band-Skalierung
und Offset genau einmal anwenden. Eine fehlende Stütze in einem der
beiden TWI-Raster ergibt NoData. Das horizontale projizierte CRS in
Metern, Pixelkonvention, Dimensionen, West, Nord und beide Zellschritte
müssen vor der Fensterwahl übereinstimmen. Keine Höhenbezugskorrektur
für diese abgeleiteten Grössen, keine implizite Neuausrichtung.

### 4. Anschluss an T5.1 und Verarbeitung

- **D8 einmal ordnen.** In [`D8`](../src/main/java/ch/so/agi/terrain/internal/D8.java)
  hält das bestehende FIFO-Array am Ende bereits alle gültigen Indizes
  in Zuflussreihenfolge. Die Prüfung und diese Reihenfolge aus
  `accumulation` für beide Aufrufer nutzbar machen. Nur den belegten
  Teil durchlaufen. Für `watershed` ohne Suche genügen die Reihenfolge
  und das ID-Raster. Mit Suche die Flächen in Vorwärtsrichtung bestimmen.
  Erst alle Ziele auflösen, dann den Flächenpuffer für die IDs
  wiederverwenden. Kein zweiter Graph, keine Rückwärtslisten, keine
  Rekursion. Die Prüfung der Endsumme bei der Akkumulation erhalten.
- **Globaler Speicher.** In [`Drainage`](../src/main/java/ch/so/agi/terrain/internal/Drainage.java)
  den Richtungsleser, `capacity`, `Map` und die Ausgabe des fertigen
  Rasters mitbenutzen. Für N Quellzellen mit 8 N Byte Richtungen,
  1 N Zuflusszahlen, 4 N Reihenfolge und 8 N Flächen oder IDs
  kalkulieren. Zusätzlich die gewählten Auslasspositionen und die
  Ergebnisliste vorab berücksichtigen. Höchstens N verschiedene
  Zielzellen. Geprüfte `long`-Arithmetik, dieselbe Heap- und
  Arraygrenze wie T5.1. Laufzeit O(N + Summe der geprüften Suchfenster).
  Bei grossem Radius Fenster ans Raster begrenzen, ohne überlaufende
  Indexarithmetik. Interrupts auch bei der Suche und beim Rücklauf prüfen.
- **Lokale Berechnung.** Für `streams` und `twi` nur die angeforderten
  Zellen lesen. Kein Puffer um das Fenster. Für ein fertiges Ergebnis
  den entsprechenden Ausschnitt verwenden. Die Quellen bei Dateiübergabe
  bis zum Ende des Schreibens offen halten. Wie bei
  [`Difference`](../src/main/java/ch/so/agi/terrain/internal/Difference.java)
  auf `Calculation.rows` und `TerrainWriter` aufbauen. Die Gitterprüfung
  für das zweite Band auf den horizontalen Teil begrenzen.
  `Elevation.checkNumericBand`, `projected` und `horizontal` nutzen.
  `Elevation.survey` würde hier fälschlich Höhen voraussetzen.
  Eingabebänder, Masken, Ausgabewerte und Kopien je Fenster budgetieren.
  Keine neue allgemeine Raster- oder Pipeline-API.
- **Ausgabe.** Je ein Float64-Band mit horizontalem CRS und ursprünglicher
  Pixelkonvention. Fehlende Werte intern NaN. Für IDs alle Werte von
  −1 bis zur letzten ID und für die Gewässermaske 0 und 1 als
  NoData-Marker ausschliessen, selbst wenn der Wert im Fenster fehlt.
  Gültige reine Hintergrundkacheln schreiben. TWI-Kollisionen wie bei
  anderen kontinuierlichen Ausgaben behandeln. Bei Einzeldateien
  jedes Teilbild atomar publizieren und bei Fehlern die Kachel-ID
  für die Wiederaufnahme nennen. COG, `--tile-files` und `--start-tile`
  dürfen die globale Berechnung je Aufruf nur einmal auslösen.
- **CLI.** [`TerrainCli`](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  an vier Stellen prüfen. Gruppe und Einzelhilfe ergänzen, Position
  des Ziels und erste Option für `twi` wie bei `difference` festlegen,
  zulässige Optionen je Befehl erfassen und an die API übergeben.
  Bei `twi` zwei Quellen öffnen, ohne den Zweig für Höhenänderungen
  auszulösen. Die aktuelle Aussage zum vollständigen Raster in
  `hydrologyHelp` auf globale Verfahren beschränken. In der Hilfe für
  `flow-accumulation` und im Handbuch alle drei Einheiten erläutern.
  `Unit.M` bei der Ausgabewahl in `Drainage` explizit zuordnen. Die
  aktuelle Unterscheidung zwischen `M2` und allen anderen Werten würde
  sonst eine spezifische Fläche fälschlich als Zellzahl beschriften.
  `--xy`, `--band`, `--bounds` und `--window` mit lokaler Hilfe und
  [RasterCli bei `ba8ecb9`](https://github.com/edigonzales/raster-java/blob/ba8ecb92335bad54bd3f3643e2f097885fd9e738/src/main/java/ch/so/agi/raster/RasterCli.java)
  abgeglichen. Optionen mit zwei Bindestrichen, alle Indizes ab 0.
  Keine Kurzformen, Unterstriche oder doppelte Angaben.

### 5. Handfälle und Grenzwerte

| Fall | Erwartung |
|---|---|
| Fünf Zellen mit Codes `2,2,2,2,0`, 2 × 3 m | A = 6, 12, 18, 24, 30 m². Auslass 4 umfasst alle fünf, Auslass 2 nur die ersten drei. Beide in Reihenfolge 2,4 ergeben `0,0,0,1,1`. |
| Zwei parallele Zeilen derselben Kette | Auslässe in der letzten Spalte liefern zwei getrennte Gebiete à 30 m². Mit nur dem unteren Punkt bleibt die obere Zeile vollständig −1. |
| Y aus dem [T5.1-Rezept](recipes/hydrology/runoff.adoc) | Auslass 1/2 umfasst fünf Zellen, seine beiden Zuflüsse je zwei. Bei 12 m² entstehen drei Gewässerzellen. Lücken bleiben NaN. |
| Schwelle 12 m² auf der Fünferkette | `0,1,1,1,1`. Bei `nextUp(12.0)` erst ab der dritten Zelle. Bei `nextDown(12.0)` wie auf Gleichheit. Über 30 m² alle gültigen Werte 0. |
| Punkt auf Innenkante, Nordwestecke, Ost- oder Südrand | Zelle östlich bzw. südlich der Innenkante, erste Zelle, zweimal Fehler. Mit Suchdistanz 0 auch knapp neben der Kante die getroffene Zelle behalten. |
| Punkt im Zentrum der ersten Kettenzelle, Schwelle 12 m² | Mit 2 m Radius zur zweiten Zelle. Unmittelbar darunter kein Treffer. Bei Radius 0 ohne Schwelle zur ersten Zelle. Bei 3 m vertikalem Abstand reicht eine Suche von 2 m nicht. |
| Gleich weit entfernte Gewässerzentren | Grössere Fläche gewinnt. Bei gleicher Fläche erst kleinere Zeile, dann kleinere Spalte. Suchkreis um den tatsächlichen Punkt auch abseits des Zellzentrums prüfen. |
| Kette mit zwei identischen Zielen, Zyklus im anderen Gebiet oder Pfeil in Lücke | Fehler vor dem ersten Schreiben. Auch Zusammenfallen nach der Suche und Zyklus ausserhalb des Fensters prüfen. |
| 30 m² auf 2 × 3 m Raster | Vorgabe b = 2,5 m, a = 12 m. Bei b = 5 m sind es 6 m. Für 45° bzw. 100 % TWI = ln(12) ≈ 2,484906649788 oder ln(6) ≈ 1,791759469228. |
| a = 1 m und 100 %, a = 0,5 m und 100 %, Neigung 0 | TWI 0, −ln(2), NoData. Bei a = 10 m und 50 % ist TWI ln(20). Sehr kleines positives Gefälle bleibt auswertbar. |
| Zwei Eingabebänder mit Scale, Offset, Maske und Rohmarker | Physische Werte genau einmal umrechnen. Lücken aus beiden Quellen vereinigen. Versetzte Pixel, andere Auflösung, CRS oder Pixelkonvention bereits vor dem Lesen ablehnen. |

Die [gemeinsame Abnahme](#gemeinsame-abnahme) gilt für jede Option.
In Java und installierter CLI Kurzform, explizite Vorgabe, wirksame
Variante und Fehlereingabe testen. Dazu gehören insbesondere fehlende
oder zusätzliche Schwelle, Radius 0 mit Schwelle, ungültige Breite,
NaN, Unendlich, falsche Einheiten, vertauschte Quellen und ein
unzulässiger Bandindex je Quelle. Masken, Klassencodes und Zellzahlen
exakt vergleichen. Schwellen und Auswahl ohne Epsilon. Für abgeleitete
Float64-Werte höchstens `1e-12 × max(1, |Referenz|)` in der jeweiligen
Einheit, sofern eine andere Rechenreihenfolge vorliegt.

### 6. Vorversuch und unabhängige Sollwerte

Am 21. Dezember 2026 mit dem [Solothurner DTM aus T5.1](#6-vorversuch-am-solothurner-geländemodell)
und der installierten T5.1-CLI geprüft. EPSG 2056, 290 × 242 gültige
Zellen, 0,5 m Zellweite, Band 0. Unbegrenzt auffüllen, D8 mit `route`,
A in m². Neigung aus dem Original mit den T1-Vorgaben in Grad.
Quellpositionen als Spalte/Zeile ab 0. **Die folgenden Werte stammen
aus der Vorrechnung mit Python, NumPy 2.5.3 und GDAL 3.13.3.** Das
[Etappenprotokoll](implementation-log.md#t52--einzugsgebiete-und-gewässernetz)
belegt den Vergleich mit den Java-Ergebnissen.

| Prüfung | Sollwert |
|---|---|
| Zwei Auslässe 210/241 und 62/241 | ID 0 hat 35 280 Zellen (8820 m²), ID 1 hat 6676 (1669 m²). 28 224 übrige gültige Zellen tragen −1. |
| 100 m² Mindestfläche | 2178 Gewässerzellen, davon drei genau an der Schwelle bei 202/93, 228/139 und 46/205. |
| 500 m² Mindestfläche | 821 Gewässerzellen, alle auch im Netz ab 100 m². |
| Ausgangspunkt 145/121, Suche bis 5 m auf dem 100-m²-Netz | Von 2607622,75 / 1228789,25 nach 2607626,25 / 1228792,25 bei 152/115. Abstand √21,25 ≈ 4,609772229 m. Zweiter Kandidat 153/116 bei 4,716990566 m. |
| Derselbe Punkt ohne Suche und mit Suche | 1 Zelle (0,25 m²) bzw. 3239 Zellen (809,75 m²). Bei 4,6 m kein Treffer. |
| Verschachtelte Auslässe 152/115 und 210/241 | 3239 und 32 041 Zellen, zusammen 35 280. Die übrigen 34 900 Zellen liegen ausserhalb. |
| a und TWI bei 145/121 | 0,5 m, 51,71761552115285° und −0,9298151178387196. |
| a und TWI bei 152/115 | 1619,5 m, 4,993632872539615° und 9,827399513330768. |
| TWI insgesamt | 69 120 gültige Zellen und 1060 fehlende Randwerte. Minimum −2,5205581630938663, Maximum 15,869991924901216. |

Für jede Startzelle den D8-Weg einzeln bis zum ersten ausgewählten
Punkt oder Ende verfolgen. Die Suche zum Vergleich über alle gültigen
Zentren ausführen. Für TWI einmal den Tangens aus dem Neigungsraster
und einmal direkt den Betrag des zentralen Gradienten aus dem DTM
verwenden. Die beiden Float64-Rechnungen weichen höchstens um
1,78 × 10⁻¹⁵ bei 118/3 voneinander ab. [`verify.py`](../src/test/reference/verify.py)
prüft die vollständigen Raster samt Metadaten gegen die unabhängigen
Rechnungen.

**WhiteboxTools 2.4.0.** Vorversuch lokal mit `--max_procs=1` und
unkomprimierten Float64-Kopien auf dem Originalgitter. Bei fehlenden
Werten −9999 als Rohmarker. Die Vergleiche wurden mit den
tatsächlichen Java-Ausgaben wiederholt.

- [Watershed](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/watershed.rs)
  mit `--d8_pntr` in Standardbelegung und `--pour_pts` als Raster der
  gewählten Zellen mit IDs 1 und 2, Hintergrund 0. Nach Umkodierung auf
  0 und 1 sowie −1 ausserhalb stimmen beide Gebietspaare überall überein.
  Die Positionen vorher festlegen, damit der Vergleich nur die Abgrenzung prüft.
- [ExtractStreams](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/stream_network_analysis/extract_streams.rs)
  mit `--flow_accum` in m² und `--zero_background` verwendet eine
  strikte Grenze. `--threshold=100` liefert 2175 Zellen. Der Unterschied
  betrifft genau die drei genannten Zellen. Bei dieser Zellfläche
  liegen alle A auf Vielfachen von 0,25 m². Mit 99,875 m² stimmen
  alle 2178 Zellen überein. Bei 500 m² gibt es keine Gleichstände.
  Die Vergleichsschwelle gilt allein für diesen Referenzlauf.
- `D8FlowAccumulation --pntr --out_type="specific contributing area"`
  ohne Logarithmus oder Clipping entspricht an allen 70 180 Stellen A / 0,5.
- [WetnessIndex](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/terrain_analysis/wetness_index.rs)
  mit `--sca` in m und `--slope` in Grad liefert Float32. Masken identisch.
  Grösste Abweichung zur Float64-Vorrechnung 4,7644 × 10⁻⁷ bei 98/18.
  Nach Rundung der Referenz auf Float32 stimmen alle Werte exakt überein.
- Zusatztest für die Bezugsbreite mit zwei parallelen Fünferketten
  auf Zellen von 2 × 3 m. WhiteboxTools liefert je Zeile die spezifischen
  Flächen 2,4 / 4,8 / 7,2 / 9,6 / 12 m. Mit Neigungen von 45° an den
  ersten vier Stellen entspricht der Index dem Logarithmus dieser
  Zahlen. Bei 0° an der letzten Stelle liefert das Werkzeug NoData.

### 7. Reihenfolge und Abnahme

1. **Flächen und Netz.** Mit der Fünferkette beginnen. Neue Einheit
   samt Breite an die Akkumulation anschliessen. Dann `streams` mit
   Pflichtgrenze, Bandprüfung und Fensterweg. Die bisherigen T5.1-Karten
   müssen unverändert bleiben.
2. **Gebiete.** Einzelpunkt und mehrere Punkte auf der vollständigen
   geprüften Karte beschriften. Danach die explizite Suche mit demselben
   Flächentest ergänzen. Einzel- und Mehrfachgebiete sowie Verschachtelung
   gegen die unabhängige Wegverfolgung prüfen.
3. **TWI.** Beide Eingaberaster prüfen, physische Einheiten und
   Nullneigung testen. Erst nach den Handrechnungen den Vergleich mit
   Solothurn und WhiteboxTools durchführen.
4. **Integration und Last.** Je Schritt API, CLI, Hilfe und Tests
   gemeinsam liefern. Prüfen mit 16er-, 64er- und 256er-TIFF-Blöcken,
   ungeraden Randfenstern, Bounds, 1 und 4 Workern, direktem und
   temporärem COG, Einzelkacheln und Wiederaufnahme. Ein Auslass
   ausserhalb des Ausgabefensters muss weiterwirken. Lokale und
   veränderte HTTP-Quellen, Unterbrechung und vorhandenes Ziel prüfen.
   Das globale Ergebnis genau einmal berechnen. Bei `streams` und
   `twi` die gelesenen Fenster auf den Zielbereich begrenzen.
5. **Messung.** Dieselben Quellen wie in T5.1 und ein künstliches
   1024²-Netz mit langem Weg über Kachelgrenzen verwenden. Einen und
   mehrere Auslässe ohne Suche und mit verschieden grossen Suchkreisen
   messen. Unter `-Xmx128m` zusätzlich ein 2000²-D8-Raster prüfen.
   21 Byte pro Zelle überschreiten dort das Budget. Ein kleiner
   Ausschnitt aus bereits vorliegenden A-, a- und Neigungsdateien
   derselben Grösse muss dagegen lokal funktionieren. Nach einem
   Warmlauf dreimal Lesen, Rechnung und Schreiben messen. Median,
   Spannweite, Zellen/s, Heap, Spitzen-RSS, gelesene Werte und geprüfte
   Kandidaten festhalten. Keine räumliche Indexstruktur auf Vorrat.
6. **Dokumentation.** Englische Befehlsreferenzen unter `docs/hydrology/`
   samt Erweiterung von `flow-accumulation.adoc`, README, Javadoc,
   CLI-Hilfe, Einstieg, Ausgabe, `docs/master.adoc` und Rezeptindex
   nachführen. Vier Aufgaben in `docs/recipes/hydrology/` mit
   ausführbarem Java unter `examples/hydrology/` und passender CLI.
   Gegenseitige Links, Bildlegenden, Einheiten und Alt-Texte prüfen.

| Bebildertes Rezept | Prüffrage und Darstellung |
|---|---|
| Zwei Gebiete trennen | Zwei Abflussketten mit D8-Pfeilen, gewählten Punkten, IDs und Flächen. Daneben die verschachtelte Auswahl. |
| Das Gewässernetz eingrenzen | Solothurn mit 100 und 500 m² auf derselben Grundlage. Eine Zelle genau an der Schwelle markieren. |
| Einen Auslass aufs Netz setzen | Ausgangspunkt 145/121, Suchkreis, Ziel 152/115 und Gebiet vor und nach der Suche mit identischer Ausdehnung. |
| Vernässung einordnen | Spezifische Fläche, Neigung und TWI. Auf einem kleinen Testfeld den Einfluss von Breite und Nullneigung zeigen, in Solothurn die beiden Kontrollzellen markieren. |

Das letzte Rezept ist zugleich das dritte Beispiel für
`flow-accumulation` nach den beiden aus T5.1. In den Netzrezepten die
Flächenkarte einmal als gemeinsame Eingabe vorbereiten.
Die [vier Rezepte](recipes/hydrology/catchments.adoc) verwenden
[Catchments.java](../examples/hydrology/Catchments.java) und den
Solothurner Ausschnitt ©swisstopo 2025. `./gradlew docImages` erzeugt
alle Bilder aus den tatsächlichen Läufen. Build, Distribution, Referenzen,
Last und Handbuchprüfung stehen im
[Etappenprotokoll](implementation-log.md#t52--einzugsgebiete-und-gewässernetz).

## T6.1 – Geomorphons und Geländemassstäbe

**[Umgesetzt und geprüft](implementation-log.md#t61--geomorphons-und-geländemassstäbe).** Ein neuer
Befehl `morphometry geomorphons` klassifiziert die Form des Geländes.
Der bestehende Befehl `morphometry tpi` erhält eine Liste von Radien.
Damit lässt sich an derselben Stelle ablesen, auf welchen Massstäben
sie über oder unter ihrer Umgebung liegt.

| Frage | Verfahren | Ergebnis |
|---|---|---|
| Welche Geländeform hat die Zelle bei diesem Suchradius? | `geomorphons` | Eine von zehn Klassen, Band `geomorphon`, Einheit `1` |
| Um wie viele Meter weicht sie bei jedem Radius von ihrer Umgebung ab? | `tpi --scales` | Ein vorzeichenbehaftetes TPI-Band in m je Radius |
| Welche standardisierte Abweichung ist innerhalb eines Bereichs am stärksten? | [MSTP aus T2.4](relief/mstp.adoc) | Bestehende drei dimensionslose Bänder, unverändert |

Keine neue CLI-Gruppe, keine RGB-Ausgabe und keine automatische
Einteilung von TPI-Werten in Tal- oder Rückentypen. Die Farbgebung
gehört in die Beispiele. Keine Hydrologie aus T6.2 vorziehen.

### 1. Aufrufe und Parameter

Aufrufe für das lokale DTM. Alle Distanzen in Metern,
alle Winkel in Grad. Der Massstab ist eine fachliche Entscheidung.
Bei Geomorphons den Radius ausdrücklich angeben.

```sh
dem=examples/fixtures/solothurn.tif
terrain morphometry geomorphons "$dem" forms.tif --radius 5
terrain morphometry geomorphons "$dem" broad.tif --radius 10 --inner-radius 1 --flat-angle 3
terrain morphometry tpi "$dem" position.tif --scales 1,5,10
terrain morphometry tpi "$dem" boxes.tif --scales 1,5,10 --shape square --window 100,80,81,81
```

Java mit [Morphometry](../src/main/java/ch/so/agi/terrain/morphometry/Morphometry.java),
dessen geschachtelten Typen, `List`, einem offenen `RasterSource dem`,
dem vollständigen `window` und einem `crop` wie im letzten Aufruf.

```java
var forms = Morphometry.geomorphons(dem, window, 5);
var search = new GeomorphonOptions(10, 1, 3);
Morphometry.writeGeomorphons(dem, window, search, Path.of("broad.tif"));

var scales = List.of(1.0, 5.0, 10.0);
var position = Morphometry.tpi(dem, window, scales);
Morphometry.writeTpi(dem, crop, scales, Shape.SQUARE, Path.of("boxes.tif"));
```

Für die Bandwahl wie bisher `new ElevationBand(dem, 1)` anstelle
der Quelle übergeben. Berechnungen liefern `RasterSamples`. Für
Schreiboptionen `TerrainOutput` voranstellen und die vollständigen
fachlichen Einstellungen übergeben.

```java
var band = new ElevationBand(dem, 0);
Morphometry.writeGeomorphons(TerrainOutput.file(output), band, window, new GeomorphonOptions(5));
Morphometry.writeTpi(TerrainOutput.file(other), band, window, scales, Shape.CIRCLE);
```

| Verfahren | Java | CLI | Werte, Kombinationen und Vorgabe |
|---|---|---|---|
| Beide | `RasterSource` oder `ElevationBand` | `<file-or-url>`, `--band` | Numerisches Höhenband, ab 0, Standard 0. [Eingaberegeln aus T1](#bandwahl-und-randregeln). |
| Geomorphons | `radiusMetres` | `--radius` | Pflicht, endlich > 0 m. Äussere Grenze der Suche, exklusiv wie bei GRASS. Jede der acht Richtungen muss mindestens einen Rasterversatz enthalten. |
| Geomorphons | `innerRadiusMetres` | `--inner-radius` | Endlich, 0 ≤ Wert < Radius, Standard 0 m. Zentren bis einschliesslich dieser Entfernung überspringen. |
| Geomorphons | `flatAngleDegrees` | `--flat-angle` | Endlich, 0 ≤ Wert < 90°, Standard 1°. Bis einschliesslich dieser Neigung zählt ein Blick als horizontal. 0 schaltet die Winkeltoleranz aus. |
| TPI | bisherige Überladungen mit oder ohne `radiusMetres` | ohne Option oder `--radius` | [T1](morphometry/tpi.adoc) bleibt unverändert. Ohne Radius genau acht Nachbarn. Ein Radius liefert weiterhin genau ein Band `tpi`. |
| TPI | `List<Double> radiiMetres` | `--scales r1,r2,...` | Alternative zu `--radius`. 2 bis 65 535 endliche, positive, streng aufsteigende Radien in m. Jeder muss mindestens einen Nachbarn erreichen. Keine implizite Liste. |
| TPI | `Shape` | `--shape circle\|square` | Mit `--radius` oder `--scales`, Standard Kreis. Eine Form für alle Radien. Beim Quadrat ist der Radius die halbe Seitenlänge. Beide schliessen die Grenze ein. |
| Beide | `Window`, `Path` oder `TerrainOutput` | `<output>`, `--window` oder `--bounds`, [Schreiboptionen](output.adoc) | Vorgabe ganze Quelle und neue lokale Datei. Nur nächste Nachbarn für Klassen. TPI erlaubt zusätzlich gemittelte Übersichten. |

`GeomorphonOptions(radiusMetres, innerRadiusMetres, flatAngleDegrees)`
mit Kurzform `GeomorphonOptions(radiusMetres)`. Vorgaben einmal in
Java festlegen. Für TPI die Liste vor der Berechnung sichern. Keine
Sortierung, Zusammenfassung oder Umdeutung der Eingaben. Zwei
verschiedene Radien dürfen auf einem groben Raster dieselben Zentren
erfassen. Beide Bänder behalten, damit der Bandindex immer der
Position in der Liste entspricht. Die Obergrenze folgt dem bestehenden
Mehrbandverfahren `multi-hillshade`. Array- und Heapgrenzen gelten zusätzlich.

`--scales` bezeichnet eine explizite Liste. `--radii` bedeutet bei
`local-dominance` bereits Minimum, Maximum und Schrittweite.
`--band`, `--window`, `--bounds` und Writer-Syntax mit
[RasterCli bei `ba8ecb9`](https://github.com/edigonzales/raster-java/blob/ba8ecb92335bad54bd3f3643e2f097885fd9e738/src/main/java/ch/so/agi/raster/RasterCli.java)
und der installierten Hilfe abgeglichen. Keine Kurzformen, Unterstriche
oder doppelten Angaben. Beide Verfahren verwenden die gemessenen Höhen
ohne Überhöhung und lehnen `--compute-edges` ab.

### 2. Geomorphons aus acht Höhenprofilen

Vom Zentrum aus acht Höhenprofile entlang des Gitters untersuchen. Für die Richtungen E, NE, N, NW, W, SW, S, SE die
benachbarten Spalten- und Zeilenschritte mit einer positiven ganzen
Zahl k multiplizieren. Auf rechteckigen Zellen folgen die Diagonalen
dem Gitter. Der Winkel zur Ostachse hängt dort von beiden Zellweiten ab.
Keine interpolierten Proben und keine Sichtlinienunterbrechung durch
einen näheren Gipfel. Pro Richtung zählen der steilste Anstieg und
der steilste Abfall vom Zentrum aus.

```text
d = hypot(ΔSpalte × dx, ΔZeile × dy)          [m]
innerRadius < d < radius
α = atan2(zNachbar − zZentrum, d)
U = max(0, max α)                            Blick nach oben
D = max(0, −min α)                           Blick nach unten
τ = toRadians(flatAngleDegrees)
```

- U > τ und U > D ergibt eine höhere Umgebung (+).
- D > τ und D > U ergibt eine tiefere Umgebung (−).
- Sonst ist die Richtung neutral, auch bei gleich starkem Anstieg
  und Abfall. Keine zusätzliche Toleranz. Ein einzelnes Ziel über
  der Schwelle liefert bereits ein Vorzeichen.
- Die Null in U und D ist die Horizontale. Bei einem konstant mit 45°
  abfallenden Profil beträgt U = 0 und D = 45°. So bleibt ein
  einseitiges Gefälle auch bei lauter gleichen Winkeln erkennbar.
  Die Abweichung von GRASS bei solchen Profilen ist beabsichtigt.

Die Zahl tieferer und höherer Richtungen bestimmt die Klasse. Lage und
Reihenfolge der Vorzeichen spielen danach keine Rolle. Die folgenden
Codes entsprechen den zehn Formen von
[GRASS GIS 8.6](https://grass.osgeo.org/grass-stable/manuals/r.geomorphon.html).
Die Zuordnung wurde mit 45 unabhängigen Eingabemustern abgefragt.
In Java die fachlichen Namen und Codes explizit als
`Morphometry.Geomorphon` mit `code()` festlegen. Keine Ableitung aus
der Enum-Reihenfolge. Das Raster enthält direkt den numerischen Code.

| Code | Name | Bedeutung | Beispiel (−, +) |
|---:|---|---|---|
| 1 | Flat | Ebene | 0, 0 |
| 2 | Peak | Gipfel | 8, 0 |
| 3 | Ridge | Rücken | 6, 0 |
| 4 | Shoulder | obere Hangkante | 3, 0 |
| 5 | Spur | Sporn | 5, 2 |
| 6 | Slope | Hang | 3, 3 |
| 7 | Hollow | Mulde | 2, 5 |
| 8 | Footslope | Hangfuss | 0, 3 |
| 9 | Valley | Tal | 0, 6 |
| 10 | Pit | Senke | 0, 8 |

Zeilen zählen tiefere, Spalten höhere Richtungen. Leere Positionen
sind unmöglich, da die Summe höchstens acht ist.

| − / + | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 0 | 1 | 1 | 1 | 8 | 8 | 9 | 9 | 9 | 10 |
| 1 | 1 | 1 | 8 | 8 | 8 | 9 | 9 | 9 | |
| 2 | 1 | 4 | 6 | 6 | 7 | 7 | 9 | | |
| 3 | 4 | 4 | 6 | 6 | 6 | 7 | | | |
| 4 | 4 | 4 | 5 | 6 | 6 | | | | |
| 5 | 3 | 3 | 5 | 5 | | | | | |
| 6 | 3 | 3 | 3 | | | | | | |
| 7 | 3 | 3 | | | | | | | |
| 8 | 2 | | | | | | | | |

Fehlt das Zentrum oder eine untersuchte Stütze, bleibt das Ergebnis
NaN. Eine Lücke in der übersprungenen Nahzone, zwischen Strahlen
oder genau auf der äusseren Grenze bleibt wirkungslos. Eine geometrisch
leere Richtung ist ein Parameterfehler. Passt ein gültiges Profil an
einer konkreten Zelle nicht vollständig in die Quelle, erhält nur
diese Zelle NoData. Die Codes 1 bis 10 auch bei Teilbildern als
NoData-Marker sperren. 0 ist als expliziter Marker möglich.

### 3. Ein TPI-Band je Radius

Für jeden Radius exakt die [T1-Definition](morphometry/tpi.adoc)
anwenden. Die Summe der Differenzen `Zentrum − Nachbar` in bisheriger
Zeilenfolge durch die Anzahl der Nachbarn teilen. Zentrum ausschliessen.
Die Bandreihenfolge folgt der Liste ab Index 0. Die Float64-Werte
stehen je Zelle unmittelbar hintereinander. Bandnamen wie `tpi_1m`,
`tpi_2.5m`, `tpi_10m` mit eindeutigem Dezimalwert ohne Rundung,
unnötige Endnullen oder lokales Dezimalkomma.

**Jedes Band muss denselben Wert und dieselbe Gültigkeit wie sein
Einzelaufruf haben.** Fehlt ein Nachbar nur bei 10 m, bleibt das Ergebnis
für 1 m erhalten. Auch am Quellrand bleiben kleinere Radien
auswertbar. Ein ungültiges Zentrum betrifft alle Bänder. Bei
`--tile-files` nur vollständig fehlende Kacheln überspringen.
Den gemeinsamen numerischen NoData-Marker gegen alle gültigen
Bandwerte und gegebenenfalls Übersichtswerte prüfen. Gültige Nullen
behalten.

### 4. Bestehenden Fensterweg nutzen

1. **Profile.** Eine kleine interne Berechnung neben
   [Operation](../src/main/java/ch/so/agi/terrain/internal/Operation.java)
   liefert eine `Operation` mit `Edges.STRICT`. Je Gitter einmal den
   ersten und letzten erlaubten Schritt für horizontale, vertikale und
   diagonale Strahlen ermitteln. Grenzen am tatsächlichen Abstand
   prüfen, insbesondere bei `nextUp` und `nextDown`. Nur die grössten
   benötigten Versätze je Achse puffern. Keine acht Ergebnisraster,
   Richtungsfelder pro Zelle oder Schleifen bis zu einem unbeschränkt
   grossen Radius. Schrittzahl und Indexarithmetik vorab absichern.
   [Horizon](../src/main/java/ch/so/agi/terrain/internal/Horizon.java)
   rundet metrische Azimutproben, kennt pro Durchlauf nur ein Extremum
   und verwendet eine andere Nahzone. Für acht Gitterstrahlen genügt
   ein direkter Durchlauf mit zwei Extrema.
2. **TPI.** `Operation.difference` um explizite Halbachsen für den
   einzelnen Radius ergänzen. Bisherige Aufrufer für TPI, SLRM und
   Simple Red Relief behalten ihre Radien und Reihenfolge. Die
   Nachbarschaften einmal je Auftrag berechnen. Zunächst die bestehende
   Summation je Band verwenden. Keine quadratischen Ersatzfenster für
   einen Kreis und keine standardisierten Momente aus `Landforms.mstp`.
3. **Lesen und Auswerten.** [Terrain.calculate](../src/main/java/ch/so/agi/terrain/internal/Terrain.java)
   schneidet heute alle Ausgabezentren anhand desselben Puffers ab.
   Beim Mehrband-TPI die kleinste benötigte Randbreite für die
   auswertbaren Zentren von der grössten für das Lesefenster trennen.
   Das Lesefenster an der Quelle begrenzen, mit überlaufsicheren
   Zwischenwerten. Vor jedem Band prüfen, ob dessen Stützen in der
   Quelle liegen. `Tile.at` kann ausserhalb des Blocks extrapolieren,
   daher niemals mit unvollständiger Stütze aufrufen. Für bisherige
   Operationen bleiben beide Puffer gleich. Höhenband und ggf. Maske
   je angefordertem Block höchstens einmal laden. Rohmarker, NaN und
   Maske vor endlicher Skalierung und Offset prüfen. Keine Lückenfüllung.
4. **Ausgabe.** Über `Operation.compute/write`, `Terrain` und
   `TerrainWriter` rechnen. Horizontales CRS und Pixelkonvention
   erhalten. Numerische Float64-Bänder mit NoData wie bei T1.
   `Morphometry.requireNearest` für Geomorphons mit passender
   Fehlermeldung erweitern. Für Speicher und Schreibgrenzen auch
   Bandzahl, Puffer, TIFF-Blöcke und vollständige Dateikacheln zählen.
   Fenster- und Dateigrenzen sind keine Geländegrenzen.
5. **CLI.** In [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
   Morphometrie-Liste, zulässige Optionen, Hilfe und Aufrufe ergänzen.
   `numbers` für die Liste verwenden. Die bestehende Prüfung für
   `--shape` nur bei TPI auf `--scales` erweitern. Bei Geomorphons
   `--radius` verlangen. Kombinationen und Zahlen in Java prüfen,
   gemeinsam genutzte Vorgaben aus der API beziehen. Keine eigene
   Berechnung oder zweite Tabelle in der CLI.

### 5. Sollfälle vor der Implementierung

Zunächst kleine JUnit-Tests unter
[`morphometry`](../src/test/java/ch/so/agi/terrain/morphometry) und
[`cli`](../src/test/java/ch/so/agi/terrain/cli) schreiben. Für die
ersten sechs Formen ein 33 × 33 Raster mit 1 m Zellweite, Ursprung der
lokalen Koordinaten in der Mitte, Radius 5 m und sonst Vorgaben verwenden.

| Höhen oder Eingriff | Erwartung im Zentrum |
|---|---|
| 100 m konstant | Flat, Code 1 |
| Nur Zentrum 102 m bzw. 98 m auf 100 m | Peak 2 bzw. Pit 10 |
| `100 + x` | Slope 6, drei höhere, drei tiefere und zwei horizontale Richtungen |
| `100 − abs(x)` bzw. `100 + abs(x)` | Ridge 3 bzw. Valley 9, zwei neutrale Richtungen |
| Für jede der 45 Kombinationen die ersten n direkten Nachbarn auf 99 m, die folgenden p auf 101 m setzen, Rest 100 m | Alle Codes aus Abschnitt 2. Drehen und Spiegeln erhalten die Klasse. Invertieren tauscht z. B. Spur und Hollow. |
| 100 m, acht direkte Nachbarn auf 99 m, Radius 2 m | Peak. Bei 45° Schwelle Flat. Bei 44° zählen die vier Achsen, damit Shoulder. |
| Alle acht Strahlen mit gleich starkem Anstieg und Abfall, etwa +1 m im ersten, −2 m im zweiten Schritt | Beide Beträge über 1°, dennoch neutral. Bei +3 m statt −2 m im zweiten Schritt ergibt sich Pit. |
| Nur die vier Achsen in 5 m Abstand 2 m höher | Bei Radius 5 m Flat, bei `nextUp(5.0)` Footslope. Bei vier höheren Stützen in 1 m Abstand und Nahzone 1 m Flat. |
| Zellen 2 × 3 m | Diagonale bei √13 m. Radius genau √13 m lässt Richtungen leer und ist ungültig. Knapp darüber genau ein Diagonalziel. Nahzone 2 m überspringt das erste horizontale, behält das erste vertikale und diagonale Ziel, wenn der Aussenradius > 4 m ist. |
| TPI, 1 m Raster, nur östlicher Nachbar um 12 m erhöht | Kreis mit Radien 1 und 2 m ergibt −3 und −1 m. Quadrat ergibt −1,5 und −0,5 m. |
| TPI, ebenes 7 × 7 Raster, Radien 1 und 2 m | 25 bzw. 9 gültige Nullen. Bei 1/1 nur Band 0 gültig. Eine Lücke zwei Spalten östlich der Mitte betrifft dort nur Band 1. |
| TPI, 1 m Raster, Radien 1 und 1,1 m | Zwei getrennte, identische Kreisergebnisse. Eine Lücke bei 1/1 relativ zum Zentrum bleibt ausserhalb beider Kreise. |

Zusätzlich `PixelIsPoint`, zwei verschieden skalierte Bänder, Marker,
Maske, NaN, fehlendes Zentrum, Lücke auf und neben einem Strahl und in
der Nahzone prüfen. Für jeden Parameter Kurzform, explizite Vorgabe
und wirksame Änderung vergleichen. Fehlerfälle umfassen negative oder
nicht endliche Distanzen, Radius 0, leere Richtung trotz positiver
Ringbreite, Nahzone ≥ Radius, ungültige Winkel, ungültige Bandwahl,
leere, einteilige, doppelte, fallende und zu lange Listen, Radius und
Liste zusammen, unzulässige Formen und widersprüchliche Schreiboptionen.
Fehler vor einer unvollständigen Publikation melden.

### 6. Vorversuch mit GRASS GIS und TPI aus T1

Am 21. Dezember 2026 mit GRASS GIS 8.6.0, GDAL 3.13.3 und NumPy 2.5.3
geprüft. Die Vorrechnung in Python und die anschliessende Java-Implementierung
liefern identische Klassen und Masken. Für TPI stammen die
Einzelwerte aus der installierten CLI bei `c6e12a9`. Eingabe ist
[swissALTI3D Solothurn](../examples/fixtures/README.md), ©swisstopo 2025,
EPSG 2056, 290 × 242 gültige Float32-Zellen, Auflösung 0,5 m.
Quellpositionen als Spalte/Zeile ab 0.

In einem temporären GRASS-Projekt mit EPSG 2056 die vollständige Region
beibehalten. Pro Durchgang einen neuen Namen wählen. Auf den identischen
Float32-Höhen arbeiten. Der Exportwert 0 markiert hier ausschliesslich
fehlende Klassen.

```sh
r.in.gdal -o input=examples/fixtures/solothurn.tif output=dem
g.region raster=dem
r.geomorphon -m elevation=dem forms=geo5 search=5 skip=0 flat=1 dist=0 comparison=anglev1 nprocs=1
r.out.gdal input=geo5 output=geo5.tif type=Byte nodata=0
```

Die [GRASS-Profilsuche](https://github.com/OSGeo/grass/blob/8.6.0/raster/r.geomorphon/pattern.c)
verwendet `d < search`. Bei `anglev1` vergleicht sie die Beträge
des grössten und kleinsten gemessenen Winkels. Ein Profil mit überall
demselben negativen Winkel kann dadurch neutral werden. Auf dem
synthetischen Dach `100 − abs(x)` ergab GRASS zentral Shoulder 4,
die Vorrechnung Ridge 3. Beim Einzelgipfel ergaben beide Peak 2.
Die konstante 1°-Schwelle gilt über die gesamte Entfernung.
Keine erweiterte Korrektur mit `-e`, keine nachträgliche Umklassierung.
[GRASS bestimmt die übersprungenen Schritte](https://github.com/OSGeo/grass/blob/8.6.0/raster/r.geomorphon/main.c)
für alle Richtungen gleich. Auf 0,5-m-Zellen überspringt `skip=1`
auch diagonal zwei Schritte. Der metrische Innenradius 1 m überspringt
diagonal nur einen. Der zweite diagonale Schritt erreicht bereits √2 m Abstand.

| Radius / Nahzone / Winkel | Gemeinsam gültig | Nur GRASS gültig | Andere Klasse | Erste Abweichung |
|---|---:|---:|---:|---|
| 2 m / 0 m / 1° | 67 024 | 2096 | 1732 | 196/3 |
| 5 m / 0 m / 1° | 60 928 | 8192 | 40 | 120/63 |
| 10 m / 0 m / 1° | 51 408 | 17 712 | 3 | 78/146 |
| 5 m / 0 m / 3° | 60 928 | 8192 | 16 | 120/63 |
| 5 m / 1 m / 1° | 60 928 | 6096 | 6729 | 12/9 |

Keine Zelle war nur in der Vorrechnung gültig. GRASS kürzt Profile
am Rand, Terrain verlangt vollständige Stützen. Bei 5 m sind die
äussersten benötigten Versätze neun Zellen auf den Achsen und sieben
diagonal. Daraus folgen 272 × 224 auswertbare Zentren. Die folgende
kompakte Verwechslungsmatrix für 5 m, 0 m und 1° zeigt alle zehn
Klassen. Jede Zeile bezieht sich auf eine GRASS-Klasse.

| GRASS | Anzahl | Gleicher Code | Abweichende Vorrechnung |
|---|---:|---:|---|
| 1 Flat | 104 | 104 | – |
| 2 Peak | 1795 | 1795 | – |
| 3 Ridge | 7629 | 7628 | 1 × Peak |
| 4 Shoulder | 923 | 923 | – |
| 5 Spur | 7209 | 7200 | 9 × Ridge |
| 6 Slope | 25 944 | 25 914 | 19 × Spur, 11 × Hollow |
| 7 Hollow | 7426 | 7426 | – |
| 8 Footslope | 1014 | 1014 | – |
| 9 Valley | 7370 | 7370 | – |
| 10 Pit | 1514 | 1514 | – |

**Kontrollläufe.** Mit dem Betragsvergleich und der Schrittzahl von
GRASS reproduziert die Python-Rechnung alle drei 5-m-Läufe exakt
auf gemeinsamer Stütze. Bei 2 und 10 m bleiben zehn bzw. eine
Abweichung, alle in der letzten vollständig gestützten Zeile (238
bzw. 222). Nach Anhängen einer Kopie der südlichsten Quellzeile
nur für den GRASS-Kontrolllauf verschwinden auch diese Differenzen
auf den ursprünglichen Prüfpositionen. Den unveränderten Lauf
als Hauptvergleich behalten. Keine Sonderregel im Java-Code.
Für die 45 Zählpaare ein 99 × 99 Raster aus 9 × 9 Blöcken zu 11 × 11
Zellen à 1 m verwenden. Die Muster aus Abschnitt 5 um die Blockzentren
5 + 11p / 5 + 11n setzen. Die GRASS-Formen an diesen Zentren stimmen
mit der gesamten Tabelle aus Abschnitt 2 überein.

**Wirkung des Massstabs.** Synthetisches DTM mit 121 × 61 Zellen
à 1 m. Auf 100 m Grundhöhe die Spalten 34 bis 36 um 2 m anheben
und 79 bis 91 um 2 m absenken. In Zeile 30 die Mitte des 3 m breiten
Rückens bei Spalte 35 und des 13 m breiten Talbodens bei 85 prüfen.

| Radius | Geomorphons Rücken / Talboden | TPI Rücken / Talboden in m, Kreis |
|---|---|---|
| 5 m | Ridge / Flat | +1,3 / 0 |
| 12 m | Ridge / Valley | +1,681818181818 / −0,672727272727 |

GRASS und Vorrechnung stimmen an diesen vier Positionen überein.
Bei 5 m sieht die Talmitte nur die ebene Sohle. Bei 12 m erreichen
sechs Strahlen die höheren Seiten. Der schmale Rücken ist schon
im ersten Lauf erkennbar.

**TPI auf dem DTM.** Je ein Aufruf `morphometry tpi --radius` mit
Kreis. Die drei Bänder von `--scales 1,5,10` müssen diese vollständigen
Raster samt NaN-Masken reproduzieren.

| Radius | Gültige Zellen | 145/121 in m | 152/115 in m |
|---|---:|---:|---:|
| 1 m | 68 068 | +0,013008117676 | −0,099301656087 |
| 5 m | 59 940 | +0,341800834559 | −1,090929248665 |
| 10 m | 50 500 | +0,678892730907 | −2,102379282569 |

### 7. Umsetzung und Abnahme

1. **Klassentabelle und Strahlen.** Mit den 45 Fällen und den
   analytischen Flächen beginnen. Optionen, Java-API, CLI und
   Einzelhilfe gemeinsam liefern. Rotationen auf quadratischen
   Gittern prüfen. Auf rechteckigen Gittern beim Drehen auch dx
   und dy tauschen.
2. **TPI.** Den bestehenden Kern mit expliziten Halbachsen zuerst
   gegen die Einzelaufrufe absichern. Danach die Liste, bandweise
   Gültigkeit, Metadaten und Schreiber ergänzen. Alle bisherigen
   T1- und Reliefprodukte einschliesslich Simple Red Relief müssen
   unverändert bleiben.
3. **Vergleich.** [verify.py](../src/test/reference/verify.py) um
   eine unabhängige Rechnung auf dem lokalen DTM erweitern. Für TPI
   Nachbarn direkt aus Zellkoordinaten bestimmen. Einzelaufrufe und
   Mehrbandresultat exakt vergleichen. Für unabhängige Summation
   höchstens `1e-12 × max(1, |Referenz in m|)` wegen der Summenfolge.
   Bei Klassen und Masken gilt exakte Gleichheit zur definierten
   Regel. Unterschiede bei Grenzfällen einzeln untersuchen. GRASS
   separat mit den Java-Ergebnissen wiederholen. Die gemeinsame
   Stütze, beide einseitig gültigen Mengen und alle zehn Zeilen der
   Verwechslungsmatrix ausweisen. Jede Abweichung erklären. Keine
   pauschale Trefferquote als Abnahme. Externe Werkzeuge bleiben
   ausserhalb der Laufzeit und der Standardtests.
4. **Integration.** Gesamtbild, ungerades Fenster, äquivalente Bounds,
   Kacheln über Rücken und Löcher, 16er-, 64er- und 256er-Blöcke,
   1 und 4 Worker vergleichen. Direktes und temporäres COG, getrennte
   Kacheln mit nur einem gültigen Band, Wiederaufnahme, Unterbrechung,
   vorhandenes Ziel und wechselnden HTTP-ETag prüfen. Ausgabe erneut
   öffnen, einschliesslich Übersichten, Bandnamen, horizontalem CRS,
   Pixelkonvention und NoData.
5. **Last.** Auf Solothurn Radien 2, 5, 10 m für Geomorphons und den
   TPI-Stapel 1, 5, 10 m gegen drei Einzelaufrufe messen. Zusätzlich
   ein 1024²-Gitter mit periodisch wiederholtem Rücken und Tal prüfen.
   Bei identischer Blockgrösse und Kompression lesen, rechnen und
   schreiben getrennt messen. Pro Fall ein Warmlauf, drei Messungen,
   Median und Spannweite, Zellen/s, gelesene Werte einschliesslich
   Puffer und COG-Wiederholungen, Heap und Spitzen-RSS festhalten.
   Erwarteter Nutzen des Stapels ist ein gemeinsames Lesefenster je
   Block. Messung vor weiteren Optimierungen. Mit `-Xmx128m` zu
   grosse Fenster und Bandzahlen vor der Allokation ablehnen.
6. **Dokumentation.** README, Javadoc, CLI-Hilfe, Einstieg,
   [Geomorphometrie](master.adoc), `docs/morphometry/geomorphons.adoc`,
   TPI-Referenz, Ausgaberegeln und Rezeptindex zusammen nachführen.
   Die allgemeine Aussage über gleichzeitig fehlende Bänder für TPI
   präzisieren. Ausführbare Beispiele unter `examples/morphometry/`
   mit gleicher CLI und beidseitigen Links unter `docs/recipes/morphometry/`.

| Bebildertes Rezept | Inhalt und überprüfbares Ergebnis |
|---|---|
| Zehn Formen lesen | Zehn synthetische Zentren mit Höhenprofilen, Richtungszeichen und dem tatsächlich ermittelten Klassencode. |
| Kleinform oder breites Tal? | Rücken und Talboden aus Abschnitt 6 bei 5 und 12 m. Höhenquerschnitt, Klassen und beide TPI-Werte auf gemeinsamer Meterskala. |
| Solothurn auf drei Massstäben | DTM ©swisstopo 2025. Klassen bei 5 m mit 1° und 3° auf derselben Legende, dazu TPI bei 1, 5 und 10 m mit gleicher symmetrischer Skala. Kontrollzellen und fehlende Ränder markieren. |

Damit erhalten Geomorphons drei Beispiele und TPI zusammen mit dem
[vorhandenen Beispiel](recipes/morphometry/local-terrain.adoc) ebenfalls
drei. In den Klassenbildern NoData getrennt von Flat darstellen.
Alle Abbildungen aus tatsächlichen Läufen mit `./gradlew docImages`
erzeugen, zwei Läufe per SHA-256 vergleichen und den lokalen
Thoth-Biblios-Build samt Bildern und Navigation prüfen.
Die Ergebnisse der [gemeinsamen Abnahme](#gemeinsame-abnahme)
einschliesslich Distribution und installiertem Beispiel stehen im
[Etappenprotokoll](implementation-log.md#t61--geomorphons-und-geländemassstäbe).

## T6.2 – Erweiterte Hydrologie

**[Umgesetzt und geprüft](implementation-log.md#t62--erweiterte-hydrologie).** Zwei neue
Befehle in `terrain hydrology`. Beide rechnen einmal auf dem ganzen
Quellgebiet. Die vorhandenen D8-Befehle und ihre Vorgaben bleiben erhalten.

| Frage | Verfahren | Ergebnis |
|---|---|---|
| Wie hoch liegt eine Zelle über dem ersten Gewässer, zu dem sie entwässert? | `hand` mit DEM, vollständigem D8-Netz und Gewässermaske | `height_above_drainage` in m |
| Wie verteilt sich der Beitrag über mehrere Gefälle? | `mfd-accumulation` auf einem DEM | `equivalent_cells` in `1`, `contributing_area` in `m2` oder `specific_contributing_area` in `m` |

HAND benötigt die **Höhen** zusätzlich zu den beiden Rastern aus T5.
D8 bestimmt den Weg, die Maske den Bezugspunkt. MFD (Multiple Flow
Direction) berechnet die Akkumulation direkt. Die acht Anteile sind
Zwischenwerte. Es entsteht kein zweites Richtungsformat. Für HAND,
`watershed` und die bestehende `flow-accumulation` gilt weiterhin D8.
Die horizontale MFD-Fläche kann direkt in `streams` einfliessen,
die spezifische Fläche zusammen mit der Neigung in `twi`.

Die Wahl der Oberfläche bleibt sichtbar. Kein automatisches Füllen,
Durchbrechen, Ausrichten der Raster oder Ableiten eines Gewässernetzes. Die Ergebnisse
beschreiben das vorgegebene Gelände. Sie liefern weder Wasserstände noch
Überflutungstiefen oder Abflussmengen. Strahler-Ordnung und Fliessweglänge
folgen in [T8.2](#t82--gewässerlinien-strahler-ordnung-und-fliessweglänge).
D-Infinity, Senkenspeicher und Einbrennen von Gewässern bleiben offen.

### 1. Aufrufe und Parameter

Aufrufe auf dem [Solothurner DTM](../examples/fixtures/README.md).
Die ersten vier Befehle gibt es seit T5. Für HAND bewusst dieselben
Richtungen und Gewässer mit zwei verschiedenen Höhenrastern verwenden.

```sh
dem=examples/fixtures/solothurn.tif
terrain hydrology fill-depressions "$dem" filled.tif
terrain hydrology flow-direction filled.tif d8.tif
terrain hydrology flow-accumulation d8.tif area.tif --unit m2
terrain hydrology streams area.tif network.tif --min-area 100

terrain hydrology hand filled.tif d8.tif network.tif hand.tif
terrain hydrology hand "$dem" d8.tif network.tif original.tif --window 77,135,1,1
terrain hydrology mfd-accumulation "$dem" fractions.tif
terrain hydrology mfd-accumulation "$dem" concentrated.tif --exponent 2
terrain hydrology mfd-accumulation filled.tif spread.tif --flats route --unit m2
terrain hydrology mfd-accumulation filled.tif sca.tif --flats route --unit m --flow-width 1
```

Java mit einem offenen `RasterSource dem` und den geschachtelten Typen
von [Hydrology](../src/main/java/ch/so/agi/terrain/hydrology/Hydrology.java).
Wie bisher bleibt die Quelle bis zum Ende der Berechnung offen.

```java
var original = Hydrology.on(dem);
var filled = original.fillDepressions();
var terrain = Hydrology.on(filled);
var d8 = terrain.flowDirection();
var area = Hydrology.flowAccumulation(d8, Unit.M2);
var network = Hydrology.streams(area, 100);
var hand = terrain.hand(d8, network);
hand.write(Path.of("hand.tif"));
var low = original.hand(d8, network).samples(new Window(77, 135, 1, 1));

var cells = original.mfdAccumulation();
var steep = original.mfdAccumulation(Unit.CELLS, new MfdOptions(2, Flats.STOP));
var routed = new MfdOptions(1.1, Flats.ROUTE);
var spread = terrain.mfdAccumulation(Unit.M2, routed);
var sca = terrain.mfdSpecificContributingArea(1, routed);
```

Mit geöffneten Dateien genügt `Hydrology.on(dem).hand(directions, streams)`.
Bei Mehrbanddaten z. B. `Hydrology.on(new ElevationBand(dem, 1)).hand(directions, 2, streams, 3)`.
CLI-Entsprechung nach den vier Pfaden
`--dem-band 1 --direction-band 2 --stream-band 3`. Bandangaben sind
unabhängig voneinander. Keine Bandwahl für ein fertiges `Result`.

| Verfahren | Java | CLI | Werte, Einheit, Kombinationen und Vorgabe |
|---|---|---|---|
| HAND | `on(dem)` oder `on(ElevationBand)` oder `on(filledOrBreached)` | Erstes Raster, `--dem-band` | Pflicht. Referenzhöhen in m, Band ab 0, Standard 0. Beide Höhen aus demselben Band. |
| HAND | `directions[, directionBand]` | Zweites Raster, `--direction-band` | Pflicht. Vollständige [D8-Codes](hydrology/flow-direction.adoc), Band ab 0, Standard 0. |
| HAND | `streams[, streamBand]` | Drittes Raster, `--stream-band` | Pflicht. [Gewässermaske](hydrology/streams.adoc) mit 0 für Hintergrund und 1 für Gewässer, Band ab 0, Standard 0. |
| MFD | `on(dem)`, `on(ElevationBand)` oder `on(filledOrBreached)` | Ein DEM, `--band` | Pflicht. Höhe in m, Band ab 0, Standard 0. |
| MFD | `MfdOptions.exponent` | `--exponent` | Endlich > 0, dimensionslos. Standard 1,1. Grössere Werte bevorzugen steilere Gefälle. |
| MFD | `MfdOptions.flats` | `--flats stop\|route` | `stop` ist der reine FD8-Standard. `route` ergänzt die bekannte Ebenenführung nur an Zellen ohne tieferen Nachbarn. |
| MFD | `on(…, NoDataEdge)` | `--nodata-edge barrier\|outlet` | Wirkt nur bei `route`. Standard `barrier`, bei `on(result)` geerbte Regel. In der CLI explizit nur mit `--flats route` zulassen. |
| MFD | `Unit` | `--unit cells\|m2\|m` | `cells` als Standard einschliesslich Eigenanteil. Zelläquivalente können Bruchteile sein. `m2` für Fläche, `m` für spezifische Fläche. |
| MFD | `mfdSpecificContributingArea(flowWidthMetres, options)` | `--flow-width` | Endlich > 0 m, nur mit `--unit m`. Ohne Angabe mittlere Zellweite wie [bei D8](hydrology/flow-accumulation.adoc). |
| Beide | `Result.samples`, `Result.write` | Ausgabeziel, `--window` oder `--bounds`, [Schreiboptionen](output.adoc) | Ganze Quelle als Vorgabe. Neue lokale Datei in der CLI. Fenster ab 0, Bounds in Quellkoordinaten. Nur Ausgabe begrenzen. |

- `MfdOptions(double exponent, Flats flats)` mit `DEFAULT`. Die Kurzformen
  `mfdAccumulation()` und `mfdAccumulation(Unit)` delegieren an
  `mfdAccumulation(Unit, MfdOptions)`. Die CLI bezieht die Vorgaben aus Java.
  Die bestehende D8-Vorgabe für `flow-direction` bleibt `route`.
  Im MFD-Standard gibt es für ein Gefälle von null kein positives Gewicht.
- Für HAND die beiden Dateiüberladungen mit und ohne explizite Indizes,
  `hand(Result directions, Result streams)` und die Kombination aus
  fertigen Richtungen und offener Netzdatei mit optionalem Band vorsehen.
  Das erlaubt ein externes Gewässernetz bei selbst berechnetem D8.
  `Hydrology.streams(Result area, double minAreaM2)` gibt die vollständige
  Maske als unveränderliches `Result` samt Gitter zurück. Dafür den
  vorhandenen Fensterkern über das ganze Gebiet aufrufen und dessen
  frischen Puffer übernehmen. Die bisherigen lokalen Fensteraufrufe und
  `writeStreams` bleiben unverändert. Keine nackten Arrays ohne Gitter.
- `--min-area` bleibt bei `streams`. HAND bekommt das gewählte Netz.
  Kein `--band` bei HAND, keine Wahl von `--flats` oder `--nodata-edge`
  für vorgegebene Pfeile. Beide Befehle lehnen `--compute-edges` ab.
  Keine Aliasse oder doppelten Angaben. Gemeinsame Optionen am
  [RasterCli](https://github.com/edigonzales/raster-java/blob/ba8ecb92335bad54bd3f3643e2f097885fd9e738/src/main/java/ch/so/agi/raster/RasterCli.java)
  und der installierten Hilfe bei `ba8ecb9` abgeglichen.

### 2. HAND entlang des tatsächlichen D8-Wegs

Die Bezugshöhe folgt dem verbundenen Abflussweg wie bei
[Nobre et al. (2011)](https://doi.org/10.1016/j.jhydrol.2011.03.051).
Für eine gültige Zelle i sei s die **erste** Gewässerzelle auf ihrem
D8-Weg, beginnend bei i selbst.

```text
HAND(i) = z(i) − z(s)    [m]
```

1. **Gitter prüfen.** Drei vollständige, nordorientierte Raster auf
   demselben projizierten Metergitter verlangen. Breite, Höhe, West,
   Nord, beide Schrittweiten, horizontales EPSG und Pixelkonvention
   wie bei TWI vergleichen. Horizontale Gitter vergleichen, denn nur
   das DEM trägt Höhen. `Elevation.survey` prüft dazu die Eingabe
   einschliesslich Höhenbezug, Einheit und Mehrdeutigkeit der Z-Abbildung.
   Keine zweite Höhenquelle, keine vertikale Transformation.
2. **Gültigkeit prüfen.** Rohmarker, NaN und explizite Maske vor
   Skalierung und Offset beachten. Für Richtung und Netz nur numerische,
   unskalierte Bänder, Offset 0, Einheit `1` oder fehlend. D8 reserviert
   alle neun Codes, die Maske reserviert 0 und 1 auch in Teilbildern.
   Gemeinsame Lücken ergeben NoData. Bei abweichenden Gültigkeitsmasken
   eine betroffene Position und die Rolle nennen und abbrechen.
   Eine unbekannte Gewässerzuordnung darf keinen scheinbar sicheren
   Pfad zum nächsten bekannten Gewässer erzeugen. Ein lückenloses Netz
   ohne gesetzte Einsen ist zulässig.
3. **Netz prüfen.** `D8.order()` für alle gültigen Zellen verwenden.
   Ungültige Codes, Pfeile nach aussen oder in Lücken und Zyklen
   führen auch hinter einem Treffer und ausserhalb des Fensters zum
   Fehler. Vorgegebene Richtungen bleiben verbindlich. Eine Steigung
   im gewählten Höhenband ist kein Fehler im Richtungsgraphen.
4. **Zielhöhe übertragen.** Ergebnispuffer auf Gewässern mit `z(i)`,
   sonst mit NaN belegen. Topologische Reihenfolge rückwärts durchlaufen.
   Gewässer behalten ihre Höhe, auch bei weiterführendem Pfeil.
   Andere Zellen übernehmen bei vorhandenem Pfeil die Zielhöhe der
   Folgezelle. Endet der Weg ohne Treffer, bleibt NaN. Danach einmal
   pro erreichtem Zentrum die Zielhöhe von der eigenen Höhe abziehen.
   So bleiben Zielhöhen bis zur letzten Subtraktion erhalten. Keine
   Rekursion, wiederholte Pfadsuche oder Summe einzelner Höhenschritte.
5. **Interpretation.** Gewässerzellen liefern 0 m. Auch andere Zellen
   können auf gleicher Höhe liegen. Ein Weg auf dem gefüllten DEM kann
   vom ursprünglichen Tiefpunkt zu einem höheren Gerinne führen.
   Negative Differenzen aus dem Original ausgeben und erklären.
   Kein Absolutbetrag und kein Abschneiden bei 0.

### 3. Mehrfachabfluss über acht Nachbarn

Referenz für den Standard ist
[WhiteboxTools FD8FlowAccumulation 2.4.0](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/fd8_flow_accum.rs).
Alle gültigen, **streng tieferen** Nachbarn erhalten einen Anteil.
Für jede Verbindung von i nach j die tatsächliche Distanz zwischen
Zellzentren verwenden. Diagonaler Kontakt über eine Ecke zählt wie bei D8.

```text
dij = dx, dy oder hypot(dx, dy)                 [m]
gij = (z(i) − z(j)) / dij                       [1]
qij = (gij / max_k gik)^p
wij = qij / sum_k qik
C(i) = 1 + sum_h C(h) × whi                    [Zelläquivalente]
A(i) = C(i) × dx × dy                           [m²]
a(i) = A(i) / b,  b standardmässig (dx + dy)/2 [m]
```

- Durch das grösste positive Gefälle teilen, bevor potenziert wird.
  Der gemeinsame Faktor kürzt sich heraus. Mindestens ein Gewicht vor
  Normierung ist 1. Bei p = 1 gilt lineare Verteilung, gleiche Gefälle
  erhalten gleiche Anteile. Keine Zusatzgewichte nach Kantenlänge,
  kein Umschalten auf D8 ab einer Fläche, kein Logarithmus im Ergebnis.
  Für nicht darstellbare Differenzen, positive Gefälle oder auf null
  unterlaufene positive Gewichte mit Zellposition abbrechen.
- **Ohne Gefälle** bei `stop` alles lokal behalten. Bei `route` genau
  den vorhandenen D8-Schritt über eine Ebene verwenden, sofern er zu
  einem gleich hohen Nachbarn führt. Sein Gewicht ist 1. Die Distanz
  in Schritten zum nächsten Abstieg oder offenen Rand sinkt dabei.
  Offene Enden und geschlossene Ebenen ohne Weg behalten die Beiträge.
  Bei tieferen Nachbarn immer über alle Gefälle verteilen. Keine
  zusätzliche Ableitung über den Rand oder in NoData. `outlet` öffnet
  lediglich Nachbarn von Lücken für die Ebenensuche.
- **Reihenfolge.** Im ersten Durchgang je Ziel die Anzahl eingehender
  Kanten zählen. In Zeilenfolge alle gültigen Zellen ohne Zufluss
  einreihen. Pro entnommener Zelle die Anteile in fester Reihenfolge
  NE, E, SE, S, SW, W, NW, N verteilen. Den Zähler jedes Ziels einmal
  reduzieren und bei null einreihen. Durchgehend Float64. Pro gültiger
  Zelle genau ein Eigenanteil, pro Lücke keiner. Ein einzelner gültiger
  Punkt hat C = 1. Auf leerem Gebiet bleibt alles NoData.
- **Bilanz.** Alle gültigen Zellen müssen genau einmal verarbeitet
  werden. Jedes Ende einschliesslich innerer Senken zählt zur Bilanz.
  Die Summe der Endbeiträge vor Einheitenumrechnung muss der Anzahl
  gültiger Zellen entsprechen. Im Test kompensiert summieren. Keine
  Rundung zu ganzen Zellen oder Korrektur am letzten Auslass. Erst
  das fertige C wie bei D8 in die gewünschte Einheit umrechnen.
  Horizontale Fläche und spezifische Fläche bleiben mit `streams` bzw.
  `twi` kompatibel. Eine Schwellenmaske aus verteilter Fläche muss
  nach einer Aufteilung nicht zusammenhängend sein.

### 4. Einbau in T5 und Speicher

1. **HAND.** In [Drainage](../src/main/java/ch/so/agi/terrain/internal/Drainage.java)
   den Metadatencheck und das blockweise Lesen von Richtungen für
   `hand` und die bisherigen Aufrufer gemeinsam nutzen. Vor der ersten
   grossen Allokation alle Gitter und das Gesamtbudget prüfen.
   `networkSize` mit 21 Byte allein genügt hier nicht. Den Gittervergleich
   aus [HydroMetrics](../src/main/java/ch/so/agi/terrain/internal/HydroMetrics.java)
   mit TWI teilen. Dateimasken blockweise direkt in den Zielhöhenpuffer
   einlesen. Bei fertiger Maske nur lesen, nie deren Werte überschreiben.
   Die Rückwärtsauswertung gehört neben `watershed` in
   [D8](../src/main/java/ch/so/agi/terrain/internal/D8.java).
2. **MFD.** Nachbarindex, Distanz, Unterbrechung und Umrechnung aus
   D8 verwenden. Die Umrechnung nach der Bilanz für beide Verfahren
   auslagern. Zwei Durchgänge über dieselben Kanten, zuerst zählen,
   danach gewichten. Acht temporäre Plätze je Verarbeitungslauf reichen.
   Für `route` zunächst `directions(Flats.ROUTE)` verwenden und nur an
   Zellen ohne tieferen Nachbarn dessen Pfeil berücksichtigen.
   Keine zweite Ebenensuche, keine sortierte Höhenliste in Java,
   keine acht vollständigen Gewichtsraster oder allgemeine Graph-API.
3. **Ausgabe.** `Drainage.Kind` und `Map` um die neuen Ergebnisse
   ergänzen. Fertige Richtung, Maske, Höhen und Flächen nach ihrer
   fachlichen Rolle prüfen. Flächen teilen die bestehenden Typen AREA
   und SPECIFIC. `Result` bleibt nach Schliessen der Quellen nutzbar.
   Je ein Float64-Band, horizontales CRS und Pixelkonvention erhalten.
   Nur gefüllte und durchbrochene Höhen behalten den Höhenbezug.
   Für HAND sind nächste Nachbarn und gemittelte Übersichten zulässig,
   für Maske und MFD nur nächste Nachbarn. NoData standardmässig NaN.
   Für HAND 0 und für die Netzmaske 0 und 1 immer als Marker sperren.
   Sonst Kollisionen mit gültigen Werten und Übersichten wie bisher prüfen.
4. **CLI.** In [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
   `HYDROLOGY`, `OPTIONS`, Gruppen- und Einzelhilfe sowie `hydrology`
   ergänzen. Statt `twoRasterInputs` die Anzahl der Raster für die
   jeweiligen Rasterbefehle einmal bestimmen. Daraus Pflichtpositionen,
   Ausgabeindex, Optionsbeginn und Zulässigkeit von `--band` ableiten.
   `difference` und `twi` haben zwei, `hand` drei Eingaben. Positionsregeln
   für Berichte und `cut-fill` beibehalten. Alle Quellen zuverlässig
   schliessen, Annahmen nur für das DEM melden. Im Hilfetext den bisherigen
   D8-Standardzweig explizit `flow-accumulation` zuordnen. Einstellungen
   für Einheiten und Breite mit MFD teilen. Rechnungen bleiben in Java.

**Budget vor dem Lesen.** Für N Quellzellen gelten
`Elevation.resultBudget()` und die bestehende Arraygrenze. Mit `long`
ohne Überlauf prüfen. Konservative Obergrenzen einschliesslich übergebener
Ergebnisse, ohne zusätzliche vom Aufrufer behaltene Produkte.

| Lauf | Gleichzeitig berücksichtigte Felder pro Zelle | Byte/Zelle |
|---|---|---:|
| Netz als `Result` aus Fläche | Fläche 8, Maske 8 | 16 |
| HAND mit Netzdatei | Höhen 8, D8 8, Zielhöhe bzw. Ergebnis 8, Zuflüsse 1, Reihenfolge 4 | 29 |
| HAND mit fertigem Netz | Wie oben plus unveränderliche Maske 8 | 37 |
| MFD `stop` | Höhen 8, Beiträge 8, Zuflüsse 1, Warteschlange 4 | 21 |
| MFD `route` | Wie oben plus D8-Pfeile 8. Die temporären Felder der Ebenensuche vorher freigeben. | 29 |

Eingaben nacheinander in 256er-Blöcken lesen. Unterbrechungen beim
Lesen und auch in langen Ketten prüfen. Jeder globale Lauf ist seriell
und linear in der Zellzahl. `--threads` betrifft die Ausgabekopien.
Fensterkopien, TIFF-Blöcke und vollständige Dateikacheln separat wie in
`Map.samples/save` budgetieren. `TerrainWriter` darf nur Kopien kodieren.
Ein direktes COG, `--cog-temp` und getrennte Dateien dürfen die globale
Berechnung innerhalb eines Aufrufs nicht wiederholen.

### 5. Unabhängige Sollfälle

**HAND.** Synthetisches 5 × 3 Raster, 1 m Zellweite. Erster Wert im
Nordwesten. Der D8-Lauf nutzt `--flats stop`.

```text
Höhe (m)           D8                  Gewässer         HAND (m)
10  9  8  7  6      2  2  2   2   0    0 0 0 1 1       3 2 1 0 0
12 11 10  9  8      1  1  1   1 128    0 0 0 0 0       5 4 3 3 2
10 10 11 12 13      0  0  1 128 128    1 0 0 0 0       0 – 5 6 7
```

Bei 0/0 ist die Gewässerzelle 0/2 nur 2 m entfernt. Der Pfeilweg
erreicht zuerst 3/0 in 3 m Entfernung. Damit ergeben sich 10 − 7 = 3 m.
Der zweite Treffer bei 4/0 zählt nicht. Bei 1/2 endet der Weg trotz
benachbartem Gewässer ohne Treffer. Zusatzfälle mit vorgegebenen Pfeilen
`2,2,0` und Netz `0,0,1` auf `8,10,9` m ergeben `−1,1,0` m.
Konstante Höhenverschiebung ändert HAND nicht. Alle Zellen als Gewässer
geben nur gültige Nullen, eine leere Maske nur NoData.

**MFD.** Wenn nicht anders angegeben 1-m-Zellen, `stop` und Ausgabe
in Zelläquivalenten. Nicht genannte Nachbarn sind Lücken.

| Aufbau | Erwartung |
|---|---|
| Zeile `9,10,8` m | p = 1 gibt West/Ost 1/3 und 2/3, damit C = 4/3, 1, 5/3. p = 2 gibt C = 1,2 / 1 / 1,8. Standard westlicher Anteil `1 / (1 + 2^1.1)`. |
| Zentrum 10 m, Nord und Ost je 4 m, Zellen 2 × 3 m | p = 1 verteilt 2/5 nach Nord und 3/5 nach Ost. Dort A = 8,4 und 9,6 m². Standardbreite 2,5 m gibt 3,36 und 3,84 m, Breite 5 m halbiert beide. |
| Zentrum 10 m, Ost und Nordwest je 8 m | p = 2, Verhältnis 2 zu 1 zugunsten der Achse. |
| Raute mit Nord 3, West und Ost 2, Süd 1, Zentrum fehlt | Beide Äste erhalten 1,5. Unten kommen genau 4 an. |
| Innere Zeile `5,4,4,4,3` mit Lücken ringsum | `stop` liefert `1,2,1,1,2`. `route` mit Barriere liefert `1,2,3,4,5`. Bei `outlet` sind die flachen Zellen offen und das Ergebnis entspricht `stop`. |
| Eine gültige Zelle, isolierte Senke, geschlossene Ebene, nur Lücken | Alle Beiträge bleiben bilanziert. Kein erfundener Auslass, keine Division durch null. |
| Sehr grosse Gefälle, sehr grosses p, nicht darstellbare Fläche oder Breite | Normieren vor Potenzierung. Bei nicht darstellbarem Ergebnis klarer Fehler ohne Ausgabedatei. |

### 6. Vorversuch auf swissALTI3D

**Stand vor der Implementierung.** T5-CLI aus `e212dd1`, unabhängige
Python-Rechnung mit GDAL 3.13.3 und NumPy 2.5.3 sowie WhiteboxTools
2.4.0 mit einem Worker. Der [Vergleich mit Java](implementation-log.md#solothurn-und-unabhängige-referenzen) bestätigt die Prüfziele.
[Solothurn](../examples/fixtures/README.md), ©swisstopo 2025, EPSG 2056,
290 × 242 gültige Float32-Höhen, 0,5 m, 70 180 Zellen. Spalte/Zeile ab 0.

**HAND.** Das Netz aus Abschnitt 1 mit 2178 gesetzten Zellen bei
mindestens 100 m² bleibt in allen Fällen gleich. In Python von jeder
Zelle aus bis zum ersten Treffer oder Ende gehen. Für den Vergleich
[ElevationAboveStream](https://raw.githubusercontent.com/jblindsay/whitebox-tools/v2.4.0/whitebox-tools-app/src/tools/hydro_analysis/elevation_above_stream.rs)
mit demselben Netz aufrufen. WhiteboxTools leitet seine eigenen
Richtungen aus dem Höhenmodell mit strengem Gefälle ab. Daher jeweils
mit `flow-direction --flats stop` auf demselben DEM vergleichen.
Für `route` und abweichende Höhenquelle dient der direkte Pfadvergleich.

| Höhen / D8-Grundlage / Ebenen | Erreicht | Davon 0 m | Negativ | Minimum / Maximum in m |
|---|---:|---:|---:|---|
| Original / Original / stop | 22 225 | 2178 | 0 | 0 / 12,986389 |
| Gefüllt / gefüllt / stop | 21 420 | 2178 | 0 | 0 / 12,986389 |
| Gefüllt / gefüllt / route | 65 235 | 5274 | 0 | 0 / 13,072845 |
| Original / gefüllt / route | 65 235 | 2181 | 1959 | −0,674591 / 13,077026 |

Beide `stop`-Läufe stimmen in allen Masken und Werten mit WhiteboxTools
überein, ebenso das 5 × 3 Beispiel. Mit `route` auf der gefüllten
Fläche erreichen 43 815 weitere Zellen das Netz. Bei 145/121 führt
der Weg zu 153/116, HAND 4,986419677734375 m. Die nächste Netzmitte
aus T5.2 wäre 152/115. Bei 77/135 führt er zu 83/141. Auf der
gefüllten Fläche beträgt die Differenz 0 m, auf dem ursprünglichen
DTM −0,674591064453125 m. Die Gewässermaske bleibt in beiden Fällen gleich.

**MFD.** Vergleich in Zelläquivalenten. In Python nach abnehmender
Höhe sortieren, bei `route` innerhalb gleicher Höhen nach abnehmender
Restweglänge aus D8. Gefälle direkt potenzieren und mit `math.fsum`
normieren. Ein zweiter Versuch nutzt die geplante Warteschlange und
die Normierung vor dem Potenzieren. Keine Schwelle für einen Wechsel
zu D8. WhiteboxTools nur mit `stop` vergleichen.

| DEM / p / Ebenen | Endzellen | Grösstes C | Position | C bei 210/241 | Max. Fehler zu WhiteboxTools / Position |
|---|---:|---:|---|---:|---|
| Original / 1,1 / stop | 2914 | 1087,923806 | 77/135 | 4,305924 | 3,054 × 10⁻⁵ bei 78/135 |
| Original / 2 / stop | 2914 | 1039,502273 | 77/135 | 4,491586 | 4,637 × 10⁻⁵ bei 77/135 |
| Gefüllt / 1,1 / stop | 7549 | 875,325104 | 223/220 | 7,117837 | 3,024 × 10⁻⁵ bei 223/220 |
| Gefüllt / 2 / stop | 7549 | 863,307797 | 223/220 | 7,685642 | 2,961 × 10⁻⁵ bei 67/241 |
| Gefüllt / 1,1 / route | 147 | 34 840,624928 | 210/241 | 34 840,624928 | Eigenständige Ebenenregel |

Bei allen vier FD8-Läufen stimmen nach Rundung auf das Ausgabeformat
Float32 sämtliche 70 180 Werte exakt mit WhiteboxTools überein.
Die grösste relative Abweichung vor Rundung liegt unter 6 × 10⁻⁸.
Der Vergleich beider Python-Wege ergab höchstens 2,19 × 10⁻¹¹
Zelläquivalente Differenz bei 215/232 im letzten Lauf und in allen
Fällen relativ weniger als 2 × 10⁻¹⁵. Gewichtssummen wichen höchstens
2,23 × 10⁻¹⁶ von 1 ab. Die kompensierte Endsumme betrug 70 180
bis auf höchstens 1,46 × 10⁻¹¹. Auch Aufteilung, Rechteck und Raute
aus Abschnitt 5 mit WhiteboxTools für p = 1 und 2 geprüft.

Externe Kontrolle je Kombination mit neuen Ausgabepfaden wiederholen.
Für WhiteboxTools die gefüllte Oberfläche und Maske aus Abschnitt 1
verlustfrei als unkomprimierte Float32-Kopien mit NoData −9999
bereitstellen. Dies ist hier möglich, weil der Füllstand aus den
vorhandenen Float32-Höhen stammt. Gleichheit der Eingaben prüfen.

```sh
gdal_translate -ot Float32 -a_nodata -9999 -co COMPRESS=NONE -co TILED=NO filled.tif f32.tif
gdal_translate -ot Float32 -a_nodata -9999 -co COMPRESS=NONE -co TILED=NO network.tif s32.tif
whitebox_tools -r=ElevationAboveStream --dem="$PWD/f32.tif" --streams="$PWD/s32.tif" -o="$PWD/wb-hand.tif"
whitebox_tools -r=FD8FlowAccumulation --dem="$PWD/f32.tif" --out_type=cells --exponent=1.1 -o="$PWD/wb-mfd.tif"
```

### 7. Reihenfolge und Abnahme

1. **HAND zuerst.** Sollfälle aus Abschnitt 5 in
   [HydrologyTest](../src/test/java/ch/so/agi/terrain/hydrology/HydrologyTest.java)
   anlegen. Netz als `Result` gegen `streams(area, window, minimum)`
   vergleichen. Danach HAND von Datei und aus Ergebnissen, Java-API,
   CLI und Einzelhilfe. Falsche Ergebnisarten, fehlende Eingaben,
   verschobene Gitter, PixelIsPoint, unterschiedliche CRS, Marker,
   Lücken, Masken, falsche Codes und Zyklus ausserhalb des Ausschnitts
   prüfen. Unveränderte Eingaben nach mehrmaliger Nutzung belegen.
2. **MFD.** Zuerst striktes Gefälle, dann explizite Ebenenführung
   und die drei Einheiten. Alle Gewichte an kleinen Gittern aus den
   empfangenen Anteilen prüfen. Bei höchstens einem tieferen Nachbarn
   je Zelle und gleicher Ebenenregel D8-Gleichheit verlangen.
   Verzweigungen, Wiedervereinigung, rechteckige
   Zellen, exakte Gleichstände, offene Ränder, diagonale Lücken und
   Abbruch während einer langen Kette prüfen. Für jede Option Kurzform,
   explizite Vorgabe, wirksame Änderung und Fehlerfälle. Insbesondere
   p ≤ 0, NaN, Unendlich, Breite ohne `m`, widersprüchliche Ebenen-
   und Lückenregeln sowie verfahrensfremde Optionen.
3. **Referenzen.** [verify.py](../src/test/reference/verify.py) bei
   `hydrology` erweitern. Die vorhandenen unabhängigen D8-Ziele und
   Füllstände für die Pfad- und Sortierrechnung verwenden. Masken,
   Klassen, HAND auf diesen Testhöhen und ganze Zellzahlen exakt.
   Für acht normierte Anteile höchstens `1e-14` absolute Summenabweichung.
   Für MFD-Werte und Endsumme `1e-12 × max(1, |Soll|)` wegen Potenzierung
   und Additionsfolge auf diesen Gittern. Endsumme vor der Umrechnung
   gegen die Zahl gültiger Zellen und Endfläche gegen deren Gesamtfläche
   prüfen. WhiteboxTools
   gesondert auf Float32 vergleichen. Abweichungen mit Anzahl, Maximum,
   Position und Ursache dokumentieren. Kein GIS im Standardtest.
4. **Integration.** Drei unterschiedlich skalierte Höhenbänder und
   getrennte Auswahl aller drei HAND-Quellen mit verschiedenen Indizes.
   Lokale Dateien und HTTP einschliesslich wechselndem ETag.
   Gesamtraster, ungerades `--window` und äquivalente `--bounds`,
   16er-, 64er- und 256er-Blöcke, 1 und 4 Worker, direktes und temporäres
   COG, `--tile-files` mit Fortsetzung und vorhandenes Ziel prüfen.
   Wege müssen mehrere Kachelgrenzen überschreiten. Beim erneuten Öffnen
   Werte, Einheiten, Grid, gültige Nullen, Übersichten und NoData prüfen.
   Regressionen besonders für `flow-direction`, `flow-accumulation`,
   `watershed`, `streams`, `twi`, `difference` und `cut-fill` ausschliessen.
5. **Last.** Solothurn und 1024²-Zellen mit langer D8-Kette, breitem
   Hang und Plateau. HAND mit Datei und fertigem Netz, MFD mit `stop`
   und `route` sowie D8 als Vergleich bei gleicher Oberfläche messen.
   Erst Werte und Bilanz prüfen. Bei identischer Kompression und
   Blockgrösse Lese-, Rechen- und Schreibzeiten, Durchsatz, gelesene
   Werte je Quelle, Heap, Spitzen-RSS und Cachezustand berichten.
   Ein Warmlauf und drei Messungen mit Median und Spannweite.
   Bei `-Xmx128m` sind 65 011 712 Byte verfügbar. 2000²-Zellen
   überschreiten bereits mit 21 Byte je Zelle das Budget.
   Auch mit `--window 1,1,1,1` vor den Banddaten ablehnen.
6. **Dokumentation und Distribution.** README, Javadoc, CLI-Hilfe,
   Einstieg, Hydrologie und Speicher in [master.adoc](master.adoc),
   Ausgaberegeln und Rezeptindex nachführen. `docs/hydrology/hand.adoc`
   und `mfd-accumulation.adoc` mit der D8-, Netz- und TWI-Referenz
   verlinken. Ausführbares Java unter `examples/hydrology/` und
   dieselben CLI-Aufrufe in `docs/recipes/hydrology/`. Bestehende T5-Beispiele
   verlinken.

| Bebildertes Rezept | Sichtbare Prüfung |
|---|---|
| Welches Gewässer zählt? | 5 × 3 Beispiel mit Höhen, D8-Pfeilen, zwei möglichen Zielen und HAND. 3 m bei 0/0, fehlender Wert bei 1/2. |
| Welche Höhen verwenden? | Solothurn mit demselben Netz. HAND auf gefülltem und ursprünglichem DEM, gleiche Meterskala mit negativen Werten, markierter Weg von 77/135 nach 83/141. |
| Wie teilt sich der Abfluss? | Verzweigung und Raute, gemessene Beiträge für p = 1 und 2, Eigenanteile und Endsumme sichtbar. |
| Wohin fliesst eine Ebene ab? | Gefülltes Solothurn bei p = 1,1 mit `stop` und `route`. Auf gemeinsamer Skala die Endzellen markieren und die Beiträge bei 210/241 vergleichen. Logarithmische Farbskala nur für die Darstellung kennzeichnen. |

Pro Verfahren zwei Rezepte mit gegenseitigen Links, Alt-Text,
Einheiten und Herkunft. Gültige Null und NoData visuell trennen.
Alle Bilder mit `./gradlew docImages` aus den Läufen erzeugen,
zwei Durchgänge per SHA-256 vergleichen. Lokales Thoth Biblios
einschliesslich Navigation und Bildern prüfen. Die
[gemeinsame Abnahme](#gemeinsame-abnahme) mit Gradle, Javadoc,
installierter CLI und entpackter ZIP auf Java 21 ist im
[Etappenprotokoll](implementation-log.md#t62--erweiterte-hydrologie) dokumentiert.

## T7 – Schatten und Solarenergie

**[Umgesetzt und geprüft](implementation-log.md#t7--schatten-und-solarenergie).**
Die [Java-API](../src/main/java/ch/so/agi/terrain/solar/Solar.java)
und `terrain solar` bieten fünf Verfahren. Die [acht Rezepte](recipes/solar/sunlight.adoc)
verwenden dieselben Eingaben für Java und CLI. Die [Prüfwerte](#t7-prüfwerte)
dienen dem [separaten Referenzlauf](../src/test/reference/solar.py).

| Schritt | Frage | Befehl | Ergebnis |
|---|---|---|---|
| 1 | Verdeckt das Gelände den Sonnenmittelpunkt? | `shadow-mask` | `shadow_mask`, Einheit `1`, 1 im Schatten, 0 in der Sonne |
| 2 | Wo steht die Sonne an einem Ort zu einem Zeitpunkt? | `position` | Ein Datensatz mit wahrem Azimut, Gitterazimut und Höhe in Grad |
| 2 | Wie lange ist die Sonne geometrisch sichtbar? | `sunshine-duration` | `sunshine_duration` in `h` |
| 3 | Welche Leistung trifft die Geländeoberfläche? | `irradiance` | Direkt, diffus und gesamt in `W/m2` |
| 3 | Welche Energie kommt im Zeitraum an? | `irradiation` | Direkt, diffus und gesamt in `Wh/m2` |

Ein gemeinsamer Sonnenstand gilt je Zeitpunkt für das gesamte DEM oder DOM.
Gebäude und Vegetation wirken genau so, wie die Höhen sie abbilden.
Der Suchradius begrenzt den Geländeanteil. Berge jenseits davon fehlen.
Die Dauer beschreibt die Sicht zum Sonnenmittelpunkt. Die Leistung
hängt zusätzlich von der Flächennormale und den vorgegebenen
Strahlungskomponenten ab. Keine Wetter-, Wolken-, Ertrags- oder
Anlagensimulation. Keine automatische Beschaffung von Strahlungsdaten.

### 1. Java und CLI

Beispielaufrufe für den [Solothurner Ausschnitt](../examples/fixtures/README.md).
Alle Zeitangaben in UTC. Die beiden Intensitäten sind ein kontrolliertes
Rechenbeispiel. Die Abfrage `position` benötigt weder eine Rasterdatei
noch den CRS-Katalog.

```sh
dem=examples/fixtures/solothurn-dsm.tif
terrain solar shadow-mask "$dem" shadow.tif --radius 20 --sun-azimuth 180 --sun-elevation 30
terrain solar position --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --time 2026-06-21T12:00:00Z
terrain solar sunshine-duration "$dem" hours.tif --radius 20 \
  --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --start 2026-06-21T00:00:00Z --end 2026-06-22T00:00:00Z --step-seconds 300
terrain solar irradiance "$dem" power.tif --radius 20 --sun-azimuth 180 --sun-elevation 30 \
  --dni 800 --dhi 100
terrain solar irradiance "$dem" diffuse.tif --radius 20 --sun-azimuth 180 --sun-elevation 30 \
  --dni 0 --dhi 100 --sky-model overcast --directions 64 --method horn --window 145,121,1,1
terrain solar irradiation "$dem" energy.tif --radius 20 \
  --latitude 47.21 --longitude 7.539243 --grid-convergence 0.07354 \
  --start 2026-06-21T00:00:00Z --end 2026-06-22T00:00:00Z --step-seconds 300 \
  --dni 800 --dhi 100
```

Java mit `ch.so.agi.terrain.solar.Solar`, dessen geschachtelten Typen,
`java.time.Instant`, `RasterGrid.Window` und geöffnetem `RasterSource dem`.
Die kurze Form bindet Band 0. Wie bei [Visibility](../src/main/java/ch/so/agi/terrain/visibility/Visibility.java)
bleibt die Quelle während des Aufrufs offen und unverändert.

```java
var terrain = Solar.on(dem, 20);
var window = new Window(0, 0, 290, 242);
var mask = terrain.shadowMask(window, 180, 30);
var site = new Site(47.21, 7.539243, 0.07354);
var noon = Solar.position(site, Instant.parse("2026-06-21T12:00:00Z"));
var day = new Interval(Instant.parse("2026-06-21T00:00:00Z"),
                       Instant.parse("2026-06-22T00:00:00Z"), 300);
var hours = terrain.sunshineDuration(window, site, day);
var light = new Radiation(800, 100);
var power = terrain.irradiance(window, 180, 30, light);
var energy = terrain.irradiation(window, site, day, light);
terrain.writeShadowMask(window, noon.gridAzimuthDegrees(), noon.elevationDegrees(), Path.of("noon.tif"));
terrain.writeIrradiation(TerrainOutput.file(Path.of("day.tif")), window, site, day, light);

var second = Solar.on(new ElevationBand(dem, 1), 20);
var sky = new Radiation(0, 100, Relief.SkyModel.OVERCAST, 64, GradientMethod.HORN);
var diffuse = second.irradiance(new Window(145, 121, 1, 1), 180, 30, sky);
```

Bei den vier Rasterverfahren je eine Methode für `RasterSamples` und
`write…` mit `Path` zuletzt bzw. `TerrainOutput` zuerst. Dieselben Argumente
und derselbe Rechenweg. `position` liefert ein `Position`-Record. In der
CLI nur die CSV-Kopfzeile
`trueAzimuthDegrees,gridAzimuthDegrees,elevationDegrees` und eine
Datenzeile auf stdout, Dezimalpunkt, unabhängig von Locale und Zeitzone.
Hinweise und Fehler auf stderr. Positionswinkel nur bei Sonne über
dem Horizont an die Tageslichtverfahren weitergeben. Bei exakt 90°
und undefiniertem Azimut für den richtungsunabhängigen Aufruf 0°
einsetzen und diese Konvention im Beispiel ausweisen.

### 2. Parameter und Grenzen

| Geltung | Java | CLI | Einheit, Wertebereich, Kombination und Vorgabe |
|---|---|---|---|
| Alle Raster | `Solar.on(dem, radiusMetres)` oder `on(ElevationBand, radiusMetres)` | Eingabe, `--band`, `--radius` | Ein Höhenband in m, Index ab 0, Standard 0. Horizontaler Radius in m, endlich > 0, Pflicht. Für Sonne und Himmel gleich. |
| Alle Raster | `Window`, `Path` oder `TerrainOutput` | Ziel, `--window` oder `--bounds` und [Schreiboptionen](output.adoc) | CLI standardmässig ganze Quelle. Fenster in Pixeln, Bounds in Quellkoordinaten. Ausgabe begrenzen, benötigte Umgebung mitlesen. |
| Maske und Leistung | `sunAzimuthDegrees`, `sunElevationDegrees` | `--sun-azimuth`, `--sun-elevation` | Beide Pflicht, endlich. Azimut im Uhrzeigersinn ab Gitternord in [0, 360), Höhe über der Horizontalen in [0, 90], Grad wie bei [Hillshade](relief/hillshade.adoc). |
| Position, Dauer, Energie | `Site(latitudeDegrees, longitudeDegrees[, gridConvergenceDegrees])` | `--latitude`, `--longitude`, `--grid-convergence` | WGS 84 in Grad. Breite nordpositiv (−90, 90), Länge ostpositiv [−180, 180], beide Pflicht. Konvergenz [−180, 180], Standard 0° bei gleichgesetztem Nord. Alle endlich. |
| Position | `Instant time` | `--time` | Pflichtzeitpunkt mit UTC-Bezug. |
| Dauer und Energie | `Interval(Instant start, Instant end, int stepSeconds)` | `--start`, `--end`, `--step-seconds` | Alle Pflicht. Halboffen [Beginn, Ende), Ende nach Beginn. Ganze Sekunden 1 bis 2 147 483 647. Ein Schritt darf länger als das Intervall sein. |
| Leistung und Energie | `Radiation(dni, dhi)` | `--dni`, `--dhi` | Beide Pflicht, endlich ≥ 0 W/m². Direkte Normalstrahlung und diffuse Horizontalstrahlung am freien Standort. Null gezielt zulassen. |
| Leistung und Energie | `Radiation(…, skyModel, directions, method)` | `--sky-model` | `uniform` (Standard) oder `overcast` aus `Relief.SkyModel`. Bestimmt nur die Winkelverteilung der diffusen Strahlung. |
| Leistung und Energie | `directions` | `--directions` | 3 bis 65 535 gleichmässige Himmelsrichtungen ab Gitternord, Standard 32. Nur für den diffusen Anteil. |
| Leistung und Energie | `method` | `--method` | `zevenbergen-thorne` (Standard) oder `horn` wie T1 für die Normale. Höhenmassstab 1. |

- `Site` bezeichnet einen expliziten Referenzort. Die Konvergenz γ ist hier
  der im Uhrzeigersinn positive Winkel von geografisch Nord nach Gitternord.
  `A_grid = wrap360(A_true − γ)`. Bei weggelassener Konvergenz die Annahme
  auf stderr nennen. Keine automatische Transformation, Ortswahl aus dem
  Ausgabefenster oder erneute Drehung eines vorgegebenen Gitterazimuts.
  `crs-java` prüft den Rasterbezug und transformiert keine Koordinaten.
  Bei grossen Gebieten räumliche Änderung von Sonnenstand und Konvergenz
  beurteilen. Einzelne Standorte sind eine lokale Näherung.
- Externe Zeiten sekundengenau als ISO 8601 mit `Z` oder numerischem
  UTC-Offset `±HH:MM`. Strikt einlesen, in `Instant` umrechnen, dann
  vergleichen. Ohne Offset, mit Schaltsekunde, ungültigem Datum oder
  Sekundenbruchteil ablehnen. In Java ebenfalls nur ganzsekündige
  Eingaben. Als geprüften Arbeitsbereich 1900-01-01T00:00:00Z bis
  ausschliesslich 2100-01-01T00:00:00Z vorsehen. Das exklusive Ende
  darf genau auf der oberen Grenze liegen. Kein Zugriff auf die Systemuhr.
- Einzelaufnahmen verwenden explizite Winkel. Zeitreihen verwenden Ort und
  Zeitintervall. Keine konkurrierenden Winkel- und Zeitvorgaben, keine
  `--xy`-Deutung als Länge und Breite. Position hat weder Pfad noch
  Rasteroptionen. Keine Höhenüberhöhung, künstliche Randfortsetzung,
  Augenhöhe, Refraktion oder Gewichtung aus `--compute-shadow`.
  Bei DNI oder DHI 0 die jeweilige Komponente ohne Strahlensuche auf 0
  setzen. Bei DHI 0 sind nur die Standardwerte für Himmelsmodell
  und Richtungszahl zulässig. Normale nur bei einer tatsächlich
  benötigten Leistung bestimmen.
- `RasterCli` und installierte Hilfe bei `ba8ecb9` geprüft. Bestehende
  Optionen unverändert lassen. Neue Namen mit `--` und Bindestrichen.
  Standardwerte einmal in Java definieren. Keine stillen Ersatzwerte,
  Aliasse oder doppelten Schalter.

### 3. Vom Horizont zum Schatten

1. [Elevation.survey](../src/main/java/ch/so/agi/terrain/internal/Elevation.java)
   bindet das nordorientierte projizierte Metergitter wie T4. Einheiten,
   Höhenbezug und Bandrolle prüfen. Maske, NoData und NaN vor Skalierung
   und Offset anwenden. Ein fehlendes Zentrum bleibt in allen Bändern
   NoData, auch bei Nacht. Bei fehlender Einheit oder fehlendem Höhenbezug
   die bisherigen DEM-Hinweise verwenden.
2. [SightLines.horizon](../src/main/java/ch/so/agi/terrain/internal/SightLines.java)
   enthält bereits die Umrechnung von Azimut und Radius in einen
   Strahlendpunkt. Diesen kleinen Teil mit T7 teilen, einschliesslich
   exakter Achsen, Diagonalen, rechteckiger Zellen und Prüfung des
   äussersten Zellzentrums. [SightRay](../src/main/java/ch/so/agi/terrain/internal/SightRay.java)
   bestimmt den grössten Winkel H entlang der bilinearen Fläche bis
   einschliesslich Radius. Auge 0 m, ebene Geometrie, `q = 0`. Auch
   Maximum im Inneren eines Teilstücks und Grenzsteigung am Start prüfen.
   Für T7 genügt der Winkel. Die Distanz bleibt in T4 verfügbar.
3. Eine Sonne mit Höhe h ist sichtbar genau bei `h > max(0, H)`.
   In Grad mit dem Horizontergebnis vergleichen. Kein Epsilon. Bei
   Tangente ist der Mittelpunkt verdeckt wie beim Sonnenanteil von
   [Sky Illumination](relief/sky-illumination.adoc). Die Sichtlinie
   zwischen zwei Punkten in T4 behält ihre eigene Tangentenregel.
   Die Maske ist 0 bei Sicht und 1 bei Verdeckung. Eine Höhe von 0°
   ergibt 1, der Zenit 0, jeweils ohne horizontalen Strahl. Ein
   negativer Geländehorizont verlängert den Tag nicht.
4. Ein benötigter Strahl über den Quellrand oder durch eine Datenlücke
   ist unbekannt, auch bei einem früheren Hindernis. Fehlende Stütze
   ohne Einfluss auf das Ergebnis erfordert keine Suche. Kein Abbruch
   am Ausgabefenster oder an Dateikacheln. `--radius` ist ein bewusstes
   Ende, keine automatische Verkürzung an der Quelle.
5. [Hillshade](relief/hillshade.adoc) misst die lokale Orientierung.
   Die Schattenmaske braucht keine Flächennormale. Bestehende
   Reliefprodukte behalten ihre Abtastung an Zellzentren. T7 verwendet
   den T4-Horizont für direkte und diffuse Strahlen. Sonnenazimute
   immer einzeln berechnen. Keine Rundung auf einen Himmelssektor.

### 4. Sonnenstand und Dauer

Die kompakte Rechnung des US Naval Observatory für
[Sonnenkoordinaten und Zeitgleichung](https://aa.usno.navy.mil/faq/sun_approx)
mit der [Umrechnung in Horizontkoordinaten](https://aa.usno.navy.mil/faq/alt_az)
kombinieren. Sie benötigt nur `java.time` und `Math`. Sonnenmittelpunkt
ohne atmosphärische Refraktion, Scheibenradius, Beobachterhöhe oder
topozentrische Parallaxe. UTC nähert UT1 an. Winkel in den Formeln in
Grad, für trigonometrische Funktionen in Radiant umrechnen.

```text
D = Sekunden seit 2000-01-01T12:00:00Z / 86400
g = 357.529 + 0.98560028 D
q = 280.459 + 0.98564736 D
L = q + 1.915 sin(g) + 0.020 sin(2g)
ε = 23.439 − 0.00000036 D
α = atan2(cos(ε) sin(L), cos(L))
δ = asin(sin(ε) sin(L))
H = wrap360(UTC-Tagessekunden / 240 − 180 + Länge + q − α)
E = −cos(δ) sin(H)
N = cos(φ) sin(δ) − sin(φ) cos(δ) cos(H)
U = sin(φ) sin(δ) + cos(φ) cos(δ) cos(H)
A_true = wrap360(atan2(E, N))
h = atan2(U, hypot(E, N))
```

φ ist die geografische Breite. H bezeichnet hier den Stundenwinkel.
Für Zeiten vor 1970 Tagessekunden mit positivem Modulo berechnen.
Bei senkrechter Richtung ist das Azimut undefiniert, beide Azimute
als NaN ausgeben. Die Zeitintegration braucht dort keine Richtung.
Näherungsfehler nahe dem Zenit als Winkel zwischen Einheitsvektoren
vergleichen. `position` liefert auch negative Höhen.

Den Zeitraum in aufeinanderfolgende Abschnitte mit höchstens
`stepSeconds` teilen. Den letzten Rest mit seiner wirklichen Länge
berücksichtigen. Je Abschnitt genau zur Mitte rechnen, bei ungerader
Länge einschliesslich der halben Sekunde. Keine Rundung auf Minuten,
Interpolation von Endwerten oder Suche nach zusätzlichen Durchgängen.
Für Sonne über 0° und sichtbaren Mittelpunkt die Abschnittssekunden
als `long` addieren. Erst am Ende durch 3600 teilen. Nacht zählt 0.
Ein unbekannter benötigter Tagesstrahl macht die Dauer unbekannt.

Der Mittelpunkt klassifiziert jeweils den ganzen Abschnitt. Ein einzelner
Durchgang kann bis zu einen halben Schritt verschoben erscheinen. Schmale
Lichtfenster können ganz entfallen. Keine pauschale Fehlerschranke für
einen zerklüfteten Horizont. Bei ein und demselben Standort die Schrittweite
halbieren und den Unterschied in Minuten sowie die Laufzeit ausweisen.

### 5. Leistungs- und Energiebilanz

**Modellentscheidung.** Die Nutzer geben für den freien Himmel DNI und
DHI vor. DNI ist Leistung je m² senkrecht zum Sonnenstrahl, DHI je m²
unverschattete Horizontalfläche. Bei `irradiation` gelten beide Werte
während aller Tageslichtabschnitte eines Aufrufs als konstant. Das
ermöglicht einen reproduzierbaren Vergleich der Geländegeometrie. Für
wechselnde Bedingungen getrennte Zeitintervalle mit eigenen Werten rechnen.
Keine erfundenen Vorgaben für Atmosphäre oder Transparenz. Keine
Bodenreflexion, Mehrfachstreuung, Dämmerung oder automatische Umrechnung
von Globalstrahlung. Flächenbezug im Ergebnis ist jeweils ein
Quadratmeter der geneigten Oberfläche.

**Direkt.** Die Normale n wie bei T1 aus dem Gradienten bestimmen.
`Operation.Gradient.central` bzw. `horn` mit den tatsächlichen Schrittweiten
und korrektem Vorzeichen nach Norden verwenden. Mit den Komponenten
p nach Osten und q nach Norden gilt `n = (−p, −q, 1) / hypot(hypot(p, q), 1)`.
`Illumination.Sun.at` und `intensity` liefern Richtung s und positive
Projektion. Für sichtbare Sonne ist `P_direct = DNI × max(0, n · s)`,
sonst 0. Rückseitige Flächen empfangen keine direkte Leistung. Die
Sonnenscheindauer verwendet allein die geometrische Sicht.

**Diffus.** DHI mit der sichtbaren, auf die Fläche projizierten
Himmelshelligkeit gewichten. Wie bei T2.4 gilt für die Himmelshöhe θ
die relative Leuchtdichte `1 + k sin θ`. `uniform` setzt k = 0,
`overcast` setzt k = 2. Der einheitliche Himmel ist der einfachste
Vergleich zur analytischen geneigten Fläche. Die bisherige Vorgabe
`overcast` für `relief sky-illumination` bleibt bestehen.
Aus [Horizon.irradiance](../src/main/java/ch/so/agi/terrain/internal/Horizon.java)
nur das analytische Integral je Richtung mit T7 teilen. Kein zweiter
Integrationskern und keine Übernahme der gemischten Reliefhelligkeit.

```text
A_j = 360° j / directions, j = 0 … directions − 1
b_j = n_east sin A_j + n_north cos A_j
t_j = max(0, Horizont(A_j), atan2(−b_j, n_up))
I_j = Integral von t_j bis π/2 über
      (b_j cos θ + n_up sin θ) × (1 + k sin θ) × cos θ dθ
F = Mittelwert(I_j) / (1/2 + k/3)
P_diffuse = DHI × F
P_total = P_direct + P_diffuse
```

Grenzen und Integral in Radiant. Auf der freien Horizontalfläche ist
F = 1. Den Himmelsfaktor pro Zelle nur einmal für den gesamten
Zeitraum bestimmen. Der direkte Schatten schaltet das diffuse Licht
nicht aus. Komponenten getrennt über `P × Abschnittssekunden / 3600`
in Wh/m² integrieren. Für den direkten Anteil [CompensatedSum](../src/main/java/ch/so/agi/terrain/internal/CompensatedSum.java)
verwenden. Den konstanten diffusen Anteil mit den Tageslichtstunden
multiplizieren. Den Gesamtwert erst aus den beiden fertigen Komponenten
bilden. Überlauf und nicht darstellbare Ergebnisse mit Zellposition melden.

**Ausgabevertrag.** Je drei Float64-Bänder in fester Reihenfolge
`direct_irradiance`, `diffuse_irradiance`, `total_irradiance` bzw.
`direct_irradiation`, `diffuse_irradiation`, `total_irradiation`.
Eindeutig bekannte Nullwerte erhalten. Bei fehlender erforderlicher
Normale oder unbekanntem Strahl die betroffene Komponente und damit
auch die Summe auf NoData setzen. Eine bekannte andere Komponente
bleibt gültig. Für h ≤ 0 auf gültigen Zentren alle Leistungen 0.
Bei reinem Nachtintervall liefern Dauer und Energie gültige Nullen,
auch ohne Nachbarhöhen. Bei bekanntem Schatten ist der direkte Beitrag auch ohne Normale
null. Bei bekannter Rückseite ist er auch ohne Horizont null.
Eine fehlende Normale beeinflusst weder Schattenmaske noch Dauer. Keine Skalierung, Farbgebung oder Rundung
in den Rechenmethoden.

### 6. Einbau und Aufwand

- `solar/Solar.java` als kleiner Einstieg. Bindung an Band und Radius
  wie bei T4, Sonnenrechnung unabhängig davon. [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  um Gruppe, Einzelhilfe, zulässige Optionen und Aufruf ergänzen.
  Beim Positionsbericht `rasterInputs = 0`, `report = true` und damit
  `firstOption = 2`. In `execute` Rasteroptionen wie `--window`,
  `--bounds` und `--band` ausschliessen und vor jedem Dateizugriff
  verzweigen. Die vier anderen Befehle haben eine Quelle und ein Ziel.
  Zeitfehler als verständliche Argumentfehler behandeln. Gemeinsame
  Schreib-, Hilfs- und Fehlerpfade behalten.
- Im Paket `internal` einen Fensterkern über
  [Calculation](../src/main/java/ch/so/agi/terrain/internal/Calculation.java),
  [Surface](../src/main/java/ch/so/agi/terrain/internal/Surface.java)
  und [TerrainWriter](../src/main/java/ch/so/agi/terrain/internal/TerrainWriter.java)
  verwenden. Je Ausgabefenster den Kern mit Puffer
  `ceil(radius / dx)` und `ceil(radius / dy)` pro Seite einlesen.
  Für Gradienten mindestens eine Zelle je Seite. Vor Indexarithmetik
  an der Quelldimension begrenzen. Unvollständige Richtungen weiterhin
  am echten Quellrand erkennen. Kein Zugriff auf die nächste Kachel als
  Ersatz für eine fehlende Stütze. Lesefehler weitergeben.
- Je Ort und Zeitabschnitt die Sonnenrichtung einmal vor dem Rasterlauf
  bestimmen. Gemeinsam genutzte, unveränderliche Folge mit Winkel und
  Abschnittslänge, nur Tageslicht auswerten. Keine Zeitfolge pro Zelle
  und kein Rasterstapel für einzelne Zeitpunkte. Schleifen in fester
  Reihenfolge. Keine CSV- oder Objektlisten pro Zellstrahl. Einen
  `SightRay` pro benötigtem Zentrum verwenden. Keine Richtungsinterpolation,
  globale Horizontdatenbank oder zusätzlichen Gradle-Aufgaben.
- Vor Reservierung die Abschnittszahl `1 + (Sekunden − 1) / Schritt`
  in `long` ermitteln. Arraygrenze, Produkt aus Zellen und Bandzahl
  und Speicher gemeinsam prüfen. Bei drei primitiven Feldern
  (Azimut, Höhe, Länge) mit zwei `double` und einem `int` mindestens
  20 Byte je Abschnitt plus Arrayköpfe veranschlagen. Bei anderer
  Speicherung die tatsächlichen Felder berücksichtigen. Zu grosse
  Anfragen vor DEM-Lesen mit benötigter Grösse, Budget und Abhilfe
  ablehnen. Keine implizite Vergrösserung des Zeitschritts.
- Pro Rechenfenster Ausgabepuffer `8 × Bänder × Breite × Höhe`,
  Zeitfolge, eventuelle Richtungsfelder und gepufferten Eingang mit
  `Elevation.bytesPerCell()` gegen das Heapbudget prüfen. Passt der
  gemeinsame Leseblock nicht, wie T4 je Worker eine bewegliche
  `Surface` mit `Elevation.BLOCK_BUDGET` einplanen. Nur bei passendem
  Budget starten. `Calculation.rows` für unabhängige Zeilen verwenden.
  Keine verschachtelten Pools. Abbruch bei Vorbereitung, je Zeile,
  in langen Zeit- und Richtungsschleifen sowie im Strahl prüfen.
- Aufwand je gültiger Zelle bis zu `O((S + A) × (1 + r/dx + r/dy))`
  für S Tageslichtabschnitte und A diffuse Richtungen. Für die Maske
  höchstens ein Strahl. Für die Dauer entfällt A. Keine diffuse
  Integration je Zeitpunkt. Laufzeit und Kachelüberlappung bei
  grossen Radien im Handbuch erklären.
- Ohne Höhenbezug ausgeben, horizontales CRS und Pixelkonvention
  erhalten. NaN als Standardmarker. Für die Maske 0 und 1 als Marker
  sperren, nur nächste Nachbarn für Übersichten. Für Stunden, Leistung
  und Energie auch Mittelwerte erlauben. Gültige Null und echte
  Kollisionen einschliesslich Übersichtsmittel prüfen. Bei Mittelwerten
  über verschiedene gültige Teilmengen gilt die Komponentenbilanz auf
  Basisauflösung. `--cog-temp` bei teuren Zeitreihen dokumentieren,
  da direkte COGs die Basis für Übersichten erneut anfordern können.

### T7-Prüfwerte

**Vorversuch vom 21. Dezember 2026.** Temporäre Python-Rechnung mit
pvlib 0.16.2, pyproj 3.8.0 und SciPy 1.18.1. Die Referenzwerkzeuge
bleiben ausserhalb von Bibliothek, Standardtests und Bildgenerator.
Die folgenden Werte beziehen sich auf den festen Beispielort
47,21° N, 7,539243° E, γ = +0,07354°. Er ist aus der Mitte des
Ausschnitts (2 607 622,5 / 1 228 789,5 m, EPSG 2056) abgeleitet.
`Transformer.from_crs(2056, 4326, always_xy=True)` für den WGS-84-Ort,
`Proj(2056).get_factors` mit den invers projizierten geografischen
Koordinaten im **Quelldatum** für die Konvergenz.

**Sonnenstand.** Geometrische Höhe `elevation` und `azimuth` aus
[pvlib SPA](https://pvlib-python.readthedocs.io/en/stable/reference/generated/pvlib.solarposition.spa_python.html)
mit `altitude=0`, `pressure=0` und festem `delta_t=69` in Sekunden.
Eingaben sind UTC-Zeitpunkte, Azimute hier ab geografisch Nord.

| Zeitpunkt UTC | Näherung Azimut / Höhe (°) | SPA Azimut / Höhe (°) |
|---|---|---|
| 20.03.2026 06:00 | 94,252924 / 3,732948 | 94,259068 / 3,734152 |
| 21.06.2026 00:00 | 6,900821 / −19,064126 | 6,902940 / −19,063745 |
| 21.06.2026 04:00 | 57,804064 / 2,828002 | 57,804234 / 2,828892 |
| 21.06.2026 12:00 | 195,867343 / 65,558316 | 195,873598 / 65,559283 |
| 21.06.2026 18:00 | 291,192060 / 12,424577 | 291,195336 / 12,422540 |
| 21.12.2026 12:00 | 187,783718 / 18,984979 | 187,783047 / 18,980676 |

Zusätzlich jede volle Stunde am 15. jedes Monats 1900, 1950, 2000,
2026, 2050 und 2099. Neben Solothurn die Paare (Breite, Länge)
`(0, 0)`, `(69.65, 18.96)`, `(-33.86, 151.21)` und `(21.31, -157.86)`.
Grösster Winkel zwischen den Richtungsvektoren unter 8640 Paaren
0,011724° am letzten Ort am 15.04.2050 um 05:00 UTC. Für diese
Prüfmenge 0,02° zulassen, passend zur einfachen Ephemeride und den
abweichenden Beobachtermodellen. Keine globale Genauigkeitsgarantie.
Gegen die sechs gerundeten Näherungswerte höchstens 0,000001°.
Am 21.06. um 12:00 UTC muss der Gitterazimut 195,793803° betragen.

**Dauer und Energie.** Zwei [lokale Raster](../examples/fixtures/README.md)
von ©swisstopo, DTM 2025 und DOM 2023. Beide 290 × 242, 0,5 m.
Prüfzelle 145/121 ab 0, Zentrum 2 607 622,75 / 1 228 789,25 m.
Radius 20 m. Für jeden Tageslichtmittelpunkt der obigen Näherung den
Gitterazimut an die vorhandene T4-CLI übergeben. Damit wird die
Verknüpfung mit T4 geprüft. Der unabhängige Test der Strahlgeometrie
folgt separat. Jeweils 00:00 bis 00:00 UTC am Folgetag.

```sh
terrain visibility horizon examples/fixtures/solothurn-dsm.tif \
  --xy 2607622.75,1228789.25 --observer-height 0 --radius 20 --azimuths 90,180
```

| Tag 2026 | Schritt (s) | Freie Ebene (min) | DTM (min) | DOM (min) | DOM gesamt (Wh/m²) |
|---|---:|---:|---:|---:|---:|
| 21. Juni | 600 | 940 | 620 | 600 | 6483,555889 |
| 21. Juni | 300 | 945 | 620 | 605 | 6533,243955 |
| 21. Juni | 150 | 942,5 | 622,5 | 605 | 6515,819376 |
| 21. Juni | 60 | 943 | 622 | 606 | 6528,154423 |
| 21. Dezember | 600 | 500 | 220 | 0 | – |
| 21. Dezember | 300 | 495 | 225 | 0 | – |
| 21. Dezember | 150 | 497,5 | 225 | 0 | – |
| 21. Dezember | 60 | 497 | 226 | 0 | – |

Mit 300 s im Juni am DOM direkt 5489,660015 und diffus 1043,583940 Wh/m².
Die konstante diffuse Eingabe gilt auch während der geometrischen
Verschattung. Bei 150 s nähert sich die Sonne an dieser Zelle dem
Geländehorizont bis auf rund 0,00694°. Kleine Änderungen am Sonnenmodell
können dort einen ganzen Abschnitt umklassieren. Dauer daher zunächst
mit identischen Sonnenrichtungen vergleichen. Unterschiede zu SPA in
einem zweiten Lauf mit betroffenen Zeiten und Horizontabständen ausweisen.

**Unabhängige Strahlprüfung.** Für die 300-s-Läufe je Oberfläche,
Datum und Sonnenmodell die Schnittparameter mit allen Spalten- und
Zeilenlinien der Zellzentren vorab sortiert. Mit
`scipy.interpolate.RegularGridInterpolator` die Höhe an beiden Enden
und in der Mitte jedes Abschnitts bestimmt. Aus den drei Werten das
quadratische Höhenprofil rekonstruiert und das Maximum von
Höhendifferenz durch Distanz an Grenzen und inneren Extremstellen
einschliesslich Startgrenzwert berechnet. Für beide Sonnenmodelle
je 189 Tageslichtstrahlen im Juni und 99 im Dezember je Oberfläche.
Über die 1152 Strahlen weichen die Winkel von T4 um höchstens
3,35 × 10⁻¹¹° ab (DTM, Dezember, Näherung bei 151,583748° ab
Gitternord). Keine abweichende Schattenklasse. Auch der Wechsel
zwischen SPA und Näherung änderte in diesen vier 300-s-Tagesläufen
keine Klassifikation.

**Strahlung.** In den Tabellen DNI 800 und DHI 100 W/m², `uniform`,
32 Richtungen, zentrale Differenzen. Sonnenazimut 180° ab Gitternord.
Für die direkte Komponente [pvlib beam_component](https://pvlib-python.readthedocs.io/en/stable/reference/generated/pvlib.irradiance.beam_component.html)
mit Neigung und Fallrichtung sowie der Sicht aus T4 verwenden.
Für die diffuse Komponente mit `scipy.integrate.quad` unabhängig über
die positive Projektion jeder Richtung integrieren.

| Quelle | Horizont Süd (°) | Sonnenhöhe (°) | Direkt | Diffus | Gesamt (W/m²) |
|---|---:|---:|---:|---:|---:|
| DTM | 25,175014 | 30 | 38,047560 | 80,950475 | 118,998034 |
| DOM | 41,347935 | 30 | 0 | 66,259298 | 66,259298 |
| DTM | 25,175014 | 60 | 308,118986 | 80,950475 | 389,069461 |
| DOM | 41,347935 | 60 | 579,690955 | 66,259298 | 645,950253 |

Am DOM ergibt die numerische Integration für 8, 16, 32, 64 und
1440 Richtungen bei gleichmässigem Himmel die Faktoren 0,688920,
0,661314, 0,662593, 0,662144 und 0,661745. Bei `overcast` ergeben
32 und 1440 Richtungen 0,727980 und 0,727155. Den Einfluss der
Richtungszahl getrennt vom Fehler der Höhenintegration bei festem
Azimut messen. Die 32 Richtungen sind ein Ausgangswert wie bei T2.4.

### 7. Implementierungsfolge und Abnahme

Die folgenden Schritte dokumentieren den Prüfplan. Messwerte, Laufzeiten
und Grenzen stehen im [Etappenprotokoll](implementation-log.md#t7--schatten-und-solarenergie).

1. **Maske.** Zuerst [Lookout.ridge](../examples/visibility/Lookout.java)
   und [VisibilityTest](../src/test/java/ch/so/agi/terrain/visibility/VisibilityTest.java)
   als Sollfälle übernehmen. Auf 21 × 1 Zentren im Abstand 1 m liegt
   der Grat bei x = 10 auf 110 m, sonst 100 m. Bei x = 0, Radius
   20 m und Azimut 90° sind die Klassen für 44°, 45° und 46° genau
   1, 1 und 0. Bei Radius 9 m ist die Sonne bei 44° sichtbar, bei
   10 m verdeckt. Die lokale Schummerung einer ebenen Zelle bleibt
   unabhängig vom entfernten Grat. Erst dann die Endpunktrechnung
   mit T4 teilen und Maske, Schreibpfad und CLI ergänzen. Den
   [T4-Vergleich](../src/test/reference/verify.py) um die unabhängige
   Strahlprüfung aus den Vorversuchen erweitern. Zwischenhöhe, Achsen,
   Ecken und rechteckige Pixel prüfen. T4 und T2.4 unverändert gegen ihre Referenzen prüfen.
2. **Position.** Kleine JUnit-Sollfälle gemäss Tabelle. Offsetgleichheit
   `12:00:00Z` und `14:00:00+02:00` desselben Tages, Jahreswechsel, Schaltjahr,
   negative Längen, Konvergenz beider Vorzeichen und Umlauf bei 0°.
   Zenit, Horizont, Polartag und Polarnacht prüfen. Bei den Polen ist
   die Nordrichtung nicht eindeutig, deshalb die Pole selbst ablehnen.
   Extern die 8640 Sonnenstände in einem JVM-Lauf über die API mit SPA
   vergleichen. pvlib nur im expliziten Referenzlauf importieren.
3. **Dauer.** Auf freier Ebene im Juni von 12:00:00 bis 12:10:01 UTC
   mit 300 s genau `601 / 3600` Stunden, bei einem 900-s-Schritt
   derselbe Wert. In einem reinen Nachtintervall 0. Sekunden auch über
   einen Offsetwechsel korrekt zählen. Für einen einzelnen Abschnitt
   muss die Klasse der Mittelpunktsmaske die gesamte Dauer erklären.
   Eine fehlende nötige Stütze in nur einem Tageslichtschritt muss
   NoData ergeben. Den Verlauf über DTM und DOM mit halbierten
   Schritten gemäss Tabelle prüfen. Kein Monotoniekriterium.
4. **Leistung vor Energie.** Auf freier horizontaler Fläche bei 30°
   und 800/100 W/m² genau 400 direkt, 100 diffus und 500 gesamt
   innerhalb Gleitkommatoleranz. Beide Himmelsmodelle prüfen.
   Bei 45° Neigung nach Westen, Sonne aus Westen auf 45° und
   gleichmässigem Himmel 800 direkt und `100 × (1 + cos 45°) / 2`
   ≈ 85,355339 diffus gemäss [isotroper Vergleichsfläche](https://pvlib-python.readthedocs.io/en/stable/reference/generated/pvlib.irradiance.isotropic.html).
   Eine verschattete Zelle behält ihren diffusen Anteil. Bei offenem
   Himmel und DNI 0 ergeben zwei Tageslichtstunden auf der Ebene
   0 + 200 = 200 Wh/m². Bei nur einem Schritt stimmt jede Energie mit
   der Mittelpunktsleistung mal der tatsächlichen Dauer in Stunden
   überein. Dazu Restschritt, Teilintervalle mit gleichen Stützzeiten,
   beide Komponenten 0, getrennte Gültigkeit und Überlauf prüfen.
5. **Numerik und Dateiausgabe.** Klassen, Masken und auf ganze Sekunden
   zurückgerechnete Dauer exakt vergleichen. Gegen ungerundete Referenzen
   mit identischen Sonnenwinkeln und Azimuten `1e-10 × max(1, |Soll|)`
   für Leistung und Energie wegen Trigonometrie und Summation, für
   obige gerundete Tabellen 0,000001 in der jeweiligen Einheit.
   Abweichungszahl, Maximum, Position und Ursache angeben. Standard
   gegen explizite Werte, Änderung und Fehler je Parameter. Insbesondere
   falsche Zeitbasis, Schritt 0, verbotene Kombinationen und Fremdoptionen.
   Zwei unterschiedlich skalierte Bänder, Rohmarker, interne Maske,
   PixelIsPoint, Rand, Lücke hinter einem Hindernis, Ausschnitt und
   äquivalente Bounds. Einzelzelle gegen Gesamtlauf, Rasterblöcke
   16/64/256, 1/4 Worker, HTTP mit ETag-Wechsel, COG direkt und temporär,
   Fortsetzung von Dateikacheln, Abbruch und vorhandenes Ziel. Nach
   erneutem Öffnen alle Bänder, Einheiten, Lage, Übersichten und Marker
   prüfen. Berichtsbefehle aus T3, T4 und Mehrfacheingaben aus T6.2
   gegen Fehler bei der neuen Anzahl von Pflichtpfaden absichern.
6. **Last.** Auf beiden Solothurner Quellen 20 m Radius. Maske auf dem
   ganzen Raster, Tageslauf zuerst im Innenfenster `113,89,65,65`,
   dann ganzer Ausschnitt. 600, 300 und 150 s sowie für den Himmel
   16, 32 und 64 Richtungen jeweils getrennt variieren. Vor einer
   Optimierung Abweichungen gegen 60 s bzw. dichtere Himmelsabtastung
   und Rechenaufwand vergleichen. Identische Schreiboptionen, ein
   Warmlauf und drei Messungen mit Median und Spannweite. Lesen,
   Rechnen, Schreiben, Strahlenzahl, gelesene und ausgegebene Zellen,
   Durchsatz, Heap, Spitzen-RSS und Cachezustand nennen. Unter
   `-Xmx128m` extrem feine Zeitfolge über den gesamten Datumsbereich
   ohne grosse Allokation ablehnen. Beweglichen Leseblock und
   Unterbrechung eines langen Laufs gesondert prüfen.
7. **Dokumentation und Distribution.** README, Javadoc, CLI-Hilfe,
   Einstieg, Ausgabe und [Handbuch](master.adoc) nachführen.
   `docs/solar/` für die fünf Referenzeinträge, `docs/recipes/solar/`
   und [Rezeptindex](recipes/index.adoc) mit gegenseitigen Links.
   `examples/solar/` enthält ausführbare Java-Beispiele und die
   Bilderzeugung über [DocImages](../examples/DocImages.java).
   Standardfall zuerst, pro Rezept gleiche Eingabe und Zahlen für Java
   und CLI. Abbildungen aus den tatsächlichen Läufen erzeugen.

| Verfahren | Bebilderte Rezepte und überprüfbares Ergebnis |
|---|---|
| Schattenmaske | Grat mit 44°, 45° und 46° im Profil. Zusätzlich Schatten bei 30° aus Süden auf DTM und DOM, gleiche Klassenfarben und eigene Farbe für NoData. |
| Sonnenstand | Sonnenbahn am 21. Juni und 21. Dezember in Solothurn. UTC, geografisch Nord, Gitterkorrektur und Mittagswerte ausweisen. |
| Sonnenscheindauer | Juni auf DTM und DOM, gleiche Stundenskala. Zweites Beispiel mit 600, 300 und 150 s für die markierte Zelle und den zugehörigen Horizont. |
| Leistung | Freie Ebene mit 400 + 100 W/m². Zweites Beispiel mit direktem, diffusem und gesamtem Anteil am DOM, 30° und 60° bei derselben Skala. |
| Energie | Tagesbilanz am DOM mit 300 s, Komponenten in Wh/m² und markierter Kontrollzelle. Die Annahme konstanter DNI und DHI im Bildtext nennen. |

Alle Abbildungen mit Quelle, Alt-Text, Legende und Einheiten lokal
ablegen. Zwei Läufe von `./gradlew docImages` per SHA-256 vergleichen.
Thoth Biblios aus dem Arbeitsbaum mit Navigation, Werten und Bildern
prüfen. [Gemeinsame Abnahme](#gemeinsame-abnahme) mit Gradle, Javadoc,
installierter CLI und entpackter ZIP unter Java 21. Ergebnisse,
Messungen und offene Grenzen im [Etappenprotokoll](implementation-log.md)
festhalten. Erst danach den Umsetzungsstand oben aktualisieren.

## T8.0 – Konsolidierung

**Abgenommen am 21. Dezember 2026.** Die vier Befunde am Ausgangsstand
sind behoben. [Ergebnisse und Grenzen](implementation-log.md#t80--konsolidierung).

**Ziel.** Die 49 Verfahren sollen sich in Java und über die CLI einfacher
aufrufen, prüfen und erklären lassen. Gültige Aufrufe, Rechenergebnisse,
Dateiformate und Standardwerte bleiben erhalten. Bei fehlerhaften Eingaben
soll klar sein, welches Argument zu ändern ist. Kein neues Geländeverfahren.

### 1. Ausgangslage und Prüfumfang

Ausgangsstand `e8c9f7e`. Vor dem ersten Umbau die vorhandenen Tests und
Beispiele als Vergleich laufen lassen. Die folgenden Fälle gezielt ergänzen.

| Beobachtung am Ausgangsstand | Erwartetes Ergebnis |
|---|---|
| `morphometry aspect --help` zeigt auch `--unit` und `--z-factor`. `relief svf --help` nennt unter anderem `--weights`, `--rays` und mehrere Bedeutungen von `--radius`. | Die Einzelhilfe nennt genau die zulässigen Optionen und ihre Bedeutung für diesen Aufruf. |
| `morphometry tpi` mit `--radius nonsense` meldet nur `For input string: "nonsense"`. | Die Meldung enthält den Optionsnamen, den Wert und die erwartete Eingabe. |
| `--cog-temp` mit fehlendem Verzeichnis gelingt bei einem kleinen Fenster. Bei Übersichten nennt der Fehler einen zufällig erzeugten Unterpfad. | Derselbe Pfad führt in beiden Fällen zu einem Fehler mit `--cog-temp` und dem angegebenen Verzeichnis. |
| Die gemeinsame Hilfe zu `--overview` lässt Schattenmasken in der Liste der Einschränkungen aus. | Bei `solar shadow-mask` ist nur `nearest` zulässig und dokumentiert. |

Alle sieben Fachgebiete durchgehen. Je Verfahren den kurzen Java-Aufruf,
die Variante mit eigenen Parametern, Ausgabe, CLI, Tests und Rezept
nebeneinander prüfen. Abweichungen mit einem konkreten Aufruf belegen.

| Fachgebiet | Anzahl | Besonderer Prüfpunkt |
|---|---:|---|
| Morphometrie | 9 | Überladungen für Quelle und Band, Gradient, Ränder, TPI mit einem oder mehreren Radien |
| Relief | 15 | Bedeutungen von Radius und Richtungen, Verfahrenswahl, Presets, numerische und farbige Ergebnisse |
| Veränderung | 2 | Alte und neue Quelle, Höhenbezug, Raster gegenüber Bilanz |
| Vermessung | 4 | Koordinaten, Einheiten, CSV-Spalten, Gültigkeit an Lücken |
| Sichtbarkeit | 4 | Einzelabfrage und Raster, Zielhöhe, Reichweite, Erdkrümmung |
| Hydrologie | 10 | Globale Quelle und Ausgabefenster, Einheiten, Bandwahl für TWI und HAND |
| Solarenergie | 5 | Sonnenstand ohne Raster, Zeitpunkt und Intervall, Strahlungsanteile und Masken |

### 2. Java-API und interne Vereinfachung

1. Öffentliche Typen, Methoden, Options-Records und Vorgaben pro Fachgebiet
   erfassen. Als ersten Fall die 13 Methoden `slope` und `writeSlope` in
   [Morphometry](../src/main/java/ch/so/agi/terrain/morphometry/Morphometry.java)
   verfolgen. Welchen Aufruf braucht man für Band 0, für ein anderes Band,
   für eine Methodenwahl und für die Dateiausgabe? Je Fall den kürzesten
   eindeutigen Aufruf zeigen und mit der vollständigen Variante vergleichen.
2. Überladungen mit derselben Bedeutung an eine Implementierung delegieren.
   Fachliche Vorgaben und gültige Kombinationen gehören in die Java-API.
   Etwa `SlopeOptions.DEFAULT` und `VatPreset.COMBINED` bis zu den
   CLI-Aufrufen verfolgen. Bei jedem Record prüfen, welche zusammengehörigen
   Werte und Regeln er tatsächlich kapselt. Getrennte Optionen für fachlich
   unterschiedliche Verfahren beibehalten.
3. Für jeden einstellbaren Wert prüfen, ob er Aussage, Reproduzierbarkeit
   oder Aufwand beeinflusst. Fehlende Wahlmöglichkeiten mit Anwendungsfall,
   Einheit und Testfall im Etappenprotokoll benennen. Implementierungsdetails
   intern lassen. Keine neuen Schalter allein für eine symmetrische API.
4. Interne Aufrufwege an Neigung, VAT und D8-Akkumulation vergleichen.
   Doppelte Prüfungen und reine Weiterleitungen ohne Aufgabe entfernen.
   Fensterpuffer, globale Abhängigkeiten, Abbruch und Bereinigung beim
   Schreiben jeweils beim zuständigen Code belassen. Keine gemeinsame
   Basisklasse für alle Verfahren und keine neue Abhängigkeit einführen.
5. Öffentliche Signaturen einschliesslich verschachtelter Typen vor und
   nach dem Umbau mit `javap -public -s` vergleichen. Bestehende Java-21-
   Beispiele gegen das alte JAR übersetzen und mit dem neuen ausführen,
   dann neu übersetzen. Fehlende Aufrufer im Repository belegen keine
   externe Nichtnutzung. Vorschläge für inkompatible Streichungen mit
   Ersatzaufruf separat festhalten.

### 3. Parameter und CLI

Die Parametertabellen von T0 bis T7 gelten weiter. T8.0 führt keine neuen
Optionen ein. Für die gemeinsamen Fälle gelten folgende Prüfvorgaben.
Schreibweise und Argumentfolge mit `RasterCli` und `raster --help`
abgleichen (Vergleichsstand `ba8ecb9`). Abweichungen im Funktionsumfang,
etwa ausschliesslich verlustfreie Ausgabe, ausdrücklich erklären.

| Java | CLI | Bedeutung, Werte und Kombinationen | Vorgabe |
|---|---|---|---|
| `ElevationBand` bzw. Bandindex | `--band` | Eine Rasterquelle, ganzzahlig von 0 bis Bandzahl minus 1 | 0 |
| Bandindex je Quelle | `--old-band`, `--new-band` / `--sca-band`, `--slope-band` / `--dem-band`, `--direction-band`, `--stream-band` | Änderung / TWI / HAND. Jede Quelle unabhängig wie oben, kein gemeinsames `--band` | je 0 |
| `RasterGrid.Window` | `--window` | Spalte, Zeile ab 0 und positive Breite, Höhe in Pixeln innerhalb der Quelle | ganze Quelle |
| `RasterGrid.Bounds` zur Fensterwahl | `--bounds` | West, Süd, Ost, Nord in Quellkoordinaten, positive Überdeckung. Schliesst `--window` aus | ganze Quelle |
| `Edges.EXTRAPOLATE` | `--compute-edges` | Schalter bei unterstützten Gradienten. Nur am Quellrand linear fortsetzen. Lücken bleiben ungültig | aus |
| `RasterWriter.Options` | `--tile`, `--cog` | Breite,Höhe in Pixeln, positive Vielfache von 16. COG quadratisch bis 1024 | `256,256`, COG aus |
| `RasterWriter.Overview` | `--overview` | Nur mit `--cog`. `nearest`, bei geeigneten numerischen Bändern auch `average` gemäss [Ausgabetabelle](output.adoc) | `nearest` |
| `TerrainOutput.withCogTemp` | `--cog-temp` | Bestehendes beschreibbares Verzeichnis, nur für eine einzelne COG-Datei, schliesst `--tile-files` aus | aus |

**Umsetzung in [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java).**

1. In `TerrainCliTest` und den Tests je Fachgebiet zuerst die gültigen
   Aufrufe festhalten. Die Fälle ohne Raster (`position`), mit einer,
   zwei und drei Quellen sowie Berichte ohne Ausgabepfad abdecken.
   `rasterInputs`, `report` und `firstOption` für die Positionsargumente nutzen.
2. Die heute auf `OPTIONS` und den zweiten `switch` in `execute` verteilte
   Zulassung der Optionen pro Befehl zusammenführen. Eingabe, Ausschnitt
   und Schreiboptionen nur dort ergänzen, wo sie gelten. Argumente einmal
   lesen, doppelte, unbekannte und unvollständige Angaben vor dem Öffnen
   der Quellen ablehnen. `--cog`, `--color`, `--compute-shadow` und
   `--compute-edges` verbrauchen keinen Folgewert.
3. Zahlen über die vorhandenen Helfer `integer` und `decimal` einlesen,
   wo ganze bzw. endliche Zahlen verlangt sind. Bei Listen auch das
   fehlerhafte Element nennen. Negative Koordinaten, Exponentialschreibweise
   und `--nodata NaN` erhalten. Fachliche Grenzen und Kombinationen über
   die jeweiligen Java-Methoden und Records prüfen.
4. Die Einzelhilfe aus kurzen gemeinsamen und verfahrensspezifischen
   Texten zusammensetzen. Gruppenhilfe und Gesamthilfe verwenden dieselben
   Texte. Gleiche Namen wie `--method` oder `--radius` im jeweiligen
   Kontext erklären. Keine zweite Optionsbeschreibung in einer externen
   Datei pflegen. Hilfe funktioniert ohne Eingaben und ohne Datei-I/O.
5. Je Befehl die angebotenen Optionen mit den zulässigen vergleichen.
   Dazu Positiv- und Negativfälle unabhängig vom Parser formulieren.
   Etwa `--weights` bei `mean-hillshade`, Ablehnung bei `svf`.
   `--method horn` bei `slope`, Ablehnung bei `tri`. Ein Bericht darf
   keine Schreiboptionen anbieten. Gültige Hilfe liefert 0 und stdout,
   Bedienfehler liefern 1 und eine verständliche Meldung auf stderr.

### 4. Verzeichnis für die COG-Ausgabe

Den Fehler aus T2.5 unabhängig vom CLI-Umbau beheben. Reproduktion mit
[Solothurn](../examples/fixtures/solothurn.tif) (290 × 242 Zellen) aus
dem Projektverzeichnis mit einem neuen, leeren Arbeitsverzeichnis.

```bash
work=$(mktemp -d)
terrain=build/install/terrain/bin/terrain
dem=examples/fixtures/solothurn.tif
"$terrain" morphometry slope "$dem" "$work/small.tif" --window 5,5,5,5 \
  --format bigtiff --cog --predictor 3 --cog-temp "$work/missing"
"$terrain" morphometry slope "$dem" "$work/full.tif" \
  --format bigtiff --cog --predictor 3 --cog-temp "$work/missing"
```

Bisher liefert der erste Aufruf 0 und schreibt `small.tif`, der zweite
liefert 1. Nach der Korrektur müssen beide mit 1 enden. Das Verzeichnis
bleibt leer. Den gleichen Fall in Java mit geöffneter Quelle `dem`,
dem jeweiligen `window` und einem neuen Ziel `path` prüfen.

```java
var options = new RasterWriter.Options(RasterWriter.Container.BIGTIFF, true,
        TiffCompression.DEFLATE, 3, 256, 256, RasterWriter.Overview.NEAREST, false);
var target = TerrainOutput.file(path).withWriter(options).withCogTemp(work.resolve("missing"));
Morphometry.writeSlope(target, new ElevationBand(dem, 0), window, SlopeOptions.DEFAULT);
```

- [TerrainOutput](../src/main/java/ch/so/agi/terrain/TerrainOutput.java)
  prüft weiterhin Kombinationen ohne Dateizugriff. In
  [TerrainWriter.write](../src/main/java/ch/so/agi/terrain/internal/TerrainWriter.java)
  ein explizites Verzeichnis vor dem ersten Block und vor der Wahl des
  Schreibwegs mit `Files.isDirectory` und `Files.isWritable` prüfen.
  Bei Fehler `IOException` mit Option und Pfad auslösen.
- Bei gültigem Pfad und höchstens einem Block direkt schreiben. Keine
  Probe- oder Zwischendatei anlegen. Erst für Übersichten die Basis
  wie bisher einmal schreiben. Ein späterer I/O-Fehler, etwa durch
  Rechteentzug oder Platzmangel, muss weiterhin zum Abbruch führen.
  Vorhandene Ziele schützen und die eigene Zwischenablage entfernen.
- [TerrainOutputTest](../src/test/java/ch/so/agi/terrain/cli/TerrainOutputTest.java)
  um synthetische Raster ergänzen. Bei `--tile 256,256` die Grössen
  5 × 5, 256 × 256, 257 × 256 und 256 × 257 prüfen. Jeweils fehlendes
  Verzeichnis, reguläre Datei und gültiges Verzeichnis durchspielen.
  Fehlende Schreibrechte nur dort testen, wo der Prozess sie tatsächlich
  entzogen bekommt. Übersprungene Fälle ausweisen.
- Mit und ohne Zwischenablage Basis, Übersichten, Metadaten und Masken
  vergleichen. Abbruch, bestehendes Ziel, `--tile-files` und fehlendes
  `--cog` als Gegenproben behalten. Die Verzeichnisregel in Javadoc,
  CLI-Hilfe und [Handbuch](output.adoc) gleich beschreiben.

### 5. Umsetzung und Abnahme

1. **Vergleichsstand sichern.** Die 49 Befehle aus Abschnitt 1 mit
   öffentlichen Aufrufen und Rezepten abgleichen. Pro Parameter vorhandene
   Tests für Vorgabe, Wirkung und Fehler prüfen. Eine Textfundstelle
   allein belegt keine Wirkung. Fehlende Fälle in die vorhandenen
   JUnit-Klassen aufnehmen, etwa die Bandwahl pro Quelle mit verschiedenen
   Zellwerten oder 45° gegenüber 100 % bei gleicher Neigung.
2. **COG-Korrektur isolieren.** Abschnitt 4 mit Java und CLI absichern.
   Anschliessend die CLI schrittweise je Fachgebiet vereinfachen. Zuerst
   Morphometrie und Relief, danach die fünf übrigen Gruppen. Gruppen-
   und Einzelhilfe sowie fehlerhafte Eingaben nach jedem Schritt prüfen.
3. **Java vereinfachen.** Die in Abschnitt 2 belegten Doppelungen einzeln
   entfernen. Nach jedem Eingriff die betroffenen Verfahren gegen den
   Ausgangsstand vergleichen. Zahlen, Masken, Einheiten, Bandreihenfolge,
   CSV und Kachelgrenzen müssen gleich bleiben. Bei verändertem Zugriff
   auf Raster die betroffene Messung aus T2.5 bzw. der Fachetappe unter
   gleichen Bedingungen wiederholen und Laufzeit, Heap und RSS festhalten.
4. **Dokumentation synchronisieren.** README, Javadoc, CLI-Hilfe,
   [Einstieg](getting-started.adoc), Referenz und [Rezepte](recipes/index.adoc)
   nachführen. Je Verfahren ein bis drei bebilderte Beispiele. Alle Java-
   Beispiele und CLI-Rezepte mit frischen Ausgabepfaden ausführen und
   entsprechende Resultate vergleichen. Am Ausgangsstand sind es 63 PNGs.
   Sämtliche Bilder zweimal mit `./gradlew docImages` erzeugen, Dateiliste
   und SHA-256 vergleichen. [Biblios lokal bauen](../README.md#handbuch)
   und Anker, gegenseitige Links, Abbildungen, Einheiten und Werte prüfen.
5. **Gesamtabnahme.** Mit JDK 25 `./gradlew clean check installDist javadoc distZip`
   ausführen. Installierte CLI und entpackte ZIP unter Java 21 prüfen.
   `python3 src/test/reference/verify.py --relief` und
   `python3 src/test/reference/verify.py --solar` in den jeweiligen
   Referenzumgebungen laufen lassen. Die [gemeinsame Abnahme](#gemeinsame-abnahme)
   gilt auch hier. Im [Etappenprotokoll](implementation-log.md) die
   tatsächlichen Vereinfachungen, geänderten Fehlermeldungen, verbleibenden
   Abweichungen und ungeprüften Fälle dokumentieren.

Die folgenden Etappen lassen sich unabhängig voneinander beauftragen.

## T8.1 – Erweiterte archäologische Reliefdarstellungen

**[Abgenommen am 22. Dezember 2026](implementation-log.md#t81--erweiterte-archäologische-reliefdarstellungen).**
Drei eigenständige Verfahren auf Basis
von T2.1, T2.2 und T2.4. Zuerst e4MSTP, danach PCA-Multi-Hillshade und
Enhanced Prismatic Openness. Jede Berechnung erhält eine eigene Abnahme.
MSTP, Mehrfachschummerung, Openness und VAT behalten ihre bisherigen
Ergebnisse und Aufrufe.

### 1. Java-API, CLI und Ausgabe

[Relief](../src/main/java/ch/so/agi/terrain/relief/Relief.java) bleibt
der Einstieg. Die CLI verwendet `terrain relief`.

| Java-Methode | Befehl mit Eingabe und Ausgabe | Ergebnis |
| --- | --- | --- |
| `e4Mstp` | `e4mstp dem.tif e4.tif` | Mikrorelief in drei Massstabsbereichen mit Neigung, Dominanz und Horizont, RGBA |
| `pcaMultiHillshade` | `pca-multi-hillshade dem.tif pc.tif` | Zentrierte Projektionen der Schummerungen, Float64, Einheit `1`, Bänder `pc_1` bis `pc_k` |
| `pcaMultiHillshadeColor` | `pca-multi-hillshade dem.tif rgb.tif --color` | Erste drei Komponenten als RGB mit Alpha |
| `enhancedPrismaticOpenness` | `enhanced-prismatic-openness dem.tif prism.tif` | Drei Beleuchtungsrichtungen mit positiver und negativer Openness, RGBA |

Wie bei `mstp` je eine Kurzform mit `RasterSource, Window` und eine
gezielte Bandwahl mit `ElevationBand, Window` anbieten. Die Optionen
folgen dem Fenster. Für Dateien `write…` mit abschliessendem `Path` oder
vorangestelltem `TerrainOutput`. Die Quelle bleibt beim Aufrufer.
Vorgaben und Prüfungen in Java bündeln. [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
übersetzt nur Argumente und meldet Fehler.

| Java / CLI | Bedeutung und zulässige Werte | Vorgabe |
| --- | --- | --- |
| `ElevationBand` / `--band` | Höhenband ab 0 bis Bandzahl − 1, metrisches DEM gemäss T1 | 0 |
| `Window` / `--window` oder `--bounds` | Wahlweise `col,row,width,height` in Pixeln oder `west,south,east,north` in Quellkoordinaten. Begrenzt die Ausgabe. | Java verlangt ein Fenster, CLI ganze Quelle |
| `radiusMetres` / `--radius` | e4MSTP und prismatische Openness. Suchradius > 0 m mit mindestens einer Probe je Richtung nach T2.2 | 5 m |
| `directions` / `--directions` | Bei beiden Horizontverfahren 3…65 535 gleichmässig verteilte Strahlen. Für PCA gilt Abschnitt 3. | 16 |

Winkel im Uhrzeigersinn ab Gitternord, Sonnenhöhe über dem Horizont.
Alle Zahlen endlich, Stufen und Anzahlen ganzzahlig. Die bestehenden
[Ausgabeoptionen](output.adoc) übernehmen. Numerische PCA erlaubt
`--nodata` und gemittelte Übersichten. RGBA verwendet UInt8 mit geradem
Alpha, nur nächste Nachbarn für Übersichten und kein `--nodata`.
Ungültige Zellen sind transparent schwarz. Gültige Zellen haben Alpha 255,
auch bei Schwarz. In allen Farbprodukten erst am Schluss pro Kanal
`floor(255 × clamp(c,0,1) + 0.5)` bilden.

**Gemeinsame Mischregel für e4MSTP und prismatische Openness.** Jede
benötigte Ebene muss am selben Ort gültig sein, auch bei Deckkraft 0.
Alle Rechnungen bis zur Ausgabe in Float64. Die Deckkraft t ist der
Prozentwert geteilt durch 100. Pro Kanal mit unverändertem Hintergrund b
und Auflage a rechnen.

```text
N(x,l,h)     = clamp((x-l)/(h-l), 0, 1)
overlay(b,a) = 2*b*a                       für b <= 0.5
             = 1-2*(1-b)*(1-a)            sonst
mix(b,a,t)   = b + t*(overlay(b,a)-b)
```

**Referenzentscheidung.** Im geprüften [Overlay-Code](https://github.com/EarthObservation/rvt-qgis/blob/cc4c01608a6385202c206cfc191c4a96d35818a7/rvt/blend_func.py#L252-L257)
wird der Hintergrund vor der [Anwendung der Deckkraft](https://github.com/EarthObservation/rvt-qgis/blob/cc4c01608a6385202c206cfc191c4a96d35818a7/rvt/blend.py#L607-L613)
überschrieben. Auch RVT-Py 2.2.3 liefert für b = 0,25 und a = 0,8
bei 50 und 90 % jeweils 0,4. Terrain Java verwendet die angegebenen
Deckkräfte. Die Sollwerte 0,325 und 0,385 als Regressionstest sichern.
Abweichungen zum unveränderten Referenzlauf getrennt ausweisen.

### 2. e4MSTP

Massgebend sind die Ebenen der [vierten Variante](https://rvt-py.readthedocs.io/en/latest/listofvis_emstp.html)
und die Reihenfolge im [RVT-Kachelrezept](https://github.com/EarthObservation/RVT_py/blob/57f820d5c1883406e93b60e44fee6cf33ae91972/examples/tiled_processing/tiled_multiprocess.py#L1020-L1159).
Der [T2.4-Vorversuch](#8-vorversuche-und-externe-referenzen) liess sich
wiederholen. `rvt.blend.e4mstp` aus [RVT-Py 2.2.3](https://pypi.org/project/rvt-py/2.2.3/)
scheitert beim Maskieren des DEM-Arrays. Zudem nutzt der zweite SVF
erneut die ersten Einstellungen und die Neigung kommt ohne Einheitenwahl
in Radiant. Für die Referenz alle Ebenen einzeln berechnen, Neigung in
Grad anfordern und beide SVF-Konfigurationen explizit setzen.

`E4MstpOptions.DEFAULT` setzt sich aus `MstpOptions.DEFAULT`,
`LocalDominanceOptions.DEFAULT` und den folgenden Rezeptwerten zusammen.

| Java / CLI | Bedeutung und zulässige Werte | Vorgabe |
| --- | --- | --- |
| `localScale` / `--local-scale` | Lokale MSTP-Radien in m | `2,6,2` |
| `mesoScale` / `--meso-scale` | Mittlere MSTP-Radien in m | `8,16,4` |
| `broadScale` / `--broad-scale` | Grossräumige MSTP-Radien in m | `20,40,10` |
| `lightness` / `--lightness` | Helligkeitsfaktor der MSTP-Kanäle > 0 | 0,9 |
| `radii` / `--radii` | Tastweiten der lokalen Dominanz in m | `10,20,1` |
| `observerHeightMetres` / `--observer-height` | Beobachterhöhe für Dominanz > 0 m | 1,7 m |
| `angularResolution` / `--angular-resolution` | Gradschritt der Dominanz, positiver ganzzahliger Teiler von 360 bis 180° | 15° |
| `flatRadiusMetres` / `--flat-radius` | Radius des zweiten SVF in m, grösser als `--radius`, mindestens eine nutzbare Probe je Strahl | 10 m |
| `mstpOpacity` / `--mstp-opacity` | Deckkraft des MSTP, ganze Prozent 0…100 | 90 |

Für alle vier Radienfolgen `Radii(min,max,step)` aus T2.4 nutzen.
Positive Meterwerte, min ≤ max, ab min ganze Schritte bis höchstens max.
Die MSTP-Bereiche dürfen sich am Endpunkt berühren. Jeder muss auf dem
Grid mindestens ein eigenes Fenster beitragen. Pro Skala die betragsgrösste
standardisierte Abweichung verwenden, bei Gleichstand den kleineren
Radius, bei konstanter Höhe 0.

Feste Rezeptwerte sind der zentrale Gradient nach Zevenbergen–Thorne,
Überhöhung 1 und strenge Nachbarschaften. `--radius` gilt für SVF₁ und
beide Openness-Werte mit Rauschstufe 0, `--flat-radius` für SVF₂ mit
Stufe 3. Beide nutzen `--directions`. O⁺ und O⁻ sind die mittleren
Zenitwinkel in Grad auf dem DEM und dem höheninvertierten DEM. LD ist
die bilinear abgetastete lokale Dominanz aus T2.4.

```text
S = (N(SVF₁,0.7,1) + N(SVF₂,0.9,1)) / 2
D = (N(O⁺-O⁻,-15,15) + N(LD,0.5,1.8)) / 2
B = Reds(N(Neigung in Grad,0,55)) * D * (0.75 + 0.25*N(S,-0.5,0.5))
M = 1 - exp(-lightness * abs(Abweichung))    je Kanal gross, mittel, lokal
C = mix(B,M,mstpOpacity/100)
```

Die doppelte Umkehr von Neigung und `Reds_r` ergibt helles Rot für
flache und dunkles Rot für steile Flächen. Die neun [ColorBrewer-Stützfarben
aus Matplotlib 3.10.8](https://github.com/matplotlib/matplotlib/blob/v3.10.8/lib/matplotlib/_cm.py)
bei i/8 je Kanal linear interpolieren und durch 255 teilen. Das vermeidet
die zusätzliche Quantisierung der Python-Farbtabelle. Diese Abweichung
im Vergleich getrennt von der Deckkraft messen.

```text
(255,245,240) (254,224,210) (252,187,161) (252,146,114) (251,106,74)
(239,59,44)   (203,24,29)   (165,15,21)   (103,0,13)
```

### 3. PCA-Multi-Hillshade

Das [RVT-Handbuch](https://www.zrc-sazu.si/sites/default/files/rvt_2.2.1_0.pdf#page=5)
beschreibt die ersten drei Hauptkomponenten als RGB. Für Terrain Java
legen wir Bezugsfläche, Vorzeichen, Rang und Farbskala wie folgt fest.
Die numerischen Komponenten bleiben unabhängig von der Farbgebung nutzbar.

| Java / CLI | Bedeutung und zulässige Werte | Vorgabe |
| --- | --- | --- |
| `HillshadeOptions.method` / `--method` | Gradient `zevenbergen-thorne` oder `horn` | `zevenbergen-thorne` |
| `zFactor` / `--z-factor` | Höhenüberhöhung > 0 | 1 |
| `sunElevation` / `--sun-elevation` | Gemeinsame Sonnenhöhe 0…90° | 35° |
| `edges` / `--compute-edges` | Nur echten Quellrand wie in T2.1 linear fortsetzen. Lücken bleiben ungültig. | streng |
| `evenAzimuths(d)` / `--directions` | d = 3…64 gleichmässige Lichter ab Nord, schliesst `--azimuths` aus | 16 |
| `azimuths` / `--azimuths` | Alternativ 3…64 verschiedene Azimute in [0°, 360°), Reihenfolge beibehalten | wie oben |
| `components` / `--components` | Anzahl k der führenden Komponenten, ganzzahlig 1…d, nur numerisch | 3 |
| `pcaMultiHillshadeColor` / `--color` | PC1, PC2, PC3 in dieser Reihenfolge als R, G, B. Keine explizite Komponentenwahl. | aus |
| `clipSigma` / `--clip-sigma` | Halbe Farbspanne in Standardabweichungen > 0, nur mit `--color` | 2 |

Wie bei `multiHillshade` eine Azimutliste und `HillshadeOptions` verwenden.
Je nach Methode folgt k oder `clipSigma`. Die Obergrenze von 64 gilt nur
für PCA. Sie begrenzt den quadratischen Aufwand je gültiger Zelle und
die Grösse der Eigenwertaufgabe. Die vorhandene Mehrfachschummerung
bleibt unverändert.

1. **Statistik der ganzen Quelle.** Vorab Band, Fenster, Optionen,
   Bandzahl und Ziel prüfen. Einmal pro API-Aufruf alle Zellen des
   gewählten Quellbandes in fester Reihenfolge in begrenzten Blöcken
   besuchen. Pro Zelle denselben d-dimensionalen Beleuchtungsvektor h
   wie in T2.1 bilden. Nur vollständige Vektoren zählen. Mittelwert μ
   und zentrierte Kreuzprodukte stabil online nach Welford bestimmen.
   Stichprobenkovarianz mit Divisor n−1, ohne Standardisierung der
   Richtungen. Lesereihenfolge unabhängig von Ausgabe und Threadzahl.
2. **Basis einmal bestimmen.** Die symmetrische d×d-Matrix mit zyklischen
   Jacobi-Rotationen in fester Reihenfolge diagonalisieren. Die Frobeniusnorm
   der Nebendiagonalelemente muss auf höchstens 10⁻¹⁴ der Matrixnorm sinken.
   Nach 100 erfolglosen Umläufen mit Fehler abbrechen. Eigenwerte absteigend
   ordnen. Bei
   τ = 10⁻¹² × grösstem Eigenwert sind Werte unter −τ ein Fehler und
   Beträge bis τ null. Nullmatrix direkt behandeln.
3. **Mehrdeutigkeit beseitigen.** Positive Werte mit Abstand höchstens
   τ zum ersten Wert der Gruppe gemeinsam behandeln. Die Richtungsachsen
   in Eingabereihenfolge auf den Eigenraum projizieren, linear abhängige
   Vektoren mit Restnorm ≤ 10⁻¹² überspringen und die übrigen erneut
   orthogonalisieren und normieren. Pro Achse die betragsgrösste Ladung
   positiv setzen, bei Beträgen innerhalb 10⁻¹² des Maximums entscheidet
   der erste Index. Erst danach auf k kürzen.
   Für die Farbskala die Varianz der jeweiligen gewählten Achse verwenden.
4. **Ausgabe projizieren.** Die Beleuchtung für das Ausgabefenster erneut
   berechnen und `pc_i = (h−μ) · v_i` schreiben. Farbkanal
   `clamp(0.5 + pc_i / (2 × clipSigma × sqrt(Varianz_i)),0,1)`.
   Nullachsen ergeben exakt 0 und Farbwert 128. Bei n = 0 bleibt alles
   ungültig, bei n = 1 oder konstanter Beleuchtung bleiben gültige
   Zellen neutral. Eine fehlende Richtung macht die ganze Zelle ungültig.

Auch ein kleines `--window` oder `--bounds` erfordert den ersten Leselauf
über die **gesamte Quelle**. Das in Hilfe und Handbuch ausdrücklich nennen.
Für `--tile-files`, `--start-tile`, COG und alle Threads dieselbe unveränderliche
Basis verwenden. Eine separat zugeschnittene Eingabedatei hat eine eigene
Statistik. Für den Schreibweg genügen O(d²) Statistik plus die vorhandenen
Fensterpuffer. Keinen vollständigen Richtungsstapel zwischenspeichern.

### 4. Enhanced Prismatic Openness

Als [erweiterte Variante](https://rvt-py.readthedocs.io/en/latest/listofvis_openness_prismatic.html)
das [Rezept «Prismatic openness» von RVT-QGIS](https://github.com/EarthObservation/rvt-qgis/blob/cc4c01608a6385202c206cfc191c4a96d35818a7/settings/default_blender_combinations.json#L48-L79)
mit den [drei RGB-Lichtern](https://github.com/EarthObservation/rvt-qgis/blob/cc4c01608a6385202c206cfc191c4a96d35818a7/rvt/blend.py#L465-L478)
verwenden. Die ältere Variante mit dreifacher Überhöhung bleibt ausserhalb
dieser Etappe. Die bisherigen Openness-Verfahren liefern weiterhin Winkel
in Grad. Das neue Verfahren kombiniert sie mit farbiger Schummerung.

| `EnhancedPrismaticOpennessOptions` / CLI | Bedeutung und zulässige Werte | Vorgabe |
| --- | --- | --- |
| `azimuths` / `--azimuths` | Genau drei verschiedene Winkel in [0°, 360°) in der Reihenfolge R, G, B | `315,22.5,90` |
| `sunElevation` / `--sun-elevation` | Gemeinsame Sonnenhöhe 0…90° | 35° |
| `method` / `--method` | Nur Schummerung, `zevenbergen-thorne` oder `horn` | `zevenbergen-thorne` |
| `noise` / `--noise` | Stufe 0…3 verschiebt den Suchbeginn für beide Horizonte auf 0, 10, 20 oder 40 % des Radius | 0 |
| `zFactor` / `--z-factor` | Überhöhung > 0, je einmal auf Gradient und Horizonthöhenunterschiede anwenden | 1 |
| `opennessOpacity` / `--openness-opacity` | Deckkraft je Openness-Ebene, ganze Prozent 0…100 | 50 |

Hier sind `--azimuths` und `--directions` kombinierbar. Die drei Lichter
bilden die Basis H aus den ungerundeten T2.1-Schummerungen. Die Richtungen
aus Abschnitt 1 gelten nur für O⁺ und O⁻. Der gemeinsame Standardradius
5 m entspricht den zehn Zellen des Referenzlaufs bei 0,5 m Zellweite.
Zuerst die negative Openness invertiert auflegen, danach die positive.

```text
t = opennessOpacity/100
C = mix(mix(H,1-N(O⁻,68,93),t),N(O⁺,68,93),t)
```

Wie bei e4MSTP sind vollständige Horizontproben erforderlich.
`--compute-edges` für beide Farbverfahren ablehnen.

### 5. Vorversuch und unabhängige Sollwerte

Für die Planung auf Stand `6a963ed` die vorhandenen numerischen
Einzelverfahren auf [Solothurn](../examples/fixtures/solothurn.tif)
ausgeführt. Das DEM hat 290 × 242 Zellen mit 0,5 m Zellweite.
Die folgenden Werte stammen aus separaten Python-Rechnungen mit NumPy
2.4.6. Die Java-Umsetzung erreicht die folgenden Prüfziele.
Alle Angaben verwenden die Vorgaben und den Prüfpunkt Spalte 145,
Zeile 121 ab 0.

| Verfahren | Vollständig gültige Zellen | Zwischenwerte am Prüfpunkt | RGB |
| --- | ---: | --- | --- |
| e4MSTP | 10 660 | Neigung 51,717616°, SVF 0,653372 und 0,745979, O⁺ 83,142144°, O⁻ 78,845847°, LD 2,263067, S = 0, D = 0,821605 | (91, 3, 4) |
| PCA | 69 120 | PC1 bis PC3 −1,53846289, −0,51258965, −0,24915357 | (0, 40, 40) |
| Prismatische Openness | 59 940 | H = (0,11123587, 0,81151742, 0,94860232), O⁺ und O⁻ wie oben | (33, 215, 244) |

- **e4MSTP.** Im RVT-Kachelrezept mit Radien in Zellen `4,12,4`,
  `16,32,8` und `40,80,20`, Dominanz `20,40,2` und Horizonten 10/20
  ergibt sich erneut (90, 2, 3). Mit den Terrain-Ebenen, 90 % Deckkraft
  und Python-Farbtabelle ergibt sich (90, 3, 4), mit linearer Palette
  (91, 3, 4). Auch LD weicht durch die Abtastung ab (RVT 2,268249).
  Am Prüfpunkt liegen beide LD-Werte über der oberen Streckgrenze.
- **PCA.** Die drei grössten Eigenwerte 0,20501302, 0,13820856 und
  0,03327132 erklären zusammen 98,3986 % der Varianz. `numpy.linalg.eigh`
  der Kovarianz und `numpy.linalg.svd` des zentrierten Richtungsstapels
  lieferten nach Vorzeichenabgleich über alle gültigen Zellen höchstens
  3,83 × 10⁻¹⁵ Differenz in den ersten drei Komponenten.
- **Prismatische Openness.** Das JSON-Rezept aus RVT-QGIS 1.0.1 über `BlenderCombination`
  direkt auf dem DEM-Array mit Auflösung 0,5 ausführen. Unverändert
  ergibt es (39, 222, 246). Wird beim Überblenden der Hintergrund
  kopiert, ergibt es (33, 215, 244). Gegenüber der Rechnung aus
  Terrain-Ebenen beträgt die maximale Differenz vor Rundung 2,29 × 10⁻⁷
  oder weniger. Drei von 179 820 Kanälen weichen gerundet um eine Stufe ab.

### 6. Umsetzung und Abnahme

1. **Referenz sichern und e4MSTP umsetzen.** Den [Reliefvergleich](../src/test/reference/verify.py)
   um unabhängige Formeln auf den Einzelrastern ergänzen. In
   [Landforms](../src/main/java/ch/so/agi/terrain/internal/Landforms.java)
   die drei Abweichungen vor der Farbumrechnung und die Dominanz
   wiederverwenden. In [Archaeology](../src/main/java/ch/so/agi/terrain/internal/Archaeology.java)
   Gradient, `Horizon.view` und diese Werte direkt pro Zelle kombinieren.
   SVF₁ und O⁺ in einem Durchgang gewinnen. `Padding.union` nimmt je
   Seite das Maximum aller benötigten Puffer. Keine Zwischenraster auf
   Platte. MSTP, LD und VAT gegen den Ausgangsstand prüfen.
2. **PCA getrennt prüfen.** Den vorhandenen Lichtstapel für Statistik und
   Projektion nutzen. Die Basis vor der Ausgabe berechnen und in einer
   `Operation` für alle Blöcke halten. Kleine analytische Matrizen für
   Rangverlust, doppelte Eigenwerte, Vorzeichen und Schnitt durch eine
   Eigenwertgruppe prüfen. Orthogonalität, Rekonstruktion mit allen
   Komponenten und Projektoren gleicher Eigenräume gegen NumPy prüfen.
   Auf Solothurn die ersten drei Projektionen mit absoluter Toleranz
   10⁻⁸ gegen SVD vergleichen. Diese Reserve gilt für unterschiedliche
   Summations- und Diagonalisierungsreihenfolgen bei getrennten Eigenwerten.
3. **Prismatische Openness ergänzen.** Mit `Illumination.Sun` und beiden
   `Horizon.view`-Aufrufen im selben Fenster rechnen. Mit vertauschten
   Azimuten müssen sich genau die betreffenden Kanäle vertauschen.
   Bei 0 % bleibt H auf der gemeinsamen Maske. Bei 100 % die beiden
   Überlagerungen einzeln prüfen. Reihenfolge und Inversion mit einem
   asymmetrischen Graben sichern.
4. **Fachliche Gegenproben.** Auf einer horizontalen Ebene im gültigen
   Innern e4MSTP (11, 11, 11), PCA (128, 128, 128) und prismatische
   Openness (145, 145, 145) erwarten. Geneigte Ebene, Wall, Graben,
   rechteckige Zellen, Lücke, leere und einzelne gültige PCA-Probe
   ergänzen. Für beide Mischrezepte Zwischenwerte aus denselben Float64-
   Eingaben vor Rundung bis 10⁻⁹ absolut vergleichen. Die Toleranz lässt
   Spielraum für die Reihenfolge der Gleitkommaoperationen und bleibt
   weit unter einer Farbstufe von 1/255. Masken und gerundete Bytes
   exakt prüfen. Die gerundeten Tabellenwerte dienen
   zur Orientierung. Für externe Varianten über die gesamte gemeinsame
   Fläche Anzahl, Maximum und Lage der Differenzen je Ebene ausweisen.
5. **API, CLI und Speicher.** Je Option Vorgabe, Wirkung und Fehler
   prüfen. `TerrainCliTest.eachCommandDocumentsExactlyItsOptions` von
   49 auf 52 Verfahren erweitern, davon 18 im Relief. Java, CLI,
   Gesamtbild, Fenster, Randkacheln, Kacheldateien mit Wiederaufnahme
   und COG vergleichen. Nähte durch Wall und NoData legen. Blockgrössen
   und Threadzahlen wechseln. Bei PCA auch ein Fenster mit lokal
   anderer Verteilung prüfen. Mit einer zählenden Quelle den einmaligen
   Statistiklauf belegen. Abbruch in beiden Phasen, unverändertes Ziel
   und Bereinigung prüfen. Laufzeit, Heap und RSS für 16 und 64 Lichter
   sowie für beide lokalen Rezepte mit der T2.5-Messung festhalten.
6. **Dokumentation und Freigabe.** Je ein ausführbares Java- und CLI-Rezept
   in [Beispielen](../examples/relief) und [Handbuch](recipes/relief)
   ergänzen. Auf demselben Ausschnitt MSTP und e4MSTP, Komponenten und
   PCA-Farbe sowie RGB-Schummerung und prismatische Openness gegenüberstellen.
   In [Reliefreferenz](relief), README, Javadoc und Hilfe die Parameter,
   Gültigkeit, PCA-Lesekosten und Rezeptabweichungen nachführen.
   `./gradlew clean check installDist javadoc distZip` mit JDK 25,
   Beispiele und CLI unter Java 21 sowie `python3 src/test/reference/verify.py --relief`
   ausführen. Alle Bilder zweimal mit `./gradlew docImages` erzeugen,
   Dateinamen und SHA-256 vergleichen. [Biblios bauen](../README.md#handbuch)
   und Werte, Bilder, Links und Navigation prüfen. Erst nach der
   [gemeinsamen Abnahme](#gemeinsame-abnahme) den Stand und das
   [Etappenprotokoll](implementation-log.md) aktualisieren.

## T8.2 – Gewässerlinien, Strahler-Ordnung und Fliessweglänge

**Ziel.** Aus dem D8-Richtungsraster von T5.1 und der binären
[Gewässermaske](hydrology/streams.adoc) von T5.2 ein gerichtetes Netz
ableiten. Beide Eingaben müssen dasselbe Gitter haben. Bänder getrennt
wählen. Lücken, unterbrochene Gerinne und ungültige Pfeile explizit behandeln.

1. Linien entlang der Zellzentren an Quellen, Zusammenflüssen und Auslässen
   teilen. Stabile Abschnittskennungen, Fliessrichtung, Anschluss und
   Koordinaten für Java und eine einfache tabellarische Ausgabe festlegen.
   Keine eigene Vektorformatbibliothek.
2. Strahler-Ordnung am vollständigen Netz bestimmen. Quellen beginnen bei 1.
   Treffen mindestens zwei Zuflüsse der höchsten Ordnung zusammen, steigt
   diese um eins. Sonst gilt die höchste eingehende Ordnung.
3. Zuerst die horizontale Fliessweglänge ab einer Zelle bis zum Auslass
   in Metern planen. Für Diagonalen beide Zellweiten berücksichtigen.
   Länge im gesamten D8-Gitter und Länge eines Gewässerabschnitts klar
   unterscheiden. Ausschnitte begrenzen erst die Ausgabe.

**Abnahme.** Y-Netz mit zwei Zuflüssen der Ordnung 1, danach ein weiterer
Zufluss der Ordnung 1. Die Hauptlinie hat nach beiden Zusammenflüssen
Ordnung 2. Auf einem 3 × 4-m-Gitter misst ein diagonaler Schritt 5 m,
der Auslass hat Restlänge 0 m. Linienanschlüsse, Einzelzellen, getrennte
Gebiete und einen Zyklus ausserhalb des Ausgabefensters prüfen.

## T8.3 – Erweiterte Sichtbarkeit

**Ziel.** Zuerst die minimale sichtbare Zielhöhe über dem Gelände in
Metern bestimmen. Danach visuelle Exposition für einen konkreten
Planungsfall definieren.

- Die bilineare Oberfläche und die Sichtlinie von [T4](#t4--sichtbarkeit)
  verwenden. Beobachterhöhe, Reichweite, Erdkrümmung und Refraktion
  gleich behandeln. Bereits sichtbarer Boden ergibt 0 m. Fehlende Daten
  und Ziele ausser Reichweite getrennt kennzeichnen. Eine Tangente bleibt
  sichtbar. Die Mindesthöhe entlang des gesamten Strahls bestimmen.
- Für Exposition zuerst die fachliche Frage, Bezugsgrösse, Gewichtung,
  Einheit und den Umgang mit fehlenden Beobachtern festlegen. Wenn das
  Ergebnis allein die Zahl sichtbarer Beobachter ist, genügt der
  bestehende kumulative Viewshed.

**Abnahme.** Beim Grat aus T4 liegen Auge und Zielboden auf 100 m. Der
Grat erreicht nach 10 m eine Höhe von 110 m. In 20 m Entfernung müssen
19 m Zielhöhe verdeckt und 20 m sichtbar sein. Ergebnis mit
`lineOfSight` gegenprüfen. Zusätzlich eine Diagonale mit einem Maximum
zwischen Zellzentren, eine Lücke und eine Reichweitengrenze prüfen.
Die [bekannten Referenzunterschiede](implementation-log.md#t4--sichtbarkeit)
bei der Auswertung berücksichtigen.

## T8.4 – Globale Hydrologie für grosse Datenbestände

**Ziel.** Als ersten Anwendungsfall die [D8-Akkumulation](hydrology/flow-accumulation.adoc)
aus einem vorhandenen Richtungsraster mit begrenztem Arbeitsspeicher
berechnen. Die bisherige Berechnung im Speicher bleibt der Vergleichsfall.

1. Den Speicherbedarf von Richtungen, Zuflusszahlen, Warteschlange und
   Summen aus T5.1 messen. Festlegen, welche Daten auf Platte liegen,
   wie viel Arbeitsspeicher der Aufrufer vorgeben kann und wie Bedarf,
   freier Platz und temporäres Verzeichnis geprüft werden.
2. Zuflüsse über beliebig viele Blockgrenzen verfolgen. Ein fester
   Randpuffer reicht dafür nicht aus. Die gesamte Quelle einschliesslich
   getrennter Gebiete auf ungültige Ziele und Zyklen prüfen. Bei Abbruch,
   Platzmangel und I/O-Fehlern Zwischenstände bereinigen und das Ziel schützen.
3. Erst nach diesem Nachweis über weitere globale Verfahren entscheiden.
   Keine allgemeine Verarbeitungsplattform vorab bauen.

**Abnahme.** Eine lange Kette, ein verzweigtes Einzugsgebiet und einen
blockübergreifenden Zyklus prüfen. Bei einer Kette mit n Zellen muss
der Auslass einschliesslich seiner eigenen Zelle n Beiträge erhalten.
Alle Einheiten, Masken und Ausschnitte bei wechselnden Blockgrössen mit
T5.1 vergleichen. Einen Lauf oberhalb der bisherigen Speichergrenze mit
festem Heap nachweisen. Eingabegrösse, Heap, maximalen RSS, temporären
Platzbedarf und Laufzeit protokollieren.
