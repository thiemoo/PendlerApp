package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Eine Fahrt. {@code id == null} bedeutet: noch nicht gespeichert.
 * {@code notiz} ist optional (z. B. „Hochschule“, „Arbeit“, „Kinder bringen“), nie null, ggf. leer.
 */
public record Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km, String notiz) {

    public Fahrt {
        Objects.requireNonNull(datum, "Datum fehlt");
        Objects.requireNonNull(verkehrsmittel, "Verkehrsmittel fehlt");
        if (km <= 0) throw new IllegalArgumentException("Strecke muss größer als 0 km sein");
        notiz = notiz == null ? "" : notiz.strip();
    }

    public Fahrt withId(long neueId) {
        return new Fahrt(neueId, datum, verkehrsmittel, km, notiz);
    }

    public boolean hatNotiz() {
        return !notiz.isEmpty();
    }
}
