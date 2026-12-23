package com.storescore.engine.proof

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.PieceRequest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * A person listened to version 1.0 and said "this is the level". Whoever changes the composers must know that the notes changed: people keep pieces
 * by their seed. Compares what every part plays, in order, in a sample of styles from every kind of music, with `scores-1.0.txt`.
 *
 * If the change is meant: listen before and after, say it in the release notes, and write the file anew with `./gradlew :engine:test -PwriteScores=true`.
 */
class MusicStaysTest {
    @Test fun theNotesAreThoseOfVersionOne() {
        val sample = Styles.all.groupBy { it.category }.toSortedMap().values.flatMap { l -> l.sortedBy { it.id }.filterIndexed { i, _ -> i % (l.size / 12).coerceAtLeast(1) == 0 } }
        val now = sample.associate { it.id to notes(it.id) }
        val file = File("src/test/resources/scores-1.0.txt")
        if (System.getProperty("writeScores") == "true") file.writeText(now.entries.joinToString("\n", postfix = "\n") { "${it.key} ${it.value}" })
        val then = file.readLines().filter { it.isNotBlank() }.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        val changed = now.filter { then[it.key] != it.value }.keys
        assertTrue("the music of ${changed.size} of ${now.size} styles is not that of 1.0 any more, for example ${changed.take(5)}", changed.isEmpty() && then.size == now.size)
    }

    /** Pitches to a tenth of a semitone, so quarter tones count and the last digit of a computer's sine does not. */
    private fun notes(id: String): String {
        val p = ProceduralComposer.compose(Styles.get(id), PieceRequest(id, 7, 90))
        val text = p.sections.flatMap { p.events(it.index) }.groupBy { it.role }.toSortedMap().entries.joinToString("|") { (role, l) ->
            "$role ${p.parts.firstOrNull { it.role == role }?.instrumentId} " + l.sortedWith(compareBy({ it.start }, { it.pitch })).joinToString(" ") { Math.round(it.pitch * 10).toString() }
        }
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
    }
}
