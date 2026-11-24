package de.pendler.desktop.route;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.pendler.core.route.Bahndienst.Bahnstrecke;
import de.pendler.core.route.Bahndienst.Haltestelle;
import de.pendler.core.route.Polyline;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.DayOfWeek;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Liest gespeicherte Beispielantworten – ohne Netzwerk. */
class TransitousBahndienstTest {

    private final ObjectMapper json = new ObjectMapper();
    private static final String LINIE = "_p~iF~ps|U_ulLnnqC_mqNvxq`@";  // Google-Beispiel, precision 5

    @Test
    void nurEchteHaltestellenWerdenGelesen() throws IOException {
        String antwort = """
                [{"type":"STOP","name":"Landshut Hbf","id":"de-DELFI_de:09261:64","lat":48.54663,"lon":12.136554},
                 {"type":"PLACE","name":"Hbf Landshut","id":"node/1","lat":48.547,"lon":12.136}]""";
        List<Haltestelle> h = TransitousBahndienst.leseHaltestellen(json.readTree(antwort));
        assertEquals(1, h.size());
        assertEquals("Landshut Hbf", h.get(0).name());
        assertEquals("de-DELFI_de:09261:64", h.get(0).id());
    }

    @Test
    void fusswegeZaehlenNichtMit() throws IOException {
        String antwort = """
                {"itineraries":[{"legs":[
                  {"mode":"WALK","from":{"name":"START"},"to":{"name":"Landshut Hbf"},
                   "legGeometry":{"points":"%1$s","precision":5}},
                  {"mode":"REGIONAL_RAIL","displayName":"RE25","from":{"name":"Landshut Hbf"},"to":{"name":"München Hbf"},
                   "legGeometry":{"points":"%1$s","precision":5}}
                ]}]}""".formatted(LINIE);
        Bahnstrecke s = TransitousBahndienst.leseStrecke(json.readTree(antwort));
        assertEquals(1, s.abschnitte().size());
        assertEquals("RE25", s.abschnitte().get(0).linie());
        assertEquals(Polyline.laengeKm(LINIE, 5), s.km(), 1e-9);
    }

    @Test
    void ohneVerbindungGibtEsEineVerstaendlicheMeldung() {
        var e = assertThrows(IOException.class, () -> TransitousBahndienst.leseStrecke(json.readTree("{\"itineraries\":[]}")));
        assertTrue(e.getMessage().contains("Keine Verbindung"));
    }

    @Test
    void abfahrtIstImmerEinWerktagMorgens() {
        var t = TransitousBahndienst.typischeAbfahrt();
        assertNotEquals(DayOfWeek.SATURDAY, t.getDayOfWeek());
        assertNotEquals(DayOfWeek.SUNDAY, t.getDayOfWeek());
        assertEquals(7, t.getHour());
    }
}
