package de.pendler.core.model;

public enum Verkehrsmittel {
    AUTO("Auto"),
    ZUG("Zug");

    private final String anzeigename;

    Verkehrsmittel(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String anzeigename() {
        return anzeigename;
    }

    @Override
    public String toString() {
        return anzeigename;
    }
}
