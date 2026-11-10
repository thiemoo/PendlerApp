package de.pendler.desktop.view;

import de.pendler.core.calc.Kostenrechner;
import de.pendler.core.calc.Monatsauswertung;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Verkehrsmittel;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Kosten diesen Monat, Anteil Auto/Zug, letzte Einträge. */
public final class UebersichtAnsicht implements Ansicht {

    private static final int LETZTE_EINTRAEGE = 10;

    private final PendlerRepository repo;
    private final VBox wurzel = Ui.seite();
    private final Label titel = Ui.ueberschrift("");
    private final Label hinweis = Ui.hinweis("");
    private final Label kosten = new Label();
    private final Label kostenDetail = new Label();
    private final Label anteil = new Label();
    private final Label anteilDetail = new Label();
    private final Label vergleichTitel = new Label();
    private final Label vergleich = new Label();
    private final Label vergleichDetail = new Label();
    private final ListView<String> letzte = new ListView<>();

    public UebersichtAnsicht(PendlerRepository repo) {
        this.repo = repo;
        vergleichTitel.getStyleClass().add("karte-titel");
        vergleich.getStyleClass().add("karte-wert");
        vergleichDetail.getStyleClass().add("hinweis");
        VBox vergleichKarte = new VBox(vergleichTitel, vergleich, vergleichDetail);
        vergleichKarte.getStyleClass().add("karte");
        FlowPane karten = new FlowPane(12, 12,
                karte("Pendelkosten diesen Monat", kosten, kostenDetail),
                karte("Anteil Auto / Zug (Pendelfahrten)", anteil, anteilDetail),
                vergleichKarte);
        Label letzteTitel = new Label("Letzte Einträge");
        letzteTitel.getStyleClass().add("abschnitt");
        letzte.setPlaceholder(new Label("Noch keine Einträge"));
        VBox.setVgrow(letzte, Priority.ALWAYS);
        wurzel.getChildren().addAll(titel, hinweis, karten, letzteTitel, letzte);
    }

    private static VBox karte(String titel, Label wert, Label detail) {
        Label t = new Label(titel);
        t.getStyleClass().add("karte-titel");
        wert.getStyleClass().add("karte-wert");
        detail.getStyleClass().add("hinweis");
        VBox box = new VBox(t, wert, detail);
        box.getStyleClass().add("karte");
        return box;
    }

    @Override
    public Node knoten() {
        return wurzel;
    }

    /**
     * Ticket läuft sowieso: Zug ist immer am günstigsten, also zeigen wir, was das Auto extra gekostet hat.
     * Kündbares Ticket: ob es sich lohnt, gemessen an den Zugfahrten, die sonst Autofahrten gewesen wären.
     */
    private void vergleichAnzeigen(Monatsauswertung m) {
        if (m.ticketLaeuftSowieso()) {
            vergleichTitel.setText("Mehrkosten durch das Auto");
            if (m.autoFahrten() == 0) {
                vergleich.setText(Ui.euro(0));
                vergleichDetail.setText("Alle Pendelfahrten mit dem Ticket ✓");
            } else if (!m.autokostenBekannt()) {
                vergleich.setText("–");
                vergleichDetail.setText("Autokosten noch unbekannt");
            } else {
                vergleich.setText(Ui.euro(m.autokosten()));
                vergleichDetail.setText(m.autoFahrten() + "× Auto – mit dem Zug wären sie im Ticket enthalten");
            }
            return;
        }

        vergleichTitel.setText("Lohnt sich das Ticket?");
        var bis = m.zugfahrtenBisTicketSichLohnt();
        if (m.ticketpreis() == 0) {
            vergleich.setText("Kein Ticket");
            vergleichDetail.setText("Für diesen Monat ist kein Ticketpreis eingetragen");
        } else if (bis.isEmpty()) {
            vergleich.setText("–");
            vergleichDetail.setText("Dafür braucht es Standardstrecke und Autokosten pro km");
        } else if (m.zugFahrten() >= bis.getAsInt()) {
            vergleich.setText("Ja ✓");
            vergleichDetail.setText(m.zugFahrten() + "× Zug spart " + Ui.euro(m.durchZugGespart())
                    + " Sprit – mehr als das Ticket (" + Ui.euro(m.ticketpreis()) + ")");
        } else {
            int fehlen = bis.getAsInt() - m.zugFahrten();
            vergleich.setText("Noch " + fehlen + (fehlen == 1 ? " Zugfahrt" : " Zugfahrten"));
            vergleichDetail.setText("Lohnt sich ab " + bis.getAsInt() + " Pendelfahrten mit dem Zug im Monat "
                    + "(eine Autofahrt ≈ " + Ui.euro(m.autokostenProPendelfahrt()) + ")");
        }
    }

    @Override
    public void aktualisieren() {
        List<Tankbeleg> belege = repo.alleTankbelege();
        List<Fahrt> fahrten = repo.alleFahrten();
        var einstellungen = repo.ladeEinstellungen();
        double standardstrecke = einstellungen.standardstreckeKm();
        Kostenrechner rechner = new Kostenrechner(belege, fahrten, repo.alleTicketpreise(), einstellungen);
        YearMonth monat = YearMonth.now();
        Monatsauswertung m = rechner.auswerten(monat);

        titel.setText("Übersicht – " + Ui.monat(monat));
        if (!m.autokostenBekannt() && m.gesamtFahrten() > 0) {
            hinweis.setText(Ui.autokostenUnbekanntHinweis(rechner));
        } else if (standardstrecke == 0 && m.zugFahrten() > 0) {
            hinweis.setText("Bitte in den Einstellungen die Standardstrecke eintragen – "
                    + "sonst zählen Zugfahrten bei „nur Auto“ mit 0 km.");
        } else {
            hinweis.setText("");
        }

        kosten.setText(Ui.euro(m.gesamtkosten()));
        String privatKosten = m.privatAutoFahrten() > 0 && m.autokostenBekannt()
                ? " · privat zusätzlich " + Ui.euro(m.privatAutokosten()) : "";
        kostenDetail.setText("Auto " + Ui.euro(m.autokosten()) + " · Ticket " + Ui.euro(m.ticketpreis()) + privatKosten);

        String privatFahrten = m.privatFahrten() > 0 ? " · dazu " + m.privatFahrten() + "× privat" : "";
        if (m.gesamtFahrten() == 0) {
            anteil.setText("–");
            anteilDetail.setText("Noch keine Pendelfahrten in diesem Monat" + privatFahrten);
        } else {
            anteil.setText(Ui.prozent(m.anteilAutoFahrten()) + " / " + Ui.prozent(1 - m.anteilAutoFahrten()));
            anteilDetail.setText(m.autoFahrten() + "× Auto (" + Ui.km(m.autoKm()) + ") · " + m.zugFahrten() + "× Zug" + privatFahrten);
        }

        vergleichAnzeigen(m);

        record Eintrag(LocalDate datum, long id, String text) {
        }
        List<Eintrag> eintraege = new ArrayList<>();
        for (Tankbeleg b : belege) {
            eintraege.add(new Eintrag(b.datum(), b.id(), Ui.datum(b.datum()) + "   Tankbeleg   "
                    + Ui.euro(b.betragEur()) + " · " + Ui.zahl(b.liter(), 2) + " l · km-Stand " + Ui.zahl(b.kmStand(), 0)));
        }
        for (Fahrt f : fahrten) {
            eintraege.add(new Eintrag(f.datum(), f.id(), Ui.datum(f.datum()) + (f.privat() ? "   Privatfahrt   " : "   Fahrt   ")
                    + f.verkehrsmittel().anzeigename()
                    + (f.verkehrsmittel() == Verkehrsmittel.AUTO ? " · " + Ui.km(f.km()) : "")
                    + (f.hatNotiz() ? " · „" + f.notiz() + "“" : "")));
        }
        letzte.getItems().setAll(eintraege.stream()
                .sorted(Comparator.comparing(Eintrag::datum).thenComparing(Eintrag::id).reversed())
                .limit(LETZTE_EINTRAEGE)
                .map(Eintrag::text)
                .toList());
    }
}
