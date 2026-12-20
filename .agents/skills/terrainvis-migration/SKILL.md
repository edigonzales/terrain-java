---
name: terrainvis-migration
description: Überführe einzelne Verfahren aus terrainvis in die Java-API und CLI von terrain-java, einschliesslich der Umstellung von GeoTools und ImageIO-Ext auf raster-java.
---

# Ein Verfahren aus terrainvis übernehmen

1. Verfolge im Quellstand von `terrainvis` einen konkreten Aufruf von
   den Vorgaben bis zur Ausgabe. Ordne in der Parametertabelle alte Optionen
   und wirksame Preset-Werte den neuen Aufrufen oder festen Regeln zu.
   Begründe entfallene Optionen und geänderte Vorgaben. Prüfe bei Radien
   die Umrechnung von Pixeln in Meter am Quellgrid. Halte Revision und
   Ergebnisse fest. Prüfe bei Codeübernahmen Herkunft und Lizenzhinweise.
2. Isoliere den Rechenkern. Prüfe bei RVT sowohl `RvtRenderer` als auch
   `RvtDefaults`. Trenne Rohwerte, Streckung und Byte-Ausgabe. Vergleiche
   bei VAT Neigung, Hillshade, Sky-View Factor und positive Openness vor
   dem Mischen. Prüfe für `combined` auch die Gewichtung von `general`
   und `flat`. Behandle bei Occlusion Raytracing
   (`ExactTileProcessor`) und Horizontnäherung (`HorizonApproxProcessor`)
   als unterschiedliche Verfahren.
3. Prüfe die öffentliche API der eingesetzten `raster-java`-Version.
   Nutze etwa `RasterSource.readBands` für Fenster, `RasterOperations.align`
   für explizite Ausrichtung und `RasterWriter.Tiles` für berechnete Ausgaben.
   Halte den Reader bis zum letzten Zugriff offen. Prüfe bei COG-Overviews,
   ob wiederholte Fensterabfragen dieselben Werte liefern.
4. Vergleiche altes und neues Ergebnis bei gleichen Eingaben. Kläre
   Abweichungen anhand unabhängiger Sollwerte. Dokumentiere beabsichtigte
   Änderungen an Verfahren, Standardwerten oder Aufrufen. Benenne fehlende
   Rasterfunktionen konkret.
