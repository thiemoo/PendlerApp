package de.pendler.core.repo;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Ort;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Ticketpreis;

import java.util.List;

/**
 * Datenzugriff, unabhängig von der Speichertechnik.
 * Desktop implementiert das mit sqlite-jdbc, Android später mit seiner eigenen SQLite-API.
 * {@code speichere(...)} legt neu an, wenn {@code id == null}, sonst wird aktualisiert.
 */
public interface PendlerRepository {

    List<Tankbeleg> alleTankbelege();

    Tankbeleg speichere(Tankbeleg beleg);

    void loescheTankbeleg(long id);

    List<Fahrt> alleFahrten();

    Fahrt speichere(Fahrt fahrt);

    void loescheFahrt(long id);

    List<Ticketpreis> alleTicketpreise();

    Ticketpreis speichere(Ticketpreis preis);

    void loescheTicketpreis(long id);

    Einstellungen ladeEinstellungen();

    void speichere(Einstellungen einstellungen);

    /** Lieblingsorte für den Routenrechner, nach Name sortiert. */
    List<Ort> alleOrte();

    /** Neu anlegen oder aktualisieren; ein Ort mit gleichem Namen (ohne Groß-/Kleinschreibung) wird überschrieben. */
    Ort speichere(Ort ort);

    void loescheOrt(long id);
}
