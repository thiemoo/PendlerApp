package de.pendler.core.calc;

import java.time.YearMonth;
import java.util.OptionalInt;

/**
 * Ergebnis für einen Monat. Alle Pendel-Werte (Fahrten, Kosten, Szenarien) enthalten nur Pendelfahrten;
 * Privatfahrten stehen getrennt in den {@code privat…}-Feldern.
 *
 * <p>Ist {@code autokostenBekannt == false}, sind alle Auto-Beträge 0.
 *
 * @param autokostenProKm             Verbrauch × Spritpreis dieses Monats
 * @param ticketLaeuftSowieso         Ticket wird ohnehin bezahlt (z. B. Semesterticket) und kostet auch bei „nur Auto“
 * @param nurAuto                     alle Pendelfahrten mit dem Auto (Zugfahrten mit der Standardstrecke),
 *                                    plus Ticket, falls es sowieso läuft
 * @param nurZug                      alle Pendelfahrten mit dem Zug: nur das Ticket
 * @param autokostenProPendelfahrt    Standardstrecke × €/km: was eine Pendelfahrt mit dem Auto kostet (NaN wenn unbekannt)
 */
public record Monatsauswertung(
        YearMonth monat,
        double autoKm,
        int autoFahrten,
        int zugFahrten,
        double privatAutoKm,
        int privatAutoFahrten,
        int privatZugFahrten,
        boolean autokostenBekannt,
        double autokostenProKm,
        double autokosten,
        double privatAutokosten,
        double ticketpreis,
        boolean ticketLaeuftSowieso,
        double nurAuto,
        double nurZug,
        double autokostenProPendelfahrt) {

    public int gesamtFahrten() {
        return autoFahrten + zugFahrten;
    }

    public int privatFahrten() {
        return privatAutoFahrten + privatZugFahrten;
    }

    /** Tatsächliche Pendelkosten: Auto-km × Autokosten pro km + Ticketpreis. */
    public double gesamtkosten() {
        return autokosten + ticketpreis;
    }

    /** Anteil der Autofahrten an allen Pendelfahrten (0..1), 0 ohne Fahrten. */
    public double anteilAutoFahrten() {
        return gesamtFahrten() == 0 ? 0 : (double) autoFahrten / gesamtFahrten();
    }

    /** Ticketpreis geteilt durch die Pendel-Zugfahrten des Monats, NaN ohne Zugfahrten. */
    public double ticketProZugfahrt() {
        return zugFahrten == 0 ? Double.NaN : ticketpreis / zugFahrten;
    }

    /**
     * Kündbares Ticket: ab wie vielen Pendel-Zugfahrten im Monat es günstiger ist als das Auto.
     * Leer, wenn das Ticket sowieso läuft (dann lohnt jede Zugfahrt) oder die Autokosten unbekannt sind.
     */
    public OptionalInt zugfahrtenBisTicketSichLohnt() {
        if (ticketLaeuftSowieso || Double.isNaN(autokostenProPendelfahrt) || autokostenProPendelfahrt <= 0) {
            return OptionalInt.empty();
        }
        return OptionalInt.of((int) Math.ceil(ticketpreis / autokostenProPendelfahrt - 1e-9));
    }

    /** Was die Pendel-Zugfahrten mit dem Auto gekostet hätten (NaN wenn unbekannt). */
    public double durchZugGespart() {
        return Double.isNaN(autokostenProPendelfahrt) ? Double.NaN : zugFahrten * autokostenProPendelfahrt;
    }
}
