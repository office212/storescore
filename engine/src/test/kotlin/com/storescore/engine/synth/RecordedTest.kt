package com.storescore.engine.synth

import com.storescore.engine.model.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** The recorded instruments: files, decoder and voice. */
class RecordedTest {
    private val folder = SoundPacks.source
    @After fun restore() { SoundPacks.source = folder }

    private val free = setOf("CC0 1.0", "Public domain", "CC BY 3.0", "CC BY 4.0", "Free for any use")

    @Test fun everyPackIsThereAndEveryRecordingHasAFreeLicence() {
        for (p in Recorded.packs) {
            assertTrue("$p is missing", SoundPacks.has(p))
            assertTrue(p, Lab.sources(p).isNotEmpty())
            for (s in Lab.sources(p)) {
                assertTrue("$p: ${s["licence"]}", s["licence"] in free)
                for (k in listOf("title", "author", "url", "licenceUrl", "changes")) assertFalse("$p $k", s[k].isNullOrBlank())
            }
        }
        for (i in SynthBank.all) {
            val r = SynthBank.instrument(i.id)!!.recorded
            assertEquals(i.id, r != null, i.source.startsWith("Recorded"))
            if (r != null) assertNotNull("not calibrated: ${i.id}", Calibration.of(i.id, true))
            if (r is RecKitPatch) for (h in r.hits) assertTrue("${h.pack} ${h.sound}", h.sound in SoundPacks.get(h.pack)!!.arts)
        }
    }

    /** A damaged block or a badly joined loop would show here: every take is read to its end, and looped ones once round. */
    @Test fun everyTakeDecodesCleanly() {
        val bad = Recorded.packs.toList().parallelStream().map { name ->
            val p = SoundPacks.get(name)!!; val r = TakeReader(); val l = FloatArray(4096); val m = FloatArray(4096); val z = FloatArray(2)
            val problems = ArrayList<String>()
            for ((art, takes) in p.arts) for (zone in takes.at) for (layer in zone) for (t in layer) {
                r.open(p, t, 0); var peak = 0f; var jump = 0f; var before = 0f; var at = 0
                val end = t.frames + (if (t.loop >= 0) 4096 else 0); var seam = 0f
                while (at < end) {
                    val n = minOf(4096, end - at); l.fill(0f); m.fill(0f); r.mix(1L shl 32, l, m, 0, n, 1f, 0f, 1f, 0f, 0f, z)
                    for (i in 0 until n) { val x = l[i]; val d = abs(x - before); if (abs(at + i - t.frames) < 8) seam = maxOf(seam, d) else jump = maxOf(jump, d); peak = maxOf(peak, abs(x)); before = x }
                    at += n
                }
                if (!(peak > 3000f && peak < 45000f)) problems += "$name $art ${t.key} v${t.vel} r${t.turn}: peak $peak"
                if (t.loop >= 0 && seam > jump * 1.1f) problems += "$name $art ${t.key} v${t.vel}: step of $seam at the loop, $jump elsewhere"
            }
            problems.joinToString("\n")
        }.toList().filter { it.isNotEmpty() }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** Entering a take anywhere gives the very samples that continuous play gives, also after several rounds of its loop. */
    @Test fun jumpingIntoATakeEqualsPlayingUpToIt() {
        for ((pack, art) in listOf("violin" to "vibrato", "grand_steinway" to "pluck")) {
            val p = SoundPacks.get(pack)!!; val t = p.arts.getValue(art).at[5].last()[0]
            val inc = (1.0293 * 4294967296.0).toLong(); val z = FloatArray(2)
            val whole = FloatArray(64 * 12000); val w2 = FloatArray(whole.size)
            TakeReader().apply { open(p, t, 0) }.mix(inc, whole, w2, 0, whole.size, 1f, 0f, 1f, 0f, 0f, z)
            for (b in listOf(1, 63, 64, 1000, 3999, 7300, 11000)) {
                val r = TakeReader(); r.open(p, t, 0); r.skip(inc, b * 64)
                val a = FloatArray(64); val a2 = FloatArray(64); r.mix(inc, a, a2, 0, 64, 1f, 0f, 1f, 0f, 0f, FloatArray(2))
                for (i in 0 until 64) assertEquals("$pack block $b frame $i", whole[b * 64 + i], a[i], 1.5f)
            }
        }
    }

    @Test fun withoutItsPackAnInstrumentPlaysItsSyntheticVersion() {
        val x = Lab.phraseAudio(SynthBank.info("violin"))
        SoundPacks.source = PackSource { if (it == "grand_steinway") java.nio.ByteBuffer.allocate(100) else null }
        for (id in listOf("violin", "grand_piano")) { val y = Lab.phraseAudio(SynthBank.info(id)); assertEquals(id, -23.0, Lab.lufs(y), 1.5) }
        assertFalse(x.contentEquals(Lab.phraseAudio(SynthBank.info("violin"))))
    }

    /** Repeated notes are different takes, and a tied note does not start again. */
    @Test fun repeatedNotesDifferAndTiedNotesConnect() {
        val beat = Lab.sec(0.5)
        val x = Lab.render(Lab.piece("upright_bass", (0..3).map { NoteEvent(Role.BASS, it * beat, 15000, 40f, 0.7f) }, 2.5))
        // Differences between neighbours, so that the fundamental, which is nearly the same every time, does not hide the rest.
        val parts = (0..3).map { n -> FloatArray(8000) { val k = (n * beat * 2).toInt() + it; x[k + 4] - 2 * x[k + 2] + x[k] } }
        for (a in 0..3) for (b in 0 until a) {
            var ab = 0.0; var aa = 1e-9; var bb = 1e-9
            for (i in parts[a].indices) { ab += parts[a][i] * parts[b][i]; aa += parts[a][i] * parts[a][i]; bb += parts[b][i] * parts[b][i] }
            val r = ab / Math.sqrt(aa * bb); assertTrue("note $a and $b are the same recording: $r", r < 0.98)
        }
        fun dip(art: Articulation): Double {
            val y = Lab.render(Lab.piece("violin", listOf(NoteEvent(Role.LEAD, 0, 44100, 69f, 0.7f), NoteEvent(Role.LEAD, 44100, 44100, 71f, 0.7f, art)), 2.4))
            fun level(i: Int): Double { var s = 0.0; for (k in i * 2 until (i + 1024) * 2) s += y[k] * y[k]; return 10 * Math.log10(s / 2048 + 1e-12) }
            return level(30000) - (44100 - 1000..44100 + 6000 step 256).minOf { level(it) }
        }
        assertTrue("tied ${dip(Articulation.LEGATO)}, separate ${dip(Articulation.NORMAL)}", dip(Articulation.LEGATO) < 7)
    }
}
