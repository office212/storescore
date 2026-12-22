package com.storescore.engine.compose.maqam

import com.storescore.engine.model.ScaleId

/**
 * A jins: the few notes from which maqam melody is really made. [cents] go up from its tonic as played, not as written: Hijaz has its
 * raised second and lowered third, Kurd a low second, Saba a narrow fourth. [below] are the notes under the tonic that belong to it,
 * nearest first; empty where the surrounding maqam decides. [lead] is how far under its tonic the raised leading tone sits, 0 for none.
 * [rest] is the ghammaz, the note next in weight to the tonic, where questions stop and new ajnas begin.
 */
internal enum class Jins(val cents: IntArray, val rest: Int, val below: IntArray = intArrayOf(), val lead: Int = 0, /** Leading tone to the ghammaz, heard in passing. */ val restLead: Int = 0, val quarter: Boolean = false) {
    RAST(intArrayOf(0, 204, 355, 498, 702), 4, intArrayOf(-145, -298, -498), restLead = 110, quarter = true),
    BAYATI(intArrayOf(0, 146, 294, 498), 3, quarter = true),
    SIKAH(intArrayOf(0, 145, 347), 2, lead = 60, quarter = true),
    MUSTAAR(intArrayOf(0, 268, 347), 2, lead = 60, quarter = true),
    HIJAZ(intArrayOf(0, 116, 388, 498), 3),
    HIJAZ_KAR(intArrayOf(0, 112, 390, 498), 3, intArrayOf(-110, -386, -498)),
    SABA(intArrayOf(0, 146, 294, 390, 694), 2, quarter = true),
    NAHAWAND(intArrayOf(0, 204, 294, 498, 702), 4, intArrayOf(-112), restLead = 110),
    KURD(intArrayOf(0, 92, 294, 498), 3),
    AJAM(intArrayOf(0, 204, 388, 498, 702), 4, intArrayOf(-112), restLead = 112),
    NIKRIZ(intArrayOf(0, 204, 316, 592, 702), 4),
    ATHAR_KURD(intArrayOf(0, 92, 294, 608, 702), 4),
    /** Modes without ajnas; everything comes from the scale around it. */
    PLAIN(intArrayOf(0), 3),
}

/** One station of the sayr: a jins on a degree of the maqam, and the notes that surround it there. Degrees count scale steps from the maqam's tonic. */
internal class Station(val maqam: Maqamat, val jins: Jins, val root: Int) {
    private val n = maqam.up.size
    /** Degree of the note where phrases rest without ending. */
    val rest: Int = root + if (root % n == 0 && jins != Jins.HIJAZ_KAR || jins == Jins.PLAIN) maqam.rest else jins.rest
    private val upTable = table(maqam.up); private val downTable = table(maqam.down)
    val quarter: Boolean get() = jins.quarter
    val rootCents: Int get() = cents(root, false)

    private fun table(base: IntArray): IntArray {
        fun plain(d: Int) = Math.floorDiv(d, n) * 1200 + (if (d < 0) maqam.under else base)[Math.floorMod(d, n)]
        val t = IntArray(HIGH + LOW + 1) { plain(it - LOW) }
        val r = plain(root)
        for ((i, c) in jins.cents.withIndex()) if (root + i <= HIGH) t[root + i + LOW] = r + c
        // Saba has no octave: above its Hijaz another Hijaz begins, whose second is the flattened tonic.
        if (maqam.name == "Saba" && jins == Jins.HIJAZ && root == 2) { t[7 + LOW] = 1106; t[8 + LOW] = 1384; t[9 + LOW] = 1494 }
        // Under a jins that stands inside the maqam, the maqam's own notes remain; only at the tonic and its octave does it reach below.
        if (root % n == 0) for ((i, c) in jins.below.withIndex()) if (root - 1 - i >= -LOW) t[root - 1 - i + LOW] = r + c
        return t
    }

    /** Pitch of a degree in cents above the maqam's tonic. Lines that turn back below the octave take the softer seventh. */
    fun cents(degree: Int, rising: Boolean): Int = (if (rising) upTable else downTable)[(degree + LOW).coerceIn(0, HIGH + LOW)]

    override fun toString() = "$jins@$root"
    override fun equals(other: Any?) = other is Station && other.maqam === maqam && other.jins == jins && other.root == root
    override fun hashCode() = jins.ordinal * 31 + root

    companion object { const val LOW = 10; const val HIGH = 20 }
}

/**
 * A maqam as its players know it: the scale going up and coming down, the notes under the tonic, the weighty degree, where it usually sits,
 * and the roads its melodies travel. A road names the station of the opening, the second, the third and the highest part.
 */
internal class Maqamat(val name: String, val he: String, val up: IntArray, val down: IntArray, val under: IntArray, val rest: Int, val tonics: DoubleArray, roads: String) {
    val roads: List<List<Station>> = roads.trim().split("|").map { r -> r.trim().split(" ").map { w -> val j = w.dropLastWhile { it.isDigit() }; Station(this, Jins.valueOf(j.uppercase()), w.drop(j.length).toInt()) } }
    val home: Station get() = roads[0][0]
    val quarter: Boolean get() = home.quarter
    val steps: Int get() = up.size

    override fun toString() = name

    /** For bands with chords: only roads without quarter tones, and no half-flat sixth on the way up. */
    fun tempered(): Maqamat {
        val calm = roads.filter { r -> r.none { it.quarter } }.ifEmpty { listOf(listOf(home, home, home, home)) }
        return Maqamat(name, he, if (up.any { it % 100 in 35..65 }) down else up, down, under, rest, tonics, calm.joinToString("|") { r -> r.joinToString(" ") { it.jins.name + it.root } })
    }

    companion object {
        private fun c(s: String) = s.split(" ").map { it.toInt() }.toIntArray()
        private fun d(vararg x: Double) = x
        private fun m(name: String, he: String, up: String, down: String, under: String, rest: Int, tonics: DoubleArray, roads: String) = Maqamat(name, he, c(up), c(down), c(under), rest, tonics, roads)

        val RAST = m("Rast", "ראסט", "0 204 355 498 702 906 1055", "0 204 355 498 702 906 996", "0 204 355 498 702 902 1055", 4, d(0.0, 0.0, 7.0, 5.0),
            "rast0 nahawand4 hijaz4 rast7|rast0 rast7 nahawand4 rast7|rast0 bayati1 hijaz4 rast7|rast0 nahawand4 nikriz0 rast7|rast0 sikah2 bayati1 rast7|rast0 nahawand4 saba1 rast7|rast0 hijaz4 nahawand0 rast7")
        val SUZNAK = m("Suznak", "סוזנאק", "0 204 355 498 702 818 1090", "0 204 355 498 702 818 1090", "0 204 355 498 702 902 1055", 4, d(0.0, 0.0, 7.0),
            "rast0 hijaz4 nahawand4 rast7|rast0 hijaz4 bayati1 hijaz4|rast0 hijaz4 nahawand0 rast7|rast0 hijaz4 sikah2 rast7")
        val BAYATI = m("Bayati", "ביאת", "0 146 294 498 702 849 996", "0 146 294 498 702 792 996", "0 146 294 498 702 792 996", 3, d(2.0, 2.0, 7.0, 9.0),
            "bayati0 nahawand3 rast3 bayati7|bayati0 rast3 saba0 bayati7|bayati0 nahawand3 hijaz3 bayati7|bayati0 ajam2 nahawand3 bayati7|bayati0 rast3 hijaz0 bayati7|bayati0 hijaz3 nahawand3 bayati7|bayati0 nahawand3 saba0 ajam5")
        val HUSAYNI = m("Husayni", "חוסייני", "0 146 294 498 702 849 996", "0 146 294 498 702 792 996", "0 146 294 498 702 792 996", 4, d(2.0, 2.0, 9.0),
            "bayati0 bayati4 rast3 bayati7|bayati0 rast3 bayati4 bayati7|bayati0 bayati4 nahawand3 bayati7|bayati0 bayati4 saba0 bayati7|bayati0 rast3 ajam2 bayati7")
        val SABA = m("Saba", "סבא", "0 146 294 390 694 792 996", "0 146 294 390 694 792 996", "0 146 294 498 702 792 996", 2, d(2.0, 2.0, 9.0, 7.0),
            "saba0 hijaz2 ajam5 hijaz2|saba0 hijaz2 bayati0 ajam5|saba0 hijaz2 nikriz5 hijaz2|saba0 hijaz2 hijaz0 ajam5|saba0 ajam5 bayati0 hijaz2")
        val HIJAZ = m("Hijaz", "חיג'אז", "0 116 388 498 702 853 996", "0 116 388 498 702 792 996", "0 116 388 498 702 792 996", 3, d(2.0, 2.0, 7.0, 9.0),
            "hijaz0 nahawand3 rast3 hijaz7|hijaz0 rast3 nahawand3 hijaz7|hijaz0 nahawand3 bayati0 hijaz7|hijaz0 nahawand3 nikriz3 hijaz7|hijaz0 rast3 bayati4 hijaz7|hijaz0 nahawand3 saba0 hijaz7")
        val HIJAZ_KAR = m("Hijaz Kar", "חיג'אז כאר", "0 112 390 498 702 814 1090", "0 112 390 498 702 814 1090", "0 112 390 498 702 814 1090", 4, d(0.0, 0.0, 7.0, 2.0),
            "hijaz_kar0 nikriz3 hijaz4 hijaz_kar7|hijaz_kar0 hijaz4 nahawand3 hijaz_kar7|hijaz_kar7 hijaz4 kurd0 hijaz_kar7|hijaz_kar0 nahawand3 athar_kurd0 hijaz_kar7")
        val NAHAWAND = m("Nahawand", "נהוואנד", "0 204 294 498 702 792 1088", "0 204 294 498 702 792 996", "0 204 294 498 702 792 996", 4, d(0.0, 0.0, 7.0, 2.0),
            "nahawand0 hijaz4 ajam2 nahawand7|nahawand0 kurd4 nahawand3 nahawand7|nahawand0 nikriz0 hijaz4 nahawand7|nahawand0 ajam2 hijaz4 nahawand7|nahawand0 kurd4 ajam5 hijaz4|nahawand0 bayati4 hijaz4 nahawand7|nahawand0 hijaz4 rast0 nahawand7")
        val KURD = m("Kurd", "כורד", "0 92 294 498 702 792 996", "0 92 294 498 702 792 996", "0 92 294 498 702 792 996", 3, d(2.0, 2.0, 9.0, 7.0),
            "kurd0 nahawand3 ajam2 kurd7|kurd0 ajam5 nahawand3 kurd7|kurd0 nahawand3 hijaz3 kurd7|kurd0 nahawand3 hijaz0 kurd7|kurd0 nahawand3 bayati0 kurd7|kurd0 ajam2 athar_kurd0 kurd7")
        val AJAM = m("Ajam", "עג'ם", "0 204 388 498 702 906 1088", "0 204 388 498 702 906 1088", "0 204 388 498 702 906 1088", 4, d(10.0, 0.0, 5.0),
            "ajam0 ajam4 nahawand5 ajam7|ajam0 kurd2 ajam4 ajam7|ajam0 ajam3 nahawand0 ajam7|ajam0 nahawand5 ajam3 ajam7|ajam0 nahawand1 hijaz2 ajam7|ajam0 ajam4 nahawand0 ajam7")
        // The Sikah family stands on the half-flat third of Rast, so its fifth is only a neighbour; the weight is on the third above.
        val SIKAH = m("Sikah", "סיגה", "0 145 347 551 700 845 1049", "0 145 347 551 641 845 1049", "0 145 347 551 700 845 1049", 2, d(3.52, 3.52, 10.52),
            "sikah0 rast5 hijaz2 sikah7|sikah0 rast5 mustaar0 sikah7|sikah0 nahawand2 rast5 sikah7|sikah0 mustaar0 rast5 sikah7|sikah0 rast5 hijaz2 rast5")
        val HUZAM = m("Huzam", "הוזאם", "0 145 347 463 735 845 1049", "0 145 347 463 735 845 1049", "0 145 347 551 700 845 1049", 2, d(3.52, 3.52, 10.52),
            "sikah0 hijaz2 rast5 sikah7|sikah0 hijaz2 nahawand2 rast5|sikah0 hijaz2 rast5 hijaz2|sikah0 hijaz2 mustaar0 sikah7")
        val IRAQ = m("Iraq", "עיראק", "0 145 349 495 643 847 1051", "0 145 349 495 643 847 1051", "0 145 349 551 700 847 1051", 2, d(10.52, 10.52, 3.52),
            "sikah0 bayati2 rast5 bayati2|sikah0 bayati2 saba2 rast5|sikah0 bayati2 nahawand5 sikah7|sikah0 bayati2 hijaz2 rast5")
        val NIKRIZ = m("Nikriz", "ניקריז", "0 204 316 592 702 906 1055", "0 204 316 592 702 906 996", "0 204 316 498 702 902 1055", 4, d(0.0, 0.0, 7.0),
            "nikriz0 nahawand4 hijaz4 nikriz7|nikriz0 rast0 nahawand4 nikriz7|nikriz0 nahawand4 nahawand0 nikriz7|nikriz0 hijaz1 nahawand4 nikriz7")

        fun of(scale: ScaleId): Maqamat = when (scale) {
            ScaleId.RAST -> RAST; ScaleId.SUZNAK -> SUZNAK; ScaleId.BAYATI -> BAYATI; ScaleId.HUSAYNI -> HUSAYNI; ScaleId.SABA -> SABA; ScaleId.HIJAZ -> HIJAZ
            ScaleId.HIJAZ_KAR, ScaleId.DOUBLE_HARMONIC -> HIJAZ_KAR; ScaleId.KURD, ScaleId.PHRYGIAN -> KURD; ScaleId.AJAM, ScaleId.MAJOR -> AJAM
            ScaleId.NAHAWAND, ScaleId.MINOR, ScaleId.HARMONIC_MINOR, ScaleId.MELODIC_MINOR -> NAHAWAND
            ScaleId.SIKAH -> SIKAH; ScaleId.HUZAM -> HUZAM; ScaleId.IRAQ -> IRAQ; ScaleId.NIKRIZ -> NIKRIZ
            else -> modes.getValue(scale)
        }

        private val named by lazy { listOf(RAST, SUZNAK, BAYATI, HUSAYNI, SABA, HIJAZ, HIJAZ_KAR, NAHAWAND, KURD, AJAM, SIKAH, HUZAM, IRAQ, NIKRIZ).associateBy { it.name } }

        private val modes: Map<ScaleId, Maqamat> by lazy { ScaleId.entries.associateWith { s ->
            val o = s.cents.size; val r = s.dominant.coerceAtLeast(2)
            Maqamat(s.name.lowercase().replace('_', ' '), "מודוס", s.cents, s.descending, s.descending, r, d(2.0, 9.0, 7.0, 0.0), "plain0 plain$r plain0 plain$o|plain0 plain$o plain$r plain0")
        } }

        /** Maqamat that follow each other in a suite, and how far their tonic lies from the first, in cents. */
        fun relatives(m: Maqamat): List<Pair<Maqamat, Int>> = when (named[m.name] ?: m) {
            RAST -> listOf(SUZNAK to 0, BAYATI to 204, NAHAWAND to 0, NIKRIZ to 0, SIKAH to 355, RAST to 498, HIJAZ to 204)
            SUZNAK -> listOf(RAST to 0, HIJAZ to 702, HUZAM to 355, NAHAWAND to 0, BAYATI to 204)
            BAYATI -> listOf(HUSAYNI to 0, RAST to -204, SABA to 0, HIJAZ to 0, NAHAWAND to 498, RAST to 498, KURD to 0)
            HUSAYNI -> listOf(BAYATI to 0, RAST to -204, SABA to 0, BAYATI to 702, HIJAZ to 0)
            SABA -> listOf(BAYATI to 0, HIJAZ to 0, HUSAYNI to 0, AJAM to 294, KURD to 0)
            HIJAZ -> listOf(NAHAWAND to 498, HIJAZ_KAR to 0, BAYATI to 0, RAST to 498, KURD to 0)
            HIJAZ_KAR -> listOf(HIJAZ to 0, NAHAWAND to 498, KURD to 0, NIKRIZ to 498)
            NAHAWAND -> listOf(KURD to 702, HIJAZ to 702, AJAM to 294, NIKRIZ to 0, HIJAZ_KAR to 0, NAHAWAND to 498)
            KURD -> listOf(NAHAWAND to 498, HIJAZ to 0, AJAM to 294, HIJAZ_KAR to 0, KURD to 498)
            AJAM -> listOf(NAHAWAND to 906, NAHAWAND to 0, KURD to 388, AJAM to 498, AJAM to 702)
            SIKAH -> listOf(HUZAM to 0, RAST to -355, IRAQ to -498, BAYATI to -151)
            HUZAM -> listOf(SIKAH to 0, RAST to -355, SUZNAK to -355, IRAQ to -498, BAYATI to -151)
            IRAQ -> listOf(BAYATI to 349, RAST to 145, HUZAM to 498, SIKAH to 498)
            NIKRIZ -> listOf(NAHAWAND to 0, RAST to 0, HIJAZ to 204, SUZNAK to 0)
            else -> listOf(m to 702, m to 498, m to 0)
        }
    }
}

/** Fixed-do names with half-flats marked "-", the way these players name their notes. For reading scores. */
internal fun solfege(pitch: Double): String {
    val r = Math.floor(pitch + 0.27).toInt(); val q = pitch - r
    return if (q > 0.27) arrayOf("DO+", "RE-", "RE+", "MI-", "MI+", "FA+", "SOL-", "SOL+", "LA-", "LA+", "SI-", "SI+")[Math.floorMod(r, 12)]
    else arrayOf("DO", "REb", "RE", "MIb", "MI", "FA", "FA#", "SOL", "LAb", "LA", "SIb", "SI")[Math.floorMod(r, 12)]
}
