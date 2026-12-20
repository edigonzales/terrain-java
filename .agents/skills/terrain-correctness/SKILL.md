---
name: terrain-correctness
description: Prüfe Geländealgorithmen, Reliefprodukte und DEM-Verarbeitung in terrain-java auf numerische Korrektheit, NoData, Kachelgrenzen und reproduzierbare Ausgaben.
---

# Geländeauswertungen prüfen

## Sollwerte zuerst

- Lege Verfahren, Einheit, Vorzeichen, Winkelkonvention und Toleranz fest.
  Wähle ein kleines Höhenmodell mit unabhängig berechenbarem Ergebnis.
  Steigt eine Ebene nur nach Osten um 1 m je Meter, beträgt die Neigung
  im Inneren 45°. Die Fallrichtung ist West, also 270° im Uhrzeigersinn
  ab Nord. Prüfe auf einer horizontalen Fläche die undefinierte Exposition.
- Prüfe NoData am Rohwert vor Scale und Offset. Unterscheide gültige Null,
  fehlende Höhe und Lesefehler. Teste ungültige Zentren und Nachbarn getrennt.
  Prüfe Zellbreite und -höhe, Achsenrichtung und Höheneinheit. Vergleiche
  vor Höhendifferenzen auch Rasterlage, CRS und Höhenbezug.

## Parameter einzeln prüfen

- Vergleiche den Standardaufruf mit explizit gesetzten Vorgaben. Ändere
  dann jeweils einen Parameter an einem Beispiel, bei dem er sich auswirkt.
  Eine Rampe trennt Grad von Prozent, eine erhöhte Diagonale Horn von
  zentralen Differenzen. Prüfe auch Ausgabeeinheit und Bandmetadaten.
- Prüfe Grenzwerte, nicht endliche Zahlen und unzulässige Kombinationen.
  Gleiche Java, CLI, Hilfe und Parametertabelle ab. Bei einem Suchradius
  teste Zellzentren auf und neben der Grenze, auch bei rechteckigen Zellen.
- Verwende zwei Bänder mit unterschiedlichen Höhen, Einheiten und
  Skalierungen. Vergleiche den Standard mit `--band 0` und das zweite Band
  mit `--band 1`. Java und CLI reichen den Index unverändert an Raster Java
  weiter. Nur das gewählte Band liefert Höhen und Bandmetadaten. Prüfe
  ungültige Indizes. Nur beim Vergleich mit GDAL um 1 erhöhen.
- Vergleiche ein `--window` mit denselben Zellen über `--bounds`.
  Prüfe angeschnittene Zellen und unzulässige Kombinationen.

## Räumliche Abhängigkeit

- **Lokal oder mit Radius** — Lies die benötigte Nachbarschaft je Achse
  mit und schreibe nur den Kern. Eine 3×3-Operation braucht eine Randzelle.
  Berücksichtige bei verketteten Schritten die gesamte Reichweite.
  Vergleiche die Gesamtrechnung mit mehreren Kachelgrössen, auch an
  Nähten, Ecken, NoData-Lücken und am echten Rasterrand.
- **Randberechnung** — Prüfe bei einer Rampe alle vier Seiten und Ecken
  mit und ohne Randoption. Vergleiche mit einer inneren Lücke, maskierten
  Stützzellen und einer zu schmalen Quelle. Eine BBOX oder Kachelgrenze
  darf keine Randberechnung auslösen.
- **Global** — Ein fester Puffer genügt etwa bei Abflussakkumulation
  nicht. Prüfe einen Abflussweg über mehrere Kacheln und zähle die Beiträge
  am Auslass von Hand nach. Kläre, ob die Zielzelle selbst mitzählt.

## Ergebnis abgleichen

Prüfe Werte und Gültigkeit vor der Farbgebung. Lies bei Dateiausgabe das
Ergebnis erneut und prüfe Grid, Bänder, Einheiten und NoData. Vergleiche
bei CLI-Änderungen mit dem API-Aufruf. Prüfe bei Schreibfehlern, dass
ein bestehendes Ziel unverändert bleibt.

Wähle für externe Vergleiche ein passendes Verfahren, etwa GDAL für
Hangneigung, RVT-Py für Relief, GRASS GIS für Sichtbarkeit oder
WhiteboxTools für Hydrologie. Gleiche Parameter und Randregeln ab.
Nenne Version, Eingabe, gemessene Abweichung und begründete Toleranz.
