package de.pendler.desktop.view;

import de.pendler.core.model.Ort;
import de.pendler.core.repo.PendlerRepository;
import de.pendler.core.route.Koordinate;
import de.pendler.core.route.Ortstreffer;
import de.pendler.core.route.Route;
import de.pendler.core.route.Routendienst;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Routenrechner: Stationen der Reihe nach eingeben (Adresse, Ortsname oder gespeicherter Ort),
 * die App sucht die Orte bei OpenStreetMap und berechnet die gefahrenen km.
 */
public final class RoutenDialog {

    /** Was der Dialog zurückgibt: Strecke in km und eine kurze Beschreibung „Zuhause → Rewe → Hochschule“. */
    public record Ergebnis(double km, String beschreibung) {
    }

    private static final ExecutorService HINTERGRUND = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "routenrechner");
        t.setDaemon(true);
        return t;
    });

    private final PendlerRepository repo;
    private final Routendienst dienst;
    private final Stage stage = new Stage();
    private final VBox stationenBox = new VBox(10);
    private final List<Station> stationen = new ArrayList<>();
    private final CheckBox rueckfahrt = new CheckBox("Zurück zum Start");
    private final Button neueStation = new Button("+ Station");
    private final Button berechnen = new Button("Strecke berechnen");
    private final Button uebernehmen = new Button("Übernehmen");
    private final Label status = Ui.hinweis("");
    private final Label gesamt = new Label();
    private List<Ort> orte;
    private Route route;
    private List<String> routeTexte;
    private boolean routeMitRueckfahrt;
    private boolean beschaeftigt;
    private boolean programmatisch;
    private Ergebnis ergebnis;

    public static Optional<Ergebnis> zeigen(Window besitzer, PendlerRepository repo, Routendienst dienst) {
        RoutenDialog d = new RoutenDialog(besitzer, repo, dienst);
        d.stage.showAndWait();
        return Optional.ofNullable(d.ergebnis);
    }

    private RoutenDialog(Window besitzer, PendlerRepository repo, Routendienst dienst) {
        this.repo = repo;
        this.dienst = dienst;
        this.orte = repo.alleOrte();

        String start = orte.stream().map(Ort::name).filter("Zuhause"::equalsIgnoreCase).findFirst().orElse("");
        stationHinzufuegen(start);
        stationHinzufuegen("");

        rueckfahrt.setSelected(true);
        rueckfahrt.selectedProperty().addListener((o, a, n) -> routeVerwerfen());
        neueStation.setOnAction(e -> {
            stationHinzufuegen("");
            stationen.get(stationen.size() - 1).eingabe.requestFocus();
        });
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

        Label titel = Ui.ueberschrift("Route berechnen");
        Label hilfe = Ui.hinweis("Stationen der Reihe nach eintragen – Adresse, Ortsname oder ein gespeicherter Ort. "
                + "Bei „Rewe“ oder „Shell“ nimmt die App den Treffer in der Nähe der vorherigen Station; "
                + "stimmt er nicht, darunter einen anderen wählen. Mit ★ merkst du dir einen Ort, z. B. als „Zuhause“.");
        Label datenschutz = Ui.hinweis("Die Eingaben werden zur Suche an OpenStreetMap (Nominatim, OSRM) geschickt.");

        ScrollPane scroll = new ScrollPane(stationenBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox steuerung = new HBox(12, neueStation, rueckfahrt);
        steuerung.setAlignment(Pos.CENTER_LEFT);
        HBox ergebnisZeile = new HBox(12, gesamt, luecke, berechnen, uebernehmen, abbrechen);
        ergebnisZeile.setAlignment(Pos.CENTER_LEFT);

        VBox wurzel = Ui.seite();
        wurzel.getChildren().addAll(titel, hilfe, scroll, steuerung, status, ergebnisZeile, datenschutz);

        Scene scene = new Scene(wurzel, 820, 600);
        scene.getStylesheets().add(RoutenDialog.class.getResource("/de/pendler/desktop/style.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Route berechnen");
        stage.initOwner(besitzer);
        stage.initModality(Modality.WINDOW_MODAL);
    }

    // ---------- Stationen ----------

    private final class Station {
        final Label nummer = new Label();
        final ComboBox<String> eingabe = new ComboBox<>();
        final Button merken = new Button("★");
        final Button entfernen = new Button("✕");
        final ComboBox<Ortstreffer> treffer = new ComboBox<>();
        final Label abschnitt = Ui.hinweis("");
        final HBox trefferZeile;
        final VBox knoten;
        /** Eingabetext, zu dem die Treffer gehören; ändert sich der Text, sind sie ungültig. */
        String aufgeloestFuer;

        Station(String text) {
            nummer.setMinWidth(28);
            nummer.getStyleClass().add("abschnitt");
            eingabe.setEditable(true);
            eingabe.setPromptText("Adresse, Ort oder gespeicherter Ort");
            eingabe.setPrefWidth(520);
            eingabe.getItems().setAll(ortNamen());
            eingabe.getEditor().setText(text);
            eingabe.getEditor().textProperty().addListener((o, a, n) -> {
                if (aufgeloestFuer != null && !aufgeloestFuer.equals(text())) {
                    aufgeloestFuer = null;
                    trefferAusblenden();
                    routeVerwerfen();
                }
            });

            merken.setTooltip(new Tooltip("Diesen Ort speichern (z. B. als „Zuhause“)"));
            merken.setDisable(true);
            merken.setOnAction(e -> merken(this));
            entfernen.setTooltip(new Tooltip("Station entfernen"));
            entfernen.setOnAction(e -> entfernen(this));

            treffer.setPrefWidth(520);
            treffer.setTooltip(new Tooltip("Gefundener Ort – bei Bedarf einen anderen Treffer wählen"));
            treffer.valueProperty().addListener((o, a, n) -> {
                if (!programmatisch && n != null) berechnen();
            });

            HBox zeile = new HBox(8, nummer, eingabe, merken, entfernen);
            zeile.setAlignment(Pos.CENTER_LEFT);
            Region einzug = new Region();
            einzug.setMinWidth(36);
            trefferZeile = new HBox(8, einzug, treffer, abschnitt);
            trefferZeile.setAlignment(Pos.CENTER_LEFT);
            knoten = new VBox(4, zeile, trefferZeile);
            trefferAusblenden();
        }

        String text() {
            String t = eingabe.getEditor().getText();
            return t == null ? "" : t.strip();
        }

        Ortstreffer gewaehlt() {
            return aufgeloestFuer != null && aufgeloestFuer.equals(text()) ? treffer.getValue() : null;
        }

        void trefferAusblenden() {
            trefferZeile.setVisible(false);
            trefferZeile.setManaged(false);
            merken.setDisable(true);
            abschnitt.setText("");
        }

        void trefferZeigen(List<Ortstreffer> liste, Ortstreffer wahl) {
            treffer.getItems().setAll(liste);
            treffer.setValue(wahl);
            aufgeloestFuer = text();
            trefferZeile.setVisible(true);
            trefferZeile.setManaged(true);
            merken.setDisable(false);
        }
    }

    private List<String> ortNamen() {
        return orte.stream().map(Ort::name).toList();
    }

    private void stationHinzufuegen(String text) {
        Station s = new Station(text);
        stationen.add(s);
        stationenBox.getChildren().add(s.knoten);
        nummerieren();
        routeVerwerfen();
    }

    private void entfernen(Station s) {
        if (stationen.size() <= 2) {
            s.eingabe.getEditor().clear();
            return;
        }
        stationen.remove(s);
        stationenBox.getChildren().remove(s.knoten);
        nummerieren();
        routeVerwerfen();
    }

    private void nummerieren() {
        for (int i = 0; i < stationen.size(); i++) stationen.get(i).nummer.setText((i + 1) + ".");
    }

    private void merken(Station s) {
        Ortstreffer t = s.gewaehlt();
        if (t == null) return;
        TextInputDialog frage = new TextInputDialog(s.text());
        frage.initOwner(stage);
        frage.setTitle("Ort speichern");
        frage.setHeaderText(t.beschreibung());
        frage.setContentText("Name, z. B. Zuhause oder Hochschule:");
        frage.showAndWait().map(String::strip).filter(n -> !n.isEmpty()).ifPresent(name -> {
            repo.speichere(new Ort(null, name, t.beschreibung(), t.koordinate()));
            orte = repo.alleOrte();
            for (Station st : stationen) {
                String text = st.text();
                String aufgeloest = st.aufgeloestFuer;
                st.eingabe.getItems().setAll(ortNamen());
                st.eingabe.getEditor().setText(text);
                st.aufgeloestFuer = aufgeloest;
            }
            s.aufgeloestFuer = name; // Treffer bleibt gültig, auch wenn der Text jetzt der Name ist
            s.eingabe.getEditor().setText(name);
            if (route != null) routeTexte = stationen.stream().map(Station::text).toList();
            status.setText("„" + name + "“ gespeichert – ab jetzt einfach den Namen eingeben oder aus der Liste wählen.");
        });
    }

    // ---------- Berechnen ----------

    private void routeVerwerfen() {
        route = null;
        gesamt.setText("");
        uebernehmen.setDisable(true);
    }

    private void berechnen() {
        if (beschaeftigt) return;
        List<String> texte = stationen.stream().map(Station::text).toList();
        if (texte.stream().anyMatch(String::isEmpty)) {
            status.setText("Bitte alle Stationen ausfüllen oder leere mit ✕ entfernen.");
            return;
        }
        List<Ortstreffer> vorher = stationen.stream().map(Station::gewaehlt).toList();
        List<List<Ortstreffer>> vorherListen = stationen.stream()
                .map(s -> s.gewaehlt() == null ? List.<Ortstreffer>of() : List.copyOf(s.treffer.getItems()))
                .toList();
        boolean zurueck = rueckfahrt.isSelected();
        List<Ort> favoriten = orte;
        long neueSuchen = vorher.stream().filter(v -> v == null).count();

        beschaeftigtSetzen(true, neueSuchen > 0
                ? "Suche Orte bei OpenStreetMap … (etwa eine Sekunde pro Station)"
                : "Berechne Strecke …");
        HINTERGRUND.submit(() -> {
            try {
                List<List<Ortstreffer>> listen = new ArrayList<>();
                List<Ortstreffer> wahl = new ArrayList<>();
                Koordinate vorige = null;
                for (int i = 0; i < texte.size(); i++) {
                    List<Ortstreffer> liste;
                    Ortstreffer w;
                    Ort favorit = favorit(favoriten, texte.get(i));
                    if (vorher.get(i) != null) {
                        liste = vorherListen.get(i);
                        w = vorher.get(i);
                    } else if (favorit != null) {
                        w = new Ortstreffer(favorit.name() + (favorit.adresse().isEmpty() ? "" : " – " + favorit.adresse()),
                                favorit.koordinate());
                        liste = List.of(w);
                    } else {
                        liste = dienst.suche(texte.get(i), vorige);
                        if (liste.isEmpty()) {
                            throw new IOException("Nichts gefunden für „" + texte.get(i)
                                    + "“ – bitte genauer eingeben, z. B. mit Straße oder Ort.");
                        }
                        w = liste.get(0);
                    }
                    listen.add(liste);
                    wahl.add(w);
                    vorige = w.koordinate();
                }
                List<Koordinate> punkte = new ArrayList<>(wahl.stream().map(Ortstreffer::koordinate).toList());
                if (zurueck) punkte.add(punkte.get(0));
                Route r = dienst.route(punkte);
                Platform.runLater(() -> anzeigen(texte, listen, wahl, r, zurueck));
            } catch (Exception ex) {
                String text = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                Platform.runLater(() -> beschaeftigtSetzen(false, text));
            }
        });
    }

    private static Ort favorit(List<Ort> favoriten, String text) {
        return favoriten.stream().filter(o -> o.name().equalsIgnoreCase(text)).findFirst().orElse(null);
    }

    private void anzeigen(List<String> texte, List<List<Ortstreffer>> listen, List<Ortstreffer> wahl, Route r, boolean zurueck) {
        if (!texte.equals(stationen.stream().map(Station::text).toList()) || zurueck != rueckfahrt.isSelected()) {
            beschaeftigtSetzen(false, "Eingaben wurden geändert – bitte erneut „Strecke berechnen“.");
            return;
        }
        programmatisch = true;
        try {
            for (int i = 0; i < stationen.size(); i++) {
                Station s = stationen.get(i);
                s.trefferZeigen(listen.get(i), wahl.get(i));
                s.abschnitt.setText(i == 0 ? "Start" : "+ " + Ui.km(runden(r.abschnitteKm().get(i - 1))));
            }
        } finally {
            programmatisch = false;
        }
        route = r;
        routeTexte = texte;
        routeMitRueckfahrt = zurueck;
        String rueckweg = zurueck ? " (davon Rückweg " + Ui.km(runden(r.abschnitteKm().get(r.abschnitteKm().size() - 1))) + ")" : "";
        gesamt.setText("Gesamt: " + Ui.km(runden(r.gesamtKm())));
        uebernehmen.setDisable(false);
        beschaeftigtSetzen(false, "Strecke mit dem Auto laut OpenStreetMap" + rueckweg + ".");
    }

    private void beschaeftigtSetzen(boolean an, String text) {
        beschaeftigt = an;
        berechnen.setDisable(an);
        neueStation.setDisable(an);
        status.setText(text);
    }

    private void uebernehmen() {
        if (route == null) return;
        List<String> namen = new ArrayList<>(routeTexte);
        if (routeMitRueckfahrt) namen.add(namen.get(0));
        ergebnis = new Ergebnis(runden(route.gesamtKm()), String.join(" → ", namen));
        stage.close();
    }

    private static double runden(double km) {
        return Math.round(km * 10) / 10.0;
    }
}
