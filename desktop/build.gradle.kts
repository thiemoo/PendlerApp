plugins {
    application
}

val javafxVersion = "21.0.5"
val osName = System.getProperty("os.name").lowercase()
val osArch = System.getProperty("os.arch").lowercase()
val javafxPlatform = when {
    osName.contains("win") -> "win"
    osName.contains("mac") -> if (osArch.contains("aarch64")) "mac-aarch64" else "mac"
    else -> if (osArch.contains("aarch64")) "linux-aarch64" else "linux"
}

dependencies {
    implementation(project(":core"))
    implementation("org.xerial:sqlite-jdbc:3.46.1.3")
    listOf("base", "graphics", "controls").forEach {
        implementation("org.openjfx:javafx-$it:$javafxVersion:$javafxPlatform")
    }
}

application {
    mainClass.set("de.pendler.desktop.PendlerApp")
}
