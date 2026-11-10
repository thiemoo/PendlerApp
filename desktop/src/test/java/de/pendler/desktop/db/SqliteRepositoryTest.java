package de.pendler.desktop.db;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Ort;
import de.pendler.core.route.Koordinate;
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
            Tankbeleg b = repo.speichere(new Tankbeleg(null, LocalDate.of(2026, 11, 1), 70.5, 40.2, 12_345, true));
            assertNotNull(b.id());
            assertEquals(List.of(b), repo.alleTankbelege());

            Tankbeleg geaendert = new Tankbeleg(b.id(), b.datum(), 71, 41, 12_346, false);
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
            f = repo.speichere(new Fahrt(null, LocalDate.of(2026, 11, 4), Verkehrsmittel.ZUG, 42.5, "Ausflug Nürnberg", true));
            p = repo.speichere(new Ticketpreis(null, LocalDate.of(2026, 1, 1), 43));
            repo.speichere(new Einstellungen(42.5, 120, 6.4, 1.789, true));
        }
        try (var repo = new SqliteRepository(db)) {
            assertEquals(List.of(f), repo.alleFahrten());
            assertEquals(List.of(p), repo.alleTicketpreise());
            assertEquals(new Einstellungen(42.5, 120, 6.4, 1.789, true), repo.ladeEinstellungen());
        }
    }

    @Test
    void alteDatenbankBekommtNeueSpalten() throws Exception {
        Path db = tmp.resolve("alt.db");
        try (var con = java.sql.DriverManager.getConnection("jdbc:sqlite:" + db);
             var st = con.createStatement()) {
            st.executeUpdate("CREATE TABLE tankbeleg (id INTEGER PRIMARY KEY AUTOINCREMENT, datum TEXT NOT NULL, "
                    + "betrag_eur REAL NOT NULL, liter REAL NOT NULL, km_stand INTEGER NOT NULL)");
            st.executeUpdate("INSERT INTO tankbeleg (datum, betrag_eur, liter, km_stand) VALUES ('2026-10-01', 70, 40, 10000)");
            st.executeUpdate("CREATE TABLE fahrt (id INTEGER PRIMARY KEY AUTOINCREMENT, datum TEXT NOT NULL, "
                    + "verkehrsmittel TEXT NOT NULL, km REAL NOT NULL)");
            st.executeUpdate("INSERT INTO fahrt (datum, verkehrsmittel, km) VALUES ('2026-10-02', 'AUTO', 40)");
        }
        try (var repo = new SqliteRepository(db)) {
            Tankbeleg alt = repo.alleTankbelege().get(0);
            assertTrue(alt.vollgetankt(), "alte Belege gelten als Volltankung");
            repo.speichere(new Tankbeleg(null, LocalDate.of(2026, 11, 1), 30, 15, 10_300, false));
            assertEquals(2, repo.alleTankbelege().size());

            assertEquals("", repo.alleFahrten().get(0).notiz(), "alte Fahrten haben eine leere Notiz");
            repo.speichere(new Fahrt(null, LocalDate.of(2026, 11, 2), Verkehrsmittel.AUTO, 40, "Kinder bringen"));
            assertEquals("Kinder bringen", repo.alleFahrten().get(0).notiz());
        }
    }

    @Test
    void orteAnlegenUeberschreibenLoeschen() {
        try (var repo = new SqliteRepository(tmp.resolve("orte.db"))) {
            Ort zuhause = repo.speichere(new Ort(null, "Zuhause", "Musterweg 1", new Koordinate(48.1, 11.5)));
            repo.speichere(new Ort(null, "Hochschule", "Campus 2", new Koordinate(48.2, 11.6)));
            assertEquals(List.of("Hochschule", "Zuhause"), repo.alleOrte().stream().map(Ort::name).toList());

            // Gleicher Name in anderer Schreibweise überschreibt statt zu verdoppeln
            Ort neu = repo.speichere(new Ort(null, "zuhause", "Neuer Weg 3", new Koordinate(48.3, 11.7)));
            assertEquals(zuhause.id(), neu.id());
            assertEquals(2, repo.alleOrte().size());
            assertEquals("Neuer Weg 3", repo.alleOrte().get(1).adresse());

            repo.loescheOrt(zuhause.id());
            assertEquals(List.of("Hochschule"), repo.alleOrte().stream().map(Ort::name).toList());
        }
    }

    @Test
    void neueDatenbankHatStandardEinstellungen() {
        try (var repo = new SqliteRepository(tmp.resolve("neu.db"))) {
            assertEquals(Einstellungen.STANDARD, repo.ladeEinstellungen());
        }
    }
}
