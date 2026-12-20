# Etappenprotokoll

## T0 – Hangneigung am 20. Dezember 2026

[Umfang und Prüffälle](roadmap.md#t0--vom-höhenmodell-zur-hangneigung).
Die ursprünglichen Aufrufe unten dokumentieren den damaligen Stand.
Für die aktuelle CLI gelten die [Optionen von T1](roadmap.md#t1--grundlegende-geländeanalyse).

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
