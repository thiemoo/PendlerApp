package de.pendler.core.model;

import java.time.LocalDate;
import java.util.Objects;

/** Monatspreis des Deutschland-Tickets ab einem Stichtag. */
public record Ticketpreis(Long id, LocalDate gueltigAb, double preisEur) {

    public Ticketpreis {
        Objects.requireNonNull(gueltigAb, "Gültig-ab-Datum fehlt");
        if (preisEur < 0) throw new IllegalArgumentException("Preis darf nicht negativ sein");
    }

    public Ticketpreis withId(long neueId) {
        return new Ticketpreis(neueId, gueltigAb, preisEur);
    }
}
