package de.pendler.desktop.view;

import de.pendler.core.model.Tankbeleg;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/** Formular für Tankbelege, darunter die Liste aller Belege. Zeile anklicken = bearbeiten. */
public final class TankbelegAnsicht implements Ansicht {

    private final PendlerRepository repo;
    private final VBox wurzel = Ui.seite();
    private final DatePicker datum = Ui.datumsfeld();
    private final TextField betrag = new TextField();
    private final TextField liter = new TextField();
    private final TextField kmStand = new TextField();
    private final Button speichern = new Button("Beleg speichern");
    private final Button neu = new Button("Neu");
    private final Button loeschen = new Button("Löschen");
    private final TableView<Tankbeleg> tabelle = Ui.tabelle();
    private Long bearbeiteId;

    public TankbelegAnsicht(PendlerRepository repo) {
        this.repo = repo;

        betrag.setPromptText("z. B. 72,40");
        liter.setPromptText("z. B. 41,3");
        kmStand.setPromptText("z. B. 58210");

        GridPane form = Ui.formular();
        form.addRow(0, new Label("Datum"), datum);
        form.addRow(1, new Label("Betrag (€)"), betrag);
        form.addRow(2, new Label("Liter"), liter);
        form.addRow(3, new Label("km-Stand"), kmStand);
        speichern.getStyleClass().add("primaer");
        speichern.setDefaultButton(true);
        loeschen.getStyleClass().add("gefahr");
        form.add(new HBox(8, speichern, neu, loeschen), 1, 4);

        tabelle.getColumns().add(Ui.spalte("Datum", b -> Ui.datum(b.datum())));
        tabelle.getColumns().add(Ui.spalte("Betrag", b -> Ui.euro(b.betragEur())));
        tabelle.getColumns().add(Ui.spalte("Liter", b -> Ui.zahl(b.liter(), 2)));
        tabelle.getColumns().add(Ui.spalte("€/Liter", b -> Ui.zahl(b.preisProLiter(), 3)));
        tabelle.getColumns().add(Ui.spalte("km-Stand", b -> Ui.zahl(b.kmStand(), 0)));
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, b) -> {
            if (b != null) bearbeiten(b);
        });
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        speichern.setOnAction(e -> speichern());
        neu.setOnAction(e -> leeren());
        loeschen.setOnAction(e -> loeschen());

        wurzel.getChildren().addAll(
                Ui.ueberschrift("Tankbeleg"),
                Ui.hinweis("Immer volltanken und den km-Stand vom Tacho eintragen – dann stimmen Verbrauch und Kosten pro km. "
                        + "Gerechnet wird ab dem zweiten Beleg."),
                form, tabelle);
        leeren();
    }

    private void speichern() {
        try {
            Tankbeleg b = new Tankbeleg(bearbeiteId, Ui.datumLesen(datum),
                    Ui.zahlLesen(betrag, "Betrag"), Ui.zahlLesen(liter, "Liter"), Ui.ganzzahlLesen(kmStand, "km-Stand"));
            repo.speichere(b);
            leeren();
            aktualisieren();
        } catch (RuntimeException ex) {
            Ui.fehler(ex);
        }
    }

    private void loeschen() {
        if (bearbeiteId == null) return;
        if (!Ui.bestaetigen("Diesen Tankbeleg löschen?")) return;
        repo.loescheTankbeleg(bearbeiteId);
        leeren();
        aktualisieren();
    }

    private void bearbeiten(Tankbeleg b) {
        bearbeiteId = b.id();
        datum.setValue(b.datum());
        betrag.setText(Ui.zahl(b.betragEur(), 2));
        liter.setText(Ui.zahl(b.liter(), 2));
        kmStand.setText(String.valueOf(b.kmStand()));
        speichern.setText("Änderung speichern");
        loeschen.setDisable(false);
    }

    private void leeren() {
        bearbeiteId = null;
        datum.setValue(LocalDate.now());
        betrag.clear();
        liter.clear();
        kmStand.clear();
        speichern.setText("Beleg speichern");
        loeschen.setDisable(true);
        tabelle.getSelectionModel().clearSelection();
    }

    @Override
    public Node knoten() {
        return wurzel;
    }

    @Override
    public void aktualisieren() {
        tabelle.getItems().setAll(repo.alleTankbelege());
    }
}
