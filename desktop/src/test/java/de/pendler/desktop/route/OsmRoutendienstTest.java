package de.pendler.desktop.route;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.pendler.core.route.Koordinate;
import de.pendler.core.route.Ortstreffer;
import de.pendler.core.route.Route;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Liest gespeicherte Beispielantworten – ohne Netzwerk. */
class OsmRoutendienstTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void nominatimAntwortWirdGelesen() throws IOException {
        String antwort = """
                [{"place_id":1,"lat":"48.1371079","lon":"11.5753822","display_name":"Marienplatz, Altstadt, München, Bayern, Deutschland"},
                 {"place_id":2,"lat":"52.5","lon":"13.4","display_name":"Irgendwo, Berlin"}]""";
        List<Ortstreffer> t = OsmRoutendienst.leseNominatim(json.readTree(antwort));
        assertEquals(2, t.size());
        assertEquals("Marienplatz, Altstadt, München, Bayern, Deutschland", t.get(0).beschreibung());
        assertEquals(new Koordinate(48.1371079, 11.5753822), t.get(0).koordinate());
    }

    @Test
    void leereNominatimAntwortGibtKeineTreffer() throws IOException {
        assertTrue(OsmRoutendienst.leseNominatim(json.readTree("[]")).isEmpty());
    }

    @Test
    void osrmAntwortLiefertGesamtUndAbschnitteInKm() throws IOException {
        String antwort = """
                {"code":"Ok","routes":[{"distance":31250.4,"duration":1900,
                  "legs":[{"distance":1200.4},{"distance":30050.0}]}],"waypoints":[]}""";
        Route r = OsmRoutendienst.leseOsrm(json.readTree(antwort));
        assertEquals(31.2504, r.gesamtKm(), 1e-9);
        assertEquals(2, r.abschnitteKm().size());
        assertEquals(1.2004, r.abschnitteKm().get(0), 1e-9);
        assertEquals(30.05, r.abschnitteKm().get(1), 1e-9);
    }

    @Test
    void osrmFehlerWirdGemeldet() {
        var e = assertThrows(IOException.class, () -> OsmRoutendienst.leseOsrm(
                json.readTree("{\"code\":\"NoRoute\",\"message\":\"Impossible route between points\"}")));
        assertTrue(e.getMessage().contains("Impossible route"));
    }
}
