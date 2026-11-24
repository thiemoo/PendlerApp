package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Eine Fahrt. {@code id == null} bedeutet: noch nicht gespeichert.
 * {@code km}: bei Autofahrten Pflicht (größer 0); bei Zugfahrten optional, 0 = unbekannt
 * (das Ticket kostet pauschal, die Bahn-km dienen nur der Auswertung).
 * {@code notiz} ist optional (z. B. „Hochschule“, „Arbeit“, „Kinder bringen“), nie null, ggf. leer.
 * {@code privat}: keine Pendelfahrt (z. B. Ausflug nach Nürnberg) – zählt nicht im Pendel-Vergleich.
 */
public record Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km, String notiz, boolean privat) {

    public Fahrt {
        Objects.requireNonNull(datum, "Datum fehlt");
        Objects.requireNonNull(verkehrsmittel, "Verkehrsmittel fehlt");
        if (verkehrsmittel == Verkehrsmittel.AUTO && km <= 0) {
            throw new IllegalArgumentException("Strecke muss größer als 0 km sein");
        }
        if (km < 0) throw new IllegalArgumentException("Strecke darf nicht negativ sein");
        notiz = notiz == null ? "" : notiz.strip();
    }

    /** Pendelfahrt. */
    public Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km, String notiz) {
        this(id, datum, verkehrsmittel, km, notiz, false);
    }

    /** Zugfahrt ohne bekannte km. */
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

    /** true, wenn die Strecke bekannt ist (Autofahrten immer, Zugfahrten nur mit eingetragenen Bahn-km). */
    public boolean kmBekannt() {
        return km > 0;
    }
}
