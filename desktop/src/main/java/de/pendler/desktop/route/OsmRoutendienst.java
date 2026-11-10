package de.pendler.desktop.route;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.pendler.core.route.Koordinate;
import de.pendler.core.route.Ortstreffer;
import de.pendler.core.route.Route;
import de.pendler.core.route.Routendienst;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Routendienst auf OpenStreetMap-Basis, ohne Konto und API-Schlüssel:
 * <ul>
 *   <li>Ortssuche: Nominatim (nominatim.openstreetmap.org). Nutzungsregeln: höchstens eine Anfrage pro
 *       Sekunde, eindeutiger User-Agent, keine Suche beim Tippen – deshalb nur auf Knopfdruck und mit Cache.</li>
 *   <li>Strecke: OSRM-Demoserver (router.project-osrm.org), Profil Auto.</li>
 * </ul>
 */
public final class OsmRoutendienst implements Routendienst {

    static final String USER_AGENT = "Fahrtkosten-Tracker/1.0 (privates Pendler-Tool, Java)";
    private static final String NOMINATIM = "https://nominatim.openstreetmap.org/search";
    private static final String OSRM = "https://router.project-osrm.org/route/v1/driving/";
    /** Suchradius um die vorherige Station, damit „Rewe“ den Markt in der Nähe findet (ca. ±30 km). */
    private static final double UMKREIS_GRAD = 0.3;
    private static final long MIN_ABSTAND_MS = 1100;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, List<Ortstreffer>> cache = new HashMap<>();
    private long letzteNominatimAnfrage;

    @Override
    public synchronized List<Ortstreffer> suche(String eingabe, Koordinate naheBei) throws IOException {
        String text = eingabe == null ? "" : eingabe.strip();
        if (text.isEmpty()) return List.of();
        List<Ortstreffer> treffer = List.of();
        if (naheBei != null) {
            // Erst im Umkreis suchen, sonst weltweit (z. B. bei einer vollständigen Adresse weiter weg)
            treffer = nominatim(text, String.format(Locale.ROOT, "&viewbox=%.5f,%.5f,%.5f,%.5f&bounded=1",
                    naheBei.lon() - UMKREIS_GRAD, naheBei.lat() + UMKREIS_GRAD,
                    naheBei.lon() + UMKREIS_GRAD, naheBei.lat() - UMKREIS_GRAD));
        }
        if (treffer.isEmpty()) treffer = nominatim(text, "");
        return Ortstreffer.nachEntfernung(treffer, naheBei);
    }

    private List<Ortstreffer> nominatim(String text, String zusatz) throws IOException {
        // limit=10: genug Auswahl, damit beim Sortieren nach Entfernung wirklich der nächste Markt dabei ist
        String url = NOMINATIM + "?format=jsonv2&limit=10&accept-language=de&q="
                + URLEncoder.encode(text, StandardCharsets.UTF_8) + zusatz;
        List<Ortstreffer> bekannt = cache.get(url);
        if (bekannt != null) return bekannt;

        long warten = letzteNominatimAnfrage + MIN_ABSTAND_MS - System.currentTimeMillis();
        if (warten > 0) {
            try {
                Thread.sleep(warten);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Abgebrochen", e);
            }
        }
        letzteNominatimAnfrage = System.currentTimeMillis();
        List<Ortstreffer> treffer = leseNominatim(json.readTree(abrufen(url)));
        cache.put(url, treffer);
        return treffer;
    }

    @Override
    public Route route(List<Koordinate> punkte) throws IOException {
        if (punkte.size() < 2) throw new IllegalArgumentException("Mindestens zwei Stationen nötig");
        String koordinaten = punkte.stream()
                .map(k -> String.format(Locale.ROOT, "%.6f,%.6f", k.lon(), k.lat()))
                .collect(Collectors.joining(";"));
        return leseOsrm(json.readTree(abrufen(OSRM + koordinaten + "?overview=false")));
    }

    private String abrufen(String url) throws IOException {
        HttpRequest anfrage = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .timeout(Duration.ofSeconds(20))
                .GET().build();
        try {
            HttpResponse<String> antwort = http.send(anfrage, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (antwort.statusCode() == 429) throw new IOException("Kartendienst ist gerade überlastet – bitte kurz warten.");
            if (antwort.statusCode() != 200) throw new IOException("Kartendienst antwortet mit Fehler " + antwort.statusCode());
            return antwort.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Abgebrochen", e);
        } catch (java.net.ConnectException | java.net.http.HttpTimeoutException e) {
            throw new IOException("Kartendienst nicht erreichbar – besteht eine Internetverbindung?", e);
        }
    }

    // ---------- Antworten lesen (paketweit sichtbar für Tests) ----------

    static List<Ortstreffer> leseNominatim(JsonNode wurzel) {
        List<Ortstreffer> liste = new ArrayList<>();
        for (JsonNode n : wurzel) {
            double lat = Double.parseDouble(n.path("lat").asText());
            double lon = Double.parseDouble(n.path("lon").asText());
            liste.add(new Ortstreffer(n.path("display_name").asText(), new Koordinate(lat, lon)));
        }
        return liste;
    }

    static Route leseOsrm(JsonNode wurzel) throws IOException {
        if (!"Ok".equals(wurzel.path("code").asText())) {
            throw new IOException("Keine Strecke gefunden (" + wurzel.path("message").asText(wurzel.path("code").asText()) + ")");
        }
        JsonNode route = wurzel.path("routes").path(0);
        List<Double> abschnitte = new ArrayList<>();
        for (JsonNode leg : route.path("legs")) abschnitte.add(leg.path("distance").asDouble() / 1000);
        return new Route(route.path("distance").asDouble() / 1000, abschnitte);
    }
}
