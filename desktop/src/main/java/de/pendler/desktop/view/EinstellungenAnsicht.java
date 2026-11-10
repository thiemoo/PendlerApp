package de.pendler.desktop.view;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Ort;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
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
    private final TextField bordcomputer = new TextField();
    private final TextField spritpreis = new TextField();
    private final Label gespeichert = Ui.hinweis("");
    private final CheckBox ticketSowieso = new CheckBox("Ticket läuft sowieso (z. B. Semesterticket, nicht kündbar)");
    private boolean laedt;
    private final TableView<Ort> orte = Ui.tabelle();
    private final Button ortLoeschen = new Button("Ort löschen");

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
        ticketSowieso.selectedProperty().addListener((o, a, an) -> {
            if (laedt) return;
            repo.speichere(repo.ladeEinstellungen().mitTicketLaeuftSowieso(an));
        });
        preisForm.add(ticketSowieso, 1, 3);
        preisForm.add(Ui.formularHinweis("Anhaken, wenn du das Ticket nicht kündigen kannst, z. B. als Semesterticket. "
                + "Dann kostet es auch bei „nur Auto“, und jede Autofahrt sind reine Mehrkosten. "
                + "Ohne Haken zeigt die App, ab wie vielen Zugfahrten sich das Ticket lohnt. "
                + "Gekündigt? Einen Preis von 0 € ab dem Kündigungsdatum eintragen."), 1, 4);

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
        allgemein.add(Ui.formularHinweis("Versicherung, Steuer, Wartung – fließt ab Version 2 in die Auswertung ein."), 1, 2);
        bordcomputer.setPromptText("optional, z. B. 6,4");
        spritpreis.setPromptText("optional, z. B. 1,79");
        allgemein.addRow(3, new Label("Verbrauch laut Bordcomputer (l/100 km)"), bordcomputer);
        allgemein.addRow(4, new Label("Spritpreis (€/Liter)"), spritpreis);
        allgemein.add(Ui.formularHinweis("Startwerte, damit die Autokosten von Anfang an berechnet werden. Der Bordcomputer-Wert "
                + "gilt, bis es zwei Volltankungen gibt – dann rechnet die App mit deinem echten Verbrauch. "
                + "Der Spritpreis gilt nur, bis du den ersten Tankbeleg erfasst; danach zählt der Preis vom neuesten Beleg."), 1, 5);
        Button allgemeinSpeichern = new Button("Einstellungen speichern");
        allgemeinSpeichern.getStyleClass().add("primaer");
        allgemeinSpeichern.setOnAction(e -> allgemeinSpeichern());
        allgemein.add(new HBox(12, allgemeinSpeichern, gespeichert), 1, 6);

        Label ticketTitel = new Label("Deutschland-Ticket");
        ticketTitel.getStyleClass().add("abschnitt");
        Label allgemeinTitel = new Label("Allgemein");
        allgemeinTitel.getStyleClass().add("abschnitt");

        // --- Gespeicherte Orte (Routenrechner) ---
        Label orteTitel = new Label("Gespeicherte Orte");
        orteTitel.getStyleClass().add("abschnitt");
        orte.getColumns().add(Ui.spalte("Name", Ort::name));
        orte.getColumns().add(Ui.spalte("Adresse", Ort::adresse));
        orte.setPlaceholder(new Label("Noch keine Orte – im Routenrechner mit ★ speichern"));
        orte.setPrefHeight(160);
        orte.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> ortLoeschen.setDisable(n == null));
        ortLoeschen.getStyleClass().add("gefahr");
        ortLoeschen.setDisable(true);
        ortLoeschen.setOnAction(e -> {
            Ort o = orte.getSelectionModel().getSelectedItem();
            if (o != null && Ui.bestaetigen("Ort „" + o.name() + "“ löschen?")) {
                repo.loescheOrt(o.id());
                aktualisieren();
            }
        });

        VBox seite = Ui.seite();
        seite.getChildren().addAll(
                Ui.ueberschrift("Einstellungen"),
                ticketTitel,
                Ui.hinweis("Das Ticket zählt jeden Monat voll. Für jeden Monat gilt der Preis, der damals gültig war – "
                        + "bei Preisänderung einfach einen neuen Eintrag mit neuem Gültig-ab-Datum anlegen."),
                preisForm, preise,
                allgemeinTitel, allgemein,
                orteTitel,
                Ui.hinweis("Orte für den Routenrechner auf dem Fahrt-Screen. Neue Orte speicherst du dort mit ★."),
                orte, ortLoeschen);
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
            repo.speichere(new Einstellungen(Ui.zahlLesen(standardstrecke, "Standardstrecke"),
                    Ui.optionaleZahlLesen(fixkosten, "Fixkosten"),
                    Ui.optionaleZahlLesen(bordcomputer, "Verbrauch laut Bordcomputer"),
                    Ui.optionaleZahlLesen(spritpreis, "Spritpreis"),
                    ticketSowieso.isSelected()));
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
        orte.getItems().setAll(repo.alleOrte());
        Einstellungen e = repo.ladeEinstellungen();
        standardstrecke.setText(e.standardstreckeKm() > 0 ? Ui.zahl(e.standardstreckeKm(), 1) : "");
        fixkosten.setText(Ui.zahl(e.fixkostenAutoEurMonat(), 2));
        bordcomputer.setText(e.verbrauchBordcomputerL100() > 0 ? Ui.zahl(e.verbrauchBordcomputerL100(), 1) : "");
        spritpreis.setText(e.spritpreisEurProLiter() > 0 ? Ui.zahl(e.spritpreisEurProLiter(), 3) : "");
        laedt = true;
        ticketSowieso.setSelected(e.ticketLaeuftSowieso());
        laedt = false;
        gespeichert.setText("");
    }
}
