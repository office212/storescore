@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// The worker that makes the music on the page. See docs/WEB.md.

/** What it shares with the screens of :app. */
val shared by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/kotlin")) { include("**/core/Library.kt", "**/data/StoredSession.kt", "**/di/CatalogPresets.kt", "**/playback/Likely.kt", "**/reliability/Restart.kt") }
    filter { if (it.startsWith("package ")) "$it; import com.storescore.web.jvm.*" else it }
    into(layout.buildDirectory.dir("generated/shared"))
}

kotlin {
    wasmJs {
        outputModuleName = "player"
        browser(); binaries.executable()
    }
    sourceSets.wasmJsMain {
        kotlin.srcDir("src"); kotlin.srcDir(shared.map { it.destinationDir }); resources.srcDir("resources")
        dependencies { implementation(project(":web:core")); implementation(libs.coroutines.core) }
    }
}
