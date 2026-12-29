plugins { alias(libs.plugins.kotlin.multiplatform) }

// Also where the Kotlin plugin gets Node.js and Yarn from, by repositories it adds itself.
repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2/") // see settings.gradle.kts
    mavenCentral()
}

val app = file("../app")

/** What the page has in common with the app, compiled from the app's own files. */
val appCore = tasks.register<Sync>("appCore") {
    from(app.resolve("src/main/kotlin/io/github/bill092738/tripcomputer/core")) {
        include("Altitude.kt", "Centre.kt", "Climb.kt", "Compass.kt", "Receipt.kt", "Site.kt", "TripMeter.kt", "Units.kt")
    }
    into(layout.buildDirectory.dir("app-core"))
}

kotlin {
    js {
        browser {
            commonWebpackConfig {
                outputFileName = "site.js"
                cssSupport { enabled = true; mode = "extract" }
                scssSupport { enabled = true; mode = "extract" }
            }
        }
        // For require() of Carbon's components and the styles.
        useCommonJs()
        binaries.executable()
    }
    sourceSets.jsMain {
        kotlin.srcDir(appCore)
        dependencies {
            implementation(npm("@carbon/styles", "1.122.0"))
            implementation(npm("@carbon/web-components", "2.70.0"))
            implementation(npm("@fontsource/ibm-plex-sans", "6.0.1"))
        }
    }
}

/** Every text of the page has its Chinese, and no Chinese is left over. */
val checkStrings = tasks.register("checkStrings") {
    val html = file("src/jsMain/resources/index.html")
    val strings = file("src/jsMain/kotlin/Strings.kt")
    inputs.files(html, strings)
    doLast {
        val used = Regex("data-i18n(?:-label)?=\"([^\"]+)\"").findAll(html.readText()).map { it.groupValues[1] }.toSet() + "page.title"
        val known = Regex("^ {4}\"([a-z0-9.]+)\" to", RegexOption.MULTILINE).findAll(strings.readText()).map { it.groupValues[1] }.toSet()
        check(used == known) { "Strings.kt lacks ${used - known} and has too much: ${known - used}" }
    }
}

tasks.named<ProcessResources>("jsProcessResources") {
    dependsOn(checkStrings)
    val version = Regex("versionName = \"(.+)\"").find(app.resolve("build.gradle.kts").readText())!!.groupValues[1]
    inputs.property("version", version)
    from("../docs/brand/icon.svg")
    filesMatching("index.html") { filter { it.replace("{{version}}", version) } }
}

/** Minifying drops most notices of what the page is made of, so they are put next to it. */
val licenses = tasks.register("licenses") {
    dependsOn("kotlinNpmInstall", "kotlinStoreYarnLock")
    val modules = layout.buildDirectory.dir("js/node_modules")
    val fonts = app.resolve("src/main/assets/licenses")
    val own = file("../LICENSE")
    val out = layout.buildDirectory.file("licenses/licenses.txt")
    inputs.dir(fonts)
    inputs.files(own, "kotlin-js-store/yarn.lock")
    outputs.file(out)
    doLast {
        val parts = listOf("Grand Marquis Trip (MIT)" to own) +
            listOf("@carbon/styles", "@carbon/web-components", "@fontsource/ibm-plex-sans", "lit", "tslib").map { name ->
                name to modules.get().dir(name).asFile.listFiles().orEmpty().first { it.name.startsWith("LICENSE", ignoreCase = true) }
            } +
            fonts.listFiles().orEmpty().sorted().map { "Font of dots: ${it.nameWithoutExtension}" to it }
        out.get().asFile.writeText(
            "The Kotlin standard library (Apache-2.0) is Copyright JetBrains s.r.o. and Kotlin contributors;\nthe text of that license is under @carbon/styles.\n\n" +
                parts.joinToString("\n") { (name, file) -> "## $name\n\n${file.readText().trim()}\n" },
        )
    }
}

/** The page as it is deployed, in build/site. */
val site = tasks.register<Sync>("site") {
    from(tasks.named("jsBrowserDistribution")) { exclude("*.scss", "*.map", "dots-*.woff2") }
    from(licenses)
    into(layout.buildDirectory.dir("site"))
}
tasks.named("assemble") { dependsOn(site) }
