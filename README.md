# Fahrtkosten-Tracker

Was kostet Pendeln im Monat wirklich, wenn man mal mit dem Auto und mal mit dem Zug fährt?
Die App sammelt Tankbelege, Fahrten und den Preis des Deutschland-Tickets und vergleicht die
tatsächlichen Kosten mit „nur Auto“ und „nur Zug“.

## Funktionen

- **Tankbelege** – auch Teilfüllungen; genauer Verbrauch ab zwei Volltankungen, vorher Bordcomputer-Wert
- **Fahrten** – Auto oder Zug, mit Notiz und Häkchen für Privatfahrten
- **Routenrechner** – km aus Stationen berechnen, z. B. Zuhause → Tankstelle → Hochschule
- **Bahnstrecke** – Bahn-km zwischen zwei Bahnhöfen aus dem Fahrplan
- **Auswertung** – Kosten pro Monat, €/km für Auto und Ticket, ab wann sich das Ticket lohnt

## Starten

Voraussetzung: irgendein JDK ab Version 17, z. B. von [Adoptium](https://adoptium.net).
Fehlt das benötigte JDK 21, lädt Gradle es beim ersten Start selbst herunter.

```bash
git clone https://github.com/thiemoo/PendlerApp.git
cd PendlerApp
./gradlew :desktop:run
```

Unter Windows in der Eingabeaufforderung `gradlew :desktop:run` statt `./gradlew …`.

- **IntelliJ:** Ordner als Gradle-Projekt öffnen und `de.pendler.desktop.PendlerApp` starten.
- **VS Code:** Erweiterung „Extension Pack for Java“ installieren, Ordner öffnen und im Terminal
  `./gradlew :desktop:run` ausführen (oder in `PendlerApp.java` auf „Run“ klicken).

Läuft unter Windows, macOS und Linux. Jeder Rechner hat seine eigenen Daten.

## Windows-Programm bauen

```bash
./gradlew :desktop:installExe
```

Nur unter Windows. Baut das Programm (Java ist eingebaut) und installiert es nach
`%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker`. Nach Änderungen einfach erneut ausführen,
vorher die App schließen.

Windows 11 blockiert mit *Smart App Control* die unsignierte `Fahrtkosten-Tracker.exe`. Deshalb die App über eine
Verknüpfung auf das mitgelieferte, signierte Java starten:

- **Ziel:** `%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\runtime\bin\javaw.exe -cp "%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\app\*" de.pendler.desktop.PendlerApp`
- **Ausführen in:** `%LOCALAPPDATA%\Programs\Fahrtkosten-Tracker\app`

## Zum Weitergeben

```bash
./gradlew :desktop:releaseZip
```

Erstellt `desktop/build/release/Fahrtkosten-Tracker-<Version>-windows.zip` mit Programm, eingebautem Java,
der Start-Datei `Fahrtkosten-Tracker starten.bat` und einer `LIESMICH.txt`. Diese ZIP auf GitHub unter
*Releases* hochladen – wer sie herunterlädt, braucht nichts zu installieren. Die Version steht in
`desktop/build.gradle.kts` (`appVersion`).

## Daten

Alles liegt lokal in `~/.pendlerapp/pendler.db` (SQLite). Nur für Routen- und Bahnstrecken werden die
eingegebenen Orte an [OpenStreetMap](https://www.openstreetmap.org) (Nominatim, OSRM) bzw.
[Transitous](https://transitous.org) geschickt – kostenlos, ohne Konto.

## So wird gerechnet

- **Auto pro km** = Verbrauch × Spritpreis des jeweiligen Monats
- **Pendelkosten** = Auto-km × €/km + Ticketpreis
- **Nur Zug** = Ticketpreis
- **Nur Auto** = alle Pendelfahrten mit dem Auto (Zugfahrten mit der Standardstrecke) –
  plus Ticket, wenn es sowieso läuft (Semesterticket)
- **Ticket lohnt sich** ab Ticketpreis ÷ Kosten einer Autofahrt Zugfahrten im Monat
- **Privatfahrten** stehen getrennt und lassen sich in der Auswertung dazuschalten

Die Einzelheiten stehen in [`Kostenrechner`](core/src/main/java/de/pendler/core/calc/Kostenrechner.java).

## Aufbau

| Modul     | Inhalt                                                                  |
|-----------|-------------------------------------------------------------------------|
| `core`    | Rechenlogik und Datenmodell, reines Java 17 – später auch für Android   |
| `desktop` | JavaFX-Oberfläche, SQLite, Anbindung an die Kartendienste               |

Tests: `./gradlew test`
