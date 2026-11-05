package de.pendler.desktop;

import javafx.application.Application;

/**
 * Einstiegspunkt. Eigene Klasse ohne {@code extends Application}, damit der Start
 * auch ohne Modulpfad (z. B. direkt aus IntelliJ) funktioniert.
 */
public final class Launcher {

    public static void main(String[] args) {
        Application.launch(PendlerApp.class, args);
    }
}
