package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Ein Tankbeleg. {@code id == null} bedeutet: noch nicht gespeichert.
 * {@code vollgetankt} = Tank war danach randvoll; nur dann ist der Tankstand bekannt.
 */
public record Tankbeleg(Long id, LocalDate datum, double betragEur, double liter, int kmStand, boolean vollgetankt) {

    public Tankbeleg {
        Objects.requireNonNull(datum, "Datum fehlt");
        if (betragEur <= 0) throw new IllegalArgumentException("Betrag muss größer als 0 sein");
        if (liter <= 0) throw new IllegalArgumentException("Liter müssen größer als 0 sein");
        if (kmStand < 0) throw new IllegalArgumentException("km-Stand darf nicht negativ sein");
    }

    public Tankbeleg withId(long neueId) {
        return new Tankbeleg(neueId, datum, betragEur, liter, kmStand, vollgetankt);
    }

    public double preisProLiter() {
        return betragEur / liter;
    }
}
