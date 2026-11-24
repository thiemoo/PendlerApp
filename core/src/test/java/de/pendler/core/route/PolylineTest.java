package de.pendler.core.route;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PolylineTest {

    /** Beispiel aus der Google-Dokumentation zum Polyline-Format (precision 5). */
    private static final String GOOGLE_BEISPIEL = "_p~iF~ps|U_ulLnnqC_mqNvxq`@";

    @Test
    void googleBeispielWirdRichtigDekodiert() {
        List<Koordinate> p = Polyline.dekodiere(GOOGLE_BEISPIEL, 5);
        assertEquals(3, p.size());
        assertEquals(38.5, p.get(0).lat(), 1e-9);
        assertEquals(-120.2, p.get(0).lon(), 1e-9);
        assertEquals(40.7, p.get(1).lat(), 1e-9);
        assertEquals(-120.95, p.get(1).lon(), 1e-9);
        assertEquals(43.252, p.get(2).lat(), 1e-9);
        assertEquals(-126.453, p.get(2).lon(), 1e-9);
    }

    @Test
    void laengeIstSummeDerAbschnitte() {
        List<Koordinate> p = Polyline.dekodiere(GOOGLE_BEISPIEL, 5);
        double erwartet = p.get(0).luftlinieKm(p.get(1)) + p.get(1).luftlinieKm(p.get(2));
        assertEquals(erwartet, Polyline.laengeKm(GOOGLE_BEISPIEL, 5), 1e-9);
        assertEquals(0, Polyline.laengeKm("", 7), 1e-9);
    }

    @Test
    void hoehererPrecisionWertTeiltStaerker() {
        // gleiche Zeichen, precision 6 statt 5 -> Koordinaten zehnmal kleiner
        assertEquals(3.85, Polyline.dekodiere(GOOGLE_BEISPIEL, 6).get(0).lat(), 1e-9);
    }

    @Test
    void abgeschnitteneLinieWirdAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> Polyline.dekodiere("_p~iF~ps|", 5));
    }
}
