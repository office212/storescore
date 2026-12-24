@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// The worker that makes the music on the page. See docs/WEB.md.

val versionText = System.getenv("STORESCORE_VERSION_NAME") ?: "0.1.0-dev"

/** The one constant that the exporter writes into certificates. */
val version by tasks.registering {
    val text = versionText; val dir = layout.buildDirectory.dir("generated/version"); inputs.property("version", text); outputs.dir(dir)
    doLast { dir.get().file("BuildConfig.kt").asFile.writeText("package com.storescore.app\n\nobject BuildConfig { const val VERSION_NAME = \"$text\" }\n") }
}

/** What it shares with the screens of :app. */
val shared by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/kotlin")) { include("**/core/Library.kt", "**/core/PlayerContract.kt", "**/core/Tunes.kt", "**/data/LibraryText.kt", "**/data/StoredSession.kt", "**/di/CatalogPresets.kt")
        include("**/export/FileExporter.kt", "**/export/OutputFolder.kt", "**/playback/Likely.kt", "**/reliability/Restart.kt", "**/ui/visual/CoverKey.kt") }
    filter { if (it.startsWith("package ")) "$it; import com.storescore.web.jvm.*" else it }
    into(layout.buildDirectory.dir("generated/shared"))
}

kotlin {
    wasmJs {
        outputModuleName = "player"
        browser(); binaries.executable()
    }
    sourceSets.wasmJsMain {
        kotlin.srcDir("src"); kotlin.srcDir("../both"); kotlin.srcDir(shared.map { it.destinationDir }); kotlin.srcDir(version); resources.srcDir("resources")
        dependencies { implementation(project(":web:core")); implementation(libs.coroutines.core) }
    }
}
