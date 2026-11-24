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

/** Privatfahrten, „Ticket läuft sowieso“, Break-even und Spritpreis pro Monat. */
class PendelVergleichTest {

    private static final double EPS = 1e-9;
    private static final YearMonth NOV = YearMonth.of(2026, 11);

    // Verbrauch 5 l/100 km laut Bordcomputer, Sprit 2 €/l  ->  0,10 €/km, Standardstrecke 60 km -> 6 € pro Pendelfahrt
    private static final Einstellungen KUENDBAR = new Einstellungen(60, 0, 5, 2.0, false);
    private static final Einstellungen SEMESTERTICKET = KUENDBAR.mitTicketLaeuftSowieso(true);
    private static final List<Ticketpreis> TICKET_43 = List.of(new Ticketpreis(null, LocalDate.of(2026, 1, 1), 43));

    private static Fahrt auto(String datum, double km) {
        return new Fahrt(null, LocalDate.parse(datum), Verkehrsmittel.AUTO, km, "");
    }

    private static Fahrt zug(String datum) {
        return Fahrt.zug(null, LocalDate.parse(datum), "");
    }

    private static Fahrt privat(Fahrt f) {
        return new Fahrt(f.id(), f.datum(), f.verkehrsmittel(), f.km(), "privat", true);
    }

    private static Monatsauswertung november(List<Fahrt> fahrten, Einstellungen e) {
        return new Kostenrechner(List.of(), fahrten, TICKET_43, e).auswerten(NOV);
    }

    @Test
    void kuendbaresTicketNurAutoOhneTicket() {
        var m = november(List.of(auto("2026-11-02", 60), auto("2026-11-03", 60)), KUENDBAR);
        assertEquals(12, m.autokosten(), EPS);
        assertEquals(55, m.gesamtkosten(), EPS);    // 12 € Sprit + 43 € Ticket
        assertEquals(12, m.nurAuto(), EPS);          // Ticket wäre gekündigt
        assertEquals(43, m.nurZug(), EPS);
        assertEquals(8, m.zugfahrtenBisTicketSichLohnt().getAsInt());  // 43 / 6 = 7,2 -> ab 8 Fahrten
    }

    @Test
    void semesterticketKostetAuchBeiNurAuto() {
        var m = november(List.of(auto("2026-11-02", 60), auto("2026-11-03", 60)), SEMESTERTICKET);
        assertEquals(55, m.gesamtkosten(), EPS);
        assertEquals(55, m.nurAuto(), EPS);          // 12 € Sprit + Ticket, das sowieso läuft
        assertEquals(43, m.nurZug(), EPS);           // nur Zug ist damit immer am günstigsten
        assertTrue(m.zugfahrtenBisTicketSichLohnt().isEmpty());
    }

    @Test
    void breakEvenBeiGenauPassendemPreisRundetNichtAuf() {
        var e = new Einstellungen(43, 0, 5, 2.0, false);  // 43 km × 0,10 € = 4,30 € pro Fahrt -> genau 10 Fahrten
        assertEquals(10, november(List.of(), e).zugfahrtenBisTicketSichLohnt().getAsInt());
    }

    @Test
    void privatfahrtenZaehlenNichtImPendelVergleich() {
        var m = november(List.of(
                auto("2026-11-02", 60),
                zug("2026-11-03"),
                privat(zug("2026-11-07")),            // Ausflug nach Nürnberg
                privat(auto("2026-11-08", 30))),      // Kinder bringen
                KUENDBAR);
        assertEquals(1, m.autoFahrten());
        assertEquals(1, m.zugFahrten());
        assertEquals(1, m.privatZugFahrten());
        assertEquals(1, m.privatAutoFahrten());
        assertEquals(30, m.privatAutoKm(), EPS);
        assertEquals(3, m.privatAutokosten(), EPS);
        assertEquals(6, m.autokosten(), EPS);          // nur die Pendelfahrt
        assertEquals(43, m.ticketProZugfahrt(), EPS);  // nur die eine Pendel-Zugfahrt
        assertEquals(12, m.nurAuto(), EPS);            // 60 km Auto + 1 Zugfahrt × 60 km, ohne den Ausflug
        assertEquals(6, m.durchZugGespart(), EPS);
    }

    @Test
    void mitPrivatfahrtenZaehltDerSpritUeberallMit() {
        var m = november(List.of(
                auto("2026-11-02", 60),
                zug("2026-11-03"),
                privat(zug("2026-11-07")),            // Ausflug nach Nürnberg
                privat(auto("2026-11-08", 30))),      // Kinder bringen: 3 € Sprit
                KUENDBAR);
        // ohne Privatfahrten: wie bisher
        assertEquals(49, m.gesamtkosten(false), EPS);      // 6 € + 43 €
        assertEquals(12, m.nurAuto(false), EPS);
        assertEquals(43, m.nurZug(false), EPS);
        assertEquals(43, m.ticketProZugfahrt(false), EPS);
        // mit Privatfahrten
        assertEquals(90, m.autoKm(true), EPS);
        assertEquals(2, m.autoFahrten(true));
        assertEquals(2, m.zugFahrten(true));
        assertEquals(9, m.autokosten(true), EPS);
        assertEquals(52, m.gesamtkosten(true), EPS);       // 9 € Sprit + 43 € Ticket
        assertEquals(15, m.nurAuto(true), EPS);            // 12 € + 3 € Kinder bringen
        assertEquals(46, m.nurZug(true), EPS);             // Ticket + 3 € Kinder bringen (geht nicht mit dem Zug)
        assertEquals(21.5, m.ticketProZugfahrt(true), EPS); // Ticket zweimal genutzt
    }

    private static Fahrt zugMitKm(String datum, double km, boolean privat) {
        return new Fahrt(null, LocalDate.parse(datum), Verkehrsmittel.ZUG, km, "", privat);
    }

    @Test
    void bahnKmErgebenTicketpreisProKm() {
        var m = november(List.of(
                zugMitKm("2026-11-02", 150, false),
                zugMitKm("2026-11-03", 150, false),
                zugMitKm("2026-11-08", 320, true)),   // Ausflug Nürnberg hin und zurück
                KUENDBAR);
        assertEquals(300, m.zugKm(false), EPS);
        assertEquals(43.0 / 300, m.ticketProZugKm(false), EPS);
        assertEquals(620, m.zugKm(true), EPS);
        assertEquals(43.0 / 620, m.ticketProZugKm(true), EPS);
        assertTrue(m.zugKmVollstaendig(true));
        // Pendel-"nur Auto" nutzt weiter die Standardstrecke (Straße), nicht die Bahn-km
        assertEquals(2 * 60 * 0.10, m.nurAuto(false), EPS);
        // mit Privatfahrten: der Nürnberg-Ausflug wäre mit dem Auto 320 km × 0,10 € gewesen
        assertEquals(12 + 32, m.nurAuto(true), EPS);
        assertEquals(43, m.nurZug(true), EPS);
    }

    @Test
    void fehlendeBahnKmWerdenAlsUnvollstaendigErkannt() {
        var m = november(List.of(zugMitKm("2026-11-02", 150, false), zug("2026-11-03")), KUENDBAR);
        assertFalse(m.zugKmVollstaendig(false));
        assertEquals(1, m.zugFahrtenMitKm(false));
        assertEquals(150, m.zugKm(false), EPS);
        assertTrue(Double.isNaN(november(List.of(zug("2026-11-03")), KUENDBAR).ticketProZugKm(false)));
    }

    @Test
    void alteMonateBehaltenIhrenSpritpreis() {
        var belege = List.of(
                new Tankbeleg(null, LocalDate.of(2026, 10, 5), 50, 25, 10_000, true),   // Oktober: 2,00 €/l
                new Tankbeleg(null, LocalDate.of(2026, 11, 5), 55, 25, 10_500, true));  // November: 2,20 €/l
        var r = new Kostenrechner(belege, List.of(auto("2026-10-10", 100), auto("2026-11-10", 100)), List.of(),
                Einstellungen.mitStandardstrecke(60));
        // Verbrauch aus den Volltankungen: 25 l / 500 km = 5 l/100 km
        assertEquals(5, r.verbrauchLiterPro100Km().getAsDouble(), EPS);
        assertEquals(10.0, r.auswerten(YearMonth.of(2026, 10)).autokosten(), EPS);  // 100 km × 5 l × 2,00 €
        assertEquals(11.0, r.auswerten(NOV).autokosten(), EPS);                     // 100 km × 5 l × 2,20 €
        assertEquals(0.11, r.autokostenProKm().getAsDouble(), EPS);                 // aktuell
    }

    @Test
    void spritpreisImMonatIstDerDurchschnittDerBelege() {
        var belege = List.of(
                new Tankbeleg(null, LocalDate.of(2026, 11, 2), 20, 10, 10_000, false),  // 2,00 €/l
                new Tankbeleg(null, LocalDate.of(2026, 11, 20), 66, 30, 10_400, false)); // 2,20 €/l
        var r = new Kostenrechner(belege, List.of(), List.of(), Einstellungen.STANDARD);
        assertEquals(86.0 / 40, r.literpreisFuer(NOV).getAsDouble(), EPS);
        assertEquals(2.2, r.literpreisFuer(YearMonth.of(2026, 12)).getAsDouble(), EPS);  // letzter Beleg davor
        assertEquals(2.0, r.literpreisFuer(YearMonth.of(2026, 9)).getAsDouble(), EPS);   // vor dem ersten Beleg
    }

    @Test
    void startSpritpreisGiltFuerMonateVorDemErstenBeleg() {
        var belege = List.of(new Tankbeleg(null, LocalDate.of(2026, 11, 2), 20, 10, 10_000, false));
        var r = new Kostenrechner(belege, List.of(), List.of(), new Einstellungen(0, 0, 5, 1.80));
        assertEquals(1.80, r.literpreisFuer(YearMonth.of(2026, 10)).getAsDouble(), EPS);
        assertEquals(2.00, r.literpreisFuer(NOV).getAsDouble(), EPS);
    }
}
