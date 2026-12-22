package com.storescore.engine.recipe

import com.storescore.engine.model.*

/**
 * A composed piece as this ensemble plays it. Composers write one part per role; here the parts are handed round:
 *  - when there are more instruments than roles, those who share a role take turns, phrase by phrase, as in any arrangement;
 *  - two may share the tune, or one begin alone, see [Cast];
 *  - an instrument that the composer keeps waiting takes over (or doubles) a phrase of somebody else early on, because whoever chose it wants to hear it.
 *
 * Still a pure function of the request: any section can be asked for by itself.
 */
internal class Ensemble(private val base: Piece, arrangement: Arrangement, private val bank: InstrumentBank) : Piece {
    override val request get() = base.request
    override val title get() = base.title
    override val totalFrames get() = base.totalFrames
    override val space get() = base.space
    override val sections get() = base.sections

    /** [first] is false for the parts the composer knows nothing about. [until]: nothing starts after this frame. */
    internal class Chair(val spec: PartSpec, val first: Boolean, var until: Long = Long.MAX_VALUE)
    /** In one phrase, [chair] plays what is written for [role]; [doubled]: together with the one who has it. */
    private class Guest(val chair: Int, val role: Role, val doubled: Boolean)

    private val rhythm = arrangement.spec.rhythm
    private val cast = arrangement.cast
    private val leader = arrangement.spec.instruments[Role.LEAD]
    /** The chair at which the partner plays the tune, or -1. */
    private val partner: Int
    /** The section where the tune is first heard; the cast applies from here on. */
    private val opening: Int
    /** The phrase of it that belongs to the soloist alone: the first with enough notes to stand by itself. */
    private var soloPhrase = 0
    /** The partner's other parts, which rest while it plays the tune: two hands can do both, but following the tune and playing it cannot be done at once. */
    private val dropped: Set<Role> = arrangement.partner?.let { id ->
        val both = Nature.of(bank.info(id)).let { it.twoHanded && it.touch != Touch.PLUCKED } && arrangement.spec.accomp != AccompId.HETEROPHONY
        if (both) emptySet() else arrangement.spec.instruments.filter { it.value == id }.keys
    }.orEmpty()
    internal val chairs = ArrayList<Chair>()
    /** Per role: the chairs that take turns. */
    private val turns = HashMap<Role, List<Int>>()
    private val guests = HashMap<Phrase, MutableList<Guest>>()

    /** What a drummer plays although the composer has not called him in yet, by section. */
    private val borrowed = HashMap<Int, List<Pair<Int, NoteEvent>>>()

    /** One phrase of a section. */
    private data class Phrase(val section: Int, val number: Int)

    init {
        for (p in base.parts) { turns[p.role] = listOf(chairs.size); chairs += Chair(p, true) }
        for ((role, ids) in arrangement.desks) {
            val own = base.parts.firstOrNull { it.role == role } ?: continue
            turns[role] = turns.getValue(role) + ids.mapIndexed { i, id ->
                // The next player sits next to the first one, not on the same chair.
                chairs += Chair(own.copy(instrumentId = id, pan = (own.pan + (if (i % 2 == 0) .28f else -.28f) * (if (own.pan > .3f) -1 else 1)).coerceIn(-.7f, .7f)), false)
                chairs.size - 1
            }
        }
        partner = arrangement.partner?.let { id ->
            base.parts.firstOrNull { it.role == Role.LEAD }?.let { l ->
                chairs += Chair(l.copy(instrumentId = id, gainDb = l.gainDb - (if (arrangement.cast == Cast.UNISON) 3f else 0f), pan = if (l.pan > 0) l.pan - .3f else l.pan + .3f), false,
                    if (arrangement.cast == Cast.SOLO_OPENING) 0 else Long.MAX_VALUE)
                chairs.size - 1
            }
        } ?: -1
        opening = if (arrangement.cast == Cast.AS_WRITTEN) -1 else sections.firstOrNull { s -> s.startFrame < HEARD_BY && base.events(s.index).count { it.role == Role.LEAD } >= 4 }?.index ?: -1
        if (cast == Cast.SOLO_OPENING && opening >= 0) {
            chairs[partner].until = sections[opening].endFrame
            val s = sections[opening]; val tune = phrases(s, base.events(opening).filter { it.role == Role.LEAD })
            soloPhrase = (tune.firstOrNull { it.second.size >= 4 } ?: tune.maxByOrNull { it.second.size }!!).first
        }
        bringIn(arrangement.instruments)
    }

    override val parts: List<PartSpec> = chairs.filterIndexed { i, c -> c.first || i in turns[c.spec.role].orEmpty() }.map { it.spec }

    override fun events(index: Int): List<NoteEvent> = seated(index).map { it.second }

    /** The notes of a section with the chair that plays each. */
    internal fun seated(index: Int): List<Pair<Int, NoteEvent>> {
        val events = base.events(index)
        val s = sections[index]
        val shared = turns.values.any { it.size > 1 }
        if (!shared && opening < 0 && guests.isEmpty() && borrowed.isEmpty()) return events.mapNotNull { e -> turns[e.role]?.let { it[0] to e } }
        val out = ArrayList<Pair<Int, NoteEvent>>(events.size + 64)
        val tune = events.filter { it.role == Role.LEAD }
        for ((role, notes) in events.groupBy { it.role }) if (role in turns) for ((number, phrase) in phrases(s, notes)) {
            val here = guests[Phrase(index, number)]?.filter { it.role == role }.orEmpty()
            if (here.none { !it.doubled }) {
                val solo = cast == Cast.SOLO_OPENING && opening >= 0 && (index < opening || index == opening && number <= soloPhrase)
                // Only a tune in the lead can change hands. Elsewhere it is somebody else's, perhaps in a part of the partner.
                val free = s.tune == null || s.tune == Role.LEAD
                val together = free && cast == Cast.UNISON && opening >= 0 && index >= opening && (index - opening) % 2 == 0
                val answers = free && cast == Cast.DIALOGUE && opening >= 0 && index >= opening && (index + number - opening) % 2 == 1
                when {
                    solo || answers || together -> if (role == Role.LEAD) {
                        if (together) play(turn(role, index, number), phrase, out)
                        play(partner, if (together) phrase.map { later(it, s) } else phrase, out)
                    } else if (!(solo && index == opening && number == soloPhrase) && (solo || role !in dropped)) play(turn(role, index, number), phrase, out)
                    else if (!solo) play(turn(role, index, number), phrase.filter { apart(it, tune) }, out)
                    cast == Cast.SMALL_START && index >= opening && opening >= 0 && (index - opening) % 4 == 0 && role in BEDS && role != s.tune && chairs[turn(role, index, number)].spec.instrumentId != leader -> Unit
                    else -> play(turn(role, index, number), phrase, out)
                }
            }
            for (g in here) play(g.chair, phrase, out)
        }
        borrowed[index]?.let(out::addAll)
        out.sortBy { it.second.start }
        return out
    }

    /** The partner rests its other parts only while there is a tune to play: a composer may have written the tune itself into one of them. */
    private fun apart(n: NoteEvent, tune: List<NoteEvent>) = tune.none { n.start > it.start - SAMPLE_RATE / 3 && n.start < it.end + SAMPLE_RATE }

    /** Two people never strike at the very same instant. */
    private fun later(n: NoteEvent, s: SectionInfo) = NoteEvent(n.role, minOf(n.start + SAMPLE_RATE * 9 / 1000, s.endFrame - 1), n.frames, n.pitch, n.velocity * .9f, n.articulation, n.glideFrom)

    private fun turn(role: Role, section: Int, number: Int): Int = turns.getValue(role).let { it[(section + number) % it.size] }

    private fun play(chair: Int, notes: List<NoteEvent>, out: MutableList<Pair<Int, NoteEvent>>) {
        val c = chairs[chair]
        if (c.first || notes.isEmpty()) { notes.mapTo(out) { chair to it }; return }
        val info = bank.info(c.spec.instrumentId)
        if (info.kit) { notes.mapTo(out) { chair to it }; return }
        val shift = octaves(notes, info)
        for (n in notes) {
            var p = n.pitch + shift
            while (p > info.high) p -= 12
            while (p < info.low) p += 12
            out += chair to if (p == n.pitch) n else NoteEvent(n.role, n.start, n.frames, p, n.velocity, n.articulation, n.glideFrom + (p - n.pitch))
        }
    }

    /** Moves a whole phrase to where the instrument speaks best, so its shape survives. */
    private fun octaves(notes: List<NoteEvent>, i: InstrumentInfo): Int {
        val lo = i.low + (i.high - i.low) * .12f; val hi = i.high - (i.high - i.low) * .15f
        return intArrayOf(0, -12, 12, -24, 24, 36, -36).minByOrNull { s -> notes.sumOf { (maxOf(0f, lo - it.pitch - s) + maxOf(0f, it.pitch + s - hi)).toDouble() } / notes.size + Math.abs(s) * .02 }!!
    }

    /** Splits the notes of one role at the seams nearest to every fourth bar line or so, where the player breathes anyway. */
    private fun phrases(s: SectionInfo, notes: List<NoteEvent>): List<Pair<Int, List<NoteEvent>>> {
        val length = phraseFrames(s)
        val count = Math.round((s.endFrame - s.startFrame).toDouble() / length).toInt().coerceAtLeast(1)
        if (count == 1 || notes.isEmpty()) return listOf(0 to notes)
        val drums = notes[0].role == Role.DRUMS || notes[0].role == Role.PERC
        val out = ArrayList<Pair<Int, List<NoteEvent>>>()
        var from = 0
        for (k in 1..count) {
            val nominal = s.startFrame + (s.endFrame - s.startFrame) * k / count
            var cut = notes.size
            if (k < count) {
                cut = notes.indexOfFirst { it.start >= nominal - SAMPLE_RATE / 20 }.let { if (it < 0) notes.size else it }
                if (!drums) {
                    // A pickup belongs to the phrase it leads into.
                    var widest = -1L
                    val lo = nominal - length / 6; val hi = nominal + length / 16
                    for (i in maxOf(1, from) until notes.size) {
                        val n = notes[i]
                        if (n.start < lo) continue
                        if (n.start > hi) break
                        val gap = n.start - notes[i - 1].start
                        if (gap > widest) { widest = gap; cut = i }
                    }
                }
            }
            if (cut < from) cut = from
            if (cut > from) out += (k - 1) to notes.subList(from, cut)
            from = cut
        }
        return out
    }

    /** Two, four or eight bars, whichever lasts about ten seconds. */
    private fun phraseFrames(s: SectionInfo): Long {
        val r = rhythm
        val bar = r.beats * 4.0 / r.unit * 60 / s.bpm.coerceAtLeast(20f)
        var bars = 1
        while (bar * bars * 1.5 < 9) bars *= 2
        return (bar * bars * SAMPLE_RATE).toLong().coerceAtLeast(SAMPLE_RATE.toLong())
    }

    // ---- nobody waits too long ----

    /**
     * Looks at the opening and gives a phrase to everybody who would not be heard in it. Only the opening is composed for that, and it is needed first anyway.
     */
    private fun bringIn(all: Set<String>) {
        val horizon = minOf(HEARD_BY, totalFrames * 3 / 5)
        val early = sections.filter { it.startFrame < horizon }
        class Bit(val at: Phrase, val role: Role, val notes: List<NoteEvent>, val from: Long, var free: Boolean = true)
        val bits = ArrayList<Bit>()
        val heard = HashMap<String, Int>()
        for (s in early) for ((c, e) in seated(s.index)) if (e.start < horizon - SAMPLE_RATE) heard.merge(chairs[c].spec.instrumentId, 1, Int::plus)
        for (s in early) for ((role, notes) in base.events(s.index).groupBy { it.role }) for ((number, phrase) in phrases(s, notes)) {
            val inTime = phrase.count { it.start < horizon - SAMPLE_RATE }
            if (inTime == 0 || role !in turns) continue
            if (inTime >= phrase.size * 2 / 3 && phrase.size >= 2) bits += Bit(Phrase(s.index, number), role, phrase, phrase.first().start)
        }
        for (id in all) {
            if ((heard[id] ?: 0) >= 2) continue
            val info = bank.info(id); val nature = Nature.of(info)
            val able = bits.filter { b ->
                if (info.kit) b.role == Role.DRUMS || b.role == Role.PERC else b.role != Role.DRUMS && b.role != Role.PERC && nature.fits(b.role) > 0f
            }
            // Its own kind of part first; the first statement of the tune stays with the leader; the later phrase of two, so that it comes as an entrance.
            val b = able.filter { it.free }.ifEmpty { able }.maxByOrNull { b ->
                (if (info.kit) 1f else nature.fits(b.role)) + (if (b.free) .5f else 0f) + .3f * b.from / horizon
            }
            if (b == null) { if (info.kit) callIn(id, early); continue }
            val owner = chairs[turn(b.role, b.at.section, b.at.number)].spec
            // Taking the phrase away must not silence its owner in turn.
            val others = bits.count { it.role == b.role && it !== b && it.free && chairs[turn(it.role, it.at.section, it.at.number)].spec.instrumentId == owner.instrumentId }
            val doubled = !b.free || others == 0 || b.role == Role.BASS
            val spec = PartSpec(b.role, id, owner.gainDb - (if (doubled) 3f else 0f), if (doubled) (if (owner.pan > 0) -.3f else .3f) else owner.pan, owner.reverb)
            val known = chairs.indexOfFirst { !it.first && it.spec == spec }
            val chair = if (known >= 0) known else { chairs += Chair(spec, false, 0); chairs.size - 1 }
            if (chairs[chair].until != Long.MAX_VALUE) chairs[chair].until = maxOf(chairs[chair].until, b.notes.last().start)
            guests.getOrPut(b.at) { ArrayList() } += Guest(chair, b.role, doubled)
            b.free = false
        }
    }

    /** The composer keeps all drums for later: their first pattern is heard once, softly, where the tune is under way. */
    private fun callIn(id: String, early: List<SectionInfo>) {
        val here = early.lastOrNull { s -> s.startFrame < HEARD_BY / 2 && !s.label.startsWith("Intro") } ?: early.last()
        for (later in sections.drop(here.index + 1).take(12)) {
            val notes = base.events(later.index)
            val role = listOf(Role.DRUMS, Role.PERC).firstOrNull { r -> turns[r].orEmpty().any { chairs[it].spec.instrumentId == id } && notes.any { it.role == r } }
                ?: listOf(Role.DRUMS, Role.PERC).firstOrNull { r -> r in turns && notes.any { it.role == r } } ?: continue
            val chair = turns.getValue(role).firstOrNull { chairs[it].spec.instrumentId == id } ?: turns.getValue(role)[0]
            val length = phraseFrames(here)
            val pace = later.bpm.toDouble() / here.bpm
            // The second phrase if the section has one, and never into the next section.
            val from = here.startFrame + if (here.endFrame - here.startFrame >= 2 * length * 9 / 10) length else 0
            val until = minOf(from + length, here.endFrame)
            borrowed[here.index] = borrowed[here.index].orEmpty() + notes.filter { it.role == role }.mapNotNull { n ->
                val at = from + ((n.start - later.startFrame) * pace).toLong()
                if (n.start < later.startFrame || at >= until) null else chair to NoteEvent(role, at, n.frames, n.pitch, n.velocity * .75f, n.articulation)
            }
            return
        }
    }

    // ---- what the renderers see ----

    /**
     * Renderers know one part per role, so everybody beyond that is rendered as a second, third... piece of its own and added up.
     * [scope] selects the chairs of one such piece.
     */
    internal inner class View(private val scope: Set<Int>) : Piece {
        override val request get() = base.request
        override val title get() = base.title
        override val totalFrames get() = base.totalFrames
        override val space get() = base.space
        override val sections get() = base.sections
        override val parts = scope.sorted().map { chairs[it].spec }
        /** After this frame no note begins any more. */
        val until = scope.maxOf { chairs[it].until }
        override fun events(index: Int): List<NoteEvent> =
            if (sections[index].startFrame > until) emptyList() else seated(index).mapNotNull { (c, e) -> e.takeIf { c in scope } }
    }

    val views: List<View> by lazy {
        val main = chairs.indices.filter { chairs[it].first }.toSet()
        val groups = ArrayList<MutableSet<Int>>()
        for (i in chairs.indices) if (!chairs[i].first && (i == partner && opening >= 0 || guests.values.any { l -> l.any { it.chair == i } } || turns.values.any { i in it })) {
            // Passing guests share a view with each other, not with somebody who plays to the end: theirs can be given up early.
            val g = groups.firstOrNull { g -> g.none { chairs[it].spec.role == chairs[i].spec.role } && (chairs[g.first()].until == Long.MAX_VALUE) == (chairs[i].until == Long.MAX_VALUE) }
            if (g != null) g += i else groups += mutableSetOf(i)
        }
        (if (main.isEmpty()) emptyList() else listOf(View(main))) + groups.map { View(it) }
    }

    private companion object {
        const val HEARD_BY = 45L * SAMPLE_RATE
        val BEDS = setOf(Role.CHORDS, Role.ARP, Role.PAD, Role.COUNTER)
    }
}

/** Lets any renderer play an [Ensemble]: the views are independent and dry sound simply adds up. */
class EnsembleRenderers(private val inner: ScoreRendererFactory) : ScoreRendererFactory {
    override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource {
        val views = (piece as? Ensemble)?.views ?: return inner.create(piece, mixer, startFrame)
        if (views.size == 1) return inner.create(views[0], mixer, startFrame)
        // Replacing the instrument of a role is about its first player; the others were chosen too and stay.
        val rest = MixerState(mixer.parts.mapValues { it.value.copy(instrumentId = null) })
        return Sum(views.mapIndexedNotNull { i, v ->
            val stop = if (v.until == Long.MAX_VALUE) Long.MAX_VALUE else v.until + RING
            if (startFrame > stop) null else Voice(inner.create(v, if (i == 0) mixer else rest, startFrame), stop)
        }, startFrame)
    }

    private class Voice(val source: AudioSource, val stop: Long)

    private class Sum(private val voices: List<Voice>, private var at: Long) : AudioSource {
        private val buf = FloatArray(2 * CHUNK)

        override fun render(out: FloatArray, offset: Int, frames: Int): Int {
            var done = 0
            while (done < frames) {
                val want = minOf(CHUNK, frames - done)
                val n = voices[0].source.render(out, offset + done, want)
                val o = 2 * (offset + done)
                for (k in 1 until voices.size) {
                    val v = voices[k]
                    if (at >= v.stop) continue
                    val m = minOf(v.source.render(buf, 0, n), n)
                    // The last second fades, so that giving up a long ring is never heard.
                    if (at + m < v.stop - SAMPLE_RATE) for (i in 0 until 2 * m) out[o + i] += buf[i]
                    else for (i in 0 until m) {
                        val g = ((v.stop - at - i).toFloat() / SAMPLE_RATE).coerceIn(0f, 1f)
                        out[o + 2 * i] += buf[2 * i] * g; out[o + 2 * i + 1] += buf[2 * i + 1] * g
                    }
                }
                done += n; at += n
                if (n < want) break
            }
            return done
        }
    }

    private companion object {
        const val CHUNK = 2048
        /** Longer than any note begun rings in the room. */
        const val RING = 14L * SAMPLE_RATE
    }
}
