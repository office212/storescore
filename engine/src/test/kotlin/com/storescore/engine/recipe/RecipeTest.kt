package com.storescore.engine.recipe

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.Fingerprint
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.*
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class RecipeTest {
    private val recipes = Recipes(Styles, SynthBank, ProceduralComposer)
    private fun style(scale: ScaleId? = null, c: StyleCategory) = Styles.inCategory(c).first { scale == null || it.scale == scale }.id

    private val takht = MusicRecipe("cairo-cafe", listOf(Core.OUD, Core.QANUN, Core.KIT_DARBUKA))
    private val cafe = MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.GRAND_PIANO, Core.STRING_ENSEMBLE))

    /** Combinations a person will try, sensible or not. */
    private val requests: List<MusicRecipe> = listOf(
        takht, cafe,
        MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.GRAND_PIANO)),
        MusicRecipe(style(c = StyleCategory.CLASSICAL), listOf(Core.VIOLIN)),
        MusicRecipe("cairo-cafe", listOf(Core.OUD)),
        MusicRecipe("cairo-cafe", listOf(Core.NEY)),
        MusicRecipe("cairo-cafe", listOf(Core.KIT_DARBUKA)),
        MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.KIT_ACOUSTIC, Core.KIT_LATIN)),
        MusicRecipe(style(c = StyleCategory.SPA), listOf(Core.KIT_HOUSE)),
        MusicRecipe(style(c = StyleCategory.JAZZ), listOf(Core.UPRIGHT_BASS, Core.FINGER_BASS)),
        MusicRecipe(style(c = StyleCategory.JAZZ), listOf(Core.UPRIGHT_BASS)),
        MusicRecipe(style(c = StyleCategory.CLASSICAL), listOf(Core.VIOLIN, Core.VIOLA, Core.CELLO, Core.STRING_ENSEMBLE, Core.STRINGS_PIZZ, Core.HARP, Core.EASTERN_VIOLIN, Core.KEMENCHE)),
        MusicRecipe(style(c = StyleCategory.ELECTRONIC), listOf(Core.OUD)),
        MusicRecipe(style(c = StyleCategory.ELECTRONIC), listOf(Core.OUD, Core.KIT_HOUSE, Core.SYNTH_BASS, Core.WARM_PAD)),
        MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.GRAND_PIANO), scale = ScaleId.RAST),
        MusicRecipe("cairo-cafe", listOf(Core.OUD, Core.QANUN, Core.NEY, Core.EASTERN_VIOLIN, Core.UPRIGHT_BASS, Core.KIT_DARBUKA, Core.KIT_RIQ, Core.KIT_FRAME_DRUMS)),
        MusicRecipe(style(c = StyleCategory.HASIDIC), listOf(Core.KLEZMER_CLARINET, Core.VIOLIN, Core.ACCORDION, Core.TUBA, Core.KIT_ACOUSTIC)),
        MusicRecipe(style(c = StyleCategory.RETAIL), listOf(Core.WARM_PAD)),
        MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.FLUTE, Core.CLARINET, Core.OBOE, Core.BASSOON)),
        MusicRecipe(style(c = StyleCategory.CAFE), listOf(Core.TRUMPET, Core.KIT_BRUSH), rhythm = RhythmId.WALTZ),
        MusicRecipe(style(c = StyleCategory.OFFICE), listOf(Core.MARIMBA, Core.GLOCKENSPIEL, Core.KIT_DARBUKA)),
        MusicRecipe(style(c = StyleCategory.SPA)),
        MusicRecipe("cairo-cafe"),
    )

    private fun everyRequest(perRecipe: Int, sec: Int = 210) = requests.flatMap { r -> val f = recipes.feed(r, 99, sec); (0 until perRecipe).map { r to f.request(it) } }

    @Test fun `every chosen instrument is heard early and nobody else is`() {
        val late = ArrayList<String>()
        for ((r, q) in everyRequest(6) + everyRequest(3, 60) + everyRequest(1, 3600)) {
            val piece = recipes.compose(q) as Ensemble
            val chosen = recipes.instruments(r).toSet()
            val times = HashMap<String, ArrayList<Long>>()
            for (s in piece.sections) {
                if (s.startFrame > 60L * SAMPLE_RATE) break
                for ((c, e) in piece.seated(s.index)) times.getOrPut(piece.chairs[c].spec.instrumentId) { ArrayList() } += e.start
            }
            assertEquals("only what was chosen: $r", emptySet<String>(), times.keys - chosen)
            for (i in chosen) {
                val second = times[i].orEmpty().sorted().getOrNull(1)
                if (second == null || second > 46L * SAMPLE_RATE) late += "$i in ${r.styleId} ${r.instruments} #${q.seed and 0xff}, ${q.durationSec} s: ${second?.div(SAMPLE_RATE)}  sections ${piece.sections.take(4).map { it.label + it.startFrame / SAMPLE_RATE }}"
            }
        }
        assertTrue(late.size.toString() + " late\n" + late.joinToString("\n"), late.isEmpty())
    }

    @Test fun `any random set of instruments in any style gives a playable piece`() {
        val rng = Rng(5)
        repeat(150) {
            val r = MusicRecipe(
                rng.pick(Styles.all).id, List(rng.range(1, 8)) { rng.pick(SynthBank.all).id }.distinct(),
                if (rng.chance(.3f)) rng.pick(ScaleId.entries) else null, if (rng.chance(.3f)) rng.pick(RhythmId.entries) else null,
                if (rng.chance(.3f)) rng.range(50, 180) else null, if (rng.chance(.3f)) rng.nextFloat() else null,
            )
            val q = recipes.feed(r, rng.nextLong(), 90).request(3)
            val a = recipes.arrangement(q)
            assertEquals("$r", recipes.instruments(r).toSet(), a.instruments)
            r.bpm?.let { b -> assertEquals(b, a.spec.bpmLow) }
            r.scale?.let { s -> assertEquals(s, a.spec.scale) }
            assertEquals("bass part and bass player belong together", a.spec.bass != BassId.NONE, Role.BASS in a.spec.instruments)
            assertEquals(a.spec.accomp != AccompId.NONE, Role.CHORDS in a.spec.instruments || Role.ARP in a.spec.instruments)
            val piece = recipes.compose(q)
            assertTrue("$r is silent", piece.sections.sumOf { piece.events(it.index).size } > 8)
            for (s in piece.sections) for (e in piece.events(s.index)) assertTrue(e.pitch.isFinite() && e.start >= 0)
        }
    }

    @Test fun `handing the parts round never silences the music`() {
        // The composer may give the tune to any part. Whoever deals the parts out must not take the only voice away.
        val sets = listOf(listOf("oud", "qanun", "kit_darbuka"), listOf("grand_piano", "violin", "cello"), listOf("violin", "clarinet", "accordion"), listOf("nylon_guitar", "flute", "upright_bass"), listOf("oud", "ney"))
        val bad = ArrayList<String>(); var pieces = 0; val sec = SAMPLE_RATE.toDouble()
        fun tones(e: List<NoteEvent>) = e.filter { it.role != Role.DRUMS && it.role != Role.PERC }.sortedBy { it.start }
        val styles = Styles.all.filterIndexed { i, _ -> i % 37 == 0 }.map { it.id } + "cairo-cafe" + "corner-piano"
        for ((k, id) in styles.withIndex()) for (set in listOf(sets[k % sets.size], sets[(k + 2) % sets.size])) for (i in 0 until 3) {
            val request = recipes.feed(MusicRecipe(id, set), 7, 60).at(i).request
            val a = recipes.arrangement(request); val base = ProceduralComposer.compose(a.spec, request); val heard = recipes.compose(request, a); pieces++
            for (s in base.sections) {
                val written = tones(base.events(s.index)); val played = tones(heard.events(s.index))
                val tune = s.tune
                if (tune != null && tune != Role.LEAD) {
                    val want = written.count { it.role == tune }; val got = played.count { it.role == tune }
                    if (got < want) bad.add("$id $set $i ${s.label} tune in $tune: $got of $want notes")
                }
                // Longest stretch without a new or a ringing note, against what was written there.
                var end = s.startFrame
                for (n in played.map { it.start to it.end } + (s.endFrame to s.endFrame)) {
                    if (n.first - end > 2 * SAMPLE_RATE && written.count { it.start > end + SAMPLE_RATE / 4 && it.start < n.first - SAMPLE_RATE / 4 } >= 3)
                        bad.add("$id $set $i ${s.label} silent %.1f to %.1f".format(end / sec, n.first / sec))
                    end = maxOf(end, n.second)
                }
            }
        }
        println("NEVER SILENT: ${bad.size} holes in $pieces pieces"); assertTrue("${bad.size} in $pieces: ${bad.take(8)}", bad.isEmpty())
    }

    @Test fun `quarter tones never get western harmony, and a drum brings a beat`() {
        for (s in ScaleId.entries.filter { m -> m.maqam && m.cents.any { it % 100 != 0 } }) for (c in StyleCategory.entries) {
            val h = recipes.spec(recipes.feed(MusicRecipe(style(c = c), listOf(Core.GRAND_PIANO), scale = s), 1).request(0)).harmony
            assertTrue("$s in $c: $h", h == HarmonyId.MAQAM || h == HarmonyId.MODAL_DRONE)
        }
        val still = Styles.inCategory(StyleCategory.SPA).first { it.rhythm == RhythmId.NONE }
        repeat(10) { assertFalse(recipes.spec(recipes.feed(MusicRecipe(still.id, listOf(Core.HARP, Core.KIT_FRAME_DRUMS)), 1).request(it)).rhythm.still) }
    }

    @Test fun `a request alone recreates its proposal`() {
        for (r in requests) {
            val p = recipes.feed(r, 7).at(4)
            assertEquals(p, recipes.feed(r, 7).at(4))
            val a = recipes.compose(p.request)
            val b = Recipes(Styles, SynthBank, ProceduralComposer).compose(p.request)
            assertEquals(p.title, a.title)
            for (i in a.sections.indices.reversed()) assertEquals(sound(a.events(i)), sound(b.events(i)))
        }
    }
    private fun sound(e: List<NoteEvent>) = e.map { listOf(it.role, it.start, it.frames, it.pitch, it.velocity, it.articulation, it.glideFrom) }

    @Test fun `neighbours differ clearly and ten in a row cover the space`() {
        for (r in requests.filter { it.instruments.size != 1 || it.instruments[0] != Core.KIT_DARBUKA }) for (seed in 1L..5L) {
            val specs = (0 until 60).map { recipes.spec(recipes.feed(r, seed).request(it)) }
            for ((a, b) in specs.zipWithNext()) assertTrue("${r.instruments}: ${describe(a)} | ${describe(b)}", difference(a, b) >= 2)
            val lo = specs.minOf { it.bpmLow }; val hi = specs.maxOf { it.bpmLow }
            for (w in specs.windowed(10)) {
                val leaders = specs.map { it.instruments[Role.LEAD] }.toSet().size
                assertTrue("many lead", w.map { it.instruments[Role.LEAD] }.toSet().size >= minOf(leaders, 3))
                if (specs.all { it.rhythm == specs[0].rhythm }) assertTrue("tempo", w.map { ((it.bpmLow - lo) * 3 / (hi - lo + 1)) }.toSet().size == 3)
                assertTrue("keys", w.map { it.tonics to it.scale }.toSet().size >= minOf(3, specs.map { it.tonics to it.scale }.toSet().size))
                assertTrue("tunes", w.map { it.melody }.toSet().size >= minOf(2, specs.map { it.melody }.toSet().size))
                assertTrue("forms", w.map { it.form }.toSet().size >= minOf(2, specs.map { it.form }.toSet().size))
            }
        }
    }
    @Test fun `half stay in the scale of the style, the others visit relatives that suit it`() {
        fun scales(id: String, i: List<String> = emptyList()) = (1L..12L).flatMap { f -> (0 until 20).map { recipes.spec(recipes.feed(MusicRecipe(id, i), f).request(it)) } }
        for (r in requests) for (f in 1L..20L) assertEquals("the first one", recipes.scale(r), recipes.spec(recipes.feed(r, f).request(0)).scale)
        val cairo = scales("cairo-cafe", takht.instruments).map { it.scale }
        assertEquals(.5, cairo.count { it == ScaleId.BAYATI } / 240.0, .06)
        assertTrue("${cairo.toSet()}", cairo.toSet().size >= 8 && cairo.all { it.maqam })
        for (s in Styles.all) {
            val kin = (0 until 12).map { recipes.spec(recipes.feed(MusicRecipe(s.id), 5).request(it)) }
            for (k in kin) {
                if (s.energy > .55f && s.scale != ScaleId.SABA) assertNotEquals("${s.id} is no lament", ScaleId.SABA, k.scale)
                if (!s.scale.maqam && s.category != StyleCategory.HASIDIC && s.category != StyleCategory.MIDDLE_EASTERN && k.scale != s.scale) assertEquals("${s.id} keeps its harmony", s.harmony, k.harmony)
            }
        }
        for (s in listOf(ScaleId.SABA, ScaleId.HIJAZ)) (0 until 20).forEach { assertEquals(s, recipes.spec(recipes.feed(takht.copy(scale = s), 1).request(it)).scale) }
        // A piano has no quarter tones, so only the style itself or the listener may ask for them.
        assertTrue(scales("cairo-cafe", listOf(Core.GRAND_PIANO, Core.KIT_DARBUKA)).all { it.scale == ScaleId.BAYATI || !it.scale.quarterTones })
    }

    @Test fun `leaders come in no fixed order and the players share the tune in different ways`() {
        for (r in listOf(takht, requests[15], requests[18])) for (f in 1L..6L) {
            val a = (0 until 24).map { recipes.arrangement(recipes.feed(r, f).request(it)) }
            val lead = a.map { it.spec.instruments[Role.LEAD] }
            assertTrue("an order $lead", (1..4).none { p -> (p until 24).all { lead[it] == lead[it - p] } })
            assertTrue(a.map { it.cast }.toSet().size >= 4)
            for (w in a.windowed(6)) assertTrue(w.map { it.cast }.toSet().size >= 3)
        }
        val solo = (0 until 60).map { recipes.feed(takht, 2).request(it) }.first { recipes.arrangement(it).cast == Cast.SOLO_OPENING }
        val piece = recipes.compose(solo) as Ensemble; val partner = recipes.arrangement(solo).partner
        val opening = piece.sections.first { s -> piece.seated(s.index).any { it.second.role == Role.LEAD } }
        val first = piece.seated(opening.index).filter { it.second.role == Role.LEAD }.minByOrNull { it.second.start }!!
        assertEquals(partner, piece.chairs[first.first].spec.instrumentId)
    }

    @Test fun `a calm cafe style gets calm proposals`() {
        for (s in Styles.inCategory(StyleCategory.CAFE).filter { it.energy < .45f }) {
            val specs = (0 until 40).map { recipes.spec(recipes.feed(MusicRecipe(s.id, cafe.instruments), 3).request(it)) }
            val middle = specs.map { it.bpmLow }.sorted()[20]
            assertTrue("${s.id}: ${s.bpmLow}-${s.bpmHigh}, middle $middle", middle <= (s.bpmLow + s.bpmHigh) / 2)
        }
        val words = (0 until 40).map { recipes.feed(cafe.copy(styleId = "bossa-cafe"), 7).at(it).character.en }
        assertTrue("$words", words.count { it.startsWith("Lively") || it.startsWith("Brisk") || it.startsWith("Fast") } <= 6)
    }

    private fun describe(s: StyleSpec) = "${s.instruments} ${s.bpmLow} ${s.tonics} ${s.melody} ${s.accomp} ${s.form} ${s.energy}"

    /** How many things a listener would notice differ. */
    private fun difference(a: StyleSpec, b: StyleSpec): Int = listOf(
        a.instruments[Role.LEAD] != b.instruments[Role.LEAD], abs(a.bpmLow - b.bpmLow) >= .05 * a.bpmLow, a.tonics != b.tonics, a.melody != b.melody,
        a.accomp != b.accomp, a.form != b.form, abs(a.energy - b.energy) > .06, a.curve != b.curve,
    ).count { it }

    @Test fun `the tunes of a stream are different tunes`() {
        for (r in listOf(takht, cafe, requests[13])) {
            val prints = (0 until 24).map { Fingerprint.fingerprint(recipes.compose(recipes.feed(r, 3).request(it))) }
            for (i in prints.indices) for (j in 0 until i) if (prints[i].size > 20 && prints[j].size > 20) {
                val o = Fingerprint.overlap(prints[i], prints[j])
                assertTrue("${r.instruments} $j and $i share $o", o < .25)
            }
        }
    }

    @Test fun `relatives keep the character and bring new tunes`() {
        val p = recipes.feed(takht, 3).at(5)
        val feed = recipes.feed(takht, 3).moreLikeThis(p)
        assertEquals(p, feed.likeness)
        val was = recipes.spec(p.request)
        val tune = Fingerprint.fingerprint(recipes.compose(p.request))
        for (i in 0 until 12) {
            val q = feed.at(i)
            val s = recipes.spec(q.request)
            assertEquals(was.instruments, s.instruments); assertEquals(was.melody, s.melody); assertEquals(was.accomp, s.accomp); assertEquals(was.tonics, s.tonics); assertEquals(was.form, s.form)
            assertTrue(abs(s.bpmLow - was.bpmLow) <= .05 * was.bpmLow + 1)
            assertTrue(Fingerprint.overlap(tune, Fingerprint.fingerprint(recipes.compose(q.request))) < .25)
        }
        assertEquals(12, (0 until 12).map { feed.request(it).seed }.toSet().size)
    }

    @Test fun `characters read well in both languages`() {
        val lines = requests.flatMap { r -> (0 until 5).map { recipes.feed(r, 1).at(it) } }
        for (p in lines) {
            assertTrue(p.character.en, p.character.en.length in 8..115)
            assertTrue(p.character.he, p.character.he.none { it in 'a'..'z' })
        }
        java.io.File("build/proposals.txt").writeText(requests.joinToString("\n\n") { r ->
            "${recipes.name(r).en} | ${recipes.name(r).he} | ${r.styleId} ${r.scale ?: ""} ${r.rhythm ?: ""}\n" + (0 until 10).joinToString("\n") {
                val p = recipes.feed(r, 1).at(it); val s = recipes.spec(p.request)
                "  ${p.bpm} ${p.title.en} | ${p.character.en} | ${p.character.he} | ${s.rhythm} ${s.harmony} ${s.accomp} ${s.bass} ${s.form} ${p.instruments} + ${recipes.arrangement(p.request).let { a -> "${a.desks} ${a.cast} ${a.partner}" }}"
            }
        })
        assertEquals("Oud, Qanun and Darbuka", recipes.name(takht).en)
    }

    @Test fun `rendering many instruments can begin anywhere`() {
        val q = recipes.feed(requests[15], 99, 60).request(1)
        val piece = recipes.compose(q)
        val renderers = EnsembleRenderers(SynthRendererFactory)
        val all = FloatArray(2 * 60 * SAMPLE_RATE)
        assertEquals(60 * SAMPLE_RATE, renderers.create(piece, MixerState(), 0).render(all, 0, 60 * SAMPLE_RATE))
        for (at in longArrayOf(9L * SAMPLE_RATE, 31L * SAMPLE_RATE + 17)) {
            val part = FloatArray(2 * SAMPLE_RATE)
            renderers.create(piece, MixerState(), at).render(part, 0, SAMPLE_RATE)
            // The room of notes long gone is not rebuilt exactly, as with any piece.
            var diff = 0.0; var sum = 0.0
            for (i in part.indices) { val x = all[2 * at.toInt() + i]; diff += (x - part[i]).toDouble().let { it * it }; sum += x.toDouble() * x }
            assertTrue("at $at: ${diff / sum}", sum > 0 && diff / sum < .02)
        }
    }
}
