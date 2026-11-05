package de.pendler.desktop.view;

import javafx.scene.Node;

/** Ein Screen der App. {@link #aktualisieren()} wird bei jedem Öffnen aufgerufen. */
public interface Ansicht {

    Node knoten();

    void aktualisieren();
}
