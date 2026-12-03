plugins {
    // Lädt das passende JDK (21) automatisch herunter, falls es auf dem Rechner fehlt
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "PendlerApp"

include("core", "desktop")
