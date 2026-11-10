package de.pendler.desktop.view;

import de.pendler.core.calc.Kostenrechner;
import de.pendler.core.calc.Monatsauswertung;
import de.pendler.core.model.Einstellungen;
import de.pendler.core.repo.PendlerRepository;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.util.List;
import java.util.OptionalDouble;

/** Monatsdiagramm, €/km je Verkehrsmittel und Vergleich mit „nur Auto“ / „nur Zug“. */
public final class AuswertungAnsicht implements Ansicht {

    private static final int MONATE_IM_DIAGRAMM = 12;

    private final PendlerRepository repo;
    private final VBox wurzel = Ui.seite();
    private final Label hinweis = Ui.hinweis("");
    private final Label autoProKm = new Label();
    private final Label verbrauch = new Label();
    private final Label autoProKmDetail = new Label();
    private final Label verbrauchDetail = new Label();
    private final Label ticketProFahrt = new Label();
    private final Label ticketProFahrtDetail = new Label();
    private final BarChart<String, Number> diagramm;
    private final TableView<Monatsauswertung> tabelle = Ui.tabelle();

    public AuswertungAnsicht(PendlerRepository repo) {
        this.repo = repo;

        FlowPane karten = new FlowPane(12, 12,
                karte("Autokosten pro km", autoProKm, autoProKmDetail),
                karte("Verbrauch", verbrauch, verbrauchDetail),
                karte("Ticket pro Zugfahrt (dieser Monat)", ticketProFahrt, ticketProFahrtDetail));

        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setLabel("€ pro Monat");
        diagramm = new BarChart<>(x, y);
        diagramm.setAnimated(false);
        diagramm.setCategoryGap(18);
        diagramm.setBarGap(2);
        diagramm.setPrefHeight(300);
        diagramm.setMinHeight(240);

        tabelle.getColumns().add(Ui.spalte("Monat", m -> Ui.MONAT_KURZ.format(m.monat())));
        tabelle.getColumns().add(Ui.spalte("Auto-km", m -> Ui.km(m.autoKm())));
        tabelle.getColumns().add(Ui.spalte("Zugfahrten", m -> String.valueOf(m.zugFahrten())));
        tabelle.getColumns().add(Ui.spalte("Auto", m -> autoBetrag(m, m.autokosten(), m.autoFahrten())));
        tabelle.getColumns().add(Ui.spalte("Ticket", m -> Ui.euro(m.ticketpreis())));
        tabelle.getColumns().add(Ui.spalte("Tatsächlich", m -> autoBetrag(m, m.gesamtkosten(), m.autoFahrten())));
        tabelle.getColumns().add(Ui.spalte("Nur Auto", m -> autoBetrag(m, m.nurAuto(), m.gesamtFahrten())));
        tabelle.getColumns().add(Ui.spalte("Nur Zug", m -> Ui.euro(m.nurZug())));
        tabelle.getColumns().add(Ui.spalte("Ticket/Fahrt", m -> Double.isNaN(m.ticketProZugfahrt()) ? "–" : Ui.euro(m.ticketProZugfahrt())));
        tabelle.getColumns().add(Ui.spalte("Privat", AuswertungAnsicht::privatText));
        tabelle.setMinHeight(160);
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        wurzel.getChildren().addAll(Ui.ueberschrift("Auswertung"), hinweis, karten, diagramm, tabelle);
    }

    /** Privatfahrten des Monats, z. B. „2× Zug · 1× Auto (3,20 €)“ – nicht in den Pendelkosten enthalten. */
    private static String privatText(Monatsauswertung m) {
        if (m.privatFahrten() == 0) return "–";
        StringBuilder s = new StringBuilder();
        if (m.privatZugFahrten() > 0) s.append(m.privatZugFahrten()).append("× Zug");
        if (m.privatAutoFahrten() > 0) {
            if (!s.isEmpty()) s.append(" · ");
            s.append(m.privatAutoFahrten()).append("× Auto");
            if (m.autokostenBekannt()) s.append(" (").append(Ui.euro(m.privatAutokosten())).append(")");
        }
        return s.toString();
    }

    /** Beträge mit Autoanteil sind ohne Autokosten pro km nicht aussagekräftig. */
    private static String autoBetrag(Monatsauswertung m, double betrag, int autofahrtenImBetrag) {
        if (!m.autokostenBekannt() && autofahrtenImBetrag > 0) return "–";
        return Ui.euro(betrag);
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
        Einstellungen einstellungen = repo.ladeEinstellungen();
        double standardstrecke = einstellungen.standardstreckeKm();
        Kostenrechner r = new Kostenrechner(repo.alleTankbelege(), repo.alleFahrten(), repo.alleTicketpreise(), einstellungen);
        OptionalDouble proKm = r.autokostenProKm();
        OptionalDouble lPro100 = r.verbrauchLiterPro100Km();
        autoProKm.setText(proKm.isPresent() ? Ui.euroProKm(proKm.getAsDouble()) : "–");
        verbrauch.setText(lPro100.isPresent() ? Ui.zahl(lPro100.getAsDouble(), 1) + " l/100 km" : "–");
        String grundlage = switch (r.grundlage()) {
            case VOLLTANKUNGEN -> "Genau: von Volltankung zu Volltankung";
            case BORDCOMPUTER -> "Laut Bordcomputer – genau ab zwei Volltankungen";
            case SCHAETZUNG -> "Schätzung – genau ab zwei Volltankungen";
            case UNBEKANNT -> "";
        };
        autoProKmDetail.setText(grundlage);
        verbrauchDetail.setText(grundlage);
        if (!proKm.isPresent()) {
            hinweis.setText(Ui.autokostenUnbekanntHinweis(r));
        } else if (standardstrecke == 0) {
            hinweis.setText("Bitte in den Einstellungen die Standardstrecke eintragen – "
                    + "sonst zählen Zugfahrten bei „nur Auto“ mit 0 km.");
        } else {
            hinweis.setText("Nur Pendelfahrten, Privatfahrten stehen extra. „Nur Auto“ rechnet jede Zugfahrt mit der Standardstrecke ("
                    + Ui.km(standardstrecke) + ")" + (einstellungen.ticketLaeuftSowieso()
                    ? " und enthält das Ticket, weil es sowieso läuft."
                    : " und ohne Ticket, weil es kündbar ist.")
                    + " Jeder Monat nutzt den Spritpreis, der damals galt.");
        }

        Monatsauswertung aktuell = r.auswerten(YearMonth.now());
        String mitAuto = Double.isNaN(aktuell.autokostenProPendelfahrt()) ? ""
                : " · mit Auto " + Ui.euro(aktuell.autokostenProPendelfahrt());
        String lohntAb = aktuell.zugfahrtenBisTicketSichLohnt().isPresent()
                ? " · lohnt sich ab " + aktuell.zugfahrtenBisTicketSichLohnt().getAsInt() + " Fahrten" : "";
        if (aktuell.zugFahrten() == 0) {
            ticketProFahrt.setText("–");
            ticketProFahrtDetail.setText("Noch keine Pendel-Zugfahrt" + lohntAb);
        } else {
            ticketProFahrt.setText(Ui.euro(aktuell.ticketProZugfahrt()));
            ticketProFahrtDetail.setText(Ui.euro(aktuell.ticketpreis()) + " / " + aktuell.zugFahrten() + " Fahrten" + mitAuto + lohntAb);
        }

        List<Monatsauswertung> monate = r.alleMonate(YearMonth.now());
        tabelle.getItems().setAll(monate.reversed());

        XYChart.Series<String, Number> ist = new XYChart.Series<>();
        ist.setName("Tatsächlich");
        XYChart.Series<String, Number> nurAuto = new XYChart.Series<>();
        nurAuto.setName("Nur Auto");
        XYChart.Series<String, Number> nurZug = new XYChart.Series<>();
        nurZug.setName("Nur Zug");
        List<Monatsauswertung> imDiagramm = monate.subList(Math.max(0, monate.size() - MONATE_IM_DIAGRAMM), monate.size());
        for (Monatsauswertung m : imDiagramm) {
            String kategorie = Ui.MONAT_KURZ.format(m.monat());
            ist.getData().add(new XYChart.Data<>(kategorie, m.gesamtkosten()));
            nurAuto.getData().add(new XYChart.Data<>(kategorie, m.nurAuto()));
            nurZug.getData().add(new XYChart.Data<>(kategorie, m.nurZug()));
        }
        diagramm.getData().setAll(List.of(ist, nurAuto, nurZug));
    }
}
