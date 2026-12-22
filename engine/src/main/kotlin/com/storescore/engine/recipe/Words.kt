package com.storescore.engine.recipe

import com.storescore.engine.catalog.MusicTerms
import com.storescore.engine.model.*

/** What a proposal is like, said the way a person would introduce it. */
internal object Words {
    private val KEYS = listOf(
        L10n("C", "דו"), L10n("D flat", "רה במול"), L10n("D", "רה"), L10n("E flat", "מי במול"), L10n("E", "מי"), L10n("F", "פה"),
        L10n("F sharp", "פה דיאז"), L10n("G", "סול"), L10n("A flat", "לה במול"), L10n("A", "לה"), L10n("B flat", "סי במול"), L10n("B", "סי"),
    )

    private val PROPER = setOf(
        "turkish", "persian", "afghan", "yemenite", "bedouin", "iraqi", "black", "sea", "eastern", "arabic", "sufi", "irish", "english", "french", "greek", "celtic", "alpine",
        "renaissance", "flamenco", "bossa", "hawaiian", "balkan", "mizrahi", "khaliji", "g",
    )

    /** An instrument inside a sentence: "oud", "Turkish oud", without the explanation in brackets. */
    fun inline(name: L10n): L10n = L10n(
        plain(name.en).split(' ').joinToString(" ") { if (it.lowercase() in PROPER) it else it.lowercase() }, plain(name.he),
    )

    private fun plain(s: String) = s.substringBefore(" (").trim()

    /** "Oud, Qanun and Darbuka" */
    fun list(names: List<L10n>): L10n {
        val n = names.map { L10n(plain(it.en), plain(it.he)) }
        if (n.size <= 1) return n.firstOrNull() ?: L10n("", "")
        val last = n.last()
        // A single leading vav is doubled after the conjunction, as Hebrew spelling requires.
        val and = if (last.he[0] == 'ו' && last.he.getOrNull(1) != 'ו') "וו" + last.he.drop(1) else "ו" + (if (last.he[0] in 'א'..'ת') "" else "-") + last.he
        return L10n(n.dropLast(1).joinToString(", ") { it.en } + " and " + last.en, n.dropLast(1).joinToString(", ") { it.he } + " " + and)
    }

    fun tempo(pulse: Float): L10n = when {
        pulse < 48 -> L10n("Very slow", "איטי מאוד"); pulse < 66 -> L10n("Slow", "איטי"); pulse < 82 -> L10n("Unhurried", "מתון"); pulse < 94 -> L10n("Easy-going", "נינוח")
        pulse < 106 -> L10n("Flowing", "זורם"); pulse < 118 -> L10n("Upbeat", "קצבי"); pulse < 132 -> L10n("Lively", "תוסס"); pulse < 150 -> L10n("Brisk", "נמרץ")
        else -> L10n("Fast", "מהיר")
    }

    fun manner(m: MelodyId): L10n = when (m) {
        MelodyId.LYRICAL -> L10n("singing", "שירתי"); MelodyId.SPARSE -> L10n("airy", "מרווח"); MelodyId.RIFF -> L10n("driven by a riff", "עם ריף חוזר")
        MelodyId.HOOK -> L10n("catchy", "קליט"); MelodyId.BEBOP -> L10n("nimble", "וירטואוזי"); MelodyId.BLUES_LICKS -> L10n("bluesy", "בלוזי")
        MelodyId.ARPEGGIO_TUNE -> L10n("rippling", "גלי"); MelodyId.CLASSICAL_PERIOD -> L10n("graceful", "חינני"); MelodyId.BAROQUE_SPIN -> L10n("spinning", "מסתלסל")
        MelodyId.MINIMAL_CELLS -> L10n("hypnotic", "מהפנט"); MelodyId.ORNAMENTED -> L10n("ornamented", "מסולסל"); MelodyId.TAQSIM -> L10n("improvising", "מאלתר")
        MelodyId.NIGUN -> L10n("like a nigun", "כמו ניגון"); MelodyId.KLEZMER -> L10n("klezmer-like", "כליזמרי"); MelodyId.FOLK_DANCE -> L10n("dancing", "ריקודי")
        MelodyId.CHANT -> L10n("chanting", "מתנגן כתפילה"); MelodyId.PLAYFUL -> L10n("playful", "שובב"); MelodyId.CALL_RESPONSE -> L10n("conversational", "בשאלה ותשובה")
        MelodyId.AMBIENT_TONES -> L10n("floating", "מרחף")
    }

    /** "Bayati on D", "D minor" */
    fun scale(s: ScaleId, tonic: Int): L10n {
        val key = KEYS[Math.floorMod(tonic, 12)]
        val name = MusicTerms.scale(s)
        if (s == ScaleId.MAJOR || s == ScaleId.MINOR) return L10n("${key.en} ${name.en.lowercase()}", "${key.he} ${name.he}")
        val en = name.en.removePrefix("Maqam ").removeSuffix(" (Freygish)"); val he = name.he.removePrefix("מקאם ").removeSuffix(" (פרייגיש)")
        // These start on a quarter tone; the nearest key name would be wrong.
        if (s == ScaleId.SIKAH || s == ScaleId.HUZAM || s == ScaleId.IRAQ) return L10n(en, he)
        if (s == ScaleId.BLUES) return L10n("blues in ${key.en}", "בלוז על ${key.he}")
        if (s.maqam || s in OWN_NAME) return L10n("$en on ${key.en}", "$he על ${key.he}")
        return L10n("${key.en} ${en.replaceFirstChar { it.lowercase() }}", "${key.he} $he")
    }

    private val OWN_NAME = setOf(ScaleId.HIRAJOSHI, ScaleId.IN_SCALE, ScaleId.PELOG_LIKE, ScaleId.AHAVA_RABA, ScaleId.MI_SHEBERACH, ScaleId.ADONAI_MALACH, ScaleId.MAGEN_AVOT)

    fun character(spec: StyleSpec, bpm: Int, tonic: Int, leader: InstrumentInfo?, partner: InstrumentInfo?, cast: Cast, alone: Boolean): L10n {
        val pulse = (if (spec.rhythm.inThree && spec.rhythm.unit == 8) bpm * 2f / 3f else bpm.toFloat()) *
            // How fast music feels is also a matter of how much it pushes.
            (.72f + .5f * spec.energy)
        val tempo = tempo(pulse)
        if (leader == null) return MusicTerms.rhythm(spec.rhythm).let { L10n("${tempo.en}, ${it.en}", "${tempo.he}, ${it.he}") }
        val taqsim = spec.form == FormId.TAQSIM_THEN_TUNE && cast != Cast.SOLO_OPENING
        val manner = manner(spec.melody); val who = inline(leader.name); val key = scale(spec.scale, tonic)
        val other = partner?.let { inline(it.name) }
        val players = when {
            alone -> L10n("", "")
            other == null || !cast.needsPartner -> L10n("${who.en} leads, ", "בהובלת ${who.he}, ")
            cast == Cast.UNISON -> L10n("${who.en} and ${other.en} in unison, ", "${list(listOf(who, other)).he} יחד, ")
            cast == Cast.DIALOGUE -> L10n("${who.en} and ${other.en} in dialogue, ", "דו-שיח של ${list(listOf(who, other)).he}, ")
            else -> L10n("${other.en} opens, ${who.en} leads, ", "פתיחה של ${other.he}, בהובלת ${who.he}, ")
        }
        return L10n(
            tempo.en + (if (taqsim) ", opening with a taqsim, " else " and ${manner.en}, ") + "${players.en}${key.en}",
            tempo.he + (if (taqsim) ", פותח בתקסים, " else ", ${manner.he}, ") + "${players.he}${key.he}",
        )
    }
}
