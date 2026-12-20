---
name: terrain-performance
description: Untersuche Laufzeit, Speicher und Parallelität von Geländealgorithmen und gekachelter Rasterverarbeitung in terrain-java.
---

# Terrain-Performance messen

1. Formuliere die vermutete Ursache und wähle einen Vergleichsstand.
   Halte Ausschnitt, Auflösung, Radius, Strahlen- oder Richtungszahl und
   Ausgabe gleich. Prüfe vor der Zeitmessung Werte und NoData.
   Für eine wählbare Näherung variiere separat jeweils einen Parameter
   wie die Strahlzahl. Berichte Fehler gegen die Referenz und Laufzeit
   zusammen, auch für den vorgeschlagenen Standardwert.
2. Trenne Lesen, Berechnung und Schreiben. Ermittle bei Kacheln das
   Verhältnis gelesener zu ausgegebenen Zellen einschliesslich Puffer
   und wiederholter Zugriffe für Overviews. Prüfe bei Parallelität die
   gleichzeitig gehaltenen Fenster und die Gesamtzahl aktiver Threads.
3. Miss einen vollständigen Lauf, etwa mit einem festen Ausschnitt aus
   swissALTI3D für Gelände oder swissSURFACE3D Raster für Occlusion.
   Halte Umgebung, Cache-Zustand, Aufwärmphase, Wiederholungen, Streuung,
   Laufzeit, Ausgabezellen pro Sekunde und Spitzenspeicher fest.
4. Prüfe zuerst, welche Berechnungen, Kopien oder Lesezugriffe entfallen
   können. Behalte die einfachste Variante, deren Nutzen die Messung belegt.
