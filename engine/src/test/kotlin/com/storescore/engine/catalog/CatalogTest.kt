package com.storescore.engine.catalog

import com.storescore.engine.model.AccompId
import com.storescore.engine.model.BassId
import com.storescore.engine.model.Core
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    private val all = Styles.all

    private fun none(what: String, bad: List<String>) =
        assertTrue("$what: ${bad.size}\n" + bad.take(60).joinToString("\n"), bad.isEmpty())

    @Test fun `catalog is large and covers every category`() {
        assertTrue("${all.size}", all.size >= 2400)
        assertTrue("${Styles.families.size}", Styles.families.size in 180..260)
        for (c in StyleCategory.entries) assertTrue("$c", Styles.countByCategory.getValue(c) >= 100)
        assertTrue(Styles.countByCategory.getValue(StyleCategory.MIDDLE_EASTERN) >= 250)
        assertTrue(Styles.countByCategory.getValue(StyleCategory.HASIDIC) >= 250)
        assertEquals(all.size, Styles.countByCategory.values.sum())
    }

    @Test fun `ids and names are unique in both languages`() {
        fun dup(what: String, key: (StyleSpec) -> String) = none("duplicate $what", all.groupBy(key).filter { it.value.size > 1 }.map { "${it.key}: ${it.value.map { s -> s.id }}" })
        dup("id") { it.id }; dup("English name") { it.name.en }; dup("Hebrew name") { it.name.he }
        none("bad id", all.map { it.id }.filterNot { Regex("[a-z0-9]+(-[a-z0-9]+)*(_[a-z0-9]+(-[a-z0-9]+)*){0,2}").matches(it) })
        none("lookup", all.filter { Styles.get(it.id) !== it || Styles.familyOf(it.id)?.styleIds?.contains(it.id) != true }.map { it.id })
    }

    @Test fun `names are short and written in their own script`() {
        val hebrew = Regex("[\\u0590-\\u05ff]"); val latin = Regex("[A-Za-z]")
        none("name length", all.flatMap { listOf(it.name.en, it.name.he) }.filter { it.length > 40 }.map { "${it.length} $it" })
        none("script", all.filter { hebrew.containsMatchIn(it.name.en + it.description.en) || latin.containsMatchIn(it.name.he + it.description.he) }.map { "${it.name} ${it.description}" })
        none("blank or doubled", all.filter { s -> listOf(s.name.en, s.name.he, s.description.en, s.description.he).any { it.isBlank() || "  " in it || ".." in it || !it.trim().equals(it) } }.map { it.id })
        none("em dash", all.filter { '—' in it.description.en + it.description.he }.map { it.id })
    }

    /** Printed on every run so names can be reviewed by reading them. */
    @Test fun `print a random sample of names`() {
        val rng = com.storescore.engine.model.Rng(System.getProperty("sampleSeed")?.toLong() ?: 2026L)
        repeat(60) { val s = rng.pick(all); println("${s.category.name.take(4)} | ${s.name.en} | ${s.name.he}") }
        repeat(8) { val s = rng.pick(all); println("${s.id}\n  ${s.description.en}\n  ${s.description.he}") }
        println(Styles.countByCategory); println("longer than 34: ${all.count { maxOf(it.name.en.length, it.name.he.length) > 34 }} of ${all.size}")
    }

    /** What a listener can tell apart between two recipes, counted. */
    private fun audible(a: StyleSpec, b: StyleSpec): Int {
        var n = 0
        if (a.scale != b.scale) n++
        if (a.harmony != b.harmony) n++
        if (a.rhythm != b.rhythm) n++
        if (a.melody != b.melody) n++
        if (a.accomp != b.accomp) n++
        if (a.bass != b.bass) n++
        if (a.form != b.form) n++
        if (n >= 2) return n
        if (a.instruments[Role.LEAD] != b.instruments[Role.LEAD]) n++
        if (a.instruments[Role.CHORDS] != b.instruments[Role.CHORDS]) n++
        if (a.instruments != b.instruments) n++
        val shared = minOf(a.bpmHigh, b.bpmHigh) - maxOf(a.bpmLow, b.bpmLow)
        val narrow = minOf(a.bpmHigh - a.bpmLow, b.bpmHigh - b.bpmLow)
        if (shared <= narrow * 0.6) n++
        return n
    }

    @Test fun `any two styles differ in at least two audible ways`() {
        val bad = ArrayList<String>()
        for (i in all.indices) for (j in i + 1 until all.size) if (audible(all[i], all[j]) < 2) bad += "${all[i].id} ~ ${all[j].id}"
        none("too similar", bad)
    }

    @Test fun `numbers are in range`() {
        none("range", all.filterNot { s ->
            s.bpmLow in 30..260 && s.bpmHigh > s.bpmLow && s.bpmHigh <= 260 && s.bpmHigh - s.bpmLow <= 40 &&
                listOf(s.swing, s.energy, s.density, s.ornament, s.color, s.space).all { it in 0f..1f }
        }.map { "${it.id} ${it.bpmLow}-${it.bpmHigh}" })
        val straight = setOf(RhythmId.SAMBA, RhythmId.BOSSA, RhythmId.TANGO, RhythmId.HOUSE, RhythmId.DISCO, RhythmId.SON_CLAVE, RhythmId.CHA_CHA, RhythmId.RUMBA_BOLERO)
        none("swung latin or house", all.filter { it.rhythm in straight && it.swing > .35f && it.category != StyleCategory.LOFI }.map { it.id })
        none("swing rhythm without swing", all.filter { it.rhythm in setOf(RhythmId.SWING, RhythmId.SWING_BALLAD, RhythmId.SHUFFLE) && it.swing < .5f }.map { it.id })
    }

    @Test fun `instruments exist and sit in sensible roles`() {
        val drums = setOf(Core.KIT_ACOUSTIC, Core.KIT_BRUSH, Core.KIT_LOFI, Core.KIT_ELECTRONIC, Core.KIT_HOUSE)
        val bass = setOf(Core.UPRIGHT_BASS, Core.FINGER_BASS, Core.FRETLESS_BASS, Core.SYNTH_BASS, Core.SUB_BASS, Core.ACOUSTIC_BASS, Core.TUBA, Core.CELLO, Core.BASSOON)
        val notLead = setOf(Core.DRONE, Core.WARM_PAD, Core.AIR_PAD, Core.GLASS_PAD, Core.ANALOG_PAD) + bass - Core.CELLO - Core.BASSOON
        val bad = ArrayList<String>()
        for (s in all) for ((role, id) in s.instruments) {
            val kit = id.startsWith("kit_")
            val ok = id in Core.ids && when (role) {
                Role.DRUMS -> id in drums
                Role.PERC -> kit && id !in drums
                Role.BASS -> id in bass
                Role.LEAD, Role.COUNTER -> !kit && id !in notLead
                else -> !kit && id !in bass - Core.CELLO - Core.BASSOON
            }
            if (!ok) bad += "${s.id} $role=$id"
        }
        none("roles", bad)
        none("lead missing", all.filter { Role.LEAD !in it.instruments }.map { it.id })
        none("bass field against bass player", all.filter { (it.bass == BassId.NONE) != (Role.BASS !in it.instruments) }.map { it.id })
        none("accompaniment field against players", all.filter { (it.accomp == AccompId.NONE) != (Role.CHORDS !in it.instruments && Role.ARP !in it.instruments) }.map { it.id })
        none("drums without a beat", all.filter { it.rhythm in setOf(RhythmId.NONE, RhythmId.NONE_3, RhythmId.RUBATO) && (Role.DRUMS in it.instruments || Role.PERC in it.instruments) }.map { it.id })
    }

    /** Instruments whose real players bend or tune to quarter tones, and electronic sounds that follow any tuning. */
    private val microtonal = setOf(
        Core.OUD, Core.QANUN, Core.EASTERN_VIOLIN, Core.BUZUQ, Core.SAZ, Core.SANTUR, Core.KEMENCHE, Core.EASTERN_STRINGS, Core.NEY,
        Core.VIOLIN, Core.VIOLA, Core.CELLO, Core.STRING_ENSEMBLE, Core.CLARINET, Core.KLEZMER_CLARINET, Core.DUDUK, Core.ERHU,
        Core.UPRIGHT_BASS, Core.FRETLESS_BASS, Core.SUB_BASS, Core.SYNTH_BASS, Core.DRONE, Core.WARM_PAD, Core.AIR_PAD, Core.ANALOG_PAD, Core.GLASS_PAD,
        Core.CHOIR_AH, Core.CHOIR_OO, Core.MENS_CHOIR, Core.VOICE_LEAD,
    )

    @Test fun `quarter tone maqamat never meet equal tempered harmony or fixed pitch instruments`() {
        val quarter = all.filter { s -> s.scale.maqam && (s.scale.cents + s.scale.descending).any { it % 100 != 0 } }
        assertTrue(quarter.size > 150)
        none("harmony", quarter.filter { it.harmony != HarmonyId.MAQAM && it.harmony != HarmonyId.MODAL_DRONE }.map { "${it.id} ${it.scale} ${it.harmony}" })
        none("instrument", quarter.flatMap { s -> s.instruments.values.filter { !it.startsWith("kit_") && it !in microtonal }.map { "${s.id} ${s.scale} $it" } })
        none("maqam harmony on a scale that is not a maqam", all.filter { it.harmony == HarmonyId.MAQAM && !it.scale.maqam }.map { it.id })
        assertTrue(quarter.map { it.scale }.toSet().size >= 9)
    }

    @Test fun `pentatonic and exotic scales avoid functional harmony`() {
        val functional = setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.CLASSICAL_FUNCTIONAL, HarmonyId.BAROQUE_SEQUENCE, HarmonyId.GOSPEL)
        none("harmony", all.filter { it.scale.cents.size == 5 && it.harmony in functional }.map { "${it.id} ${it.scale} ${it.harmony}" })
        none("untuned pelog", all.filter { s -> s.scale.cents.any { it % 50 != 0 } && s.harmony != HarmonyId.MODAL_DRONE }.map { it.id })
    }

    @Test fun `middle eastern and hasidic shelves are deep`() {
        val me = Styles.inCategory(StyleCategory.MIDDLE_EASTERN); val ha = Styles.inCategory(StyleCategory.HASIDIC)
        assertTrue(me.map { it.scale }.toSet().size >= 12)
        assertTrue(me.map { it.rhythm }.toSet().size >= 16)
        assertTrue(ha.map { it.scale }.toSet().size >= 8)
        assertTrue(ha.map { it.rhythm }.toSet().size >= 12)
    }

    /** A family's name and sentence are shared by all its variations, so they may only mention players present in every one of them. */
    @Test fun `names and descriptions never mention an absent instrument`() {
        val en = mapOf(
            "guitar" to "guitar clean_electric", "piano" to "piano rhodes wurli", "oud" to "oud", "bouzouki" to "bouzouki", "accordion" to "accordion", "clarinet" to "clarinet",
            "violin" to "violin", "fiddle" to "violin kemenche", "cello" to "cello", "flute" to "flute recorder shakuhachi ney", "ney" to "ney", "sax" to "sax", "trumpet" to "trumpet",
            "brass" to "brass trumpet trombone tuba", "vibraphone" to "vibraphone", "marimba" to "marimba", "kalimba" to "kalimba", "ukulele" to "ukulele", "banjo" to "banjo",
            "mandolin" to "mandolin", "harp" to "harp", "organ" to "organ", "cajon" to "kit_cajon", "strings" to "violin viola cello string santur koto guitar", "choir" to "choir",
            "buzuq" to "buzuq", "santur" to "santur", "sitar" to "sitar", "koto" to "koto", "erhu" to "erhu", "duduk" to "duduk", "handpan" to "handpan", "celesta" to "celesta",
            "clavinet" to "clavinet", "brushes" to "kit_brush", "horn" to "horn trumpet brass", "harpsichord" to "harpsichord", "qanun" to "qanun", "voices" to "choir voice",
            "bass" to "bass tuba cello", "pans" to "steel_pan", "keys" to "piano rhodes wurli", "synths" to "synth lead pad", "bells" to "bell glocken celesta kit",
        )
        val bad = ArrayList<String>()
        for (f in Styles.families) {
            val plain = Styles.get(f.id)
            val text = (f.name.en + " " + plain.description.en.substringAfter(". ")).lowercase().split(Regex("[^a-z]+")).flatMap { listOf(it, it.removeSuffix("s")) }.toSet()
            for ((word, ids) in en) if (word in text) for (id in f.styleIds)
                if (Styles.get(id).instruments.values.none { i -> ids.split(' ').any { it in i } }) bad += "$id: $word"
        }
        none("absent", bad)
    }

    @Test fun `tags are known moods`() {
        none("tag", all.flatMap { s -> s.tags.filter { Mood.of(it) == null }.map { "${s.id} $it" } })
        none("no mood", all.filter { it.tags.isEmpty() }.map { it.id })
        for (m in Mood.entries) assertTrue("$m", all.count { m.key in it.tags } >= 20)
        for (t in TempoClass.entries) assertTrue("$t", all.count { TempoClass.of(it) == t } >= 100)
    }

    @Test fun `every core instrument except kits is used and has a name`() {
        val used = all.flatMap { it.instruments.values }.toSet()
        for (id in Core.ids) Voices.of(id)
        none("unused", Core.ids.filter { it !in used && it !in COMPUTER_MADE && it != Core.VOICE_LEAD })
    }

    /** Models of acoustic instruments that do not sound real enough: anyone may pick them, no style brings them in by itself. */
    @Test fun `styles bring in recorded instruments and declared electronic ones only`() {
        val bank = SynthBank; val used = all.flatMap { it.instruments.values }.toSet()
        none("computer-made", used.filter { it in COMPUTER_MADE })
        // One recorded singer note by note still sounds like an instrument with a voice, not like a person singing.
        none("solo voice", used.filter { it == Core.VOICE_LEAD })
        none("neither recorded nor electronic", used.filter { !bank.info(it).source.startsWith("Recorded") && it !in ELECTRONIC })
        none("recorded by now, may return to the styles", COMPUTER_MADE.filter { bank.info(it).source.startsWith("Recorded") })
    }

    private companion object {
        val COMPUTER_MADE = setOf(
            Core.CLAVINET, Core.MUSIC_BOX, Core.SINGING_BOWL, Core.SITAR, Core.SHAKUHACHI, Core.PAN_FLUTE, Core.STEEL_PAN, Core.DUDUK, Core.KORA, Core.ERHU,
        )
        /** Synthesisers and drum machines are made this way in the real world too; the electric pianos and the jazz organ are models and say so. */
        val ELECTRONIC = setOf(
            Core.SYNTH_BASS, Core.SUB_BASS, Core.WARM_PAD, Core.GLASS_PAD, Core.AIR_PAD, Core.ANALOG_PAD, Core.SYNTH_PLUCK, Core.SYNTH_LEAD, Core.SOFT_LEAD,
            Core.KIT_ELECTRONIC, Core.KIT_HOUSE, Core.KIT_LOFI, Core.RHODES, Core.WURLI, Core.ORGAN_JAZZ,
        )
    }
}
