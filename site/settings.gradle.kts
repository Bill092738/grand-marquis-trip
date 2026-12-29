// A build of its own: the page needs no Android SDK, and the app no Kotlin/JS.
pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
dependencyResolutionManagement {
    versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }
}
rootProject.name = "grand-marquis-trip-site"
