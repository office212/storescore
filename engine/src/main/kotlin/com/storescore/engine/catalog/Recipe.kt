package com.storescore.engine.catalog

import com.storescore.engine.model.AccompId
import com.storescore.engine.model.BassId
import com.storescore.engine.model.EnergyCurve
import com.storescore.engine.model.FormId
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.Role
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import java.util.EnumMap

/** Percent values: energy, density, ornament, color, space. */
internal class Dial(val e: Int, val d: Int, val o: Int, val c: Int, val s: Int)
internal fun x(e: Int, d: Int, o: Int, c: Int, s: Int) = Dial(e, d, o, c, s)

/** An ensemble. In a variation, unnamed roles keep the base band's player. */
internal class Band(val ins: Map<Role, String>, val without: Set<Role> = emptySet(), val label: L10n? = null, val key: String? = null) {
    infix fun no(r: Role) = Band(ins, without + r, label, key)
    fun named(en: String, he: String) = Band(ins, without, L10n(en, he), key)
    /** Another player took over; the style keeps the id it had, because favourites, programs and certificates point to it. */
    infix fun was(en: String) = Band(ins, without, label, en)
    val lead: String get() = ins.getValue(Role.LEAD)
}

private fun parts(ld: String?, co: String?, ch: String?, arp: String?, pad: String?, bs: String?, dr: String?, pc: String?): Map<Role, String> {
    val m = EnumMap<Role, String>(Role::class.java)
    ld?.let { m[Role.LEAD] = it }; co?.let { m[Role.COUNTER] = it }; ch?.let { m[Role.CHORDS] = it }; arp?.let { m[Role.ARP] = it }
    pad?.let { m[Role.PAD] = it }; bs?.let { m[Role.BASS] = it }; dr?.let { m[Role.DRUMS] = it }; pc?.let { m[Role.PERC] = it }
    return m
}

internal fun v(
    ld: String, ch: String? = null, bs: String? = null, dr: String? = null, pc: String? = null,
    co: String? = null, arp: String? = null, pad: String? = null,
) = Band(parts(ld, co, ch, arp, pad, bs, dr, pc))

/** The character a feel gives a recipe: its name, how it moves the dials, and a sentence for the description. */
internal class Turn(
    val en: String, val he: String, val sayEn: String, val sayHe: String, val tempo: Float = 1f,
    val e: Int = 0, val d: Int = 0, val o: Int = 0, val c: Int = 0, val s: Int = 0, val adds: String = "", val drops: String = "",
)

/** A turn applied to one recipe with the arranger's concrete changes. */
internal class Feel(
    val turn: Turn, val s: ScaleId?, val h: HarmonyId?, val r: RhythmId?, val m: MelodyId?, val a: AccompId?, val b: BassId?,
    val f: FormId?, val c: EnergyCurve?, val sw: Float?, val ins: Map<Role, String>, val without: Set<Role> = emptySet(),
) {
    infix fun no(x: Role) = Feel(turn, s, h, r, m, a, b, f, c, sw, ins, without + x)
}

internal fun q(
    turn: Turn, s: ScaleId? = null, h: HarmonyId? = null, r: RhythmId? = null, m: MelodyId? = null, a: AccompId? = null, b: BassId? = null,
    f: FormId? = null, c: EnergyCurve? = null, sw: Float? = null,
    ch: String? = null, bs: String? = null, dr: String? = null, pc: String? = null, co: String? = null, arp: String? = null, pad: String? = null,
) = Feel(turn, s, h, r, m, a, b, f, c, sw, parts(null, co, ch, arp, pad, bs, dr, pc))

/** A family of styles: one recipe with the ensembles and feels that suit it. [plainIds] are the ensembles without any added feel. */
class StyleFamily internal constructor(val id: String, val category: StyleCategory, val name: L10n, val styleIds: List<String>, val plainIds: List<String>)

internal class CategoryBook(private val category: StyleCategory, private val out: MutableList<StyleSpec>, private val families: MutableList<StyleFamily>) {

    fun base(
        slug: String, en: String, he: String, dEn: String, dHe: String,
        s: ScaleId, h: HarmonyId, r: RhythmId, bpm: IntRange, m: MelodyId, a: AccompId, b: BassId, f: FormId, c: EnergyCurve,
        dial: Dial, moods: String, band: Band, vars: List<Band>, feels: List<Feel>, sw: Float = 0f, keys: List<Int> = emptyList(),
    ) {
        val ids = ArrayList<String>(); val plain = ArrayList<String>()
        for (variant in listOf<Band?>(null) + vars) for (feel in listOf<Feel?>(null) + feels) {
            val t = feel?.turn
            val rhythm = feel?.r ?: r
            var bass = feel?.b ?: b
            var accomp = feel?.a ?: a

            val ins = EnumMap<Role, String>(Role::class.java)
            ins.putAll(band.ins)
            variant?.let { ins.putAll(it.ins); ins.keys.removeAll(it.without) }
            feel?.let {
                // Replacing a player needs that player on stage; colour parts may join.
                for ((role, id) in it.ins) if (role in ins || role == Role.PAD || role == Role.COUNTER || role == Role.ARP || role == Role.PERC) ins[role] = id
                ins.keys.removeAll(it.without)
            }
            if (rhythm == RhythmId.NONE || rhythm == RhythmId.NONE_3 || rhythm == RhythmId.RUBATO) { ins.remove(Role.DRUMS); ins.remove(Role.PERC) }
            if (Role.BASS !in ins) bass = BassId.NONE else if (bass == BassId.NONE) ins.remove(Role.BASS)
            if (Role.CHORDS !in ins && Role.ARP !in ins) accomp = AccompId.NONE
            else if (accomp == AccompId.NONE) { ins.remove(Role.CHORDS); ins.remove(Role.ARP) }

            val bandName = variant?.let { it.label ?: Voices.of(it.lead).let { w -> L10n(w.shortEn, w.shortHe) } }
            val id = buildString {
                append(slug)
                bandName?.let { append('_').append(slugOf(variant.key ?: it.en)) }
                t?.let { append('_').append(slugOf(it.en)) }
            }
            val name = L10n(
                buildString { append(en); bandName?.let { append(", ").append(it.en) }; t?.let { append(", ").append(it.en) } },
                buildString { append(he); bandName?.let { append(", ").append(it.he) }; t?.let { append(", ").append(it.he) } },
            )
            val tempo = t?.tempo ?: 1f
            val energy = pct(dial.e + (t?.e ?: 0))
            out += StyleSpec(
                id = id, category = category, name = name,
                description = describe(ins, t, dEn, dHe),
                scale = feel?.s ?: s, harmony = feel?.h ?: h, rhythm = rhythm,
                bpmLow = Math.round(bpm.first * tempo), bpmHigh = Math.round(bpm.last * tempo), swing = feel?.sw ?: sw,
                melody = feel?.m ?: m, accomp = accomp, bass = bass, form = feel?.f ?: f, curve = feel?.c ?: c,
                energy = energy, density = pct(dial.d + (t?.d ?: 0)), ornament = pct(dial.o + (t?.o ?: 0)),
                color = pct(dial.c + (t?.c ?: 0)), space = pct(dial.s + (t?.s ?: 0)),
                instruments = ins, tonics = keys, tags = moodTags(moods, t),
            )
            ids += id
            if (feel == null) plain += id
        }
        families += StyleFamily(slug, category, L10n(en, he), ids, plain)
    }

    private val tagCache = HashMap<String, List<String>>()
    private fun moodTags(own: String, t: Turn?): List<String> = tagCache.getOrPut(own + "|" + (t?.en ?: "")) {
        val set = LinkedHashSet(own.split(' '))
        t?.let { if (it.drops.isNotEmpty()) set.removeAll(it.drops.split(' ').toSet()); if (it.adds.isNotEmpty()) set.addAll(it.adds.split(' ')) }
        set.toList()
    }

    private var lastIns: Map<Role, String>? = null
    private var lastPlayers = L10n("", "")

    private fun describe(ins: Map<Role, String>, t: Turn?, dEn: String, dHe: String): L10n {
        // Neighbouring feels usually share the ensemble.
        if (ins != lastIns) { lastPlayers = players(ins); lastIns = ins }
        val p = lastPlayers
        return if (t == null) L10n(p.en + dEn, p.he + dHe) else L10n(p.en + t.sayEn + ORIGIN_EN + dEn, p.he + t.sayHe + ORIGIN_HE + dHe)
    }

    private fun players(ins: Map<Role, String>): L10n {
        val lead = Voices.of(ins.getValue(Role.LEAD))
        val rest = ORDER.mapNotNull { ins[it] }.distinct().filter { it != ins[Role.LEAD] }.map(Voices::of)
        val en = StringBuilder(); val he = StringBuilder()
        if (rest.isEmpty()) {
            en.append("Solo ").append(lead.en); he.append(lead.he).append(" סולו")
        } else {
            en.append(lead.en); en.setCharAt(0, en[0].uppercaseChar()); en.append(" with ")
            he.append(lead.he).append(" עם ")
            rest.forEachIndexed { i, w ->
                val last = i == rest.size - 1 && i > 0
                if (last) { en.append(" and "); he.append(" ו") } else if (i > 0) { en.append(", "); he.append(", ") }
                // A single leading vav is doubled after the conjunction, as Hebrew spelling requires.
                if (last && w.he[0] == 'ו' && w.he[1] != 'ו') he.append('ו')
                en.append(w.en); he.append(w.he)
            }
        }
        en.append(". "); he.append(". ")
        return L10n(en.toString(), he.toString())
    }

    private companion object {
        // The family sentence describes the plain recipe; a feel may well have changed what it says.
        const val ORIGIN_EN = " Original: "
        const val ORIGIN_HE = " במקור: "
        val ORDER = listOf(Role.COUNTER, Role.CHORDS, Role.ARP, Role.PAD, Role.BASS, Role.DRUMS, Role.PERC)
        fun pct(v: Int): Float = v.coerceIn(3, 97) / 100f
        fun slugOf(s: String): String = buildString {
            for (c in s) if (c in 'a'..'z' || c in '0'..'9') append(c) else if (c in 'A'..'Z') append(c + 32) else if (c == ' ' || c == '-') append('-')
        }
    }
}

/** The shared vocabulary of feels. Each recipe chooses only those that make sense for it and says what changes musically. */
internal object T {
    val EVENING = Turn("evening", "לעת ערב", "Slower and softer, for the evening hours.", "איטי ורך יותר, לשעות הערב.", .87f, -8, -8, 0, 5, 6, "calm", "energetic bright")
    val MORNING = Turn("morning", "אור בוקר", "Lighter and a little brisker, for the start of the day.", "קליל ומעט זריז יותר, לפתיחת היום.", 1.1f, 5, 3, 0, -5, -5, "bright", "mysterious")
    val SUNNY = Turn("sunny", "יום שמש", "Brighter and quicker, for a busy sunny day.", "מואר ומהיר יותר, ליום שמש עמוס.", 1.13f, 10, 6, 0, -5, -8, "bright", "calm wistful")
    val SLOW = Turn("slow", "בנחת", "A slow, unhurried reading.", "ביצוע איטי, בלי למהר.", .8f, -12, -12, 0, 0, 10, "calm", "energetic")
    val LIVELY = Turn("lively", "בתנופה", "Faster and fuller, with more drive.", "מהיר ומלא יותר, עם תנופה.", 1.15f, 14, 10, 5, 0, -8, "energetic", "calm dreamy focus")
    val QUIET = Turn("quiet", "בשקט", "Pared down and quiet, easy to talk over.", "מצומצם ושקט, נוח לשיחה.", .91f, -12, -12, -5, 0, 5, "calm", "energetic festive")
    val NIGHT = Turn("night", "שעת לילה", "Late, dim and spacious.", "מאוחר, אפלולי ומרווח.", .85f, -10, -10, 0, 10, 12, "calm mysterious", "bright energetic")
    val RAINY = Turn("rainy day", "ביום גשום", "Slower and a little wistful, for a grey day.", "איטי ומעט נוגה, ליום אפור.", .88f, -10, -5, 0, 5, 10, "wistful calm", "bright energetic")
    val CANDLE = Turn("candlelit", "לאור נרות", "Tender and slow, for tables of two.", "עדין ואיטי, לשולחנות של שניים.", .86f, -10, -8, 4, 8, 8, "romantic calm", "energetic")
    val DREAMY = Turn("dreamy", "כמו בחלום", "Slow and floating, with a long echo.", "איטי ומרחף, עם הד ארוך.", .84f, -12, -12, 0, 6, 20, "dreamy calm", "energetic")
    val FLOWING = Turn("flowing", "בזרימה", "A rolling accompaniment keeps it moving.", "ליווי מתגלגל שומר על תנועה.", 1f, 3, 5, 0, 0, 4)
    val MINOR = Turn("in minor", "במינור", "Turns to the minor side.", "עובר לצד המינורי.", 1f, -4, 0, 0, 3, 4, "wistful", "bright")
    val MAJOR = Turn("in major", "במז'ור", "Turns to the major side.", "עובר לצד המז'ורי.", 1f, 4, 0, 0, 0, -2, "bright", "wistful mysterious")
    val MODAL = Turn("modal", "בגוון מודאלי", "Open modal harmony instead of strong cadences.", "הרמוניה מודאלית פתוחה במקום סיומים חזקים.", 1f, -3, -3, 0, 6, 6, "mysterious")
    val BLUESY = Turn("bluesy", "בנגיעת בלוז", "Leans on blue notes and a blues form.", "נשען על צלילי בלוז ועל מבנה בלוז.", .94f, 3, 0, 6, 5, 0, "groovy")
    val WALTZ = Turn("waltz", "בקצב ואלס", "Re-imagined in three-four time.", "אותו עולם במשקל שלושה רבעים.", 1f, 0, 0, 2, 0, 3, "romantic")
    val SIX = Turn("in six", "במשקל שש", "Rocks gently in six-eight.", "מתנדנד בעדינות בשש שמיניות.", 1f, 0, 0, 0, 0, 4, "warm")
    val LATIN = Turn("latin", "בקצב לטיני", "Moves to a latin groove.", "עובר למקצב לטיני.", 1f, 6, 3, 0, 0, 0, "groovy")
    val SWING = Turn("swung", "בסווינג", "Swung eighths and a walking pulse.", "שמיניות בסווינג ודופק מהלך.", 1f, 5, 4, 3, 5, 0, "groovy")
    val HALF = Turn("half-time", "בחצי קצב", "The beat drops to half-time.", "הביט יורד לחצי מהירות.", .92f, -8, -4, 0, 0, 6, "calm", "energetic")
    val FREE = Turn("free time", "במקצב חופשי", "No beat, only breath and phrasing.", "בלי ביט, רק נשימה ומשפטים.", .9f, -14, -8, 6, 4, 12, "calm dreamy", "energetic groovy festive")
    val DANCE = Turn("dance", "לריקוד", "A clearer dance beat and more lift.", "ביט ריקודי ברור יותר ויותר אנרגיה.", 1.12f, 16, 8, 0, 0, -6, "energetic", "calm dreamy focus")
    val GROOVE = Turn("groove", "עם גרוב", "A deeper pocket in bass and drums.", "בס ותופים עם יותר גרוב.", .95f, 6, 2, 0, 3, -3, "groovy", "calm")
    val BUILD = Turn("slow build", "בבנייה איטית", "Starts sparse and fills up layer by layer.", "מתחיל דליל ומתמלא שכבה אחר שכבה.", 1.05f, 2, 0, 0, 0, 4)
    val FOCUS = Turn("focus", "לריכוז", "Fewer melodic surprises, steady and even.", "פחות הפתעות במנגינה, יציב ואחיד.", .93f, -8, -10, -8, 0, 0, "focus calm", "energetic festive playful")
    val DEEP = Turn("deep", "לעומק", "Lower, darker and more hypnotic.", "נמוך, כהה ומהפנט יותר.", .93f, -5, -10, 0, 6, 10, "mysterious", "bright")
    val MINIMAL = Turn("minimal", "במינימליזם", "Small repeating cells that change slowly.", "תאים קטנים שחוזרים ומשתנים לאט.", .95f, -6, 0, -10, 0, 4, "focus")
    val FESTIVE = Turn("festive", "באווירת חג", "Faster and celebratory.", "מהיר וחגיגי.", 1.13f, 15, 8, 6, 0, -4, "festive energetic", "calm wistful")
    val RICH = Turn("lush", "בגוון עשיר", "Richer chords and smoother inner voices.", "אקורדים עשירים וקולות פנימיים חלקים.", .96f, 0, -2, 0, 18, 2, "elegant")
    val VARIED = Turn("variations", "עם וריאציות", "One theme, reshaped again and again.", "נושא אחד שמתחדש בכל סיבוב.", 1.07f, 3, 6, 10, 4, 0)
    val STEPPING = Turn("marching", "בצעד קצוב", "A steady marching step underneath.", "מתחת נשמע צעד קצוב ויציב.", 1.06f, 8, 0, 0, -4, -4)
    val AFRO = Turn("afro", "בקצב אפריקאי", "Interlocking African rhythms.", "מקצבים אפריקאיים משתלבים.", 1f, 8, 4, 0, 0, 0, "groovy energetic")
    val ELECTRIC = Turn("electronic", "בגוון אלקטרוני", "The same tune over an electronic bed.", "אותה רוח על מצע אלקטרוני.", 1f, 4, 0, -4, 0, 6, "groovy")
    val PLUCKED = Turn("staccato", "בסטקטו", "Short, light notes and plenty of air.", "צלילים קצרים וקלילים והרבה אוויר.", 1.06f, 4, 4, -4, 0, -8, "playful")

    /** Moves the recipe to another maqam. */
    fun maqam(en: String, he: String, tempo: Float = 1f) =
        Turn(if (en.length > 7) en else "in $en", if (he.length > 7) he else "מקאם $he", "Set in maqam $en.", "במקאם $he.", tempo, 0, 0, 3, 0, 2)
    /** Moves the recipe to another mode. */
    fun mode(en: String, he: String, tempo: Float = 1f) =
        Turn("in $en", "ב$he", "Set in $en.", "ב$he.", tempo, 0, 0, 3, 0, 2)
    val TWO_STEP = Turn("two-step", "בצעד כפול", "A quick two-step for the dance floor.", "צעד כפול ומהיר לרחבת הריקודים.", 1.1f, 6, 4, 0, 0, -2, "energetic")
    fun walking(tempo: Float) = Turn("walking", "בהליכה איטית", "A slow walking beat joins in.", "דופק של הליכה איטית מצטרף.", tempo, 6, 2, 0, 0, -6)
    fun drum(tempo: Float) = Turn("slow drum", "עם תוף איטי", "A slow drum joins and gives it a pulse.", "תוף איטי מצטרף ונותן דופק.", tempo, 8, 3, 0, 0, -6)
    /** Puts the recipe on another rhythm. */
    fun on(en: String, he: String, tempo: Float = 1f, e: Int = 4) =
        Turn("on $en", "במקצב $he", "Carried by the $en rhythm.", "על מקצב $he.", tempo, e, 0, 0, 0, 0)
}
