package com.storescore.engine.share

import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.ScaleId
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Validation
import com.storescore.engine.synth.SynthBank
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class LinkTest {
    private val recipes = Recipes(Styles, SynthBank, ProceduralComposer)
    private fun music(q: String) = Link.read(q).shared as Shared.Music

    @Test fun `everything a link can say arrives`() {
        val r = Link.read("https://office212.github.io/storescore/app/?style=cairo-cafe&with=oud,ney&scale=hijaz-kar&rhythm=maqsum&bpm=84&energy=0.4&minutes=3&seed=7&track=2")
        assertEquals(Shared.Music(MusicRecipe("cairo-cafe", listOf("oud", "ney"), ScaleId.HIJAZ_KAR, RhythmId.MAQSUM, 84, .4f), 7, 180, 1), r.shared)
        assertTrue(r.missed.isEmpty())
    }

    @Test fun `what is written is read again`() {
        for (m in listOf(
            Shared.Music(MusicRecipe("cairo-cafe", listOf("oud", "ney"), ScaleId.IN_SCALE, RhythmId.SLOW_6_8, 84, .37f), -9023372036854775807, 210, 4, 12),
            Shared.Music(MusicRecipe("bossa-cafe"), 0, 3600), music("style=bossa-cafe"),
        )) assertEquals(m, Link.read(Link.of(m)).shared)
        assertEquals("style=bossa-cafe&minutes=4", Link.of(music("minutes=4&style=Bossa-Cafe")))
    }

    @Test fun `a link without a seed is the same music for everybody, and another wish another music`() {
        assertEquals(music("style=bossa-cafe&with=piano"), music("with=grand+piano&style=bossa-cafe&utm_source=x"))
        assertNotEquals(music("style=bossa-cafe").seed, music("style=bossa-cafe&bpm=100").seed)
        assertEquals(music("style=bossa-cafe&seed=morning"), music("style=bossa-cafe&seed=Morning"))
        assertNotEquals(music("style=bossa-cafe&seed=morning").seed, music("style=bossa-cafe&seed=evening").seed)
        // Links live long, so this must never change.
        assertEquals(LONG_AGO, music("style=bossa-cafe").seed)
    }

    @Test fun `words are enough`() {
        fun first(q: String) = Styles.get(music(q).recipe.styleId)
        assertTrue("oud" in first("style=calm%20oud%20cafe").instruments.values)
        assertTrue(first("style=%D7%A2%D7%95%D7%93%20%D7%A8%D7%92%D7%95%D7%A2").instruments.values.contains("oud"))
        val r = Link.read("style=jazz+qqqqq+piano&with=saxofone,sax,piano,xyzzy&scale=Maqam+Rast&rhythm=bossa nova&bpm=9999&energy=30%25&minutes=0.1")
        assertEquals(setOf("qqqqq", "xyzzy"), r.missed.toSet() - "saxofone")
        val m = r.shared as Shared.Music
        assertEquals("grand_piano", m.recipe.instruments.last()); assertEquals(ScaleId.RAST, m.recipe.scale); assertEquals(RhythmId.BOSSA, m.recipe.rhythm)
        assertEquals(200, m.recipe.bpm); assertEquals(.3f, m.recipe.energy); assertEquals(60, m.lengthSec)
        // The players alone choose a style in which they play.
        assertTrue(first("with=oud,qanun").instruments.values.containsAll(listOf("oud", "qanun")))
        assertNull(Link.read("lang=he").shared); assertFalse(Link.has("?lang=he")); assertTrue(Link.has("?lang=he&style=x"))
        assertNull(Link.read("style=qqqq").shared)
    }

    @Test fun `every id finds itself, and every name its own kind`() {
        for (i in SynthBank.all) { assertEquals(i.id, Link.instrument(i.id)); assertNotNull(i.name.en, Link.instrument(i.name.en)); assertEquals(i.name.he, Link.instrument(i.name.he), Link.instrument(Link.instrument(i.name.he)!!)) }
        for (s in ScaleId.entries) assertEquals(s, Link.scale(Link.idOf(s))); for (r in RhythmId.entries) assertEquals(r, Link.rhythm(Link.idOf(r)))
        for ((said, meant) in mapOf("piano" to "grand_piano", "guitar" to null, "Violin" to "violin", "darbuka" to "kit_darbuka", "כינור" to "violin", "עוד" to "oud", "drums" to "kit_acoustic", "double bass" to "upright_bass"))
            if (meant != null) assertEquals(said, meant, Link.instrument(said)) else assertNotNull(said, Link.instrument(said))
    }

    @Test fun `the piece is the one in the stream`() {
        val m = music("style=cairo-cafe&with=oud,ney&seed=7&track=2&minutes=3")
        assertEquals(recipes.feed(m.recipe, 7, 180).request(1), recipes.feed(m).request(m.index)); assertEquals("An Hour in the Courtyard", recipes.feed(m).at(m.index).title.en)
        val like = recipes.feed(m).moreLikeThis(recipes.feed(m).at(1)); val back = Link.read(Link.of(Shared.Music(like.recipe, like.seed, like.lengthSec, 3, like.like!!.seed))).shared as Shared.Music
        assertEquals(like.request(3), recipes.feed(back).request(back.index))
    }

    @Test fun `a day, and a week with its own hours`() {
        val preset = Presets.all.first().id
        val r = Link.read("day=08:00-bossa-cafe,12:00-$preset,1730=oud+cafe,22:00&fri=8-bossa-cafe,14:30&sat=closed&name=Cafe+Noa")
        val w = (r.shared as Shared.Days).week
        assertTrue(r.missed.toString(), r.missed.isEmpty()); assertEquals("Cafe Noa", w.name); assertEquals(emptyList<Any>(), Validation.check(w))
        assertNull(w.days[DayOfWeek.SATURDAY]); assertEquals(LocalTime.of(14, 30), w.days.getValue(DayOfWeek.FRIDAY).closesAt)
        val monday = w.days.getValue(DayOfWeek.MONDAY)
        assertEquals(listOf(8 * 60, 12 * 60, 17 * 60 + 30), monday.blocks.map { it.start.hour * 60 + it.start.minute }); assertEquals(LocalTime.of(22, 0), monday.closesAt)
        assertTrue((monday.blocks[1].content as BlockContent.OfItem).item is PlayItem.Preset)
        assertEquals(w, (Link.read("?day=08:00-bossa-cafe,12:00-$preset,1730=oud+cafe,22:00&fri=8-bossa-cafe,14:30&sat=closed&name=Cafe+Noa").shared as Shared.Days).week)
    }

    @Test fun `a night, a day without an end, and nonsense`() {
        fun day(t: String) = Link.read("day=$t").let { r -> (r.shared as Shared.Days?)?.week?.also { assertEquals(emptyList<Any>(), Validation.check(it)) }?.days?.get(DayOfWeek.MONDAY) }
        val bar = day("18:00-jazz,23:00-deep house,02:00")!!
        assertTrue(bar.closesNextDay); assertEquals(LocalTime.of(2, 0), bar.closesAt)
        assertEquals(LocalTime.of(22, 0), day("9-jazz")!!.closesAt); assertTrue(day("9-jazz,24:00")!!.closesNextDay)
        assertEquals(1, day("9-jazz,25:00-pop,12:99-pop,x,20:00")!!.blocks.size)
        for (t in listOf("", "closed", "25:00", "9-qqqq", "jazz")) assertNull(t, day(t))
    }

    @Test fun `an assistant gets answers it can use`() {
        val guide = Guide(recipes)
        val found = guide.find("calm oud blubb"); val styles = found.getValue("styles").jsonArray
        assertTrue(styles.size in 5..12); assertTrue(styles.all { Styles.find(it.jsonObject.getValue("id").jsonPrimitive.content) != null })
        assertEquals("oud", found.getValue("instruments").jsonArray[0].jsonObject.getValue("id").jsonPrimitive.content); assertEquals("""["blubb"]""", found.getValue("not_understood").toString())
        val wish = buildJsonObject { put("style", "calm oud & ney"); putJsonArray("instruments") { add("oud"); add("violin") }; put("minutes", 2); put("bpm", null as String?) }
        val a = guide.about(Guide.query(wish)); assertEquals(120, a.getValue("seconds").jsonPrimitive.int)
        // The link in the answer holds what the answer says.
        assertEquals(a, guide.about(a.getValue("link").jsonPrimitive.content))
        assertTrue("error" in guide.about("lang=he")); assertTrue(guide.options().getValue("scales").jsonObject.size == ScaleId.entries.size)
        val day = guide.about("day=08:00 bossa cafe,20:00"); assertEquals("https://office212.github.io/storescore/app/?day=08:00+bossa+cafe,20:00", day.getValue("link").jsonPrimitive.content); assertEquals(7, day.getValue("days").jsonObject.size)
    }

    @Test fun `no text makes it stumble`() {
        val rng = com.storescore.engine.model.Rng(5); val pieces = listOf("style=", "with=", "day=", "%", "%4", "%D7", "+", "&", "=", ",", "8:00-", "jazz", "עוד", "😀", "-", "99999999999999999999", "NaN", "Infinity", "minutes=", "bpm=", "track=", "seed=", "\u0000")
        repeat(3000) { val q = List(1 + rng.nextInt(7)) { pieces[rng.nextInt(pieces.size)] }.joinToString(""); (Link.read(q).shared as? Shared.Music)?.let { m -> assertEquals(q, m, Link.read(Link.of(m)).shared) } }
    }

    /** If this fails: ./gradlew :engine:cli --args="catalog $PWD/skills/storescore/catalog" */
    @Test fun `the catalog that assistants read is the one of this version`() {
        for ((name, text) in CatalogFiles.all()) assertEquals(name, text, java.io.File("../skills/storescore/catalog/$name").readText())
        assertTrue(CatalogFiles.families() in java.io.File("../README.md").readText())
    }

    private companion object { const val LONG_AGO = 6967278681739981916 }
}
