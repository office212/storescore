package com.storescore.engine.compose.jewish

import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.*

/** Prints tunes as a musician reads them: chords, note names in D, lengths in grid units. For judging by eye, not a test. */
internal object ScoreSheet {
    private val names = arrayOf("D", "Eb", "E", "F", "F#", "G", "G#", "A", "Bb", "B", "C", "C#")
    fun name(sem: Int) = names[Math.floorMod(sem, 12)] + (if (sem < 0) "," else if (sem >= 12) "'" else "")
    fun chord(c: Chord) = names[c.root] + (if (c.minor) "m" else "") + (if (c.seventh) "7" else "")

    fun strain(s: Strain, m: Meter): String {
        val b = StringBuilder("  ${s.letter}  [${s.plan}] cost %.1f".format(s.cost))
        if (s.pickup.isNotEmpty()) b.append("  upbeat ").append(s.pickup.joinToString(" ") { name(it.sem) + it.dur })
        b.append('\n')
        fun bar(i: Int, bar: Bar, tones: List<Tone>) = "    %-9s".format(bar.chords.joinToString("/") { chord(it) }) + tones.filter { it.bar == i }.let { l ->
            val x = StringBuilder(); var at = i * m.units
            for (t in l) { if (t.at > at) x.append("z").append(t.at - at).append(' '); x.append(name(t.sem)).append(t.dur).append(' '); at = t.at + t.dur }
            x.toString()
        }
        for (i in s.bars.indices) b.append(bar(i, s.bars[i], s.tones)).append('\n')
        s.open?.let { b.append("   1.").append(bar(s.bars.size - 1, s.openBar!!, it).drop(4)).append('\n') }
        return b.toString()
    }

    fun piece(p: JewishPiece, tunes: Int = 1): String {
        val b = StringBuilder("== ${p.style.id} seed ${p.request.seed}: ${p.title.en}  ${p.style.rhythm} ${p.style.harmony}\n")
        for (t in p.outline.tunes.take(tunes)) {
            b.append(" tune ${t.index} ${t.genre} ${t.mode} tonic ${t.tonic} compass ${t.compass.low}..${t.compass.high} ${t.form} %.0f bpm  ${t.bars} bars\n".format(t.bpm))
            for (s in p.tune(t).strains.values) b.append(strain(s, t.meter))
        }
        b.append(" " + p.outline.sections.joinToString(" ") { "${p.sections[it.index].label}${if (it.first) "." else ""}(${it.second.name.take(3).lowercase()}${if (it.texture != Texture.FULL) "/" + it.texture.name.lowercase() else ""}${if (it.twist != Twist.NONE) "!" + it.twist else ""})" } + "\n")
        return b.toString()
    }

    fun events(p: Piece, i: Int): String { val q = 60.0 / p.sections[i].bpm; val s0 = p.sections[i].startFrame; return p.events(i).joinToString("\n") { "  %7.3f q %6s len %5.2f  %6.2f v%.2f %s%s".format((it.start - s0) / SAMPLE_RATE.toDouble() / q, it.role, it.frames / SAMPLE_RATE.toDouble() / q, it.pitch, it.velocity, it.articulation.name.lowercase(), if (it.glideFrom.isNaN()) "" else " from ${it.glideFrom}") } }

    @JvmStatic fun main(a: Array<String>) {
        val s = Styles.get(a[0]); val seeds = a[1].split(',').map { it.toLong() }; val sec = a.getOrNull(2)?.toInt() ?: 120
        for (seed in seeds) {
            val p = JewishTradition.compose(s, PieceRequest(s.id, seed, sec)) as JewishPiece
            println(piece(p, a.getOrNull(3)?.toInt() ?: 1))
            a.getOrNull(4)?.split(',')?.forEach { println("section $it"); println(events(p, it.toInt())) }
        }
    }
}
