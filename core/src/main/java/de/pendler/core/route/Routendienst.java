package de.pendler.core.route;

import java.io.IOException;
import java.util.List;

/**
 * Ortssuche und Streckenberechnung über einen Online-Dienst.
 * Desktop nutzt OpenStreetMap (Nominatim + OSRM); Android kann später eine eigene Implementierung liefern.
 */
public interface Routendienst {

    /**
     * Sucht Orte zu einer Eingabe (Adresse oder Name wie „Shell“). Mit {@code naheBei} werden Treffer
     * in der Umgebung bevorzugt und nach Entfernung sortiert. Leere Liste, wenn nichts gefunden.
     */
    List<Ortstreffer> suche(String eingabe, Koordinate naheBei) throws IOException;

    /** Fahrstrecke mit dem Auto über alle Punkte in dieser Reihenfolge (mindestens zwei). */
    Route route(List<Koordinate> punkte) throws IOException;
}
