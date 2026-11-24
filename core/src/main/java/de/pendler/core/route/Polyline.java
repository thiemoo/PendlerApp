package de.pendler.core.route;

import java.util.ArrayList;
import java.util.List;

/**
 * Kodierte Polylinie (Google-Format), wie sie Routing-Dienste für Streckenverläufe liefern.
 * Damit lässt sich die tatsächlich gefahrene Gleislänge berechnen.
 */
public final class Polyline {

    private Polyline() {
    }

    /** Dekodiert die Punkte; {@code precision} = Nachkommastellen (5 bei Google, 6 oder 7 bei Transitous). */
    public static List<Koordinate> dekodiere(String kodiert, int precision) {
        double faktor = Math.pow(10, precision);
        List<Koordinate> punkte = new ArrayList<>();
        int i = 0;
        long lat = 0, lon = 0;
        while (i < kodiert.length()) {
            long[] delta = new long[2];
            for (int k = 0; k < 2; k++) {
                long wert = 0;
                int shift = 0, b;
                do {
                    if (i >= kodiert.length()) throw new IllegalArgumentException("Polylinie ist unvollständig");
                    b = kodiert.charAt(i++) - 63;
                    wert |= (long) (b & 0x1f) << shift;
                    shift += 5;
                } while (b >= 0x20);
                delta[k] = (wert & 1) != 0 ? ~(wert >> 1) : (wert >> 1);
            }
            lat += delta[0];
            lon += delta[1];
            punkte.add(new Koordinate(lat / faktor, lon / faktor));
        }
        return punkte;
    }

    /** Länge der Linie in km (Summe der Abstände aufeinanderfolgender Punkte). */
    public static double laengeKm(String kodiert, int precision) {
        List<Koordinate> p = dekodiere(kodiert, precision);
        double km = 0;
        for (int i = 1; i < p.size(); i++) km += p.get(i - 1).luftlinieKm(p.get(i));
        return km;
    }
}
