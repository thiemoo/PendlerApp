package de.pendler.core.model;

/**
 * Globale Einstellungen. 0 heißt jeweils „nicht angegeben“.
 *
 * @param standardstreckeKm         übliche Pendelstrecke; bei Zugfahrten die Vergleichsstrecke für „nur Auto“
 * @param fixkostenAutoEurMonat     gespeichert, fließt erst in Version 2 in die Auswertung ein
 * @param verbrauchBordcomputerL100 Startwert laut Bordcomputer, gilt bis es zwei Volltankungen gibt
 * @param spritpreisEurProLiter     Startwert, gilt nur solange noch kein Tankbeleg erfasst ist
 */
public record Einstellungen(double standardstreckeKm, double fixkostenAutoEurMonat,
                            double verbrauchBordcomputerL100, double spritpreisEurProLiter) {

    public static final Einstellungen STANDARD = new Einstellungen(0, 0, 0, 0);

    public Einstellungen {
        if (standardstreckeKm < 0) throw new IllegalArgumentException("Standardstrecke darf nicht negativ sein");
        if (fixkostenAutoEurMonat < 0) throw new IllegalArgumentException("Fixkosten dürfen nicht negativ sein");
        if (verbrauchBordcomputerL100 < 0 || verbrauchBordcomputerL100 > 50) {
            throw new IllegalArgumentException("Verbrauch bitte in l/100 km zwischen 0 und 50 angeben");
        }
        if (spritpreisEurProLiter < 0 || spritpreisEurProLiter > 10) {
            throw new IllegalArgumentException("Spritpreis bitte in €/Liter zwischen 0 und 10 angeben");
        }
    }

    /** Nur die Standardstrecke gesetzt, Rest leer – praktisch für Tests. */
    public static Einstellungen mitStandardstrecke(double km) {
        return new Einstellungen(km, 0, 0, 0);
    }
}
