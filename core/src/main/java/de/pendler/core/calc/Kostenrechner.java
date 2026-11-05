package de.pendler.core.calc;

import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.model.Verkehrsmittel;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/**
 * Rechnet aus Belegen, Fahrten und Ticketpreisen die Monatskosten.
 *
 * <p>Verbrauch und Autokosten pro km nach der Volltank-Methode: Belege nach km-Stand sortiert,
 * Δ km-Stand = letzter minus erster km-Stand. Liter und Beträge zählen ab dem zweiten Beleg, denn der
 * Sprit des ersten Belegs wurde vor dem ersten km-Stand verfahren.
 */
public final class Kostenrechner {

    private final List<Tankbeleg> belegeNachKm;
    private final List<Fahrt> fahrten;
    private final List<Ticketpreis> preiseNachDatum;

    public Kostenrechner(List<Tankbeleg> belege, List<Fahrt> fahrten, List<Ticketpreis> ticketpreise) {
        this.belegeNachKm = belege.stream().sorted(Comparator.comparingInt(Tankbeleg::kmStand)).toList();
        this.fahrten = List.copyOf(fahrten);
        this.preiseNachDatum = ticketpreise.stream().sorted(Comparator.comparing(Ticketpreis::gueltigAb)).toList();
    }

    private int deltaKm() {
        if (belegeNachKm.size() < 2) return 0;
        return belegeNachKm.get(belegeNachKm.size() - 1).kmStand() - belegeNachKm.get(0).kmStand();
    }

    private List<Tankbeleg> belegeAbZweitem() {
        return belegeNachKm.subList(Math.min(1, belegeNachKm.size()), belegeNachKm.size());
    }

    /** Verbrauch (l/100 km) = Liter / Δ km-Stand × 100. Leer bei weniger als zwei Belegen. */
    public OptionalDouble verbrauchLiterPro100Km() {
        int delta = deltaKm();
        if (delta <= 0) return OptionalDouble.empty();
        double liter = belegeAbZweitem().stream().mapToDouble(Tankbeleg::liter).sum();
        return OptionalDouble.of(liter / delta * 100);
    }

    /** Autokosten pro km = Summe Tankbelege / Δ km-Stand. Leer bei weniger als zwei Belegen. */
    public OptionalDouble autokostenProKm() {
        int delta = deltaKm();
        if (delta <= 0) return OptionalDouble.empty();
        double summe = belegeAbZweitem().stream().mapToDouble(Tankbeleg::betragEur).sum();
        return OptionalDouble.of(summe / delta);
    }

    /**
     * Ticketpreis, der in diesem Monat galt: der jüngste Preis mit Gültig-ab bis Monatsende.
     * Das Ticket zählt jeden Monat voll; vor dem ersten Preis gibt es kein Ticket (0 €).
     */
    public double ticketpreisFuer(YearMonth monat) {
        double preis = 0;
        for (Ticketpreis p : preiseNachDatum) {
            if (p.gueltigAb().isAfter(monat.atEndOfMonth())) break;
            preis = p.preisEur();
        }
        return preis;
    }

    public Monatsauswertung auswerten(YearMonth monat) {
        double autoKm = 0, zugKm = 0;
        int autoFahrten = 0, zugFahrten = 0;
        for (Fahrt f : fahrten) {
            if (!YearMonth.from(f.datum()).equals(monat)) continue;
            if (f.verkehrsmittel() == Verkehrsmittel.AUTO) {
                autoKm += f.km();
                autoFahrten++;
            } else {
                zugKm += f.km();
                zugFahrten++;
            }
        }
        OptionalDouble proKm = autokostenProKm();
        double kmPreis = proKm.orElse(0);
        double ticket = ticketpreisFuer(monat);
        return new Monatsauswertung(monat, autoKm, zugKm, autoFahrten, zugFahrten,
                proKm.isPresent(), kmPreis,
                autoKm * kmPreis,
                ticket,
                (autoKm + zugKm) * kmPreis,
                ticket);
    }

    /**
     * Alle Monate vom ersten Eintrag (Fahrt, Beleg oder Ticketpreis) bis {@code bis}
     * bzw. bis zum letzten Eintrag, falls der später liegt. Älteste zuerst.
     */
    public List<Monatsauswertung> alleMonate(YearMonth bis) {
        List<YearMonth> alle = Stream.of(
                        fahrten.stream().map(f -> YearMonth.from(f.datum())),
                        belegeNachKm.stream().map(b -> YearMonth.from(b.datum())),
                        preiseNachDatum.stream().map(p -> YearMonth.from(p.gueltigAb())))
                .flatMap(s -> s)
                .sorted()
                .toList();
        List<Monatsauswertung> ergebnis = new ArrayList<>();
        if (alle.isEmpty()) return ergebnis;
        YearMonth letzter = alle.get(alle.size() - 1);
        YearMonth ende = letzter.isAfter(bis) ? letzter : bis;
        for (YearMonth m = alle.get(0); !m.isAfter(ende); m = m.plusMonths(1)) {
            ergebnis.add(auswerten(m));
        }
        return ergebnis;
    }
}
