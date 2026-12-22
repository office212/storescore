package com.storescore.engine.recipe

import com.storescore.engine.model.*
import java.util.EnumMap
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** A recipe turned into something a composer can play, plus the instruments that take turns because every role is taken. */
internal class Arrangement(
    val spec: StyleSpec, /** Further players of a role, by role. */ val desks: Map<Role, List<String>>,
    val cast: Cast = Cast.AS_WRITTEN, /** Who shares the tune with the leader, if [cast] needs somebody. */ val partner: String? = null,
) {
    /** Everybody who has to be heard. */
    val instruments: Set<String> = LinkedHashSet<String>().apply { addAll(spec.instruments.values); desks.values.forEach(::addAll) }
}

/** How the players share the piece, beyond who has which role. */
internal enum class Cast(val needsPartner: Boolean) {
    AS_WRITTEN(false),
    /** The leader begins with the rhythm only and the others join. */
    SMALL_START(false),
    /** Two play the tune together. */
    UNISON(true),
    /** The partner begins all alone. */
    SOLO_OPENING(true),
    /** The two take turns with the tune. */
    DIALOGUE(true),
}

/**
 * Seats the chosen instruments and brings the style in line with them. All of them get something to do, nobody else is added.
 */
internal class Arranger(private val bank: InstrumentBank, private val habits: Habits) {

    private val kinship = Kinship(habits)

    /** The instruments of [recipe] that exist; the style's own if none was chosen. */
    fun instruments(recipe: MusicRecipe, style: StyleSpec): List<String> =
        recipe.instruments.filter(bank::has).distinct().take(MusicRecipe.MAX_INSTRUMENTS)
            .ifEmpty { style.instruments.values.filter(bank::has).distinct().take(MusicRecipe.MAX_INSTRUMENTS) }

    fun arrange(recipe: MusicRecipe, style: StyleSpec, v: Variation): Arrangement {
        val players = instruments(recipe, style).map { Player(it, bank.info(it), Nature.of(bank.info(it))) }
        val pitched = players.filter { it.nature.touch != Touch.KIT }
        val kits = players.filter { it.nature.touch == Touch.KIT }

        val scale = recipe.scale ?: scale(style, (recipe.energy ?: style.energy), pitched, v)
        val harmony = harmony(style, scale)
        val rhythm = rhythm(recipe, style, harmony, kits, v)
        val seats = seat(pitched, kits, style, rhythm, v)
        val roles = seats.roles

        // Whoever chooses a livelier version expects it to move more, not only to be louder.
        val lift = recipe.energy?.let { it.coerceIn(0f, 1f) - style.energy } ?: 0f
        val energy = (style.energy + lift + spread(v, Trait.ENERGY, .11f)).coerceIn(.03f, .97f)
        val bpm = recipe.bpm?.coerceIn(30, 240) ?: range(style, rhythm, lift).let { r ->
            // Calm music leans towards the slow end, lively music towards the fast one.
            val t = v.at(Trait.TEMPO).pow(1.0 + 1.6 * (.5 - style.energy)).toFloat()
            ((r.start + (r.endInclusive - r.start) * t) * (1 + .02f * v.a)).roundToInt()
        }

        val chordPlayer = (roles[Role.CHORDS] ?: roles[Role.ARP])?.let { id -> players.first { it.id == id } }
        val accomp = if (chordPlayer == null) AccompId.NONE else choose(
            AccompId.entries.filter { it != AccompId.NONE }, style.accomp, habits.accomp, style.category, harmony, rhythm, v.at(Trait.TEXTURE),
        ) { it.suits(chordPlayer.nature.touch) } ?: if (chordPlayer.nature.touch == Touch.HELD) AccompId.SUSTAINED else AccompId.ARP_WAVE
        val bassPlayer = roles[Role.BASS]?.let { id -> players.first { it.id == id } }
        val bass = if (bassPlayer == null) BassId.NONE else {
            val own = roles.count { it.value == bassPlayer.id } == 1
            choose(BassId.entries.filter { it != BassId.NONE }, style.bass, habits.bass, style.category, harmony, rhythm, v.at(Trait.BASS)) {
                it.suits(own, bassPlayer.info.sustained && bassPlayer.info.category != InstrumentCategory.BASS)
            } ?: BassId.ROOTS_LONG
        }
        val leader = roles[Role.LEAD]?.let { id -> players.first { it.id == id } }
        val melody = choose(MelodyId.entries, style.melody, habits.melody, style.category, harmony, rhythm, v.at(Trait.MELODY)) {
            when (it) {
                // Broken chords are no tune for somebody who has to breathe, and scattered tones are only right where the style means it.
                MelodyId.ARPEGGIO_TUNE, MelodyId.BAROQUE_SPIN -> if (leader?.nature?.touch == Touch.SINGLE && leader.info.category != InstrumentCategory.STRINGS) .2f else 1f
                MelodyId.AMBIENT_TONES -> if (style.melody == it) 1f else 0f
                else -> 1f
            }
        } ?: style.melody
        val form = choose(FormId.entries, style.form, habits.form, style.category, harmony, rhythm, v.at(Trait.FORM)) { 1f } ?: style.form
        val curves = listOf(style.curve) + EnergyCurve.entries

        val spec = style.copy(
            scale = scale, harmony = harmony, rhythm = rhythm, bpmLow = bpm, bpmHigh = bpm,
            swing = if (rhythm == style.rhythm) style.swing else habits.swing[rhythm] ?: 0f,
            melody = melody, accomp = accomp, bass = bass, form = form, curve = v.pick(Trait.CURVE, curves), energy = energy,
            density = (style.density + .35f * lift + spread(v, Trait.DENSITY, .14f) + .03f * v.a).coerceIn(.05f, .95f),
            ornament = (style.ornament + spread(v, Trait.ORNAMENT, .12f)).coerceIn(.02f, .97f),
            color = (style.color + .04f * v.b).coerceIn(.02f, .97f),
            instruments = roles, tonics = listOf(v.pick(Trait.TONIC, tonics(style, scale))),
        )
        val partners = pitched.filter { it.id != leader?.id && it.nature.touch != Touch.LOW && maxOf(it.nature.lead, it.nature.counter - .1f) >= .6f }
        val beds = roles.any { (r, id) -> r in BEDS && id != leader?.id }
        val casts = Cast.entries.filter { if (it.needsPartner) partners.isNotEmpty() else it != Cast.SMALL_START || beds }
        val cast = if (leader == null) Cast.AS_WRITTEN else v.pick(Trait.CAST, casts)
        val partner = if (cast.needsPartner) partners[v.turn("partner", partners.size)].id else null
        return Arrangement(spec, seats.desks, cast, partner)
    }

    private fun spread(v: Variation, t: Trait, width: Float) = ((2 * v.at(t) - 1) * width).toFloat()

    // ---- seats ----

    private class Player(val id: String, val info: InstrumentInfo, val nature: Nature)
    private class Seats(val roles: Map<Role, String>, val desks: Map<Role, List<String>>)

    private fun seat(pitched: List<Player>, kits: List<Player>, style: StyleSpec, rhythm: RhythmId, v: Variation): Seats {
        val roles = EnumMap<Role, String>(Role::class.java)
        val desks = EnumMap<Role, MutableList<String>>(Role::class.java)
        if (pitched.isNotEmpty()) {
            val leaders = leaders(pitched, style)
            val leader = leaders[v.turn("leader", leaders.size)]
            roles[Role.LEAD] = leader.id
            val rest = pitched - leader
            val best = Seating(rest, style).best()
            for ((role, p) in best) roles[role] = p.id
            for (p in rest - best.values.toSet()) {
                val role = TUNE_AND_BEDS.maxByOrNull { r ->
                    if (r !in roles) -1f else p.nature.fits(r) / (1 + desks[r].orEmpty().size) * (if (r == Role.LEAD) 1.05f else 1f)
                }!!
                desks.getOrPut(role) { ArrayList() } += p.id
            }
            cover(roles, pitched, leader)
        }
        // One hand drummer is "percussion"; with two, the one who carries the beat sits at the drums.
        val drummers = kits.sortedByDescending { mainDrummer(it, rhythm, style) }
        if (drummers.size == 1) roles[if (Role.DRUMS !in style.instruments && Role.PERC in style.instruments || drummers[0].info.category.eastern) Role.PERC else Role.DRUMS] = drummers[0].id
        else for ((i, d) in drummers.withIndex()) when (i) {
            0 -> roles[Role.DRUMS] = d.id
            1 -> roles[Role.PERC] = d.id
            else -> desks.getOrPut(if (i % 2 == 0) Role.PERC else Role.DRUMS) { ArrayList() } += d.id
        }
        // Whoever shares a role starts it in turn.
        for ((_, d) in desks) if (d.size > 1) java.util.Collections.rotate(d, v.turn("desk", d.size))
        return Seats(roles, desks)
    }

    /** Those who can carry a tune, the style's own soloist first. */
    private fun leaders(pitched: List<Player>, style: StyleSpec): List<Player> {
        val top = pitched.maxOf { it.nature.lead }
        return pitched.filter { it.nature.lead >= .6f && it.nature.lead >= top - .3f }.ifEmpty { listOf(pitched.maxByOrNull { it.nature.lead }!!) }
            .sortedByDescending { it.nature.lead + if (it.id == style.instruments[Role.LEAD]) 1f else 0f }
    }

    /** Tries every way to seat the others, at most a few thousand, and takes the one that suits them best. */
    private inner class Seating(private val players: List<Player>, private val style: StyleSpec) {
        private val worth = players.map { p -> BESIDE_THE_TUNE.map { value(p, it) }.toFloatArray() }
        private var top = -1f
        private var found: List<Player?> = emptyList()
        private val now = arrayOfNulls<Player>(BESIDE_THE_TUNE.size)

        fun best(): Map<Role, Player> {
            search(0, 0f, 0)
            return BESIDE_THE_TUNE.indices.mapNotNull { i -> found[i]?.let { BESIDE_THE_TUNE[i] to it } }.toMap()
        }

        private fun search(role: Int, sum: Float, used: Int) {
            if (role == BESIDE_THE_TUNE.size) { if (sum > top) { top = sum; found = now.toList() }; return }
            now[role] = null
            search(role + 1, sum, used)
            for ((i, p) in players.withIndex()) if (used and (1 shl i) == 0 && worth[i][role] > 0f) {
                now[role] = p
                search(role + 1, sum + worth[i][role], used or (1 shl i))
            }
            now[role] = null
        }

        private fun value(p: Player, role: Role): Float {
            val fit = p.nature.fits(role)
            if (fit < .3f) return 0f
            val usual = when {
                role in style.instruments -> 1f
                role == Role.ARP -> .75f // no style asks for it by itself, so composers know it least
                else -> .85f
            }
            // Harmony and bass matter more to the whole than a second voice.
            val need = when (role) { Role.CHORDS -> .3f; Role.BASS -> .25f; else -> .1f }
            val home = if (style.instruments[role] == p.id) .4f else 0f
            return fit * usual * fit + need * fit + home
        }
    }

    /** Without a harmony or bass player, those who can do two things at once fill the gap, as a lone pianist or guitarist would. */
    private fun cover(roles: MutableMap<Role, String>, pitched: List<Player>, leader: Player) {
        val seated = roles.toMap()
        // A pianist does not stop using the left hand because somebody holds long notes behind.
        if (Role.CHORDS !in seated && Role.ARP !in seated && leader.nature.twoHanded) roles[Role.CHORDS] = leader.id
        if (Role.BASS in seated) return
        val hands = listOf(Role.CHORDS, Role.ARP).mapNotNull { r -> roles[r]?.let { id -> pitched.first { it.id == id } } } +
            (if (pitched.size == 1) listOf(leader) else emptyList())
        hands.firstOrNull { it.nature.twoHanded && it.nature.bass >= .3f }?.let { roles[Role.BASS] = it.id }
    }

    private fun mainDrummer(p: Player, rhythm: RhythmId, style: StyleSpec): Float {
        val small = listOf("riq", "sagat", "soft", "sleigh", "taiko", "frame", "bendir", "daf", "mazhar", "march").any { it in p.id }
        val east = p.info.category.eastern
        return (if (small) 0f else 1f) + (if (east == rhythm.eastern) .6f else 0f) + (if (p.id in style.instruments.values) .3f else 0f)
    }

    // ---- the style, adapted ----

    private fun scale(style: StyleSpec, energy: Float, pitched: List<Player>, v: Variation): ScaleId {
        if (v.ownScale) return style.scale
        val kin = kinship.of(style, energy, tempered = pitched.any { it.info.category == InstrumentCategory.PIANO_KEYS })
        var x = (v.at(Trait.SCALE) - .5) * 2 * kin.sumOf { it.second.toDouble() }
        for ((s, w) in kin) { x -= w; if (x < 0) return s }
        return kin.lastOrNull()?.first ?: style.scale
    }

    fun harmony(style: StyleSpec, scale: ScaleId): HarmonyId {
        if (scale == style.scale) return style.harmony
        val known = habits.harmony.known(scale)
        if (scale.quarterTones) // quarter tones know no chords
            return if (style.harmony == HarmonyId.MODAL_DRONE) HarmonyId.MODAL_DRONE else HarmonyId.MAQAM
        if ((known[style.harmony] ?: 0f) > 0f) return style.harmony
        return known.maxByOrNull { (h, share) -> share + 2 * habits.harmonyByCategory.of(style.category, h) }?.key ?: HarmonyId.MODAL_DRONE
    }

    private fun rhythm(recipe: MusicRecipe, style: StyleSpec, harmony: HarmonyId, kits: List<Player>, v: Variation): RhythmId {
        val wanted = recipe.rhythm ?: style.rhythm
        if (kits.isEmpty() || !wanted.still) return wanted
        // Somebody chose a drum for music without a beat: it gets a quiet one of the same kind.
        val east = kits.any { it.info.category == InstrumentCategory.EASTERN_PERCUSSION }
        val bpm = recipe.bpm ?: ((style.bpmLow + style.bpmHigh) / 2)
        val ranked = RhythmId.entries.filter { !it.still && it.inThree == wanted.inThree }.map { r ->
            val tempo = habits.tempo[r]?.let { if (bpm in it) 0f else minOf(abs(bpm - it.first), abs(bpm - it.last)) / 60f } ?: 1f
            r to habits.rhythms.of(style.category, r) + habits.rhythmsByHarmony.of(harmony, r) + (if (r.eastern == east) .15f else 0f) +
                (if (r in QUIET) .25f else 0f) * (1 - style.energy) - tempo
        }.sortedByDescending { it.second }.map { it.first }
        return v.pick(Trait.RHYTHM, ranked.take(3))
    }

    /** The slowest and the fastest that proposals are taken at. */
    fun range(style: StyleSpec, rhythm: RhythmId, lift: Float): ClosedFloatingPointRange<Float> {
        // Room is given on the side to which the style leans: nobody asks for a cafe to be faster than its style.
        val calm = ((.6f - style.energy) / .4f).coerceIn(0f, 1f)
        var lo = style.bpmLow * (.94f - .06f * calm); var hi = style.bpmHigh * (1.06f - .08f * calm)
        val usual = habits.tempo[rhythm]
        if (rhythm != style.rhythm && usual != null) {
            // Another dance, another tempo: the nearest one it is really danced at.
            val mid = (lo + hi) / 2; val to = mid.coerceIn(usual.first.toFloat(), usual.last.toFloat())
            lo *= to / mid; hi *= to / mid
        }
        val push = 1 + .22f * lift
        return (lo * push).coerceIn(30f, 240f)..(hi * push).coerceIn(30f, 240f)
    }

    fun tonics(style: StyleSpec, scale: ScaleId): List<Int> = when {
        style.tonics.isNotEmpty() && scale == style.scale -> style.tonics.distinct()
        else -> TONICS[scale] ?: WESTERN
    }

    /** One of the values that agree with category, harmony and rhythm alike; the style's own comes up most often. */
    private fun <T> choose(
        all: List<T>, own: T, fit: Habits.Fit<T>, c: StyleCategory, h: HarmonyId, r: RhythmId, at: Double, hands: (T) -> Float,
    ): T? {
        val scored = all.mapNotNull { x ->
            val able = hands(x)
            if (able < .35f) return@mapNotNull null
            val inCategory = fit.category.of(c, x); val withHarmony = fit.harmony.of(h, x); val withRhythm = fit.rhythm.of(r, x)
            val mine = x == own && (withRhythm > 0f || r.still)
            if (!mine && (withHarmony < .04f || withRhythm < .04f)) return@mapNotNull null
            x to able * (inCategory + withHarmony + withRhythm + if (mine) .7f else 0f)
        }.sortedByDescending { it.second }
        if (scored.isEmpty()) return all.filter { hands(it) >= .35f }.maxByOrNull { hands(it) * (fit.category.of(c, it) + 2 * fit.harmony.of(h, it) + 2 * fit.rhythm.of(r, it)) }
        // What hardly ever goes together would only sound like a mistake.
        val good = scored.takeWhile { it.second > scored[0].second * .13f }.take(5)
        // A floor for the rarer ones, so that they do turn up within a handful of proposals.
        val floor = scored[0].second * .15f
        var x = at * good.sumOf { (it.second + floor).toDouble() }
        for ((item, w) in good) { x -= w + floor; if (x < 0) return item }
        return good.last().first
    }

    private companion object {
        val BESIDE_THE_TUNE = listOf(Role.CHORDS, Role.BASS, Role.COUNTER, Role.PAD, Role.ARP)
        val TUNE_AND_BEDS = listOf(Role.LEAD) + BESIDE_THE_TUNE
        val QUIET = setOf(RhythmId.FRAME_DRUM_SLOW, RhythmId.SOFT_BACKBEAT, RhythmId.DOWNTEMPO, RhythmId.WAHDA, RhythmId.SLOW_6_8, RhythmId.WALTZ, RhythmId.SWING_BALLAD, RhythmId.NIGUN_WALK, RhythmId.POP_HALFTIME)
        /** Keys that lie well for most instruments. */
        val BEDS = setOf(Role.CHORDS, Role.ARP, Role.PAD, Role.COUNTER)
        val WESTERN = listOf(0, 7, 2, 5, 9, 4, 10, 3)
        /** Where these modes are traditionally sung and played, so that the open strings of the takht ring. */
        val TONICS = mapOf(
            ScaleId.RAST to listOf(0, 7, 5), ScaleId.SUZNAK to listOf(0, 7), ScaleId.BAYATI to listOf(2, 7, 9), ScaleId.HUSAYNI to listOf(2, 9, 7), ScaleId.SABA to listOf(2, 9, 7),
            ScaleId.HIJAZ to listOf(2, 7, 9), ScaleId.HIJAZ_KAR to listOf(0, 7, 2), ScaleId.NAHAWAND to listOf(0, 7, 2), ScaleId.KURD to listOf(2, 7, 9), ScaleId.AJAM to listOf(10, 0, 5),
            ScaleId.SIKAH to listOf(4, 9), ScaleId.HUZAM to listOf(4, 9), ScaleId.IRAQ to listOf(11, 4), ScaleId.NIKRIZ to listOf(0, 7),
            ScaleId.AHAVA_RABA to listOf(2, 7, 4, 9), ScaleId.MI_SHEBERACH to listOf(2, 7, 0, 9), ScaleId.ADONAI_MALACH to listOf(0, 7, 5, 2), ScaleId.MAGEN_AVOT to listOf(2, 9, 7, 4),
        )
    }
}
