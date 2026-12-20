---
name: simplify-change
description: Prüfe Entwürfe und Änderungen in terrain-java vor neuen Abstraktionen und zum Abschluss auf unnötige Komplexität für Bibliothek und Aufrufer.
---

# Änderungen vereinfachen

1. Zeige den Standardaufruf und einen konkreten Aufruf mit abweichenden
   Parametern in Java und CLI. Verfolge den Java-Aufruf
   bis zum Ergebnis. Wo muss der Aufrufer TIFF-Details kennen, Daten
   kopieren, Zwischendateien schreiben oder dieselbe Option zweimal setzen?
2. Prüfe die Parametertabelle gegen beide Aufrufe. Welche Entscheidung
   trifft der Anwender? Streiche wirkungslose Schalter. Trenne unabhängige
   Optionen wie Methode und Einheit. Vermeide ein Enum für alle Kombinationen
   sowie doppelte Vorgaben in API und CLI. Gleiche die Optionen mit
   `raster-java` ab, einschliesslich Schreibweise, Werteformat und
   Indexbasis. Verwende für neue Optionen dasselbe Muster wie `--valid-only`.
3. Prüfe, was sich ersatzlos löschen oder direkt mit JDK und der öffentlichen
   API von `raster-java` ausdrücken lässt. Ein gemeinsamer Methodenaufruf
   kann genügen, wenn etwa Hillshade und VAT dieselbe Neigung brauchen.
   Prüfe, ob dabei auch Methode, Einheit und Randbehandlung übereinstimmen.
4. Lies den ganzen Diff einschliesslich Tests und Dokumentation. Entferne
   doppelte Pfade, reine Durchreichklassen, ungenutzte Optionen und Regeln
   ohne heutigen Zweck. Bewahre fachliche Prüfungen und Regressionstests.
   Begründe verbleibende Komplexität mit dem konkreten Fehler oder Aufwand,
   den sie verhindert.
