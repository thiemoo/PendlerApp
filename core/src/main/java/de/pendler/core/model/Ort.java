package de.pendler.core.model;

import de.pendler.core.route.Koordinate;

import java.util.Objects;

/** Gespeicherter Lieblingsort für den Routenrechner, z. B. „Zuhause“ oder „Hochschule“. */
public record Ort(Long id, String name, String adresse, Koordinate koordinate) {

    public Ort {
        name = name == null ? "" : name.strip();
        if (name.isEmpty()) throw new IllegalArgumentException("Name fehlt");
        adresse = adresse == null ? "" : adresse.strip();
        Objects.requireNonNull(koordinate, "Koordinate fehlt");
    }

    public Ort withId(long neueId) {
        return new Ort(neueId, name, adresse, koordinate);
    }

    @Override
    public String toString() {
        return name;
    }
}
