package de.pendler.core.route;

import java.util.List;

/** Berechnete Fahrstrecke über mehrere Stationen. {@code abschnitteKm.get(i)} = Station i → i+1. */
public record Route(double gesamtKm, List<Double> abschnitteKm) {

    public Route {
        abschnitteKm = List.copyOf(abschnitteKm);
    }
}
