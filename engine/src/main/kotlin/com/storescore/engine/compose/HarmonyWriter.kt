package com.storescore.engine.compose

import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.Rng

/** Turns the style's grammar into the chords of one section. */
internal object HarmonyWriter {
    fun write(c: SectionContext): HarmonyPlan {
        val raw = ArrayList<Span>()
        val home = homeChord(c)
        val phrases = when (c.world) {
            HarmonicWorld.TRIADIC -> triadic(c)
            HarmonicWorld.MONODIC -> monodic(c)
            HarmonicWorld.STACKED -> stacked(c)
        }
        if (c.introQ > 0) {
            // Extra bars vamp; from four bars up they rock between home and the theme's own next chord.
            val other = phrases.firstOrNull()?.getOrNull(1)?.first() ?: home
            for (b in 0 until c.plan.extraBars) raw.add(Span(b * c.barQ, c.barQ, if (c.plan.extraBars >= 4 && b % 4 >= 2 && b < c.plan.extraBars - 1) other else home))
        }
        for ((p, slots) in phrases.withIndex()) for ((s, chords) in slots.withIndex()) {
            val a = c.slotStart(p, s); val b = c.slotEnd(p, s)
            if (chords.size == 1) raw.add(Span(a, b - a, chords[0]))
            else {
                // Two chords in a slot meet on a strong beat of the metre.
                val mid = if (c.plan.phraseBars == 8) a + c.barQ else if (c.plan.phraseBars == 4) a + c.groove.split else a + Math.max(1.0, Math.floor((b - a) / 2))
                raw.add(Span(a, mid - a, chords[0])); raw.add(Span(mid, b - mid, chords[1]))
            }
        }
        // Repeated harmony is one long chord, not a re-attack; the players decide when to restrike.
        val out = ArrayList<Span>()
        for (s in raw) {
            val l = out.lastOrNull()
            if (l != null && l.chord.sym == s.chord.sym && l.chord.bass == s.chord.bass) out[out.size - 1] = Span(l.start, l.dur + s.dur, l.chord) else out.add(s)
        }
        return HarmonyPlan(out)
    }

    /** The chord of rest, dressed for the style. */
    fun homeChord(c: SectionContext): Chord = when (c.world) {
        HarmonicWorld.MONODIC -> Maqam.dyad(c.plan.scale, 0)
        HarmonicWorld.STACKED -> Maqam.stack(c.plan.scale, 0, 3)
        HarmonicWorld.TRIADIC -> {
            val minor = tonicMinor(c)
            val f = Progressions.family(c.style.harmony)
            val level = f.colourBase + f.colourSpan * c.style.color
            Roman.parse(
                when {
                    c.style.harmony == HarmonyId.BLUES_12 || c.style.harmony == HarmonyId.FUNK_VAMP -> if (minor) "i7" else "I9"
                    level < 0.9 -> if (minor) "i" else "I"
                    c.style.harmony == HarmonyId.JAZZ_FUNCTIONAL -> if (minor) "i6" else "I6"
                    level < 1.5 -> if (minor) "i7" else if (moodOf(c.plan.scale) == Mood.MAJOR || moodOf(c.plan.scale) == Mood.LYDIAN) "IM7" else "I"
                    else -> if (minor) "i9" else if (moodOf(c.plan.scale) == Mood.MAJOR || moodOf(c.plan.scale) == Mood.LYDIAN) "IM9" else "Ia9"
                },
            )
        }
    }

    private fun tonicMinor(c: SectionContext): Boolean = when (moodOf(c.plan.scale)) {
        Mood.MINOR, Mood.DORIAN, Mood.PHRYGIAN, Mood.UKRAINIAN, Mood.MAGEN -> true
        Mood.BLUES -> c.style.harmony == HarmonyId.POP_MINOR
        Mood.MAJOR, Mood.LYDIAN, Mood.MIXOLYDIAN, Mood.FREYGISH, Mood.ADONAI -> false
    }

    private enum class Job { OPEN, HALF, CLOSE, BRIDGE }

    private fun jobs(c: SectionContext): List<Job> {
        val n = c.plan.phrases
        if (c.plan.kind == Kind.ENDING) return List(n) { if (it == n - 1) Job.HALF else if (it == 0) Job.OPEN else Job.BRIDGE }
        if (c.plan.kind == Kind.INTRO) return List(n) { if (it == n - 1) Job.HALF else Job.OPEN }
        val contrast = c.plan.theme != 'A'
        return List(n) { p ->
            when {
                p == n - 1 -> if (contrast && c.plan.theme == 'B' && !c.plan.lastOfMovement) Job.HALF else Job.CLOSE
                p == 0 -> if (contrast) Job.BRIDGE else Job.OPEN
                p == 1 -> Job.HALF
                else -> Job.BRIDGE
            }
        }
    }

    private fun triadic(c: SectionContext): List<List<List<Chord>>> {
        val style = c.style
        val theme = c.themeRng("harmony")
        val fresh = c.rng("harmony")
        val f = Progressions.family(style.harmony)
        val mood = moodOf(c.plan.scale)
        val minor = tonicMinor(c)
        val jobs = jobs(c)
        val texts: List<String>
        if (style.harmony == HarmonyId.BLUES_12) {
            val n = jobs.size
            val third = when { n % 3 == 0 -> { p: Int -> p % 3 }; n == 1 -> { _: Int -> if (c.plan.kind == Kind.INTRO) 0 else 2 }; n == 2 -> { p: Int -> if (p == 0) 0 else 2 }; else -> { p: Int -> if (p == n - 1) 2 else p % 2 } }
            texts = List(n) { p -> Progressions.blues(minor, third(p), fresh, c.plan.final) }
        } else {
            val cells = Progressions.cells(style.harmony, mood)
            if (f.loops && cells.loop.isNotEmpty()) {
                val loop = theme.pick(cells.loop)
                val alt = theme.pick(cells.half)
                val bridge = theme.pick(cells.bridge)
                texts = jobs.mapIndexed { p, j ->
                    when {
                        c.plan.final && p == jobs.size - 1 -> theme.pick(cells.half)
                        c.plan.theme == 'B' || c.plan.theme == 'C' -> if (p % 2 == 0) bridge else alt
                        // The loop stays recognisable; every other time its last slot turns round differently.
                        j == Job.CLOSE || p % 2 == 1 -> loop.split(" ").take(3).joinToString(" ") + " " + (if (fresh.chance(0.5f)) alt else loop).split(" ").last()
                        else -> loop
                    }
                }
            } else {
                // The theme always draws its cells in the same order, so a returning section keeps its harmony.
                val open = theme.pick(cells.open); val half = theme.pick(cells.half); val close = theme.pick(cells.close); val bridge = theme.pick(cells.bridge); val bridge2 = theme.pick(cells.bridge)
                texts = jobs.mapIndexed { p, j -> when (j) { Job.OPEN -> open; Job.HALF -> half; Job.CLOSE -> close; Job.BRIDGE -> if (p % 3 == 0) bridge else bridge2 } }
            }
        }
        val slow = c.plan.phraseBars * c.barQ * c.qSec < 8.5 && style.harmony in setOf(HarmonyId.AMBIENT_FLOAT, HarmonyId.MINIMALIST, HarmonyId.CINEMATIC)
        val out = texts.mapIndexed { p, text ->
            val slots = text.split(" ").map { it.split(".") }.toMutableList()
            if (slow) { slots[1] = listOf(slots[0].last()); slots[3] = listOf(slots[2].last()) }
            // First statement stays plain; colour and later occurrences licence substitutions.
            val licence = 0.12 + 0.4 * style.color + 0.07 * minOf(c.plan.occurrence, 5)
            if (style.harmony != HarmonyId.BLUES_12 || style.color > 0.4f) for (s in 0..3) slots[s] = substitute(slots, s, p, c, f, mood, minor, licence, fresh)
            // A turnaround that wanders on (say V7/ii) is no way to end a piece: the last bar must lean on home.
            if (c.plan.final && p == texts.size - 1 && slots[3].last().contains('/')) slots[3] = listOf(if (minor) "iih7" else "ii7", "V7")
            slots.map { sl -> sl.map { enrich(it, f, c, fresh) } }
        }.toMutableList()
        pivot(c, out)
        return out
    }

    /** Before a key change the last half slot already belongs to the new key: its dominant. */
    private fun pivot(c: SectionContext, out: MutableList<List<List<Chord>>>) {
        val nt = c.plan.nextTonic ?: return
        if (c.plan.nextScale?.hasQuarterTones != false) return
        val rel = mod(Math.round((nt - c.plan.tonic) * 100).toInt(), 1200)
        if (rel == 0 || out.isEmpty()) return
        val last = out.last().toMutableList()
        val v = Chord("pivotV", mod(rel + 700, 1200), intArrayOf(0, 400, 700, 1000))
        last[3] = listOf(last[3].first(), v)
        out[out.size - 1] = last
    }

    private fun substitute(slots: List<List<String>>, s: Int, p: Int, c: SectionContext, f: Family, mood: Mood, minor: Boolean, licence: Double, rng: Rng): List<String> {
        val here = slots[s]
        val modal = mood != Mood.MAJOR && mood != Mood.MINOR
        val roll = rng.nextDouble()
        if (roll > licence || modal || (s == 3 && p == c.plan.phrases - 1)) return here
        val x = here.last()
        val next = if (s < 3) slots[s + 1][0] else ""
        val seventh = f.colourBase + f.colourSpan * c.style.color > 0.6
        val options = ArrayList<List<String>>()
        if (Sub.TWO_FIVE in f.subs && here.size == 1 && x == "V7") options.add(listOf(if (minor) "iih7" else "ii7", "V7"))
        if (Sub.TRITONE in f.subs && c.style.color > 0.45f && x.startsWith("V") && !x.contains("/") && !x.startsWith("VI") && next.startsWith("I")) options.add(here.dropLast(1) + "bII7")
        if (Sub.APPLIED in f.subs && here.size == 1) {
            val target = next.takeWhile { it != '^' && it != '/' }.trimEnd('7', '9', 'M', 'h', 'b', '6')
            if (target in setOf("ii", "vi", "iii", "iv", "V", "bIII", "bVI") && !x.contains("/") && !x.startsWith("V")) options.add(listOf(x, "V7/$target"))
        }
        if (Sub.BORROWED in f.subs && !minor && here.size == 1 && x.startsWith("IV") && next.startsWith("I") && !next.startsWith("IV")) options.add(listOf(x, if (seventh) "iv6" else "iv"))
        if (Sub.PASSING_DIM in f.subs && !minor && here.size == 1 && (x == "I" || x == "IM7") && next.startsWith("ii") && !next.startsWith("iii")) options.add(listOf(x, "#io7"))
        if (Sub.INVERSIONS in f.subs && here.size == 1 && x in setOf("I", "V", "i", "IV", "vi") && !x.contains("^") && s > 0) options.add(listOf("$x^3"))
        if (Sub.RELATIVE in f.subs && here.size == 1 && s in 1..2) when (x) { "I" -> options.add(listOf("vi")); "IV" -> options.add(listOf("ii")); "i" -> options.add(listOf("bIII")); "iv" -> options.add(listOf("bVI")) }
        if (Sub.SUS in f.subs && here.size == 1 && x == "V") options.add(listOf("Vs4", "V"))
        return if (options.isEmpty()) here else rng.pick(options)
    }

    /** Adds sevenths and ninths that belong to the key, up to the colour the style asks for. */
    private fun enrich(sym: String, f: Family, c: SectionContext, rng: Rng): Chord {
        val ch = Roman.parse(sym)
        val level = f.colourBase + f.colourSpan * c.style.color + (rng.nextDouble() - 0.5) * 0.3
        val tones = ch.tones.toMutableList()
        val sus = ch.third == null || 600 in tones || 800 in tones
        var changed = false
        if (level > 0.75 && ch.seventh == null && !sus && tones.size == 3) {
            val natural = if (c.mode.inScale(mod(ch.root + 1100, 1200))) 1100 else 1000
            // A tonic major seventh is a jazz sound; plainer families take the sixth or added ninth.
            if (400 in tones && natural == 1100 && f.colourBase < 0.5 && ch.root == 0) tones.add(200) else tones.add(natural)
            changed = true
        }
        if (level > 1.45 && tones.size == 4 && !sus && 200 !in tones && 100 !in tones && ch.seventh != null) {
            val ninth = mod(ch.root + 200, 1200)
            if (c.mode.inScale(ninth) || ch.dominant) { tones.add(200); changed = true }
        }
        if (level > 2.1 && ch.dominant && tones.size == 5 && 100 !in tones && c.mode.inScale(mod(ch.root + 900, 1200))) { tones[2] = 900; changed = true }
        return if (changed) Chord(ch.sym + "+" + tones.size, ch.root, tones.toIntArray(), ch.bass) else ch
    }

    private fun monodic(c: SectionContext): List<List<List<Chord>>> {
        val theme = c.themeRng("ground"); val fresh = c.rng("ground")
        val nt = c.plan.nextTonic
        val moving = c.style.harmony != HarmonyId.MODAL_DRONE && c.plan.kind != Kind.TAQSIM && c.style.color > 0.08f
        return List(c.plan.phrases) { p ->
            val r = if (p == 0 && c.plan.occurrence % 2 == 0) theme else fresh
            Maqam.ground(c.plan.scale, r, p == 0, p == c.plan.phrases - 1, moving).map { listOf(it) }.let { slots ->
                // The coming drone is heard under the last cadence, so a new maqam opens like a door and not like another track.
                val rel = if (nt == null) 0 else mod(Math.round((nt - c.plan.tonic) * 100).toInt(), 1200)
                if (p != c.plan.phrases - 1 || rel == 0 || !c.mode.inScale(rel)) slots
                else slots.dropLast(1) + listOf(listOf(slots.last().last(), Chord("pivot$rel", rel, Maqam.dyad(c.plan.nextScale ?: c.plan.scale, 0).tones)))
            }
        }
    }

    private fun stacked(c: SectionContext): List<List<List<Chord>>> {
        val theme = c.themeRng("stack")
        val n = c.mode.size
        val dom = c.plan.scale.dominant
        val voices = if (c.style.color > 0.55f) 4 else 3
        val static = c.style.harmony in setOf(HarmonyId.AMBIENT_FLOAT, HarmonyId.MINIMALIST, HarmonyId.JAZZ_MODAL)
        return List(c.plan.phrases) { p ->
            val walk = when {
                p == c.plan.phrases - 1 && !c.plan.final -> theme.pick(listOf(listOf(dom, n - 1, 0, 0), listOf(2, dom, 0, 0), listOf(1, dom, 0, 0)))
                c.plan.final -> listOf(0, 2, dom, n - 1)
                static -> theme.pick(listOf(listOf(0, 0, dom, dom), listOf(0, 0, 2, 2)))
                else -> theme.pick(listOf(listOf(0, 0, dom, n - 1), listOf(0, 2, n - 1, dom), listOf(0, 1, 2, dom), listOf(2, 2, 1, dom)))
            }
            walk.map { listOf(Maqam.stack(c.plan.scale, it, voices)) }
        }
    }
}
