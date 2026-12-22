package com.storescore.engine.synth

import com.storescore.engine.model.*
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

    fun soundsDoc(): String = buildString {
        val bank = SynthBank.all
        append("# Sounds\n\n")
        append("Every sound in StoreScore is synthesised by the code in `engine/src/main/kotlin/com/storescore/engine/synth`. ")
        append("The app ships no samples, no soundfonts and no recordings, so there is no third-party sound licence to track: ")
        append("the sounds are covered by this repository's own licence.\n\n")
        append("Names say what a sound is modelled on. They are synthetic versions, not recordings, and trade names are not used to claim any origin.\n\n")
        append("This file is generated from `SynthBank`; `SynthBankTest` fails when it is out of date. ")
        append("Regenerate it with `SynthTool docs`.\n\n")
        append("${bank.size} instruments in ${InstrumentCategory.entries.size} categories. Ranges are MIDI note numbers.\n")
        for (c in InstrumentCategory.entries) {
            val l = bank.filter { it.category == c }
            append("\n## ${c.title.en} (${l.size})\n\n| Id | Name | שם | Range | How it is made |\n|---|---|---|---|---|\n")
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
    when (args[0]) {
        "calibrate" -> {
            val f = File("engine/src/main/kotlin/com/storescore/engine/synth/Calibration.kt")
            val lines = SynthBank.all.map { i ->
                val x = Lab.phraseAudio(i); val now = Calibration.of(i.id) ?: 0f
                // Percussive sounds hit the peak limit before they reach the loudness target.
                val d = minOf(-23.0 - Lab.lufs(x), -3.0 - Lab.peakDb(x)) + now
                "${i.id}:${"%.1f".format(java.util.Locale.ROOT, d)}"
            }
            val text = f.readText()
            val data = lines.chunked(6).joinToString(" \" +\n        \"") { it.joinToString(" ") }
            val cut = text.indexOf("private const val DATA = ") + "private const val DATA = ".length
            f.writeText(text.substring(0, cut) + "\"" + data + "\"\n    private val map" + text.substringAfter("private val map"))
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
        "level" -> for (i in SynthBank.all) { val x = Lab.phraseAudio(i); println("%-24s %6.1f LUFS %6.1f dB cal %s".format(i.id, Lab.lufs(x), Lab.peakDb(x), Calibration.of(i.id))) }
        "profile" -> {
            val p = Lab.band(60); val buf = FloatArray(8192)
            fun time(q: Piece, verb: Boolean): Double { var best = 1e9; repeat(6) { val r = SynthRenderer(q, MixerState(), 0, verb); val t = System.nanoTime(); while (r.render(buf, 0, 4096) > 0) { }; best = minOf(best, (System.nanoTime() - t) / 1e6) }; return best }
            println("all %.0f ms, no reverb %.0f ms".format(time(p, true), time(p, false)))
            for (part in p.parts) { val q = TestPiece(listOf(part), (0 until p.sections.size).flatMap { p.events(it) }, p.totalFrames, 0.5f, Lab.sec(9.6)); println("${part.instrumentId}: %.0f ms".format(time(q, false))) }
        }
        "bench" -> {
            repeat(4) {
                SoundCache.clear()
                val p = Lab.band(60)
                val t0 = System.nanoTime(); val r = SynthRenderer(p, MixerState(), 0, true); r.render(FloatArray(2 * 88200), 0, 88200)
                val t1 = System.nanoTime(); Lab.render(p, true); val t2 = System.nanoTime()
                val c = SynthRenderer(p, MixerState(), Lab.sec(41.3), true); val t3 = System.nanoTime(); c.render(FloatArray(8192), 0, 4096); val t4 = System.nanoTime()
                println("first 2 s: %.0f ms, 60 s: %.0f ms = %.0fx, seek %.0f ms + %.0f ms, cache %.1f MB".format((t1 - t0) / 1e6, (t2 - t1) / 1e6, 60e9 / (t2 - t1), (t3 - t2) / 1e6, (t4 - t3) / 1e6, SoundCache.bytes() / 1048576.0))
            }
        }
    }
}
