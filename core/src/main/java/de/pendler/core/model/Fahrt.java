package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/** Eine Pendelfahrt. {@code id == null} bedeutet: noch nicht gespeichert. */
public record Fahrt(Long id, LocalDate datum, Verkehrsmittel verkehrsmittel, double km) {

    public Fahrt {
        Objects.requireNonNull(datum, "Datum fehlt");
        Objects.requireNonNull(verkehrsmittel, "Verkehrsmittel fehlt");
        if (km <= 0) throw new IllegalArgumentException("Strecke muss größer als 0 km sein");
    }

    public Fahrt withId(long neueId) {
        return new Fahrt(neueId, datum, verkehrsmittel, km);
    }
}
