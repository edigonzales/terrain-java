# Etappenprotokoll

## T0 – Hangneigung am 20. Dezember 2026

[Umfang und Prüffälle](roadmap.md#t0--vom-höhenmodell-zur-hangneigung).
Die ursprünglichen Aufrufe unten dokumentieren den damaligen Stand.
Für die aktuelle CLI gelten die [Eingabeoptionen](master.adoc#inputs)
und [Ausgabeoptionen](output.adoc).

Lokale Abnahme unter macOS ARM64 auf Basis von `f2797e3` mit den
B0-Projektdateien im Arbeitsbaum. Gradle 9.9.3 und Temurin 25.0.5 zum
Bauen, Java-Release 21. Externer Aufrufer und installierte CLI mit
Temurin 21.0.10.

### Build und Tests

```sh
./gradlew dependencies --configuration runtimeClasspath
./gradlew clean check installDist javadoc
```

Beide Aufrufe erfolgreich. 18 JUnit-Tests ohne Fehler oder Auslassungen.
Die Tests decken u. a. Rohwert-NoData, interne Maske, Skalierung, hohe
Float64-Werte, rechteckige Zellen, unbekannte CRS, unzulässige Einheiten,
schmale Raster und die 256er-Kachelnaht ab. Bestehende Dateien, Quelle,
Hardlink und Symlink blieben unverändert. Ein Lesefehler nach einer
lesbaren ersten Ausgabekachel hinterliess keine Ausgabe oder temporäre Datei.

Gradle bezog `raster-java:0.1.0-SNAPSHOT` und transitiv
`crs-java:0.1.0-SNAPSHOT` von SOGEO. Hinzu kommt
`aircompressor:2.0.3`. Die beiden Snapshot-JARs stimmen per SHA-256 mit
der lokalen Raster-Distribution überein. Geprüfte Quellstände waren
`raster-java@27c205c` und `crs-java@df66bd8`.

| JAR | SHA-256 |
|---|---|
| raster-java | `422e0ea7877d14b961ee06ca7df97e1d80d363d10b7f526ea4614cab122657c4` |
| crs-java | `1a196a75e194fe64cec12c156415a84e959fa050d79bc38d50b377f694197d17` |

### Externer Aufruf und Migration

Das [Java-Beispiel](../README.md#java-api) in einem separaten Verzeichnis
mit `javac -cp "$lib/*" Example.java` kompiliert und mit
`java -cp ".:$lib/*" Example` ausgeführt. `lib` bezeichnet das absolute
Verzeichnis `build/install/terrain/lib`. Die installierte CLI stand im PATH.

```sh
terrain --help
terrain morphometry slope --help
terrain morphometry slope dem.tif slope.tif
terrain morphometry slope dem.tif subset.tif --bbox 2600002,1199994,2600006,1199998
terrain morphometry slope dem.tif invalid.tif --bbox 0,0,1,1
```

Auf der 9×9-Ost-Rampe aus dem Plan ergaben Java-Fenster, API-Datei,
CLI-Ausschnitt und der entsprechende Teil der Gesamtausgabe jeweils
16 Werte von 45°. GDAL bestätigte die Nordwestecke (2600002, 1199998).
Die CLI meldete die fehlende Bandeinheit. Der letzte Aufruf endete wie
erwartet mit Code 1, Meldung auf stderr und ohne Zieldatei.

Direkter Vergleich mit `RvtRenderer.renderTile` aus `terrainvis@1869a98`,
Produkt `SLOPE`, Überhöhung 1, identische Höhen. GeoTools 35.2 stellte
die Metadatentypen mit einem CRS-Platzhalter für den alten Kern bereit.
Auf der ungestörten Rampe stimmten alle 49 Innenwerte exakt überein.
Mit Lücke bei (3, 4) stimmten alle 44 gemeinsam gültigen Werte überein.
T0 liefert NaN an den 32 Randzellen sowie an den vier direkten Nachbarn
der Lücke. Der Vorgänger lieferte am linken Rand und neben der Lücke
bei (4, 4) jeweils 26,565052°. Verglichen wurde der alte Rechenkern.
Die alte GeoTools-CLI war nicht Teil dieses Laufs.

### GDAL-Vergleich

Nach `installDist` mit JDK 21 in `JAVA_HOME`, GDAL 3.13.3, NumPy und
den GDAL-Python-Bindings lief `python3 src/test/reference/verify.py`.
Das [Skript](../src/test/reference/verify.py) erzeugt GeoTIFFs mit
EPSG:2056 + 5728, startet die installierte CLI und vergleicht mit
`gdaldem slope dem.tif reference.tif -alg ZevenbergenThorne -s 1`.
Die Toleranz von 10⁻⁵ Grad berücksichtigt die Float32-Referenz.
Keine gemeinsam gültige Zelle überschritt sie.

| Eingabe | Gültig Terrain / GDAL | Grösste absolute Differenz |
|---|---|---|
| 9×9, Ost-Rampe | 49 / 49 | 0° |
| 9×9, Lücke bei (3, 3) | 44 / 40 | 0° |
| 515×259, Höhe 100 + (x² + 3y) / 512 | 131841 / 131841 | 0,00000533284° bei (431, 1) |

Die vier zusätzlich gültigen Zellen (2, 2), (2, 4), (4, 2) und (4, 4)
liegen diagonal zur Lücke und ergeben jeweils 45°. GDAL verlangt dort
alle acht Nachbarn. Beim erneuten Öffnen bestätigte GDAL für PixelIsArea
und PixelIsPoint Grid, horizontales EPSG:2056 ohne Höhen-CRS, Float64,
`degree`, NaN und Gültigkeitsmaske. Die Abnahme gilt für die lokale JVM.

### Parameterprüfung vor T1

`./gradlew clean check installDist javadoc` erneut erfolgreich, alle 18 Tests
bestanden. `python3 src/test/reference/verify.py` unter Java 21 mit GDAL
3.13.3 bestätigte die drei Vergleiche oben einschliesslich der vier
zusätzlichen gültigen Zellen.

Eine ebene Rampe unterscheidet die Gradientenverfahren nicht. Deshalb
zusätzlich ein 9×9-Float64-DEM mit EPSG:2056, Nordwestecke (2600000, 1200000)
und 1 m Zellweite geprüft. Nur die Zelle (5, 3) hat Höhe 8 m, alle anderen
0 m. Am Zentrum (4, 4) ergaben `slope`, `writeSlope` eines externen
Java-21-Aufrufers und die installierte CLI mit
`--bbox 2600004,1199995,2600005,1199996` je 0°. Beide Dateien hatten
eine Zelle mit Einheit `degree`. `gdaldem slope` ergab mit
`-alg ZevenbergenThorne -s 1` ebenfalls 0°, mit `-alg Horn -s 1`
54,73561°.

`Morphometry.slope(dem, window)` und `writeSlope(dem, window, target)`
lassen nur das Ausgabefenster wählen. Die einzeln geprüften CLI-Optionen
`--method horn`, `--unit percent` und `--z-factor 2` sowie eine BBOX ohne
Überdeckung endeten jeweils mit Code 1, stderr und ohne Zieldatei.
Die [Planung für T1](roadmap.md#t1--grundlegende-geländeanalyse)
ergänzt auch die Bandwahl und eine optionale Berechnung am Quellrand.
In `terrainvis rvt slope` war die
Überhöhung bereits über `-e` wählbar.

### Angleichung an Raster Java

Die CLI übernimmt die Optionen von `raster clip` aus `raster-java@168920c`.
`--bounds` ersetzt `--bbox` ohne Alias. `--window` wählt ein Pixelfenster
mit nullbasierten Indizes. Die Optionen schliessen sich aus.
Die Bandwahl mit `--band` kam in T1 hinzu.

`./gradlew clean check installDist javadoc` bestand mit 20 erfolgreichen
Tests. Der GDAL-Vergleich unter Java 21 bestätigte die Ergebnisse oben.
Im [Beispiel](recipes/morphometry/slope.adoc) ergaben die Java- und
CLI-Datei dieselben Werte. `--window 92,60,1,1` und
`--bounds 2600184,1199878,2600186,1199880` lieferten dieselbe Zelle mit
2 m Kantenlänge und 50,475735° Neigung. Das Handbuch wurde mit
Thoth Biblios aus dem Arbeitsbaum gebaut und geprüft.

## T1 – Grundlegende Geländeanalyse

20. Dezember 2026, macOS ARM64, Arbeitsbaum auf `f2797e3`.
Gradle 9.9.3, Temurin 25.0.5, Java-Release 21. Die beiden Snapshot-JARs
haben dieselben SHA-256-Werte wie in T0. Für die CLI-Schreibweise wurde
`RasterCli` in `raster-java@fcf5a92` geprüft.

```sh
./gradlew clean check installDist javadoc docImages
shasum -a 256 docs/images/morphometry/*.png > build/images.sha256
./gradlew --offline docImages
shasum -a 256 -c build/images.sha256
```

47 JUnit-Tests erfolgreich, keine ausgelassen. Alle acht Verfahren liefern
im Java-Fenster, in der Gesamtdatei sowie mit `--bounds` und `--window`
dieselben Werte einschliesslich NaN an Kachelnähten. Geprüft wurden
unter anderem 515 × 259 Zellen mit grossem Höhenoffset und Lücke,
analytische Ebenen und Sättel, maskierte Randstützen, Bandwahl und
Skalierung. Profil- und Plankrümmung wurden analytisch geprüft.
Die [Toleranzen](roadmap.md#t1-prüffälle) betragen für die kleinen
analytischen Fälle 10⁻¹² in der jeweiligen Einheit.

### Handbuch und externe Aufrufe

Unter Temurin 21.0.10 wurden die [Hügel-](recipes/morphometry/slope.adoc)
und [Solothurn-Beispiele](recipes/morphometry/local-terrain.adoc) mit
den installierten JARs und der CLI ausgeführt. Alle zwölf Paare lieferten
identische Rasterwerte. Ungültiger Bandindex, doppelte Bandwahl,
`--compute_edges` und vorhandenes Ziel ergaben jeweils Exit-Code 1,
stderr, leeres stdout und unveränderte Zieldatei.

`./gradlew docImages` erzeugte alle sieben PNGs aus den Java-Ergebnissen.
Die SHA-256-Werte stimmten auch beim zweiten Lauf ohne Netz überein.
Für bytegleiche Bilder dieselbe JDK- und Schriftumgebung verwenden.
Der [lokale Biblios-Build](../README.md#handbuch) mit Thoth
`8412bec` enthält die sieben Bilder, Java-Ausschnitte, Navigation und
Suchindex. Die internen Verweise sind auflösbar.

### GDAL und NumPy

`python3 src/test/reference/verify.py` mit GDAL 3.13.3 und Java 21
wiederholt T0 und prüft ein 47 × 33 Raster mit 1 m Zellweite, EPSG:2056.
Band 1 enthält `x + 2y + (xy mod 5)` für Spalte x und Zeile y, Band 2
die doppelten Höhen. GDAL zählt die Bänder ab 1. Für die Prozentprobe
entspricht der Faktor 0,25 einer GDAL-Skalierung von 4. Für Normalen
liefert `numpy.gradient` die Vergleichswerte.

| Vergleich | Gültige Zellen | Grösste absolute Abweichung | Spalte, Zeile |
|---|---:|---:|---|
| Neigung Zevenbergen–Thorne | 1395 | 7,080 × 10⁻⁶ ° | 3, 3 |
| Neigung Horn | 1395 | 4,648 × 10⁻⁶ ° | 4, 5 |
| Neigung in Prozent | 1395 | 7,657 × 10⁻⁶ Prozentpunkte | 1, 2 |
| Neigung Faktor 2 | 1395 | 5,611 × 10⁻⁶ ° | 4, 1 |
| Exposition Zevenbergen–Thorne | 1341 | 1,822 × 10⁻⁵ ° | 3, 1 |
| Exposition Horn | 1395 | 1,910 × 10⁻⁵ ° | 2, 4 |
| TRI Riley | 1395 | 4,515 × 10⁻⁷ m | 1, 1 |
| TRI Wilson und Standard-TPI | je 1395 | 0 m | überall |
| Normalen | 1395 | 2,220 × 10⁻¹⁶ | 1, 2 (Ost) |

Gültigkeit identisch, keine Überschreitung der [Referenztoleranzen](roadmap.md#6-unabhängige-abnahme-von-t1).
Die drei Normalenbänder haben die erwartete Reihenfolge und Einheit,
die Vektoren Länge 1 und eine positive Aufwärtskomponente.

Folgende Gegenproben mit jeweils 9 × 9 Zellen bestätigen abweichende Definitionen.

- Auf der Ost-Rampe mit Lücke (3, 3) ergibt die Randoption 76 gültige
  Zellen und 45° oben links. GDAL ergibt 80 und 26,56505°. Bei (4, 3)
  bleibt Terrain bei NaN, GDAL gibt 26,56505° aus. Die strenge
  [Lückenregel von T0](#gdal-vergleich) bleibt erhalten.
- Mit 2 m × 1 m Zellen und Höhe `2x + y` ergibt die Exposition für
  beide Methoden 315°. GDAL liefert 296,56506° in Pixelkoordinaten.
- Bei Ost +4 m, West −2 m und sonst null beträgt die grösste absolute
  Abweichung vom Zentrum 4 m. GDAL liefert die Spannweite 6 m.
  An einer isolierten Spitze von 8 m liefern beide 8 m.

### Vergleich mit terrainvis

Der lokale Vergleich ruft `RvtRenderer.slopeAspect` aus `terrainvis@1869a98`
direkt mit Faktor 1 auf. Wie bei der [Bestandsanalyse](roadmap.md#messungen-am-alten-rechenkern)
dienten GeoTools 35.2 und ein CRS-Platzhalter für die Metadaten. Der
Vergleich umfasst den alten Rechenkern ohne CLI und Datei-I/O. Eingabe
war der [swissALTI3D-Ausschnitt](../examples/fixtures/README.md)
von ©swisstopo mit 69 120 Innenzellen, alle gültig.

- Neigung in Float32-Grad, Schwelle 4 × 10⁻⁶ °. Maximum 3,808 × 10⁻⁶ °
  bei (7, 166), keine Überschreitung.
- Exposition aus Float32-Radiant in Grad umgerechnet, kürzester Winkelabstand,
  Schwelle 10⁻⁵ °. Maximum 0,000325345° bei (172, 38). Bei allen 27
  Überschreitungen sind Nord- und Südhöhe gleich. Der Vorgänger ersetzt
  die Null durch 10⁻⁸. Terrain behält die Null und gibt bei vollständig
  flachem Gelände NaN als Exposition zurück.

## T2.1 – Schummerung und lokales Relief

20. Dezember 2026, Arbeitsbaum auf `595a79c`, macOS ARM64, Gradle 9.9.3,
Temurin 25.0.5 und Java-Release 21. Beide Snapshot-JARs haben dieselben
SHA-256-Werte wie in T0. Die 47 bisherigen Tests bestanden vor und nach
dem Verschieben von `Operation` und `Terrain` ins interne Paket.

```sh
./gradlew clean check installDist javadoc javadocJar docImages
shasum -a 256 docs/images/*/*.png > build/images.sha256
./gradlew --offline docImages
shasum -a 256 -c build/images.sha256
```

67 JUnit-Tests erfolgreich, keine ausgelassen. Für alle vier neuen
Verfahren stimmen die Werte des zweiten DEM-Bands im Java-Fenster,
im Gesamtbild und mit `--bounds` bzw. `--window` einschliesslich NaN
überein. Die [Prüffälle](roadmap.md#5-t21-prüffälle) umfassen u. a.
Kachelnähte, Masken, Reihenfolge und Einheiten der Bänder, extreme
Gewichte und abgelehnte Kombinationen ohne Ausgabedatei.
Die installierte CLI unter Java 21 liess ein vorhandenes Ziel unverändert.
Ein vorhandenes Ziel, `--compute_edges` und Gewichte mit Summe null
lieferten jeweils Exit-Code 1, leeres stdout und einen Hinweis auf stderr.

### Referenzwerte auf dem Solothurner Ausschnitt

Unter Temurin 21.0.10 mit GDAL 3.13.3 und NumPy. Der zweite Aufruf
benötigt zusätzlich RVT-Py 2.2.1 mit SciPy (lokal 1.18.1).

```sh
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

[Eingabe](../examples/fixtures/README.md) war swissALTI3D von ©swisstopo,
290 × 242 Zellen, 0,5 m Auflösung. Die Einzelbeleuchtung verwendet
315°/35°, der Stapel die vier Hauptrichtungen ab Nord bei 30°,
SLRM ein Quadrat von 10 m Radius. Die Mittel wurden unabhängig aus
den gelesenen Bändern berechnet. Für `terrainvis@1869a98` wurde
`RvtRenderer.renderTile` direkt vor der Byte-Streckung aufgerufen,
wie in T1 mit GeoTools 35.2 und CRS-Platzhalter. Der Vergleich
umfasst den alten Rechenkern ohne den früheren Dateischreibpfad.

| Vergleich | Werte | Grösste absolute Abweichung | Spalte, Zeile, ggf. Band |
|---|---:|---:|---|
| GDAL Horn | 69 120 | 0,499999901 Byte-Stufen | 47, 142 |
| GDAL Zevenbergen–Thorne | 69 120 | 0,499993564 Byte-Stufen | 131, 55 |
| terrainvis Einzelschummerung | 69 120 | 8,105 × 10⁻⁸ | 23, 205 |
| terrainvis Stapel | 276 480 | 1,129 × 10⁻⁷ | 157, 200, 1 |
| terrainvis SLRM | 50 500 | 2,383 × 10⁻⁷ m | 157, 202 |
| RVT-Py Einzelschummerung | 69 120 | 9,016 × 10⁻⁸ | 5, 55 |
| RVT-Py Stapel und vier einzelne Richtungen | je 276 480 | 1,106 × 10⁻⁷ | 182, 182, 1 |
| RVT-Py SLRM | 50 500 | 1,525 × 10⁻⁵ m | 50, 30 |
| NumPy SLRM, direktes 41 × 41-Mittel | 50 500 | 2,842 × 10⁻¹⁴ m | 136, 25 |
| Mittel, gleich gewichtet | 69 120 | 0 | überall |
| Mittel, Gewichte 0, 1, 0, 3 | 69 120 | 2,220 × 10⁻¹⁶ | 176, 4 |

Keine Überschreitungen der [Toleranzen](roadmap.md#6-referenzen-und-vorversuche-für-t21)
und keine Gültigkeitsunterschiede in den vollständigen Innenfenstern.
Bei GDAL wurde `1 + 254 × Intensität` gegen die Byte-Werte geprüft.
RVT-Py liefert beim Stapel nur 240 × 288 Zellen je Band. Der Vergleich
beginnt deshalb bei (1, 1) der Quelle. Terrain behält das ganze Grid
und lässt im strengen Modus den Rand ungültig. Für SLRM entfällt der
20 Zellen breite Rand im Vergleich. Lücken führen in Terrain zu NaN
statt zu einem Mittel aus einer kleineren Nachbarschaft.
Auf der 41 × 41-Ost-Rampe ergab die Standardschummerung am Westrand
NaN und mit `--compute-edges` wie im Inneren 0,81515581. Bei Radius 1 m
und einer isolierten Spitze von 9 m ergab SLRM 8 m, mit fehlendem
Westnachbarn NaN.

### Beispiele und Bilder

Die [vier Reliefrezepte](recipes/relief/relief.adoc) liefen unter Java 21
gegen die installierte Distribution. Alle sieben neuen und zwölf bisherigen
Java- und CLI-Dateipaare enthielten dieselben Werte. Bei (145, 121) ergaben
sich 0,389126 bei gleichen Gewichten und 0,234241 bei Gewichten 0, 1, 0, 3
sowie +0,739549 m für SLRM mit 10 m Radius. Die elf Abbildungen waren
im zweiten Lauf bytegleich. Der [lokale Handbuchbau](../README.md#handbuch)
mit Thoth Biblios `8412bec` enthielt alle elf Bilder, die Java-Beispiele,
Anker, Navigation und Suchindex.

## T2.2 – Archäologische Reliefdarstellungen

20. Dezember 2026, Arbeitsbaum auf `b42fe77`, macOS ARM64, Gradle 9.9.3,
Temurin 25.0.5, Java-Release 21. Die Snapshot-JARs von Raster und CRS
stimmen per SHA-256 mit den in T0 geprüften Dateien überein.
[Umfang und Abnahmekriterien](roadmap.md#t22--archäologische-reliefdarstellungen).

```sh
./gradlew --offline clean check installDist javadoc javadocJar docImages
shasum -a 256 docs/images/*/*.png > build/images.sha256
./gradlew --offline docImages --rerun-tasks
shasum -a 256 -c build/images.sha256
python3 src/test/reference/verify.py --relief
```

83 JUnit-Tests erfolgreich, davon 16 neu. Geprüft sind unter anderem
ein einzelnes Hindernis im Osten, invertierte Höhen, die vier Rauschstufen,
Halbwerte bei der Rundung, ungleiche Zellseiten, einseitiger Puffer bei
ungerader Richtungszahl, fehlende Höhe und interne Maske, Skalierung,
Fenster über der 256er-Naht, die VAT-Endpunkte, Farbstopps und Alpha.
Bei 100 % `general` genügt der kleinere Puffer. Schon bei 99 % muss auch
`flat` gültig sein. Ein vorhandenes Ziel blieb unverändert.

### Vergleich in Solothurn

Der [Referenzlauf](../src/test/reference/verify.py) verwendet GDAL 3.13.3,
NumPy und RVT-Py 2.2.1 auf dem [swissALTI3D-Ausschnitt](../examples/fixtures/README.md)
von ©swisstopo. Die Spalten nennen das Maximum des absoluten Fehlers und
die Quellposition (Spalte, Zeile). Die 10 bzw. 20 Randzellen pro Seite
blieben beim numerischen Vergleich ausgeschlossen. Die Gültigkeit der
Terrain-Ausgaben wurde über das ganze Raster geprüft.

| Vergleich | `general`, 59 940 Zellen | `flat`, 50 500 Zellen |
|---|---|---|
| SVF | 6,66 × 10⁻¹⁶ (246, 21) | 5,55 × 10⁻¹⁶ (76, 148) |
| ASVF, Stufe 1 | 5,55 × 10⁻¹⁶ (50, 14) | 6,66 × 10⁻¹⁶ (23, 217) |
| Positive Openness | 3,55 × 10⁻¹⁴° (157, 201) | 2,84 × 10⁻¹⁴° (178, 137) |
| Negative Openness | 2,84 × 10⁻¹⁴° (151, 57) | 2,84 × 10⁻¹⁴° (126, 30) |
| Hillshade | 8,83 × 10⁻⁸ (84, 130) | 8,30 × 10⁻⁸ (121, 188) |
| VAT mit 50 % Overlay | 5,55 × 10⁻¹⁶ (54, 10) | 1,67 × 10⁻¹⁵ (254, 88) |

Keine Toleranzüberschreitungen. Die Neigung wich in 69 120 Zellen
höchstens um 1,18 × 10⁻⁵° bei (163, 94) ab. Die Richtungen für ASVF
waren 315° in Terrain und 45° in RVT-Py wegen dessen gespiegelter
Ost-West-Achse. Die [Voruntersuchung](roadmap.md#7-voruntersuchung-und-referenzvergleich)
enthält die Gegenprobe und den unveränderten VAT-Lauf. Für die obige
Mischprobe wurden die geprüfte Neigung und Schummerung aus Terrain
mit den beiden RVT-Horizontgrössen kombiniert. Eine Kopie des Hintergrunds
erhält die vorgesehenen 50 % Overlay beim Aufruf von `blend_overlay`.
`combined` entsprach dem Mittel der beiden Einzelbilder in allen 50 500
Zellen exakt. Bei (145, 121) ergibt das 0,023061 gegenüber 0,025265 beim
unveränderten RVT-Lauf und 0,349596 beim Vorgänger.

Simple Red Relief stimmte bei 20 m Radius in allen 280 720 Bytes mit der
separaten NumPy-Interpolation aus Neigung und direktem 81 × 81-Mittel
überein. GDAL bestätigte die vier Farbrollen, das Grid und die fehlende
numerische NoData-Deklaration. Der Vergleich prüft das dokumentierte
Rezept mit einmaliger Rundung, keine Bildschirmdarstellung aus QGIS.

### Abweichungen zum Vorgänger

`terrainvis@1869a98` wie bei T2.1 über `RvtRenderer.renderTile` vor der
Byte-Umsetzung ausgewertet. Im gemeinsamen Innenfenster mit 50 500 Zellen
wurde jeweils das gleiche Höhenband verwendet. Die Tabelle nennt je Fall
die Anzahl der Differenzen über 10⁻⁶ bzw. 10⁻⁴° und das Maximum mit Position.

| Verfahren | 10 Zellen, Stufe 0 | 20 Zellen, Stufe 3 |
|---|---|---|
| SVF | 50 336, 0,098004 (138, 20) | 50 078, 0,018371 (152, 60) |
| ASVF, 315° | 50 335, 0,088338 (140, 22) | 50 091, 0,016617 (150, 25) |
| Positive Openness | 50 441, 8,038205° (138, 20) | 50 328, 1,199759° (152, 60) |
| Negative Openness | 50 454, 7,343196° (169, 192) | 50 285, 1,495338° (162, 89) |

Die alte Abtastung verwendete ganze Schritte und die nominale Strahllänge.
Terrain prüft Drittelschritte und verwendet die tatsächlichen Abstände
zu den Zellzentren. Bei VAT dreht sich zusätzlich die Neigungsskala um.
Für jedes der drei VAT-Bilder änderten sich alle 50 500 Werte um mehr
als 10⁻⁶, maximal um 0,75 bei (143, 33). Die frühere 9 × 9-Probe hat
für keines der beiden Presets vollständige Stützung.

### Beispiele und Handbuch

Alle 14 Java- und CLI-Dateipaare der [fünf neuen Rezepte](recipes/relief/archaeology.adoc)
lieferten unter Temurin 21.0.10 identische Werte und Geotransformationen.
Die sechs neuen Abbildungen zeigen keine Kachelnähte. Die steilen Flanken
erreichen bei `flat` in 4 088 Zellen Schwarz, bei `general` und `combined`
in je 987 Zellen. Am synthetischen Erdwall wechselt die betonte Seite
mit der ASVF-Richtung. Alle 17 PNGs waren bei der Wiederholung bytegleich.
Das [lokale Handbuch](../README.md#handbuch) wurde mit Thoth Biblios
`8412bec` aus dem Arbeitsbaum gebaut und auf Bilder, Navigation, Anker,
Java-Ausschnitte und Suchindex geprüft.

## T2.3 – Ambient Occlusion

[Verfahren, Parameter und Sollwerte](roadmap.md#t23--ambient-occlusion).
Lokaler Stand auf Basis von `08b53dc`. Am 20. Dezember 2026 auf Apple M5,
macOS 27.0.1 ARM64 mit Gradle 9.9.3 und Temurin 25.0.5 gebaut.
Die Bibliothek, die installierte CLI und die Beispiele liefen auch mit
Temurin 21.0.10. Abgleich der Aufrufe mit `raster-java@e70d7da`.

```sh
./gradlew --offline clean check installDist javadoc docImages
shasum -a 256 docs/images/*/*.png > build/images.sha256
./gradlew --offline docImages
shasum -a 256 -c build/images.sha256
```

97 JUnit-Tests ohne Fehler oder Auslassungen. Ein Aufruf mit
`--method horizon --rays 128` meldete den Konflikt auf stderr, lieferte
Exit-Code 1 und liess das vorhandene Ziel unverändert.

### Geometrie und Migration

- [ColumnsTest](../src/test/java/ch/so/agi/terrain/internal/ColumnsTest.java)
  verglich für 2 000 Strahlen den Rasterdurchlauf mit dem direkten Schnitt
  aller Säulen. Keine abweichenden Treffer, Zellen oder Normalen. Bei
  höchstens vier Gitterübertritten pro Achse lagen die Eintrittsdistanzen
  innerhalb von 16 ULP der vierfachen Zellbreite. Zusätzlich alle 32
  Horizontsteigungen auf einem Rechteckgitter einzeln verglichen.
- Die [9 × 9-Probe](roadmap.md#1-migration-und-befunde) mit
  `terrainvis@1869a98`, `TileProcessor` und `CpuBvh` unter Java 21 wiederholt
  (GeoTools 35.2 mit CRS-Platzhalter, ohne alte CLI). Bei Steigung 2
  trifft die alte BVH nur auf −100 m ein Hindernis. Mit 128 Strahlen
  liefert sie bei +100 m 0,9375 bzw. 0,9296875 je nach Fenster,
  bei −100 m 0,1328125 bzw. 0,125. Terrain liefert mit relativem
  Höhenursprung, festen Quellindizes und 4 m Radius in allen Fällen
  0,9375. Die Zählwerte für 1, 8, 15, 16, 17 und 31 Strahlen stimmen
  mit dem Detailplan überein.
- Mit 65 536 Strahlen sind 61 296 frei. Die Differenz zum analytischen
  Anteil 0,93528339 liegt unter zwei Strahlanteilen. Die Horizontnäherung
  mit 32 Sektoren ergibt 0,92142179 gegenüber früher 0,953125.
  Vier Sektormitten erfassen die nahe Wandfläche. Der alte Algorithmus
  verwendete andere Richtungen und Abstände. Bei der Häuserschlucht
  liefert ein zweifach reflektierter Pfad bei 60 % Reflexionsgrad 0,36.
  Bei einer dritten Kollision ohne weitere erlaubte Reflexion ergibt er 0.

### Solothurn und Laufzeit

[swissSURFACE3D Raster 2023](../examples/fixtures/README.md#surface-model)
(©swisstopo). Alle 70 180 Höhen stimmen mit der Quelldatei überein.
Der Radius von 10 m lässt 50 500 gültige Werte. Beide Verfahren liefern
in einem API-Fenster, in 71 × 53 grossen Teilfenstern und beim gekachelten
Schreiben dieselben Werte einschliesslich NaN. Zwischen den beiden
Standardverfahren unterscheiden sich 50 480 Zellen. Mittlerer absoluter
Abstand 0,007827, Maximum 0,057454 bei (123, 101).

Wiederholung des [Vorversuchs](roadmap.md#6-vorversuch-und-wahl-der-vorgaben)
mit der installierten Java-API, Fenster `120,100,48,48`. Die Zeiten enthalten
hier auch das Lesen aus dem geöffneten Reader und die Gültigkeitsprüfung.
Ein Thread, 128 MiB Heap, warmer Dateicache, je ein Aufwärmlauf und fünf
Wiederholungen mit identischen Ergebnissen. Absolute Differenzen gegenüber
8 192 Strahlen auf denselben 2 304 Zellen. Diese Stichprobe verwendet dieselbe
Geometrie und ist selbst eine Näherung.

| Methode | Anzahl | Mittel | P95 | Maximum (Spalte, Zeile) | Median in ms (Min.–Max.) |
|---|---:|---:|---:|---|---|
| Raytracing | 64 | 0,01307 | 0,03186 | 0,06506 (120, 144) | 13,09 (12,50–14,09) |
| Raytracing | 128 | 0,00742 | 0,01831 | 0,04102 (141, 131) | 21,17 (20,84–21,53) |
| Raytracing | 256 | 0,00441 | 0,01086 | 0,02100 (126, 102) | 37,31 (37,21–37,73) |
| Raytracing | 1 024 | 0,00149 | 0,00378 | 0,00708 (128, 122) | 134,41 (134,10–134,81) |
| Horizont | 16 | 0,01022 | 0,02911 | 0,07388 (120, 145) | 5,48 (5,43–5,56) |
| Horizont | 32 | 0,00477 | 0,01258 | 0,03438 (123, 101) | 7,50 (7,36–7,88) |
| Horizont | 64 | 0,00225 | 0,00616 | 0,01687 (121, 127) | 11,52 (11,16–11,55) |

Für den gesamten Ausschnitt von 290 × 242 Zellen eine separate JVM je
Verfahren unter denselben Bedingungen mit jeweils fünf neuen GeoTIFFs
nach einem Aufwärmlauf verwendet. Temporäre Zeitmessung in einer Kopie
von `Terrain` um die Eingabefenster und die Zellschleife. Die Restzeit
enthält Öffnen, Validierung, Vorbereitung und Schreiben. Die ausgegebenen
Dateien stimmen bytegenau mit denen des unveränderten JARs überein.
Bei zwei Ausgabekacheln wurden mit Puffer 79 860 Zellen eingelesen
(1,138 je Ausgabezelle). Mediane der einzelnen Phasen in Millisekunden.
Spitzenwert des gesamten Prozesses gemäss `/usr/bin/time -l`.

| Verfahren | Lesen | Berechnung | Rest inkl. Schreiben | Gesamt (Min.–Max.) | Ausgabezellen/s | Max. RSS |
|---|---:|---:|---:|---|---:|---:|
| 128 Strahlen | 2,14 | 432,82 | 13,66 | 448,62 (444,22–459,21) | 156 435 | 143,8 MiB |
| 32 Richtungen | 2,10 | 129,50 | 11,46 | 143,95 (143,02–144,19) | 487 531 | 142,3 MiB |

Diese Messungen betreffen nur den lokalen Ausschnitt ohne Reflexionen.
Parallelisierung und COG-Ausgabe folgen in T2.5.

### Handbuch

Die vier Java- und CLI-Dateipaare der [drei Rezepte](recipes/relief/ambient-occlusion.adoc)
waren unter Java 21 bytegleich. Beim zweiten Bildlauf stimmten alle 20
SHA-256-Prüfsummen überein. Das [lokale Handbuch](../README.md#handbuch)
mit Thoth Biblios `8412bec` gebaut und Bilder, Anker, Navigation, Java-Code
und Suchindex geprüft.

## T2.4 – Weitere Reliefverfahren

Am 20. Dezember 2026 auf Basis von `8e720ba` unter macOS 27.0.1 ARM64
(Apple M5). [Verfahren, Parameter und Migration](roadmap.md#t24--weitere-reliefverfahren)
mit `terrainvis@1869a98` und der CLI von `raster-java@cd952ab` abgeglichen.
Gradle 9.9.3 und Temurin 25.0.5 für den Build, Temurin 21.0.10 für die
installierte CLI und die Java-Beispiele.

```sh
./gradlew --offline clean check installDist javadoc docImages
./gradlew --offline docImages
python3 src/test/reference/verify.py --relief
```

137 JUnit-Tests ohne Fehler oder Auslassungen. Zusätzlich sechs
CLI-Varianten auf einem 301 × 129 grossen PixelIsPoint-Gitter mit
zwei Bändern, Halbmeterschritten, Offset 100 m und einer NoData-Zelle
an Spalte 256 geprüft. Band 1 stimmte mit der entsprechenden Einzelquelle
überein. Der Ausschnitt `145,58,120,13` war jeweils wertgleich mit dem
Vollbild, auch bei Schatten und Farbe.

### Licht und Schatten

Beim [alten Ostnachbarfall](roadmap.md#messungen-am-alten-rechenkern)
waren es je nach Fenster 0,4261251 oder 0,7915395. Die feste horizontale
Referenz ergibt jetzt immer 0,497327979594309. Ebene, Grube, geneigte
Fläche und eine Mauer zwischen den diffusen Richtungen sind JUnit-Fälle.

Für einen zusätzlichen Vergleich auf dem [Oberflächenmodell](../examples/fixtures/README.md#surface-model)
den Ausschnitt `115,91,61,61` bei 10 m, bedecktem Himmel und ohne
Schlagschatten verwendet. In Python die Richtungen mit NumPy in
Drittelzellschritten abgetastet. An jedem sechsten Punkt in beiden Achsen
die positive Projektion auf die Geländenormale mit SciPy `quad` über
die Himmelshöhe integriert. Bei 32 Richtungen betrug der grösste Fehler
an 121 Punkten 4,45 × 10⁻¹⁶. Die Tabelle vergleicht die Winkelstichprobe
mit 256 Richtungen im selben Fenster. Zeit für den Java-Aufruf im
Speicher als Median von fünf Läufen nach zwei Aufwärmläufen.

| Richtungen | Mittlerer Horizont, mittlerer / maximaler absoluter Fehler | Licht, mittlerer / maximaler absoluter Fehler | ms |
|---:|---:|---:|---:|
| 16 | 1,029° / 7,276° | 0,00950 / 0,09397 | 15,45 |
| 32 | 0,488° / 4,131° | 0,00455 / 0,04626 | 30,02 |
| 64 | 0,231° / 2,066° | 0,00209 / 0,02389 | 59,64 |

### Relief und Dominanz

Der [Referenzlauf](../src/test/reference/verify.py) auf dem Solothurner
Geländemodell lief unter Python 3.11.18 mit GDAL 3.12.3, NumPy 2.4.6,
SciPy 1.17.1, Matplotlib 3.10.8 und separat RVT-Py 2.2.1 und 2.2.3.
Für MSRM und Dominanz berücksichtigen 10⁻¹² die Summation und bilineare
Interpolation. Für MSTP erlauben 10⁻¹¹ die Fehlerverstärkung beim Teilen
durch die lokale Streuung. Die RVT-Mittelwerte um 450 m haben in Float32
eine Schrittweite von rund 0,00003052 m. Nach Division durch fünf
decken 0,000004 m die halbe Schrittweite ab. Keine Überschreitung.

| Vergleich | Zellen | Grösste absolute Abweichung (Spalte, Zeile) |
|---|---:|---|
| MSRM, direkte Mittelwerte | 46 080 | 5,78 × 10⁻¹⁵ m (113, 76) |
| MSRM, RVT-Py | 46 080 | 3,051 × 10⁻⁶ m (184, 60) |
| Dominanz, SciPy `map_coordinates` | 34 020 | 1,43 × 10⁻¹⁴ (122, 91) |
| MSTP lokal, NumPy-Zweipassrechnung | 10 660 | 1,98 × 10⁻¹² (104, 117) |
| MSTP mittel | 10 660 | 6,00 × 10⁻¹³ (103, 108) |
| MSTP grossräumig | 10 660 | 2,55 × 10⁻¹⁴ (90, 142) |

RVT-Py rundet die Dominanzproben auf Zellen. Die maximale Differenz
zur bilinearen Abtastung liegt bei 0,01266. Mit dem zusätzlichen
Nennerterm von 10⁻⁶ m in RVT-Py weichen die drei MSTP-Bänder um bis zu
0,0002491, 0,0000253 und 0,00000133 ab. Alle 280 720 RGBA-Bytes stimmen
mit der unabhängigen NumPy-Farbformel überein. Am Prüfpunkt (145, 121)
liefert Terrain RGB (122, 59, 35). Die RVT-Byteabbildung schneidet nach
Multiplikation mit 255,9999 ab und liefert (122, 59, 34).

**e4MSTP bleibt offen.** Unter Python 3.11 scheitert
`rvt.blend.e4mstp` in 2.2.3 weiterhin beim Zugriff auf `dem['mstp_1']`
in Zeile 1495. Den [separaten Versuch mit dem Kachelrezept](roadmap.md#8-vorversuche-und-externe-referenzen)
wiederholt. Alle Ausgangsebenen sind im gemeinsamen Innenbereich
von 130 × 82 Zellen gültig. Am Prüfpunkt liegen Neigung 51,7176°,
SVF 0,65337 und 0,74598, Openness 83,1421° und 78,8458° sowie Dominanz
2,26825 vor. Die gemeinsame SVF-Ebene ergibt 0 und die Kombination
aus Openness und Dominanz 0,82160. Das Rezept liefert RGB (90, 2, 3).
Über alle 31 980 Farbkanalwerte beträgt die mittlere absolute Differenz
zum RVT-MSTP 62,98 Stufen. Das ist ein anderes Produkt und kein
Abnahmewert für die MSTP-Farben.

### Laufzeit und Speicher

Zentrierte Summen und Quadratsummen über neu hinzukommende Zellen
gegen eine erste Version mit laufendem Mittel und Welford verglichen.
Die grösste Differenz in den acht Varianten betrug 2,20 × 10⁻¹⁴.
Im gemeinsamen JVM-Lauf sank der Median für MSRM mit Vorgaben von
468 auf 285 ms, für MSTP von 1 210 auf 863 ms. Beibehalten wurde die
einfachere Summe der Differenzen zur Mitte.

Für die Dateimessung je Verfahren eine separate JVM mit `-Xmx512m`,
zwei Aufwärmläufe und fünf Durchläufe je Variante mit warmem Dateicache.
Beide lokalen 0,5-m-Gitter haben 70 180 Ausgabezellen. Eine temporär
instrumentierte Kopie von `Terrain` erfasste Lesen und Zellschleife.
Der Rest enthält Vorbereitung, Öffnen und Schreiben. Die GeoTIFFs
waren mit der regulären Ausgabe bytegleich. Zeiten in ms, Mediane je
Spalte. RSS laut `/usr/bin/time -l` für beide Varianten je Prozess.

| Verfahren | Gelesene Zellen | Lesen | Rechnen | Rest | Gesamt (Min.–Max.) | Ausgabezellen/s | Max. RSS |
|---|---:|---:|---:|---:|---:|---:|---:|
| Sky 10 m | 79 860 | 2,39 | 406,85 | 13,78 | 423,28 (406,00–459,30) | 165 799 | 103,8 MiB |
| Sky 12 m | 81 796 | 1,99 | 396,85 | 11,06 | 409,79 (409,65–456,83) | 171 256 | 103,8 MiB |
| Dominanz 10…20 m | 70 180 | 1,43 | 24,67 | 9,81 | 36,03 (35,20–36,66) | 1 948 038 | 105,8 MiB |
| Dominanz 10…24 m | 70 180 | 1,32 | 27,55 | 8,22 | 37,24 (37,01–38,27) | 1 884 690 | 105,8 MiB |
| MSRM 1…20 m | 82 280 | 2,78 | 111,17 | 11,86 | 125,80 (123,56–128,27) | 557 866 | 104,7 MiB |
| MSRM 1…30 m | 70 180 | 1,25 | 163,90 | 10,03 | 175,23 (174,84–176,43) | 400 497 | 104,7 MiB |
| MSTP bis 40 m | 70 180 | 1,43 | 263,82 | 14,06 | 279,49 (278,89–279,69) | 251 104 | 151,9 MiB |
| MSTP breit 20…45 m in 5-m-Schritten | 70 180 | 1,30 | 217,36 | 11,99 | 230,71 (230,29–234,69) | 304 186 | 151,9 MiB |

Ein grösserer Radius verkleinert den gültigen Kern. Bei MSTP verbleiben
für 45 m noch 110 × 62 gültige Zellen. Vollständig ungültige Randkacheln
benötigen keinen Lesezugriff. Die Zeiten gelten nur für diese Ausschnitte.

### Handbuch

Alle 13 Java- und CLI-Ausgabepaare der [acht Rezepte](recipes/relief/scales.adoc)
waren bytegleich. Zwei Läufe von `docImages` lieferten für alle 28 PNGs
identische SHA-256-Werte. Die acht neuen Abbildungen visuell geprüft.
Das [lokale Handbuch](../README.md#handbuch) mit Thoth Biblios `8412bec`
gebaut und Bilder, Anker, Navigation, Beispiele und Suchindex geprüft.

## T2.5 – Raster-Integration, grosse Daten und Distribution

[Detailplan und Parametertabelle](roadmap.md#t25--raster-integration-grosse-daten-und-distribution).
Am 20. Dezember 2026 auf Basis von `9c85116` unter macOS 27.0.1 ARM64
(Apple M5). Gradle 9.9.3, Temurin 25.0.5, Release 21. Nach
`./gradlew --refresh-dependencies installDist` stimmen Raster-Hilfe,
API und Laufzeit-JARs mit den lokalen Nachbarprojekten überein.
Maven löste dieselben Dateien auf.

| Bibliothek | Revision | SHA-256 |
|---|---|---|
| raster-java | `cd952ab` | `3fa1d74243e3003e2e8167a0bb19db6d55ec454262dad21c5969b78e1539887f` |
| crs-java | `df66bd8` | `1a196a75e194fe64cec12c156415a84e959fa050d79bc38d50b377f694197d17` |

### Ergebnisse und Fehlerfälle

`./gradlew clean check installDist javadoc docImages distZip` lief mit
172 erfolgreichen Tests, ohne übersprungene Fälle und ohne Javadoc-Warnungen.
Die bisherigen `Path`-Aufrufe bleiben erhalten. Die 26 Schreibpfade
verwenden [TerrainOutput](../src/main/java/ch/so/agi/terrain/TerrainOutput.java).
Der synchrone Raster-Callback reicht für R10. Der aufrufende Thread liest das
gepufferte Fenster, die Rechenaufgaben teilen sich die Daten und schreiben
disjunkte Zeilen. Jede hat eigene Koordinaten und bei Occlusion eigene
Säulenhöhen. Kein Änderungsbedarf am Raster-Writer für diese Etappe.

- [TerrainOutputTest](../src/test/java/ch/so/agi/terrain/cli/TerrainOutputTest.java)
  verglich alle 23 Verfahren auf einem versetzten Fenster mit Hindernis
  und Lücke. Standarddatei, direktes COG mit zwei und temporär erzeugtes
  COG mit vier Arbeitern lieferten gleiche Basiswerte und Gültigkeit.
  Beide COGs waren bytegleich. Jede `nearest`-Stufe einzeln geprüft.
  Zusätzlich Band 1 mit Maske, Rohwert-NoData, Scale und Offset auf
  2 × 3 m, ungerade Ränder, ZSTD und `average` geprüft. Eine Kollision
  erst beim Mitteln von 0 und 45° mit dem Marker 22,5 bricht beide Wege ab.
  4096 Beleuchtungsrichtungen passen bei 16 × 16 in einen TIFF-Block,
  bei 256 × 256 überschreiten sie die Arraygrenze.
- Beim Export von 290 × 242 Zellen in 100er Kernen absichtlich ID 3
  blockiert. Nach Fortsetzung ab 3 blieb die leere ID 4 frei. ID 8 hatte
  90 × 42 Zellen. Alle ausgegebenen Werte, Lücken und Ursprünge stimmten.
  Ein separater MSTP-Lauf mit Alpha 255 und RGB 0 auf einer Rampe blieb
  erhalten. Die vollständig ungültige Exposition einer Ebene ergab eine
  vollständige Einzeldatei. Quellpfad, Symlink, Hardlink und konkurrierende
  Schreiber getestet. Nur einer von zwei Schreibern veröffentlichte das Ziel.
- Unterbrechung beim Raytracing, schreibgeschütztes Arbeitsverzeichnis und
  ein auf 16 KiB beschränktes Dateiwachstum (`RLIMIT_FSIZE`) führten zu
  Exit-Code 1. Keine unvollständigen Ziele oder temporären Dateien.
  Die Grössenbeschränkung simuliert den Abbruch beim Schreiben, der
  Datenträger wurde nicht gefüllt.
- [RangeInputTest](../src/test/java/ch/so/agi/terrain/cli/RangeInputTest.java)
  las ein lokales BigTIFF mit COG-Aufbau über HTTP. Die 65 × 51 Zellen
  ergaben lokal und remote bytegleiche COGs. Vollantwort 200, falscher
  Bereich, verkürzter Body, geänderter ETag auch im zweiten Basispass und
  Timeout wurden abgelehnt. Separat über Loopback-HTTPS mit eigenem
  Testzertifikat im temporären Java-Truststore den Ausschnitt
  `1111,340,67,57` aus swissALTI3D gelesen. 27 Teilabrufe (206) mit
  217 088 von 14 648 529 Byte. Das COG war bytegleich mit der lokalen Ausgabe.

### GDAL und Migration

GDAL 3.12.3, `validate_cloud_optimized_geotiff.validate(full_check=True)`
und NumPy prüften sechs COGs in EPSG:2056 ohne Validatorwarnungen oder
Fehler. Geometrie, Float64 bzw. UInt8, Einheiten, Gültigkeit und jede
Overview gelesen. Bei Neigung, Raytracing, Normalen, Vierfachschummerung
und Simple Red Relief entsprach `nearest` exakt der linken oberen Zelle,
einschliesslich Alpha. Getestet mit NONE, DEFLATE, LZW/Predictor 2 und
ZSTD/Predictor 3, darunter BigTIFF. Beim HTTPS-Beispiel mit `--nodata -9999`
die zwei `average`-Stufen unabhängig aus gültigen 2 × 2-Gruppen der vorigen
Stufe berechnet. Die Toleranz von 3 × 10⁻¹⁴ Grad deckt zwei Float64-ULP
bei 90° ab. Maxima 1,42 × 10⁻¹⁴ und 7,11 × 10⁻¹⁵ Grad. Keine Überschreitung.

`gdal.DEMProcessing` mit `slope`, `ZevenbergenThorne` und `scale=1` auf der
ganzen Originalkachel, danach Ausschnitt `500,300,1024,1024`. Alle
1 048 576 Terrain-Werte auf Float32 gerundet stimmten exakt mit GDAL
überein. Vor der Rundung maximal 0,000003814° bei Spalte 884, Zeile 439
im Ausschnitt.

Die Beispiele von `terrainvis@1869a98` mit lokalen Daten statt Platzhalter-URL
übertragen. Für die ersten vier Zeilen `dem` als `ElevationBand` und
`w` als Fenster `500,300,543,128` von swissSURFACE3D Raster verwendet.
In der CLI ergibt `--bounds 2607250,1228786,2607521.5,1228850` denselben
Ausschnitt. Alle Java-/CLI-Paare waren bytegleich.

| Früher | Java | CLI und Ergebnis |
|---|---|---|
| `occlusion exact` | `Relief.writeAmbientOcclusion(TerrainOutput.tileFiles(dir,512,512).withThreads(8), dem, w, 10, RaytracingOptions.DEFAULT)` | `terrain relief ambient-occlusion dsm.tif parts --radius 10 --rays 128 --threads 8 --tile-files 512,512`. Zwei Dateien. Die 10 m sind eine gewählte Reichweite. Der alte 25-m-Lesepuffer definiert sie nicht. |
| `occlusion horizon` | `Relief.writeAmbientOcclusion(dem, w, 50, HorizonOptions.DEFAULT, path)` | `terrain relief ambient-occlusion dsm.tif horizon.tif --method horizon --directions 32 --radius 50` |
| `rvt vat` | `Relief.writeVat(dem, w, VatPreset.COMBINED, path)` | `terrain relief vat dsm.tif vat.tif --preset combined` |
| `rvt mstp --output-data-type uint8` | `Relief.writeMstpColor(dem, w, MstpOptions.DEFAULT, Relief.MSTP_LIGHTNESS, path)` | `terrain relief mstp dsm.tif mstp.tif --color`. Die Skalen sind in Metern definiert. |
| `render align-grid` | `RasterOperations.align(source, grid, Resampling.MAX, catalog)` | `raster align fine.tif grid.tif out.tif max`. 4 × 4 Zellen mit Werten 1…16, 0,25 auf 0,5 m. Ergebnis 6, 8, 14, 16. Bei 0,5 m Ostversatz 8, NoData, 16, NoData. |
| `render compose` A–C | Kein allgemeiner Stil- oder Mischbefehl in Terrain Java | Farbverläufe, Vegetations- und Gebäudestile bleiben in terrainvis. Eine entsprechende Erweiterung von Raster Java ist separat zu beauftragen. |

Die Zahlenvergleiche mit den früheren Rechenkernen stehen in T0–T2.4.
Die alte GeoTools-CLI wurde in T2.5 nicht erneut ausgeführt.

### Laufzeit, I/O und Speicher

Die [beiden Originalkacheln](../examples/fixtures/README.md) mit den dort
verzeichneten SHA-256-Werten, jeweils 0,5 m und lokaler warmer Dateicache.
Temurin 21.0.10, `-Xmx256m`. Neigung im obigen 1024er Fenster und
Raytracing im Fenster `500,300,512,384` mit 10 m, 128 Strahlen und ohne
Reflexion. Jeweils `--cog --tile 128,128 --overview nearest`, DEFLATE
ohne Prädiktion. Je Variante ein Prozess, zwei Aufwärmläufe, fünf Messungen
und ein separater JFR-Durchgang. Zeit vom Öffnen bis zum Schliessen
einschliesslich Aufräumen. Eine temporär instrumentierte Kopie von `Terrain`
mass die Lesezugriffe und Zellschleifen. Der Rest umfasst Schreiben,
Kodierung, Vorbereitung und gegebenenfalls Umpacken. Alle Dateien waren
je Verfahren bytegleich mit der regulären CLI.

Mediane in ms, Streuung als Minimum und Maximum. CPU laut `ProcessHandle`.
RSS in MiB laut `/usr/bin/time -l` für den ganzen Prozess einschliesslich JFR.

| Verfahren | Ablage | Arbeiter | Lesen | Rechnen | Rest | Gesamt (Min.–Max.) | CPU | Zellen/s | RSS |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Neigung | direkt | 1 | 73,5 | 38,4 | 179,8 | 292,3 (287–300) | 307 | 3 587 021 | 234,9 |
| Neigung | direkt | 4 | 73,0 | 16,2 | 191,3 | 280,3 (275–287) | 353 | 3 740 479 | 236,0 |
| Neigung | BigTIFF | 1 | 34,5 | 19,0 | 190,7 | 244,5 (242–251) | 252 | 4 288 216 | 239,5 |
| Neigung | BigTIFF | 4 | 35,6 | 9,5 | 189,5 | 234,0 (234–239) | 272 | 4 480 539 | 237,6 |
| Raytracing | direkt | 1 | 139,6 | 3476,8 | 56,9 | 3673,3 (3491–3857) | 3688 | 53 523 | 229,5 |
| Raytracing | direkt | 4 | 159,4 | 1037,0 | 65,7 | 1264,3 (1218–1297) | 4296 | 155 509 | 236,5 |
| Raytracing | BigTIFF | 1 | 68,5 | 1666,9 | 57,4 | 1793,3 (1775–1833) | 1811 | 109 634 | 237,6 |
| Raytracing | BigTIFF | 4 | 79,6 | 576,7 | 65,0 | 720,5 (657–746) | 2313 | 272 885 | 237,9 |

Jeweils ein gepuffertes Eingabefenster gleichzeitig. Im separaten
CLI-Lauf mit vier Arbeitern bis zu 33 Prozess-Threads einschliesslich JVM
(`ps -M`). JFR `FileRead` und `FileWrite` zählen logische TIFF- und
Temporärdatei-Bytes, keine physischen SSD-Zugriffe. HTTP-Bytes hier 0.
Zusatzplatz ist das beobachtete Maximum der Dateigrössen von
Übersichten und optionaler Basis neben der entstehenden Zieldatei.

| Verfahren | Ablage | Gelesene Zellen je Ausgabezelle | Lesen (Byte) | Schreiben (Byte) | Zusatzplatz (Byte) | Ergebnis (Byte) |
|---|---|---:|---:|---:|---:|---:|
| Neigung | direkt | 2,063 | 24 983 493 | 10 174 501 | 2 063 488 | 8 110 990 |
| Neigung | BigTIFF | 1,032 | 30 253 613 | 18 564 768 | 10 453 760 | 8 110 990 |
| Raytracing | direkt | 3,445 | 28 184 869 | 398 162 | 81 164 | 316 978 |
| Raytracing | BigTIFF | 1,723 | 17 272 207 | 1 971 860 | 1 654 868 | 316 978 |

Bei Neigung wächst der Schreibaufwand mit der Zwischenablage. Bei
Raytracing spart sie einen vollständigen Rechendurchgang. Der Standard
bleibt direkt und seriell. Die Messungen sind keine allgemeine Prognose.

Mit `-Xmx128m` zwei unkomprimierte Float32-Ostrampen blockweise erzeugt
und `writeSlope` auf der ganzen Fläche ausgeführt. In den Zeilen 0, 1,
255, 256, 511 und den letzten zwei Zeilen jede Zelle geprüft. Innen
exakt 45°, am Rand NaN. Bei 8193 × 8195 Zellen (285 483 828 Byte) betrug
der Spitzen-RSS 157,2 MiB, bei 12289 × 12291 (629 427 252 Byte) 157,8 MiB.

### Distribution und Handbuch

`./gradlew publishMavenJavaPublicationToMavenLocal -Dmaven.repo.local="$repo"`
mit isoliertem Verzeichnis. JAR mit Lizenz, Quellen, Javadoc, POM, Modul
und `bindist` geprüft. Das ZIP war bytegleich mit `distZip`. Ein separates
Java-21-Projekt mit `ch.so.agi:terrain-java:0.1.0-SNAPSHOT` als einziger
direkter Abhängigkeit mit Maven kompiliert, auch offline nach dem ersten
Bezug. Installierte CLI und in einen Pfad mit Leerzeichen entpackte CLI
ausserhalb des Quellbaums ausgeführt. Hilfe, Neigung, COG mit Mittelwerten
und ungültige Blockgrösse geprüft. Beide COGs stimmten bytegenau mit dem
Maven-Verbraucher überein. Geprüft wurde das Unix-Startskript unter macOS.
Kein externer Upload und kein Native Image.

17 Java-/CLI-Dateipaare aus den Rezepten für
[Gelände](recipes/morphometry/local-terrain.adoc) und
[Occlusion](recipes/relief/ambient-occlusion.adoc) waren bytegleich.
Zwei Läufe von `./gradlew docImages` ergaben identische SHA-256-Werte
für alle 29 PNGs. [Neue Abbildung](images/relief/cog.png) visuell geprüft.
Thoth Biblios `8412bec` baute das [Handbuch](../README.md#handbuch) aus
dem Arbeitsbaum. Alle 29 Bilder und internen Sprungziele vorhanden, keine
doppelten IDs. Ausgabeoptionen in Navigation und Suchindex geprüft.

## T3.1 – Geländeveränderung, Abtrag und Auftrag

[Detailplan](roadmap.md#t31--geländeveränderung-abtrag-und-auftrag) und
[Java-API](../src/main/java/ch/so/agi/terrain/change/Change.java).
Abnahme am 20. Dezember 2026 auf Basis von `de212ff` unter macOS 27.0.1
ARM64 (Apple M5), Gradle 9.9.3 und Temurin 25.0.5 mit Release 21.
Die SHA-256-Werte der beiden Laufzeitabhängigkeiten stimmen mit T2.5
überein (`raster-java@cd952ab`, `crs-java@df66bd8`).

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
```

184 Tests erfolgreich, keine übersprungen, keine Javadoc-Warnungen.
[ChangeTest](../src/test/java/ch/so/agi/terrain/change/ChangeTest.java)
prüft unter anderem benachbarte Float64-Werte an der Schwelle,
vertauschte Epochen, Höhenbezug, Punktgitter, eine ULP Lageversatz und
Summation über ungerade Blockgrenzen. Die Beiträge `[2^54, 1, −2^54]`
ergeben netto 1 m³. Der Vergleich mit der exakten Summe gerundeter
Einzelbeiträge blieb innerhalb der vorgegebenen zwei ULP.

[ChangeCliTest](../src/test/java/ch/so/agi/terrain/cli/ChangeCliTest.java)
prüft getrennte Bänder, Masken, Scale, Offset, NoData, Parameter,
Fenster, Quellschutz und Kacheldateien. Direkte und temporäre COGs mit
einem bzw. vier Arbeitern waren für `nearest` und `average` jeweils
bytegleich. [RangeInputTest](../src/test/java/ch/so/agi/terrain/cli/RangeInputTest.java)
prüft eine und zwei HTTP-Quellen. Bei geänderter zweiter Quelle blieb
stdout leer. Ein bestehendes Ziel blieb auch bei einem externen Aufruf
unverändert (Exit-Code 1).

### Zahlen und Referenzen

Die [beiden Rezepte](recipes/change/earthworks.adoc) mit Temurin 21.0.10
gegen das installierte JAR und die CLI ausgeführt. Die jeweiligen TIFFs
waren bytegleich. Gegenprobe mit `raster calc ref.tif 'N - A' A=alt.tif N=neu.tif`,
erneut gelesen mit GDAL 3.13.3 und NumPy 2.5.3. In beiden Fällen 0
abweichende Zellen, identische Gültigkeit, maximaler Fehler 0 m.
Das Original von Solothurn ist swissALTI3D (©swisstopo). Die zweite
Aufnahme ist eine Simulation.

| Beispiel | gültig / fehlend | Abtrag, Auftrag, netto in m³ bei 0 m | bei 0,5 m |
|---|---:|---:|---:|
| Vier Zellen | 3 / 1 | 4, 9, +5 | 4, 8, +4 |
| Solothurn | 69 780 / 400 | 1600, 3500, +1900 | 1600, 3200, +1600 |

Zusätzlich mit GDAL geschriebene Mehrbanddateien gemäss Vorversuch
mit `--old-band 1` und `raster calc` mit expliziter Formel
`(N[0] * 0.5 + 20) - (A[1] * 0.5 + 10)` verglichen. Alle vier Werte
einschliesslich NoData stimmen exakt überein. Bei einem Einzelband
mit vertikalem CRS schrieb GDAL die Skalierung 0,5 und den Offset 20
allein in die GeoTIFF-Z-Abbildung. Die anfängliche Rechnung mit den
Bandvorgaben lieferte dadurch 250 m³ Auftrag. T3.1 weist diesen
mehrdeutigen Fall jetzt vor der Rechnung zurück. Gegenprobe mit
derselben Datei ergab Exit-Code 1 und leeres stdout. Bei expliziter
Bandskalierung ergeben sich die korrekten 9 m³. T0–T2.5 bleiben
bei ihrer bisherigen Interpretation der Bandmetadaten.

`python3 src/test/reference/verify.py` lief mit GDAL 3.13.3,
`python3 src/test/reference/verify.py --relief` mit GDAL 3.12.3 und
RVT-Py 2.2.3. Der erste RVT-Lauf scheiterte am Import von `get_cmap`
unter Matplotlib 3.11.2. Mit der bereits vorhandenen Version 3.10.8
aus der T2.4-Prüfung bestand der gesamte Vergleich.

### Speicher und Laufzeit

Lokales Java-21-Messprogramm mit `-Xmx128m`. Zwei unkomprimierte
Float64-TIFFs von je 136 bzw. 272 MiB plus Header, EPSG 2056 und 5728,
1 m² pro Zelle, konstante Höhen 100 und 102 m. Eine 3 × 3-Lücke um
(256, 256) kreuzt vier Blöcke. Bilanz und Standard-GeoTIFF mit einem
Arbeiter, je Prozess ein Warmlauf und drei Messungen mit warmem
Dateicache. Zeit ab Öffnen bis Schliessen der Quellen. Jede Ausgabe
ausserhalb der Zeitmessung vollständig geprüft. Spitzen-RSS mit
`/usr/bin/time -l` für den gesamten Prozess einschliesslich Nachprüfung.

| Gitter | Vorgang | Median (Min.–Max.) in ms | Mio. Zellen/s | Spitzen-RSS in MiB |
|---|---|---:|---:|---:|
| 4352 × 4096 | Bilanz | 117,61 (117,47–140,41) | 151,6 | 91,7 |
| 4352 × 4096 | Datei | 499,26 (492,37–499,92) | 35,7 | 102,6 |
| 8704 × 4096 | Bilanz | 258,01 (253,82–280,48) | 138,2 | 96,4 |
| 8704 × 4096 | Datei | 1010,60 (1002,03–1013,58) | 35,3 | 102,3 |

Ein separater Zähler an `Elevation.read` ergab je Lauf und Quelle
272 bzw. 544 Fenster zu 256 × 256 Zellen. Das entspricht exakt
17 825 792 bzw. 35 651 584 Eingabezellen ohne Randpuffer. Pro Block
bleiben zwei Eingabefenster und ein Ergebnisfenster in der Rechnung.
Gemessen wurden logische Bandabrufe, keine physischen Datenträgerzugriffe.

### Handbuch

Thoth Biblios Build 55 mit `--use-local-working-tree` wie im
[README](../README.md#handbuch). Alle 326 lokalen Ankerverweise
lösen auf. Die sechs neuen Kapitel- und Rezeptanker stehen in der
Navigation. Alle 31 PNGs waren bei wiederholter Erzeugung und in
der gerenderten Seite bytegleich. Beide neuen Bilder visuell geprüft.

| Datei | SHA-256 |
|---|---|
| `delta.tif` | `21ffac424c2579fe8b3f32c0d704f567aa60e84ffe6ee6c00d7b6d3f05397e83` |
| `earthworks.tif` | `82018607680b0a602fe619cd30109bd4a14e9583f5b8f57c615462be268ce9a6` |
| `change/delta.png` | `758e17a55b401d348d6f908de283e1506d665916ecf7c92f0a63cf26a1a66824` |
| `change/earthworks.png` | `bce8d5d3036fd20ae54314dbe8401739fc8b8e1077455331149d1ca2bfcf54f6` |

## T3.2 – Vermessung

[Detailplan](roadmap.md#t32--vermessung), [Java-API](../src/main/java/ch/so/agi/terrain/measurement/Measurement.java)
und [Beispiele](recipes/measurement/survey.adoc). Basis `a6b5807` am
20. Dezember 2026, macOS 27.0.1 ARM64 (Apple M5), Gradle 9.9.3 und
Temurin 25.0.5 mit Release 21. Beide Abhängigkeits-JARs sind laut
SHA-256 identisch mit T2.5. Der lokale Stand von Raster Java
`ba8ecb9` ergänzt seit `cd952ab` nur die Handbuchnavigation.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline check docImages
```

198 Tests erfolgreich, keine übersprungen, keine Javadoc-Warnungen.
Die zusätzlichen Fälle prüfen unter anderem die Stationierung am Knick,
positive Interpolationsgewichte, Band 1 mit Scale und Offset, Masken,
NoData −99, −9999 und NaN, beide Pixelkonventionen, Höhenbezug,
Ausschnitte und HTTP-Abbruch ohne Teilausgabe. Auf der Rampe mit 258 × 18
Stützpunkten stimmen alle Linien und Punktfolgen bei Rechenblöcken von
1, 7 und 256 sowie TIFF-Kacheln von 32 und 64 Pixeln überein.
Ein fehlender Stützpunkt an der Vierblockgrenze lässt von 66 049 m²
genau 66 045 m² gültig. Die Rampe mit 10 × 10 m Grundriss ergibt
141,4213562373095 m² und über der 5-m-Ebene 125 m³.

### Gegenproben

Temurin 21.0.10 mit installiertem JAR und CLI. `Survey.java` und alle
Befehle aus den Rezepten ausgeführt. Vollständiger Vergleich für
[Solothurn](../examples/fixtures/README.md), SHA-256
`9bb8459a28eefa01d4ccaa105d389433fef634da416c69495303e034940e1569`.
Die vier Berichts- bzw. CSV-Ausgaben, einschliesslich beider
Interpolationen, stimmen mit den Java-Werten überein. Ganzes Raster,
`--window` und `--bounds` liefern für die drei flächenbezogenen Verfahren
identische Ausgaben. Ein ungültiger Aufruf pro Befehl ergab Exit 1 und
leeres stdout.

Unabhängige Rechnung mit GDAL 3.13.3 und NumPy 2.5.3 nach Abschnitt 7
des Detailplans. Alle 29 Stationen je Methode stimmen exakt überein.
Bei 70 m sind es bilinear 451,3101577758789 m und mit der enthaltenden
Zelle 451,14849853515625 m (`raster sample-world` gibt 451,1485 aus).
Die Horizontalfläche beträgt 17 412,25 m², die Oberfläche
19 221,11676763081 m² und das Volumen oberhalb 446 m LN02
34 443,12937123786 m³. Die Differenzen zur unabhängigen Rechnung über
Steigungen und ähnliche Dreiecke sind null.

Alle 15 624 ungerichteten Segmente der 100 Linien zwischen 440 und
454 m bei 2 m Intervall stimmen einschliesslich beider Endpunkte exakt
mit dem ungekachelten Vergleich überein. Bei 446 m entstehen 2507
Segmente, vier Pfade und 14 reine Ringe. Der Knoten bei
(2607595,75 / 1228817,75) hat Grad vier. Bei 450 m sind es 1809 Segmente,
zwei Pfade und zwei Ringe. Vier einzelne Berührungen bei 446 m entfallen.

Die bestehenden Vergleiche `python3 src/test/reference/verify.py`
(GDAL 3.13.3) und `python3 src/test/reference/verify.py --relief`
(GDAL 3.12.3, RVT-Py 2.2.3, Umgebung aus T3.1) bestanden.

### Speicher und Laufzeit

Temurin 21, `-Xmx128m`, serielle Berechnung. Lokale unkomprimierte
Float64-BigTIFFs mit 136 und 272 MiB Nutzdaten, 256er-Kacheln,
EPSG 2056 und 5728. 1-m-Gitter mit z = Spaltenindex in Metern.
Profil zwischen dem ersten und letzten Zentrum mit 1 m Abstand, Volumen
über 0 m, Höhenlinien alle 2048 m. Je Verfahren ein Prozess mit einem
Warmlauf und drei Messungen bei warmem Dateicache. Zeit für den API-Aufruf
ab offener Quelle einschliesslich Lesen und Auswertung des Ergebnisses,
ohne CSV-Ausgabe. Spitzen-RSS des Prozesses mit `/usr/bin/time -l`.
Logische Bandabrufe separat in einer temporären Kopie von `Elevation.read`
gezählt. Die Zahl der gelesenen Werte schliesst Überlappungen ein.

| Breite × 4096 | Verfahren | Fenster | Gelesene Werte | Ergebnis | Median (Min.–Max.) ms | RSS MiB |
|---|---|---:|---:|---|---:|---:|
| 4352 | Profil | 32 | 2 112 798 | 5976 Stationen | 10,5 (10,0–13,5) | 91,3 |
| 8704 | Profil | 49 | 3 235 374 | 9620 Stationen | 15,9 (15,1–18,0) | 91,9 |
| 4352 | Oberfläche | 272 | 17 956 848 | 25 197 530,94 m² | 355,7 (353,4–358,8) | 98,2 |
| 8704 | Oberfläche | 544 | 35 917 807 | 50 400 853,09 m² | 743,8 (713,8–758,3) | 96,6 |
| 4352 | Volumen | 272 | 17 956 848 | 38 761 634 047,5 m³ | 204,2 (203,4–204,3) | 93,7 |
| 8704 | Volumen | 544 | 35 917 807 | 155 082 172 927,5 m³ | 395,0 (393,0–396,4) | 96,8 |
| 4352 | Höhenlinien | 272 | 17 956 848 | 2 Linien, 8190 Segmente | 155,7 (154,7–156,3) | 101,3 |
| 8704 | Höhenlinien | 544 | 35 917 807 | 4 Linien, 16 380 Segmente | 308,6 (304,3–310,9) | 104,3 |

Für Oberfläche und Volumen bleiben jeweils nur ein Stützfenster und
die Summen in der Rechnung. Der Durchsatz beträgt rund 48–50 bzw.
87–90 Mio. Rechtecke/s. Profile halten zusätzlich die Stationen,
Höhenlinien den Graphen und die Ergebnislisten. Die Grössenprüfung
reserviert von der halben Heapgrenze 2 MiB für die Stützfenster und
rechnet mit 80 Byte je Station bzw. 1024 Byte je Segment. Das sind
konservative Schätzungen. Das Schachbrett 512 × 512 mit Höhen 0 und
1 m und Intervall 0,05 m brach beim Einfügen kontrolliert mit dem
Hinweis auf `--interval` und `--bounds` ab (84,9 MiB RSS).
Gezielte Interrupts in einer separaten Testkopie lösten zwischen
Blöcken, während der Stationierung, im Niveaudurchlauf und beim
Verbinden der Linien jeweils eine `InterruptedIOException` aus.

### Handbuch

Thoth Biblios Build 55 aus dem Arbeitsbaum gemäss [README](../README.md#handbuch).
Alle 359 internen Verweise sind auflösbar. Die vier Befehle und die
vier Rezepte erscheinen unter je einem eigenen Gruppenanker.
Zwei bebilderte Beispiele je Verfahren. Alle 36 PNGs sind über
wiederholte Läufe und im gerenderten Handbuch bytegleich.
Die fünf neuen Abbildungen wurden zusätzlich visuell geprüft.

## T4 – Sichtbarkeit

[Umfang und Parameter](roadmap.md#t4--sichtbarkeit), 21. Dezember 2026,
Basis `461e888`. Auf macOS ARM64 mit Gradle 9.9.3, Temurin 25.0.5 und
Release 21 geprüft. Installierte CLI und [Lookout.java](../examples/visibility/Lookout.java)
mit Temurin 21.0.10 ausgeführt. Keine neue Laufzeitabhängigkeit.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

211 JUnit-Tests erfolgreich, keine übersprungen. Die vier Verfahren
verwenden dieselbe bilineare Oberfläche wie das Profil. Der Durchlauf
prüft auch Extremwerte zwischen Zentren. Bei Verbindungen von Zentrum
zu Zentrum bleiben die Nenner der Schnittpunkte bis zur Subtraktion
erhalten. Das verhindert künstliche Hindernisse auf der geneigten
Testebene. Die Klassifikation verwendet keine Höhentoleranz.

Geprüft sind unter anderem Grat, Tangente, Sattel, schräge Eckdurchgänge,
rechteckige Zellen, echter Rand, Lücken hinter Hindernissen, Krümmung,
variierende Augenhöhen und Standortreihenfolge. Band 1 mit Scale und
Offset, Maske, NoData, beide Pixelkonventionen, Bounds und Fenster,
16er-, 64er- und 256er-Blöcke, TIFF, direkte und temporär erzeugte COGs,
Teilbilder und Start-ID. Die Kontrolle liest die Ausgaben erneut.
Ungültige Aufrufe der installierten CLI liefern Exit-Code 1 und leeres
stdout. Eine vorhandene Datei blieb bytegleich. Bei geänderter HTTP-Quelle
blieben Berichte leer und es entstand kein Viewshed. Ein Interrupt
bricht die Berechnung ab.

### Realdaten und Gegenrechnung

Die beiden [lokalen Eingaben](../examples/fixtures/README.md) von
©swisstopo, Standorte, Prüffenster, SHA-256 und Klassenhäufigkeiten
stehen in der [Roadmap](roadmap.md#t4--sichtbarkeit).
[`verify.py`](../src/test/reference/verify.py) bildet für jeden Strahl
alle Schnittpunkte und Mittelpunkte auf einem gemeinsamen Nenner.
Die Höhen dieser beiden Float32-Ausschnitte und die Augenhöhe sind
in Einheiten von 1/655360 m exakt darstellbar. Das Skript prüft das
vorher und vergleicht die quadratischen Maxima ganzzahlig.
Alle sechs Raster mit je 6561 Werten stimmen zellweise überein.
GDAL 3.13.3 mit NumPy 2.5.3 sowie der getrennte Lauf mit GDAL 3.12.3
und RVT-Py 2.2.3 bestanden auch die bisherigen Referenzprüfungen.

Am Ziel 5 m östlich von A ist die Sicht auf dem DTM frei und auf dem
DOM verdeckt. Alle acht Hauptachsen-Horizonte stimmen mit der separaten
Rechnung über die 40 Stützen je Richtung überein. Grösste Winkeldifferenz
unter 7 × 10⁻¹⁴ Grad bei 90° im DTM, alle Distanzen exakt. Die westliche
DOM-Distanz im Plan war falsch übertragen. Das Maximum liegt 12 m westlich.

### Vergleich mit GRASS GIS 8.6.0

Temporäres Projekt EPSG 2056, Bessel, Meter, Standort A im Zellzentrum.
Je Eingabe `r.in.gdal -o`, `g.region raster=dem`, dann `r.viewshed`
gemäss Roadmap und Export mit `r.out.gdal`. Die volle Region bleibt
während der Berechnung erhalten. Nur Ziele innerhalb der Reichweite
gehen in den Vergleich ein. Alle dort benötigten Höhen sind gültig.

- Grat auf 41 × 41 Zellen à 1 m, Nullfläche mit 10 m in Spalte 30.
  Auge 1,7 m, Ziel 0 m, Radius 20 m, wie bei den beiden Solothurner
  Rastern mit 290 × 242 Zellen à 0,5 m. Dort das Ergebnis auf das
  81 × 81 Fenster beschränkt.
- Ebene auf 321 × 321 Zellen à 50 m, Auge und Ziel je 1 m, Radius
  8000 m. Für `-bc` und `-bcr` R = 6377397,155 m, bei `-bcr` k = 0,13.

Spaltenpaare geben zuerst Terrain, dann GRASS an. 0 bedeutet verdeckt,
1 sichtbar. Die Achsen durch den Beobachter stimmen überall überein.

| Fall | 0/0 | 0/1 | 1/0 | 1/1 |
|---|---:|---:|---:|---:|
| Grat −b | 230 | 0 | 0 | 1027 |
| Ebene −b | 0 | 0 | 0 | 80381 |
| Ebene −bc | 16280 | 24 | 0 | 64077 |
| Ebene −bcr | 6664 | 16 | 0 | 73701 |
| DTM −b | 1186 | 16 | 0 | 2873 |
| DOM −b | 2045 | 36 | 4 | 1990 |

Auf der Ebene betreffen die Unterschiede alle Vorzeichen und
Achsentausch der Offsets (23,141), (33,139), (57,131) bzw. mit
Refraktion (7,153), (43,147) ab (160,160). Der maximale Überstand
`(1−k) D²/(8R) − 1` beträgt dort 0,114129 bzw. 0,038667 mm.
Die kontinuierliche Rechnung klassiert alle als verdeckt.

Abweichende Solothurner Ziele in Quellspalte/Zeile ab 0.

- DTM 0/1 — 109/82, 107/83, 108/84, 131/98, 131/104, 141/130,
  103/131, 103/133, 104/136, 101/137, 102/138, 106/143, 138/144,
  145/145, 137/148, 144/148.
- DOM 0/1 — 117/83, 102/85, 100/86, 119/86, 122/87, 125/101,
  126/101, 129/101, 125/102, 130/102, 132/103, 129/104, 132/104,
  126/105, 127/106, 136/109, 133/116, 137/118, 135/119, 136/119,
  126/123, 131/124, 131/127, 129/128, 130/128, 100/129, 101/129,
  103/131, 128/135, 104/136, 103/142, 107/146, 108/147, 107/149,
  131/153, 118/155.
- DOM 1/0 — 139/103, 135/107, 124/132, 127/142.

Zusätzliche Bruchrechnung für diese 56 Strahlen. Bei 109/82 im DTM
ragt das Gelände nach 19,6738 m um 0,993 mm über die Gerade, bei 117/83
im DOM nach 18,4746 m um 16,43 mm. Der kleinste positive Überstand
beträgt 1,023 µm, der grösste 4,4753 m. Bei den vier umgekehrten Fällen
sind alle inneren Maxima und Abschnittsgrenzen unter der Sichtlinie.
Bei 139/103 liegt der höchste dieser Kandidaten 88,2 mm darunter.
Die Bruchrechnung bestätigt alle Java-Entscheidungen für das vereinbarte
Modell. Die genaue interne Ursache jeder Abweichung in GRASS bleibt offen.

### Speicher und Laufzeit

Apple M5, Java 21, `-Xmx128m`, lokale Float64-Quelle 4352 × 4096 mit
1 m Schritt, DEFLATE, 256er-Blöcke. Westlich von Spalte 2200 Höhe 0,
östlich ab 2200 Höhe `5 sin(0,12 x) + 12 cos(0,08 y)` mit Spalte x und
Zeile y. Standorte (1024,2048) oder (3072,2048), zweiter Standort
32 Zellen östlich. Ausgabe über die umschliessenden Quadrate als ein
unkomprimierter BigTIFF-Block mit 1024er-Kantenlänge. Alle Ergebnisse
stimmen beim erneuten Lesen mit der seriellen Speicherrechnung überein.

Je Standort und Lauf ein gemeinsames Lesefenster, auch bei vier
Arbeitern. Je Radius ergeben sich folgende Zahlen, bei zwei Standorten
jeweils das Doppelte. Für beide von null verschiedenen Indexdifferenzen
ist die Abschnittszahl die Summe der Beträge abzüglich ihres ggT.
Auf den Achsen zählt jeder Schritt.

| Radius (Zellen) | Gelesene Werte | Ziele im Kreis | Abschnitte |
|---:|---:|---:|---:|
| 64 | 16641 | 12853 | 665580 |
| 128 | 66049 | 51433 | 5434676 |
| 256 | 263169 | 205861 | 44036268 |

Ein Warmlauf, dann Median aus drei Läufen in einer temporär
instrumentierten Kopie. Zeiten in ms für Berechnung einschliesslich
Lesen / restliche Dateiausgabe einschliesslich Poolaufbau und Abschluss.
Durchsatz in tausend Zielen pro Sekunde für einen / vier Arbeiter.
Bei kurzen Läufen war die Streuung gross, etwa 5,36 bis 80,11 ms
bei 64 m auf der Ebene mit einem Standort und vier Arbeitern.

| Radius | Oberfläche | Standorte | 1 Arbeiter | 4 Arbeiter | Durchsatz |
|---:|---|---:|---:|---:|---:|
| 64 | eben | 1 | 26,19 / 2,17 | 5,85 / 2,76 | 490,8 / 2197,1 |
| 64 | eben | 2 | 28,36 / 2,28 | 9,26 / 2,18 | 906,4 / 2776,0 |
| 64 | bewegt | 1 | 21,70 / 1,75 | 11,51 / 1,77 | 592,3 / 1116,7 |
| 64 | bewegt | 2 | 42,78 / 2,44 | 22,94 / 2,02 | 600,9 / 1120,6 |
| 128 | eben | 1 | 104,66 / 2,20 | 30,39 / 2,30 | 491,4 / 1692,4 |
| 128 | eben | 2 | 194,09 / 1,99 | 60,90 / 4,44 | 530,0 / 1689,1 |
| 128 | bewegt | 1 | 116,57 / 2,05 | 38,64 / 1,91 | 441,2 / 1331,1 |
| 128 | bewegt | 2 | 216,47 / 4,50 | 77,06 / 2,18 | 475,2 / 1334,9 |
| 256 | eben | 1 | 780,02 / 2,33 | 251,32 / 2,41 | 263,9 / 819,1 |
| 256 | eben | 2 | 1560,62 / 2,18 | 638,23 / 2,40 | 263,8 / 645,1 |
| 256 | bewegt | 1 | 837,87 / 2,19 | 276,40 / 2,50 | 245,7 / 744,8 |
| 256 | bewegt | 2 | 1677,94 / 2,12 | 554,65 / 2,58 | 245,4 / 742,3 |

Spitzen-RSS 230817792 Byte gemäss `/usr/bin/time -l` für den gesamten
Prozess. Eine Ausgabe aller 17825792 Zellen im Speicher wird unter
dieser Heapgrenze vor der Allokation abgelehnt.

Separater Lauf mit Lesezählern vom Nordwest- zum Südostzentrum,
5974,97 m, Radius 6500 m. Das umschliessende Rechteck überschreitet
das Budget. Die Sichtlinie benötigt 34 Fenster mit 2244383 Werten
und 120,57 ms. Für die vier Südostziele als 2 × 2 Datei misst ein
Arbeiter 130 Fenster mit 8582777 Werten in 466,41 ms. Mit vier
angeforderten und zwei aktiven Arbeitern sind es 132 Fenster mit
8714362 Werten in 240,75 ms. Alle vier Ziele sind verdeckt. Solche
langen Strahlen verursachen wiederholte Lesezugriffe. Für grosse
Radien bleibt die direkt geprüfte Sichtlinie rechenintensiv.

### Handbuch

Alle vier [Rezepte](recipes/visibility/lookout.adoc) mit Java und
installierter CLI ausgeführt, Berichte und Raster nachgeprüft. Je zwei
bebilderte Beispiele pro Verfahren. Zwei Läufe von `./gradlew docImages`
liefern 40 bytegleiche PNGs. Die vier neuen Bilder wurden visuell geprüft.
Thoth Biblios Build 55 aus dem Arbeitsbaum liefert dieselben 40 Dateien.
Alle 411 internen Verweise einschliesslich Navigation sind auflösbar.

## T5.1 – Senken und Abfluss

[Verfahren und Parameter](roadmap.md#t51--senken-und-abfluss), 21. Dezember 2026,
Basis `8c3ac88`. macOS ARM64, Apple M5, Gradle 9.9.3, Temurin 25.0.5,
Release 21. Installierte CLI, entpackte Distribution und
[Runoff.java](../examples/hydrology/Runoff.java) mit Temurin 21.0.10
geprüft. Keine neue Abhängigkeit. Gemeinsame Optionen mit
`raster-java` bei `ba8ecb9` abgeglichen.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

### Werte und Dateien

225 JUnit-Tests im abschliessenden Lauf, alle erfolgreich. Handfälle
für offene und geschlossene Mulden, gemeinsame Gerinne, Absenkungs-
und Längengrenzen, D8-Gleichstände, zwei Abläufe auf einer Ebene,
Richtungszyklen und Flächensummen. 25 kleine Zufallsraster mit festem
Startwert gegen Erreichbarkeit bei jeder Höhenstufe. Nach vollständiger
Füllung oder vollständigem Durchbruch blieben weder positive Tiefen noch
innere Enden. Bei der 5er-Kette liefern drei Dateien 1,2 / 3,4 / 5,
auch nach Wiederaufnahme. Die 33er-Kette über drei 16er-Blöcke endet bei 33.

Zweites skaliertes Höhenband, zweites Richtungsband, beide
Pixelkonventionen, EPSG 5728, Masken, NaN, endliches NoData,
auslasslose Insel, vollständig fehlendes Raster und Unterbrechung geprüft.
Der HTTP-Test mit lokalem Server lieferte denselben Ausschnitt wie die
Datei. Geändertes ETag, ungültige Richtung ausserhalb des Fensters und
Marker im Wertebereich der D8-Codes führen zum Abbruch. Die installierte
CLI meldete falsche Optionen, Grenzen und bestehendes Ziel auf stderr
mit Status 1. Die Prüfsumme der vorhandenen Datei blieb gleich.

[Referenzvergleich](../src/test/reference/verify.py) mit GDAL 3.13.3
und NumPy 2.5.3, zusätzlicher Lauf mit GDAL 3.12.3, NumPy 2.4.6 und
RVT-Py 2.2.3 für die Reliefverfahren. Für Solothurn wiederholte
Verbesserung der Überlaufhöhen und Verfolgung jedes einzelnen Abflusswegs.
Beim Durchbruch die festgelegte Vorgängerwahl mit Python-Heap und
umgekehrter Reihenfolge der Böden nachgerechnet. Alle 27 Karten mit
je 70 180 Zellen stimmen in Gitter, Band, Einheit, Gültigkeit und
Werten überein. Grösste Abweichung 0, keine abweichende Position.
Die [Wertetabellen](roadmap.md#6-vorversuch-am-solothurner-geländemodell)
gelten unverändert. Am Auslass 210/241 nach vollständiger Füllung
35 280 Zellen und 8820 m² im Vollbild, per Fenster und per Bounds.

### WhiteboxTools 2.4.0

Separater Vergleich mit der macOS-ARM64-Version, `--max_procs=1`
nach einem Threadfehler beim Füllen mit der Standardkonfiguration.
Für beide Werkzeuge unkomprimierte Float64-Eingaben ohne Lücken,
EPSG 2056, Ursprung 2600000/1200000, Zellen 0,5 × 0,5 m,
NoData −9999. Testflächen waren eine 9 × 9 Rampe
`100 − 0,25 × Spalte − 2 × Zeile`, das 5 × 5 Dammprofil aus der
Roadmap und die unveränderten Höhen des Solothurner Ausschnitts.

- `FillDepressions --fix_flats=false` stimmt auf Rampe und Damm überein.
  In Solothurn hob WhiteboxTools 113 Zellen zusätzlich an, davon 32
  am Rand. Maximum 0,04901123046875 m bei 38/0. Terrain hält alle
  gültigen Randzellen offen. Mit einem ein Pixel breiten Aussenring
  1 m unter dem Minimum in WhiteboxTools und anschliessendem Entfernen
  des Rings stimmen alle Füllhöhen und daraus abgeleiteten Tiefen überein.
- `D8Pointer` mit Standardcodes auf denselben gefüllten Höhen wie
  `--flats stop` ergibt überall dieselbe Richtung. Mit `route` erhalten
  7402 zusätzliche Zellen in Solothurn einen Pfeil über die Ebene.
  Am Damm zeigt die Mitte nach Norden (128) statt zu enden (0).
- `D8FlowAccumulation --pntr` mit `--out_type=cells` und
  `--out_type="catchment area"` ohne Logarithmus und Clipping auf
  identischen vollständigen Terrain-Richtungen mit `route` stimmt
  in beiden Einheiten exakt überein. Zwei parallele Fünferketten
  ergaben je 1 bis 5. Die zweite Zeile umgeht ein Problem mit
  einzeiligen Whitebox-Ausgabedateien.
- `BreachDepressions --fill_pits=false --flat_increment=0` ergibt
  am Damm wie Terrain das Profil 9, 10, 10, 14, 14 m, maximale
  Absenkung 1 m und Aushub 0,25 m³. Mit `--flat_increment=0.0001`
  sinkt die zweite Höhe auf 9,9999 m und der Aushub steigt auf
  0,250025 m³. Resttiefe in allen drei Fällen 0. Bei mehrdeutigen
  Wegen gilt die dokumentierte Terrain-Regel. Für beliebige Durchbrüche
  ist keine Gleichheit der beiden Strategien zugesichert.

### Speicher und Laufzeit

Temporäre Zähler in einer separaten Kopie des Rechenkerns, je Eingabe
eine JVM, ein Warmlauf und drei Messungen im warmen Dateisystemcache.
Ein bereits geöffneter Reader, pro Lauf ein vollständiges neues Ergebnis
und eine neue Datei. Zeit bis zum letzten Leseblock, globale Rechnung und
Schreiben einschliesslich Publikation in ms. Mediane je Spalte unabhängig,
Gesamtzeit mit Minimum und Maximum. Durchsatz in Millionen Ausgabezellen/s.
Spitzen-RSS in MiB laut `/usr/bin/time -l` für den gesamten Prozess
einschliesslich anschliessender Wertkontrolle. Standardausgabe mit
einem Worker. `-Xmx128m` ausser in der letzten Zeile mit `-Xmx512m`.

| Fall | Lesen | Rechnen | Schreiben | Gesamt | Mio./s | RSS | Fenster | Max. Heap-Einträge / FIFO | Wegschritte |
|---|---:|---:|---:|---|---:|---:|---:|---:|---:|
| Solothurn, Durchbruch | 1,68 | 6,73 | 24,54 | 32,96 (32,59–40,61) | 2,13 | 139,1 | 2 | 2165 / 2 | 11 375 |
| Gefälle, D8 | 4,83 | 21,93 | 26,59 | 53,31 (53,28–61,09) | 19,67 | 115,1 | 16 | 0 / 1 048 576 | 0 |
| Ebene, D8 | 5,77 | 27,32 | 27,70 | 60,79 (57,68–63,94) | 17,25 | 115,5 | 16 | 0 / 4092 | 0 |
| Gemeinsame Wege, Durchbruch | 6,18 | 105,58 | 31,38 | 143,08 (141,25–157,15) | 7,33 | 119,3 | 16 | 6135 / 2044 | 567 808 |
| Gemeinsame Wege, 2000² | 22,49 | 412,59 | 118,29 | 553,33 (551,46–580,73) | 7,23 | 270,5 | 64 | 11 991 / 3996 | 4 130 936 |

Synthetische Float64-GeoTIFFs mit Deflate, 1024² bzw. 2000² Zellen
à 1 m². Gefälle 5 − 0,25 × Spalte, Ebene 5 m. Für gemeinsame Wege auf
der Ebene den Rand auf 10 m setzen, am Westrand in der mittleren
Zeile einen Auslass auf 0 m, alle 32 Zellen ab 16/16 einen Boden auf 1 m.
Unter `-Xmx128m` scheitert 2000² auch bei Einzelausgabe 1 × 1 vor dem
Einlesen mit 148 000 000 Byte Bedarf bei 65 011 712 Byte Budget.

Jeder Lauf las genau einmal 70 180, 1 048 576 bzw. 4 000 000 Werte.
Solothurn zusätzlich mit vier Workern, BigTIFF-COG, Deflate und
Prädiktor 3. Gesamtmediane 37,63 ms (16 direkt), 28,47 ms (64 temporär)
und 27,44 ms (256 direkt). Jeweils zwei gelesene Quellfenster und
11 375 Wegschritte, alle erneut gelesenen Werte identisch.

### Handbuch

Alle vier [Rezepte](recipes/hydrology/runoff.adoc) mit Java und CLI
ausgeführt. Zwei Läufe von `./gradlew docImages` lieferten für alle
44 PNG-Dateien identische SHA-256. Die vier neuen Bilder geprüft.
Lokaler Thoth-Biblios-Build aus dem Arbeitsbaum mit 120 eindeutigen IDs,
477 internen Sprunglinks ohne fehlende Ziele und 44 eingebundenen Bildern
identisch zu den Quelldateien. Die JVM meldet beim Start von Biblios
Warnungen zu JRuby und nativem Zugriff.

## T5.2 – Einzugsgebiete und Gewässernetz

[Verfahren und Parameter](roadmap.md#t52--einzugsgebiete-und-gewässernetz),
21. Dezember 2026, Basis `78a6dff`. macOS ARM64, Apple M5, Gradle 9.9.3,
Temurin 25.0.5, Release 21. Installierte CLI, entpackte Distribution
und [Catchments.java](../examples/hydrology/Catchments.java) mit
Temurin 21.0.10 geprüft. Gemeinsame Optionen wie in `raster-java`
bei `ba8ecb9`. Keine neue Abhängigkeit.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

### Werte und Dateien

236 JUnit-Tests, alle erfolgreich. Darunter zwei parallele Ketten,
verschachtelte Auslässe, Verzweigung mit Lücken, exakte Kreis- und
Flächengrenzen, Reihenfolge bei Gleichstand, Zyklen ausserhalb des
Fensters, Grad und Prozent, Skalierung, Masken und abweichende Gitter.
Vergleich eines 277 × 35 grossen Fensters aus 299 × 39 Zellen mit
16er-, 64er- und 256er-Blöcken, 1 und 4 Workern sowie direktem und
temporärem COG. Auslass ausserhalb des Fensters. Reine 0- und
−1-Kacheln, Wiederaufnahme, Unterbrechung und vorhandene Ziele geprüft.
HTTP-Test mit kleinem Ausschnitt und geändertem ETag für beide lokalen
Verfahren. Die entpackte CLI erzeugte mit expliziten Standardwerten für
Bänder, Suchdistanz und Breite dieselben Dateien wie die Kurzformen.
`--min-area 0` und eine erfolglose Suche bis 4,6 m lieferten Exit 1,
Diagnose auf stderr und keine Zieldatei.

[Unabhängige Rechnung](../src/test/reference/verify.py) mit NumPy 2.5.3
und GDAL 3.13.3 auf dem Solothurner DTM ©swisstopo 2025, EPSG 2056,
290 × 242 Zellen à 0,5 m. Unbegrenzt gefüllt, D8 mit `route`, Neigung
aus dem Original. Gitter, Band, Einheit, Typ und Gültigkeit stimmen.
Alle 27 Karten aus T5.1 und acht neue Karten stimmen zellweise exakt
mit der Gegenrechnung überein. Auch der Lauf mit RVT-Py 2.2.3 bestand.

- Für jede Zelle den Weg bis zum ersten gewählten Auslass oder Ende
  verfolgt. Getrennte Gebiete mit 35 280 und 6676 Zellen,
  verschachtelte Gebiete mit 3239 und 32 041 Zellen. Von 145/121
  findet die Suche über alle Zentren bei 5 m und 100 m² die Zelle
  152/115 in 4,609772229 m Entfernung. Die Fläche wächst von 0,25
  auf 809,75 m².
- 2178 Gewässerzellen ab 100 m², davon 821 auch ab 500 m².
  Spezifische Fläche bei 0,5 und 1 m Breite jeweils für alle
  70 180 Zellen geprüft.
- TWI anhand des zentralen DTM-Gradienten und über den Tangens der
  Neigung geprüft. 69 120 gültige Zellen, 1060 fehlende Randwerte.
  Gegenüber dem direkten Gradienten 23 652 Rundungsdifferenzen durch
  Winkelumrechnung und getrennte Logarithmen. Maximum 1,78 × 10⁻¹⁵
  bei 57/1. Keine Überschreitung von `1e-12 × max(1, |Referenz|)`.

### WhiteboxTools 2.4.0

[Vergleichsläufe](roadmap.md#6-vorversuch-und-unabhängige-sollwerte)
mit `--max_procs=1`, denselben D8-Wegen und unkomprimierten
Float64-Eingaben. `Watershed` für beide Gebietspaare nach Umkodierung
der IDs und `D8FlowAccumulation` für die spezifische Fläche stimmen
überall mit Terrain überein. `ExtractStreams --zero_background` zählt
bei 100 m² nur 2175 Zellen. Genau 202/93, 228/139 und 46/205 liegen
auf der Grenze. WhiteboxTools verwendet >, Terrain ≥. Bei 99,875 m²
in WhiteboxTools stimmt die Maske mit Terrain bei 100 m² überein,
bei 500 m² ohne Anpassung. `WetnessIndex` schreibt Float32. Die
Masken stimmen überein. Alle 69 120 gültigen Werte unterscheiden
sich in Float64, maximal um 4,7644 × 10⁻⁷ bei 98/18. Auf Float32
gerundet sind alle Werte gleich.

### Speicher und Laufzeit

Temporäre Zähler in einer separaten Kopie des Rechenkerns. Pro Fall
eine JVM mit `-Xmx128m`, ein Worker, ein Warmlauf und drei Messungen
mit geöffnetem Reader und warmem Dateisystemcache. Jeweils neue
Deflate-Datei. Mediane in ms je Spalte, Gesamtzeit mit Minimum und
Maximum, Durchsatz in Millionen Ausgabezellen/s. Spitzen-RSS in MiB
nach `/usr/bin/time -l` einschliesslich anschliessender Wertkontrolle.
Bei lokalen Verfahren Lese- und Rechenzeiten je Block summiert,
Restzeit einschliesslich Einrichtung dem Schreiben zugeordnet.
Die letzte Spalte zählt alle Zellen in den geprüften Suchrechtecken.

| Fall | Lesen | Rechnen | Schreiben | Gesamt | Mio./s | RSS | Werte / Fenster | Suchzellen |
|---|---:|---:|---:|---|---:|---:|---:|---:|
| Ein Auslass | 7,41 | 12,16 | 14,45 | 33,59 (32,74–41,99) | 31,21 | 120,7 | 1 048 576 / 16 | 0 |
| Zwei Auslässe | 7,16 | 11,70 | 22,76 | 40,80 (40,23–48,36) | 25,70 | 122,0 | 1 048 576 / 16 | 0 |
| Zwei, 5 m | 7,01 | 15,01 | 23,02 | 44,78 (43,68–65,66) | 23,42 | 118,1 | 1 048 576 / 16 | 338 |
| Zwei, 200 m | 7,15 | 16,52 | 23,40 | 48,03 (46,25–57,15) | 21,83 | 119,9 | 1 048 576 / 16 | 324 818 |
| Solothurn, 5 m | 2,40 | 1,54 | 3,95 | 7,89 (7,43–11,59) | 8,90 | 87,5 | 70 180 / 2 | 529 |
| Gewässernetz | 10,23 | 2,75 | 24,93 | 37,92 (37,49–43,87) | 27,65 | 115,7 | 1 048 576 / 16 | 0 |
| TWI | 16,00 | 15,74 | 256,71 | 289,57 (285,86–290,57) | 3,62 | 118,3 | 2 097 152 / 32 | 0 |

Synthetisches Netz auf 1024² Zellen à 1 m². Der Weg beginnt im
Nordwesten, wechselt zeilenweise die Richtung und endet bei 0/1023.
Zwei Auslässe bei 512/256 und 512/768. Schwelle 100 m² für Suchen
und Netz, 1 m Breite und 45° Neigung für TWI. Die Solothurner Messung
verwendet den Punkt aus dem Rezept.

Bei 2000² Zellen und einem Auslass stehen 84 000 080 Byte Bedarf
einem Budget von 65 011 712 Byte gegenüber. `watershed` lehnt auch
`--window 2,3,17,19` vor dem Lesen der Richtungswerte ab. `streams`
und `twi` lieferten aus den vorbereiteten Dateien derselben Grösse
alle 323 Werte korrekt, maximaler TWI-Fehler 1,78 × 10⁻¹⁵.

### Handbuch

Alle [vier Rezepte](recipes/hydrology/catchments.adoc) mit Java und
CLI ausgeführt und die neuen Abbildungen visuell geprüft. Zwei Läufe
von `./gradlew docImages` lieferten für alle 48 PNGs identische SHA-256.
Thoth Biblios aus dem Arbeitsbaum mit 128 eindeutigen IDs, 526 internen
Sprunglinks ohne fehlende Ziele und 48 Bildern identisch zu den Quellen.
Beim Start von Biblios bleiben die JVM-Warnungen zu JRuby und nativem Zugriff.

## T6.1 – Geomorphons und Geländemassstäbe

[Umfang und Parameter](roadmap.md#t61--geomorphons-und-geländemassstäbe),
21. Dezember 2026, Basis `c6e12a9`. macOS ARM64, Apple M5, Gradle 9.9.3,
Temurin 25.0.5, Release 21. Installierte CLI, entpackte ZIP und
[Forms.java](../examples/morphometry/Forms.java) mit Temurin 21.0.10.
Gemeinsame CLI-Optionen wie in `raster-java` bei `ba8ecb9`.
Keine neue Abhängigkeit.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

### Werte und Dateien

253 JUnit-Tests bestanden, keine ausgelassen. Geprüft sind alle 45
Richtungspaare, Drehung und Spiegelung, rechteckige Zellen, offene
Suchgrenzen, Winkelschwellen, Gleichstand und Lücken. Zwei skalierte
Bänder, Rohmarker, NaN, Maske, horizontales CRS, PixelIsPoint,
Bandfolge und Einheiten wurden mitgeprüft. Für beide Befehle
stimmen lokale und HTTP-Ausschnitte überein. Ein ETag-Wechsel bricht
vor der Publikation ab.

Gleiche Werte mit 16er-, 64er- und 256er-Blöcken bei einem bzw. vier
Workern. Direktes und temporäres COG mit 32er-Blöcken und zwei bzw.
vier Workern waren bytegleich, einschliesslich zweier Übersichten.
Bei getrennten Dateien bleiben gültige Nullen im ersten TPI-Band
auch bei leerem zweitem Band erhalten. Wiederaufnahme, Abbruch und
Marker-Kollisionen bis hin zur gemittelten Übersicht geprüft.
Die ZIP lieferte dieselben Dateien wie die installierte CLI.
Ungültige Nahzone und fallende Radien ergaben jeweils Exit-Code 1,
Diagnose auf stderr, leeres stdout und keine Datei.

[Unabhängige Rechnung](../src/test/reference/verify.py) mit GDAL 3.13.3
und NumPy 2.5.3 auf dem 0,5-m-Ausschnitt Solothurn, ©swisstopo 2025.
Alle fünf Klassenraster inklusive NaN zellweise identisch. Die drei
TPI-Bänder entsprechen exakt den Einzelaufrufen vor und nach T6.1.
Die Gegenrechnung bildet erst das Nachbarmittel in Spaltenfolge,
Java summiert Differenzen in Zeilenfolge. Keine Überschreitung von
`1e-12 × max(1, |Referenz in m|)`. Spalte und Zeile beginnen bei 0.

| Radius | Gültig | Maximaler Betrag des Fehlers in m | Spalte/Zeile |
|---|---:|---:|---|
| 1 m | 68 068 | 1,910 × 10⁻¹⁴ | 143/33 |
| 5 m | 59 940 | 2,809 × 10⁻¹⁴ | 94/10 |
| 10 m | 50 500 | 2,842 × 10⁻¹⁴ | 135/27 |

Die bisherigen Vergleiche einschliesslich des zweiten Laufs mit
GDAL 3.12.3 und RVT-Py 2.2.3 bestanden.

### GRASS GIS 8.6.0

[Aufrufe, erste Abweichungen und Verwechslungsmatrix](roadmap.md#6-vorversuch-mit-grass-gis-und-tpi-aus-t1)
für `r.geomorphon -m` mit `comparison=anglev1` wiederholt. Die 45
synthetischen Zählpaare stimmen mit der GRASS-Tabelle überein.
Beim 3-m-Rücken und 13-m-Tal stimmen alle vier Kontrollwerte überein.
Beim Dach ergibt Java Ridge, GRASS Shoulder.

| Radius / Nahzone / Winkel | Gemeinsam gültig | Nur GRASS | Nur Java | Andere Klasse |
|---|---:|---:|---:|---:|
| 2 m / 0 m / 1° | 67 024 | 2096 | 0 | 1732 |
| 5 m / 0 m / 1° | 60 928 | 8192 | 0 | 40 |
| 10 m / 0 m / 1° | 51 408 | 17 712 | 0 | 3 |
| 5 m / 0 m / 3° | 60 928 | 8192 | 0 | 16 |
| 5 m / 1 m / 1° | 60 928 | 6096 | 0 | 6729 |

Bei 5 m ohne Nahzone und 1° weichen genau die in der Matrix genannten
Zellen ab. Aus einer Ridge wird ein Peak, aus neun Spurs werden Ridges,
aus 19 Slopes werden Spurs und aus elf Slopes werden Hollows.
GRASS kürzt Randprofile und vergleicht Winkelbeträge. Terrain braucht
vollständige Profile und misst Anstieg und Abfall ab der Horizontalen.
Allein der Betragsvergleich ändert im Kontrollmodell bei 2, 5 und 10 m
1722, 40 und 2 Klassen, bei 3° alle 16 abweichenden Klassen.
Bei 1 m Nahzone ändern sich zunächst 42 Klassen, mit der einheitlichen
GRASS-Schrittzahl anschliessend 6705 weitere Klassenzuweisungen,
teils an denselben Positionen. Damit bleiben nur die zehn bzw. eine
Abweichung bei 2 bzw. 10 m in der letzten vollständigen Zeile.
Der südliche Kontrollrand im Vorversuch erklärt diese Restfälle.
Es gibt keine GRASS-Sonderbehandlung in der Bibliothek.

### Speicher und Laufzeit

Je Fall eine JVM mit `-Xmx128m`, ein Warmlauf und drei Messungen mit
temporären Zeitmesspunkten um `Elevation.read` und `rows`. Zeiten in ms
aus dem Lauf mit mittlerer Gesamtzeit, Spannweite in Klammern.
Schreiben enthält den übrigen Aufwand ab API-Aufruf. Durchsatz in
Millionen Rasterpositionen/s, auch bei drei Bändern nur einmal gezählt.
Spitzen-RSS pro Prozess in MiB nach `/usr/bin/time -l`, einschliesslich
Kontrolllesen. Eingabewerte zählen Puffer und wiederholte Lesevorgänge.

SO umfasst 290 × 242 Zellen. Das 1024²-Gitter wiederholt den Rücken
und das Tal aus dem [Rezept](recipes/morphometry/forms.adoc) alle 121 Spalten
bei 1 m Zellweite. Geomorphons mit 0 m Nahzone und 1°, TPI mit Kreisen
von 1, 5 und 10 m. Deflate, 256²-Blöcke und ein Worker. Die zusätzlichen
COG-Läufe verwenden BigTIFF, 64²-Blöcke, nächste Nachbarn und vier Worker.

| Fall | Lesen | Rechnen | Schreiben | Gesamt | Mio./s | RSS | Werte / Fenster |
|---|---:|---:|---:|---|---:|---:|---:|
| SO Form 2 m | 3,86 | 24,93 | 14,38 | 43,17 (42,24–49,10) | 1,626 | 79,6 | 71 632 / 2 |
| SO Form 5 m | 3,83 | 55,13 | 15,03 | 74,00 (72,11–81,27) | 0,948 | 77,1 | 74 536 / 2 |
| SO Form 10 m | 3,56 | 87,48 | 13,01 | 104,05 (103,66–105,56) | 0,675 | 76,9 | 79 376 / 2 |
| SO TPI einzeln | 12,56 | 668,94 | 88,76 | 770,26 (751,35–804,53) | 0,091 | 103,3 | 226 028 / 6 |
| SO TPI Stapel | 3,65 | 672,93 | 59,83 | 736,40 (720,27–780,94) | 0,095 | 99,7 | 79 860 / 2 |
| SO TPI COG direkt | 56,38 | 573,96 | 89,55 | 719,89 (672,55–822,91) | 0,097 | 112,3 | 325 800 / 40 |
| SO TPI COG temporär | 26,11 | 261,61 | 84,36 | 372,07 (359,22–384,31) | 0,189 | 102,1 | 162 900 / 20 |
| 1024² Form 2 m | 19,10 | 73,94 | 36,48 | 129,52 (127,25–131,05) | 8,096 | 120,2 | 1 060 900 / 16 |
| 1024² Form 5 m | 18,42 | 204,99 | 35,82 | 259,23 (259,11–262,06) | 4,045 | 124,1 | 1 098 304 / 16 |
| 1024² Form 10 m | 18,31 | 471,32 | 38,15 | 527,77 (517,96–529,73) | 1,987 | 124,6 | 1 162 084 / 16 |
| 1024² TPI einzeln | 53,93 | 3026,57 | 103,81 | 3184,31 (3104,45–3280,10) | 0,329 | 107,7 | 3 346 872 / 48 |
| 1024² TPI Stapel | 18,08 | 3253,45 | 94,88 | 3366,41 (3343,85–3403,46) | 0,311 | 119,7 | 1 175 056 / 16 |

Der Stapel spart auf beiden Gittern rund 65 % der gelesenen Höhenwerte.
Auf dem grossen Gitter überwiegt die unveränderte Summation je Radius.
Der Stapel war dort rund 6 % langsamer als die drei Einzelaufrufe.
Die temporäre COG-Datei halbiert die Zahl der DEM-Lesefenster.
Alle Stapel mit den Einzelbändern verglichen.

Mit 128 MiB Heap scheitern neun Bänder in einer 1024²-Dateikachel
vor der Ergebnisallokation und 65 Bänder im 256²-TIFF-Block vor dem
Schreiben. Im ersten Fall bleibt das leere Kachelverzeichnis zurück.

### Handbuch

Alle [drei Rezepte](recipes/morphometry/forms.adoc) ausgeführt.
Sieben Java- und CLI-Dateipaare bytegleich. Kontrollpunkte nach dem
Öffnen geprüft. Alle drei neuen Abbildungen visuell geprüft.
Zwei Läufe von `./gradlew docImages` ergaben für alle 51 PNGs identische
SHA-256. Thoth Biblios aus dem Arbeitsbaum enthält 133 eindeutige IDs,
555 interne Links ohne fehlende Ziele und 51 Bilder mit Alt-Text,
bytegleich zu den Quellen. Die bekannten JVM-Warnungen zu JRuby
und nativem Zugriff bleiben beim Start von Biblios bestehen.

## T6.2 – Erweiterte Hydrologie

[Umfang und Parameter](roadmap.md#t62--erweiterte-hydrologie),
21. Dezember 2026, Basis `e212dd1`. Apple M5, macOS 27.0.1 ARM64,
Gradle 9.9.3 mit Temurin 25.0.5 und Release 21. Installierte CLI,
entpackte ZIP und [Java-Beispiele](../examples/hydrology/DrainageExamples.java)
mit Temurin 21.0.10. Keine neuen Abhängigkeiten.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
```

### Werte und Dateien

263 JUnit-Tests erfolgreich, keine übersprungen. Die vollständige
Gewässermaske aus einer Fläche stimmt mit der bisherigen Fensterrechnung
überein. HAND auf dem 5 × 3 Gitter ergibt bei 0/0 genau 3 m, bei 1/2
NoData. Getrennte Bänder 2/1/0, drei Höhenskalierungen, andere
Bandkombinationen, unterschiedliche Masken, Rasterversatz, Pixelkonvention,
CRS, Zyklus ausserhalb des Fensters und reservierte Marker geprüft.
Bei MFD stimmen Verzweigung und Wiedervereinigung, rechteckige Zellen,
Diagonalen über Lücken, Gewichte aller acht Nachbarn, Lückenregeln und
Ebenen mit den [Sollfällen](roadmap.md#5-unabhängige-sollfälle) überein.
Ein positiver Anteil, der zu null unterläuft, löst einen Fehler aus.

Lokale und über HTTP gelesene DEMs lieferten bytegleiche Fenster,
wechselnder ETag führte zum Abbruch ohne Ausgabe. Auf der 519 Zellen
langen Zeile stimmen HAND und MFD über Blockgrenzen hinweg einschliesslich
erster Übersicht. Direkte und temporäre COGs, 16er-, 64er- und 256er-Blöcke,
1 und 4 Worker, Fortsetzung von `--tile-files` und bestehendes Ziel geprüft.
Installierte CLI und ZIP lieferten identische TIFFs für HAND und geroutetes
MFD. Bei `--nodata 0` für HAND und `--exponent -1` für MFD jeweils
Exit-Code 1, Diagnose auf stderr, stdout leer und keine Datei.

### Solothurn und unabhängige Referenzen

[Solothurn](../examples/fixtures/README.md), 290 × 242, 0,5 m, EPSG 2056.
Beide Läufe von [verify.py](../src/test/reference/verify.py) erfolgreich,
einmal mit GDAL 3.13.3 und NumPy 2.5.3, einmal mit RVT-Py 2.2.3.
Gitter, CRS, Gültigkeit, Float64, Bandnamen und Einheiten vor den Werten
verglichen. Die unabhängige Pfadsuche geht von jeder Zelle bis zum ersten
Gewässer. Das Netz bleibt bei 2178 Gewässerzellen ab 100 m² auf dem
gefüllten, gerouteten D8-Gitter.

| Höhen / Richtungen | Erreicht | Negativ | Abweichungen inkl. Maske |
|---|---:|---:|---:|
| Original / Original stop | 22 225 | 0 | 0 |
| Gefüllt / gefüllt stop | 21 420 | 0 | 0 |
| Gefüllt / gefüllt route | 65 235 | 0 | 0 |
| Original / gefüllt route | 65 235 | 1959 | 0 |

Für MFD sortiert die Referenz nach Höhe und verbleibender Pfadlänge.
Sie potenziert die Gefälle direkt und summiert mit `math.fsum`.
Java normiert vor dem Potenzieren und verteilt in topologischer
Reihenfolge. Die unterschiedliche Rundung bleibt überall innerhalb
`1e-12 × max(1, |Soll|)`. Abweichende Zellen vor Anwendung der Toleranz,
maximaler Betrag und Position ab 0. Für m² gelten dieselben Anzahlen
und Positionen mit einem Viertel der Beträge.

| Oberfläche / p / Ebenen | Abweichend | Maximum in Zelläquivalenten | Spalte/Zeile | Endzellen |
|---|---:|---:|---|---:|
| Original / 1,1 / stop | 28 527 | 5,685 × 10⁻¹³ | 76/203 | 2914 |
| Original / 2 / stop | 27 781 | 5,685 × 10⁻¹³ | 0/169 | 2914 |
| Gefüllt / 1,1 / stop | 28 532 | 6,822 × 10⁻¹³ | 77/201 | 7549 |
| Gefüllt / 2 / stop | 27 485 | 3,411 × 10⁻¹³ | 45/159 | 7549 |
| Gefüllt / 1,1 / route | 32 544 | 2,547 × 10⁻¹¹ | 217/232 | 147 |

Die kompensierte Summe der Java-Werte an allen Enden beträgt in jedem
Lauf 70 180 Zelläquivalente bzw. 17 545 m². Bei 210/241 liefert die
gefüllte Oberfläche mit p = 1,1 je nach Ebenenregel 7,117837 oder
34 840,624928 Zelläquivalente.

WhiteboxTools 2.4.0 separat mit den [Vergleichsbefehlen](roadmap.md#6-vorversuch-auf-swissalti3d)
für `stop` ausgeführt. Die Float32-Kopien von Füllstand und Maske sind
verlustfrei. `ElevationAboveStream` ergibt auf beiden Oberflächen
identische Werte und Masken. Bei `FD8FlowAccumulation` weichen vor
Float32-Rundung je 67 279 Werte auf dem Original und 66 132 auf der
gefüllten Oberfläche ab. Maxima in Tabellenreihenfolge für die vier
`stop`-Läufe bei 78/135, 77/135, 223/220 und 67/241 mit
3,054, 4,637, 3,024 und 2,962 × 10⁻⁵ Zelläquivalenten.
Nach Float32-Rundung in allen vier Läufen 0 Abweichungen.
Die eigene Ebenenführung und der Wechsel des Höhenbezugs bei
festen Pfeilen sind durch die unabhängige Python-Rechnung geprüft.

### Speicher und Laufzeit

Temurin 21, `-Xmx128m`, lokaler warmer Dateicache, ein Worker, BigTIFF,
Deflate mit Prädiktor 3 und 256 × 256 Blöcken. Pro Fall eigene JVM,
ein Warmlauf und drei Messungen. Eine temporär instrumentierte Kopie
von `Drainage.read` misst Blockzugriff samt Dekodierung und Übertragung.
Rechnen umfasst die übrige Zeit des API-Aufrufs, Schreiben den Aufruf
von `Result.write`. Offene Quellen, vorbereitete Richtungen und Masken,
Kontrolllesen und JVM-Start ausserhalb der Zeitmessung. Spitzen-RSS
laut `/usr/bin/time -l` für den ganzen Prozess inklusive Vorbereitung.
Alle Ausgabewerte nach erneutem Öffnen mit dem Java-Ergebnis verglichen.
D8 bezeichnet die Akkumulation vorbereiteter Richtungen mit `stop`.
MFD verwendet das DEM mit p = 1,1. Die Endbilanz wurde jeweils geprüft.

Solothurn verwendet die Originalhöhen. Die 1024²-Gitter haben 1 m
Zellweite. Der Hang fällt je Spalte um 1 m nach Osten, das Plateau
ist konstant. Die D8-Kette läuft abwechselnd nach Osten und Westen bis
zur letzten Zelle links unten. Dort liegt das einzige Gewässer auf 0 m.
HAND entspricht auf der Kette exakt der Zahl verbleibender Schritte.
Bei Hang und Solothurn gelten 1024 bzw. 100 m² als Gewässerschwelle.
HAND aus Dateien liest DEM, Richtungen und Netz je einmal. Mit fertigen
Ergebnissen liest es nur das DEM. MFD liest nur das DEM, D8 nur die
Pfeile. Pro gelesener Quelle 70 180 Werte in 2 Blöcken für Solothurn
oder 1 048 576 Werte in 16 Blöcken für die grossen Gitter.

Median (Minimum–Maximum) in ms, Durchsatz über die gesamte Laufzeit
in Millionen Zellen/s. Die Mediane sind je Spalte separat bestimmt.

| Fall | Lesen | Rechnen | Schreiben | Gesamt | Mio./s | RSS MiB |
|---|---:|---:|---:|---:|---:|---:|
| Solothurn HAND Dateien | 4,44 (4,06–4,60) | 4,10 (2,29–6,10) | 6,12 (5,76–6,83) | 14,65 (12,11–17,53) | 4,79 (4,00–5,80) | 106 |
| Solothurn HAND Ergebnisse | 1,52 (1,49–1,65) | 1,39 (1,20–1,75) | 5,88 (5,85–5,89) | 8,79 (8,58–9,26) | 7,99 (7,58–8,18) | 86 |
| Solothurn MFD stop | 1,52 (1,48–1,78) | 11,04 (10,35–18,74) | 15,57 (15,30–16,14) | 28,66 (27,18–36,10) | 2,45 (1,94–2,58) | 94 |
| Solothurn MFD route | 1,55 (1,48–1,65) | 14,25 (14,05–17,27) | 15,78 (15,35–16,53) | 32,06 (31,14–34,70) | 2,19 (2,02–2,25) | 99 |
| Solothurn D8 | 2,58 (1,59–3,11) | 3,25 (2,23–4,05) | 12,77 (12,56–18,45) | 18,39 (16,59–25,61) | 3,82 (2,74–4,23) | 107 |
| Hang HAND Dateien | 19,80 (19,16–21,00) | 17,38 (14,94–27,30) | 38,19 (38,02–40,88) | 75,21 (72,30–89,18) | 13,94 (11,76–14,50) | 139 |
| Hang HAND Ergebnisse | 5,56 (5,29–5,68) | 15,03 (14,40–22,11) | 38,56 (38,06–38,83) | 59,42 (57,75–66,36) | 17,65 (15,80–18,16) | 130 |
| Hang MFD stop | 5,35 (5,27–5,40) | 81,62 (79,73–85,39) | 50,56 (49,86–51,18) | 138,07 (135,69–140,60) | 7,59 (7,46–7,73) | 117 |
| Hang MFD route | 5,49 (5,29–5,58) | 108,83 (102,13–116,51) | 53,24 (50,00–53,84) | 167,66 (157,42–175,84) | 6,25 (5,96–6,66) | 129 |
| Hang D8 | 7,45 (7,43–7,64) | 15,32 (13,75–15,79) | 36,61 (35,81–36,66) | 59,36 (57,02–60,09) | 17,66 (17,45–18,39) | 123 |
| Plateau MFD stop | 6,19 (6,08–6,55) | 20,04 (19,01–21,75) | 26,26 (25,57–26,48) | 52,49 (50,66–54,78) | 19,98 (19,14–20,70) | 117 |
| Plateau MFD route | 6,13 (6,05–6,45) | 50,03 (49,05–63,96) | 42,35 (41,68–43,12) | 98,51 (96,78–113,53) | 10,64 (9,24–10,83) | 128 |
| Plateau D8 | 6,34 (6,03–6,68) | 4,55 (4,36–6,13) | 26,06 (25,67–27,86) | 36,76 (36,26–40,67) | 28,52 (25,78–28,92) | 123 |
| Kette HAND Dateien | 23,78 (23,63–38,74) | 17,50 (15,74–37,15) | 47,24 (45,07–47,39) | 88,52 (84,44–123,28) | 11,85 (8,51–12,42) | 129 |

Unterbrechung im laufenden D8-Netzaufbau und in der MFD-Berechnung
auf dem grossen Kettengitter ergab jeweils `InterruptedIOException`.
Bei 2000² Zellen verlangt MFD mit `stop` 84 000 000 Byte. Abbruch
vor dem ersten Block bei 65 011 712 Byte Budget, auch für
`--window 1,1,1,1`. Die Messungen gelten für diese JVM und warmen
Cache. Sie erlauben keine Aussage über kalte Datenträger oder HTTP-Durchsatz.

### Handbuch

Alle [vier Rezepte](recipes/hydrology/drainage.adoc) mit Java und CLI
ausgeführt. 13 Raster einschliesslich Richtungen und Masken wertgleich.
Vier Abbildungen visuell geprüft. Alle 55 PNGs nach wiederholtem
`./gradlew docImages` mit identischen SHA-256. Thoth Biblios aus dem
Arbeitsbaum mit 140 eindeutigen IDs und 607 internen Links ohne fehlende
Ziele. Alle Bilder mit Alt-Text und bytegleich zu den Quelldateien.
Die JVM-Warnungen zu JRuby und nativem Zugriff beim Start von Biblios bleiben.

## T7 – Schatten und Solarenergie

[Verfahren und Parameter](roadmap.md#t7--schatten-und-solarenergie),
21. Dezember 2026, Basis `a505448`. Apple M5, macOS 27.0.1 ARM64,
Gradle 9.9.3 mit Temurin 25.0.5, Release 21. Temurin 21.0.10 für
Beispiele, installierte CLI und entpackte ZIP. Keine neuen Gradle-
oder Laufzeitabhängigkeiten.

```sh
./gradlew --offline clean check installDist javadoc docImages distZip
./gradlew --offline docImages
python3 src/test/reference/verify.py
python3 src/test/reference/verify.py --relief
python3 src/test/reference/verify.py --solar
```

### Ergebnisse

275 JUnit-Tests erfolgreich, keine übersprungen. Auf dem Grat ergeben
44°, 45° und 46° die Klassen 1, 1 und 0. Die freie Ebene liefert bei
30° und DNI/DHI 800/100 W/m² die Leistungen 400 + 100 = 500 W/m².
Auf der 45° nach Westen geneigten Fläche bei 45° aus Westen ergeben sich
800 + 85,355339 W/m². Ein 601-s-Intervall zählt unabhängig vom letzten
Rest auf der besonnten Ebene genau 601 s. Die Tests prüfen auch
Nacht, fehlende Richtungen trotz Hindernis, getrennte Gültigkeit der
Komponenten, Überlauf, UTC-Offsets, ungültige Zeiten und Optionen.

Die [optionale Solarprüfung](../src/test/reference/solar.py) läuft auch
einzeln nach `installDist`. GDAL 3.13.3, pvlib 0.16.2 und SciPy 1.18.1.
Ort und Stichprobe gemäss [Prüfwerten](roadmap.md#t7-prüfwerte).
Beim Vergleich von 8640 Java-Richtungen in einer JVM mit pvlib SPA
lagen alle innerhalb 0,02°. Maximum 0,011724° bei 21,31° N,
157,86° W am 15.04.2050 um 05:00 UTC. Die einfache USNO-Näherung
und SPA verwenden verschiedene Sonnen- und Beobachtermodelle.

An Zelle 145/121 des DTM und DOM schnitt SciPy das bilineare Gelände
in Teilstücke und bestimmte deren quadratische Profile über je drei
Höhen. Für 1152 Tageslichtstrahlen (21. Juni und 21. Dezember,
300 s, beide Sonnenmodelle) keine abweichende Sichtentscheidung.
Grösste absolute Differenz zum T4-Horizont 3,35 × 10⁻¹¹° im DTM
bei 151,583748° im Dezember. Die Auswertung der Polynome unterscheidet
sich in der Rundung. Alle zehn Dauern (Juni mit 600/300/150/60 s,
Dezember mit 300 s, beide Quellen) auf Sekunden exakt. Bei gleichen
Sonnenrichtungen und numerischer Himmelsintegration mit `quad` sowie
`pvlib.irradiance.beam_component` keine Energieabweichung über der
Toleranz, maximal 3,64 × 10⁻¹² Wh/m² im DOM am 21. Juni bei 150 s.
Die bisherigen Referenzläufe einschliesslich Sichtbarkeit und RVT-Py
2.2.3 blieben erfolgreich.

| Junischritt | DTM min | DOM min | DTM Wh/m² | DOM Wh/m² |
|---|---:|---:|---:|---:|
| 600 s | 620 | 600 | 6840,32 | 6483,56 |
| 300 s | 620 | 605 | 6846,86 | 6533,24 |
| 150 s | 622,5 | 605 | 6843,57 | 6515,82 |
| 60 s | 622 | 606 | 6844,22 | 6528,15 |

Bei 300 s weicht das DOM vom 60-s-Lauf um −1 Minute und
+5,09 Wh/m² ab. Halbieren verkleinert den Fehler nicht zwingend.
Bei 100 W/m² DHI und gleichmässigem Himmel liefern 16, 32, 64 und
1440 Richtungen dort 66,1314, 66,2593, 66,2144 und 66,1745 W/m².
Im Dezember erhält die Zelle bei 300 s ohne direkte Sonne dennoch
546,64 Wh/m² diffuse Energie. Die Werte sind Modellvergleiche mit
konstanten Tageslichteingaben. Es gibt keine Validierung gegen
Wetterstationen oder Ertragsdaten.

### Speicher und Laufzeit

Temporär instrumentierte Kopie der Berechnung mit vier Workern,
`-Xmx128m`, neuen BigTIFFs, Deflate, Prädiktor 3, Blöcke 256 × 256,
keine Übersichten. Je Fall eine JVM, ein Warmlauf, drei Messungen,
neuer Reader je Lauf, warmer Dateisystemcache. Lesen misst die
gepufferten Höhenblöcke, Rechnen die Fensterzeit abzüglich Lesen.
Rest enthält Schreiben, Öffnen, Metadaten und Vorbereitung der Richtungen.
Gesamtdauer ohne JVM-Start und nachgelagerte Kontrolle. Alle Zeiten
in ms als separate Mediane, Gesamt mit Minimum und Maximum. RSS in MiB
als Prozessmaximum über alle vier Läufe (`/usr/bin/time -l`).
Gezählt sind Horizontaufrufe einschliesslich unvollständiger Richtungen.

Maske und ganzer Tag (300 s) umfassen 70 180 Ausgabezellen und
88 088 gelesene Zellen einschliesslich Überlappung. Sonst Innenfenster
`113,89,65,65` mit 4225 Ausgabezellen und 21 025 gelesenen Zellen.
Radius 20 m. Zeitvergleich mit `irradiation` am 21.06.2026 UTC und
32 Richtungen. Richtungsvergleich mit `irradiance` bei 180°/30° wie
die Maske. DNI/DHI 800/100 W/m², gleichmässiger Himmel.

| Quelle | Fall | Gesamt (min–max) | Lesen | Rechnen | Rest | Strahlen | Zellen/s | RSS |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| DTM | Maske | 14.32 (13.44–15.96) | 2.87 | 5.72 | 5.73 | 70180 | 4901865 | 95.2 |
| DOM | Maske | 15.58 (14.18–16.58) | 2.34 | 6.60 | 6.69 | 70180 | 4504493 | 95.4 |
| DTM | 600 s | 161.07 (156.39–163.55) | 1.10 | 151.95 | 8.02 | 492252 | 26230 | 141.0 |
| DOM | 600 s | 186.16 (180.17–186.27) | 0.84 | 177.45 | 8.00 | 479421 | 22695 | 136.7 |
| DTM | 300 s | 283.97 (275.14–284.87) | 1.14 | 274.19 | 8.16 | 851403 | 14878 | 161.9 |
| DOM | 300 s | 278.21 (276.05–281.86) | 0.82 | 268.88 | 8.21 | 825717 | 15187 | 160.3 |
| DTM | 150 s | 488.37 (477.70–492.45) | 1.11 | 479.55 | 7.75 | 1565532 | 8651 | 181.5 |
| DOM | 150 s | 457.40 (452.26–458.18) | 0.81 | 448.04 | 7.76 | 1514016 | 9237 | 157.1 |
| DTM | 16 Az. | 29.10 (28.64–30.32) | 1.11 | 20.10 | 7.90 | 71723 | 145189 | 109.1 |
| DOM | 16 Az. | 29.84 (29.14–30.97) | 0.81 | 20.84 | 7.82 | 71278 | 141574 | 107.4 |
| DTM | 32 Az. | 55.81 (48.26–57.38) | 1.10 | 46.36 | 8.09 | 139323 | 75705 | 104.4 |
| DOM | 32 Az. | 51.90 (51.05–55.56) | 0.82 | 43.12 | 7.95 | 138878 | 81414 | 105.6 |
| DTM | 64 Az. | 91.13 (90.23–94.43) | 1.07 | 81.84 | 7.82 | 274523 | 46361 | 111.5 |
| DOM | 64 Az. | 98.68 (96.91–104.25) | 0.81 | 89.27 | 7.94 | 274078 | 42815 | 113.0 |
| DTM | Tag 300 s | 3294.11 (3266.79–3309.94) | 2.99 | 3265.04 | 26.12 | 9395816 | 21305 | 164.7 |
| DOM | Tag 300 s | 3307.05 (3288.46–3377.43) | 2.36 | 3275.59 | 29.11 | 8962580 | 21221 | 165.1 |

Ein ebener Float64-Test mit 3000 × 3000 Zellen, 1 m und 1200 m Radius
ergab an 1500/1500 mit 64 MiB Heap (bewegliche Blöcke) und 256 MiB
(gemeinsamer Puffer) bytegleiche 400/100/500 W/m².
Bei 128 MiB scheiterten 6 311 433 600 Sekundenabschnitte von 1900 bis
2100 vor der Allokation. Die Schätzung von 1 009 829 376 256 Byte
überstieg das Budget von 65 011 712 Byte. Ein unterbrochener Tageslauf
mit 10-s-Schritten meldete `InterruptedIOException` ohne Zieldatei.

### Dateien und Handbuch

PixelIsPoint, skaliertes zweites Band, Rohmarker, interne Maske,
äquivalente Bounds, Dateikacheln mit Wiederaufnahme und HTTP mit
ETag-Wechsel geprüft. Leistungsraster mit 16/64/256er Blöcken,
einem Worker direkt und vier Workern über `--cog-temp` nach dem Lesen
zellgleich zur API. Übersichten und Markerkollisionen geprüft.
Alle fünf ZIP-Befehle mit Einzelhilfe, gültigem und ungültigem
Aufruf unter Java 21 geprüft. Vier Raster bytegleich zur Installation,
Positionsbericht identisch. Die Fehlerfälle lieferten Exit-Code 1
mit leerem stdout und ohne neue Zieldatei.

Die [acht Rezepte](recipes/solar/sunlight.adoc) ausgeführt.
Alle 14 CLI-Raster und die 360 Horizonthöhen stimmen exakt mit
[Sunlight.java](../examples/solar/Sunlight.java) überein.
Alle 63 PNGs in zwei Läufen SHA-256-identisch. Thoth Biblios
`0.0.1-20261007.115442-55` aus dem Arbeitsbaum gebaut. 155 eindeutige
IDs, 684 interne Links ohne fehlende Ziele, alle 63 Bilder bytegleich
zu den Quellen. JRuby/JFFI melden beim Start Warnungen zu Unsafe und
nativem Zugriff. Geprüft auf macOS ARM64 mit lokalen Daten und einem
lokalen HTTP-Testserver.

## T8.0 – Konsolidierung

[Umfang und Abnahme](roadmap.md#t80--konsolidierung). Vergleich mit
einem separaten Export von `e8c9f7e` unter macOS ARM64 am 21. Dezember
2026. Gradle 9.9.3, Temurin 25.0.5 für den Build, Temurin 21.0.10
für die Aufrufer. Gemeinsame Optionen mit `RasterCli` und `raster --help`
aus `raster-java` (`ba8ecb9`) abgeglichen. Band und Fenster beginnen bei
0. Für die Ausgabe bleibt die Auswahl auf neue, dichte, verlustfreie
Dateien beschränkt.

### Was sich vereinfacht hat

- [TerrainCli](../src/main/java/ch/so/agi/terrain/cli/TerrainCli.java)
  liest Argumente einmal ein. Pflichtangaben, optionale Werte und die
  vier Schalter sind getrennt. Ein Befehl verwendet nur seine eigenen
  Einstellungen. Fehler bei Zahlen nennen Option und Wert, bei Listen
  das fehlerhafte Element. `--nodata NaN` bleibt gültig.
- Die Einzelhilfe nennt die passenden Optionen, etwa `--weights` nur
  beim gewichteten Mittel. Schattenmasken erfordern `--overview nearest`.
  Simple Red Relief verwendet Alpha und weist `--nodata` bereits beim
  Einlesen ab. Die sieben Gruppenhilfen nutzen dieselben Texte.
- `TerrainWriter` prüft das explizite Arbeitsverzeichnis unabhängig von
  der Blockgrösse. Bei 5 × 5, 256 × 256, 257 × 256 und 256 × 257 Zellen
  führen fehlende Verzeichnisse und reguläre Dateien in Java und CLI
  zum Fehler. Auch der Test mit entzogenen Schreibrechten lief. Bei
  gültigem Verzeichnis sind die direkten und temporär berechneten
  COGs bytegleich. Der Einblockfall benötigt keine Zwischenablage.
- Die Reliefverfahren ermitteln das Gitter einheitlich. Beim mittleren
  Hillshade entfällt eine Kopie der Winkel. Der Richtungsstapel behält
  die Kopie für die Zuordnung von Bandnamen zu Richtungen. Profil,
  Auslässe und Beobachter verwenden dieselbe Koordinatenprüfung.

### Java-API und Parameter

Alle 49 Verfahren mit Java-Aufrufen, CLI, Referenzeinträgen und Rezepten
abgeglichen. Die 13 Varianten von `slope` und `writeSlope` führen bereits
auf `Operation.slope`. `slope(dem, window)` genügt für Band 0.
`slope(new ElevationBand(dem, 1), window, GradientMethod.HORN)` wählt
Band 1 und Horn. `SlopeOptions` ergänzt Einheit, Überhöhung und Rand.
Im Test mit dem um 8 m erhöhten Nordostnachbarn ergaben sich bei 1 m
Zellweite 0° bzw. 54,735610317245346°. Die Rampe ergab 45° bzw. 100 %.

Die Options-Records bündeln zusammengehörige fachliche Werte. Bei
VAT delegieren die Presets auf dieselbe Berechnung mit 100, 0 oder
50 % allgemeinem Anteil. D8 verarbeitet vor dem Ausschnitt das gesamte
Netz. Die globale Verarbeitung bleibt vom lokalen Fensterpuffer getrennt.
Es ergab sich kein begründeter Bedarf für einen neuen Parameter oder
eine inkompatible Streichung. `javap -public -s` ergab identische
Signaturen für alle 56 öffentlichen Typen einschliesslich verschachtelter
Typen. Die gegen den alten Stand kompilierten Beispiele liefen mit den
neuen JARs. Alle 14 Beispielprogramme auch neu übersetzt und ausgeführt.

### Nachweise

- `./gradlew --offline clean check installDist javadoc distZip docImages`
  und nach dem Zusammenlegen zweier Tests nochmals `check installDist
  distZip javadoc`. 292 JUnit-Fälle gegenüber 275 zuvor, keine Fehler
  und keine übersprungenen Fälle.
- Einzelhilfe und zulässige Optionen stimmen für alle 49 Befehle überein.
  Zusätzlich je Befehl den ersten passenden Rezeptaufruf mit ungültigen
  Werten bzw. doppelten Schaltern geprüft. 810 Kombinationen mit 93
  verschiedenen Optionsnamen ergaben Exit-Code 1, leeres stdout, Diagnose
  auf stderr und keine Zieldatei. Das prüft die Ablehnung. Für die
  fachliche Wirkung gelten die einzelnen Verfahrens- und Vergleichstests.
- Alle Bash-Beispiele aus den 14 Rezeptkapiteln je einmal mit der
  Installation und der entpackten ZIP in frischen Verzeichnissen
  ausgeführt. Je 157 CLI-Aufrufe für 49 Verfahren. Alle 225 Eingabe-
  und Ergebnisdateien sowie die Textausgaben stimmen bytegenau mit
  dem Ausgangsstand überein. Auch alle 61 unmittelbar zuordenbaren
  Paare `name.tif` und `name-cli.tif` sind bytegleich.
- `python3 src/test/reference/verify.py --relief` mit GDAL 3.12.3 und
  RVT-Py 2.2.3 bestanden. Matplotlib 3.11.2 fehlte `cm.get_cmap`,
  daher den Vergleich mit 3.10.8 ausgeführt. Combined VAT auf 50 500
  gültigen Zellen ohne Abweichung. `--solar` mit GDAL 3.13.3, SciPy
  1.18.1 und pvlib 0.16.2 bestanden. Bei 8640 Sonnenständen betrug
  der grösste Winkelabstand 0,011724° gerundet.
- Zwei Läufe von `./gradlew docImages` lieferten für alle 63 PNGs
  identische SHA-256-Werte zum Ausgangsstand. [Thoth Biblios](../README.md#handbuch)
  aus dem Arbeitsbaum gebaut. 155 eindeutige IDs, 684 interne Links
  ohne fehlendes Ziel, 63 bytegleiche Bilder mit Alt-Text. 17 Verfahren
  mit einem, 27 mit zwei und fünf mit drei verlinkten Rezepten.
  SLF4J, JRuby und JFFI meldeten Startwarnungen.

Die Rasterzugriffe und numerischen Verfahren blieben unverändert.
Keine neuen Leistungsmessungen oder separaten GRASS- und WhiteboxTools-
Läufe. Die dokumentierten Referenzunterschiede aus T4 gelten weiterhin.

## T8.1 – Erweiterte archäologische Reliefdarstellungen

Am 22. Dezember 2026 auf Basis von `6a963ed` unter macOS ARM64
[abgenommen](roadmap.md#t81--erweiterte-archäologische-reliefdarstellungen).
Die Java-API und `terrain relief` ergänzen e4MSTP, PCA-Multi-Hillshade
und Enhanced Prismatic Openness. Die beiden Mischrezepte verwenden
ungerundete Ebenen im gleichen gepufferten Fenster. Die PCA sammelt
die Statistik einmal je Aufruf über das gesamte gewählte Quellband in
festen Blöcken von 128 × 128 Zellen. Jedes Ausgabefenster verwendet
dieselbe Basis. Bei einer neuen Eingabedatei kann die Basis wechseln.
Keine neue Abhängigkeit.

### Fachliche Prüfung

`python3 src/test/reference/verify.py --relief` mit GDAL 3.12.3, NumPy
2.4.6, SciPy 1.17.1, Matplotlib 3.10.8 und RVT-Py 2.2.3 bestanden.
Die [Solothurner Eingabe](../examples/fixtures/README.md) misst
290 × 242 Zellen bei 0,5 m. Spalte und Zeile beginnen bei 0.
Die unabhängigen Mischungen verwenden die separat geprüften numerischen
Ebenen und die in der Roadmap festgelegten Deckkräfte. Vor der Rundung
wurden die Kanäle zusätzlich in einer temporär instrumentierten Kopie
abgegriffen. Die Tabelle gibt die grösste absolute Abweichung an.

| Vergleich | Werte | Maximum | Spalte, Zeile und Kanal |
| --- | ---: | ---: | --- |
| e4MSTP, Float64 vor Rundung | 31 980 | 2,23 × 10⁻¹⁶ | 131, 84 rot |
| Prismatische Openness, Float64 vor Rundung | 179 820 | 0 | alle gleich |
| Zentrierte PCA gegen NumPy-SVD | 207 360 | 1,43 × 10⁻¹² | 2, 1 PC1 |
| Alle drei RGBA-Bilder einschliesslich Alpha und Rändern | je 280 720 | 0 | alle gleich |

Gültig sind 10 660, 59 940 und 69 120 Zellen für e4MSTP, prismatische
Openness und PCA. Am Prüfpunkt (145, 121) stimmen RGB (91, 3, 4),
(33, 215, 244) und (0, 40, 40) mit den Vorversuchen überein.
Combined VAT bleibt auf 50 500 Zellen identisch. Die numerischen
MSTP-Bänder weichen von den direkt berechneten NumPy-Fenstern höchstens
um 1,98 × 10⁻¹² ab.

**Abweichungen von den unveränderten RVT-Rezepten.** Die in der
[Planung verlinkten Versionen](roadmap.md#1-java-api-cli-und-ausgabe)
überschreiben den Hintergrund vor der Deckkraftmischung. Terrain Java
erhält ihn. Die folgenden Vergleiche auf der gemeinsamen Fläche verwenden
das RVT-Kachelbeispiel und die Python-Funktionen des QGIS-Plugins.

- **e4MSTP.** Bei 10 190 von 10 660 Pixeln weicht mindestens ein Kanal ab.
  Der grösste Abstand beträgt 164 im Blaukanal bei (109, 114).
  Dort ändert allein der Austausch der RVT-MSTP-Ebene bei 90 % Deckkraft
  Blau von 234 auf 81. RVT-Py `mstp` quadriert die Höhen in Float32.
  Bei einer Standardabweichung von nur 0,014616 m im 9 × 9-Fenster
  liefert die lokale Skala 3,42673 statt 0,26261. Nach Abzug konstanter
  450 m liefert RVT 0,26255. Terrain summiert Differenzen zum Zentrum
  in Float64. Der neue JUnit-Fall für Zentimeterrelief prüft unveränderte
  Werte und Farben bei einer Verschiebung um 450 m. Weitere Unterschiede
  stammen aus der bilinearen Dominanzabtastung, kontinuierlichen Palette
  und Rundung.
- **Prismatische Openness.** RVT-QGIS 1.0.1 weicht bei 59 893 von 59 940
  Pixeln ab, maximal 112 in Rot bei (29, 205). Mit erhaltenem Hintergrund
  unterscheiden sich drei der 179 820 Kanalwerte um eine Stufe. Maximale
  Abweichung vor Rundung 2,29 × 10⁻⁷. Keine Prüfung der QGIS-Oberfläche.

### Laufzeit und Speicher

Temurin 21.0.10, `-Xmx128m`, ein Worker, neuer Reader je Lauf und warmer
Dateisystemcache. Je Fall eine JVM, ein Warmlauf, drei neue GeoTIFFs mit
Standardoptionen und 256 × 256 Blöcken. Die Ausgaben waren je Fall
bytegleich. Mediane in ms für 70 180 Ausgabezellen. Die instrumentierte
Kopie misst Lesen der Höhenblöcke und Rechnen separat. Rest umfasst
Vorbereitung, Öffnen und Schreiben. Heap ist die Summe der einzelnen
Heap-Pool-Spitzen, eine obere Abschätzung. RSS ist das Prozessmaximum
gemäss `/usr/bin/time -l`. Beide Angaben in MiB.

| Fall | Lesen | Rechnen | Rest | Gesamt (min–max) | Zellen/s | Heap | RSS | Gelesene Zellen / Fenster |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| e4MSTP | 1,39 | 316,82 | 5,18 | 323,70 (319,83–324,51) | 216 806 | 18,0 | 81,7 | 70 180 / 1 |
| Prismatische Openness | 2,80 | 165,01 | 9,38 | 177,20 (175,08–257,59) | 396 059 | 24,7 | 88,8 | 75 020 / 2 |
| PCA, 16 Lichter, 3 Komponenten | 13,01 | 11,09 | 36,82 | 62,19 (58,40–63,12) | 1 128 423 | 70,2 | 123,4 | 143 472 / 12 |
| PCA, 64 Lichter, 3 Komponenten | 13,64 | 39,70 | 36,76 | 90,32 (86,30–93,50) | 777 049 | 64,3 | 130,4 | 143 472 / 12 |

### Build und Handbuch

- `./gradlew --offline clean check installDist javadoc distZip docImages`
  mit JDK 25.0.5. Nach dem letzten Regressionstest `./gradlew --offline check`
  mit 348 bestandenen JUnit-Fällen, keine übersprungen. Hilfe und zulässige
  Optionen stimmen bei 52 Befehlen überein, davon 18 im Relief.
- Gleiche und rangdefiziente Eigenräume, Vorzeichen, einzelne und fehlende
  Proben, Masken, Bandwahl, Fenster und Parameterwirkungen geprüft.
  Mehrere Blockgrössen, Threads, beide COG-Wege und Wiederaufnahme
  verglichen. Der lokale HTTP-Server zählt gelesene Bytes und simuliert
  Quellenwechsel bei Statistik und Ausgabe. Die fehlerhaften Läufe
  hinterlassen keine Zieldatei.
- Die [neuen Rezepte](recipes/relief/advanced.adoc) mit Installation und
  entpackter ZIP unter Java 21 ausgeführt. Alle sechs Ergebnispaare
  zwischen Java und CLI sowie beiden Distributionen sind bytegleich.
  Zwei Läufe von `./gradlew docImages` ergeben dieselben 66 SHA-256-Werte.
  [Biblios](../README.md#handbuch) lokal gebaut. 163 eindeutige IDs,
  721 interne Links ohne fehlendes Ziel und 66 bytegleiche Bilder mit
  Alt-Text. Die drei neuen Abbildungen visuell geprüft.
