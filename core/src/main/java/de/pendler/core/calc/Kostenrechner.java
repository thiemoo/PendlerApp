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
 * <p><b>Verbrauch</b> (l/100 km), in dieser Reihenfolge (siehe {@link Grundlage}):
 * <ol>
 *   <li><b>Volltankungen</b>, sobald es zwei gibt: Liter von der ersten bis zur letzten Volltankung (nach km-Stand).
 *       Dann ist der Tank an beiden Enden gleich voll, alles dazwischen Getankte (auch Teilfüllungen)
 *       ist genau der verfahrene Sprit.</li>
 *   <li><b>Bordcomputer</b>, wenn in den Einstellungen ein Verbrauch steht.</li>
 *   <li><b>Schätzung</b> sonst: vom ersten bis zum letzten Beleg (Fehler höchstens eine Tankfüllung).</li>
 * </ol>
 * Liter zählen jeweils ab dem Beleg nach dem Startbeleg, denn dessen Sprit wurde vorher verfahren.
 *
 * <p><b>Autokosten pro km</b> = Verbrauch × Spritpreis <i>des jeweiligen Monats</i>, damit alte Monate
 * nicht teurer werden, wenn Sprit später teurer wird. Spritpreis eines Monats: Durchschnitt (€/l) der Belege
 * in diesem Monat, sonst der letzte Beleg davor, sonst der Start-Spritpreis, sonst der erste Beleg danach.
 */
public final class Kostenrechner {

    /** Woher der Verbrauch kommt. */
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
    private record Basis(int deltaKm, double liter, boolean exakt) {
    }

    private final List<Tankbeleg> belegeNachDatum;
    private final List<Fahrt> fahrten;
    private final List<Ticketpreis> preiseNachDatum;
    private final Einstellungen einstellungen;
    private final Grundlage grundlage;
    private final OptionalDouble verbrauch;

    /**
     * @param einstellungen Standardstrecke (für Zugfahrten bei „nur Auto“, denn Zugfahrten haben keine km),
     *                      Startwerte Bordcomputer-Verbrauch und Spritpreis, ob das Ticket sowieso läuft
     */
    public Kostenrechner(List<Tankbeleg> belege, List<Fahrt> fahrten, List<Ticketpreis> ticketpreise,
                         Einstellungen einstellungen) {
        this.einstellungen = einstellungen;
        this.belegeNachDatum = belege.stream()
                .sorted(Comparator.comparing(Tankbeleg::datum).thenComparingInt(Tankbeleg::kmStand)).toList();
        this.fahrten = List.copyOf(fahrten);
        this.preiseNachDatum = ticketpreise.stream().sorted(Comparator.comparing(Ticketpreis::gueltigAb)).toList();

        Basis basis = basisBerechnen(belege.stream().sorted(Comparator.comparingInt(Tankbeleg::kmStand)).toList());
        double bordcomputer = einstellungen.verbrauchBordcomputerL100();
        if (basis != null && basis.exakt()) {
            grundlage = Grundlage.VOLLTANKUNGEN;
            verbrauch = OptionalDouble.of(basis.liter() / basis.deltaKm() * 100);
        } else if (bordcomputer > 0) {
            grundlage = Grundlage.BORDCOMPUTER;
            verbrauch = OptionalDouble.of(bordcomputer);
        } else if (basis != null) {
            grundlage = Grundlage.SCHAETZUNG;
            verbrauch = OptionalDouble.of(basis.liter() / basis.deltaKm() * 100);
        } else {
            grundlage = Grundlage.UNBEKANNT;
            verbrauch = OptionalDouble.empty();
        }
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
        double liter = 0;
        for (int i = start + 1; i <= ende; i++) liter += b.get(i).liter();
        return new Basis(b.get(ende).kmStand() - b.get(start).kmStand(), liter, exakt);
    }

    // ---------- Verbrauch und Preise ----------

    /** Verbrauch in l/100 km, leer wenn unbekannt. */
    public OptionalDouble verbrauchLiterPro100Km() {
        return verbrauch;
    }

    public Grundlage grundlage() {
        return grundlage;
    }

    /** Spritpreis (€/l) für einen Monat, siehe Klassenbeschreibung. Leer ohne Beleg und ohne Start-Spritpreis. */
    public OptionalDouble literpreisFuer(YearMonth monat) {
        double euro = 0, liter = 0;
        Tankbeleg letzterDavor = null;
        for (Tankbeleg b : belegeNachDatum) {
            YearMonth m = YearMonth.from(b.datum());
            if (m.equals(monat)) {
                euro += b.betragEur();
                liter += b.liter();
            } else if (m.isBefore(monat)) {
                letzterDavor = b;
            }
        }
        if (liter > 0) return OptionalDouble.of(euro / liter);
        if (letzterDavor != null) return OptionalDouble.of(letzterDavor.preisProLiter());
        if (einstellungen.spritpreisEurProLiter() > 0) return OptionalDouble.of(einstellungen.spritpreisEurProLiter());
        if (!belegeNachDatum.isEmpty()) return OptionalDouble.of(belegeNachDatum.get(0).preisProLiter());
        return OptionalDouble.empty();
    }

    /** Autokosten pro km in einem Monat = Verbrauch × Spritpreis des Monats. */
    public OptionalDouble autokostenProKm(YearMonth monat) {
        OptionalDouble preis = literpreisFuer(monat);
        if (verbrauch.isEmpty() || preis.isEmpty()) return OptionalDouble.empty();
        return OptionalDouble.of(verbrauch.getAsDouble() / 100 * preis.getAsDouble());
    }

    /** Autokosten pro km mit dem aktuellsten bekannten Spritpreis (neuester Beleg, sonst Start-Spritpreis). */
    public OptionalDouble autokostenProKm() {
        if (belegeNachDatum.isEmpty()) {
            return verbrauch.isPresent() && einstellungen.spritpreisEurProLiter() > 0
                    ? OptionalDouble.of(verbrauch.getAsDouble() / 100 * einstellungen.spritpreisEurProLiter())
                    : OptionalDouble.empty();
        }
        return autokostenProKm(YearMonth.from(belegeNachDatum.get(belegeNachDatum.size() - 1).datum()));
    }

    /**
     * Ticketpreis, der in diesem Monat galt: der jüngste Preis mit Gültig-ab bis Monatsende.
     * Das Ticket zählt jeden Monat voll; vor dem ersten Preis gibt es kein Ticket (0 €).
     * Kündigung: einen Preis von 0 € ab dem Kündigungsdatum eintragen.
     */
    public double ticketpreisFuer(YearMonth monat) {
        double preis = 0;
        for (Ticketpreis p : preiseNachDatum) {
            if (p.gueltigAb().isAfter(monat.atEndOfMonth())) break;
            preis = p.preisEur();
        }
        return preis;
    }

    // ---------- Monate ----------

    public Monatsauswertung auswerten(YearMonth monat) {
        double autoKm = 0, privatAutoKm = 0, zugKm = 0, privatZugKm = 0;
        int autoFahrten = 0, zugFahrten = 0, privatAutoFahrten = 0, privatZugFahrten = 0;
        int zugMitKm = 0, privatZugMitKm = 0;
        for (Fahrt f : fahrten) {
            if (!YearMonth.from(f.datum()).equals(monat)) continue;
            boolean auto = f.verkehrsmittel() == Verkehrsmittel.AUTO;
            if (f.privat()) {
                if (auto) {
                    privatAutoKm += f.km();
                    privatAutoFahrten++;
                } else {
                    privatZugFahrten++;
                    if (f.kmBekannt()) {
                        privatZugKm += f.km();
                        privatZugMitKm++;
                    }
                }
            } else if (auto) {
                autoKm += f.km();
                autoFahrten++;
            } else {
                zugFahrten++;
                if (f.kmBekannt()) {
                    zugKm += f.km();
                    zugMitKm++;
                }
            }
        }
        OptionalDouble proKm = autokostenProKm(monat);
        double kmPreis = proKm.orElse(0);
        double ticket = ticketpreisFuer(monat);
        boolean sowieso = einstellungen.ticketLaeuftSowieso();
        double standard = einstellungen.standardstreckeKm();
        double proPendelfahrt = proKm.isPresent() && standard > 0 ? standard * kmPreis : Double.NaN;
        return new Monatsauswertung(monat,
                autoKm, autoFahrten, zugFahrten,
                privatAutoKm, privatAutoFahrten, privatZugFahrten,
                zugKm, zugMitKm, privatZugKm, privatZugMitKm,
                proKm.isPresent(), kmPreis,
                autoKm * kmPreis,
                privatAutoKm * kmPreis,
                ticket, sowieso,
                (autoKm + zugFahrten * standard) * kmPreis + (sowieso ? ticket : 0),
                ticket,
                proPendelfahrt);
    }

    /**
     * Alle Monate vom ersten Eintrag (Fahrt, Beleg oder Ticketpreis) bis {@code bis}
     * bzw. bis zum letzten Eintrag, falls der später liegt. Älteste zuerst.
     */
    public List<Monatsauswertung> alleMonate(YearMonth bis) {
        List<YearMonth> alle = Stream.of(
                        fahrten.stream().map(f -> YearMonth.from(f.datum())),
                        belegeNachDatum.stream().map(b -> YearMonth.from(b.datum())),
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
