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
 * <p>Verbrauch und Autokosten pro km, Belege nach km-Stand sortiert:
 * <ul>
 *   <li><b>Exakt</b>, sobald es zwei Volltankungen gibt: von der ersten bis zur letzten Volltankung.
 *       Dann ist der Tank an beiden Enden gleich voll, alles dazwischen Getankte (auch Teilfüllungen)
 *       ist genau der verfahrene Sprit. Belege nach der letzten Volltankung warten auf die nächste.</li>
 *   <li><b>Schätzung</b> sonst: vom ersten bis zum letzten Beleg. Der unbekannte Tankstand macht
 *       höchstens eine Tankfüllung Fehler aus, der mit jedem km kleiner wird.</li>
 * </ul>
 * Liter und Beträge zählen jeweils ab dem Beleg nach dem Startbeleg, denn der Sprit des
 * Startbelegs wurde vor dessen km-Stand verfahren.
 */
public final class Kostenrechner {

    /** Grundlage der Verbrauchsrechnung: km zwischen Start- und Endbeleg und der Sprit dazwischen. */
    private record Basis(int deltaKm, double liter, double euro, boolean exakt) {
    }

    private final List<Tankbeleg> belege;
    private final List<Fahrt> fahrten;
    private final List<Ticketpreis> preiseNachDatum;
    private final Basis basis; // null = zu wenige Belege
    private final double standardstreckeKm;

    /**
     * @param standardstreckeKm Strecke, die eine Zugfahrt mit dem Auto gewesen wäre.
     *                          Zugfahrten haben keine eigenen km; für „nur Auto“ zählt jede mit dieser Strecke.
     */
    public Kostenrechner(List<Tankbeleg> belege, List<Fahrt> fahrten, List<Ticketpreis> ticketpreise,
                         double standardstreckeKm) {
        this.standardstreckeKm = standardstreckeKm;
        this.belege = List.copyOf(belege);
        this.fahrten = List.copyOf(fahrten);
        this.preiseNachDatum = ticketpreise.stream().sorted(Comparator.comparing(Ticketpreis::gueltigAb)).toList();
        this.basis = basisBerechnen(belege.stream().sorted(Comparator.comparingInt(Tankbeleg::kmStand)).toList());
    }

    private static Basis basisBerechnen(List<Tankbeleg> b) {
        int ersteVoll = -1, letzteVoll = -1;
        for (int i = 0; i < b.size(); i++) {
            if (b.get(i).vollgetankt()) {
                if (ersteVoll < 0) ersteVoll = i;
                letzteVoll = i;
            }
        }
        if (ersteVoll >= 0 && letzteVoll > ersteVoll) {
            Basis exakt = summe(b, ersteVoll, letzteVoll, true);
            if (exakt.deltaKm() > 0) return exakt;
        }
        if (b.size() >= 2) {
            Basis schaetzung = summe(b, 0, b.size() - 1, false);
            if (schaetzung.deltaKm() > 0) return schaetzung;
        }
        return null;
    }

    private static Basis summe(List<Tankbeleg> b, int start, int ende, boolean exakt) {
        double liter = 0, euro = 0;
        for (int i = start + 1; i <= ende; i++) {
            liter += b.get(i).liter();
            euro += b.get(i).betragEur();
        }
        return new Basis(b.get(ende).kmStand() - b.get(start).kmStand(), liter, euro, exakt);
    }

    /** Verbrauch (l/100 km) = Liter / Δ km-Stand × 100. Leer bei weniger als zwei Belegen. */
    public OptionalDouble verbrauchLiterPro100Km() {
        return basis == null ? OptionalDouble.empty() : OptionalDouble.of(basis.liter() / basis.deltaKm() * 100);
    }

    /** Autokosten pro km = Summe Tankbelege / Δ km-Stand. Leer bei weniger als zwei Belegen. */
    public OptionalDouble autokostenProKm() {
        return basis == null ? OptionalDouble.empty() : OptionalDouble.of(basis.euro() / basis.deltaKm());
    }

    /** true, wenn Verbrauch und €/km zwischen zwei Volltankungen gerechnet sind; false bei Schätzung oder unbekannt. */
    public boolean verbrauchExakt() {
        return basis != null && basis.exakt();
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
        double autoKm = 0;
        int autoFahrten = 0, zugFahrten = 0;
        for (Fahrt f : fahrten) {
            if (!YearMonth.from(f.datum()).equals(monat)) continue;
            if (f.verkehrsmittel() == Verkehrsmittel.AUTO) {
                autoKm += f.km();
                autoFahrten++;
            } else {
                zugFahrten++;
            }
        }
        OptionalDouble proKm = autokostenProKm();
        double kmPreis = proKm.orElse(0);
        double ticket = ticketpreisFuer(monat);
        double zugStreckeMitAuto = zugFahrten * standardstreckeKm;
        return new Monatsauswertung(monat, autoKm, autoFahrten, zugFahrten,
                proKm.isPresent(), kmPreis,
                autoKm * kmPreis,
                ticket,
                (autoKm + zugStreckeMitAuto) * kmPreis,
                ticket);
    }

    /**
     * Alle Monate vom ersten Eintrag (Fahrt, Beleg oder Ticketpreis) bis {@code bis}
     * bzw. bis zum letzten Eintrag, falls der später liegt. Älteste zuerst.
     */
    public List<Monatsauswertung> alleMonate(YearMonth bis) {
        List<YearMonth> alle = Stream.of(
                        fahrten.stream().map(f -> YearMonth.from(f.datum())),
                        belege.stream().map(b -> YearMonth.from(b.datum())),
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
