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

**Smart App Control (Windows 11)** blockiert die `.exe`, weil sie nicht signiert ist, und nach jedem Neubau
erneut. Deshalb legt `installExe` das signierte `javaw.exe` des JDK mit in den Programmordner. Die
Desktop-Verknüpfung startet die App darüber, ohne die unsignierte `.exe`:

- Ziel: `%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\runtime\bin\javaw.exe`
- Argumente: `-cp "%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\app\*" de.pendler.desktop.PendlerApp`
- Ausführen in: `%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\app`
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

- **Verbrauch (l/100 km):** Belege nach km-Stand sortiert, jeder Beleg ist „voll“ oder „teil“ getankt.
  - **Genau** ab zwei Volltankungen: Liter von der ersten bis zur letzten Volltankung. Teilfüllungen dazwischen
    zählen voll mit; Teilfüllungen nach der letzten Volltankung warten auf die nächste.
  - **Bordcomputer** sonst, wenn in den Einstellungen ein Verbrauch steht.
  - **Schätzung** sonst: vom ersten bis zum letzten Beleg. Fehler höchstens eine Tankfüllung, wird mit jedem km kleiner.
  - Liter zählen jeweils ab dem Beleg nach dem Startbeleg (dessen Sprit wurde vorher verfahren).
- **Autokosten pro km** = Verbrauch × Spritpreis **des jeweiligen Monats**, damit alte Monate nicht teurer werden,
  wenn Sprit später teurer wird. Spritpreis eines Monats: Durchschnitt (€/l) der Belege in diesem Monat,
  sonst der letzte Beleg davor, sonst der Start-Spritpreis aus den Einstellungen, sonst der erste Beleg danach.
- **km-Stand-Prüfung:** Ist der km-Stand kleiner als bei einem früheren Beleg, größer als bei einem späteren
  oder liegen mehr als 3.000 km dazwischen, fragt die App vor dem Speichern nach (wahrscheinlicher Tippfehler).
- **Ticket** zählt jeden Monat voll mit dem Preis, der in dem Monat galt (jüngster Eintrag mit Gültig-ab ≤ Monatsende).
  Gekündigt: Preis 0 € ab dem Kündigungsdatum eintragen.
- **Bahn-km sind optional** – das Ticket kostet pauschal, gezählt werden die Fahrten. Mit Bahn-km zeigt die
  Auswertung zusätzlich den Ticketpreis pro Bahn-km (nur wenn alle Zugfahrten des Monats km haben).
  „Bahnstrecke berechnen“ holt eine typische Werktagsverbindung um 7:30 Uhr von
  [Transitous](https://transitous.org) und berechnet die km aus dem Streckenverlauf (Fußwege zählen nicht).
  Für „nur Auto“ zählen Pendel-Zugfahrten weiter mit der Standardstrecke (Straße); private Zugfahrten mit
  Bahn-km gehen in der Ansicht „Mit Privatfahrten“ mit ihren km in „nur Auto“ ein (Näherung Bahn-km ≈ Straßen-km).
- **Privatfahrten** (Häkchen pro Fahrt, z. B. Ausflug nach Nürnberg) zählen nicht zum Pendeln und stehen getrennt;
  alle folgenden Werte enthalten nur Pendelfahrten. In der Auswertung schaltet „Mit Privatfahrten“ sie dazu:
  private Autofahrten zählen mit ihrem Sprit in allen Szenarien (auch bei „nur Zug“, weil sie nicht mit dem Zug
  gingen), private Zugfahrten senken den Ticketpreis pro Fahrt, gehen aber nicht in „nur Auto“ ein (Strecke unbekannt).
- **Pendelkosten** = Auto-km × €/km + Ticketpreis.
- **Nur Zug** = Ticketpreis.
- **Nur Auto** = (Auto-km + Zugfahrten × Standardstrecke) × €/km, plus Ticketpreis, wenn in den Einstellungen
  „Ticket läuft sowieso“ (z. B. Semesterticket) angehakt ist. Dann ist „nur Zug“ immer am günstigsten, und die
  Übersicht zeigt die **Mehrkosten durch das Auto**.
- **Kündbares Ticket:** lohnt sich ab ⌈Ticketpreis / (Standardstrecke × €/km)⌉ Pendel-Zugfahrten im Monat.
- **Ticket pro Zugfahrt** = Ticketpreis / Pendel-Zugfahrten im Monat.
- Auto-Fixkosten werden schon gespeichert, fließen aber erst in Version 2 in die Auswertung ein.
