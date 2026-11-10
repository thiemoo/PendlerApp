package de.pendler.core.calc;

import de.pendler.core.model.Tankbeleg;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Findet wahrscheinliche Tippfehler beim km-Stand, bevor sie die Verbrauchsrechnung verderben
 * (z. B. 15050 statt 150500). Liefert eine Warnung; speichern darf man trotzdem.
 */
public final class KmStandPruefung {

    /** Mehr km zwischen zwei Belegen ist für Pendler sehr ungewöhnlich (mehrere Tankfüllungen). */
    static final int GROSSER_SPRUNG_KM = 3000;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private KmStandPruefung() {
    }

    /**
     * @param neu   der Beleg, der gespeichert werden soll (beim Bearbeiten mit seiner id)
     * @param alle  alle gespeicherten Belege; ein Beleg mit gleicher id wird ignoriert
     */
    public static Optional<String> pruefe(Tankbeleg neu, List<Tankbeleg> alle) {
        List<Tankbeleg> andere = alle.stream().filter(b -> neu.id() == null || !Objects.equals(b.id(), neu.id())).toList();
        Optional<Tankbeleg> davor = andere.stream()
                .filter(b -> b.datum().isBefore(neu.datum()))
                .max(Comparator.comparing(Tankbeleg::datum).thenComparingInt(Tankbeleg::kmStand));
        Optional<Tankbeleg> danach = andere.stream()
                .filter(b -> b.datum().isAfter(neu.datum()))
                .min(Comparator.comparing(Tankbeleg::datum).thenComparingInt(Tankbeleg::kmStand));

        if (davor.isPresent() && neu.kmStand() < davor.get().kmStand()) {
            return Optional.of(String.format(Locale.GERMANY, "Der km-Stand %,d ist kleiner als beim früheren Beleg vom %s (%,d km).",
                    neu.kmStand(), DATUM.format(davor.get().datum()), davor.get().kmStand()));
        }
        if (danach.isPresent() && neu.kmStand() > danach.get().kmStand()) {
            return Optional.of(String.format(Locale.GERMANY, "Der km-Stand %,d ist größer als beim späteren Beleg vom %s (%,d km).",
                    neu.kmStand(), DATUM.format(danach.get().datum()), danach.get().kmStand()));
        }
        if (davor.isPresent() && neu.kmStand() - davor.get().kmStand() > GROSSER_SPRUNG_KM) {
            return Optional.of(String.format(Locale.GERMANY, "Seit dem Beleg vom %s wären es %,d km – das ist ungewöhnlich viel.",
                    DATUM.format(davor.get().datum()), neu.kmStand() - davor.get().kmStand()));
        }
        return Optional.empty();
    }
}
