plugins {
    `java-library`
}

// core bleibt auf Java 17, damit die spätere Android-App es direkt nutzen kann.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}
