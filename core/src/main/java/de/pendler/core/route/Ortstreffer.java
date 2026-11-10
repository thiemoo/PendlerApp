package de.pendler.core.route;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Ein Suchergebnis für eine Ortseingabe, z. B. „Rewe“ → „REWE, Hauptstraße 5, 12345 Musterstadt“. */
public record Ortstreffer(String beschreibung, Koordinate koordinate) {

    public Ortstreffer {
        Objects.requireNonNull(beschreibung);
        Objects.requireNonNull(koordinate);
    }

    /**
     * Treffer nach Luftlinie zu {@code naheBei} sortiert, der nächste zuerst.
     * So wird bei „Rewe“ oder „Shell“ der Markt in der Nähe der vorherigen Station gewählt.
     * Ohne Bezugspunkt bleibt die Reihenfolge des Dienstes (nach Bedeutung).
     */
    public static List<Ortstreffer> nachEntfernung(List<Ortstreffer> treffer, Koordinate naheBei) {
        if (naheBei == null) return List.copyOf(treffer);
        return treffer.stream()
                .sorted(Comparator.comparingDouble(t -> t.koordinate().luftlinieKm(naheBei)))
                .toList();
    }

    @Override
    public String toString() {
        return beschreibung;
    }
}
