package de.pendler.desktop.view;

import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Verkehrsmittel;
import de.pendler.core.repo.PendlerRepository;
import de.pendler.core.route.Routendienst;
import de.pendler.desktop.route.OsmRoutendienst;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Formular für Fahrten (Standardstrecke vorausgefüllt), darunter die Liste aller Fahrten. */
public final class FahrtAnsicht implements Ansicht {

    private final PendlerRepository repo;
    private final VBox wurzel = Ui.seite();
    private final DatePicker datum = Ui.datumsfeld();
    private final ToggleGroup mittel = new ToggleGroup();
    private final RadioButton auto = new RadioButton("Auto");
    private final RadioButton zug = new RadioButton("Zug");
    private final TextField km = new TextField();
    private final ComboBox<String> notiz = new ComboBox<>();
    private final CheckBox privat = new CheckBox("Privatfahrt (zählt nicht zum Pendeln)");
    private final Button speichern = new Button("Fahrt speichern");
    private final Button neu = new Button("Neu");
    private final Button loeschen = new Button("Löschen");
    private final TableView<Fahrt> tabelle = Ui.tabelle();
    private Long bearbeiteId;
    /** Eine Instanz für die ganze App, damit Wartezeit und Cache der Ortssuche geteilt werden. */
    private final Routendienst routendienst = new OsmRoutendienst();

    public FahrtAnsicht(PendlerRepository repo) {
        this.repo = repo;

        auto.setToggleGroup(mittel);
        zug.setToggleGroup(mittel);
        auto.setUserData(Verkehrsmittel.AUTO);
        zug.setUserData(Verkehrsmittel.ZUG);
        km.setPromptText("Strecke in km");
        notiz.setEditable(true);
        notiz.setPromptText("optional, z. B. Hochschule, Arbeit, Kinder bringen");
        notiz.setPrefWidth(320);

        GridPane form = Ui.formular();
        form.addRow(0, new Label("Datum"), datum);
        form.addRow(1, new Label("Verkehrsmittel"), new HBox(16, auto, zug));
        Label kmLabel = new Label("Strecke (km)");
        Button route = new Button("Route berechnen …");
        route.setTooltip(new Tooltip("km aus Stationen berechnen, z. B. Zuhause → Tankstelle → Hochschule → Zuhause"));
        route.setOnAction(e -> routeBerechnen());
        HBox kmZeile = new HBox(8, km, route);
        form.addRow(2, kmLabel, kmZeile);
        // Zugfahrten brauchen keine km: Feld nur bei Auto zeigen
        mittel.selectedToggleProperty().addListener((o, alt, gewaehlt) -> {
            boolean istAuto = gewaehlt == auto;
            for (Node n : List.of(kmLabel, kmZeile)) {
                n.setVisible(istAuto);
                n.setManaged(istAuto);
            }
        });
        auto.setSelected(true);
        form.addRow(3, new Label("Notiz"), notiz);
        privat.setTooltip(new Tooltip("Z. B. Ausflug mit dem Ticket nach Nürnberg oder Kinder bringen – "
                + "wird getrennt gezeigt und verfälscht den Pendel-Vergleich nicht"));
        form.add(privat, 1, 4);
        speichern.getStyleClass().add("primaer");
        speichern.setDefaultButton(true);
        loeschen.getStyleClass().add("gefahr");
        form.add(new HBox(8, speichern, neu, loeschen), 1, 5);

        tabelle.getColumns().add(Ui.spalte("Datum", f -> Ui.datum(f.datum())));
        tabelle.getColumns().add(Ui.spalte("Verkehrsmittel", f -> f.verkehrsmittel().anzeigename()));
        tabelle.getColumns().add(Ui.spalte("Strecke", f -> f.verkehrsmittel() == Verkehrsmittel.AUTO ? Ui.km(f.km()) : "–"));
        tabelle.getColumns().add(Ui.spalte("Art", f -> f.privat() ? "Privat" : "Pendeln"));
        tabelle.getColumns().add(Ui.spalte("Notiz", Fahrt::notiz));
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
                        + "wenn die Standardstrecke beide Wege enthält. Zugfahrten brauchen keine km – "
                        + "das Ticket kostet pauschal. Für den Vergleich „nur Auto“ zählt jede Zugfahrt mit der Standardstrecke. "
                        + "Fahrten, die nichts mit dem Pendeln zu tun haben, als „Privatfahrt“ markieren."),
                form, tabelle);
        leeren();
    }

    private void speichern() {
        try {
            if (mittel.getSelectedToggle() == null) throw new IllegalArgumentException("Bitte Auto oder Zug wählen");
            Verkehrsmittel vm = (Verkehrsmittel) mittel.getSelectedToggle().getUserData();
            Verkehrsmittel zuletzt = vm;
            // Editierbare ComboBox: getippten Text direkt aus dem Editor lesen (getValue kommt erst nach Enter)
            String text = notiz.getEditor().getText();
            boolean istPrivat = privat.isSelected();
            repo.speichere(vm == Verkehrsmittel.ZUG
                    ? Fahrt.zug(bearbeiteId, Ui.datumLesen(datum), text, istPrivat)
                    : new Fahrt(bearbeiteId, Ui.datumLesen(datum), vm, Ui.zahlLesen(km, "Strecke"), text, istPrivat));
            leeren();
            // Für die nächste Eingabe das zuletzt gewählte Verkehrsmittel behalten
            (zuletzt == Verkehrsmittel.AUTO ? auto : zug).setSelected(true);
            aktualisieren();
        } catch (RuntimeException ex) {
            Ui.fehler(ex);
        }
    }

    private void routeBerechnen() {
        RoutenDialog.zeigen(wurzel.getScene().getWindow(), repo, routendienst).ifPresent(r -> {
            km.setText(Ui.zahl(r.km(), 1));
            // Route als Notiz übernehmen, aber nichts überschreiben, was schon drinsteht
            if (notiz.getEditor().getText() == null || notiz.getEditor().getText().isBlank()) {
                notiz.getEditor().setText(r.beschreibung());
            }
        });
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
        if (f.verkehrsmittel() == Verkehrsmittel.AUTO) {
            km.setText(Ui.zahl(f.km(), 1));
        } else {
            standardstreckeEintragen(); // falls beim Bearbeiten auf Auto umgestellt wird
        }
        notiz.setValue(f.notiz());
        notiz.getEditor().setText(f.notiz());
        privat.setSelected(f.privat());
        speichern.setText("Änderung speichern");
        loeschen.setDisable(false);
    }

    private void leeren() {
        bearbeiteId = null;
        datum.setValue(LocalDate.now());
        standardstreckeEintragen();
        notiz.setValue(null);
        notiz.getEditor().clear();
        privat.setSelected(false); // die meisten Fahrten sind Pendelfahrten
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
        List<Fahrt> fahrten = repo.alleFahrten();
        tabelle.getItems().setAll(fahrten);
        notizVorschlaegeSetzen(fahrten);
    }

    /** Bisherige Notizen als Auswahl, die häufigsten zuerst. */
    private void notizVorschlaegeSetzen(List<Fahrt> fahrten) {
        Map<String, Long> haeufigkeit = fahrten.stream()
                .filter(Fahrt::hatNotiz)
                .collect(Collectors.groupingBy(Fahrt::notiz, Collectors.counting()));
        String getippt = notiz.getEditor().getText();
        notiz.getItems().setAll(haeufigkeit.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList());
        notiz.getEditor().setText(getippt); // setAll darf den Editor-Text nicht überschreiben
    }
}
