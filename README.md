# Fahrtkosten-Tracker

Was kostet Pendeln im Monat wirklich, wenn man mal Auto, mal Zug fährt?
Version 1: Tankbelege, Deutschland-Ticket, Fahrten, Auswertung.

## Starten

```bash
./gradlew :desktop:run
```

In IntelliJ: Ordner als Gradle-Projekt öffnen, dann `de.pendler.desktop.PendlerApp` starten.

Als Windows-Programm (mit eingebautem Java, kein IntelliJ nötig):

```bash
./gradlew :desktop:installExe
```

Das installiert `Fahrtkosten-Tracker.exe` nach `%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker`.
Nach Code-Änderungen einfach erneut ausführen – eine Desktop-Verknüpfung dorthin bleibt gültig
(die App vorher schließen).
Tests: `./gradlew test`

Die Daten liegen in `~/.pendlerapp/pendler.db` (SQLite). Andere Datei: JVM-Option `-Dpendler.db=pfad/zur.db`.

## Module

| Modul     | Inhalt                                                                                   |
|-----------|------------------------------------------------------------------------------------------|
| `core`    | Modelle, `Kostenrechner`, `PendlerRepository` (Interface). Reines Java 17, keine Abhängigkeiten – später für Android. |
| `desktop` | JavaFX-Oberfläche (5 Screens), `SqliteRepository` über sqlite-jdbc.                      |

## Routenrechner

Auf dem Fahrt-Screen berechnet „Route berechnen …“ die gefahrenen km aus mehreren Stationen
(z. B. Zuhause → Shell → Rewe → Hochschule → Zuhause). Genutzt wird OpenStreetMap ohne Konto:
Ortssuche über [Nominatim](https://nominatim.org/), Strecke über den [OSRM](https://project-osrm.org/)-Demoserver.
Nominatim erlaubt höchstens eine Anfrage pro Sekunde; die App wartet entsprechend und merkt sich Suchergebnisse.
Häufige Orte lassen sich mit ★ speichern (Verwaltung in den Einstellungen).
Die eingegebenen Stationen werden an diese Dienste geschickt, alle anderen Daten bleiben lokal.

## Rechenregeln

- **Verbrauch und €/km:** Belege nach km-Stand sortiert, jeder Beleg ist „voll“ oder „teil“ getankt.
  - **Genau** ab zwei Volltankungen: von der ersten bis zur letzten Volltankung. Teilfüllungen dazwischen
    zählen voll mit; Teilfüllungen nach der letzten Volltankung warten auf die nächste.
  - **Bordcomputer** sonst, wenn in den Einstellungen ein Verbrauch steht: Verbrauch × Spritpreis
    (Preis vom neuesten Tankbeleg, ohne Beleg der Start-Spritpreis aus den Einstellungen).
  - **Schätzung** sonst: vom ersten bis zum letzten Beleg. Fehler höchstens eine Tankfüllung, wird mit jedem km kleiner.
  - Liter und Beträge zählen jeweils ab dem Beleg nach dem Startbeleg (dessen Sprit wurde vorher verfahren).
  - Unter zwei Belegen sind Verbrauch und €/km unbekannt (Anzeige „–“).
- **Autokosten pro km** = Summe Tankbelege / Δ km — Durchschnitt über alle Belege.
- **Ticket** zählt jeden Monat voll mit dem Preis, der in dem Monat galt (jüngster Eintrag mit Gültig-ab ≤ Monatsende).
- **Zugfahrten haben keine km** – das Ticket kostet pauschal, gezählt werden nur die Fahrten.
- **Monatskosten** = Auto-km × €/km + Ticketpreis.
  **Nur Auto** = (Auto-km + Zugfahrten × Standardstrecke) × €/km. **Nur Zug** = Ticketpreis.
- **Ticket pro Zugfahrt** = Ticketpreis / Zugfahrten im Monat, zum Vergleich mit Standardstrecke × €/km.
- Auto-Fixkosten werden schon gespeichert, fließen aber erst in Version 2 in die Auswertung ein.
