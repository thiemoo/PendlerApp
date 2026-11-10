package de.pendler.core.calc;

import de.pendler.core.model.Tankbeleg;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KmStandPruefungTest {

    private static Tankbeleg beleg(Long id, String datum, int km) {
        return new Tankbeleg(id, LocalDate.parse(datum), 50, 25, km, false);
    }

    private static final List<Tankbeleg> VORHANDEN = List.of(
            beleg(1L, "2026-11-04", 150_095),
            beleg(2L, "2026-11-10", 150_500));

    @Test
    void passenderKmStandIstInOrdnung() {
        assertTrue(KmStandPruefung.pruefe(beleg(null, "2026-11-18", 150_980), VORHANDEN).isEmpty());
        assertTrue(KmStandPruefung.pruefe(beleg(null, "2026-11-07", 150_300), VORHANDEN).isEmpty());  // dazwischen
    }

    @Test
    void zahlendreherWirdErkannt() {
        var w = KmStandPruefung.pruefe(beleg(null, "2026-11-18", 15_050), VORHANDEN);
        assertTrue(w.orElseThrow().contains("kleiner als beim früheren Beleg vom 10.11.2026 (150.500 km)"), w.get());
    }

    @Test
    void zuGrosserKmStandVorEinemSpaeterenBelegWirdErkannt() {
        var w = KmStandPruefung.pruefe(beleg(null, "2026-11-07", 151_000), VORHANDEN);
        assertTrue(w.orElseThrow().contains("größer als beim späteren Beleg vom 10.11.2026"), w.get());
    }

    @Test
    void grosserSprungWirdErkannt() {
        var w = KmStandPruefung.pruefe(beleg(null, "2026-11-18", 155_000), VORHANDEN);
        assertTrue(w.orElseThrow().contains("4.500 km"), w.get());
    }

    @Test
    void beimBearbeitenZaehltDerAlteStandNicht() {
        // Beleg 2 wird korrigiert: sein alter Wert darf nicht als Vergleich dienen
        assertTrue(KmStandPruefung.pruefe(beleg(2L, "2026-11-10", 150_520), VORHANDEN).isEmpty());
    }
}
