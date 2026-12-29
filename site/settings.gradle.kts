// A build of its own: the page needs no Android SDK, and the app no Kotlin/JS.
pluginManagement {
    repositories {
        // Google's mirror of Maven Central first: Central itself often turns GitHub's runners away (429).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }
}
rootProject.name = "grand-marquis-trip-site"
