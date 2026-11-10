package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Eine Fahrt. {@code id == null} bedeutet: noch nicht gespeichert.
 * {@code km} gibt es nur bei Autofahrten; Zugfahrten haben immer 0 km (das Ticket kostet pauschal).
 * {@code notiz} ist optional (z. B. „Hochschule“, „Arbeit“, „Kinder bringen“), nie null, ggf. leer.
 * {@code privat}: keine Pendelfahrt (z. B. Ausflug nach Nürnberg) – zählt nicht im Pendel-Vergleich.
 */
public record Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km, String notiz, boolean privat) {

    public Fahrt {
        Objects.requireNonNull(datum, "Datum fehlt");
        Objects.requireNonNull(verkehrsmittel, "Verkehrsmittel fehlt");
        if (verkehrsmittel == Verkehrsmittel.ZUG) {
            km = 0;
        } else if (km <= 0) {
            throw new IllegalArgumentException("Strecke muss größer als 0 km sein");
        }
        notiz = notiz == null ? "" : notiz.strip();
    }

    /** Pendelfahrt. */
    public Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km, String notiz) {
        this(id, datum, verkehrsmittel, km, notiz, false);
    }

    /** Zugfahrt ohne km. */
    public static Fahrt zug(Long id, LocalDate datum, String notiz) {
        return zug(id, datum, notiz, false);
    }

    public static Fahrt zug(Long id, LocalDate datum, String notiz, boolean privat) {
        return new Fahrt(id, datum, Verkehrsmittel.ZUG, 0, notiz, privat);
    }

    public Fahrt withId(long neueId) {
        return new Fahrt(neueId, datum, verkehrsmittel, km, notiz, privat);
    }

    public boolean hatNotiz() {
        return !notiz.isEmpty();
    }
}
