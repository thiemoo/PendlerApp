package de.pendler.desktop.view;

import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Verkehrsmittel;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/** Formular für Fahrten (Standardstrecke vorausgefüllt), darunter die Liste aller Fahrten. */
public final class FahrtAnsicht implements Ansicht {

    private final PendlerRepository repo;
    private final VBox wurzel = Ui.seite();
    private final DatePicker datum = Ui.datumsfeld();
    private final ToggleGroup mittel = new ToggleGroup();
    private final RadioButton auto = new RadioButton("Auto");
    private final RadioButton zug = new RadioButton("Zug");
    private final TextField km = new TextField();
    private final Button speichern = new Button("Fahrt speichern");
    private final Button neu = new Button("Neu");
    private final Button loeschen = new Button("Löschen");
    private final TableView<Fahrt> tabelle = Ui.tabelle();
    private Long bearbeiteId;

    public FahrtAnsicht(PendlerRepository repo) {
        this.repo = repo;

        auto.setToggleGroup(mittel);
        zug.setToggleGroup(mittel);
        auto.setUserData(Verkehrsmittel.AUTO);
        zug.setUserData(Verkehrsmittel.ZUG);
        km.setPromptText("Strecke in km");

        GridPane form = Ui.formular();
        form.addRow(0, new Label("Datum"), datum);
        form.addRow(1, new Label("Verkehrsmittel"), new HBox(16, auto, zug));
        form.addRow(2, new Label("Strecke (km)"), km);
        speichern.getStyleClass().add("primaer");
        speichern.setDefaultButton(true);
        loeschen.getStyleClass().add("gefahr");
        form.add(new HBox(8, speichern, neu, loeschen), 1, 3);

        tabelle.getColumns().add(Ui.spalte("Datum", f -> Ui.datum(f.datum())));
        tabelle.getColumns().add(Ui.spalte("Verkehrsmittel", f -> f.verkehrsmittel().anzeigename()));
        tabelle.getColumns().add(Ui.spalte("Strecke", f -> Ui.km(f.km())));
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, f) -> {
            if (f != null) bearbeiten(f);
        });
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        speichern.setOnAction(e -> speichern());
        neu.setOnAction(e -> leeren());
        loeschen.setOnAction(e -> loeschen());

        wurzel.getChildren().addAll(
                Ui.ueberschrift("Fahrt"),
                Ui.hinweis("Pro Pendeltag eine Fahrt eintragen. Hin und zurück zählt als eine Fahrt, "
                        + "wenn die Standardstrecke beide Wege enthält."),
                form, tabelle);
        leeren();
    }

    private void speichern() {
        try {
            if (mittel.getSelectedToggle() == null) throw new IllegalArgumentException("Bitte Auto oder Zug wählen");
            Verkehrsmittel vm = (Verkehrsmittel) mittel.getSelectedToggle().getUserData();
            Verkehrsmittel zuletzt = vm;
            repo.speichere(new Fahrt(bearbeiteId, Ui.datumLesen(datum), vm, Ui.zahlLesen(km, "Strecke")));
            leeren();
            // Für die nächste Eingabe das zuletzt gewählte Verkehrsmittel behalten
            (zuletzt == Verkehrsmittel.AUTO ? auto : zug).setSelected(true);
            aktualisieren();
        } catch (RuntimeException ex) {
            Ui.fehler(ex);
        }
    }

    private void loeschen() {
        if (bearbeiteId == null) return;
        if (!Ui.bestaetigen("Diese Fahrt löschen?")) return;
        repo.loescheFahrt(bearbeiteId);
        leeren();
        aktualisieren();
    }

    private void bearbeiten(Fahrt f) {
        bearbeiteId = f.id();
        datum.setValue(f.datum());
        (f.verkehrsmittel() == Verkehrsmittel.AUTO ? auto : zug).setSelected(true);
        km.setText(Ui.zahl(f.km(), 1));
        speichern.setText("Änderung speichern");
        loeschen.setDisable(false);
    }

    private void leeren() {
        bearbeiteId = null;
        datum.setValue(LocalDate.now());
        standardstreckeEintragen();
        speichern.setText("Fahrt speichern");
        loeschen.setDisable(true);
        tabelle.getSelectionModel().clearSelection();
    }

    private void standardstreckeEintragen() {
        double standard = repo.ladeEinstellungen().standardstreckeKm();
        km.setText(standard > 0 ? Ui.zahl(standard, standard == Math.rint(standard) ? 0 : 1) : "");
    }

    @Override
    public Node knoten() {
        return wurzel;
    }

    @Override
    public void aktualisieren() {
        if (bearbeiteId == null) standardstreckeEintragen();
        tabelle.getItems().setAll(repo.alleFahrten());
    }
}
