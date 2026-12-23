@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// The engine for the browser, compiled from the sources of :engine. What those take from Java is written in src/java. See docs/WEB.md.

/** Adds the import that Kotlin on the JVM does not need, and leaves out what a browser cannot have. */
abstract class SharedSources : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val from: DirectoryProperty
    @get:Input abstract val without: ListProperty<String>
    @get:OutputDirectory abstract val into: DirectoryProperty

    @TaskAction fun copy() {
        val out = into.get().asFile.apply { deleteRecursively(); mkdirs() }; val away = without.get().map(::Regex)
        from.get().asFile.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val path = f.relativeTo(from.get().asFile).invariantSeparatorsPath
            if (away.any { it.containsMatchIn(path) }) return@forEach
            val t = f.readText(); val at = Regex("(?m)^package .*$").find(t)!!
            // On the same line, so that a message of the compiler names the line of the real file.
            File(out, path).apply { parentFile.mkdirs() }.writeText(t.substring(0, at.range.last + 1) + "; import com.storescore.web.jvm.*" + t.substring(at.range.last + 1))
        }
    }
}

val engineSources by tasks.registering(SharedSources::class) {
    from = rootProject.file("engine/src/main/kotlin"); without = listOf("/tools/"); into = layout.buildDirectory.dir("generated/engine")
}

kotlin {
    wasmJs { browser() }
    sourceSets.wasmJsMain {
        kotlin.srcDir("src/java"); kotlin.srcDir("src/web")
        kotlin.srcDir(engineSources)
        dependencies { api(libs.serialization.json) }
    }
}
