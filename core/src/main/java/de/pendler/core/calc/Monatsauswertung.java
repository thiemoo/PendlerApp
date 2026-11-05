package de.pendler.core.calc;

import java.time.YearMonth;

/**
 * Ergebnis für einen Monat.
 * Ist {@code autokostenBekannt == false} (weniger als zwei Tankbelege), sind alle Auto-Beträge 0.
 */
public record Monatsauswertung(
        YearMonth monat,
        double autoKm,
        double zugKm,
        int autoFahrten,
        int zugFahrten,
        boolean autokostenBekannt,
        double autokostenProKm,
        double autokosten,
        double ticketpreis,
        double nurAuto,
        double nurZug) {

    public double gesamtKm() {
        return autoKm + zugKm;
    }

    /** Tatsächliche Kosten: Auto-km × Autokosten pro km + Ticketpreis. */
    public double gesamtkosten() {
        return autokosten + ticketpreis;
    }

    /** Anteil der Auto-km an allen km (0..1), 0 ohne Fahrten. */
    public double anteilAuto() {
        return gesamtKm() == 0 ? 0 : autoKm / gesamtKm();
    }

    /** Effektive Kosten je Zug-km in diesem Monat, NaN ohne Zugfahrten. */
    public double zugkostenProKm() {
        return zugKm == 0 ? Double.NaN : ticketpreis / zugKm;
    }
}
