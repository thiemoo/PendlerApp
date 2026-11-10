package de.pendler.desktop;

import de.pendler.desktop.db.SqliteRepository;
import de.pendler.desktop.view.Ansicht;
import de.pendler.desktop.view.AuswertungAnsicht;
import de.pendler.desktop.view.EinstellungenAnsicht;
import de.pendler.desktop.view.FahrtAnsicht;
import de.pendler.desktop.view.TankbelegAnsicht;
import de.pendler.desktop.view.UebersichtAnsicht;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PendlerFenster extends Application {

    /** Datenbankdatei; mit {@code -Dpendler.db=...} überschreibbar. */
    private static Path datenbankDatei() {
        String pfad = System.getProperty("pendler.db");
        return pfad != null ? Path.of(pfad) : Path.of(System.getProperty("user.home"), ".pendlerapp", "pendler.db");
    }

    private SqliteRepository repo;

    @Override
    public void start(Stage stage) {
        repo = new SqliteRepository(datenbankDatei());

        BorderPane root = new BorderPane();
        Map<String, Ansicht> ansichten = new LinkedHashMap<>();
        ansichten.put("Übersicht", new UebersichtAnsicht(repo));
        ansichten.put("Tankbeleg", new TankbelegAnsicht(repo));
        ansichten.put("Fahrt", new FahrtAnsicht(repo));
        ansichten.put("Auswertung", new AuswertungAnsicht(repo));
        ansichten.put("Einstellungen", new EinstellungenAnsicht(repo));

        VBox seitenleiste = new VBox();
        seitenleiste.getStyleClass().add("seitenleiste");
        Label titel = new Label("Fahrtkosten");
        titel.getStyleClass().add("app-titel");
        seitenleiste.getChildren().add(titel);

        ToggleGroup gruppe = new ToggleGroup();
        ansichten.forEach((name, ansicht) -> {
            ToggleButton knopf = new ToggleButton(name);
            knopf.setToggleGroup(gruppe);
            knopf.setMaxWidth(Double.MAX_VALUE);
            knopf.getStyleClass().add("nav-knopf");
            knopf.setOnAction(e -> {
                knopf.setSelected(true); // Abwählen per Klick verhindern
                ansicht.aktualisieren();
                root.setCenter(ansicht.knoten());
            });
            seitenleiste.getChildren().add(knopf);
        });
        root.setLeft(seitenleiste);

        ToggleButton start = (ToggleButton) gruppe.getToggles().get(0);
        start.fire();

        Scene scene = new Scene(root, 1280, 780);
        scene.getStylesheets().add(PendlerFenster.class.getResource("style.css").toExternalForm());
        stage.setTitle("Fahrtkosten-Tracker");
        stage.setScene(scene);
        stage.show();

        // Erster Start: noch kein Ticketpreis -> direkt zu den Einstellungen
        if (repo.alleTicketpreise().isEmpty()) {
            ((ToggleButton) gruppe.getToggles().get(4)).fire();
        }
    }

    @Override
    public void stop() {
        if (repo != null) repo.close();
    }
}
