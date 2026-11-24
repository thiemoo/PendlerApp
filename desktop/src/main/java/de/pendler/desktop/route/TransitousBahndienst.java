package de.pendler.desktop.route;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.pendler.core.route.Bahndienst;
import de.pendler.core.route.Koordinate;
import de.pendler.core.route.Polyline;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bahn-km über Transitous (api.transitous.org): freier, gemeinschaftlich betriebener Fahrplandienst
 * auf Basis offener Fahrplandaten, ohne Konto und API-Schlüssel. Die Verbindung liefert den
 * Streckenverlauf als Polylinie; daraus werden die gefahrenen km berechnet (Fußwege zählen nicht).
 * Höflich genutzt: eigener User-Agent, höchstens eine Anfrage pro Sekunde, Ergebnisse im Speicher.
 */
public final class TransitousBahndienst implements Bahndienst {

    private static final String BASIS = "https://api.transitous.org/api/v1/";
    private static final long MIN_ABSTAND_MS = 1100;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, JsonNode> cache = new HashMap<>();
    private long letzteAnfrage;

    @Override
    public List<Haltestelle> sucheHaltestelle(String name) throws IOException {
        String text = name == null ? "" : name.strip();
        if (text.isEmpty()) return List.of();
        return leseHaltestellen(abrufen(BASIS + "geocode?language=de&text=" + enc(text)));
    }

    @Override
    public Bahnstrecke strecke(Haltestelle von, Haltestelle nach) throws IOException {
        String url = BASIS + "plan?numItineraries=1&fromPlace=" + enc(von.id()) + "&toPlace=" + enc(nach.id())
                + "&time=" + enc(typischeAbfahrt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        return leseStrecke(abrufen(url));
    }

    /** Nächster Werktag, 7:30 Uhr – dann fahren die üblichen Pendlerzüge. */
    static ZonedDateTime typischeAbfahrt() {
        LocalDate tag = LocalDate.now().plusDays(1);
        while (tag.getDayOfWeek() == DayOfWeek.SATURDAY || tag.getDayOfWeek() == DayOfWeek.SUNDAY) tag = tag.plusDays(1);
        return ZonedDateTime.of(tag, LocalTime.of(7, 30), ZoneId.of("Europe/Berlin"));
    }

    private synchronized JsonNode abrufen(String url) throws IOException {
        JsonNode bekannt = cache.get(url);
        if (bekannt != null) return bekannt;
        long warten = letzteAnfrage + MIN_ABSTAND_MS - System.currentTimeMillis();
        try {
            if (warten > 0) Thread.sleep(warten);
            letzteAnfrage = System.currentTimeMillis();
            HttpResponse<String> antwort = http.send(HttpRequest.newBuilder(URI.create(url))
                            .header("User-Agent", OsmRoutendienst.USER_AGENT)
                            .timeout(Duration.ofSeconds(30))
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (antwort.statusCode() == 429) throw new IOException("Fahrplandienst ist gerade überlastet – bitte kurz warten.");
            if (antwort.statusCode() != 200) throw new IOException("Fahrplandienst antwortet mit Fehler " + antwort.statusCode());
            JsonNode wurzel = json.readTree(antwort.body());
            cache.put(url, wurzel);
            return wurzel;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Abgebrochen", e);
        } catch (java.net.ConnectException | java.net.http.HttpTimeoutException e) {
            throw new IOException("Fahrplandienst nicht erreichbar – besteht eine Internetverbindung?", e);
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    // ---------- Antworten lesen (paketweit sichtbar für Tests) ----------

    /** Nur echte Haltestellen (type STOP), keine Straßen oder Gebäude. */
    static List<Haltestelle> leseHaltestellen(JsonNode wurzel) {
        List<Haltestelle> liste = new ArrayList<>();
        for (JsonNode n : wurzel) {
            if (!"STOP".equals(n.path("type").asText())) continue;
            liste.add(new Haltestelle(n.path("id").asText(), n.path("name").asText(),
                    new Koordinate(n.path("lat").asDouble(), n.path("lon").asDouble())));
        }
        return liste;
    }

    static Bahnstrecke leseStrecke(JsonNode wurzel) throws IOException {
        JsonNode verbindung = wurzel.path("itineraries").path(0);
        if (verbindung.isMissingNode()) throw new IOException("Keine Verbindung zwischen diesen Haltestellen gefunden.");
        List<Abschnitt> abschnitte = new ArrayList<>();
        double summe = 0;
        for (JsonNode leg : verbindung.path("legs")) {
            String modus = leg.path("mode").asText();
            if (modus.equals("WALK") || modus.equals("BIKE") || modus.equals("CAR")) continue;
            JsonNode geometrie = leg.path("legGeometry");
            double km = Polyline.laengeKm(geometrie.path("points").asText(""), geometrie.path("precision").asInt(6));
            String linie = leg.path("displayName").asText(leg.path("routeShortName").asText(modus));
            abschnitte.add(new Abschnitt(linie, leg.path("from").path("name").asText(), leg.path("to").path("name").asText(), km));
            summe += km;
        }
        if (abschnitte.isEmpty()) throw new IOException("Die gefundene Verbindung enthält keine Zugfahrt (nur Fußweg).");
        return new Bahnstrecke(summe, abschnitte);
    }
}
