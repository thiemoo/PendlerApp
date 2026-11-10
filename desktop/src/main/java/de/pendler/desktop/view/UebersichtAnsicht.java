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
    private final Label vergleich = new Label();
    private final Label vergleichDetail = new Label();
    private final ListView<String> letzte = new ListView<>();

    public UebersichtAnsicht(PendlerRepository repo) {
        this.repo = repo;
        FlowPane karten = new FlowPane(12, 12,
                karte("Kosten diesen Monat", kosten, kostenDetail),
                karte("Anteil Auto / Zug (Fahrten)", anteil, anteilDetail),
                karte("Günstiger wäre", vergleich, vergleichDetail));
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

    @Override
    public void aktualisieren() {
        List<Tankbeleg> belege = repo.alleTankbelege();
        List<Fahrt> fahrten = repo.alleFahrten();
        double standardstrecke = repo.ladeEinstellungen().standardstreckeKm();
        Kostenrechner rechner = new Kostenrechner(belege, fahrten, repo.alleTicketpreise(), standardstrecke);
        YearMonth monat = YearMonth.now();
        Monatsauswertung m = rechner.auswerten(monat);

        titel.setText("Übersicht – " + Ui.monat(monat));
        if (!m.autokostenBekannt() && m.gesamtFahrten() > 0) {
            hinweis.setText("Autokosten pro km sind noch unbekannt – dafür braucht es mindestens zwei Tankbelege.");
        } else if (standardstrecke == 0 && m.zugFahrten() > 0) {
            hinweis.setText("Bitte in den Einstellungen die Standardstrecke eintragen – "
                    + "sonst zählen Zugfahrten bei „nur Auto“ mit 0 km.");
        } else {
            hinweis.setText("");
        }

        kosten.setText(Ui.euro(m.gesamtkosten()));
        kostenDetail.setText("Auto " + Ui.euro(m.autokosten()) + " · Ticket " + Ui.euro(m.ticketpreis()));

        if (m.gesamtFahrten() == 0) {
            anteil.setText("–");
            anteilDetail.setText("Noch keine Fahrten in diesem Monat");
        } else {
            anteil.setText(Ui.prozent(m.anteilAutoFahrten()) + " / " + Ui.prozent(1 - m.anteilAutoFahrten()));
            anteilDetail.setText(m.autoFahrten() + "× Auto (" + Ui.km(m.autoKm()) + ") · " + m.zugFahrten() + "× Zug");
        }

        if (!m.autokostenBekannt() || m.gesamtFahrten() == 0) {
            vergleich.setText("–");
            vergleichDetail.setText("Nur Auto / nur Zug noch nicht berechenbar");
        } else {
            double ist = m.gesamtkosten();
            double besteAlternative = Math.min(m.nurAuto(), m.nurZug());
            String name = m.nurAuto() <= m.nurZug() ? "Nur Auto" : "Nur Zug";
            if (besteAlternative < ist - 0.005) {
                vergleich.setText(name);
                vergleichDetail.setText(Ui.euro(besteAlternative) + " – " + Ui.euro(ist - besteAlternative) + " weniger");
            } else {
                vergleich.setText("Gemischt passt");
                vergleichDetail.setText("Nur Auto " + Ui.euro(m.nurAuto()) + " · nur Zug " + Ui.euro(m.nurZug()));
            }
        }

        record Eintrag(LocalDate datum, long id, String text) {
        }
        List<Eintrag> eintraege = new ArrayList<>();
        for (Tankbeleg b : belege) {
            eintraege.add(new Eintrag(b.datum(), b.id(), Ui.datum(b.datum()) + "   Tankbeleg   "
                    + Ui.euro(b.betragEur()) + " · " + Ui.zahl(b.liter(), 2) + " l · km-Stand " + Ui.zahl(b.kmStand(), 0)));
        }
        for (Fahrt f : fahrten) {
            eintraege.add(new Eintrag(f.datum(), f.id(), Ui.datum(f.datum()) + "   Fahrt   "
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
