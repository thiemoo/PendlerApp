package de.pendler.desktop.view;

import de.pendler.core.route.Bahndienst;
import de.pendler.core.route.Bahndienst.Bahnstrecke;
import de.pendler.core.route.Bahndienst.Haltestelle;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.prefs.Preferences;

/**
 * Bahn-km zwischen zwei Haltestellen: Namen eingeben, die App sucht die Haltestellen bei Transitous
 * und berechnet die km einer typischen Werktagsverbindung aus dem Streckenverlauf.
 */
public final class BahnDialog {

    /** Ergebnis: km (bei „Hin und zurück“ doppelt) und Beschreibung „Landshut Hbf ⇄ München Hbf“. */
    public record Ergebnis(double km, String beschreibung) {
    }

    private static final ExecutorService HINTERGRUND = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bahnrechner");
        t.setDaemon(true);
        return t;
    });
    private static final String LETZTES_VON = "bahnVon", LETZTES_NACH = "bahnNach", HIN_ZURUECK = "bahnHinZurueck";

    private final Bahndienst dienst;
    private final Stage stage = new Stage();
    private final Feld von = new Feld("z. B. Landshut Hbf");
    private final Feld nach = new Feld("z. B. München Hbf");
    private final CheckBox hinUndZurueck = new CheckBox("Hin und zurück (km verdoppeln)");
    private final Button berechnen = new Button("Strecke berechnen");
    private final Button uebernehmen = new Button("Übernehmen");
    private final Label abschnitte = Ui.hinweis("");
    private final Label status = Ui.hinweis("");
    private final Label gesamt = new Label();
    private Bahnstrecke strecke;
    private boolean beschaeftigt;
    private boolean programmatisch;
    private Ergebnis ergebnis;

    public static Optional<Ergebnis> zeigen(Window besitzer, Bahndienst dienst) {
        BahnDialog d = new BahnDialog(besitzer, dienst);
        d.stage.showAndWait();
        return Optional.ofNullable(d.ergebnis);
    }

    /** Eingabefeld plus Auswahl der gefundenen Haltestellen darunter. */
    private final class Feld {
        final TextField eingabe = new TextField();
        final ComboBox<Haltestelle> treffer = new ComboBox<>();
        String aufgeloestFuer;

        Feld(String hinweis) {
            eingabe.setPromptText(hinweis);
            eingabe.setPrefWidth(420);
            treffer.setPrefWidth(420);
            treffer.setVisible(false);
            treffer.setManaged(false);
            eingabe.textProperty().addListener((o, a, n) -> {
                if (aufgeloestFuer != null && !aufgeloestFuer.equals(text())) {
                    aufgeloestFuer = null;
                    treffer.setVisible(false);
                    treffer.setManaged(false);
                    verwerfen();
                }
            });
            treffer.valueProperty().addListener((o, a, n) -> {
                if (!programmatisch && n != null) berechnen();
            });
        }

        String text() {
            return eingabe.getText() == null ? "" : eingabe.getText().strip();
        }

        Haltestelle gewaehlt() {
            return aufgeloestFuer != null && aufgeloestFuer.equals(text()) ? treffer.getValue() : null;
        }

        void zeigen(List<Haltestelle> liste, Haltestelle wahl) {
            treffer.getItems().setAll(liste);
            treffer.setValue(wahl);
            aufgeloestFuer = text();
            treffer.setVisible(true);
            treffer.setManaged(true);
        }
    }

    private BahnDialog(Window besitzer, Bahndienst dienst) {
        this.dienst = dienst;
        Preferences p = speicher();
        von.eingabe.setText(p.get(LETZTES_VON, ""));
        nach.eingabe.setText(p.get(LETZTES_NACH, ""));
        hinUndZurueck.setSelected(p.getBoolean(HIN_ZURUECK, true));
        hinUndZurueck.selectedProperty().addListener((o, a, n) -> gesamtAnzeigen());

        GridPane form = Ui.formular();
        form.addRow(0, new Label("Von"), new VBox(4, von.eingabe, von.treffer));
        form.addRow(1, new Label("Nach"), new VBox(4, nach.eingabe, nach.treffer));
        form.add(hinUndZurueck, 1, 2);

        berechnen.getStyleClass().add("primaer");
        berechnen.setDefaultButton(true);
        berechnen.setOnAction(e -> berechnen());
        uebernehmen.getStyleClass().add("primaer");
        uebernehmen.setDisable(true);
        uebernehmen.setOnAction(e -> uebernehmen());
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setCancelButton(true);
        abbrechen.setOnAction(e -> stage.close());
        gesamt.getStyleClass().add("karte-wert");

        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox unten = new HBox(12, gesamt, luecke, berechnen, uebernehmen, abbrechen);
        unten.setAlignment(Pos.CENTER_LEFT);

        VBox wurzel = Ui.seite();
        wurzel.getChildren().addAll(
                Ui.ueberschrift("Bahnstrecke berechnen"),
                Ui.hinweis("Start- und Zielbahnhof eingeben. Die App sucht eine typische Verbindung an einem Werktag "
                        + "um 7:30 Uhr und berechnet die gefahrenen Bahn-km aus dem Streckenverlauf (Fußwege zählen nicht). "
                        + "Stimmt ein Bahnhof nicht, darunter einen anderen wählen."),
                form, abschnitte, status, unten,
                Ui.hinweis("Die Bahnhofsnamen werden an Transitous (transitous.org) geschickt, einen freien Fahrplandienst."));

        Scene scene = new Scene(wurzel, 720, 520);
        scene.getStylesheets().add(BahnDialog.class.getResource("/de/pendler/desktop/style.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Bahnstrecke berechnen");
        stage.initOwner(besitzer);
        stage.initModality(Modality.WINDOW_MODAL);
    }

    private static Preferences speicher() {
        return Preferences.userNodeForPackage(BahnDialog.class);
    }

    private void verwerfen() {
        strecke = null;
        gesamt.setText("");
        abschnitte.setText("");
        uebernehmen.setDisable(true);
    }

    private void berechnen() {
        if (beschaeftigt) return;
        String textVon = von.text(), textNach = nach.text();
        if (textVon.isEmpty() || textNach.isEmpty()) {
            status.setText("Bitte Start- und Zielbahnhof eingeben.");
            return;
        }
        Haltestelle vorherVon = von.gewaehlt(), vorherNach = nach.gewaehlt();
        List<Haltestelle> listeVon = vorherVon == null ? null : List.copyOf(von.treffer.getItems());
        List<Haltestelle> listeNach = vorherNach == null ? null : List.copyOf(nach.treffer.getItems());
        setzeBeschaeftigt(true, "Frage den Fahrplan … (dauert ein paar Sekunden)");
        HINTERGRUND.submit(() -> {
            try {
                List<Haltestelle> lv = listeVon != null ? listeVon : suche(textVon);
                Haltestelle hv = vorherVon != null ? vorherVon : lv.get(0);
                List<Haltestelle> ln = listeNach != null ? listeNach : suche(textNach);
                Haltestelle hn = vorherNach != null ? vorherNach : ln.get(0);
                if (hv.id().equals(hn.id())) throw new IOException("Start und Ziel sind dieselbe Haltestelle.");
                Bahnstrecke s = dienst.strecke(hv, hn);
                Platform.runLater(() -> anzeigen(textVon, textNach, lv, hv, ln, hn, s));
            } catch (Exception ex) {
                String text = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                Platform.runLater(() -> setzeBeschaeftigt(false, text));
            }
        });
    }

    private List<Haltestelle> suche(String text) throws IOException {
        List<Haltestelle> l = dienst.sucheHaltestelle(text);
        if (l.isEmpty()) throw new IOException("Keine Haltestelle gefunden für „" + text + "“ – z. B. „Landshut Hbf“ versuchen.");
        return l;
    }

    private void anzeigen(String textVon, String textNach, List<Haltestelle> lv, Haltestelle hv,
                          List<Haltestelle> ln, Haltestelle hn, Bahnstrecke s) {
        if (!textVon.equals(von.text()) || !textNach.equals(nach.text())) {
            setzeBeschaeftigt(false, "Eingaben wurden geändert – bitte erneut „Strecke berechnen“.");
            return;
        }
        programmatisch = true;
        try {
            von.zeigen(lv, hv);
            nach.zeigen(ln, hn);
        } finally {
            programmatisch = false;
        }
        strecke = s;
        StringBuilder text = new StringBuilder("Verbindung: ");
        for (int i = 0; i < s.abschnitte().size(); i++) {
            var a = s.abschnitte().get(i);
            if (i > 0) text.append("  ·  ");
            text.append(a.linie()).append(" ").append(a.von()).append(" → ").append(a.nach())
                    .append(" (").append(Ui.km(runden(a.km()))).append(")");
        }
        abschnitte.setText(text.toString());
        Preferences p = speicher();
        p.put(LETZTES_VON, textVon);
        p.put(LETZTES_NACH, textNach);
        gesamtAnzeigen();
        uebernehmen.setDisable(false);
        setzeBeschaeftigt(false, "");
    }

    private void gesamtAnzeigen() {
        speicher().putBoolean(HIN_ZURUECK, hinUndZurueck.isSelected());
        if (strecke == null) return;
        gesamt.setText("Bahn-km: " + Ui.km(runden(km())));
    }

    private double km() {
        return strecke.km() * (hinUndZurueck.isSelected() ? 2 : 1);
    }

    private void setzeBeschaeftigt(boolean an, String text) {
        beschaeftigt = an;
        berechnen.setDisable(an);
        status.setText(text);
    }

    private void uebernehmen() {
        if (strecke == null) return;
        String pfeil = hinUndZurueck.isSelected() ? " ⇄ " : " → ";
        ergebnis = new Ergebnis(runden(km()), von.gewaehlt().name() + pfeil + nach.gewaehlt().name());
        stage.close();
    }

    private static double runden(double km) {
        return Math.round(km * 10) / 10.0;
    }
}
