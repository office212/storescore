package com.storescore.engine.compose.western

import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.HarmonyId.*
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.RhythmId.*
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleSpec
import kotlin.math.abs

/** The rhythmic language a tune speaks. */
internal enum class Speech { LYRIC, BOSSA, SWING, FOLK, CLASSIC, BAROQUE, PLAY, LAID, DANCE, FUNK, LATIN, ISLAND, REEL, BLUES, AMBIENT, MINIMAL }

/** One rhythmic idea over a unit. Onsets and lengths in steps of the clock; a rest is simply a gap. */
internal class Cell(val on: IntArray, val len: IntArray, val steps: Int) {
    val size get() = on.size
    val end get() = if (size == 0) 0 else on.last() + len.last()
}

/**
 * Rhythms by genre. x strikes, - holds, a dot rests. Sixteen steps are two quick bars or one slow bar of four; twelve steps are two bars of three
 * or of six-eight. Written by hand from each genre's common practice: where it anticipates, where it waits, where it runs.
 */
internal object Cells {
    fun parse(s: String): Cell {
        val on = ArrayList<Int>(); val len = ArrayList<Int>()
        for ((i, ch) in s.withIndex()) when (ch) { 'x' -> { on.add(i); len.add(1) }; '-' -> if (len.isNotEmpty() && on.last() + len.last() == i) len[len.size - 1]++ }
        return Cell(on.toIntArray(), len.toIntArray(), s.length)
    }

    private fun p(vararg s: String) = s.map(::parse)

    /** [head] states an idea, [run] answers or drives on, [half] stops on a question, [full] comes to rest. */
    class Pool(val head: List<Cell>, val run: List<Cell>, val half: List<Cell>, val full: List<Cell>)

    private val lyric = Pool(
        p("x-----x-x---x---", "x-------x-x-x-x-", "x---x-x-x-------", "x-----xxx-------", "x-x-x---x-------", "..x-x-x-x-------", "x--x--x-x-------", "x---x---x-----x-", "x---------x-x-x-", "x-----x-x-----x-", "x-x-x-x-x---x---", "....x-x-x---x---", "x---x-----x-x---", "x-----x-x-x-x---"),
        p("x-x-x-x-x---x---", "x---x-x-x-x-x---", "x-x-x---x-x-x---", "x-----x-x-x-x-x-", "x-xxx-x-x---x---", "x---x---x-x-x-x-", "x--xx-x-x---x---", "x-x-x-xxx---x---"),
        p("x-x-x-x-x-------", "x---x---x-------", "x-----x-x-------", "x---x-x-x-----..", "x-x-x---x-----..", "x-------x-------"),
        p("x-x-x---x-------", "x---x---x-------", "x-----x-x-------", "x-x-x-x-x-------", "x---x-x-x-------", "x--xx---x-------"),
    )
    private val bossa = Pool(
        p("x--x-x-x--------", "x--x--x--x------", "..x-x--x--------", "x-x--x-x-x------", "x-----xx-x------", ".x-x-x-x--------", "x--x--x-x--x----", "....x-xx-x------", "x------xx--x----", "x-xx-x-x--------", "..xx-x-x--x-----", "x--x---x-x-x----", "x---x-xx--------", "..x--x-x--x-----"),
        p("x-xx-xx-x-xx----", "x--x-x-x-x-x----", ".x-x-x-x-x-x----", "x-x-x-xx-x-x----", "x-xx-x-xx-x-x---", "..x-x-xx-x-x----", "x--x-xx--x-x----"),
        p("x-x-x-xx--------", "x--x--x-x-------", "..x-x-xx--------", "x--x-x-x--------", ".x-x-x-x--------"),
        p("x-x-x-xx--------", "x--x-x-x--------", "x-x--x-x--------", "x--x--x-x-------", "..x-x--x--------"),
    )
    private val ballad = Pool(
        p("x--xx-x-x-------", "..x-x-x-x--x----", "x-----x-x-x-x---", "x--x--x-x-------", ".xx-x-x-x-------", "x-x-xxx-x-------", "x-----xxx---x---", "..xxx-x-x---x---", "x--xx---....x-x-", "x---..x-xx-x----", "x-xx--x-x-----..", "x--x-xx-x-------"),
        p("x-xxx-x-x-x-x---", "..x-xxx-x-xxx---", "x--xx-xxx-x-x---", ".xxxx-x-x--xx---", "x-x-x-xxx---x-x-"),
        p("x--xx-x-x-----..", "..x-x-x-x-----..", "x-x-xxx-x-----..", "x-----x-x-----..", "x--x-xx-x-----.."),
        p("x--xx-x-x-----..", "x-x-x--xx-----..", "..xxx-x-x-----..", "x-----x-x-----..", "x-x-xxx-x-----.."),
    )
    private val swing = Pool(
        p("x--x----..x-x-x-", "..xxx-xx-x......", "x-x-xx-x--......", ".x-x-x-x--......", "x--x-x-x--......", "x---x-xx-x......", "x-xx-xx---......", "..x-x-xx--......", "x-xxx-xx-x-x....", "....x-xx-x......", ".xx-x--x-x......", "x---x-x-x--x....", "x--xx-x-x--.....", "x-x-x--x-x-x----"),
        p("x-xxx-xxx-x-....", "..xxxxxxx-x.....", ".xxxxxx-x--x....", "x-xxxxxxx--x....", "x-x-xxxxx-x.....", ".xxxx-xxx-x-....", "x--xx-xxx--x...."),
        p("x-xxx-x-x-----..", "..xxx-xxx-----..", "x-x-xx-xx-----..", "x--x-x-xx-----..", ".x-x-xxxx-----.."),
        p("x-xxx-x-x-----..", "x--xx-xxx-----..", "..xxx-x-x-----..", "x-x-x--xx-----..", ".xx-x-xxx-----..", "x--x-x-xx-----.."),
    )
    private val blues = Pool(
        p("..x-x-xxx-......", "x-xxx-x---......", ".xxxx-x---......", "x--xx-x-x-......", "..xxx-xx--......", "x-x-xx-x--......", "....x-xxx-x-....", "x--x-xx-x---....", ".x-x-xx---......"),
        p("..x-x-xxx-x-x-..", "x-xxx-xxx-x-....", ".xxxx-xxx-x-....", "x--xx-xxx-......"),
        p("x-xxx-x-x-----..", "..xxx-xxx-----..", "x--xx-x-x---...."),
        p("x-xxx-x-x-----..", "x-x-xxx-x-----..", "x--xx-xxx-----.."),
    )
    private val folk = Pool(
        p("x-x-x-x-x---x---", "x---x-x-x---x---", "x-xxx-x-x---x---", "x---x---x-x-x---", "x--xx---x--xx---", "x-x-x---x-x-x---", "x---x-x-x-x-x---", "x-x-x-x-x-x-x---", "x-----x-x---x---", "x--xx-x-x-------"),
        p("x-x-x-x-x-x-x---", "x-xxx-x-x-x-x---", "x-x-x-x-x-xxx---", "x-x-x---x-x-x-x-", "x--xx-x-x-x-x---"),
        p("x-x-x-x-x-----..", "x---x-x-x-----..", "x-xxx-x-x-----..", "x---x---x-----.."),
        p("x-x-x-x-x-----..", "x---x---x-----..", "x-xxx-x-x-----..", "x-x-x---x-----.."),
    )
    private val classic = Pool(
        p("x---x---x-x-x-x-", "x-----x-x---....", "x---x---x---....", "x-----x-x---x---", "x--xx---x--xx---", "x---x-x-x---x---", "x-x-x-x-x---x---", "x-------x---x---", "x---x---x-----x-", "x-----xxx---....", "x---xxx-x---....", "x---xxxxx---x---"),
        p("x-x-x-x-x-x-x-x-", "x-xxx-x-x-xxx-x-", "x---x-x-x-x-x-x-", "x-x-x-x-x---x---", "xxxxx-x-xxxxx-x-", "x-----x-x-x-x-x-"),
        p("x---x---x---....", "x-x-x-x-x---....", "x---x-x-x---....", "x-----x-x-----..", "x-------x-----.."),
        p("x---x---x-----..", "x-x-x-x-x-----..", "x-xxx---x-----..", "x-----x-x-----..", "x---x-x-x-----.."),
    )
    private val baroque = Pool(
        p("x-xxx-x-x-x-x-x-", "x---x-xxx-x-x-x-", "x-x-x-xxx-x-x---", "x---xxxxx-x-x-x-", "x-xxx-xxx-x-x-x-", "x---x-x-x-xxx-x-", "..x-x-x-x-xxx-x-"),
        p("x-xxx-xxx-xxx-x-", "xxxxx-x-xxxxx-x-", "x-x-x-x-x-x-x-x-", "x-xxxxxxx-xxx-x-", "x-x-xxxxx-x-xxxx", "xxxxxxxxx-x-x-x-"),
        p("x-x-x-xxx---....", "x-xxx-x-x---....", "x---x---x---...."),
        p("x-x-x--xx-----..", "x-xxx--xx-----..", "x---x--xx-----.."),
    )
    private val play = Pool(
        p("x-x-x---x-x-x---", "x---x---x-x-x---", "x-x-x-x-x---....", "x-xxx-x-x-x-x---", "x---x-x-x-x-x---", "x-x-x-x-x-x-x---", "x-..x-..x-x-x---", "x-xxx---x-xxx---", "x--xx-x-x---....", "..x-x-x-x---x---"),
        p("x-x-x-x-x-x-x-x-", "x-xxx-x-x-xxx-x-", "x-x-x-xxx-x-x---", "x-x-x---x-x-x-x-"),
        p("x-x-x-x-x---....", "x---x---x---....", "x-xxx-x-x---...."),
        p("x-x-x-x-x---....", "x-xxx-x-x---....", "x-x-x---x---....", "x---x-x-x---...."),
    )
    private val laid = Pool(
        p("..x--x--x-------", "x--x----....x-x-", "......x-x--x----", "..x-x-x---......", "x--x--x---......", "....x--xx-------", "x--x-x----......", "..x-x--x--......", "x-----x-x--.....", ".x-x--x---......", "x-xx--x---......", "....x-x-x--x--..", "x--x--x--x------"),
        p("..x-x-x-x--x----", "x--x-x--x-x-----", "..xx--x-x--x----", "x-x-x--x--x-----", "....x-xxx-x-----"),
        p("..x-x---x-------", "x--x--x-x-------", "....x-x-x-------", "x--x----x-------"),
        p("..x-x---x-------", "x--x--x-x-------", "x--x----x-------", "....x--xx-------"),
    )
    private val dance = Pool(
        p("x--x--x---x-x---", "x--x--x-x--x--x-", "..x--x----x--x--", "x-x--x--x-------", "x--x--x---......", "x-xx-x-x--......", "..x-x-xx-x------", "x--x-x--x--x-x--", "x-----x---x-x---", "x-x-x--x--x-----", ".xx-xx-x--......"),
        p("x--x--x-x--x--x-", "x-xx-xx-x-xx-x--", "x--x-x-xx--x-x--", "x-x-x--x--x-x---", "..x-x-xx-x-x----"),
        p("x--x--x-x-------", "x-x--x--x-------", "x--x-x-xx-------"),
        p("x--x--x-x-------", "x-x--x--x-------", "..x-x-x-x-------", "x--x-x-xx-------"),
    )
    private val funk = Pool(
        p("x-x..x.x--......", "x..x..x-x-......", "..x-x.xx-x......", "x-xx.x-x--......", "x..x-x.x..x-....", ".x-x.xx-x-......", "x---..x-xx-x....", "x.xx-x-x-x......", "..x-x-xx--......", "x--x--xx-x-x----"),
        p("x-xx.xx-x.xx-x..", "x..x-x.xx-x-x...", ".xx-xx-x-xx-x...", "x-x-xx-xx-x-x-.."),
        p("x-x-xx-xx-----..", "x..x-x-xx-----..", "..x-xx-xx-----.."),
        p("x-x-xx-xx-----..", "x..x-x-xx-----..", "x-xx.x-xx-----..", "..x-x-xxx-----.."),
    )
    private val latin = Pool(
        p("x--x--x---x-x---", "..x-x---x--x--x-", "x--x-xx-x-......", "..x-x-xx-x......", "x-xx-xx---......", "x--x--x-x-xx----", "..xx-xx-x---....", "x--x--x---......", ".x-xx-x-x--x----", "x-x--x-x--x-x---"),
        p("x--x--x-x-xx-x--", "x-xx-xx-x-x-x---", "..x-x-xxx--x--x-", "x--x-xx--x-xx---"),
        p("x--x--x-x-----..", "x-xx-xx-x-----..", "..x-x-xxx-----.."),
        p("x--x--x-x-----..", "x-xx-xx-x-----..", "..x-x-xxx-----..", "x--x-xx-x-----.."),
    )
    private val island = Pool(
        p("..x-x-x-x---....", "x-x-x---..x-x---", "x---x-x-x---....", "..x-x---x-x-....", "x--xx-x-x---....", "....x-x-x-x-....", "x-x---x-x---....", "x-x-x-x---......"),
        p("..x-x-x-x-x-x---", "x-x-x-x-x-x-....", "x--xx-x-x-x-x---"),
        p("..x-x-x-x-----..", "x-x-x---x-----..", "x---x-x-x-----.."),
        p("..x-x-x-x-----..", "x-x-x---x-----..", "x--xx-x-x-----.."),
    )
    private val reel = Pool(
        p("x-xxx-xxx-x-x-x-", "x-x-x-xxx-x-x---", "x-xxx-xxxxx-x---", "x---x-x-x-xxx---", "x-x-x-x-x-xxx-x-", "xxx-x-x-xxx-x---"),
        p("x-xxx-xxx-xxx-x-", "xxxxx-x-x-xxx-x-", "x-x-x-xxx-xxx-x-", "x-xxxxxxx-x-x-x-"),
        p("x-xxx-xxx---x---", "x-x-x-x-x---x---", "xxxxx-x-x---x---"),
        p("x-xxx-x-x---x---", "xxxxx-x-x-----..", "x-x-x-x-x-----.."),
    )
    private val ambient = Pool(
        p("x---------------", "x-------x-------", "....x-----------", "x-----x---------", "x-----------x---", "....x---x-------", "x---x-----------"),
        p("x-------x-------", "x-----x-----x---", "x---x---x-------", "....x---x-------"),
        p("x---------------", "x-------x-------"), p("x---------------", "x-------x-------", "x---x-----------"),
    )
    private val minimal = Pool(
        p("x-x-x-x-x-x-x-x-", "x-xx-xx-x-xx-xx-", "x--x--x--x--x-x-", "x-xxx-x-x-xxx-x-", "x-x-xx-xx-x-xx-x", "xx-xx-xxxx-xx-xx"),
        p("x-x-x-x-x-x-x-x-", "x-xx-xx-x-xx-x--", "x--x--x-x--x--x-"),
        p("x-x-x-x-x-------", "x--x--x-x-------"), p("x-x-x-x-x-------", "x--x--x-x-------", "x-xx-x--x-------"),
    )

    // Three-four, two bars of eighths.
    private val waltz = Pool(
        p("x---x-x-----", "x---x-x---x-", "x-x-x-x-----", "x-----x-x-x-", "x-----x-----", "x---x-x-x-x-", "x-x-x-x---x-", "x--xx-x-----", "x---x-x---..", "..x-x-x-----", "x---xxx-----", "x-x---x-x---"),
        p("x-x-x-x-x-x-", "x---x-x-x-x-", "x-x-x-x---x-", "x-xxx-x-x-x-", "x--xx-x--xx-"),
        p("x---x-x---..", "x-x-x-x---..", "x-----x---..", "x-x---x---.."),
        p("x---x-x---..", "x-x-x-x---..", "x-----x---..", "x--xx-x---.."),
    )
    private val waltzSwing = Pool(
        p("x--x--x-----", "x---x-x--x--", "..x-xxx-x...", "x--x-xx-----", ".x-x-x-x--..", "x-x-xx-x--..", "x---x--x-x..", "..xxx-x---.."),
        p("x-xxx-xxx-x.", ".xxxxxx-x...", "x-x-xxx-x-x.", "x--xx-xxx-.."),
        p("x-x-x-x---..", "..xxx-x---..", "x--x-xx---.."), p("x-xxx-x---..", "x--x-xx---..", "x---x-x---.."),
    )
    private val waltzRun = Pool(
        p("x-xxx-x-x-x-", "x---xxx-x-x-", "x-x-x-xxx-x-", "xxxxx-x-x-x-", "x-x-xxx-x-x-"),
        p("x-xxx-xxx-x-", "xxxxx-xxxxx-", "x-x-x-x-x-x-", "x-xxxxx-xxx-"),
        p("x-x-x-x---..", "x-xxx-x---.."), p("x-x--xx---..", "x-xxx-x---..", "x---xxx---.."),
    )
    private val waltzStill = Pool(p("x-----------", "x-----x-----", "x---x-------", "....x-------"), p("x---x-x-----", "x-----x---x-"), p("x-----------", "x-----x-----"), p("x-----------", "x-----x-----"))

    // Six-eight, two bars of eighths (or four quick bars of three).
    private val lilt = Pool(
        p("x--x-xx-----", "x-xx--x-----", "x-xx-xx-----", "x-----x-xx--", "x--x-xx--x--", "x-xx-xx--x-x", "x--x--x-----", "x----xx--x--", "..xx-xx-----", "x-xxxxx-----", "x-----x--x-x"),
        p("x-xx-xx-xx--", "x-xxxxx--x--", "x-xx-xx-xx-x", "xxxx-xx--x--", "x--x-xx-xx-x"),
        p("x--x--x---..", "x-xx-xx---..", "x-xx--x---..", "x--x-xx---.."), p("x-xx-xx---..", "x--x-xx---..", "x--x--x---..", "x-xxxxx---.."),
    )
    private val jig = Pool(
        p("x-xx-xxxxx-x", "xxxxxxx-xx--", "x-xxxxx-xx-x", "xxxx-xx-xx-x", "x-xx-xx-xx--", "xxxx-xxxxx--"),
        p("xxxxxxxxxxxx", "x-xxxxxxxx-x", "xxxx-xxxxx-x", "xxxxxxx-xx-x"),
        p("xxxxxxx--x--", "x-xxxxx--x--"), p("xxxxxxx--x--", "x-xx-xx--x--", "x-xxxxx-----"),
    )
    private val liltStill = Pool(p("x-----------", "x-----x-----", "x--x--------", "...x--------"), p("x-----x--x--", "x--x--x-----"), p("x-----------", "x-----x-----"), p("x-----------", "x-----x-----"))
    private val liltBlues = Pool(
        p("..xx-xx---..", "x-xx-x----..", ".xxx-xx---..", "...x-xxx-x..", "x--x-xx-x-..", "x-xxxx----.."),
        p("..xx-xxx-xx-", "x-xxxxx-xx..", ".xxxxxx-x-.."), p("x-xx-xx---..", "..xx-xx---.."), p("x-xx-xx---..", ".xxx-xx---.."),
    )

    fun speech(style: StyleSpec): Speech {
        val h = style.harmony
        when (style.melody) {
            MelodyId.AMBIENT_TONES -> return Speech.AMBIENT
            MelodyId.MINIMAL_CELLS -> return Speech.MINIMAL
            MelodyId.BAROQUE_SPIN -> return Speech.BAROQUE
            MelodyId.BLUES_LICKS -> return Speech.BLUES
            MelodyId.CLASSICAL_PERIOD -> if (style.rhythm in setOf(NONE, NONE_3, RUBATO, MARCH, WALTZ, SLOW_6_8, SOFT_BACKBEAT)) return Speech.CLASSIC
            MelodyId.CHANT -> return Speech.LYRIC
            else -> {}
        }
        val byRhythm = when (style.rhythm) {
            RhythmId.BOSSA, RUMBA_BOLERO -> Speech.BOSSA
            SAMBA, CHA_CHA, SON_CLAVE, TANGO, RUMBA_FLAMENCA -> Speech.LATIN
            SWING, SWING_BALLAD, JAZZ_WALTZ -> if (style.rhythm == SWING_BALLAD && style.melody == MelodyId.LYRICAL) Speech.LYRIC else Speech.SWING
            SHUFFLE -> Speech.SWING
            // A falseta runs between its accents, it does not croon.
            BULERIA -> Speech.LATIN
            LOFI_SWUNG, HIPHOP_CHILL, TRIPHOP, DOWNTEMPO -> Speech.LAID
            HOUSE, DEEP_HOUSE, DISCO, RhythmId.SYNTHWAVE, BREAKBEAT_SOFT -> Speech.DANCE
            FUNK, SOUL, AFROBEAT -> Speech.FUNK
            REGGAE_ONE_DROP, SKA -> Speech.ISLAND
            REEL -> Speech.REEL
            JIG -> if (style.melody == MelodyId.LYRICAL) Speech.LYRIC else Speech.REEL
            MARCH, POLKA, FOLK_STOMP, TRAIN, HORA, HASAPIKO, SYRTOS, HASIDIC_DANCE, KLEZMER_SHER, NIGUN_WALK, INDIAN_KEHERWA -> Speech.FOLK
            KIDS_BOUNCE, SLEIGH -> Speech.PLAY
            else -> null
        }
        if (style.melody == MelodyId.PLAYFUL && byRhythm !in setOf(Speech.SWING, Speech.LATIN)) return Speech.PLAY
        if (style.melody == MelodyId.FOLK_DANCE && byRhythm == null) return Speech.FOLK
        return byRhythm ?: when (h) {
            // A lullaby is sung, whatever its chords.
            CLASSICAL_FUNCTIONAL -> if (style.melody == MelodyId.LYRICAL && style.category == com.storescore.engine.model.StyleCategory.KIDS) Speech.LYRIC else Speech.CLASSIC
            BAROQUE_SEQUENCE -> Speech.BAROQUE
            AMBIENT_FLOAT, MODAL_DRONE -> if (style.density < 0.3f) Speech.AMBIENT else Speech.LYRIC
            FOLK_SIMPLE, CELTIC, COUNTRY, ITALIAN, GREEK -> if (style.melody == MelodyId.LYRICAL) Speech.LYRIC else Speech.FOLK
            BLUES_12 -> Speech.BLUES
            LOFI_LOOP -> Speech.LAID
            else -> Speech.LYRIC
        }
    }

    fun pool(clock: Clock, speech: Speech): Pool = when {
        clock.metre == Metre.QUAD -> when (speech) {
            Speech.LYRIC -> if (clock.swung) ballad else lyric; Speech.BOSSA -> bossa; Speech.SWING -> swing; Speech.FOLK -> folk; Speech.CLASSIC -> classic; Speech.BAROQUE -> baroque; Speech.PLAY -> play
            Speech.LAID -> laid; Speech.DANCE -> dance; Speech.FUNK -> funk; Speech.LATIN -> latin; Speech.ISLAND -> island; Speech.REEL -> reel; Speech.BLUES -> blues; Speech.AMBIENT -> ambient; Speech.MINIMAL -> minimal
        }
        clock.metre == Metre.TRIPLE && clock.step < 1 -> when (speech) {
            Speech.SWING, Speech.BLUES, Speech.LAID, Speech.FUNK -> waltzSwing; Speech.BAROQUE, Speech.MINIMAL -> waltzRun; Speech.AMBIENT -> waltzStill; else -> waltz
        }
        clock.metre == Metre.ODD -> odd(clock, speech)
        else -> when (speech) {
            Speech.FOLK, Speech.REEL, Speech.BAROQUE, Speech.MINIMAL, Speech.PLAY -> if (clock.rhythm == JIG || clock.rhythm == TARANTELLA || speech == Speech.BAROQUE || speech == Speech.MINIMAL) jig else lilt
            Speech.AMBIENT -> liltStill; Speech.BLUES, Speech.SWING, Speech.LAID -> liltBlues; else -> lilt
        }
    }

    /** Uneven metres have no stock phrases here; a cell is put together from the ways a dancer fills groups of two and three. */
    private fun odd(clock: Clock, speech: Speech): Pool {
        val groups = List(clock.unitBars) { clock.groove.groups.toList() }.flatten().map { Math.round(it / clock.step).toInt() }
        val calm = speech == Speech.AMBIENT || speech == Speech.LYRIC
        fun fill(g: Int, k: Int): String = when (g) {
            2 -> (if (calm) listOf("x-", "x-", "xx") else listOf("x-", "xx", "x-"))[k % 3]
            3 -> (if (calm) listOf("x--", "x-x", "x--") else listOf("x-x", "xxx", "x--", "xx-"))[k % (if (calm) 3 else 4)]
            4 -> (if (calm) listOf("x---", "x-x-", "x---") else listOf("x-x-", "x-xx", "x---", "xxx-"))[k % (if (calm) 3 else 4)]
            else -> (if (calm) listOf("x-----", "x---x-", "x-x-x-") else listOf("x-x-x-", "x---x-", "x-xxx-", "x-----"))[k % (if (calm) 3 else 4)].padEnd(g, '-').take(g)
        }
        val n = groups.size
        fun cell(vararg k: Int) = parse(groups.indices.joinToString("") { i -> fill(groups[i], k[i % k.size]) })
        fun stop(vararg k: Int) = parse(groups.indices.joinToString("") { i -> if (i < (n + 1) / 2) fill(groups[i], k[i % k.size]) else if (i == (n + 1) / 2) "x" + "-".repeat(groups[i] - 1) else if (i == n - 1) "-".repeat(groups[i] - 1) + "." else "-".repeat(groups[i]) })
        return Pool(listOf(cell(0, 1, 2), cell(1, 0), cell(2, 0, 1), cell(0, 0, 1), cell(1, 2, 0), cell(0, 2)), listOf(cell(1, 1, 0), cell(1, 0, 1), cell(0, 1), cell(1, 3, 0)), listOf(stop(0, 1), stop(1, 0), stop(2, 0)), listOf(stop(0, 0), stop(1, 0), stop(0, 1)))
    }

    /** A cell from [from], near the wanted number of notes, away from [not]. */
    fun pick(from: List<Cell>, want: Double, rng: Rng, not: Cell? = null): Cell {
        val w = FloatArray(from.size) { i -> if (from[i] === not) 0f else (1.0 / (0.6 + (from[i].size - want) * (from[i].size - want) * 0.6)).toFloat() }
        return from[rng.weighted(w)]
    }

    /** Brings a stock rhythm nearer to the wanted number of notes: long notes are split on a good beat, weak ones swallowed by their neighbour. */
    fun toward(c: Cell, want: Double, clock: Clock, rng: Rng): Cell {
        val on = c.on.toMutableList(); val len = c.len.toMutableList()
        repeat(3) {
            if (want - on.size > 1.2) {
                val i = on.indices.filter { len[it] >= 4 && on[it] < c.steps * 3 / 4 }.let { if (it.isEmpty()) return@repeat else rng.pick(it) }
                val cut = if (len[i] % 3 == 0 && len[i] < 8) len[i] / 3 * 2 else len[i] / 2
                on.add(i + 1, on[i] + cut); len.add(i + 1, len[i] - cut); len[i] = cut
            } else if (on.size - want > 1.2 && on.size > 2) {
                val i = (1 until on.size).minByOrNull { clock.strength(on[it] * clock.step) + 0.05 * len[it] + 0.1 * rng.nextDouble() } ?: return@repeat
                if (on[i - 1] + len[i - 1] == on[i]) len[i - 1] += len[i]
                on.removeAt(i); len.removeAt(i)
            }
        }
        return if (on.size == c.size) c else Cell(on.toIntArray(), len.toIntArray(), c.steps)
    }

    /** In six-eight the long note comes first and the short one leans into the next beat; the other way round it limps. */
    fun lilting(c: Cell, clock: Clock): Cell {
        if (clock.metre != Metre.COMPOUND || clock.step != 0.5) return c
        val on = c.on.copyOf(); val len = c.len.copyOf()
        for (i in 1 until on.size) if (on[i] % 3 == 1 && on[i - 1] == on[i] - 1 && len[i - 1] == 1 && len[i] >= 2 && (i == on.size - 1 || on[i + 1] >= on[i] + 2)) { on[i]++; len[i]--; len[i - 1] = 2 }
        return Cell(on, len, c.steps)
    }

    /** A small change to a stock rhythm, so that not two tunes speak in the very same words: split a long note, join two short ones, or lean one forward. */
    fun vary(c: Cell, clock: Clock, speech: Speech, rng: Rng): Cell {
        val on = c.on.toMutableList(); val len = c.len.toMutableList()
        when (rng.nextInt(4)) {
            0 -> { // split a long note in two
                val i = on.indices.filter { len[it] >= 4 && it < on.size - 1 }.let { if (it.isEmpty()) return c else rng.pick(it) }
                val cut = if (speech == Speech.BOSSA || speech == Speech.DANCE || speech == Speech.LATIN) (if (len[i] >= 6 && rng.chance(0.5f)) 3 else len[i] - 1) else len[i] / 2
                on.add(i + 1, on[i] + cut); len.add(i + 1, len[i] - cut); len[i] = cut
            }
            1 -> { // join two
                val i = (1 until on.size).filter { on[it - 1] + len[it - 1] == on[it] && len[it] <= 2 && clock.strength(on[it] * clock.step) < 0.5 }.let { if (it.isEmpty() || on.size <= 4) return c else rng.pick(it) }
                len[i - 1] += len[i]; on.removeAt(i); len.removeAt(i)
            }
            2 -> { // dotted
                val i = (1 until on.size).filter { on[it - 1] + len[it - 1] == on[it] && len[it - 1] == 2 && len[it] == 2 }.let { if (it.isEmpty() || clock.metre != Metre.QUAD) return c else rng.pick(it) }
                on[i] += 1; len[i] -= 1; len[i - 1] += 1
            }
            else -> return c
        }
        return Cell(on.toIntArray(), len.toIntArray(), c.steps)
    }

    fun distance(a: Cell, b: Cell): Int { val x = a.on.toSet(); val y = b.on.toSet(); return (x - y).size + (y - x).size + abs(a.size - b.size) }
}
