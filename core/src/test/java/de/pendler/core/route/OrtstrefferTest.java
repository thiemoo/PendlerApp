package de.pendler.core.route;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrtstrefferTest {

    private static final Koordinate MUENCHEN = new Koordinate(48.137, 11.575);
    private static final Koordinate AUGSBURG = new Koordinate(48.366, 10.898);
    private static final Koordinate BERLIN = new Koordinate(52.520, 13.405);

    @Test
    void luftlinieIstPlausibel() {
        assertEquals(55, MUENCHEN.luftlinieKm(AUGSBURG), 3);   // ca. 55 km
        assertEquals(504, MUENCHEN.luftlinieKm(BERLIN), 5);    // ca. 504 km
        assertEquals(0, MUENCHEN.luftlinieKm(MUENCHEN), 1e-9);
    }

    @Test
    void naechsterTrefferKommtZuerst() {
        var berlin = new Ortstreffer("Rewe Berlin", BERLIN);
        var augsburg = new Ortstreffer("Rewe Augsburg", AUGSBURG);
        assertEquals(List.of(augsburg, berlin), Ortstreffer.nachEntfernung(List.of(berlin, augsburg), MUENCHEN));
    }

    @Test
    void ohneBezugspunktBleibtReihenfolge() {
        var berlin = new Ortstreffer("Rewe Berlin", BERLIN);
        var augsburg = new Ortstreffer("Rewe Augsburg", AUGSBURG);
        assertEquals(List.of(berlin, augsburg), Ortstreffer.nachEntfernung(List.of(berlin, augsburg), null));
    }

    @Test
    void ungueltigeKoordinatenWerdenAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> new Koordinate(91, 0));
        assertThrows(IllegalArgumentException.class, () -> new Koordinate(0, 181));
    }
}
