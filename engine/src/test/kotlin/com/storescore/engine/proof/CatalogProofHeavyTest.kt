package com.storescore.engine.proof

import com.storescore.engine.catalog.ProofFile
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.stream.Collectors
import java.util.stream.IntStream

/**
 * Renders EVERY catalog style from the SAME seed and proves that what comes out is sound, valid and different.
 * With one seed for all, a difference can only come from the style. The number shown in the app is the number proven here.
 *
 * Run with -DwriteProof=true to write the resource the app reads.
 */
class CatalogProofHeavyTest {
    private class Result(val id: String, val hash: String, val ear: EarPrint, val problem: String?)

    @Test fun everyStyleIsAudiblyDistinctAndValid() {
        val styles = Styles.all
        val results = IntStream.range(0, styles.size).parallel().mapToObj { render(styles[it]) }.collect(Collectors.toList())

        val problems = results.mapNotNull { it.problem }
        assertTrue("${problems.size} invalid: ${problems.take(20)}", problems.isEmpty())
        assertEquals("identical audio", styles.size, results.map { it.hash }.toSet().size)

        val nearest = IntStream.range(0, results.size).parallel().mapToObj { i ->
            var best = Float.MAX_VALUE; var at = -1
            for (j in results.indices) if (j != i) { val d = results[i].ear.distance(results[j].ear, best); if (d < best) { best = d; at = j } }
            Triple(best, i, at)
        }.collect(Collectors.toList()).sortedBy { it.first }
        val d = nearest.map { it.first }
        println("PROOF ${styles.size} styles; nearest-neighbour ear distance min %.2f, 1%% %.2f, 10%% %.2f, median %.2f".format(d[0], d[d.size / 100], d[d.size / 10], d[d.size / 2]))
        nearest.take(24).forEach { println("  %.2f  %s ~ %s".format(it.first, results[it.second].id, results[it.third].id)) }
        val tooClose = nearest.filter { it.first < EarPrint.AUDIBLE }
        println("PROOF below threshold: ${tooClose.size}")

        if (System.getProperty("writeProof") == "true" && tooClose.isEmpty()) {
            val proof = ProofFile("1", styles.size, ProofFile.catalogHash, results.associate { it.id to it.hash.take(16) })
            File("src/main/resources/${ProofFile.RESOURCE}").apply { parentFile.mkdirs() }.writeText(ProofFile.encode(proof))
        }
        assertTrue("styles a listener could not tell apart: ${tooClose.take(10).map { results[it.second].id }}", tooClose.isEmpty())
        if (System.getProperty("writeProof") != "true") assertEquals("the shipped proof must be about this catalog", styles.size, ProofFile.provenCount)
    }

    private fun render(style: StyleSpec): Result {
        val piece = ProceduralComposer.compose(style, PieceRequest(style.id, SEED, 60))
        val problems = ArrayList<String>()
        // Where an audition would start: the first section with the tune in it.
        val start = piece.sections.firstOrNull { s -> piece.events(s.index).any { it.role == Role.LEAD } }?.startFrame ?: 0
        val from = minOf(start, piece.totalFrames - SECONDS * SAMPLE_RATE)
        val source = SynthRendererFactory.create(piece, piece.request.mixer, from)
        val pcm = FloatArray(SECONDS * SAMPLE_RATE * 2)
        var done = 0
        while (done < SECONDS * SAMPLE_RATE) { val n = source.render(pcm, done, minOf(4096, SECONDS * SAMPLE_RATE - done)); if (n == 0) break; done += n }
        if (done < SECONDS * SAMPLE_RATE) problems += "ended early"
        if (pcm.any { it.isNaN() || it.isInfinite() }) problems += "NaN"
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = ByteArray(pcm.size * 2)
        for (i in pcm.indices) { val v = (pcm[i].coerceIn(-1f, 1f) * 32767).toInt(); bytes[2 * i] = v.toByte(); bytes[2 * i + 1] = (v shr 8).toByte() }
        val ear = EarPrint.of(pcm)
        if (ear.level < -50) problems += "nearly silent (%.0f dB)".format(ear.level)
        if (piece.totalFrames != 60L * SAMPLE_RATE) problems += "wrong length"
        return Result(style.id, md.digest(bytes).joinToString("") { "%02x".format(it) }, ear, problems.takeIf { it.isNotEmpty() }?.let { "${style.id}: $it" })
    }

    private companion object { const val SEED = 20261222L; const val SECONDS = 20 }
}
