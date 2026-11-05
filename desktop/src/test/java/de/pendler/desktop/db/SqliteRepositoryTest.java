package de.pendler.desktop.db;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.model.Verkehrsmittel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqliteRepositoryTest {

    @TempDir
    Path tmp;

    @Test
    void tankbelegAnlegenAendernLoeschen() {
        try (var repo = new SqliteRepository(tmp.resolve("test.db"))) {
            Tankbeleg b = repo.speichere(new Tankbeleg(null, LocalDate.of(2026, 11, 1), 70.5, 40.2, 12_345));
            assertNotNull(b.id());
            assertEquals(List.of(b), repo.alleTankbelege());

            Tankbeleg geaendert = new Tankbeleg(b.id(), b.datum(), 71, 41, 12_346);
            repo.speichere(geaendert);
            assertEquals(List.of(geaendert), repo.alleTankbelege());

            repo.loescheTankbeleg(b.id());
            assertTrue(repo.alleTankbelege().isEmpty());
        }
    }

    @Test
    void fahrtenUndTicketpreiseBleibenNachNeustartErhalten() {
        Path db = tmp.resolve("sub/dir/test.db");
        Fahrt f;
        Ticketpreis p;
        try (var repo = new SqliteRepository(db)) {
            f = repo.speichere(new Fahrt(null, LocalDate.of(2026, 11, 4), Verkehrsmittel.ZUG, 42.5));
            p = repo.speichere(new Ticketpreis(null, LocalDate.of(2026, 1, 1), 43));
            repo.speichere(new Einstellungen(42.5, 120));
        }
        try (var repo = new SqliteRepository(db)) {
            assertEquals(List.of(f), repo.alleFahrten());
            assertEquals(List.of(p), repo.alleTicketpreise());
            assertEquals(new Einstellungen(42.5, 120), repo.ladeEinstellungen());
        }
    }

    @Test
    void neueDatenbankHatStandardEinstellungen() {
        try (var repo = new SqliteRepository(tmp.resolve("neu.db"))) {
            assertEquals(Einstellungen.STANDARD, repo.ladeEinstellungen());
        }
    }
}
