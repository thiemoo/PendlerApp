package de.pendler.desktop.view;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/** Ticketpreise (mit Gültig-ab-Datum) sowie Standardstrecke und Auto-Fixkosten. */
public final class EinstellungenAnsicht implements Ansicht {

    private final PendlerRepository repo;
    private final ScrollPane wurzel;

    private final DatePicker gueltigAb = Ui.datumsfeld();
    private final TextField preis = new TextField();
    private final Button preisSpeichern = new Button("Preis speichern");
    private final Button preisNeu = new Button("Neu");
    private final Button preisLoeschen = new Button("Löschen");
    private final TableView<Ticketpreis> preise = Ui.tabelle();
    private Long bearbeiteId;

    private final TextField standardstrecke = new TextField();
    private final TextField fixkosten = new TextField();
    private final Label gespeichert = Ui.hinweis("");

    public EinstellungenAnsicht(PendlerRepository repo) {
        this.repo = repo;

        // --- Ticketpreise ---
        preis.setPromptText("z. B. 43,00");
        GridPane preisForm = Ui.formular();
        preisForm.addRow(0, new Label("Gültig ab"), gueltigAb);
        preisForm.addRow(1, new Label("Preis pro Monat (€)"), preis);
        preisSpeichern.getStyleClass().add("primaer");
        preisLoeschen.getStyleClass().add("gefahr");
        preisForm.add(new HBox(8, preisSpeichern, preisNeu, preisLoeschen), 1, 2);

        preise.getColumns().add(Ui.spalte("Gültig ab", p -> Ui.datum(p.gueltigAb())));
        preise.getColumns().add(Ui.spalte("Preis pro Monat", p -> Ui.euro(p.preisEur())));
        preise.setPrefHeight(180);
        preise.getSelectionModel().selectedItemProperty().addListener((o, alt, p) -> {
            if (p != null) preisBearbeiten(p);
        });

        preisSpeichern.setOnAction(e -> preisSpeichern());
        preisNeu.setOnAction(e -> preisLeeren());
        preisLoeschen.setOnAction(e -> preisLoeschen());

        // --- Allgemein ---
        standardstrecke.setPromptText("z. B. 84");
        fixkosten.setPromptText("z. B. 95,00");
        GridPane allgemein = Ui.formular();
        allgemein.addRow(0, new Label("Standardstrecke (km)"), standardstrecke);
        allgemein.addRow(1, new Label("Auto-Fixkosten (€/Monat)"), fixkosten);
        allgemein.add(Ui.hinweis("Versicherung, Steuer, Wartung – fließt ab Version 2 in die Auswertung ein."), 1, 2);
        Button allgemeinSpeichern = new Button("Einstellungen speichern");
        allgemeinSpeichern.getStyleClass().add("primaer");
        allgemeinSpeichern.setOnAction(e -> allgemeinSpeichern());
        allgemein.add(new HBox(12, allgemeinSpeichern, gespeichert), 1, 3);

        Label ticketTitel = new Label("Deutschland-Ticket");
        ticketTitel.getStyleClass().add("abschnitt");
        Label allgemeinTitel = new Label("Allgemein");
        allgemeinTitel.getStyleClass().add("abschnitt");

        VBox seite = Ui.seite();
        seite.getChildren().addAll(
                Ui.ueberschrift("Einstellungen"),
                ticketTitel,
                Ui.hinweis("Das Ticket zählt jeden Monat voll. Für jeden Monat gilt der Preis, der damals gültig war – "
                        + "bei Preisänderung einfach einen neuen Eintrag mit neuem Gültig-ab-Datum anlegen."),
                preisForm, preise,
                allgemeinTitel, allgemein);
        wurzel = new ScrollPane(seite);
        wurzel.setFitToWidth(true);
        preisLeeren();
    }

    private void preisSpeichern() {
        try {
            repo.speichere(new Ticketpreis(bearbeiteId, Ui.datumLesen(gueltigAb), Ui.zahlLesen(preis, "Preis")));
            preisLeeren();
            aktualisieren();
        } catch (RuntimeException ex) {
            Ui.fehler(ex);
        }
    }

    private void preisLoeschen() {
        if (bearbeiteId == null) return;
        if (!Ui.bestaetigen("Diesen Ticketpreis löschen?")) return;
        repo.loescheTicketpreis(bearbeiteId);
        preisLeeren();
        aktualisieren();
    }

    private void preisBearbeiten(Ticketpreis p) {
        bearbeiteId = p.id();
        gueltigAb.setValue(p.gueltigAb());
        preis.setText(Ui.zahl(p.preisEur(), 2));
        preisSpeichern.setText("Änderung speichern");
        preisLoeschen.setDisable(false);
    }

    private void preisLeeren() {
        bearbeiteId = null;
        gueltigAb.setValue(LocalDate.now().withDayOfMonth(1));
        preis.clear();
        preisSpeichern.setText("Preis speichern");
        preisLoeschen.setDisable(true);
        preise.getSelectionModel().clearSelection();
    }

    private void allgemeinSpeichern() {
        try {
            String fix = fixkosten.getText() == null || fixkosten.getText().isBlank() ? "0" : fixkosten.getText();
            fixkosten.setText(fix);
            repo.speichere(new Einstellungen(Ui.zahlLesen(standardstrecke, "Standardstrecke"),
                    Ui.zahlLesen(fixkosten, "Fixkosten")));
            gespeichert.setText("Gespeichert ✓");
        } catch (RuntimeException ex) {
            Ui.fehler(ex);
        }
    }

    @Override
    public Node knoten() {
        return wurzel;
    }

    @Override
    public void aktualisieren() {
        preise.getItems().setAll(repo.alleTicketpreise());
        Einstellungen e = repo.ladeEinstellungen();
        standardstrecke.setText(e.standardstreckeKm() > 0 ? Ui.zahl(e.standardstreckeKm(), 1) : "");
        fixkosten.setText(Ui.zahl(e.fixkostenAutoEurMonat(), 2));
        gespeichert.setText("");
    }
}
