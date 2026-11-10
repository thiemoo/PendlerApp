package de.pendler.core.route;

/** Punkt auf der Erde in Grad (WGS84). */
public record Koordinate(double lat, double lon) {

    private static final double ERDRADIUS_KM = 6371.0;

    public Koordinate {
        if (lat < -90 || lat > 90) throw new IllegalArgumentException("Breitengrad außerhalb -90..90: " + lat);
        if (lon < -180 || lon > 180) throw new IllegalArgumentException("Längengrad außerhalb -180..180: " + lon);
    }

    /** Luftlinie in km (Haversine). Nur zum Sortieren von Treffern, nicht für die gefahrene Strecke. */
    public double luftlinieKm(Koordinate o) {
        double dLat = Math.toRadians(o.lat - lat);
        double dLon = Math.toRadians(o.lon - lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(o.lat)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * ERDRADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
