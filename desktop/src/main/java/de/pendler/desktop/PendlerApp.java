package de.pendler.desktop;

import javafx.application.Application;

/**
 * Einstiegspunkt. Eigene Klasse ohne {@code extends Application}, damit der Start
 * auch ohne Modulpfad (z. B. direkt aus IntelliJ) funktioniert.
 */
public final class PendlerApp {

    public static void main(String[] args) {
        Application.launch(PendlerFenster.class, args);
    }
}
