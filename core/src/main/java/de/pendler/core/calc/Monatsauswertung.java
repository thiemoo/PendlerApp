package de.pendler.core.calc;

import java.time.YearMonth;

/**
 * Ergebnis für einen Monat.
 * Ist {@code autokostenBekannt == false} (weniger als zwei Tankbelege), sind alle Auto-Beträge 0.
 * {@code nurAuto} rechnet jede Zugfahrt mit der Standardstrecke.
 */
public record Monatsauswertung(
        YearMonth monat,
        double autoKm,
        int autoFahrten,
        int zugFahrten,
        boolean autokostenBekannt,
        double autokostenProKm,
        double autokosten,
        double ticketpreis,
        double nurAuto,
        double nurZug) {

    public int gesamtFahrten() {
        return autoFahrten + zugFahrten;
    }

    /** Tatsächliche Kosten: Auto-km × Autokosten pro km + Ticketpreis. */
    public double gesamtkosten() {
        return autokosten + ticketpreis;
    }

    /** Anteil der Autofahrten an allen Fahrten (0..1), 0 ohne Fahrten. */
    public double anteilAutoFahrten() {
        return gesamtFahrten() == 0 ? 0 : (double) autoFahrten / gesamtFahrten();
    }

    /** Ticketpreis geteilt durch die Zugfahrten des Monats, NaN ohne Zugfahrten. */
    public double ticketProZugfahrt() {
        return zugFahrten == 0 ? Double.NaN : ticketpreis / zugFahrten;
    }
}
