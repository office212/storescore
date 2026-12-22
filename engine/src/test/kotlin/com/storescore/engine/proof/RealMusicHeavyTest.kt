package com.storescore.engine.proof

import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Fingerprint
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.master.LoudnessMeter
import com.storescore.engine.master.TruePeakMeter
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.TrackPlanner
import com.storescore.engine.session.WeightedStyle
import com.storescore.engine.tools.mastered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.stream.Collectors

/** The promised numbers, measured on real pieces and not on test signals. */
class RealMusicHeavyTest {
    private object Source : PresetSource {
        override fun styles(presetId: String) = Presets.all.first { it.id == presetId }.styles.map { WeightedStyle(it.styleId, it.weight.toFloat()) }
        override val fallbackStyleId: String = Styles.all.first().id
    }

    private fun check(styleId: String, seed: Long, sec: Int): String? {
        val piece = ProceduralComposer.compose(Styles.get(styleId), PieceRequest(styleId, seed, sec))
        val src = mastered(piece); val loud = LoudnessMeter(); val peak = TruePeakMeter()
        val buf = FloatArray(8192); var n = 0L
        while (true) { val k = src.render(buf, 0, 4096); if (k == 0) break; loud.process(buf, 0, k); peak.process(buf, 0, k); n += k }
        val ok = loud.integrated in -14.5..-13.5 && peak.dbtp <= -1.0 && n == sec.toLong() * SAMPLE_RATE
        println("LOUD %-34s %5d s  %.2f LUFS  %.2f dBTP%s".format(styleId, sec, loud.integrated, peak.dbtp, if (ok) "" else "   <-- FAIL"))
        return if (ok) null else "$styleId/$sec: %.2f LUFS %.2f dBTP $n frames".format(loud.integrated, peak.dbtp)
    }

    @Test fun realPiecesHoldLoudnessPeakAndLength() {
        // Every 37th style: about 97, all categories, plus a few longer pieces.
        val jobs = Styles.all.filterIndexed { i, _ -> i % 37 == 5 }.map { Triple(it.id, 7L, 120) } +
            listOf(60, 300, 900, 3600).flatMap { sec -> listOf("bossa-cafe", "cairo-cafe", "nocturne", "singing-bowls").map { Triple(it, sec.toLong(), sec) } }
        val bad = jobs.parallelStream().map { (s, seed, sec) -> check(s, seed, sec) }.collect(Collectors.toList()).filterNotNull()
        assertTrue("${bad.size} of ${jobs.size}: $bad", bad.isEmpty())
    }

    /** Four hours of store mode per preset: no two tracks share a tune, and no tune comes back within a track beyond ordinary form. */
    @Test fun fourHoursOfStoreModeHaveNoRecognisableRepeat() {
        val problems = ArrayList<String>()
        for (preset in Presets.beginner) {
            val plan = TrackPlanner(Source).plan(SessionSource.Endless(PlayItem.Preset("x", preset.id, 99)), Instant.EPOCH, ZoneOffset.UTC)
            val tracks = plan.from(0).takeWhile { it.startFrame < 4L * 3600 * SAMPLE_RATE }.toList()
            assertEquals("seeds", tracks.size, tracks.map { it.request.seed }.toSet().size)
            for ((a, b) in tracks.zipWithNext()) if (a.request.styleId == b.request.styleId) problems += "${preset.id}: ${a.request.styleId} twice in a row"
            val tunes = tracks.map { t ->
                val style = Styles.get(t.request.styleId)
                val tokens = Fingerprint.tokens(ProceduralComposer.compose(style, t.request))
                // Broken-chord tunes share short shapes by nature, so only longer runs count for them.
                Fingerprint.ngrams(tokens, if (style.melody == MelodyId.ARPEGGIO_TUNE) 14 else 10).toSet()
            }
            var worst = 0.0; var pair = ""
            for (i in tunes.indices) for (j in 0 until i) {
                val o = Fingerprint.overlap(tunes[i], tunes[j])
                if (o > worst) { worst = o; pair = "${tracks[i].request.styleId} / ${tracks[j].request.styleId}" }
            }
            println("REPEAT %-20s %2d tracks, %2d styles, largest shared share of 10-note phrases %.3f  %s".format(preset.id, tracks.size, tracks.map { it.request.styleId }.toSet().size, worst, pair))
            if (worst > 0.05) problems += "${preset.id}: $worst $pair"
        }
        assertTrue(problems.toString(), problems.isEmpty())
    }
}
