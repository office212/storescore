import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

// StoreScore for Windows, macOS and Linux. The screens, the storage and the export are compiled from the sources of :app; only what Android provides itself
// is written anew here, in files called Desktop*.kt. See docs/DESKTOP.md.

val appMain: File = rootProject.file("app/src/main")
val versionText = System.getenv("STORESCORE_VERSION_NAME") ?: "0.1.0-dev"

/** Turns Android's res folder into what the desktop needs: the R class, the words of both languages, and a list of files. */
abstract class AndroidResources : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val app: DirectoryProperty
    /** Words that differ on a computer, and those only a computer needs. Later folders win over earlier ones. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val own: ConfigurableFileCollection
    @get:Input abstract val versionName: Property<String>
    @get:OutputDirectory abstract val code: DirectoryProperty
    @get:OutputDirectory abstract val files: DirectoryProperty

    private class Entry(val type: String, val name: String, val texts: List<Pair<String, String>>)

    private fun entries(folder: File): List<Entry> = folder.listFiles { f -> f.extension == "xml" }.orEmpty().sorted().flatMap { f ->
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
        root.elements().mapNotNull { e ->
            val name = e.getAttribute("name")
            when (e.tagName) {
                "string" -> Entry("string", name, listOf("" to text(e)))
                "plurals" -> Entry("plurals", name, e.elements().map { it.getAttribute("quantity") to text(it) })
                "string-array" -> Entry("array", name, e.elements().mapIndexed { i, it -> i.toString() to text(it) })
                else -> null
            }
        }
    }

    private fun Element.elements(): List<Element> = (0 until childNodes.length).map(childNodes::item).filterIsInstance<Element>()

    /** What Android makes of the text between the tags. */
    private fun text(e: Element): String {
        val raw = e.textContent; val out = StringBuilder(); var i = 0; var quoted = false
        while (i < raw.length) {
            val c = raw[i++]
            when {
                c == '\\' && i < raw.length -> when (val n = raw[i++]) {
                    'n' -> out.append('\n'); 't' -> out.append('\t')
                    'u' -> { out.append(raw.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                    else -> out.append(n)
                }
                c == '"' -> quoted = !quoted
                !quoted && c.isWhitespace() && c != '\u00A0' -> if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
                else -> out.append(c)
            }
        }
        return if (raw.endsWith(' ') || raw.endsWith('\n')) out.toString().trimEnd(' ') else out.toString()
    }

    @TaskAction fun make() {
        val res = app.get().asFile; val mine = own.files
        fun words(folder: String) = LinkedHashMap<String, Entry>().apply { for (e in entries(File(res, folder)) + mine.flatMap { entries(File(it, folder)) }) put("${e.type}/${e.name}", e) }
        val en = words("values"); val iw = words("values-iw")
        val loose = iw.keys - en.keys
        check(loose.isEmpty()) { "Hebrew without English: $loose" }
        val drawables = listOf("drawable", "drawable-nodpi", "raw", "font").flatMap { d -> File(res, d).listFiles().orEmpty().sorted().map { (if (d.startsWith("drawable")) "drawable" else d) to "$d/${it.name}" } }

        val ids = LinkedHashMap<String, Int>()
        for (k in en.keys) ids[k] = ids.size + 1
        for ((type, path) in drawables) ids["$type/${path.substringAfter('/').substringBeforeLast('.')}"] = ids.size + 1

        val kt = code.get().asFile.resolve("com/storescore/app").apply { deleteRecursively(); mkdirs() }
        kt.resolve("R.kt").writeText(buildString {
            append("package com.storescore.app\n\n/** Made by the build from app/src/main/res and desktop/src/main/words. */\nobject R {\n")
            for ((type, names) in ids.keys.groupBy({ it.substringBefore('/') }, { it.substringAfter('/') })) {
                append("    object $type {\n"); for (n in names) append("        const val $n = ${ids["$type/$n"]}\n"); append("    }\n")
            }
            append("}\n")
        })
        kt.resolve("BuildConfig.kt").writeText("package com.storescore.app\n\nobject BuildConfig { const val VERSION_NAME = \"${versionName.get()}\" }\n")

        val out = files.get().asFile.resolve("storescore").apply { deleteRecursively(); mkdirs() }
        fun write(name: String, map: Map<String, Entry>) = out.resolve(name).writeText(map.values.joinToString("") { e ->
            e.texts.joinToString("") { (key, t) -> "${ids["${e.type}/${e.name}"]}\t$key\t${t.replace("\\", "\\\\").replace("\n", "\\n")}\n" }
        })
        write("words_en.tsv", en); write("words_iw.tsv", iw)
        out.resolve("files.tsv").writeText(drawables.joinToString("") { (type, path) -> "${ids["$type/${path.substringAfter('/').substringBeforeLast('.')}"]}\t$path\n" })
    }
}

val androidResources by tasks.registering(AndroidResources::class) {
    app = appMain.resolve("res"); own.from(layout.projectDirectory.dir("src/main/words")); versionName = versionText
    code = layout.buildDirectory.dir("generated/android/kotlin"); files = layout.buildDirectory.dir("generated/android/resources")
}

/** The same for the web version, which has words of its own over those of the computer. Used by web/ui/build.gradle.kts. */
val webResources by tasks.registering(AndroidResources::class) {
    app = appMain.resolve("res"); own.from(layout.projectDirectory.dir("src/main/words"), rootProject.file("web/ui/words")); versionName = versionText
    code = layout.buildDirectory.dir("generated/web/kotlin"); files = layout.buildDirectory.dir("generated/web/resources")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    sourceSets.main {
        kotlin.srcDir(appMain.resolve("kotlin"))
        kotlin.srcDir(androidResources.flatMap { it.code })
        val away = listOf(
            "**/Android*.kt", "**/widget/**", "**/MainActivity.kt", "**/di/StoreScoreApp.kt", "**/export/ExportService.kt",
            "**/reliability/Alarms.kt", "**/reliability/Notices.kt", "**/reliability/RealHealth.kt", "**/reliability/Reliability.kt",
        ) + listOf("AssetPacks", "AudioOutput", "HubPlayer", "MusicNotification", "PlaybackHub", "PlaybackService", "Preparation", "SamplePlayer", "Surroundings").map { "**/playback/$it.kt" }
        kotlin.exclude(away)
    }
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
sourceSets.main { resources.srcDir(androidResources.flatMap { it.files }) }
tasks.processResources {
    from(appMain.resolve("res")) { include("drawable/ic_*.xml", "drawable-nodpi/**", "raw/**", "font/**"); into("storescore/res") }
    from("icons/icon.png") { into("storescore") }
}

/** The drawing library for tests, unpacked once. Left to itself every test process unpacks it, and on Windows they get in each other's way. */
val skiko by tasks.registering(Sync::class) {
    from(configurations.runtimeClasspath.map { c -> c.filter { it.name.startsWith("skiko-awt-runtime") }.map { zipTree(it) } }) { exclude("META-INF/**") }
    into(layout.buildDirectory.dir("skiko"))
}

tasks.test {
    dependsOn(skiko)
    systemProperty("skiko.library.path", layout.buildDirectory.dir("skiko").get().asFile.path)
    maxParallelForks = 3
    maxHeapSize = "2g"
    systemProperty("java.awt.headless", "true")
    // Without a language Java on Linux cannot write Hebrew file names.
    environment("LC_ALL", "C.UTF-8")
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    // One test reads which words the compiled sources use.
    val sources = kotlin.sourceSets.main.get().kotlin.asFileTree.files.filter { it.extension == "kt" }
    val list = layout.buildDirectory.file("sources.txt")
    doFirst { list.get().asFile.writeText(sources.joinToString("\n")) }
    systemProperty("storescore.sources", list.get().asFile.path)
}

dependencies {
    implementation(project(":engine"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.desktop.lifecycle.compose)
    implementation(libs.desktop.navigation.compose)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.swing)
    implementation(libs.jna.platform)
    implementation(libs.pdfbox)
    testImplementation(libs.junit)
}

// ---- the program and its installers ----

/** Installers carry the recorded instruments beside the program, not inside a jar: they are read piece by piece, straight from the disk. */
val desktopFiles by tasks.registering(Sync::class) {
    from(rootProject.file("sounds/packs")) { include("*.ssp"); into("common/packs") }
    into(layout.buildDirectory.dir("desktop-files"))
}

val numbers = versionText.substringBefore('-')

compose.desktop.application {
    mainClass = "com.storescore.app.DesktopKt"
    // The same generous limit on every computer, instead of a quarter of whatever memory it has.
    jvmArgs("-Xmx1200m", "-Dfile.encoding=UTF-8", "-Dapple.awt.application.appearance=system")
    nativeDistributions {
        targetFormats(TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
        appResourcesRootDir.set(layout.dir(desktopFiles.map { it.destinationDir }))
        packageName = "StoreScore"
        // Installers only know numbers; the program itself says "-dev" where it applies.
        packageVersion = numbers
        description = "Background music for shops, composed on your own computer"
        vendor = "StoreScore"
        // On a Mac the image would not open before somebody agrees, which this licence does not ask for.
        if (!System.getProperty("os.name").startsWith("Mac")) licenseFile = rootProject.file("LICENSE")
        // jdk.localedata: Hebrew dates. jdk.accessibility: screen readers on Windows.
        modules("java.desktop", "java.logging", "java.naming", "java.xml", "jdk.unsupported", "jdk.localedata", "jdk.accessibility")
        windows {
            iconFile = file("icons/icon.ico")
            // For one person, so nobody needs an administrator.
            perUserInstall = true; menu = true; shortcut = true; menuGroup = "StoreScore"
            // Never change it: this is how Windows knows that a new version replaces the old one.
            upgradeUuid = "9f28b659-f6dd-4f8f-a9b5-0d8075b30d73"
        }
        macOS {
            iconFile = file("icons/icon.icns"); bundleID = "com.storescore.app"; appCategory = "public.app-category.music"
            // Java's packager refuses a version that begins with 0; realVersion below puts the true one back.
            packageVersion = numbers.replace(Regex("^0\\."), "1.")
        }
        linux { iconFile = file("icons/icon.png"); packageName = "storescore"; menuGroup = "AudioVideo"; appCategory = "sound" }
    }
}

/** Writes the true version into the finished Mac program and signs it, without a certificate: a Mac with an M chip starts nothing whose signature does not fit. */
tasks.matching { it.name == "createDistributable" }.configureEach {
    val app = layout.buildDirectory.dir("compose/binaries/main/app/StoreScore.app"); val version = numbers
    if (System.getProperty("os.name").startsWith("Mac")) doLast {
        fun run(vararg c: String) = check(ProcessBuilder(*c).inheritIO().start().waitFor() == 0) { c.joinToString(" ") }
        val a = app.get().asFile.path
        for (key in listOf("CFBundleShortVersionString", "CFBundleVersion")) run("/usr/libexec/PlistBuddy", "-c", "Set :$key $version", "$a/Contents/Info.plist")
        run("codesign", "--force", "--sign", "-", a)
    }
}

/** Java's packager writes a .deb for exactly the Linux it runs on. This opens it to older ones, whose libraries have other names, and to desktops without a menu. */
tasks.matching { it.name == "packageDeb" }.configureEach {
    val folder = layout.buildDirectory.dir("compose/binaries/main/deb"); val work = layout.buildDirectory.dir("tmp/deb")
    doLast {
        val deb = folder.get().asFile.listFiles()!!.single { it.extension == "deb" }; val dir = work.get().asFile.apply { deleteRecursively(); mkdirs() }
        fun run(vararg c: String) = ProcessBuilder(*c).directory(dir).redirectErrorStream(true).start().let { p -> val said = p.inputStream.bufferedReader().readText(); check(p.waitFor() == 0) { "${c.joinToString(" ")}: $said" }; said.trim() }
        run("dpkg-deb", "-e", deb.path, "control")
        val control = File(dir, "control/control")
        control.writeText(control.readText().replace(Regex("(?m)^Depends: .*$")) { line -> line.value.replace(Regex("([a-z0-9.+-]+)t64\\b"), "$1t64 | $1") })
        // Where there is no menu yet, xdg-desktop-menu refuses, and the whole installation with it.
        val entry = "/usr/share/applications/storescore-StoreScore.desktop"
        for ((name, instead) in listOf("postinst" to "install -Dm644 /opt/storescore/lib/storescore-StoreScore.desktop $entry", "prerm" to "rm -f $entry"))
            File(dir, "control/$name").run { val t = readText(); val new = t.replace(Regex("(?m)^(xdg-desktop-menu .*)$"), "$1 || $instead"); check(new != t) { "$name has changed" }; writeText(new) }
        val old = run("ar", "t", deb.path).lines().single { it.startsWith("control.tar") }; val data = run("ar", "t", deb.path).lines().single { it.startsWith("data.tar") }
        run("tar", "--owner=0", "--group=0", "-czf", "control.tar.gz", "-C", "control", ".")
        run("ar", "d", deb.path, old); run("ar", "rb", data, deb.path, "control.tar.gz")
        println(run("dpkg-deb", "-f", deb.path, "Depends"))
    }
}
