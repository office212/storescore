@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

// StoreScore as a web page. The screens are compiled from the sources of :app; what a browser does differently stands in src, in files called Web*.kt.
// See docs/WEB.md.

/** The screens, and what the desktop program already had to write anew for them and can share. */
val shared by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/kotlin")) {
        include("**/core/**", "**/assistant/**", "**/ui/**", "**/data/LibraryText.kt", "**/data/StoredSession.kt", "**/di/CatalogPresets.kt", "**/export/CertificatePages.kt", "**/export/OutputFolder.kt", "**/playback/PlayerState.kt", "**/reliability/Restart.kt")
        exclude("**/Android*.kt")
    }
    from(rootProject.file("desktop/src/main/kotlin")) { include("**/DesktopWords.kt", "**/DesktopPointer.kt", "**/DesktopResources.kt", "**/DesktopLight.kt") }
    filter { if (it.startsWith("package ")) "$it; import com.storescore.web.jvm.*" else it }
    into(layout.buildDirectory.dir("generated/shared"))
}

evaluationDependsOn(":desktop")
val androidResources = project(":desktop").tasks.named("webResources")
val resourceCode = project(":desktop").layout.buildDirectory.dir("generated/web/kotlin")
val resourceFiles = project(":desktop").layout.buildDirectory.dir("generated/web/resources/storescore")

/** Fonts, light, drawings and words in one file, so that the page asks for them once: the names and lengths, then the bytes. */
abstract class Bundle : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val res: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val words: DirectoryProperty
    @get:OutputDirectory abstract val into: DirectoryProperty

    /** Android's drawing without XML, which a page would have to take apart again: its sizes, then one line for each path. */
    private fun drawing(f: File): ByteArray {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
        fun Element.a(name: String) = getAttribute("android:$name")
        val paths = root.getElementsByTagName("path").let { l -> (0 until l.length).map { l.item(it) as Element } }
        return (listOf(listOf("width", "height", "viewportWidth", "viewportHeight").joinToString("\t") { root.a(it).removeSuffix("dp") }) + paths.map { "${it.a("fillType")}\t${it.a("fillColor")}\t${it.a("pathData")}" }).joinToString("\n").toByteArray()
    }

    @TaskAction fun make() {
        val all = LinkedHashMap<String, ByteArray>()
        for (f in words.get().asFile.listFiles()!!.sorted()) all[f.name] = f.readBytes()
        for (d in listOf("drawable", "drawable-nodpi", "raw", "font")) for (f in res.get().dir(d).asFile.listFiles()!!.sorted())
            if (f.extension != "xml") all["res/$d/${f.name}"] = f.readBytes() else if (f.name.startsWith("ic_")) all["res/$d/${f.name}"] = drawing(f)
        val names = all.entries.joinToString("\n") { "${it.key}\t${it.value.size}" }.toByteArray()
        into.get().file("app.bin").asFile.outputStream().use { o -> o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(names.size).array()); o.write(names); all.values.forEach(o::write) }
    }
}
val bundle by tasks.registering(Bundle::class) {
    dependsOn(androidResources)
    res = rootProject.file("app/src/main/res"); words = resourceFiles; into = layout.buildDirectory.dir("generated/bundle")
}

kotlin {
    wasmJs {
        outputModuleName = "screens"
        browser(); binaries.executable()
    }
    sourceSets.wasmJsMain {
        kotlin.srcDir("src"); kotlin.srcDir("../both"); kotlin.srcDir(shared.map { it.destinationDir }); kotlin.srcDir(androidResources.map { resourceCode })
        dependencies {
            implementation(project(":web:core"))
            implementation(compose.foundation); implementation(compose.ui); implementation(compose.material3)
            implementation(libs.coroutines.core)
            implementation(libs.desktop.lifecycle.compose); implementation(libs.desktop.navigation.compose)
        }
    }
}

// ---- the finished page ----

val skiko by configurations.creating; val joda by configurations.creating
dependencies { skiko("org.jetbrains.skiko:skiko-js-wasm-runtime:0.9.22.2"); joda("js-joda:core:3.2.0@tgz") }

/** The directories of all sound packs in one file, so that the player need not ask for each: a list of names and lengths, then the directories. */
abstract class Heads : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val packs: DirectoryProperty
    @get:OutputDirectory abstract val into: DirectoryProperty
    @TaskAction fun make() {
        val files = packs.get().asFile.listFiles { f -> f.extension == "ssp" }!!.sorted()
        val heads = files.map { f -> f.inputStream().use { i -> val b = i.readNBytes(8); b + i.readNBytes(ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getInt(4) - 8) } }
        val names = files.indices.joinToString(",", "[", "]") { "[\"${files[it].nameWithoutExtension}\",${heads[it].size},${files[it].length()}]" }.toByteArray()
        into.get().file("heads.bin").asFile.outputStream().use { o -> o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(names.size).array()); o.write(names); heads.forEach(o::write) }
    }
}
val heads by tasks.registering(Heads::class) { packs = rootProject.file("sounds/packs"); into = layout.buildDirectory.dir("generated/heads") }

/**
 * Everything the page consists of, except the recordings, which belong beside it as packs/. All but three files lie in a folder named after its contents: a
 * browser that has kept half of an old version can then never mix it with a new one. -Pfast leaves out the slow step that makes the program small.
 */
abstract class Site : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val parts: DirectoryProperty
    @get:OutputDirectory abstract val into: DirectoryProperty
    @TaskAction fun make() {
        val all = parts.get().asFile; val outside = listOf("index.html", "app.webmanifest", "sw.js")
        val files = all.walkTopDown().filter { it.isFile }.associateBy { it.relativeTo(all).invariantSeparatorsPath }.toSortedMap()
        val sha = MessageDigest.getInstance("SHA-256"); for ((name, f) in files) { sha.update(name.toByteArray()); sha.update(f.readBytes()) }
        val here = sha.digest().take(6).joinToString("") { b -> "%02x".format(b) }
        val out = into.get().asFile.apply { deleteRecursively(); mkdirs() }; val inside = files.filterKeys { it !in outside }
        val calls = files.getValue("skiko.mjs").readLines().filter { "loadedWasm._[" in it }; check(calls.size > 900 && calls.all { "return r;" in it }) { "Skia is called in a new way: see notLast" }
        for ((name, f) in inside) f.copyTo(out.resolve("$here/$name"))
        for (name in outside) out.resolve(name).writeText(files.getValue(name).readText().replace("HERE", here).replace("FILES", inside.keys.joinToString(", ", "[", "]") { "'$it'" }))
    }
}
/**
 * Between Kotlin and Skia stands a small function of JavaScript for each of Skia's functions, and calling it is the last thing that this one does. In such a
 * place Safari 27.2 hands over "not a number" instead of 0 or 1 (WebKit bug 329421), and the page stays empty. So these functions do one thing more, and
 * likewise those through which JavaScript calls Kotlin.
 */
val LAST = listOf(Regex("""^(export let \w+ = \(\.\.\.a\) =>) (\(\w+ = loadedWasm\._\["\w+"]\)\(\.\.\.a\))$"""), Regex("""(\([p0-9, ]*\) =>) (wasmExports\['[^']+']\(f, [p0-9, ]*\))"""))
fun notLast(line: String) = LAST.fold(line) { l, r -> l.replace(r, "$1 { const r = $2; return r; }") }
val fast = providers.gradleProperty("fast").isPresent
val compiled = if (fast) "compileProductionExecutableKotlinWasmJs" to "kotlin" else "compileProductionExecutableKotlinWasmJsOptimize" to "optimized"
if (fast) tasks.matching { it.name == compiled.first + "Optimize" }.configureEach { enabled = false }
val siteParts by tasks.registering(Sync::class) {
    dependsOn(":web:player:compileProductionExecutableKotlinWasmJsOptimize", compiled.first); inputs.property("last", LAST.map { it.pattern })
    from("resources"); from(rootProject.file("desktop/icons/icon.png")); from(bundle)
    from(layout.buildDirectory.dir("compileSync/wasmJs/main/productionExecutable/${compiled.second}")) { include("*.mjs", "*.wasm"); filesMatching("*.mjs") { filter(::notLast) } }
    from(skiko.elements.map { it.map { j -> zipTree(j) } }) { include("skiko.mjs", "skiko.wasm"); filesMatching("skiko.mjs") { filter(::notLast) } }
    from(joda.elements.map { it.map { j -> tarTree(resources.gzip(j)) } }) { include("package/dist/js-joda.esm.js"); eachFile { path = "js-joda.mjs" }; includeEmptyDirs = false }
    from(rootProject.file("web/player/resources")) { into("player") }; from(heads) { into("player") }
    from(rootProject.file("web/player/build/compileSync/wasmJs/main/productionExecutable/optimized")) { include("*.mjs", "*.wasm"); into("player"); filesMatching("**/*.mjs") { filter(::notLast) } }
    into(layout.buildDirectory.dir("site-parts"))
}
val site by tasks.registering(Site::class) { dependsOn(siteParts); parts = layout.buildDirectory.dir("site-parts"); into = layout.buildDirectory.dir("site") }
