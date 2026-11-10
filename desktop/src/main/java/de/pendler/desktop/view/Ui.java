package de.pendler.desktop.view;

import de.pendler.core.calc.Kostenrechner;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Function;

/** Formatierung, Eingabe-Parsing und kleine UI-Bausteine, gemeinsam für alle Screens. */
final class Ui {

    private Ui() {
    }

    static final Locale DE = Locale.GERMANY;
    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MMMM yyyy", DE);
    static final DateTimeFormatter MONAT_KURZ = DateTimeFormatter.ofPattern("MM/yy");

    static String euro(double betrag) {
        return NumberFormat.getCurrencyInstance(DE).format(betrag);
    }

    /** €/km mit drei Nachkommastellen, „–“ wenn unbekannt. */
    static String euroProKm(double wert) {
        if (Double.isNaN(wert)) return "–";
        return String.format(DE, "%.3f €/km", wert);
    }

    static String zahl(double wert, int nachkomma) {
        return String.format(DE, "%,." + nachkomma + "f", wert);
    }

    static String km(double km) {
        return zahl(km, km == Math.rint(km) ? 0 : 1) + " km";
    }

    static String prozent(double anteil) {
        return String.format(DE, "%.0f %%", anteil * 100);
    }

    static String datum(LocalDate d) {
        return DATUM.format(d);
    }

    static String monat(YearMonth m) {
        return MONAT.format(m);
    }

    /** Liest eine Zahl, Komma oder Punkt als Dezimaltrenner. */
    static double zahlLesen(TextField feld, String name) {
        String text = feld.getText() == null ? "" : feld.getText().trim().replace(" ", "").replace("€", "");
        if (text.isEmpty()) throw new IllegalArgumentException(name + " fehlt");
        // "1.234,56" -> "1234.56", "12,5" -> "12.5", "12.5" -> "12.5"
        if (text.contains(",")) text = text.replace(".", "").replace(',', '.');
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + ": „" + feld.getText() + "“ ist keine Zahl");
        }
    }

    /** Wie {@link #zahlLesen}, aber ein leeres Feld zählt als 0 („nicht angegeben“). */
    static double optionaleZahlLesen(TextField feld, String name) {
        return feld.getText() == null || feld.getText().isBlank() ? 0 : zahlLesen(feld, name);
    }

    static int ganzzahlLesen(TextField feld, String name) {
        double d = zahlLesen(feld, name);
        if (d != Math.rint(d)) throw new IllegalArgumentException(name + " muss eine ganze Zahl sein");
        return (int) d;
    }

    static LocalDate datumLesen(DatePicker picker) {
        // Getippten Text übernehmen, auch wenn Enter nicht gedrückt wurde
        String text = picker.getEditor().getText();
        if (text != null && !text.isBlank()) {
            picker.setValue(picker.getConverter().fromString(text.trim()));
        }
        if (picker.getValue() == null) throw new IllegalArgumentException("Datum fehlt");
        return picker.getValue();
    }

    static DatePicker datumsfeld() {
        DatePicker p = new DatePicker(LocalDate.now());
        p.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return d == null ? "" : DATUM.format(d);
            }

            @Override
            public LocalDate fromString(String s) {
                if (s == null || s.isBlank()) return null;
                try {
                    return LocalDate.parse(s.trim(), DATUM);
                } catch (Exception e) {
                    throw new IllegalArgumentException("Datum bitte als TT.MM.JJJJ eingeben");
                }
            }
        });
        return p;
    }

    /** Was fehlt, damit Autokosten pro km berechnet werden können. */
    static String autokostenUnbekanntHinweis(Kostenrechner r) {
        if (r.grundlage() == Kostenrechner.Grundlage.BORDCOMPUTER) {
            return "Für die Autokosten fehlt noch ein Spritpreis – einen Tankbeleg erfassen "
                    + "oder in den Einstellungen einen Spritpreis eintragen.";
        }
        return "Autokosten pro km sind noch unbekannt – in den Einstellungen den Verbrauch laut Bordcomputer "
                + "eintragen oder zwei Tankbelege erfassen.";
    }

    static void fehler(Exception e) {
        Alert a = new Alert(Alert.AlertType.WARNING, e.getMessage(), ButtonType.OK);
        a.setHeaderText("Eingabe prüfen");
        a.showAndWait();
    }

    static boolean bestaetigen(String frage) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, frage, ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        return a.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
    }

    static <S> TableColumn<S, String> spalte(String titel, Function<S, String> wert) {
        TableColumn<S, String> c = new TableColumn<>(titel);
        c.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(wert.apply(d.getValue())));
        c.setSortable(false);
        return c;
    }

    static <S> TableView<S> tabelle() {
        TableView<S> t = new TableView<>();
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPlaceholder(new Label("Noch keine Einträge"));
        return t;
    }

    static GridPane formular() {
        GridPane g = new GridPane();
        g.getStyleClass().add("formular");
        g.setHgap(12);
        g.setVgap(8);
        // Beschriftungen nie kürzen („…“), egal wie breit die rechte Spalte wird
        ColumnConstraints beschriftung = new ColumnConstraints();
        beschriftung.setMinWidth(Region.USE_PREF_SIZE);
        g.getColumnConstraints().addAll(beschriftung, new ColumnConstraints());
        return g;
    }

    /** Hinweistext innerhalb eines Formulars: umbrechen statt die Eingabefelder auf volle Breite zu ziehen. */
    static Label formularHinweis(String text) {
        Label l = hinweis(text);
        l.setMaxWidth(560);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    static Label ueberschrift(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("ueberschrift");
        return l;
    }

    static Label hinweis(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("hinweis");
        l.setWrapText(true);
        // Nie auf eine Zeile mit „…“ zusammendrücken, wenn Tabellen darunter den Platz beanspruchen
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    static VBox seite() {
        VBox v = new VBox(14);
        v.getStyleClass().add("seite");
        return v;
    }
}
