package de.pendler.core.route;

import java.io.IOException;
import java.util.List;

/**
 * Haltestellensuche und Bahnstrecke über einen Fahrplan-Dienst.
 * Desktop nutzt Transitous; Android kann später eine eigene Implementierung liefern.
 */
public interface Bahndienst {

    /** Eine Haltestelle bzw. ein Bahnhof. {@code id} ist die Kennung des Dienstes (für genaue Verbindungen). */
    record Haltestelle(String id, String name, Koordinate koordinate) {
        @Override
        public String toString() {
            return name;
        }
    }

    /** Ein Abschnitt in einem Verkehrsmittel, z. B. „RE25 Landshut Hbf → München Hbf, 75,8 km“. */
    record Abschnitt(String linie, String von, String nach, double km) {
    }

    /** Verbindung mit den gefahrenen km (ohne Fußwege). */
    record Bahnstrecke(double km, List<Abschnitt> abschnitte) {
        public Bahnstrecke {
            abschnitte = List.copyOf(abschnitte);
        }
    }

    /** Sucht Haltestellen zu einem Namen, z. B. „Landshut Hbf“. Leere Liste, wenn nichts gefunden. */
    List<Haltestelle> sucheHaltestelle(String name) throws IOException;

    /** Km einer typischen Verbindung zwischen zwei Haltestellen, berechnet aus dem Streckenverlauf. */
    Bahnstrecke strecke(Haltestelle von, Haltestelle nach) throws IOException;
}
