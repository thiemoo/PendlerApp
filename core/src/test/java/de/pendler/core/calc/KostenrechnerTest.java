package de.pendler.core.calc;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.model.Verkehrsmittel;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KostenrechnerTest {

    private static final double EPS = 1e-9;

    private static Tankbeleg beleg(String datum, double betrag, double liter, int km) {
        return new Tankbeleg(null, LocalDate.parse(datum), betrag, liter, km, true);
    }

    private static Tankbeleg teil(String datum, double betrag, double liter, int km) {
        return new Tankbeleg(null, LocalDate.parse(datum), betrag, liter, km, false);
    }

    @Test
    void teilfuellungZwischenVolltankungenWirdGenauGerechnet() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-01", 80, 45, 10_000),
                teil("2026-10-10", 36, 20, 10_500),
                beleg("2026-10-20", 90, 50, 11_000)), List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(Kostenrechner.Grundlage.VOLLTANKUNGEN, r.grundlage());
        assertEquals(7.0, r.verbrauchLiterPro100Km().getAsDouble(), EPS);  // (20 + 50) l / 1000 km
        // 7 l/100 km × Spritpreis Oktober (alle Belege: 206 € / 115 l)
        assertEquals(0.07 * 206 / 115, r.autokostenProKm().getAsDouble(), EPS);
    }

    @Test
    void teilfuellungNachLetzterVolltankungWartetAufDieNaechste() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-01", 80, 45, 10_000),
                beleg("2026-10-20", 126, 70, 11_000),
                teil("2026-10-25", 18, 10, 11_500)), List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(Kostenrechner.Grundlage.VOLLTANKUNGEN, r.grundlage());
        assertEquals(7.0, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
    }

    @Test
    void ohneZweiVolltankungenWirdGeschaetzt() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-01", 80, 45, 10_000),
                teil("2026-10-10", 36, 20, 10_500)), List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(Kostenrechner.Grundlage.SCHAETZUNG, r.grundlage());
        assertEquals(4.0, r.verbrauchLiterPro100Km().getAsDouble(), EPS);

        var nurTeil = new Kostenrechner(List.of(
                teil("2026-10-01", 30, 20, 10_000),
                teil("2026-10-10", 36, 20, 10_400)), List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(Kostenrechner.Grundlage.SCHAETZUNG, nurTeil.grundlage());
        assertEquals(5.0, nurTeil.verbrauchLiterPro100Km().getAsDouble(), EPS);
    }

    private static Fahrt fahrt(String datum, Verkehrsmittel vm, double km) {
        return new Fahrt(null, LocalDate.parse(datum), vm, km, "");
    }

    private static Ticketpreis preis(String ab, double eur) {
        return new Ticketpreis(null, LocalDate.parse(ab), eur);
    }

    @Test
    void ohneZweiBelegeSindAutokostenUnbekannt() {
        var r = new Kostenrechner(List.of(beleg("2026-10-01", 70, 40, 10_000)), List.of(), List.of(), Einstellungen.STANDARD);
        assertTrue(r.autokostenProKm().isEmpty());
        assertTrue(r.verbrauchLiterPro100Km().isEmpty());
        assertFalse(r.auswerten(YearMonth.of(2026, 10)).autokostenBekannt());
    }

    @Test
    void volltankMethodeIgnoriertErstenBeleg() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-20", 60, 35, 10_700),  // Reihenfolge egal, sortiert wird nach km
                beleg("2026-10-01", 99, 99, 10_000),
                beleg("2026-10-10", 40, 25, 10_300)), List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(60.0 / 700 * 100, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
        // Verbrauch (60 l / 700 km) × Spritpreis Oktober (199 € / 159 l)
        assertEquals(60.0 / 700 * 199 / 159, r.autokostenProKm().getAsDouble(), EPS);
    }

    @Test
    void ticketpreisNimmtDenDamalsGueltigenPreis() {
        var r = new Kostenrechner(List.of(), List.of(), List.of(
                preis("2026-01-01", 43),
                preis("2025-01-01", 38.47)), Einstellungen.STANDARD);
        assertEquals(0, r.ticketpreisFuer(YearMonth.of(2024, 12)), EPS);
        assertEquals(38.47, r.ticketpreisFuer(YearMonth.of(2025, 6)), EPS);
        assertEquals(43, r.ticketpreisFuer(YearMonth.of(2026, 1)), EPS);
        assertEquals(43, r.ticketpreisFuer(YearMonth.of(2026, 11)), EPS);
    }

    @Test
    void preisAbMonatsmitteGiltSchonFuerDiesenMonat() {
        var r = new Kostenrechner(List.of(), List.of(), List.of(preis("2026-03-15", 43)), Einstellungen.STANDARD);
        assertEquals(0, r.ticketpreisFuer(YearMonth.of(2026, 2)), EPS);
        assertEquals(43, r.ticketpreisFuer(YearMonth.of(2026, 3)), EPS);
    }

    @Test
    void monatsauswertungVergleichtMitNurAutoUndNurZug() {
        var r = new Kostenrechner(
                List.of(beleg("2026-10-01", 50, 30, 10_000), beleg("2026-10-30", 100, 50, 11_000)),
                List.of(
                        fahrt("2026-11-02", Verkehrsmittel.AUTO, 40),
                        Fahrt.zug(null, LocalDate.parse("2026-11-03"), "Hochschule"),
                        fahrt("2026-11-04", Verkehrsmittel.AUTO, 40),
                        fahrt("2026-10-31", Verkehrsmittel.AUTO, 999)),  // anderer Monat
                List.of(preis("2026-01-01", 43)),
                Einstellungen.mitStandardstrecke(50));  // Standardstrecke: so weit wäre die Zugfahrt mit dem Auto

        Monatsauswertung m = r.auswerten(YearMonth.of(2026, 11));
        assertTrue(m.autokostenBekannt());
        assertEquals(0.10, m.autokostenProKm(), EPS);
        assertEquals(80, m.autoKm(), EPS);
        assertEquals(2, m.autoFahrten());
        assertEquals(1, m.zugFahrten());
        assertEquals(8, m.autokosten(), EPS);
        assertEquals(43, m.ticketpreis(), EPS);
        assertEquals(51, m.gesamtkosten(), EPS);
        assertEquals(13, m.nurAuto(), EPS);  // (80 Auto-km + 1 Zugfahrt × 50 km) × 0,10 €
        assertEquals(43, m.nurZug(), EPS);
        assertEquals(43, m.ticketProZugfahrt(), EPS);
        assertEquals(5, m.autokostenProPendelfahrt(), EPS);              // 50 km × 0,10 €
        assertEquals(9, m.zugfahrtenBisTicketSichLohnt().getAsInt());  // 43 € / 5 € = 8,6
        assertEquals(2.0 / 3, m.anteilAutoFahrten(), EPS);
    }

    @Test
    void zugfahrtenHabenOptionaleKm() {
        assertEquals(37, new Fahrt(null, LocalDate.now(), Verkehrsmittel.ZUG, 37, "").km(), EPS);
        assertFalse(Fahrt.zug(null, LocalDate.now(), null).kmBekannt());
        assertThrows(IllegalArgumentException.class, () -> new Fahrt(null, LocalDate.now(), Verkehrsmittel.ZUG, -1, ""));
        assertEquals(0, Fahrt.zug(null, LocalDate.now(), null).km(), EPS);
    }

    @Test
    void alleMonateLaufenVomErstenEintragBisHeute() {
        var r = new Kostenrechner(List.of(),
                List.of(fahrt("2026-09-10", Verkehrsmittel.ZUG, 30)),
                List.of(preis("2026-08-01", 43)), Einstellungen.STANDARD);
        List<Monatsauswertung> monate = r.alleMonate(YearMonth.of(2026, 11));
        assertEquals(List.of(YearMonth.of(2026, 8), YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11)),
                monate.stream().map(Monatsauswertung::monat).toList());
        assertTrue(monate.stream().allMatch(m -> m.ticketpreis() == 43));
    }

    @Test
    void ohneDatenGibtEsKeineMonate() {
        assertTrue(new Kostenrechner(List.of(), List.of(), List.of(), Einstellungen.STANDARD).alleMonate(YearMonth.of(2026, 11)).isEmpty());
    }

    @Test
    void ungueltigeEingabenWerdenAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> beleg("2026-11-01", 0, 30, 100));
        assertThrows(IllegalArgumentException.class, () -> fahrt("2026-11-01", Verkehrsmittel.AUTO, 0));
        assertThrows(NullPointerException.class, () -> new Fahrt(null, LocalDate.now(), null, 10, ""));
    }

    @Test
    void notizIstOptionalUndWirdGetrimmt() {
        assertEquals("", new Fahrt(null, LocalDate.now(), Verkehrsmittel.AUTO, 10, null).notiz());
        assertFalse(new Fahrt(null, LocalDate.now(), Verkehrsmittel.AUTO, 10, "   ").hatNotiz());
        assertEquals("Hochschule", new Fahrt(null, LocalDate.now(), Verkehrsmittel.ZUG, 10, "  Hochschule ").notiz());
    }

    // ---------- Startwerte laut Bordcomputer ----------

    private static final Einstellungen BORDCOMPUTER_6_5 = new Einstellungen(40, 0, 6.5, 1.80);

    @Test
    void ohneBelegeRechnetBordcomputerMitStartSpritpreis() {
        var r = new Kostenrechner(List.of(), List.of(fahrt("2026-11-02", Verkehrsmittel.AUTO, 100)), List.of(), BORDCOMPUTER_6_5);
        assertEquals(Kostenrechner.Grundlage.BORDCOMPUTER, r.grundlage());
        assertEquals(6.5, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
        assertEquals(0.065 * 1.80, r.autokostenProKm().getAsDouble(), EPS);
        assertEquals(6.5 * 1.80, r.auswerten(YearMonth.of(2026, 11)).autokosten(), EPS);  // 100 km
    }

    @Test
    void sobaldEsEinenBelegGibtZaehltDessenSpritpreis() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-01", 80, 40, 10_000),           // 2,00 €/l
                teil("2026-11-03", 39, 20, 10_400)),            // 1,95 €/l – neuester Beleg
                List.of(), List.of(), BORDCOMPUTER_6_5);
        assertEquals(Kostenrechner.Grundlage.BORDCOMPUTER, r.grundlage());  // Bordcomputer schlägt die Schätzung
        assertEquals(0.065 * 1.95, r.autokostenProKm().getAsDouble(), EPS);
    }

    @Test
    void zweiVolltankungenLoesenDenBordcomputerAb() {
        var r = new Kostenrechner(List.of(
                beleg("2026-10-01", 80, 45, 10_000),
                beleg("2026-10-20", 126, 70, 11_000)), List.of(), List.of(), BORDCOMPUTER_6_5);
        assertEquals(Kostenrechner.Grundlage.VOLLTANKUNGEN, r.grundlage());
        assertEquals(7.0, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
    }

    @Test
    void bordcomputerOhneSpritpreisKenntVerbrauchAberKeineKosten() {
        var r = new Kostenrechner(List.of(), List.of(), List.of(), new Einstellungen(40, 0, 6.5, 0));
        assertEquals(6.5, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
        assertTrue(r.autokostenProKm().isEmpty());
    }

    @Test
    void unplausibleStartwerteWerdenAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> new Einstellungen(40, 0, 65, 0));   // 65 l/100 km
        assertThrows(IllegalArgumentException.class, () -> new Einstellungen(40, 0, 0, 179)); // Cent statt Euro
    }
}
