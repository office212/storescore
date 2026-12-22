package com.storescore.engine.compose

import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleSpec

/** What the composer needs to know about an instrument to write for it idiomatically. Matched by keyword so bank additions work too. */
internal class Voice(val lo: Double, val hi: Double, val breathes: Boolean, val decays: Boolean, val tremolo: Boolean)

internal object Ranges {
    private class Row(val key: String, val lo: Int, val hi: Int, val flags: String = "", /** Lowest note the instrument owns, where parts are tempted to go below it. */ val floor: Int = 0)

    // b = needs breath, d = the sound dies away, t = long notes are traditionally sustained by tremolo
    private val rows = listOf(
        // Whole names whose parts would be taken for something else below.
        Row("violin_harmonics", 74, 96), Row("strings_low", 36, 62), Row("strings_high", 62, 84), Row("drone_strings", 36, 62), Row("oud_bass", 36, 60, "dt"), Row("bass_flute", 50, 72, "b"), Row("bass_recorder", 55, 76, "b"),
        Row("ukulele_baritone", 52, 76, "d", 50), Row("guitarron", 36, 60, "d"), Row("granular_cloud", 52, 76, "", 48), Row("womens_choir", 57, 76, "b"), Row("boys_choir", 60, 79, "b"), Row("marimba_bass", 38, 64, "d"), Row("glass_harp", 62, 84, "d"), Row("church_bell", 50, 74, "d"),
        Row("ocarina", 67, 88, "b"), Row("whistling", 69, 88, "b"), Row("euphonium", 43, 64, "b"), Row("shofar", 57, 74, "b"), Row("dizi", 64, 86, "b"), Row("zurna", 60, 81, "b"), Row("didgeridoo", 28, 50, "b"), Row("throat_singing", 38, 57, "b"),
        Row("baglamas", 62, 84, "dt"), Row("gimbri", 31, 55, "d"), Row("ngoni", 48, 72, "d"), Row("tanpura", 38, 62, "d"), Row("deep_808", 28, 50, "d"), Row("timpani", 38, 57, "d"), Row("rototoms", 45, 69, "d"), Row("gong", 38, 62, "d"), Row("wind_chimes", 69, 91, "d"),
        Row("eastern_violin", 57, 79), Row("eastern_strings", 55, 77), Row("strings_pizz", 52, 76, "d"), Row("string", 52, 79),
        Row("violin", 60, 82), Row("viola", 53, 76, "", 48), Row("cello", 43, 67, "", 36), Row("contrabass", 31, 50), Row("harpsichord", 57, 81, "d"), Row("harp", 52, 84, "d"),
        Row("oud", 45, 67, "dt"), Row("qanun", 57, 82, "dt"), Row("buzuq", 52, 76, "dt"), Row("bouzouki", 52, 76, "dt", 48), Row("saz", 50, 74, "dt"),
        Row("santur", 57, 81, "dt"), Row("kemenche", 57, 79), Row("rebab", 55, 74), Row("tanbur", 50, 74, "dt"),
        Row("pan_flute", 62, 84, "b"), Row("flute", 62, 86, "b"), Row("piccolo", 74, 96, "b"), Row("recorder", 67, 86, "b"), Row("whistle", 69, 88, "b"), Row("ocarina", 67, 86, "b"),
        Row("bass_clarinet", 41, 62, "b"), Row("clarinet", 55, 79, "b"), Row("oboe", 60, 81, "b"), Row("english_horn", 53, 74, "b"), Row("bassoon", 41, 62, "b"),
        Row("ney", 57, 76, "b"), Row("soprano_sax", 60, 82, "b"), Row("tenor_sax", 50, 72, "b"), Row("alto_sax", 55, 78, "b"), Row("bari", 41, 60, "b"), Row("sax", 55, 77, "b"),
        Row("duduk", 55, 72, "b"), Row("shakuhachi", 60, 79, "b"), Row("trumpet", 57, 77, "b"), Row("flugel", 55, 74, "b"), Row("horn", 46, 67, "b"),
        Row("trombone", 43, 64, "b"), Row("tuba", 29, 50, "b"), Row("brass", 48, 72, "b"), Row("harmonica", 60, 82, "b"), Row("melodica", 57, 79, "b"),
        Row("mandolin", 57, 81, "dt", 55), Row("banjo", 52, 76, "d", 48), Row("ukulele", 60, 79, "d", 60), Row("guitar", 52, 76, "d"), Row("clean_electric", 52, 76, "d"),
        Row("bass", 28, 50), Row("music_box", 69, 91, "d", 60), Row("celesta", 65, 87, "d", 60), Row("glock", 72, 95, "d", 72), Row("xylo", 67, 91, "d"),
        Row("vibra", 57, 83, "d"), Row("marimba", 52, 79, "d"), Row("kalimba", 60, 84, "d", 53), Row("tubular", 60, 77, "d"), Row("bowl", 50, 74, "d"), Row("handpan", 50, 72, "d", 45),
        Row("steel_pan", 60, 81, "d"), Row("bell", 65, 88, "d"),
        Row("rhodes", 57, 81, "d"), Row("wurli", 57, 79, "d"), Row("clavinet", 52, 76, "d"), Row("organ", 55, 79), Row("accordion", 57, 81), Row("piano", 60, 84, "d"),
        Row("koto", 52, 76, "d"), Row("sitar", 52, 74, "d"), Row("kora", 52, 79, "d"), Row("erhu", 62, 81), Row("pluck", 60, 82, "d"),
        Row("mens_choir", 43, 62, "b"), Row("choir", 55, 74, "b"), Row("voice", 55, 74, "b"), Row("lead", 60, 81), Row("pad", 52, 76, "", 48), Row("drone", 36, 60),
    )
    private val fallback = Row("", 57, 79)

    fun voice(id: String): Voice {
        val r = rows.firstOrNull { id.contains(it.key) } ?: fallback
        return Voice(r.lo.toDouble(), r.hi.toDouble(), 'b' in r.flags, 'd' in r.flags, 't' in r.flags)
    }

    /** Brings a stray low note up into the instrument. */
    fun playable(id: String, pitch: Double): Double {
        val floor = rows.firstOrNull { id.contains(it.key) }?.floor ?: 0
        var p = pitch
        while (p < floor - 0.01) p += 12
        return p
    }

    /** Register of a role once every part has to share the space: harmony stays under the tune, bass stays under harmony. */
    fun forRole(style: StyleSpec, role: Role): Voice {
        val v = voice(style.instruments[role] ?: return fallback.let { Voice(it.lo.toDouble(), it.hi.toDouble(), false, false, false) })
        val lead = style.instruments[Role.LEAD]?.let { voice(it) }
        fun clamp(lo: Double, hi: Double): Voice {
            var a = maxOf(lo, minOf(v.lo, v.hi - 17)); var b = minOf(hi, v.hi)
            if (b - a < 16) b = minOf(v.hi, a + 16)
            if (b - a < 16) { a = maxOf(v.lo - 5, b - 16); b = maxOf(b, a + 16) }
            return Voice(a, b, v.breathes, v.decays, v.tremolo)
        }
        return when (role) {
            Role.LEAD -> v
            Role.COUNTER -> {
                val top = if (lead != null) minOf(v.hi, maxOf(lead.hi - 5, v.lo + 14)) else v.hi
                Voice(v.lo, top, v.breathes, v.decays, v.tremolo)
            }
            Role.CHORDS -> if (v.lo >= 64) Voice(v.lo - 4, v.lo + 15, v.breathes, v.decays, v.tremolo) else clamp(49.0, 71.0)
            Role.ARP -> if (v.lo >= 64) Voice(v.lo - 2, v.lo + 19, v.breathes, v.decays, v.tremolo) else clamp(52.0, 79.0)
            Role.PAD -> clamp(48.0, 74.0)
            Role.BASS -> when {
                v.lo < 36 -> Voice(28.0, 47.0, v.breathes, v.decays, v.tremolo)
                v.lo > 50 -> Voice(36.0, 53.0, v.breathes, v.decays, v.tremolo)
                else -> Voice(36.0, 55.0, v.breathes, v.decays, v.tremolo)
            }
            else -> v
        }
    }
}
