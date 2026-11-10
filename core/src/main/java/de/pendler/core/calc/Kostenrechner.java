package de.pendler.core.calc;

import de.pendler.core.model.Einstellungen;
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
 * <p>Verbrauch und Autokosten pro km, in dieser Reihenfolge (siehe {@link Grundlage}):
 * <ol>
 *   <li><b>Volltankungen</b>, sobald es zwei gibt: von der ersten bis zur letzten Volltankung (nach km-Stand).
 *       Dann ist der Tank an beiden Enden gleich voll, alles dazwischen Getankte (auch Teilfüllungen)
 *       ist genau der verfahrene Sprit. Belege nach der letzten Volltankung warten auf die nächste.</li>
 *   <li><b>Bordcomputer</b>, wenn in den Einstellungen ein Verbrauch steht: Verbrauch × Spritpreis.
 *       Spritpreis vom neuesten Tankbeleg, ohne Beleg der Startwert aus den Einstellungen.</li>
 *   <li><b>Schätzung</b> sonst: vom ersten bis zum letzten Beleg. Der unbekannte Tankstand macht
 *       höchstens eine Tankfüllung Fehler aus, der mit jedem km kleiner wird.</li>
 * </ol>
 * Liter und Beträge zählen jeweils ab dem Beleg nach dem Startbeleg, denn der Sprit des
 * Startbelegs wurde vor dessen km-Stand verfahren.
 */
public final class Kostenrechner {

    /** Woher Verbrauch und Autokosten pro km kommen. */
    public enum Grundlage {
        /** Genau: zwischen zwei Volltankungen. */
        VOLLTANKUNGEN,
        /** Startwert laut Bordcomputer, bis es zwei Volltankungen gibt. */
        BORDCOMPUTER,
        /** Über alle Belege, ohne bekannten Tankstand. */
        SCHAETZUNG,
        /** Nichts bekannt. */
        UNBEKANNT
    }

    /** km zwischen Start- und Endbeleg und der Sprit dazwischen. */
    private record Basis(int deltaKm, double liter, double euro, boolean exakt) {
    }

    private final List<Tankbeleg> belege;
    private final List<Fahrt> fahrten;
    private final List<Ticketpreis> preiseNachDatum;
    private final double standardstreckeKm;
    private final Grundlage grundlage;
    private final OptionalDouble verbrauch;
    private final OptionalDouble proKm;

    /**
     * @param einstellungen Standardstrecke (für Zugfahrten bei „nur Auto“, denn Zugfahrten haben keine km)
     *                      sowie die Startwerte Bordcomputer-Verbrauch und Spritpreis
     */
    public Kostenrechner(List<Tankbeleg> belege, List<Fahrt> fahrten, List<Ticketpreis> ticketpreise,
                         Einstellungen einstellungen) {
        this.standardstreckeKm = einstellungen.standardstreckeKm();
        this.belege = List.copyOf(belege);
        this.fahrten = List.copyOf(fahrten);
        this.preiseNachDatum = ticketpreise.stream().sorted(Comparator.comparing(Ticketpreis::gueltigAb)).toList();

        Basis basis = basisBerechnen(belege.stream().sorted(Comparator.comparingInt(Tankbeleg::kmStand)).toList());
        double bordcomputer = einstellungen.verbrauchBordcomputerL100();
        OptionalDouble literpreis = aktuellerLiterpreis(einstellungen);

        if (basis != null && basis.exakt()) {
            grundlage = Grundlage.VOLLTANKUNGEN;
            verbrauch = OptionalDouble.of(basis.liter() / basis.deltaKm() * 100);
            proKm = OptionalDouble.of(basis.euro() / basis.deltaKm());
        } else if (bordcomputer > 0) {
            grundlage = Grundlage.BORDCOMPUTER;
            verbrauch = OptionalDouble.of(bordcomputer);
            proKm = literpreis.isPresent() ? OptionalDouble.of(bordcomputer / 100 * literpreis.getAsDouble())
                    : OptionalDouble.empty();
        } else if (basis != null) {
            grundlage = Grundlage.SCHAETZUNG;
            verbrauch = OptionalDouble.of(basis.liter() / basis.deltaKm() * 100);
            proKm = OptionalDouble.of(basis.euro() / basis.deltaKm());
        } else {
            grundlage = Grundlage.UNBEKANNT;
            verbrauch = OptionalDouble.empty();
            proKm = OptionalDouble.empty();
        }
    }

    /** €/Liter vom neuesten Tankbeleg (nach Datum, dann km-Stand), sonst der Startwert, sonst leer. */
    private OptionalDouble aktuellerLiterpreis(Einstellungen e) {
        return belege.stream()
                .max(Comparator.comparing(Tankbeleg::datum).thenComparingInt(Tankbeleg::kmStand))
                .map(b -> OptionalDouble.of(b.preisProLiter()))
                .orElse(e.spritpreisEurProLiter() > 0 ? OptionalDouble.of(e.spritpreisEurProLiter()) : OptionalDouble.empty());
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

    /** Verbrauch in l/100 km, leer wenn unbekannt. */
    public OptionalDouble verbrauchLiterPro100Km() {
        return verbrauch;
    }

    /** Autokosten pro km, leer wenn unbekannt (z. B. Bordcomputer-Wert, aber noch kein Spritpreis). */
    public OptionalDouble autokostenProKm() {
        return proKm;
    }

    public Grundlage grundlage() {
        return grundlage;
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
