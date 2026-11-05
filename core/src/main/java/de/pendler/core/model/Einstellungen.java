package de.pendler.core.model;

/**
 * Globale Einstellungen.
 * {@code fixkostenAutoEurMonat} wird gespeichert, fließt aber erst in Version 2 in die Auswertung ein.
 */
public record Einstellungen(double standardstreckeKm, double fixkostenAutoEurMonat) {

    public static final Einstellungen STANDARD = new Einstellungen(0, 0);

    public Einstellungen {
        if (standardstreckeKm < 0) throw new IllegalArgumentException("Standardstrecke darf nicht negativ sein");
        if (fixkostenAutoEurMonat < 0) throw new IllegalArgumentException("Fixkosten dürfen nicht negativ sein");
    }
}
