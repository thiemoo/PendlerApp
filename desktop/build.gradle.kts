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
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")
    listOf("base", "graphics", "controls").forEach {
        implementation("org.openjfx:javafx-$it:$javafxVersion:$javafxPlatform")
    }
}

application {
    mainClass.set("de.pendler.desktop.PendlerApp")
}

// ---------- Windows-Programm (.exe) ----------
// ./gradlew :desktop:installExe  baut die .exe (mit eingebautem Java) und kopiert sie nach
// %LOCALAPPDATA%\Programs\Fahrtkosten-Tracker. Die Desktop-Verknüpfung zeigt dorthin
// und bleibt nach einem erneuten installExe gültig.
//
// Smart App Control (Windows 11) blockiert die von jpackage erzeugte .exe, weil sie nicht signiert ist –
// und nach jedem Neubau erneut, weil sie dann wieder „unbekannt“ ist. Deshalb kommt zusätzlich das
// signierte javaw.exe des JDK (Eclipse Foundation) ins Programm; die Verknüpfung startet die App darüber:
//   runtime\bin\javaw.exe -cp "<Programmordner>\app\*" de.pendler.desktop.PendlerApp

val appName = "Fahrtkosten-Tracker"
val appVersion = "1.1.0"
val jpackageDir = layout.buildDirectory.dir("jpackage")

val packageExe = tasks.register<Exec>("packageExe") {
    group = "distribution"
    description = "Baut $appName.exe als App-Image mit jpackage."
    dependsOn(tasks.installDist)

    val jdk = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }
        .get().metadata.installationPath
    val libDir = layout.buildDirectory.dir("install/desktop/lib").get().asFile
    val outDir = jpackageDir.get().asFile

    inputs.dir(libDir)
    outputs.dir(outDir)
    val istWindows = osName.contains("win")
    doFirst {
        if (!istWindows) {
            throw GradleException("packageExe/installExe bauen ein Windows-Programm und laufen nur unter Windows. "
                    + "Auf diesem Rechner die App mit ./gradlew :desktop:run starten.")
        }
        delete(outDir)
    }

    executable = jdk.file("bin/jpackage.exe").asFile.absolutePath
    args(
        "--type", "app-image",
        "--name", appName,
        "--input", libDir.absolutePath,
        "--main-jar", "desktop.jar",
        "--main-class", application.mainClass.get(),
        "--dest", outDir.absolutePath,
        "--app-version", appVersion,
        "--vendor", "Thiemo",
        "--description", "Was Pendeln mit Auto und Zug pro Monat kostet",
    )

    // jpackage lässt die Java-Starter weg; das signierte javaw.exe passt zur gleichen JDK-Version wie die Runtime
    val javaw = jdk.file("bin/javaw.exe").asFile
    doLast {
        javaw.copyTo(File(outDir, "$appName/runtime/bin/javaw.exe"), overwrite = true)
    }
}

tasks.register<Sync>("installExe") {
    group = "distribution"
    description = "Installiert $appName nach %LOCALAPPDATA%\\Programs\\$appName."
    dependsOn(packageExe)
    from(jpackageDir.map { it.dir(appName) })
    into(File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "Programs/$appName"))
}

// ./gradlew :desktop:releaseZip  ->  desktop/build/release/Fahrtkosten-Tracker-<version>-windows.zip
// Zum Weitergeben, z. B. als GitHub-Release: Programm samt Java, Start-Datei (über signiertes javaw.exe) und LIESMICH.
tasks.register<Zip>("releaseZip") {
    group = "distribution"
    description = "Packt $appName als ZIP zum Weitergeben (Windows)."
    dependsOn(packageExe)
    archiveFileName.set("$appName-$appVersion-windows.zip")
    destinationDirectory.set(layout.buildDirectory.dir("release"))
    into(appName) {
        from(jpackageDir.map { it.dir(appName) })
        from("src/windows")
    }
}
