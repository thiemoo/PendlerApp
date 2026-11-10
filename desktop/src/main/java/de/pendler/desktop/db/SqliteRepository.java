package de.pendler.desktop.db;

import de.pendler.core.model.Einstellungen;
import de.pendler.core.model.Fahrt;
import de.pendler.core.model.Ort;
import de.pendler.core.route.Koordinate;
import de.pendler.core.model.Tankbeleg;
import de.pendler.core.model.Ticketpreis;
import de.pendler.core.model.Verkehrsmittel;
import de.pendler.core.repo.PendlerRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** {@link PendlerRepository} auf SQLite über sqlite-jdbc. Daten liegen in einer einzigen Datei. */
public final class SqliteRepository implements PendlerRepository, AutoCloseable {

    private final Connection con;

    public SqliteRepository(Path datei) {
        try {
            Path ordner = datei.toAbsolutePath().getParent();
            if (ordner != null) Files.createDirectories(ordner);
            con = DriverManager.getConnection("jdbc:sqlite:" + datei.toAbsolutePath());
            schemaAnlegen();
        } catch (Exception e) {
            throw new DatenbankException("Datenbank kann nicht geöffnet werden: " + datei, e);
        }
    }

    private void schemaAnlegen() throws SQLException {
        try (Statement st = con.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS tankbeleg (
                        id         INTEGER PRIMARY KEY AUTOINCREMENT,
                        datum      TEXT    NOT NULL,
                        betrag_eur REAL    NOT NULL,
                        liter      REAL    NOT NULL,
                        km_stand   INTEGER NOT NULL,
                        vollgetankt INTEGER NOT NULL DEFAULT 1)""");
            // Datenbanken aus Version 1.0 haben die Spalte noch nicht; alte Belege galten als Volltankung.
            if (!spalteVorhanden(st, "tankbeleg", "vollgetankt")) {
                st.executeUpdate("ALTER TABLE tankbeleg ADD COLUMN vollgetankt INTEGER NOT NULL DEFAULT 1");
            }
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS fahrt (
                        id             INTEGER PRIMARY KEY AUTOINCREMENT,
                        datum          TEXT NOT NULL,
                        verkehrsmittel TEXT NOT NULL CHECK (verkehrsmittel IN ('AUTO', 'ZUG')),
                        km             REAL NOT NULL,
                        notiz          TEXT NOT NULL DEFAULT '',
                        privat         INTEGER NOT NULL DEFAULT 0)""");
            if (!spalteVorhanden(st, "fahrt", "notiz")) {
                st.executeUpdate("ALTER TABLE fahrt ADD COLUMN notiz TEXT NOT NULL DEFAULT ''");
            }
            if (!spalteVorhanden(st, "fahrt", "privat")) {
                st.executeUpdate("ALTER TABLE fahrt ADD COLUMN privat INTEGER NOT NULL DEFAULT 0");
            }
            // Zugfahrten haben keine km mehr (früher eingegebene Werte wurden nie sinnvoll genutzt)
            st.executeUpdate("UPDATE fahrt SET km = 0 WHERE verkehrsmittel = 'ZUG' AND km <> 0");
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS ticketpreis (
                        id         INTEGER PRIMARY KEY AUTOINCREMENT,
                        gueltig_ab TEXT NOT NULL,
                        preis_eur  REAL NOT NULL)""");
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS einstellung (
                        id                       INTEGER PRIMARY KEY CHECK (id = 1),
                        standardstrecke_km       REAL NOT NULL,
                        fixkosten_auto_eur_monat REAL NOT NULL,
                        verbrauch_bordcomputer   REAL NOT NULL DEFAULT 0,
                        spritpreis_eur_liter     REAL NOT NULL DEFAULT 0,
                        ticket_laeuft_sowieso    INTEGER NOT NULL DEFAULT 0)""");
            for (String spalte : List.of("verbrauch_bordcomputer", "spritpreis_eur_liter")) {
                if (!spalteVorhanden(st, "einstellung", spalte)) {
                    st.executeUpdate("ALTER TABLE einstellung ADD COLUMN " + spalte + " REAL NOT NULL DEFAULT 0");
                }
            }
            if (!spalteVorhanden(st, "einstellung", "ticket_laeuft_sowieso")) {
                st.executeUpdate("ALTER TABLE einstellung ADD COLUMN ticket_laeuft_sowieso INTEGER NOT NULL DEFAULT 0");
            }
            st.executeUpdate("INSERT OR IGNORE INTO einstellung (id, standardstrecke_km, fixkosten_auto_eur_monat) VALUES (1, 0, 0)");
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS ort (
                        id      INTEGER PRIMARY KEY AUTOINCREMENT,
                        name    TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        adresse TEXT NOT NULL,
                        lat     REAL NOT NULL,
                        lon     REAL NOT NULL)""");
        }
    }

    private static boolean spalteVorhanden(Statement st, String tabelle, String spalte) throws SQLException {
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + tabelle + ")")) {
            while (rs.next()) {
                if (spalte.equalsIgnoreCase(rs.getString("name"))) return true;
            }
            return false;
        }
    }

    // ---------- Tankbeleg ----------

    @Override
    public List<Tankbeleg> alleTankbelege() {
        return abfrage("SELECT id, datum, betrag_eur, liter, km_stand, vollgetankt FROM tankbeleg ORDER BY datum DESC, km_stand DESC",
                rs -> new Tankbeleg(rs.getLong(1), LocalDate.parse(rs.getString(2)), rs.getDouble(3), rs.getDouble(4),
                        rs.getInt(5), rs.getInt(6) != 0));
    }

    @Override
    public Tankbeleg speichere(Tankbeleg b) {
        int voll = b.vollgetankt() ? 1 : 0;
        if (b.id() == null) {
            long id = einfuegen("INSERT INTO tankbeleg (datum, betrag_eur, liter, km_stand, vollgetankt) VALUES (?, ?, ?, ?, ?)",
                    b.datum().toString(), b.betragEur(), b.liter(), b.kmStand(), voll);
            return b.withId(id);
        }
        aendern("UPDATE tankbeleg SET datum = ?, betrag_eur = ?, liter = ?, km_stand = ?, vollgetankt = ? WHERE id = ?",
                b.datum().toString(), b.betragEur(), b.liter(), b.kmStand(), voll, b.id());
        return b;
    }

    @Override
    public void loescheTankbeleg(long id) {
        aendern("DELETE FROM tankbeleg WHERE id = ?", id);
    }

    // ---------- Fahrt ----------

    @Override
    public List<Fahrt> alleFahrten() {
        return abfrage("SELECT id, datum, verkehrsmittel, km, notiz, privat FROM fahrt ORDER BY datum DESC, id DESC",
                rs -> new Fahrt(rs.getLong(1), LocalDate.parse(rs.getString(2)), Verkehrsmittel.valueOf(rs.getString(3)),
                        rs.getDouble(4), rs.getString(5), rs.getInt(6) != 0));
    }

    @Override
    public Fahrt speichere(Fahrt f) {
        int privat = f.privat() ? 1 : 0;
        if (f.id() == null) {
            long id = einfuegen("INSERT INTO fahrt (datum, verkehrsmittel, km, notiz, privat) VALUES (?, ?, ?, ?, ?)",
                    f.datum().toString(), f.verkehrsmittel().name(), f.km(), f.notiz(), privat);
            return f.withId(id);
        }
        aendern("UPDATE fahrt SET datum = ?, verkehrsmittel = ?, km = ?, notiz = ?, privat = ? WHERE id = ?",
                f.datum().toString(), f.verkehrsmittel().name(), f.km(), f.notiz(), privat, f.id());
        return f;
    }

    @Override
    public void loescheFahrt(long id) {
        aendern("DELETE FROM fahrt WHERE id = ?", id);
    }

    // ---------- Ticketpreis ----------

    @Override
    public List<Ticketpreis> alleTicketpreise() {
        return abfrage("SELECT id, gueltig_ab, preis_eur FROM ticketpreis ORDER BY gueltig_ab DESC",
                rs -> new Ticketpreis(rs.getLong(1), LocalDate.parse(rs.getString(2)), rs.getDouble(3)));
    }

    @Override
    public Ticketpreis speichere(Ticketpreis p) {
        if (p.id() == null) {
            long id = einfuegen("INSERT INTO ticketpreis (gueltig_ab, preis_eur) VALUES (?, ?)",
                    p.gueltigAb().toString(), p.preisEur());
            return p.withId(id);
        }
        aendern("UPDATE ticketpreis SET gueltig_ab = ?, preis_eur = ? WHERE id = ?",
                p.gueltigAb().toString(), p.preisEur(), p.id());
        return p;
    }

    @Override
    public void loescheTicketpreis(long id) {
        aendern("DELETE FROM ticketpreis WHERE id = ?", id);
    }

    // ---------- Einstellungen ----------

    @Override
    public Einstellungen ladeEinstellungen() {
        List<Einstellungen> e = abfrage("SELECT standardstrecke_km, fixkosten_auto_eur_monat, verbrauch_bordcomputer, "
                        + "spritpreis_eur_liter, ticket_laeuft_sowieso FROM einstellung WHERE id = 1",
                rs -> new Einstellungen(rs.getDouble(1), rs.getDouble(2), rs.getDouble(3), rs.getDouble(4), rs.getInt(5) != 0));
        return e.isEmpty() ? Einstellungen.STANDARD : e.get(0);
    }

    @Override
    public void speichere(Einstellungen e) {
        aendern("UPDATE einstellung SET standardstrecke_km = ?, fixkosten_auto_eur_monat = ?, verbrauch_bordcomputer = ?, "
                        + "spritpreis_eur_liter = ?, ticket_laeuft_sowieso = ? WHERE id = 1",
                e.standardstreckeKm(), e.fixkostenAutoEurMonat(), e.verbrauchBordcomputerL100(), e.spritpreisEurProLiter(),
                e.ticketLaeuftSowieso() ? 1 : 0);
    }

    // ---------- Orte ----------

    @Override
    public List<Ort> alleOrte() {
        return abfrage("SELECT id, name, adresse, lat, lon FROM ort ORDER BY name COLLATE NOCASE",
                rs -> new Ort(rs.getLong(1), rs.getString(2), rs.getString(3), new Koordinate(rs.getDouble(4), rs.getDouble(5))));
    }

    @Override
    public Ort speichere(Ort o) {
        Long id = o.id();
        if (id == null) {
            // Gleicher Name schon vorhanden? Dann diesen Ort überschreiben statt einen zweiten anzulegen.
            id = alleOrte().stream().filter(v -> v.name().equalsIgnoreCase(o.name())).map(Ort::id).findFirst().orElse(null);
        }
        if (id == null) {
            return o.withId(einfuegen("INSERT INTO ort (name, adresse, lat, lon) VALUES (?, ?, ?, ?)",
                    o.name(), o.adresse(), o.koordinate().lat(), o.koordinate().lon()));
        }
        aendern("UPDATE ort SET name = ?, adresse = ?, lat = ?, lon = ? WHERE id = ?",
                o.name(), o.adresse(), o.koordinate().lat(), o.koordinate().lon(), id);
        return o.withId(id);
    }

    @Override
    public void loescheOrt(long id) {
        aendern("DELETE FROM ort WHERE id = ?", id);
    }

    @Override
    public void close() {
        try {
            con.close();
        } catch (SQLException e) {
            throw new DatenbankException("Schließen fehlgeschlagen", e);
        }
    }

    // ---------- Hilfsmethoden ----------

    @FunctionalInterface
    private interface Zeile<T> {
        T lies(ResultSet rs) throws SQLException;
    }

    private <T> List<T> abfrage(String sql, Zeile<T> mapper) {
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            List<T> liste = new ArrayList<>();
            while (rs.next()) liste.add(mapper.lies(rs));
            return liste;
        } catch (SQLException e) {
            throw new DatenbankException("Lesen fehlgeschlagen", e);
        }
    }

    private long einfuegen(String sql, Object... parameter) {
        try (PreparedStatement ps = vorbereiten(sql, parameter)) {
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new DatenbankException("Speichern fehlgeschlagen", e);
        }
    }

    private void aendern(String sql, Object... parameter) {
        try (PreparedStatement ps = vorbereiten(sql, parameter)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatenbankException("Speichern fehlgeschlagen", e);
        }
    }

    private PreparedStatement vorbereiten(String sql, Object... parameter) throws SQLException {
        PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        for (int i = 0; i < parameter.length; i++) ps.setObject(i + 1, parameter[i]);
        return ps;
    }

    public static final class DatenbankException extends RuntimeException {
        DatenbankException(String text, Throwable ursache) {
            super(text, ursache);
        }
    }
}
