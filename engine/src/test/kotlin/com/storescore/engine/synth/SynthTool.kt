package com.storescore.engine.synth

import com.storescore.engine.model.*
import kotlinx.serialization.json.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10

/** A hand-written piece for tests and for listening to single instruments. */
internal class TestPiece(
    override val parts: List<PartSpec>, private val notes: List<NoteEvent>, override val totalFrames: Long,
    override val space: Float = 0.4f, sectionFrames: Long = Long.MAX_VALUE,
) : Piece {
    override val request = PieceRequest("test", 1, (totalFrames / SAMPLE_RATE).toInt())
    override val title = L10n("Test", "בדיקה")
    override val sections: List<SectionInfo> = buildList {
        var s = 0L
        while (s < totalFrames) { val e = if (sectionFrames > totalFrames - s) totalFrames else s + sectionFrames; add(SectionInfo(size, s, e, 0, "A", 100f, 0.5f, 60)); s = e }
    }
    private val bySection = sections.map { s -> notes.filter { it.start >= s.startFrame && it.start < s.endFrame }.sortedBy { it.start } }
    override fun events(index: Int) = bySection[index]
}

internal object Lab {
    fun sec(s: Double) = (s * SAMPLE_RATE).toLong()
    fun role(info: InstrumentInfo) = if (info.kit) Role.DRUMS else if (info.category == InstrumentCategory.BASS) Role.BASS else Role.LEAD

    /** Where the instrument is normally heard: the middle of its range, pulled a little towards the middle of the keyboard. */
    fun mid(i: InstrumentInfo): Int = (i.low + i.high) / 2 - 3

    fun phrase(info: InstrumentInfo, vel: Float = 0.8f): Pair<List<NoteEvent>, Double> {
        val r = role(info)
        if (info.kit) {
            val east = info.category == InstrumentCategory.EASTERN_PERCUSSION
            val beat = if (east) listOf(0.0 to DrumSound.DUM, 0.25 to DrumSound.TEK, 0.5 to DrumSound.KA, 0.75 to DrumSound.TEK, 1.0 to DrumSound.DUM, 1.25 to DrumSound.RIQ_JINGLE, 1.5 to DrumSound.TEK, 1.75 to DrumSound.KA)
            else listOf(0.0 to DrumSound.KICK, 0.0 to DrumSound.HAT_CLOSED, 0.25 to DrumSound.HAT_CLOSED, 0.5 to DrumSound.SNARE, 0.5 to DrumSound.HAT_CLOSED, 0.75 to DrumSound.HAT_CLOSED,
                1.0 to DrumSound.KICK, 1.0 to DrumSound.HAT_CLOSED, 1.25 to DrumSound.KICK, 1.25 to DrumSound.HAT_CLOSED, 1.5 to DrumSound.SNARE, 1.5 to DrumSound.HAT_CLOSED, 1.75 to DrumSound.HAT_OPEN)
            return (0..1).flatMap { b -> beat.map { (t, s) -> NoteEvent(r, sec(0.05 + t + 2 * b), 4000, s.ordinal.toFloat(), vel * (if (s == DrumSound.HAT_CLOSED) 0.8f else 1f)) } } to 4.4
        }
        val m = mid(info)
        return intArrayOf(0, 2, 4, 7, 5, 4, 2, 0).mapIndexed { i, d -> NoteEvent(r, sec(0.05 + 0.5 * i), sec(0.47).toInt(), (m + d).toFloat(), vel) } to 4.6
    }

    fun piece(id: String, notes: List<NoteEvent>, seconds: Double, reverb: Float = 0f, pan: Float = 0f): TestPiece =
        TestPiece(listOf(PartSpec(notes[0].role, id, 0f, pan, reverb)), notes, sec(seconds))

    fun render(p: Piece, reverb: Boolean = false, start: Long = 0, mixer: MixerState = MixerState(), block: Int = 4096): FloatArray {
        val out = FloatArray(((p.totalFrames - start) * 2).toInt())
        val r = SynthRenderer(p, mixer, start, reverb)
        var o = 0
        while (true) { val n = r.render(out, o, minOf(block, out.size / 2 - o)); if (n <= 0) break; o += n }
        return out
    }

    fun phraseAudio(info: InstrumentInfo): FloatArray { val (n, s) = phrase(info); return render(piece(info.id, n, s)) }

    /** Integrated loudness after BS.1770, 400 ms blocks with 75 % overlap and both gates. */
    fun lufs(x: FloatArray): Double {
        val n = x.size / 2
        val e = DoubleArray(n / 4410 + 1)
        for (c in 0..1) { val m = FloatArray(n) { x[it * 2 + c] }; KFilter().run(m, n); for (i in 0 until n) e[i / 4410] += (m[i] * m[i]).toDouble() }
        val blocks = (0..e.size - 5).map { i -> (e[i] + e[i + 1] + e[i + 2] + e[i + 3]) / 17640 }
        fun l(p: Double) = -0.691 + 10 * log10(maxOf(p, 1e-12))
        val a = blocks.filter { l(it) > -70 }; if (a.isEmpty()) return -99.0
        val gate = l(a.average()) - 10
        return l(a.filter { l(it) > gate }.average())
    }
    fun peakDb(x: FloatArray): Double { var p = 1e-9f; for (v in x) if (abs(v) > p) p = abs(v); return 20 * log10(p.toDouble()) }

    fun wav(f: File, x: FloatArray, gain: Float = 1f) {
        val b = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(x.size * 2)
        for (v in x) b.putShort((v * gain * 32767).coerceIn(-32768f, 32767f).toInt().toShort())
        f.parentFile.mkdirs(); f.writeBytes(b.array())
    }

    /** The origin of a pack, from the description beside it. */
    fun sources(pack: String): List<Map<String, String>> {
        val f = listOf(File("sounds/packs/$pack.json"), File("../sounds/packs/$pack.json")).first { it.exists() }
        return Json.parseToJsonElement(f.readText()).jsonObject.getValue("sources").jsonArray.map { e -> e.jsonObject.mapValues { it.value.jsonPrimitive.content } }
    }

    fun soundsDoc(): String = buildString {
        val bank = SynthBank.all
        append("# Sounds\n\n")
        val recorded = bank.filter { SynthBank.instrument(it.id)!!.recorded != null }
        append("${recorded.size} of ${bank.size} instruments are played from recordings of real instruments, ${bank.size - recorded.size} are synthesised by the code in ")
        append("`engine/src/main/kotlin/com/storescore/engine/synth`. The last column of the tables says which, and for a recording what was recorded: an instrument that ")
        append("borrows the recording of a relative says so. Trade names are not used to claim any origin.\n\n")
        append("Every recording is free for commercial use and redistribution: CC0, public domain, Creative Commons Attribution, or equally free terms, named below. ")
        append("Texts and proofs are in [licenses](licenses). The scripts that turn the recordings into the packs of `sounds/packs` are in `sounds/build`.\n\n")
        append("This file is generated from `SynthBank` and the pack descriptions; `SynthBankTest` fails when it is out of date. Regenerate it with `SynthTool docs`.\n\n")
        append("## Recordings\n\n| Pack | Played by | Source | Author | Licence | Changes |\n|---|---|---|---|---|---|\n")
        for (pack in Recorded.packs) {
            val users = recorded.filter { pack in SynthBank.instrument(it.id)!!.packs }.joinToString(" ") { "`${it.id}`" }
            for (e in sources(pack)) append("| `$pack` | $users | [${e["title"]}](${e["url"]}) | ${e["author"]} | [${e["licence"]}](${e["licenceUrl"]}) | ${e["changes"]} |\n")
        }
        append("\n## Instruments\n\n")
        append("${bank.size} instruments in ${InstrumentCategory.entries.size} categories. Ranges are MIDI note numbers.\n")
        for (c in InstrumentCategory.entries) {
            val l = bank.filter { it.category == c }
            append("\n### ${c.title.en} (${l.size})\n\n| Id | Name | שם | Range | How it is made |\n|---|---|---|---|---|\n")
            for (i in l) append("| `${i.id}` | ${i.name.en} | ${i.name.he} | ${if (i.kit) "kit" else "${i.low}-${i.high}"} | ${i.source} |\n")
        }
    }

    /** A dense seven-part arrangement for speed and mix checks. */
    fun band(seconds: Int): TestPiece {
        val notes = ArrayList<NoteEvent>(); val rng = Rng(7)
        val chords = listOf(intArrayOf(57, 60, 64, 67), intArrayOf(62, 65, 69, 72), intArrayOf(55, 59, 62, 65), intArrayOf(60, 64, 67, 71))
        val beat = 0.6
        for (b in 0 until (seconds / (beat * 4)).toInt()) {
            val t = b * beat * 4; val c = chords[b % 4]
            for (p in c) { notes += NoteEvent(Role.PAD, sec(t), sec(beat * 4).toInt(), p.toFloat(), 0.55f); for (h in 0..3) notes += NoteEvent(Role.CHORDS, sec(t + beat * (h + 0.02 * rng.nextFloat())), sec(beat * 0.9).toInt(), p.toFloat(), 0.5f + 0.2f * rng.nextFloat()) }
            for (i in 0..7) {
                notes += NoteEvent(Role.ARP, sec(t + i * beat / 2), sec(beat).toInt(), c[i % 4] + 12f, 0.5f)
                notes += NoteEvent(Role.LEAD, sec(t + i * beat / 2), sec(beat * 0.49).toInt(), c[(i * 3) % 4] + 12f + (if (i % 2 == 1) 2 else 0), 0.7f, if (i % 2 == 1) Articulation.LEGATO else Articulation.NORMAL)
                notes += NoteEvent(Role.DRUMS, sec(t + i * beat / 2), 3000, DrumSound.HAT_CLOSED.ordinal.toFloat(), 0.6f)
                notes += NoteEvent(Role.PERC, sec(t + i * beat / 2 + beat / 4), 3000, DrumSound.SHAKER.ordinal.toFloat(), 0.5f)
            }
            for (i in 0..3) { notes += NoteEvent(Role.BASS, sec(t + i * beat), sec(beat * 0.95).toInt(), c[(i * 2) % 4] - 24f, 0.75f); notes += NoteEvent(Role.DRUMS, sec(t + i * beat), 3000, (if (i % 2 == 0) DrumSound.KICK else DrumSound.SNARE).ordinal.toFloat(), 0.8f) }
        }
        val parts = listOf(
            PartSpec(Role.LEAD, "violin", -1f, 0.1f, 0.4f), PartSpec(Role.CHORDS, "grand_piano", -3f, -0.2f, 0.3f), PartSpec(Role.ARP, "nylon_guitar", -5f, 0.4f, 0.3f), PartSpec(Role.PAD, "string_ensemble", -8f, 0f, 0.5f),
            PartSpec(Role.BASS, "upright_bass", -1f, 0f, 0.05f), PartSpec(Role.DRUMS, "kit_brush", -3f, 0f, 0.2f), PartSpec(Role.PERC, "kit_latin", -9f, -0.4f, 0.2f),
        )
        return TestPiece(parts, notes, sec(seconds.toDouble()), 0.5f, sec(beat * 16))
    }
}

/** Developer tool: `calibrate`, `docs`, `wav <dir> <ids...>`, `band <file>`, `bench`. Run with the repo root as working directory. */
fun main(args: Array<String>) {
    if (System.getenv("SYNTHETIC") != null) SoundPacks.source = PackSource { null }
    when (args[0]) {
        // Recorded instruments that are given, or all of them; `synthetic` measures the fallback versions of the whole bank.
        "calibrate" -> {
            val f = File("engine/src/main/kotlin/com/storescore/engine/synth/Calibration.kt")
            val synthetic = args.getOrNull(1) == "synthetic"
            if (synthetic) SoundPacks.source = PackSource { null }
            val only = args.drop(1).toSet()
            val list = SynthBank.all.filter { synthetic || SynthBank.instrument(it.id)!!.recorded != null }
            val lines = java.util.stream.IntStream.range(0, list.size).parallel().mapToObj { k ->
                val i = list[k]; val now = Calibration.of(i.id, !synthetic)
                if (!synthetic && only.isNotEmpty() && now != null && i.id !in only) "${i.id}:${"%.1f".format(java.util.Locale.ROOT, now)}"
                else {
                    val x = Lab.phraseAudio(i)
                    // Percussive sounds hit the peak limit before they reach the loudness target.
                    "${i.id}:${"%.1f".format(java.util.Locale.ROOT, minOf(-23.0 - Lab.lufs(x), -3.0 - Lab.peakDb(x)) + (now ?: 0f))}"
                }
            }.toList()
            val text = f.readText(); val name = "private const val ${if (synthetic) "DATA" else "RECORDED"} = "
            val cut = text.indexOf(name) + name.length
            val end = Regex("\"\n(?! *\")").find(text, cut + 1)!!.range.first
            f.writeText(text.substring(0, cut) + "\"" + lines.chunked(6).joinToString(" \" +\n        \"") { it.joinToString(" ") } + text.substring(end))
        }
        "docs" -> File("docs/SOUNDS.md").writeText(Lab.soundsDoc())
        "wav" -> for (id in args.drop(2)) Lab.wav(File(args[1], "$id.wav"), Lab.phraseAudio(SynthBank.info(id)))
        // Expressive line: long note, slide, legato, trill, tremolo, staccato, quarter tone.
        "line" -> for (id in args.drop(2)) {
            val m = Lab.mid(SynthBank.info(id)).toFloat(); val r = Role.LEAD
            fun n(t: Double, d: Double, p: Float, a: Articulation = Articulation.NORMAL, g: Float = Float.NaN) = NoteEvent(r, Lab.sec(t), Lab.sec(d).toInt(), m + p, 0.75f, a, g)
            val l = listOf(n(0.05, 2.0, 0f), n(2.05, 0.7, 3.5f, Articulation.LEGATO, m), n(2.75, 0.5, 5f, Articulation.LEGATO), n(3.25, 0.5, 3.5f, Articulation.LEGATO), n(3.75, 1.2, 2f, Articulation.TRILL), n(5.0, 1.2, 0f, Articulation.TREMOLO), n(6.3, 0.25, 0f, Articulation.STACCATO), n(6.55, 0.25, 2f, Articulation.STACCATO), n(6.8, 0.8, 0f, Articulation.ACCENT))
            Lab.wav(File(args[1], "$id-line.wav"), Lab.render(Lab.piece(id, l, 9.0, 0.35f), true))
        }
        "band" -> Lab.wav(File(args[1]), Lab.render(Lab.band(30), true), 0.7f)
        "level" -> for (i in SynthBank.all) { val x = Lab.phraseAudio(i); println("%-24s %6.1f LUFS %6.1f dB cal %s".format(i.id, Lab.lufs(x), Lab.peakDb(x), Calibration.of(i.id, SynthBank.instrument(i.id)!!.let { it.patch === it.recorded }))) }
        "profile" -> {
            val p = Lab.band(60); val buf = FloatArray(8192)
            fun time(q: Piece, verb: Boolean): Double { var best = 1e9; repeat(6) { val r = SynthRenderer(q, MixerState(), 0, verb); val t = cpu(); while (r.render(buf, 0, 4096) > 0) { }; best = minOf(best, (cpu() - t) / 1e6) }; return best }
            println("all %.0f ms, no reverb %.0f ms".format(time(p, true), time(p, false)))
            for (part in p.parts) { val q = TestPiece(listOf(part), (0 until p.sections.size).flatMap { p.events(it) }, p.totalFrames, 0.5f, Lab.sec(9.6)); println("${part.instrumentId}: %.0f ms".format(time(q, false))) }
        }
        // One cold run, step by step: how long the first sound takes in a fresh process. "cold warm" does the app's warm-up first.
        "cold" -> {
            var t = System.nanoTime(); fun lap(what: String) { val n = System.nanoTime(); println("%-22s %6.1f ms".format(what, (n - t) / 1e6)); t = System.nanoTime() }
            val p = Lab.band(60); lap("piece"); SynthBank.all; lap("bank")
            if (args.getOrNull(1) == "warm") { SoundPacks.warm(); lap("warm up") }
            for (x in p.parts) when (val q = SynthBank.instrument(x.instrumentId)!!.patch) { is RecPatch -> { SoundPacks.get(q.pack); lap("open " + q.pack) }; is RecKitPatch -> for (n in q.packs) { SoundPacks.get(n); lap("open $n") }; else -> {} }
            val r = SynthRenderer(p, MixerState(), 0, true); lap("renderer")
            val b = FloatArray(2 * 4410); repeat(20) { r.render(b, 0, 4410); if (it < 5 || it == 19) lap(if (it < 5) "100 ms no. $it" else "the rest of 2 s") }
        }
        // How far, in semitones, each recorded instrument has to stretch its nearest recording at the ends of its range.
        "reach" -> for (id in Recorded.ids) {
            val p = Recorded.of(id)!!.patch as? RecPatch ?: continue; val k = SoundPacks.get(p.pack); if (k == null) { println("$id: NO PACK ${p.pack}"); continue }
            val i = SynthBank.info(id); val t = k.arts[p.only] ?: k.arts["sustain"] ?: k.arts["vibrato"] ?: k.arts["pluck"]!!
            var up = 0f; var down = 0f; for (n in i.low..i.high) { val w = n + p.bigger; val d = w - t.keys[t.zone(w)]; up = maxOf(up, d + (if (p.bigger < 0) -p.bigger else 0f)); down = minOf(down, d) }
            println("%-22s %-20s down %5.1f  up %5.1f%s".format(id, p.pack, down, up, if (down < -6 || up > 5) "   <<<" else ""))
        }
        // uses: how many styles play each instrument that is not recorded.
        "uses" -> {
            val n = HashMap<String, Int>(); val lead = HashMap<String, Int>()
            for (st in com.storescore.engine.catalog.Styles.all) { for (id in st.instruments.values.map { it.toString() }.toSet()) n.merge(id, 1, Int::plus); st.instruments[Role.LEAD]?.let { lead.merge(it.toString(), 1, Int::plus) } }
            println("styles ${com.storescore.engine.catalog.Styles.all.size}")
            for (i in SynthBank.all.sortedByDescending { n[it.id] ?: 0 }) if (i.id !in Recorded.ids) println("%5d %5d %s".format(n[i.id] ?: 0, lead[i.id] ?: 0, i.id))
        }
        // heap: what opened packs keep on the heap; their audio stays in mapped files.
        "heap" -> {
            fun used(): Long { repeat(4) { System.gc(); Thread.sleep(50) }; val r = Runtime.getRuntime(); return (r.totalMemory() - r.freeMemory()) / 1024 }
            fun show(what: String) = println("%-32s heap %6d KB, mapped %6d KB".format(what, used(), java.lang.management.ManagementFactory.getPlatformMXBeans(java.lang.management.BufferPoolMXBean::class.java).sumOf { it.memoryUsed } / 1024))
            show("start")
            val band = listOf("grand_piano", "string_quartet", "violin", "cello", "clarinet", "upright_bass", "kit_brush", "percussion").filter { i -> SynthBank.all.any { it.id == i } }
            for (id in band) Lab.render(Lab.piece(id, listOf(NoteEvent(if (SynthBank.info(id).kit) Role.PERC else Role.LEAD, 0, 20000, if (SynthBank.info(id).kit) 0f else 55f, 0.6f)), 1.0)); show("${band.size} instruments opened")
            SoundPacks.warm(); show("all ${Recorded.packs.size} packs opened")
        }
        // note <file.f32> <id> <key or drum sound> <velocity>: one note, two seconds, stereo floats.
        "note" -> {
            val id = args[2]; val kit = SynthBank.info(id).kit; val key = if (kit) DrumSound.valueOf(args[3]).ordinal.toFloat() else args[3].toFloat()
            val x = Lab.render(Lab.piece(id, listOf(NoteEvent(if (kit) Role.PERC else Role.LEAD, 0, Lab.sec(1.8).toInt(), key, args[4].toFloat())), 2.2))
            val b = java.nio.ByteBuffer.allocate(x.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.asFloatBuffer().put(x); File(args[1]).writeBytes(b.array())
        }
        // stems <dir> <style> <seed> <seconds>: the whole mix and every role alone, before mastering, for checking the balance.
        // swap <folder> <style> <seed> <seconds> <id>...: the style with another lead, as a mix and the lead alone, to judge an instrument in music.
        "swap" -> for (id in args.drop(5)) {
            val base = com.storescore.engine.catalog.Styles.get(args[2]); val style = base.copy(instruments = base.instruments + (Role.LEAD to id)); File(args[1]).mkdirs()
            val piece = com.storescore.engine.compose.ProceduralComposer.compose(style, PieceRequest(style.id, args[3].toLong(), args[4].toInt()))
            for (solo in listOf(false, true)) {
                val src = SynthRendererFactory.create(piece, if (solo) MixerState().with(Role.LEAD, PartMix(solo = true)) else MixerState(), 0); val x = FloatArray(args[4].toInt() * 2 * SR.toInt()); var at = 0
                while (at < x.size / 2) { val n = src.render(x, at, minOf(4096, x.size / 2 - at)); if (n <= 0) break; at += n }
                val top = x.maxOf { abs(it) }; for (i in x.indices) x[i] *= 0.7f / top
                Lab.wav(File(args[1], "$id-${args[2]}-${if (solo) "alone" else "mix"}.wav"), x)
            }
        }
        "stems" -> {
            val style = com.storescore.engine.catalog.Styles.get(args[2]); val dir = File(args[1]).apply { mkdirs() }
            val piece = com.storescore.engine.compose.ProceduralComposer.compose(style, PieceRequest(style.id, args[3].toLong(), args[4].toInt()))
            for (role in listOf<Role?>(null) + piece.parts.map { it.role }) {
                val mix = if (role == null) MixerState() else MixerState().with(role, PartMix(solo = true))
                val src = SynthRendererFactory.create(piece, mix, 0); val x = FloatArray(args[4].toInt() * 2 * SR.toInt()); var at = 0
                while (at < x.size / 2) { val n = src.render(x, at, minOf(4096, x.size / 2 - at)); if (n <= 0) break; at += n }
                val b = java.nio.ByteBuffer.allocate(at * 8).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.asFloatBuffer().put(x, 0, at * 2)
                File(dir, "${style.id}-${args[3]}-${role ?: "ALL"}-${piece.parts.firstOrNull { it.role == role }?.instrumentId ?: "mix"}.f32").writeBytes(b.array())
            }
        }
        // decode <pack> <articulation> <out.f32>: the first take as the app hears it, at its own pitch, to compare with sounds/build/codec.py.
        "decode" -> {
            val k = SoundPacks.get(args[1])!!; val t = k.arts[args[2]]!!.at[0][0][0]; val l = FloatArray(t.frames); val r = FloatArray(t.frames); val x = TakeReader(); x.open(k, t, 0)
            x.mix(1L shl 32, l, r, 0, t.frames, 1f, 0f, 1f, 0f, 0f, FloatArray(2))
            val b = java.nio.ByteBuffer.allocate(8 * t.frames).order(java.nio.ByteOrder.LITTLE_ENDIAN); for (i in 0 until t.frames) { b.putFloat(l[i]); b.putFloat(r[i]) }; File(args[3]).writeBytes(b.array())
        }
        "bench" -> {
            repeat(4) {
                SoundCache.clear()
                val p = Lab.band(60)
                val t0 = cpu(); val r = SynthRenderer(p, MixerState(), 0, true); r.render(FloatArray(2 * 88200), 0, 88200)
                val t1 = cpu(); Lab.render(p, true); val t2 = cpu()
                val c = SynthRenderer(p, MixerState(), Lab.sec(41.3), true); val t3 = cpu(); c.render(FloatArray(8192), 0, 4096); val t4 = cpu()
                println("first 2 s: %.0f ms, 60 s: %.0f ms = %.0fx, seek %.0f ms + %.0f ms, cache %.1f MB".format((t1 - t0) / 1e6, (t2 - t1) / 1e6, 60e9 / (t2 - t1), (t3 - t2) / 1e6, (t4 - t3) / 1e6, SoundCache.bytes() / 1048576.0))
            }
        }
    }
}

/** Processor time of this thread: does not count what other programs take on a busy machine. */
private fun cpu() = java.lang.management.ManagementFactory.getThreadMXBean().currentThreadCpuTime
