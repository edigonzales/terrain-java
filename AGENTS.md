# Terrain Java

Ziel ist eine kleine Java-Bibliothek für die Analyse digitaler Höhenmodelle,
Reliefdarstellung und topografische Hydrologie. Die öffentliche Java-API ist
das Hauptprodukt. Die CLI `terrain` übersetzt Argumente in API-Aufrufe und
meldet Ergebnisse und Fehler.

Der [Etappenplan](docs/roadmap.md) beschreibt Umfang, Reihenfolge und
Abnahme. Bearbeite nur die beauftragten Etappen.

## Einfachheit ist ein Abnahmekriterium

- Wähle die einfachste fachlich korrekte Lösung für Bibliothek und Aufrufer.
- Streiche Überflüssiges konsequent. Jede Abstraktion, Abhängigkeit und
  Buildaufgabe braucht einen heutigen Nutzer oder einen belegbaren Grund.
  Nutze ein einzelnes Gradle-Projekt mit Groovy DSL. Keine Plugin-Architektur,
  Pipeline-Sprache oder Infrastruktur für mögliche spätere Funktionen.
- Lehne unzulässige Eingaben eindeutig ab. Keine stillen Ersatzwerte,
  versteckten Umrechnungen oder unvollständigen Ausgabedateien.

## Parameter und Transparenz

- Gib Anwendern die Wahl, wenn sie die fachliche Aussage, die
  Reproduzierbarkeit oder das Verhältnis von Genauigkeit zu Laufzeit
  beeinflusst. Halte reine Implementierungsdetails intern. Dokumentiere
  auch feste Annahmen, Formeln, Näherungen und Grenzen.
- Plane je Etappe eine Parametertabelle. Nenne je Verfahren Bedeutung,
  Einheit, gültige Werte und Kombinationen, Standardwert oder Pflichtangabe.
  Bevorzuge physikalische Einheiten. Lege die Werte von Presets offen.
- Halte den Standardaufruf kurz. Nutze benannte Java-Methoden, bei Bedarf
  kleine verfahrensspezifische Records. Keine universelle Konfiguration.
  Die CLI übernimmt Optionen, Vorgaben und Validierung der Java-API.
- Prüfe für jeden öffentlichen Parameter seine Wirkung mit einem gezielten
  Test. Vergleiche Standardaufruf, explizite Vorgaben und Fehlereingaben.
- Übernimm gemeinsame Optionen exakt aus `raster-java`. Prüfe `RasterCli`
  und die Hilfe auf Namen, Argumentfolge, Einheiten und Standardwerte.
  Verwende zwei führende Bindestriche, Kleinbuchstaben und Bindestriche
  zwischen Wörtern. Keine Kurzformen oder Unterstrich-Aliasse.
- `--bounds` bezeichnet Quellkoordinaten, `--window` ein Pixelfenster.
  Indizes beginnen in Java und CLI bei 0. Ab T1 wählt `--band` das
  Höhenband, Standard 0. Bei mehreren Eingaben die Auswahl je Quelle
  ermöglichen. Unterscheide Quellrand, Datenlücken und Ausgabegrenzen.
  Erlaube eine Randnäherung nur auf ausdrücklichen Wunsch.

## Fachliche Grenzen

- Konsolidiere zuerst die Verfahren aus `terrainvis`, insbesondere
  Ambient Occlusion und archäologische Reliefdarstellungen wie VAT. Gliedere
  API und CLI nach Aufgabe, etwa `morphometry` und `relief`. Lege einen
  Bereich erst mit seiner ersten beauftragten Funktion an.
- Trenne Berechnung und Darstellung. Hangneigung in Grad bleibt ein
  numerisches Raster. VAT kombiniert solche Ergebnisse nach einem fachlich
  definierten Rezept. Farbverläufe und generisches Blending gehören zu
  `raster-java`.
- Nutze `raster-java` für Rastermodell, Fenster, Ausrichtung und Datei-I/O
  sowie `crs-java` für Koordinaten- und Höhenbezug. Die Erzeugung von
  Höhenmodellen aus Punktwolken bleibt bei `pointcloud-java`. Hydraulische
  Simulation liegt ausserhalb des Projekts.
- Verarbeite lokale Verfahren mit gepufferten Fenstern und begrenztem
  Speicher. Plane globale Verarbeitung erst für ein Verfahren, das sie
  braucht, etwa die Abflussakkumulation.

## Dokumentation und Beispiele

- Führe die Dokumentation mit jeder Änderung nach. Prüfe README, Javadoc,
  CLI-Hilfe, Handbuch und Beispiele zusammen. Entferne veraltete Angaben,
  Aufrufe und Bilder. Halte geplante Funktionen in der Roadmap.
- Pflege das englische AsciiDoc-Handbuch mit Thoth Biblios wie bei den
  Hop-Plugins. `docs/biblios.yml` baut `docs/master.adoc` als eine Seite.
  Binde Einstieg, Referenz nach Fachgebiet und `docs/recipes/index.adoc`
  mit den Rezepten in dieser Reihenfolge ein. Nutze stabile Anker und
  verlinke Referenz und Rezepte gegenseitig.
- Gib jedem Algorithmus **ein bis drei bebilderte Beispiele** nach dem
  [GeoScript-Cookbook](https://geoscript.github.io/geoscript-groovy/cookbook/1.20.0/index.html).
  Gruppiere nach Fachgebiet und Aufgabe. Java und CLI für dieselbe Aufgabe
  zählen als ein Beispiel. Beginne mit dem Standardfall. Zeige Varianten
  nur, wenn sie eine weitere fachliche Frage beantworten.
- Zeige je Rezept Ziel, reproduzierbare Eingabe, ausführbaren Java-Code
  unter `examples/`, passenden CLI-Aufruf und ein überprüfbares Ergebnis.
  Erzeuge die Abbildung aus dem tatsächlichen Lauf. Lege sie lokal unter
  `docs/images/` ab, mit Alt-Text, Bildlegende und relevanten Einheiten.
- Erzeuge **sämtliche Handbuchbilder mit `./gradlew docImages`**. Nimm
  jedes neue Bild im selben Schritt in den Generator auf. Verwende feste
  synthetische Eingaben und kleine lokale Realdatenausschnitte mit Quelle.
  Nutze einheitliche Skalen für Vergleiche, Schrift und Bildgrössen.
  Keine manuellen Nacharbeiten, Downloads im Generator oder zusätzlichen
  Laufzeitabhängigkeiten. Prüfe zwei Läufe auf identische Bilddateien.
- Führe betroffene Beispiele aus und baue das [Handbuch](README.md#handbuch)
  aus dem Arbeitsbaum. Prüfe Werte, Bilder, Anker und Navigation in der
  gerenderten Ausgabe. Benenne offen, was ungeprüft bleibt.

## Arbeitsweise

- Prüfe Auftrag, Git-Stand, Aufrufer und Tests. Bewahre fremde Änderungen.
  Beschränke Änderungen auf den Auftrag. Benenne nötige Anpassungen in
  anderen Repositories.
- Prüfe Ergebnisse mit kleinen lokalen JUnit-Tests. Nutze vorhandene
  Gradle-Aufgaben und Berichte. Externe GIS-Werkzeuge dienen nur dem
  Vergleich. Standardtests laufen ohne sie und ohne Realdatendownloads.
- Berichte knapp, was sich ändert, wie es geprüft wurde und
  welche Abweichungen oder Prüflücken bleiben.

## Skills

Nutze die verlinkten Skills, wenn die jeweilige Aufgabe ansteht.

- [simplify-change](.agents/skills/simplify-change/SKILL.md) vor neuen Abstraktionen und beim Prüfen des Diffs.
- [terrainvis-migration](.agents/skills/terrainvis-migration/SKILL.md) beim Übernehmen bestehender Verfahren.
- [terrain-correctness](.agents/skills/terrain-correctness/SKILL.md) bei Änderungen an Berechnung, Rasterverarbeitung oder Ausgabe.
- [terrain-performance](.agents/skills/terrain-performance/SKILL.md) bei Optimierungen und Leistungsmessungen.
