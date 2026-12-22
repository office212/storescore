package com.storescore.engine.catalog

import com.storescore.engine.model.L10n
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import java.text.Normalizer

/** Empty sets mean "any". Within a set any match is enough, except [instruments], where all must be present. */
data class StyleFilters(
    val categories: Set<StyleCategory> = emptySet(),
    val moods: Set<Mood> = emptySet(),
    val tempo: Set<TempoClass> = emptySet(),
    val instruments: Set<String> = emptySet(),
) {
    fun accepts(s: StyleSpec): Boolean =
        (categories.isEmpty() || s.category in categories) &&
            (moods.isEmpty() || moods.any { it.key in s.tags }) &&
            (tempo.isEmpty() || TempoClass.of(s) in tempo) &&
            (instruments.isEmpty() || s.instruments.values.containsAll(instruments))
}

/**
 * Inverted index over a small vocabulary. A few thousand styles share about two thousand words, so a query scans the
 * vocabulary once and then only touches the styles that contain a hit.
 */
internal object StyleSearch {
    private const val NAME = 10; private const val LEAD = 7; private const val GENRE = 6; private const val PLAYER = 4; private const val MOOD = 4; private const val TEXT = 1

    private val categoryWords = mapOf(
        StyleCategory.CAFE to "coffee restaurant dinner lunch food bar קפה אוכל מסעדה ארוחה",
        StyleCategory.RETAIL to "shop store shopping clothes boutique mall חנות קניות בגדים בוטיק קניון",
        StyleCategory.SPA to "massage meditation yoga relax sleep מסאז' מדיטציה יוגה הרפיה טיפול",
        StyleCategory.HOTEL to "lounge reception lobby קבלה אירוח",
        StyleCategory.OFFICE to "work study clinic waiting concentration עבודה לימודים מרפאה המתנה",
        StyleCategory.KIDS to "children baby toys child family גן פעוטות צעצועים תינוק",
        StyleCategory.MIDDLE_EASTERN to "oriental arabic arab turkish mizrahi maqam eastern ערבי ערבית טורקי מזרחית מקאם אוריינטלי",
        StyleCategory.HASIDIC to "jewish chassidic hassidic klezmer nigun yiddish judaica יהודית חסידית כליזמר כלייזמר ניגון שמח דתי",
        StyleCategory.MEDITERRANEAN to "greek italian spanish israeli יווני יוונית איטלקי ספרדי ישראלי",
        StyleCategory.JAZZ to "swing blues ג'ז סווינג בלוז",
        StyleCategory.CLASSICAL to "orchestra chamber baroque תזמורת קאמרי בארוק קלאסית",
        StyleCategory.LOFI to "lofi chill hop beats study לופיי צ'יל ביטים",
        StyleCategory.ELECTRONIC to "edm house techno chill dance synth האוס טכנו צ'יל אלקטרונית",
        StyleCategory.ACOUSTIC to "unplugged folk country guitar פולק קאנטרי אקוסטית",
        StyleCategory.WORLD to "ethnic global african asian latin irish אתני אפריקאי אסייתי לטיני אירי",
        StyleCategory.SEASONAL to "holiday holidays season winter summer חגים חג עונה חורף קיץ",
    )

    private class Index(val words: Array<String>, val styles: Array<IntArray>, val weights: Array<ByteArray>)

    private val index: Index by lazy(::build)

    private fun build(): Index {
        val all = Styles.all
        val postings = HashMap<String, HashMap<Int, Int>>(4096)
        val cache = HashMap<String, List<String>>()
        fun tokens(text: String) = cache.getOrPut(text) { normalize(text) }
        fun put(style: Int, text: String, weight: Int, cached: Boolean = true) {
            for (t in if (cached) tokens(text) else normalize(text)) postings.getOrPut(t) { HashMap() }.merge(style, weight, ::maxOf)
        }
        fun put(style: Int, text: L10n, weight: Int) { put(style, text.en, weight); put(style, text.he, weight) }

        val familyDescriptions = HashMap<String, String>()
        all.forEachIndexed { i, s ->
            // Names and descriptions are assembled from few pieces; index the pieces, not thousands of whole strings.
            for (piece in s.name.en.split(", ")) put(i, piece, NAME)
            for (piece in s.name.he.split(", ")) put(i, piece, NAME)
            put(i, s.category.title, GENRE)
            put(i, categoryWords.getValue(s.category), GENRE)
            put(i, MusicTerms.scale(s.scale), GENRE)
            put(i, MusicTerms.rhythm(s.rhythm), GENRE)
            for ((role, id) in s.instruments) {
                val w = if (role == Role.LEAD) LEAD else PLAYER
                val v = Voices.of(id)
                put(i, v.en, w); put(i, v.he, w); put(i, v.shortEn, w); put(i, v.shortHe, w)
            }
            for (tag in s.tags) Mood.of(tag)?.let { put(i, it.title, MOOD); put(i, it.synonyms, MOOD - 1) }
            put(i, TempoClass.of(s).title, MOOD)
            val fam = s.id.substringBefore('_')
            // The unvaried member's description ends with the family's own sentence.
            val text = familyDescriptions.getOrPut(fam) { s.description.en.substringAfter(". ") + " " + s.description.he.substringAfter(". ") }
            put(i, text, TEXT)
        }
        val words = postings.keys.sorted().toTypedArray()
        val styles = Array(words.size) { w -> postings.getValue(words[w]).keys.toIntArray().also { it.sort() } }
        val weights = Array(words.size) { w -> val p = postings.getValue(words[w]); ByteArray(styles[w].size) { p.getValue(styles[w][it]).toByte() } }
        return Index(words, styles, weights)
    }

    fun search(query: String, hebrew: Boolean, filters: StyleFilters, limit: Int): List<StyleSpec> {
        val all = Styles.all
        val terms = normalize(query)
        if (terms.isEmpty()) return all.asSequence().filter(filters::accepts).take(limit).toList()

        val ix = index
        val total = IntArray(all.size)
        val matched = IntArray(all.size)
        val best = IntArray(all.size)
        for (term in terms) {
            best.fill(0)
            var any = false
            for (strict in listOf(true, false)) {
                for (w in ix.words.indices) {
                    val q = if (strict) quality(term, ix.words[w]) else if (nearly(term, ix.words[w])) 2 else 0
                    if (q == 0) continue
                    any = true
                    val ids = ix.styles[w]; val weights = ix.weights[w]
                    for (k in ids.indices) { val score = q * weights[k]; if (score > best[ids[k]]) best[ids[k]] = score }
                }
                // Only when nothing matches do we assume a typo.
                if (any) break
            }
            for (i in best.indices) if (best[i] > 0) { total[i] += best[i]; matched[i]++ }
        }
        val phrase = terms.joinToString(" ")
        val hits = ArrayList<Long>()
        for (i in all.indices) {
            if (matched[i] < terms.size || !filters.accepts(all[i])) continue
            var score = total[i] * 8
            if (terms.size > 1 && normalize(all[i].name.get(hebrew)).joinToString(" ").startsWith(phrase)) score += 200
            // A plain recipe comes before its variations when both match equally well.
            score -= all[i].id.count { it == '_' }
            hits += (score.toLong() shl 32) or (Int.MAX_VALUE - i).toLong()
        }
        hits.sortDescending()
        return hits.asSequence().take(limit).map { all[Int.MAX_VALUE - (it and 0xffffffffL).toInt()] }.toList()
    }

    /** 10 exact, 8 beginning of a word, 6 the same behind a Hebrew prefix letter, 0 no match. */
    private fun quality(term: String, word: String): Int {
        if (word == term) return 10
        if (word.startsWith(term)) return 8
        if (term.length >= 3 && term[0] in 'א'..'ת') {
            if (word.length > term.length && word[0] in PREFIXES && word.startsWith(term, 1)) return 6
            if (term.length >= 4 && term[0] in PREFIXES && word.length >= 3 && word.startsWith(term.substring(1))) return 6
        }
        return 0
    }

    private const val PREFIXES = "הובלמשכ"

    /** One letter wrong, missing, extra or swapped, tested against the beginning of [word]. */
    private fun nearly(term: String, word: String): Boolean {
        if (term.length < 4 || word.length < term.length - 1) return false
        var i = 0
        while (i < term.length && i < word.length && term[i] == word[i]) i++
        if (i == 0) return false
        fun rest(from: Int, at: Int) = word.startsWith(term.substring(minOf(from, term.length)), minOf(at, word.length))
        return rest(i + 1, i + 1) || rest(i + 1, i) || rest(i, i + 1) ||
            (i + 1 < term.length && i + 1 < word.length && term[i] == word[i + 1] && term[i + 1] == word[i] && rest(i + 2, i + 2))
    }

    /** Lower case, no accents or niqqud, no geresh or apostrophes, final letters unified, hyphens as spaces. */
    internal fun normalize(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        val plain = if (text.any { it in '\u00c0'..'\u024f' || it in '\ufb1d'..'\ufb4f' }) Normalizer.normalize(text, Normalizer.Form.NFKD) else text
        for (ch in plain) {
            val c = when (ch) { 'ך' -> 'כ'; 'ם' -> 'מ'; 'ן' -> 'נ'; 'ף' -> 'פ'; 'ץ' -> 'צ'; else -> ch.lowercaseChar() }
            when {
                c == '\u05be' -> { if (sb.isNotEmpty()) { out += sb.toString(); sb.setLength(0) } }
                c in '\u0591'..'\u05c7' || c in '\u0300'..'\u036f' || c == '\'' || c == '’' || c == '׳' || c == '״' || c == '"' || c == '`' -> Unit
                c.isLetterOrDigit() -> sb.append(c)
                sb.isNotEmpty() -> { out += sb.toString(); sb.setLength(0) }
            }
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }
}
