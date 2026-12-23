package com.storescore.engine.compose.maqam

import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class Part { FLOURISH, VAMP, TAQSIM, GROOVE_TAQSIM, TUNE, EXCHANGE, SOLO_DRUMS }

/** One section: when, in which maqam and rhythm, what is played and who has it. */
internal class Sec(
    val index: Int, val movement: Int, val part: Part, val label: String, val startSec: Double, val quarters: Double, val qpm: Double,
    val iqa: Iqa, val maqam: Maqamat, /** MIDI pitch of the tonic, in the octave of the oud. */ val tonic: Double, val idea: Idea?, val stations: List<Station>,
    val level: Double, /** Who has the tune: an index into the melody players. */ val leader: Int, /** Everybody together, or one in front. */ val tutti: Boolean,
    val drums: Boolean, val seed: Long, val themeSeed: Long, val last: Boolean, val closesMovement: Boolean, /** Section that follows opens elsewhere: drums lead over. */ val fill: Boolean, val first: Boolean,
) {
    val seconds get() = quarters * 60 / qpm
    val qSec get() = 60 / qpm
}

internal class Plan(val sections: List<Sec>, /** Seconds at which the last stroke falls. */ val close: Double, val form: Form, val maqam: Maqamat)

/**
 * The forms, written as rows of letters from short to long. R is the refrain (taslim, lazima), A B C the verses or khanat along the road of
 * the maqam, K the last khana in a quicker metre, Z the refrain that ends the piece, T a free taqsim, G a taqsim over the rhythm,
 * D a dulab: a short tune everybody knows, which sets the maqam before the soloist opens it; Q soloists and band in turn, P the drummers alone, V the rhythm section before the tune.
 */
internal enum class Form(val en: String, val he: String, rows: String, val manner: Manner, val twice: String, val units: Int, val refrainUnits: Int) {
    SONG("Song", "שיר", "Z RZ RAZ RARZ RARBZ RAARBRZ RAARBRCRZ RAARBBRCRARZ/Z AZ ARZ AARZ AARBZ AARBARZ AARBARCRZ AARBBARCCRARZ/Z RZ RAZ RABZ RABRZ RABRCZ RABRCBRZ RABRCGBRARZ", Manner.SONG, "ABC", 8, 8),
    INTRO_SONG("Song with prelude", "שיר עם פתיחה", "Z RZ RAZ TRAZ DTRARBZ DTRAARBRZ DTRAARBGRCRZ/Z AZ RAZ TARZ TAABZ DTARBARZ DTARBGARCRZ", Manner.SONG, "ABC", 8, 8),
    SAMAI("Samai", "סמאעי", "Z AZ ARBZ ARBRCZ ARBRCRKZ AARBRCRKZ AARBBRCCRKZ TAARBBRCCRKKZ/Z AZ AABZ ARBRCZ ARBRCRKZ TARBRCRKZ TAARBRCGRKZ TAARBBRCGRKKZ", Manner.INSTRUMENTAL, "ABC", 4, 4),
    BASHRAF("Bashraf", "בשרף", "Z AZ ARBZ ARBRCZ ARBRCRBRZ AARBBRCRAZ", Manner.INSTRUMENTAL, "ABC", 8, 4),
    LONGA("Longa", "לונגה", "Z AZ ARBZ AARBBZ AARBBRCZ AARBBRCCRZ AARBBRCCRKRZ/Z AZ AABZ AABRCZ AABBRCRZ AABBRCGRKZ", Manner.INSTRUMENTAL, "ABCK", 8, 8),
    TAHMILA("Tahmila", "תחמילה", "Z RZ RQZ RQRQZ RQQRAZ RQQRARQZ RQQRARQQRBRZ/Z RZ RQZ RAQZ RAQRQZ RAQRBQRZ RAQQRBQQRGRZ", Manner.INSTRUMENTAL, "QA", 8, 4),
    DABKE("Dabke", "דבקה", "Z AZ AAZ AABZ AABBZ AABBAZ AABBCCAZ VAABBAAPCCBBAZ/Z AZ ABZ ABAZ AABGZ AABBGAZ AABBGCCAZ TAABBGCCPAABZ/Z AZ ABZ ABCZ ABCAZ ABACABZ AABBCCABCZ VAABBCCGABCPABCZ", Manner.DANCE, "ABC", 4, 4),
    ENTRANCE("Entrance", "ריקוד כניסה", "Z RZ RAZ RABZ RARBZ VRARBPRZ VRARBGRPCRZ VRAARBBRGPCCRZ/Z RZ RAZ RAPZ RAPBZ VRAPRBRZ VRAPRBGCRZ VRAAPRBGRCPKRZ", Manner.INSTRUMENTAL, "ABC", 8, 8),
    CIRCLE("Circle", "מעגל", "Z AZ AAZ VAAZ VAABZ VAABAZ VAABGAZ VAABBGAABZ VAABBGAACCGABZ/Z AZ VAZ VAGZ VAGAZ VAAGBZ VAAGBBAZ VAAGBBGCCAZ", Manner.CHANT, "ABC", 4, 4),
    TAQSIM_TUNE("Taqsim and tune", "תקסים ומנגינה", "Z RZ TRZ TRAZ DTRARZ DTRARBZ DTRARBGRZ DTRAARBBGRCRZ/Z RZ TRZ TRAZ TRATZ TRATBRZ TRATBRCRZ DTRAGRTBRCGRZ", Manner.SONG, "ABC", 8, 8),
    TAQSIM("Taqsim", "תקסים", "T", Manner.INSTRUMENTAL, "", 0, 0),
    ;
    /** Ways this form is laid out, each from short to long. */
    val layouts = rows.split("/").map { it.split(" ") }
}

/** Lays out the whole piece in one go: forms, maqamat, tempi, players. No notes yet, so four hours cost little. */
internal class Planner(val style: StyleSpec, val seconds: Double, seed: Long, private val band: Band) {
    private val seed = Rng.derive(seed, "maqam:" + style.scale.name + style.rhythm.name + style.id)
    private val rng = Rng(this.seed)
    private val home = Maqamat.of(style.scale).let { if (band.chordal) it.tempered() else it }
    private val iqa = Iqaat.of(style.rhythm)
    private val free = Iqaat.free(style.rhythm) && band.voices.isNotEmpty()
    private val out = ArrayList<Sec>()
    private val ring = if (seconds < 25) 1.8 else 2.4

    private val tonicPc: Double = run {
        val sikahFamily = home.home.jins == Jins.SIKAH
        if (style.tonics.isNotEmpty()) {
            val t = style.tonics[rng.nextInt(style.tonics.size)]
            // The Sikah family stands on a half-flat note: E or E flat in the list both mean E half-flat.
            if (!sikahFamily) t.toDouble() else if (t == 3 || t == 10 || t == 8 || t == 1) t + 0.52 else (t + 11.52) % 12
        } else {
            // The traditional pitches, as far as the one who carries the tune can sing there.
            val all = home.tonics
            val w = FloatArray(all.size) { val s = band.span(0, low(all[it])); (max(0, s.second + s.first - 13) + 0.2f) }
            all[rng.weighted(w)]
        }
    }

    private fun low(pc: Double) = if (pc < 11.4) 48 + pc else 36 + pc

    private fun forms(i: Iqa): List<Form> {
        val f = when {
            band.voices.isEmpty() -> return listOf(Form.ENTRANCE, Form.DABKE, Form.CIRCLE)
            free -> listOf(Form.TAQSIM)
            i === Iqaat.samai -> listOf(Form.SAMAI, Form.SAMAI, Form.SAMAI, Form.SONG)
            i === Iqaat.nawari || style.melody == MelodyId.FOLK_DANCE && i.quarters <= 5 -> listOf(Form.DABKE, Form.LONGA, Form.DABKE)
            i === Iqaat.malfuf -> listOf(Form.LONGA, Form.ENTRANCE, Form.DABKE)
            i === Iqaat.jurjina || i === Iqaat.karsilama -> listOf(Form.LONGA, Form.SONG, Form.LONGA)
            i === Iqaat.ayyub || i === Iqaat.gnawa -> listOf(Form.CIRCLE, Form.CIRCLE, Form.SONG)
            i === Iqaat.saidi || i === Iqaat.baladi -> listOf(Form.ENTRANCE, Form.TAHMILA, Form.SONG, Form.CIRCLE)
            i === Iqaat.masmudi || i === Iqaat.zeibek -> listOf(Form.BASHRAF, Form.SONG, Form.INTRO_SONG)
            i.slow -> listOf(Form.SONG, Form.INTRO_SONG, Form.TAQSIM_TUNE)
            else -> listOf(Form.SONG, Form.TAHMILA, Form.ENTRANCE, Form.INTRO_SONG)
        }
        if (free) return f
        val more = when (style.form) {
            FormId.TAQSIM_THEN_TUNE -> listOf(Form.TAQSIM_TUNE, Form.TAQSIM_TUNE, Form.INTRO_SONG)
            FormId.VERSE_CHORUS, FormId.SONG_AABA -> listOf(Form.SONG, Form.SONG)
            FormId.NIGUN_PARTS -> listOf(Form.DABKE, Form.DABKE)
            FormId.GROOVE_LAYERS -> listOf(Form.CIRCLE, Form.CIRCLE)
            FormId.RONDO -> if (i === Iqaat.samai) listOf() else listOf(Form.BASHRAF, Form.BASHRAF)
            else -> listOf()
        }
        val call = if (style.melody == MelodyId.CALL_RESPONSE && band.voices.size > 1) listOf(Form.TAHMILA, Form.TAHMILA) else listOf()
        return f + more + call
    }

    fun plan(): Plan {
        val lead = if (style.bpmLow == style.bpmHigh) style.bpmLow.toDouble() else rng.range(style.bpmLow.toFloat() + (style.bpmHigh - style.bpmLow) * 0.1f, style.bpmHigh.toFloat()).toDouble()
        val body = seconds - ring
        val count = if (seconds < 620) 1 else max(2, Math.round(seconds / (if (seconds < 4000) 330.0 else 400.0)).toInt())
        val lengths = split(body, count)
        val first = rng.pick(forms(iqa))
        val firstThemes = LongArray(8) { Rng.derive(seed, 100, it.toLong()) }
        val firstRoad = rng.pick(home.roads)
        var at = 0.0
        val related = Maqamat.relatives(home)
        var lastForm = first; var lastPick = -1
        for (m in 0 until count) {
            val r = Rng(Rng.derive(seed, 7, m.toLong()))
            val homecoming = m == 0 || m == count - 1
            // A suite keeps returning to its own maqam and wanders to its neighbours in between.
            val pick = if (homecoming || count > 3 && m % 3 == 0) -1 else { var p = r.nextInt(related.size); if (p == lastPick) p = (p + 1) % related.size; p }
            lastPick = pick
            var (mq, shift) = if (pick < 0) home to 0 else related[pick]
            if (band.chordal) { if (mq.quarter) { mq = home; shift = 0 } else mq = mq.tempered() }
            val near = Iqaat.relatives(iqa)
            val beat = if (homecoming || count > 3 && m % 3 == 0 || r.chance(0.3f)) iqa else near[(m + r.nextInt(2)) % near.size]
            val form = if (m == 0) first else forms(beat).let { f -> f.filter { it != lastForm }.ifEmpty { f } }.let { r.pick(it) }
            lastForm = form
            val themes = if (homecoming) firstThemes else LongArray(8) { Rng.derive(seed, 200L + m, it.toLong()) }
            val road = if (homecoming) firstRoad else r.pick(mq.roads)
            // The suite gathers speed.
            val x = if (count == 1) 0.5 else m / (count - 1.0)
            val q = if (style.bpmLow == style.bpmHigh || count == 1) lead else style.bpmLow + (style.bpmHigh - style.bpmLow) * (0.08 + 0.8 * x + 0.1 * r.nextDouble())
            var t = tonicPc + shift / 100.0; while (t >= 12) t -= 12; while (t < 0) t += 12
            movement(m, count, form, beat, mq, low(t), road, themes, q, at, lengths[m], r)
            at += lengths[m]
        }
        return Plan(out, body - tail, first, home)
    }

    private fun split(total: Double, n: Int): DoubleArray {
        if (n == 1) return doubleArrayOf(total)
        val w = DoubleArray(n) { 0.72 + 0.56 * rng.nextDouble() }
        val s = w.sum(); val o = DoubleArray(n) { total * w[it] / s }
        return o
    }

    private companion object {
        /** Turns that may be added while there is time, for forms with a refrain and without. */
        val ROUNDS = listOf("RA RB RC RG RAB RGB AB BA CA GA GB A B".split(" "), "AB BA CA GA GBA AAB BB".split(" "))
    }

    private class Item(val sign: Char, var quarters: Double, val speed: Double, val iqa: Iqa)

    private fun movement(m: Int, count: Int, form: Form, iqa: Iqa, maqam: Maqamat, tonic: Double, road: List<Station>, themes: LongArray, qpm0: Double, at: Double, length: Double, r: Rng) {
        val unitQ = iqa.unitEighths * 0.5
        val fixed = style.bpmLow == style.bpmHigh
        val quick = when { iqa === Iqaat.samai -> if (r.chance(0.6f)) Iqaat.yuruk else Iqaat.darij; else -> iqa }
        val push = if (fixed || quick === iqa) 1.0 else min(1.18, style.bpmHigh / qpm0).coerceAtLeast(1.0)
        // Slow units are long already: half the number says as much.
        val unitSec = unitQ * 60 / qpm0
        // A piece of a minute or two still needs a refrain, something else, and the refrain again, so its tunes are shorter.
        val units = if (form.units == 8 && (unitSec > 3.3 || length < unitSec * 27)) 4 else form.units
        val refrain = if (form.refrainUnits == 8 && (unitSec > 3.0 || length < unitSec * 44)) 4 else form.refrainUnits
        fun item(c: Char): Item = when (c) {
            'R', 'Z' -> Item(c, refrain * unitQ, 1.0, iqa)
            'D' -> Item(c, 4 * unitQ, 1.0, iqa)
            'K' -> Item(c, 8 * quick.unitEighths * 0.5, push, quick)
            'Q' -> Item(c, 8 * unitQ, 1.0, iqa)
            'P' -> Item(c, (if (iqa.quarters >= 4.5) 2 else if (iqa.quarters <= 2) 8 else 4) * iqa.quarters, 1.0, iqa)
            'V' -> Item(c, max(iqa.quarters, unitQ) * (if (unitSec < 2.2) 2 else 1), 1.0, iqa)
            'G' -> Item(c, 8 * unitQ, 1.0, iqa)
            'T' -> Item(c, (if (seconds < 100) 9.0 else 14.0 + 8 * r.nextDouble()) * qpm0 / 60, 1.0, iqa)
            else -> Item(c, units * unitQ, 1.0, iqa)
        }
        fun sec(i: Item) = i.quarters * 60 / (qpm0 * i.speed)
        val items = ArrayList<Item>()
        val layout = r.pick(form.layouts)
        if (form == Form.TAQSIM) {
            val n = max(1, Math.round(length / 26.0).toInt())
            val w = DoubleArray(n) { 0.75 + 0.5 * r.nextDouble() }; val s = w.sum()
            for (k in 0 until n) items.add(Item('T', length * w[k] / s * qpm0 / 60, 1.0, iqa))
        } else {
            var left = length
            // A drum solo is for festive music and never comes early: whoever has just walked in must hear a tune. In a quiet room it is a disturbance.
            val solos = band.drums && (style.energy >= 0.66f && seconds >= 150 || band.voices.isEmpty())
            val rows = layout.map { row ->
                var t = at
                row.mapNotNull { c -> val i = item(c); if (c == 'P' && (!solos || band.voices.isNotEmpty() && t < 90)) null else { t += sec(i); i } }
            }
            val fit = rows.lastOrNull { row -> row.sumOf { sec(it) } <= left }
            if (fit == null) {
                // Shorter than one refrain: a few units of it.
                val n = max(1, (length / unitSec).toInt())
                items.add(Item('Z', n * unitQ, 1.0, iqa))
            } else items.addAll(fit)
            // A refrain heard too often is a jingle. The taslim of the court forms is another matter: its returns are the form.
            val most = if (form == Form.SAMAI || form == Form.BASHRAF) 99 else max(3, Math.ceil(length / 65).toInt())
            fun refrains() = items.count { it.sign in "RZ" }
            if (items.size > 4 && refrains() > 2 && items[items.size - 2].sign == 'R' && most < 99) items.removeAt(items.size - 2)
            while (refrains() > most) { val k = items.indices.filter { items[it].sign == 'R' && it > 1 }; if (k.isEmpty()) break; items.removeAt(k[k.size / 2]) }
            left -= items.sumOf { sec(it) }
            // Verses are sung twice, or another round is added, for as long as there is time.
            val refrains = 'R' in layout.last()
            // Four hours take dozens of movements, and the first bar waits for all of them: what a round costs is worked out once, and the search allocates little.
            val rounds = ROUNDS[if (refrains) 0 else 1].filter { x -> x.all { it == 'G' || it in layout.last() } }
            val cost = DoubleArray(rounds.size) { k -> rounds[k].sumOf { sec(item(it)) } }
            val counts = IntArray(128); for (x in items) counts[x.sign.code]++
            val doubles = IntArray(256); val fitting = IntArray(rounds.size)
            var guard = 0; var lastRound = -1
            while (guard++ < 60) {
                var nd = 0
                for (k in items.indices) { val x = items[k]; if (nd < 256 && x.sign in form.twice && sec(x) <= left && counts[x.sign.code] < 2 + guard / 6) doubles[nd++] = k }
                var nf = 0
                if (items.size > 3) for (k in rounds.indices) {
                    if (cost[k] > left) continue
                    val name = rounds[k]; val before = items[items.size - 2].sign
                    if (guard <= 24 && 'R' in name && counts['R'.code] + counts['Z'.code] >= most) continue
                    if (guard <= 24 && refrains && (name[0] == before || 'R' !in name && before != 'R')) continue
                    fitting[nf++] = k
                }
                // Not the same turn twice in a row while there is another.
                if (nf > 1) { var x = 0; for (k in 0 until nf) if (fitting[k] != lastRound) fitting[x++] = fitting[k]; nf = x }
                if (nd > 0 && (guard < 4 || nf == 0)) { val k = doubles[r.nextInt(nd)]; val c = items[k].sign; left -= sec(items[k]); items.add(k + 1, item(c)); counts[c.code]++ }
                else if (nf > 0) { val k = fitting[r.nextInt(nf)]; lastRound = k; left -= cost[k]; for (c in rounds[k]) { items.add(items.size - 1, item(c)); counts[c.code]++ } }
                else if (left < unitSec * units || guard > 30) break
                // Nothing fits: only a later turn, when the rules loosen, can change that.
                else while (guard < 60 && (guard + 1) % 6 != 0 && guard != 24 && guard != 30) guard++
            }
            // What remains is less than a verse: the drummers have a word, then the rhythm enters before the tune.
            val cycle = iqa.quarters; val cycleSec = cycle * 60 / qpm0
            var spare = (left / cycleSec + 1e-6).toInt()
            val pairs = if (cycle <= 2) 2 else 1
            fun take(n: Int): Int { val k = min(n, spare) / pairs * pairs; spare -= k; return k }
            if (spare >= 4 && items.size > 5 && seconds > 75 && solos) { val k = take(if (cycle >= 4.5) 2 else 4); items.add(items.size - 1, Item('P', k * cycle, 1.0, iqa)) }
            if (items[0].sign != 'T' && items[0].sign != 'V') { val k = take(if (cycleSec > 4) 1 else if (cycleSec > 2) 2 else 4); if (k > 0) items.add(0, Item('V', k * cycle, 1.0, iqa)) }
            if (spare >= 2 && items.size > 4 && seconds > 75 && solos && items[items.size - 2].sign != 'P') { val k = take(if (cycle >= 4.5) 2 else 4); if (k > 0) items.add(items.size - 1, Item('P', k * cycle, 1.0, iqa)) }
            // Or the rhythm section turns its figure round before the last refrain.
            if (spare >= 2 && !solos && items.size > 4) { val k = take(if (cycleSec > 4) 1 else if (cycleSec > 2) 2 else 4); if (k > 0) items.add(items.size - 1, Item('V', k * cycle, 1.0, iqa)) }
            left = length - items.sumOf { sec(it) }
            // Nobody waits ten seconds for the rhythm: a longer rest is a dulab.
            if (left > 6 && items.none { it.sign == 'T' || it.sign == 'D' } && 4 * unitSec <= left && band.voices.isNotEmpty()) { items.add(if (items[0].sign == 'V') 1 else 0, item('D')); left = length - items.sumOf { sec(it) } }
            val lead = items.firstOrNull { it.sign == 'T' }
            if (lead != null) lead.quarters += left * qpm0 / 60
            // A short free flourish takes up the rest, unless a slightly easier tempo does.
            else if (!fixed && left < 0.045 * length && qpm0 * (1 - left / length) >= style.bpmLow) { tempo = (length - left) / length }
            else if (left > 1.4 || count > 1 && left > 0.02 || fixed && left > 0.6) items.add(0, Item('F', left * qpm0 / 60, 1.0, iqa))
            else tail = left
        }
        val easier = tempo; tempo = 1.0
        var t = at
        val mean = DoubleArray(items.size)
        val total = items.sumOf { sec(it) }
        var acc = 0.0
        for ((k, i) in items.withIndex()) { mean[k] = (acc + sec(i) / 2) / total; acc += sec(i) }
        val seen = HashMap<Char, Int>()
        // The sayr climbs once: the furthest verse is the miyana, which opens at the octave and comes down by stages.
        val climb = items.map { it.sign }.filter { it in "ABC" }.maxOrNull()
        val spans = HashMap<Int, Pair<Int, Int>>()
        // Refrain and verse differ in pace: one speaks quickly where the other sings.
        val brisk = Rng(Rng.derive(themes[0], "pace")).chance(0.5f)
        // And in register: if the refrain begins up on the ghammaz, the verse begins at home.
        val high0 = Rng(Rng.derive(themes[0], "aloft")).chance(0.55f)
        val levels = DoubleArray(items.size) { k -> level(items[k].sign, (at + mean[k] * total) / seconds, mean[k], Rng(Rng.derive(seed, 41L + m, k.toLong()))) }
        // Nobody in a shop should look up because the next part is suddenly loud.
        for (pass in items.indices) {
            var moved = false
            for (k in 1 until items.size) { val d = levels[k] - levels[k - 1]; if (abs(d) > 0.18) { val e = (abs(d) - 0.18) / 2 * Integer.signum(d.compareTo(0.0)); levels[k] -= e; levels[k - 1] += e; moved = true } }
            if (!moved) break
        }
        val melody = band.voices.size
        val offset = if (melody > 1 && r.chance(0.35f)) 1 else 0
        val high = road.maxBy { it.root }; val step = road.filter { it.root < high.root }.maxByOrNull { it.root } ?: road[1]
        val end = road[0].let { h -> if (h.root == 0) h else Station(h.maqam, h.jins, 0) }
        fun accents(i: Iqa): String { val p = i.plain[0]; return CharArray(i.unitEighths) { k -> if (p[(k * 2) % p.length] in "DT") 'x' else '.' }.concatToString() }
        val beaten = accents(iqa); val beatenQuick = if (quick === iqa) beaten else accents(quick)
        var opening = m == 0
        for ((k, i) in items.withIndex()) {
            val occ = seen.getOrDefault(i.sign, 0); seen[i.sign] = occ + 1
            val q = qpm0 * i.speed * easier
            val leg = when (i.sign) { 'B' -> 1; 'C' -> 2; 'K' -> 3; else -> 0 }
            val u = Math.round(i.quarters / (i.iqa.unitEighths * 0.5)).toInt()
            val stations: List<Station> = when {
                i.sign == climb && (occ > 0 || climb != 'A' || items.none { it.sign == 'A' && it !== i }) ->
                    if (u >= 8) listOf(high, high, step, road[0]) else if (u >= 4) listOf(high, high, step, road[0]) else listOf(high, road[0])
                else -> when (i.sign) {
                'R', 'Z' -> if (u >= 8) listOf(road[0], road[1], road[0], road[0]) else listOf(road[0])
                'A' -> if (occ > 2 && occ % 2 == 1) listOf(road[0], road[1]) else listOf(road[0])
                'B' -> if (form == Form.DABKE || form == Form.CIRCLE) listOf(road[1], road[0]) else listOf(road[1], road[1], road[1], road[0])
                'C' -> if (form == Form.SAMAI || form == Form.BASHRAF) listOf(road[2], road[3], road[2], road[0]) else listOf(road[2], road[2], road[1], road[0])
                'K' -> listOf(road[0], road[3], road[1], road[0])
                'Q' -> listOf(road[if (occ % 2 == 0) 0 else 1], road[1], road[if (occ % 2 == 0) 1 else 3], road[0])
                'G' -> if (occ % 2 == 0) listOf(road[0], road[1], road[3], road[0]) else listOf(road[1], road[2], road[1], road[0])
                'T' -> if (form == Form.TAQSIM) taqsimRoad(road, k, items.size) else listOf(road[0], road[1], road[0])
                else -> listOf(road[0])
            } }
            val tune = i.sign in "RZABCKQD"
            val themeKey = when (i.sign) { 'R', 'Z' -> 0; 'A' -> 1; 'B' -> 2; 'C' -> 3; 'K' -> 4; 'Q' -> 5 + occ % 2; 'D' -> 6; else -> 7 }
            val metre = Cells.of(i.iqa.unitEighths, i.iqa.ternary)
            // Once the refrain is known, another player may bring it back while the first answers him.
            val handed = i.sign == 'R' && occ % 2 == 1 && melody > 1
            // The first voice a listener hears is the one he will follow.
            val opens = opening; if (i.sign !in "VPF") opening = false
            val leader = if (opens && i.sign !in "VP") 0 else when (i.sign) { 'R' -> if (handed) 1 else 0; 'Z', 'D' -> 0; 'Q', 'P', 'V', 'F' -> offset; else -> (offset + (if (i.sign == 'T') m + occ else occ + leg)) % max(1, melody) }
            // After two rounds a verse has said its say: the third brings new words to the same melody road.
            val fresh = if (i.sign !in "ABC") 0 else if (form == Form.DABKE || form == Form.CIRCLE) occ / 4 else occ / 2
            val (lo, hi) = spans.getOrPut(themeKey * 100 + fresh * 2 + (if (stations[0].root == high.root) 1 else 0)) { band.degrees(tonic, stations, leader) }
            val dens = 1.2 + 2.2 * style.density + (if (form.manner == Manner.INSTRUMENTAL) 0.3 else 0.0) - (if (style.melody == MelodyId.CHANT || style.melody == MelodyId.SPARSE || style.melody == MelodyId.LYRICAL) 0.45 else 0.0)
            val pace = if (i.sign == 'A' || i.sign == 'C' || i.sign == 'R' || i.sign == 'Z') (if ((i.sign in "RZ") == brisk) 1.16 else 0.84) else 1.0
            val rate = (pace * dens * i.iqa.unitEighths * 0.5 * 60 / qpm0).coerceIn(3.0, metre.eighths * 1.05)
            val manner = when (style.melody) { MelodyId.CHANT, MelodyId.SPARSE -> Manner.CHANT; MelodyId.HOOK, MelodyId.RIFF -> if (i.sign in "RZ") Manner.HOOK else form.manner; else -> form.manner }
            val idea = if (!tune) null else Idea(Rng.derive(themes[themeKey], leg.toLong(), fresh.toLong()), if (i.sign == 'R' || i.sign == 'Z') 0 else occ % 2, metre, stations, end, max(1, u), rate, manner, lo, hi, if (i.iqa === iqa) beaten else beatenQuick,
                if (i.sign in "RZ") high0 else i.sign in "AD" && !high0)
            val level = levels[k]
            val final = m == count - 1 && k == items.size - 1
            val part = when (i.sign) { 'F' -> Part.FLOURISH; 'V' -> Part.VAMP; 'T' -> Part.TAQSIM; 'G' -> Part.GROOVE_TAQSIM; 'P' -> Part.SOLO_DRUMS; 'Q' -> Part.EXCHANGE; else -> Part.TUNE }
            val label = when (i.sign) { 'R', 'Z' -> if (form == Form.SAMAI || form == Form.BASHRAF) "Taslim" else "Refrain"; 'A' -> khana(form, 1); 'B' -> khana(form, 2); 'C' -> khana(form, 3); 'K' -> khana(form, 4); 'T' -> "Taqsim"; 'D' -> "Dulab"; 'G' -> "Taqsim over ${i.iqa.name}"; 'P' -> "Drums"; 'Q' -> "Exchange"; else -> "Intro" }
            val quarters = i.quarters
            out.add(Sec(out.size, m, part, label, t, quarters, q, i.iqa, maqam, tonic, idea, stations, level, leader, i.sign in "RZD" && !handed, !free && part != Part.TAQSIM && part != Part.FLOURISH, Rng.derive(seed, 50L + m, k.toLong()), themes[themeKey], final, k == items.size - 1,
                items.getOrNull(k + 1).let { n -> n == null && !final || n != null && (n.sign != i.sign) }, m == 0 && k == 0))
            t += quarters * 60 / q
        }
    }
    /** Left by [movement] for its own loop: a stretch of the tempo, and seconds the last ring takes over. */
    private var tempo = 1.0
    var tail = 0.0; private set

    private fun khana(f: Form, n: Int) = when (f) { Form.SAMAI, Form.BASHRAF, Form.LONGA -> "Khana $n"; Form.SONG, Form.INTRO_SONG, Form.TAQSIM_TUNE -> "Verse $n"; else -> "${"ABCD"[n - 1]}" }

    /** A long taqsim walks the road once: low, up to the ghammaz, away, to the octave, and home. */
    private fun taqsimRoad(road: List<Station>, k: Int, n: Int): List<Station> {
        if (n == 1) return listOf(road[0], road[1], road[2], road[0])
        val path = listOf(road[0], road[0], road[1], road[2], road[3], road[1], road[0])
        // Short ones take the first steps and the last; long ones go round more than once.
        val at = if (n <= 7) Math.round(k * 6.0 / (n - 1)).toInt() else if (k == n - 1) 6 else if (n - k < 4) 6 - (n - 1 - k) else k % 7
        return if (at == 6) listOf(road[1], road[0]) else listOf(path[at], path[at], path[min(6, at + 1)].let { if (it.root == path[at].root) it else path[at] })
    }

    private fun level(c: Char, x: Double, mx: Double, r: Rng): Double {
        val part = when (c) { 'R' -> 0.66; 'Z' -> 0.78; 'K' -> 0.74; 'T' -> 0.42; 'F' -> 0.42; 'V' -> 0.5; 'D' -> 0.6; 'G' -> 0.5; 'P' -> 0.6; 'Q' -> 0.6; 'C' -> 0.64; 'B' -> 0.58; else -> 0.52 }
        val curve = when (style.curve) {
            EnergyCurve.STEADY -> 0.0; EnergyCurve.GENTLE_ARCH -> 0.14 * (sin(PI * mx) - 0.5); EnergyCurve.SLOW_BUILD -> 0.28 * (mx - 0.5)
            EnergyCurve.WAVES -> 0.1 * sin(2 * PI * (mx * 2.2)); EnergyCurve.DESCENDING -> 0.22 * (0.5 - mx); EnergyCurve.SPARSE_TO_FULL -> 0.36 * (min(1.0, mx * 1.6) - 0.6)
        }
        return (part + curve + 0.22 * (style.energy - 0.45) + 0.05 * (r.nextDouble() - 0.5) + 0.06 * (x - 0.5)).coerceIn(0.15, 0.68 + 0.27 * style.energy)
    }
}

/** An instrument in the hands of someone who knows what it is for here. */
internal enum class Hand { PLUCK, QANUN, KEYS, BOW, WIND, REED, SECTION, PAD }

internal class Player(val role: Role, val id: String) {
    private val v = com.storescore.engine.compose.Ranges.voice(id)
    val tremolo = v.tremolo
    val hand: Hand = when {
        listOf("pad", "drone", "tanpura", "sub_bass").any { it in id } -> Hand.PAD
        listOf("eastern_strings", "ensemble", "choir", "brass", "section").any { it in id } && "voice" !in id -> Hand.SECTION
        listOf("qanun", "santur", "harp", "cimbalom", "zither", "koto", "guzheng").any { it in id } && "harpsi" !in id -> Hand.QANUN
        listOf("piano", "rhodes", "wurli", "clav", "harpsi", "celesta", "vibra", "marimba", "bell", "glock", "xylo", "kalimba", "music_box", "bowl", "pan").any { it in id } && "pan_flute" !in id -> Hand.KEYS
        listOf("violin", "viola", "cello", "kemenche", "rebab", "erhu", "fiddle").any { it in id } && "pizz" !in id -> Hand.BOW
        v.breathes -> Hand.WIND
        v.decays -> Hand.PLUCK
        else -> Hand.REED
    }
    /** An oud or a cello may reach below its singing register for a pedal. */
    val low: Double = if (role == Role.BASS) 28.0 else v.lo
    val high: Double = if (role == Role.BASS) max(47.0, v.hi) else max(v.hi, v.lo + 19)
    val sustained get() = hand == Hand.BOW || hand == Hand.WIND || hand == Hand.REED || hand == Hand.SECTION || hand == Hand.PAD
    /** Can slide between notes. */
    val slides get() = hand == Hand.BOW || hand == Hand.WIND || "fretless" in id || "oud" in id || "voice" in id

    /** The octave in which most of a line from [lo] to [hi] (MIDI) lies well. */
    fun octave(lo: Double, hi: Double): Int = (-3..4).minByOrNull { o -> max(0.0, low - (lo + 12 * o)) * 1.3 + max(0.0, hi + 12 * o - high) + abs((lo + hi) / 2 + 12 * o - (low + high) / 2) * 0.02 }!! * 12
}

/** Who is on the stand. The first of [voices] is the one the listener follows. */
internal class Band(val style: StyleSpec) {
    val all: List<Player> = Role.entries.filter { it in style.instruments && it != Role.DRUMS && it != Role.PERC }.map { Player(it, style.instruments.getValue(it)) }
    val drums = Role.DRUMS in style.instruments || Role.PERC in style.instruments
    /** Everybody who can carry a tune; two chairs with the same instrument count once. */
    val voices: List<Player> = run {
        val v = all.filter { it.role != Role.BASS && it.role != Role.PAD && it.hand != Hand.PAD }
        (v.ifEmpty { all.filter { it.role != Role.BASS } }.ifEmpty { all }).distinctBy { it.id }
    }
    val bass: Player? = all.firstOrNull { it.role == Role.BASS && it !in voices }
    /** Real chords belong only where neither the maqam nor the style forbids them. */
    val chordal: Boolean = !Maqamat.of(style.scale).quarter && style.harmony != HarmonyId.MAQAM && style.harmony != HarmonyId.MODAL_DRONE && Maqamat.of(style.scale).roads[0][0].jins != Jins.PLAIN

    /** Semitones the leader has below and above a tonic near [tonic]. */
    fun span(player: Int, tonic: Double): Pair<Int, Int> {
        val p = voices.getOrNull(player) ?: return 5 to 14
        val t = tonic + p.octave(tonic - 5, tonic + 14)
        return max(0.0, t - p.low).toInt().coerceAtMost(5) to max(0.0, p.high - t).toInt().coerceAtMost(14)
    }

    /** Lowest and highest degree a tune may use, so that the leader need not break his line. */
    fun degrees(tonic: Double, st: List<Station>, leader: Int = 0): Pair<Int, Int> {
        val p = voices.getOrNull(leader) ?: return -4 to 10
        val t = tonic + p.octave(tonic - 5, tonic + 14)
        val s = st[0]
        var lo = -1; while (lo > -s.maqam.steps && lo > -5 && t + s.cents(lo - 1, false) / 100.0 >= p.low - 0.5) lo--
        val want = max(6, st.maxOf { it.root } + 4)
        // Upwards the road decides; a player who cannot follow takes that phrase an octave lower.
        return lo to want
    }
}
