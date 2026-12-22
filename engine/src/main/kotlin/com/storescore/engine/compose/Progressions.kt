package com.storescore.engine.compose

import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.HarmonyId.*
import com.storescore.engine.model.Rng
import com.storescore.engine.model.ScaleId

/**
 * Four-slot harmonic sentences by grammatical job. A phrase is four slots; '.' splits a slot in two.
 * open: states the tonic and leaves it. half: ends on a question (dominant or the style's equivalent). close: ends at home.
 * bridge: starts away from home. loop: may simply go round.
 */
internal class Cells(val open: List<String>, val half: List<String>, val close: List<String>, val bridge: List<String>, val loop: List<String> = emptyList())

/** Licences for reharmonisation, by family. Actual use also depends on the style's colour setting. */
internal enum class Sub { APPLIED, TWO_FIVE, TRITONE, BORROWED, PASSING_DIM, INVERSIONS, RELATIVE, SUS }

internal class Family(val major: Cells, val minor: Cells, val colourBase: Double, val colourSpan: Double, val loops: Boolean, val subs: Set<Sub>)

internal enum class Mood { MAJOR, MINOR, DORIAN, PHRYGIAN, LYDIAN, MIXOLYDIAN, FREYGISH, UKRAINIAN, ADONAI, MAGEN, BLUES }

internal fun moodOf(s: ScaleId): Mood = when (s) {
    ScaleId.MAJOR, ScaleId.MAJOR_PENTATONIC, ScaleId.AJAM -> Mood.MAJOR
    ScaleId.MINOR, ScaleId.HARMONIC_MINOR, ScaleId.MELODIC_MINOR, ScaleId.MINOR_PENTATONIC, ScaleId.NAHAWAND -> Mood.MINOR
    ScaleId.DORIAN -> Mood.DORIAN
    ScaleId.PHRYGIAN, ScaleId.KURD -> Mood.PHRYGIAN
    ScaleId.LYDIAN -> Mood.LYDIAN
    ScaleId.MIXOLYDIAN -> Mood.MIXOLYDIAN
    ScaleId.PHRYGIAN_DOMINANT, ScaleId.AHAVA_RABA, ScaleId.DOUBLE_HARMONIC, ScaleId.HIJAZ_KAR, ScaleId.HIJAZ -> Mood.FREYGISH
    ScaleId.MI_SHEBERACH, ScaleId.NIKRIZ -> Mood.UKRAINIAN
    ScaleId.ADONAI_MALACH -> Mood.ADONAI
    ScaleId.MAGEN_AVOT -> Mood.MAGEN
    ScaleId.BLUES -> Mood.BLUES
    // Never reached with triadic harmony; see harmonicWorld.
    ScaleId.HIRAJOSHI, ScaleId.IN_SCALE, ScaleId.PELOG_LIKE, ScaleId.WHOLE_TONE,
    ScaleId.RAST, ScaleId.SUZNAK, ScaleId.BAYATI, ScaleId.HUSAYNI, ScaleId.SABA, ScaleId.SIKAH, ScaleId.HUZAM, ScaleId.IRAQ -> Mood.MINOR
}

internal object Progressions {
    private fun l(vararg s: String) = s.toList()

    private val popMaj = Cells(
        l("I V vi IV", "I vi IV V", "I iii IV V", "I IV vi V", "I ii vi IV", "I vi ii V"),
        l("I vi ii V", "vi IV I V", "I iii vi V", "IV I ii V", "I V^3 vi V"),
        l("IV V I I", "ii V I I", "vi ii V I", "IV iv I I", "IV I^5.V I I", "vi IV V I"),
        l("vi iii IV I", "IV V iii vi", "ii V iii vi", "vi V IV V", "IV I IV V"),
        l("I V vi IV", "vi IV I V", "I vi IV V", "IV I V vi", "I iii IV iv"),
    )
    private val popMin = Cells(
        l("i bVI bIII bVII", "i iv bVI V", "i bVII bVI bVII", "i v bVI iv", "i bIII bVII iv"),
        l("i bVI iv V", "i bVII bVI V", "iv i bVI V", "i bIII iv V"),
        l("iv V i i", "bVI bVII i i", "iv bVII bIII.V i", "bVI V i i", "iih7 V i i"),
        l("bIII bVII i v", "bVI bIII bVII i", "iv bVII bIII bVI", "bVI bVII bIII V"),
        l("i bVI bIII bVII", "i bVII bVI bVII", "i iv bVI V", "bVI bVII i i", "i v iv bVI"),
    )
    private val soulMaj = Cells(
        l("IM7 vi7 ii7 V7s", "IM7 iii7 IVM7 V7s", "IM7 IVM7 iii7 vi7", "IM7 I7 IVM7 iv6"),
        l("ii7 iii7 IVM7 V7s", "IM7 vi7 IVM7 V7s", "iii7 vi7 ii7 V7s"),
        l("ii7 V7s IM7 IM7", "IVM7 iv6 IM7 IM7", "ii7 IVM7.V7s IM7 IVM7", "iii7.vi7 ii7.V7 IM7 IM7"),
        l("IVM7 iii7 ii7 IM7", "vi7 ii7 iii7 IVM7", "iii7 vi7 iii7 ii7.V7s"),
        l("IM7 iii7 IVM7 V7s", "IVM7 iii7 ii7 V7s", "IM7 vi7 ii7 V7s"),
    )
    private val soulMin = Cells(
        l("i7 iv7 bVII7 bIIIM7", "i7 bVIM7 iv7 v7", "i9 IV7 i9 IV7", "i7 v7 bVIM7 v7"),
        l("i7 bVIM7 iih7 V7", "iv7 i7 bVIM7 V7", "i7 bIIIM7 iv7 V7s"),
        l("iv7 V7 i9 i9", "bVIM7 v7 i7 i7", "iih7 V7b9 i9 IV7", "iv7 bVII7 i9 i9"),
        l("iv7 bVII7 bIIIM7 bVIM7", "bVIM7 bVII7 i7 i7", "bIIIM7 bVIM7 iv7 v7"),
        l("i9 IV7 i9 IV7", "i7 iv7 i7 v7", "bVIM7 v7 i7 i7", "i7 bVIM7 iv7 v7"),
    )
    private val jazzMaj = Cells(
        l("IM7.vi7 ii7.V7 iii7.V7/ii ii7.V7", "IM7 vi7 ii7 V7", "IM7 IV7 iii7 V7/ii", "IM7 V7/ii ii7 V7", "I6 #io7 ii7 #iio7", "IM7 iv7.bVII7 IM7 V7/ii"),
        l("ii7 V7 iii7.V7/ii ii7.V7", "IVM7 iv7.bVII7 iii7.vi7 ii7.V7", "V7/ii ii7 V7/V V7", "vi7 V7/V ii7 V7"),
        l("ii7 V7 IM7 I6", "V7/ii V7/V ii7.V7 I6", "ii7.V7 iii7.V7/ii ii7.V7 I6", "IVM7 #ivo7 IM7^5.V7/ii V7.I6", "iih7 V7b9 IM7 I6"),
        l("v7 V7/IV IVM7 IVM7", "iv7 bVII7 IM7 IM7", "V7/vi V7/vi vi7 vi7", "V7/ii V7/ii V7/V V7", "IVM7 iv7 iii7 V7/ii", "viih7 V7/vi vi7 V7/V"),
    )
    private val jazzMin = Cells(
        l("i7 iih7.V7b9 i7 iv7", "i6 iih7 V7b9 i6", "i7 iv7 iih7 V7b9", "i7 bVIM7 iih7 V7b9", "i6 iv7.bVII7 bIIIM7 bVIM7"),
        l("iv7 bVII7 bIIIM7 iih7.V7b9", "i7 V7/iv iv7 V7b9", "bVIM7 V7/V iih7 V7b9", "iv7 i7 V7/V V7b9"),
        l("iih7 V7b9 i6 i6", "bVIM7 V7b9 i6 i6", "iv7.bVII7 bIIIM7.bVIM7 iih7.V7b9 i6", "iv7 V7b9 i7 i6"),
        l("iv7 bVII7 bIIIM7 bIIIM7", "V7/iv V7/iv iv7 iv7", "iv7 bVII7 bIIIM7 bVIM7", "iv7 bVI7 V7 V7b9"),
    )
    private val bossaMaj = Cells(
        l("IM7 IM7 V7/V V7/V", "IM9 #io7 ii9 V13", "IM7 iih7/ii.V7/ii ii7 iv6", "IM9 bVI7 ii9 bII7", "I6 vi9 ii9 V13"),
        l("ii9 iv6 iii7 V7/ii", "ii9 V13 iii7.biiio7 ii7.V7", "IVM7 iv7.bVII7 iii7.vi7 V7/V.V7", "V7/V V7/V ii9 V13"),
        l("ii9 bII7 IM9 IM9", "ii9 V13 I6 I6", "V7/V ii7.bII7 IM9 IM9", "iii7.biiio7 ii9.V13 IM9 I6"),
        l("iv7 bVII7 bIIIM7 bIIIM7", "IVM7 IVM7 iv7 bVII7", "bIIM7 bIIM7 iii7 V7/ii", "v7 V7/IV IVM7 iv6"),
    )
    private val bossaMin = Cells(
        l("i9 i9 iih7 V7b9", "i6 bVIM7 iih7 V7b9", "i9 bIIIM7 bVIM7 V7b9", "i9 v7.V7/iv iv9 iv9"),
        l("iv9 bVII13 bIIIM7 V7b9", "iv9 i9 V7/V V7b9", "iih7 V7b9 i9 V7/V.V7b9"),
        l("iih7 bII7 i9 i9", "iih7 V7b9 i6 i6", "bVIM7 iih7.V7b9 i9 i6"),
        l("iv9 bVII13 bIIIM7 bIIIM7", "bVIM7 bVIM7 iv9 V7b9", "bIIM7 bIIM7 bVIM7 V7b9"),
    )
    private val lofiMaj = Cells(
        l("IVM7 iii7 ii7 IM7", "ii9 V13 IM9 vi9", "IM9 iii7 IVM9 iv7", "IVM9 V7/vi vi9 v7.V7/IV"),
        l("IVM9 iii7 vi9 V7s", "ii9 iii7 IVM9 V7s", "IM9 vi9 ii9 bII7"),
        l("ii9 V7b9 IM9 IM9", "IVM9 iv7 IM9 IM9", "ii9 bII7 IM9 vi9"),
        l("vi9 iii7 IVM9 IVM9", "bVIM7 bVIM7 IVM9 V7s", "iv7 bVII7 iii7 vi9"),
        l("ii9 V13 IM9 vi9", "IVM9 iii7 ii9 IM9", "IVM9 V7/vi vi9 v7", "IM9 iv7 iii7 vi9", "IVM9 iv7 iii7 V7/ii"),
    )
    private val lofiMin = Cells(
        l("i9 iv9 bVIM9 v7", "bVIM9 v7 i9 i9", "i9 bIIIM7 iv9 V7b9", "iv9 bVII9 bIIIM9 bVIM9"),
        l("i9 bVIM9 iih7 V7b9", "iv9 v7 bVIM9 V7s", "bVIM9 bIIIM7 iv9 V7b9"),
        l("iih7 V7b9 i9 i9", "bVIM9 v7 i9 i9", "iv9 bVII9 i9 i9"),
        l("bIIIM9 bIIIM9 bVIM9 bVIM9", "iv9 iv9 bIIIM7 V7b9", "bVIM9 bVII9 v7 i9"),
        l("i9 iv9 i9 v7", "bVIM9 v7 i9 i9", "iv9 v7 i9 bVIM9", "i9 bVIM9 iih7 V7b9"),
    )
    private val classMaj = Cells(
        l("I V7^7.I^3 IV^3.viio I", "I ii^3 V7 I", "I V^3 I IV.V", "I vi ii^3 V", "I IV I^3 V7^3.I", "I V7^5 I^3 V"),
        l("I IV ii^3 V", "vi ii^3 I^5 V", "I V^3.vi V7/V V", "I^3 IV V7/V V", "vi V7/V V V"),
        l("I^3 ii^3 I^5.V7 I", "vi ii^3 V7 I", "IV I^5.V7 I I", "I^3.IV I^5.V7 I I", "V7/ii.ii V7 I I", "IV.ii^3 V7 V7 I"),
        l("V V7 I V", "vi iii IV I", "V7/vi vi V7/V V", "ii vi V7/V V", "V I^3 V7/V V", "IV viio iii vi"),
    )
    private val classMin = Cells(
        l("i V7 i iv^3.V", "i iv V7 i", "i iih7 V7 i", "i V^3 i iv.V", "i bVI iih7 V", "i bVII^3 bVI V"),
        l("i iv iih7 V", "bVI iv i^5 V", "i i^3 V7/V V", "bIII bVI iih7 V"),
        l("iv i^5.V7 i i", "bVI iih7 V7 i", "i^3.iv i^5.V7 i i", "V7/iv.iv V7 i i", "iih7 V7 i i"),
        l("bIII bVII^3 i V", "bVI bIII iv V", "bIII V7/bIII bIII V7/V.V", "iv bVII7 bIII bVI", "V7/iv iv V7/bIII bIII"),
    )
    private val baroqueMaj = Cells(
        l("I.IV viio.iii vi.ii V.I", "I V^3 vi iii^3", "I.vi ii.viio iii.I IV.V", "I V7^5 I^3 IV.V"),
        l("vi.ii V.I IV V", "I.V^3 vi.iii IV.ii V", "I^3.IV V7/V V V"),
        l("vi.ii V.I ii^3.V7 I", "IV.viio iii.vi ii^3.V7 I", "I^3.ii^3 I^5.V7 I I"),
        l("vi V7/vi vi V7/V", "V V7/V V V7", "vi.ii V.I IV.viio V7/vi", "ii V7/ii ii V7"),
    )
    private val baroqueMin = Cells(
        l("i.iv bVII.bIII bVI.iih7 V.i", "i V^3 i iv.V", "i bVII^3 bVI V", "i.V^3 bVII.iv^3 bVI V"),
        l("iv.bVII bIII.bVI iih7 V", "i.iv i^3.iih7 V V", "bVI.iv iih7.V7/V V V"),
        l("iv.bVII bIII.bVI iih7.V7 i", "i^3.iv i^5.V7 i i", "bVI.iih7 i^5.V7 i i"),
        l("bIII bVII^3 i V7/bIII", "bIII.bVI iv.bVII bIII V7/iv", "iv V7/iv iv V7", "bVI iv V7/V V7"),
    )
    private val romMaj = Cells(
        l("I iii IV iv", "I V7/vi vi IV", "I vi IV V7", "I I7 IV iv", "I iii vi V7/V", "I #ivo7 I^5 V7"),
        l("vi iii IV V7", "IV iv I^3 V7", "ii7 V7/V V7s V7", "I^3 biiio7 ii7 V7"),
        l("IV iv I I", "ii7 V7 I I", "IV.#ivo7 I^5.V7 I I", "vi ii7 V7 I", "bVI iv6 I I"),
        l("bVI bIII iv I", "vi V7/vi vi V7/ii", "iii V7/vi vi IV", "bIII bVI iv V7", "IV V7/iii iii V7/ii"),
    )
    private val romMin = Cells(
        l("i bVI iv V7", "i v bVI bIII", "i iih7 V7 i", "i V7/iv iv i^3", "i bVII bVI V7"),
        l("iv i^3 iih7 V7", "bVI bIII iih7 V7", "i bVI bII^3 V7", "iv #ivo7 i^5 V7"),
        l("iv V7 i i", "bII^3 V7 i i", "bVI iv i^5.V7 i", "iih7 V7b9 i i", "iv6 i^5.V7 i i"),
        l("bIII bVII bVI bIII", "bVI bVII7 bIII V7/iv", "bVI V7/bVI bVI V7", "iv bVII7 bIIIM7 bVIM7"),
    )
    private val impMaj = Cells(
        l("IM9 bVII9 IM9 ii9", "IM9 iii7 bIIIM7 bIIM7", "IM9 v9 IVM9 iv9", "IM9 IVM9 bVII13 IM9", "IM9 iii7 IVM9 ii9", "IM9 vi9 ii9 IVM9"),
        l("IVM9 iii7 bVIM9 bVII13", "ii9 bIII6 IVM9 V7s", "bVIM9 IVM9 ii9 V7s"),
        l("bVIM9 bVII13 IM9 IM9", "ii9 V7s I6 IM9", "IVM9 iv9 IM9 IM9", "bIIM7 bVIM9 IM9 IM9", "ii9 V7s IM9 IM9", "IVM9 iii7 ii9.V7s IM9"),
        l("bIIIM9 bIIM9 bIIIM9 IVM9", "bVIM9 bVIIM9 IVM9 iii7", "vi9 II9#11 IVM9 v9"),
    )
    private val impMin = Cells(
        l("i9 IV9 i9 bVIM9", "i9 bIIIM9 iv9 bIIM7", "i9 v9 bVIM9 v9"),
        l("bVIM9 bVII13 v9 V7s", "iv9 bVIM9 bIIM7 V7s"),
        l("bIIM7 bVIM9 i9 i9", "iv9 v9 i9 i9", "bVIM9 bVII13 i9 i9"),
        l("bIIIM9 bIIM9 bIIIM9 bIIM9", "bVIM9 IV9 bVIM9 IV9", "iv9 bIIIM9 bIIM9 i9"),
    )
    private val ambMaj = Cells(
        l("IM9 IM9 IVM9 IVM9", "IM9 IM9 vi9 vi9", "Ia9 Is4 Ia9 IVM9", "IM9 iii7 IVM9 IVM9"),
        l("IVM9 IVM9 vi7 V7s", "vi9 vi9 IVM9 Vs4", "ii9 ii9 IVM9 V7s"),
        l("IVM9 IVM9 IM9 IM9", "V7s V7s IM9 IM9", "ii9 IVM9 Ia9 Ia9"),
        l("vi9 vi9 iii7 iii7", "ii9 ii9 vi9 vi9", "bVIIM9 bVIIM9 IVM9 IVM9"),
        l("IM9 IM9 IVM9 IVM9", "IM9 vi9 IVM9 vi9", "IVM9 IM9 ii9 IM9", "IM9 IVM9 vi9 V7s", "vi9 IVM9 IM9 IM9", "IM9 iii7 IVM9 IM9"),
    )
    private val ambMin = Cells(
        l("i9 i9 bVIM9 bVIM9", "i9 i9 iv9 iv9", "i9 bIIIM9 bVIM9 iv9"),
        l("bVIM9 bVIM9 iv9 v7", "iv9 iv9 bVIM9 bVIIs4", "bIIIM9 bIIIM9 iv9 v7"),
        l("bVIM9 bVIM9 i9 i9", "iv9 v7 i9 i9", "bVIIs2 bVIM9 i9 i9"),
        l("bIIIM9 bIIIM9 bVIIa9 bVIIa9", "iv9 iv9 bIIIM9 bIIIM9"),
        l("i9 i9 bVIM9 bVIM9", "i9 iv9 i9 v7", "bVIM9 i9 iv9 i9", "i9 bIIIM9 bVIM9 bVIIa9", "iv9 bVIM9 i9 i9"),
    )
    private val minimalMaj = Cells(
        l("I I vi vi", "I I IV^5 IV^5", "I^3 I^3 IV IV", "Ia9 Ia9 iii iii"), l("vi vi IV Vs4", "IV IV V V", "ii ii V^3 V^3"),
        l("IV V^3 I I", "IV^5 IV^5 I I", "vi IV I I"), l("vi vi iii iii", "bVI bVI IV IV", "iii iii IV IV"), l("I I vi vi", "I IV^5 I IV^5", "I^3 IV vi V^3"),
    )
    private val minimalMin = Cells(
        l("i i bVI^3 bVI^3", "i i iv^5 iv^5", "i bIII^5 i bVI^3"), l("bVI bVI bVII bVII", "iv iv v v", "i bVI iv^3 v"),
        l("iv^5 bVI^3 i i", "bVI bVII i i"), l("bIII bIII bVII^3 bVII^3", "bVI bVI bIII^5 bIII^5"), l("i i bVI^3 bVI^3", "i bVI bIII bVII"),
    )
    private val folkMaj = Cells(
        l("I IV I V", "I I IV I", "I V vi IV", "I vi IV I", "I IV V I"), l("I IV I V", "I I ii V", "vi IV I V", "IV I IV V"),
        l("IV I V I", "I IV.V I I", "IV V I I", "vi IV.V I I"), l("IV I IV V", "vi vi IV V", "V IV I V", "IV IV I I"),
    )
    private val folkMin = Cells(
        l("i bVII i v", "i iv i bVII", "i bIII bVII i", "i bVII bVI bVII"), l("i iv bVI bVII", "i bIII iv V", "bIII bVII i V"),
        l("i bVII.v i i", "iv bVII i i", "iv V i i", "bVI bVII i i"), l("bIII bVII bIII bVII", "bVI bIII bVII i", "bIII bIII bVII V"),
    )
    private val celticMaj = Cells(
        l("I I IV V", "I bVII I V", "I vi IV V", "I IV I bVII"), l("I vi ii V", "IV I ii V", "I IV vi V"),
        l("I IV V I", "vi V I.V I", "IV.V vi.V I I"), l("vi vi IV V", "IV I IV V", "vi V IV V", "ii ii V V"),
    )
    private val celticMin = Cells(
        l("i i bVII bVII", "i bVII i v", "i IV i bVII", "i bIII bVII i"), l("i bVII bIII bVII", "bVI bVI bVII bVII", "i IV bVII bVII"),
        l("i bVII.v i i", "bIII bVII i i", "bVI bVII i i"), l("bIII bVII i bVII", "bIII bIII bVII bVII", "bVI bIII bVI bVII"),
    )
    private val countryMaj = Cells(
        l("I I IV I", "I IV I V", "I V7/IV IV I", "I I V V"), l("I vi V7/V V", "IV I V7/V V", "I I ii V"),
        l("IV.V I.vi ii.V I", "V7/V V7 I I", "IV I V7 I", "I^3.IV V7 I IV.I"), l("IV IV I I", "vi iii IV V", "IV I V7/V V7"),
    )
    private val andMin = Cells(
        l("i bVII bVI V7", "i iv bVI V7", "i i bVII bVI", "i bVII.bVI V7 V7"), l("iv bIII bII V7", "bVI bVII bVI V7", "i bVII bVI V7", "iv iv bVI V7"),
        l("bVI V7 i i", "iv V7 i i", "bVII.bVI V7 i i"), l("bIII bVII bVI V7", "iv bVII bIII bVI", "bVI bIII bVI V7"), l("i bVII bVI V7"),
    )
    private val greekMaj = Cells(
        l("I I V7 V7", "I IV V7 I", "I vi ii V7", "I V7 I V7/IV"), l("IV I ii V7", "I V7/ii ii V7", "I I^3 V7/V V7"),
        l("IV I V7 I", "ii V7 I I", "V7 V7 I I"), l("IV IV I I", "V7/vi vi V7/V V7", "iv I V7 V7"),
    )
    private val greekMin = Cells(
        l("i i V7 V7", "i iv V7 i", "i bVII bVI V7", "i V7/iv iv i"), l("iv i V7/V V7", "bVI bIII iv V7", "i iv i V7"),
        l("iv i V7 i", "bVI V7 i i", "bII V7 i i"), l("iv iv i i", "bIII bVII bVI V7", "V7/iv iv bVII bIII"),
    )
    private val italianMaj = Cells(
        l("I I V7 V7", "I vi ii V7", "I #io7 V7^5 V7", "I V7 V7 I"), l("V7 I V7/V V7", "IV I V7/ii.ii V7", "I V7/ii ii V7"),
        l("ii.iv I^5.V7 I I", "IV.iv I V7 I", "V7/ii ii.V7 I I"), l("iv I V7 I", "IV iv I V7/ii", "vi V7/vi vi V7/V"),
    )
    private val italianMin = Cells(
        l("i i V7 V7", "i iv V7 i", "i V7 i V7/iv"), l("iv i V7/V V7", "iv i bVI V7", "i V7/iv iv V7"),
        l("iv i V7 i", "bII V7 i i", "iih7 V7 i i"), l("bIII V7/bIII bIII V7", "bVI bIII V7 i", "iv bVII7 bIII V7"),
    )
    private val hasMin = Cells(
        l("i i iv i", "i iv i V7", "i bVII bIII V7", "i bVI iv V7", "i iv bVII bIII"), l("iv i V7/V V7", "i bIII iv V7", "iv bVII bIII V7", "bVI iv i V7"),
        l("iv i V7 i", "iv V7 i i", "bVII.V7 i V7 i", "bVI.iv V7 i i"), l("bIII bIII bVII bIII", "iv iv i i", "V7/iv iv bVII7 bIII", "bVI bVII bIII V7"),
    )
    private val hasMaj = Cells(
        l("I I IV I", "I vi ii V7", "I V7 I V7", "I IV V7 I"), l("I IV V7/V V7", "vi ii V7 V7", "IV I ii V7"),
        l("IV I V7 I", "ii V7 I I", "vi.ii V7 I I"), l("vi vi V7/V V7", "IV IV I I", "vi iii IV V7", "V7/vi vi V7/V V7"),
    )
    /** Freygish: the major tonic is coloured by bII and bvii; there is no V. bvii carries the cadence. */
    private val frey = Cells(
        l("I I iv I", "I iv I bII", "I bII I bvii", "I I bII I", "I iv bII I"), l("I iv bII bvii", "iv I bII bvii", "iv bIII bII bvii", "iv iv I bvii"),
        l("bII bvii I I", "iv bvii I I", "iv.bII bvii I I", "I bII.bvii I I"), l("iv iv I I", "iv V7/iv iv I", "bII bII I I", "bvii bvii I I", "iv bVII7 bIII bII"),
        l("I I bII I", "I bvii I bvii", "I iv I bvii"),
    )
    /** Spanish reading of the same scale: the cadence falls iv bIII bII I. */
    private val spanish = Cells(
        l("I bII I bII", "iv bIII bII I", "I I bII I", "I bII bIII bII"), l("iv bIII bII bII", "iv iv bIII bII", "bVI bVII bIII bII"),
        l("iv bIII bII I", "bII bII I I", "bIII bII I I"), l("iv iv bVII7 bIII", "bVI bIII iv bII", "iv bVII bIII bVI"), l("I bII bIII bII", "I bII I bII"),
    )
    /** Mi sheberach (Ukrainian dorian): i with II major over it; the raised fourth never resolves upward as a dominant would. */
    private val ukr = Cells(
        l("i i II i", "i II i v", "i II II i", "i i v i"), l("i II v v", "v II i v", "i II7 v v"),
        l("II v i i", "v II i i", "II7 v i i"), l("v v II II", "bIII II v i", "v i II II"), l("i II i II", "i i II i"),
    )
    private val adonai = Cells(
        l("I I bVII I", "I v7 I IV", "I IV I bVII", "I ii v7 I"), l("I IV ii v7", "I bVII IV v7", "V7/IV IV ii v7"), l("bVII v7 I I", "IV bVII I I", "V7/IV.IV bVII I I", "ii bVII.v7 I I"),
        l("V7/IV IV V7/IV IV", "ii ii v7 v7", "IV IV bVII bVII"),
    )
    private val magen = Cells(
        l("i iv i bVII", "i i iv i", "i bVII bIII iv", "i v i iv"), l("i iv bVII v", "bIII bVII iv v", "bVI iv bVII v"), l("iv bVII i i", "bVII v i i", "iv v i i"),
        l("bIII bIII bVII bVII", "iv iv bVII bIII", "bVI bIII iv iv"),
    )
    private val klezMin = Cells(
        l("i i iv i", "i iv i i", "i i V7 i", "i bVII bVI V7"), l("iv i II7 V7", "i iv II7 V7", "iv iv i V7"), l("iv.V7 i V7 i", "iv i V7 i", "V7 V7 i i"),
        l("bIII bVII7 bIII V7", "iv iv i i", "V7/iv iv V7 i", "bVI bVI bIII V7"),
    )
    private val houseMaj = Cells(
        l("vi9 IVM9 IM9 V6", "ii9 iii7 IVM9 iii7", "IVM9 IVM9 vi9 vi9"), l("ii9 ii9 IVM9 V7s", "IVM9 vi9 ii9 V7s"), l("ii9 V7s IM9 IM9", "IVM9 V6 vi9 IM9"), l("ii9 ii9 iii7 iii7", "IVM9 IVM9 iii7 vi9"),
        l("vi9 vi9 IVM9 V6", "ii9 iii7 IVM9 V7s", "IVM9 iii7 vi9 vi9"),
    )
    private val houseMin = Cells(
        l("i9 i9 bVIM9 v7", "i9 iv9 i9 v7", "i9 i9 iv9 iv9", "bVIM7 bVII6 i9 i9"), l("bVIM7 bVIM7 iv9 v7", "iv9 v7 bVIM7 v7"), l("bVIM7 v7 i9 i9", "iv9 v7 i9 i9"), l("bIIIM7 bIIIM7 bVIM7 bVIM7", "iv9 iv9 v7 v7"),
        l("i9 i9 iv9 iv9", "i9 bVIM7 iv9 v7", "i9 i9 bVIM7 bVII6"),
    )
    private val synMaj = Cells(l("I V vi IV", "vi IV I V", "I iii IV V"), l("IV V vi V", "IV I V V", "vi vi IV V"), l("IV V I I", "ii V I I"), l("IV IV vi vi", "ii vi IV V", "bVI bVII IV V"), l("vi IV I V", "IV V vi I", "I vi IV V"))
    private val synMin = Cells(l("i bVI bIII bVII", "i i bVI bVII", "i bVII bVI iv"), l("bVI bVII v v", "iv bVI bVII V", "bVI bVI bVII bVII"), l("bVI bVII i i", "iv v i i"), l("bVI bVI bIII bIII", "iv iv bVI bVII", "bIII bVII iv bVI"), l("i bVI bIII bVII", "i i bVI bVII", "bVI bVII i v"))
    private val regMaj = Cells(l("I IV I V", "I ii I ii", "I V ii IV", "I I IV V"), l("ii iii IV V", "I vi ii V", "IV I ii V"), l("IV V I I", "ii V I I"), l("vi ii vi V", "IV IV I I", "vi iii IV V"), l("I IV V IV", "I vi IV V", "I ii IV V"))
    private val regMin = Cells(l("i iv i iv", "i bVII i bVII", "i v iv i"), l("bVI bVII iv v", "iv i iv V"), l("iv v i i", "bVI v i i"), l("bIII bVII iv i", "bVI bVI bIII bVII"), l("i iv i v", "i bVII bVI bVII"))
    private val latMaj = Cells(l("I IV V7 IV", "I ii7 V7 I", "I vi ii7 V7", "I IV V7 V7"), l("ii7 V7 iii7.V7/ii ii7.V7", "IV I ii7 V7"), l("ii7 V7 I I", "V7/ii ii7.V7 I I"), l("v7 V7/IV IV IV", "V7/ii V7/ii V7/V V7"), l("I IV V7 IV", "ii7 V7 ii7 V7", "I.IV V7.IV I.IV V7"))
    private val latMin = Cells(l("i iv V7 iv", "i i iih7 V7", "i bVII bVI V7", "i iv V7 V7"), l("iv i iih7 V7", "bVI bVII7 iih7 V7"), l("iih7 V7 i i", "bVI V7 i i"), l("V7/iv iv bVII7 bIII", "iv iv i V7"), l("i iv V7 iv", "i.iv V7.iv i.iv V7", "i bVII bVI V7"))
    private val funkMaj = Cells(l("I9 I9 I9 IV9", "I9 IV9 I9 IV9", "I9 bVII9 IV9 I9"), l("IV9 IV9 I9 V7s", "bVII9 IV9 I9 V7s"), l("IV9 V7s I9 I9", "bVII9 IV9 I9 I9"), l("IV9 IV9 IV9 V7s", "bIII9 bIII9 IV9 V7s", "vi7 ii7 vi7 V7s"), l("I9 I9 I9 IV9", "I9 IV9 I9 IV9"))
    private val funkMin = Cells(l("i9 i9 IV9 IV9", "i7 i7 i7 IV9", "i7 bIII6 IV9 i7"), l("iv7 iv7 i7 V7s", "bVIM7 v7 i7 V7s"), l("iv7 v7 i9 i9", "bVI13 V7s i9 i9"), l("iv9 iv9 bIIIM7 V7s", "bVIM7 bVIM7 v7 v7"), l("i9 IV9 i9 IV9", "i7 i7 i7 IV9"))
    private val cineMaj = Cells(l("I vi IV I^3", "I bVI bIII bVII", "I V^3 vi IV", "I iii vi IV"), l("IV vi I^3 V", "vi IV ii Vs4", "bVI bVII Vs4 V"), l("bVI bVII I I", "IV iv I I", "IV V I I"), l("vi IV bVII Vs4", "bVI bVI bIII bIII", "ii vi bVII V"), l("I V^3 vi IV"))
    private val cineMin = Cells(l("i bVI bIII bVII", "i bVI i v", "i bVI iv i^3", "i bIII^5 bVI iv"), l("bVI iv i^5 V", "iv bVI bVII Vs4", "bVI bIII iv V"), l("bVI bVII i i", "iv V i i", "bVI v i i"), l("bIII bVII iv bVI", "bVI bVI bIII bVII", "bII bII bVI bVII"), l("i bVI bIII bVII"))
    private val holMaj = Cells(l("I IV I V7", "I vi ii7 V7", "I iii IV V7", "I V7/IV IV #ivo7", "I^3 biiio7 ii7 V7"), l("vi iii IV V7", "V7/V V7/V V7 V7", "IV I^3 V7/V V7"), l("IV.iv I^5.V7/ii ii7.V7 I", "ii7 V7 I I", "IV.V7 iii.vi ii7.V7 I", "IV.#ivo7 I^5.vi ii7.V7 I"), l("IV IV I I", "IV iv iii7 V7/ii", "vi iii V7/V V7", "V7/vi vi V7/V V7"))
    private val holMin = Cells(l("i iv V7 i", "i v bVI bIII", "i bVII bVI V7"), l("bIII bVII i V7", "iv i iih7 V7", "bVI bIII iv V7"), l("iv V7 i i", "bVI.iv V7 i i", "iih7 V7 i i"), l("bIII bVII bIII bVII", "bIII bVI iv V7", "bVI bVII bIII V7"))
    private val gosMaj = Cells(l("I V7/vi vi7 V7/IV", "I I7 IV #ivo7", "I^3.IV #ivo7.I^5 V7/ii ii7.V7s", "IM7 iii7.V7/ii ii7 V7s"), l("IV #ivo7 I^5.V7/ii ii7.V7s", "vi7 V7/V ii7 V7s", "IV.I^3 ii7.I IV V7s"), l("IV.iv6 I^5.V7/ii ii7.V7s I", "IV I^3.vi7 ii7.V7s I", "V7/ii ii7.V7s I IV.I"), l("IV iv6 iii7 V7/ii", "vi7 V7/vi vi7 V7/V", "V7/IV IV V7/V V7s"))

    private val blues12Maj = listOf(
        l("I7 IV7 I7 I7", "I7 I7 I7 I7", "I7 IV7 I7 v7.I7"), l("IV7 IV7 I7 I7", "IV7 #ivo7 I7 I7", "IV7 #ivo7 I7^5 V7/ii"), l("V7 IV7 I7 V7", "V7 IV7 I7.IV7 I7.V7", "ii7 V7 I7.V7/ii ii7.V7", "V7/V V7 I7 V7"),
    )
    private val blues12Min = listOf(l("i7 i7 i7 i7", "i7 iv7 i7 i7"), l("iv7 iv7 i7 i7", "iv7 bVII7 i7 i7"), l("bVI7 V7 i7 V7", "iih7 V7b9 i7 V7b9", "V7 iv7 i7 V7"))

    private val J = setOf(Sub.APPLIED, Sub.TWO_FIVE, Sub.TRITONE, Sub.PASSING_DIM)
    fun family(h: HarmonyId): Family = when (h) {
        POP_DIATONIC -> Family(popMaj, popMin, 0.0, 1.0, false, setOf(Sub.BORROWED, Sub.INVERSIONS, Sub.SUS))
        POP_MINOR -> Family(Cells(l("vi IV I V", "vi ii IV V", "vi iii IV V"), popMaj.half, l("IV V vi vi", "ii V vi vi", "IV V I I"), popMaj.bridge, l("vi IV I V")), popMin, 0.0, 1.0, true, setOf(Sub.RELATIVE, Sub.SUS))
        SOUL_7THS -> Family(soulMaj, soulMin, 1.0, 1.2, false, setOf(Sub.APPLIED, Sub.BORROWED, Sub.TRITONE))
        JAZZ_FUNCTIONAL -> Family(jazzMaj, jazzMin, 1.1, 1.6, false, J)
        // Two plateaus: long stretches of one colour, the bridge a semitone up.
        JAZZ_MODAL -> Family(Cells(l("IM9 IM9 IM9 IM9", "I9 I9 I9 I9"), l("IM9 IM9 bVIIM9 bVIIM9"), l("bVII9 bVII9 IM9 IM9", "IM9 IM9 IM9 IM9"), l("bIIIM9 bIIIM9 bIIIM9 bIIIM9", "bIIM9 bIIM9 bIIM9 bIIM9")), Cells(l("i9 i9 i9 i9", "i9 IV9 i9 IV9"), l("i9 i9 v9 v9", "i9 i9 bVIIM9 v9"), l("i9 i9 i9 i9", "iv9 iv9 i9 i9"), l("bii9 bii9 bii9 bii9", "iv9 iv9 iv9 iv9", "bVIM9 bVIM9 v9 v9")), 1.4, 1.2, false, setOf(Sub.SUS))
        BLUES_12 -> Family(funkMaj, funkMin, 1.0, 1.0, false, setOf(Sub.APPLIED, Sub.TRITONE))
        BOSSA -> Family(bossaMaj, bossaMin, 1.4, 1.3, false, setOf(Sub.APPLIED, Sub.TRITONE, Sub.PASSING_DIM, Sub.BORROWED))
        LOFI_LOOP -> Family(lofiMaj, lofiMin, 1.4, 1.2, true, setOf(Sub.TRITONE, Sub.BORROWED))
        CLASSICAL_FUNCTIONAL -> Family(classMaj, classMin, 0.0, 0.35, false, setOf(Sub.APPLIED, Sub.INVERSIONS))
        BAROQUE_SEQUENCE -> Family(baroqueMaj, baroqueMin, 0.0, 0.3, false, setOf(Sub.INVERSIONS))
        ROMANTIC -> Family(romMaj, romMin, 0.1, 1.0, false, setOf(Sub.APPLIED, Sub.BORROWED, Sub.PASSING_DIM, Sub.INVERSIONS))
        IMPRESSIONIST -> Family(impMaj, impMin, 1.6, 1.4, false, setOf(Sub.SUS))
        AMBIENT_FLOAT -> Family(ambMaj, ambMin, 0.8, 1.2, true, setOf(Sub.SUS))
        MINIMALIST -> Family(minimalMaj, minimalMin, 0.0, 0.8, true, emptySet())
        FOLK_SIMPLE -> Family(folkMaj, folkMin, 0.0, 0.5, false, setOf(Sub.RELATIVE))
        CELTIC -> Family(celticMaj, celticMin, 0.0, 0.4, false, setOf(Sub.RELATIVE, Sub.SUS))
        COUNTRY -> Family(countryMaj, folkMin, 0.0, 0.5, false, setOf(Sub.APPLIED))
        ANDALUSIAN -> Family(Cells(l("I IV I V7", "I bII I bII"), l("vi V IV V7/vi"), l("IV V7 I I", "bII bII I I"), l("vi V IV V7/vi"), l("I bII I bII")), andMin, 0.0, 0.9, false, setOf(Sub.SUS))
        GREEK -> Family(greekMaj, greekMin, 0.0, 0.4, false, setOf(Sub.APPLIED))
        ITALIAN -> Family(italianMaj, italianMin, 0.0, 0.7, false, setOf(Sub.APPLIED, Sub.PASSING_DIM, Sub.BORROWED))
        HASIDIC_MINOR -> Family(hasMaj, hasMin, 0.0, 0.5, false, setOf(Sub.APPLIED, Sub.RELATIVE))
        HASIDIC_FREYGISH -> Family(frey, frey, 0.0, 0.4, false, emptySet())
        HASIDIC_MAJOR -> Family(hasMaj, hasMin, 0.0, 0.5, false, setOf(Sub.APPLIED))
        KLEZMER -> Family(hasMaj, klezMin, 0.0, 0.4, false, setOf(Sub.APPLIED))
        MODAL_DRONE, MAQAM -> Family(folkMaj, folkMin, 0.0, 0.0, true, emptySet())
        HOUSE_VAMP -> Family(houseMaj, houseMin, 1.2, 1.0, true, setOf(Sub.SUS))
        SYNTHWAVE -> Family(synMaj, synMin, 0.1, 0.8, true, setOf(Sub.SUS))
        REGGAE -> Family(regMaj, regMin, 0.0, 0.9, true, setOf(Sub.RELATIVE))
        LATIN_MONTUNO -> Family(latMaj, latMin, 0.2, 1.0, true, setOf(Sub.APPLIED))
        FUNK_VAMP -> Family(funkMaj, funkMin, 1.0, 1.0, true, setOf(Sub.TRITONE))
        CINEMATIC -> Family(cineMaj, cineMin, 0.0, 0.9, false, setOf(Sub.SUS, Sub.BORROWED, Sub.INVERSIONS))
        HOLIDAY -> Family(holMaj, holMin, 0.3, 1.0, false, setOf(Sub.APPLIED, Sub.PASSING_DIM, Sub.BORROWED))
        GOSPEL -> Family(gosMaj, soulMin, 0.7, 1.2, false, setOf(Sub.APPLIED, Sub.PASSING_DIM, Sub.BORROWED))
    }

    private val dorian = Cells(l("i IV i IV", "i i IV bVII", "i bVII IV i", "i ii bIII IV"), l("i bIII IV v", "i IV bVII v", "bVII IV i v"), l("IV bVII i i", "bVII v i i", "IV v i i"), l("bIII bVII IV i", "bVII bVII IV IV", "ii ii i i", "v IV bIII IV"), l("i IV i IV", "i bVII IV IV", "i bIII IV i", "i v IV IV", "i ii bIII IV"))
    private val phryg = Cells(l("i bII i bvii", "i i bII i", "i bIII bII i", "i bVI bII i"), l("i bIII iv bII", "bVI bIII bII bvii", "iv iv bII bvii"), l("bII bvii i i", "bIII bII i i", "iv bII i i"), l("bVI bIII bVI bII", "bIII bIII bVI bII", "iv bvii bIII bII"), l("i bII i bII", "i bII bIII bII", "i bVI bII bvii", "i iv bII i"))
    private val lyd = Cells(l("I II I II", "I I II iii", "I V II I", "I vii vi II"), l("I II iii V", "vi II V V", "I iii II V"), l("II V I I", "vii.V I I I", "II II I I"), l("iii II iii vii", "vi vi II II", "V V II II"), l("I II iii II", "I I II II", "vi II I I", "I iii vi II", "I vii vi II"))
    private val mixo = Cells(l("I bVII IV I", "I v bVII IV", "I I bVII bVII", "I IV bVII IV"), l("I ii bVII v", "IV I ii v", "I bVII IV v"), l("bVII IV I I", "v bVII I I", "IV bVII I I"), l("IV IV bVII bVII", "v v IV IV", "ii ii bVII IV"), l("I bVII IV I", "I I bVII IV", "I v IV I", "ii bVII I I"))
    private val bluesMood = Cells(l("I7 IV7 I7 I7", "I7 I7 IV7 I7"), l("IV7 IV7 I7 V7", "I7 IV7 I7 V7"), l("V7 IV7 I7 I7", "IV7 V7 I7 I7"), l("IV7 IV7 IV7 I7", "vi7 V7/V V7 V7"), l("I7 IV7 I7 IV7"))

    fun cells(h: HarmonyId, mood: Mood): Cells {
        val f = family(h)
        return when (mood) {
            Mood.MAJOR -> f.major
            Mood.MINOR -> f.minor
            Mood.DORIAN -> if (h == JAZZ_MODAL || h == FUNK_VAMP || h == HOUSE_VAMP) f.minor else dorian
            Mood.PHRYGIAN -> phryg
            Mood.LYDIAN -> lyd
            Mood.MIXOLYDIAN -> if (h == JAZZ_MODAL || h == FUNK_VAMP) f.major else mixo
            Mood.FREYGISH -> if (h == ANDALUSIAN || h == LATIN_MONTUNO || h == POP_MINOR || h == CINEMATIC) spanish else frey
            Mood.UKRAINIAN -> ukr
            Mood.ADONAI -> adonai
            Mood.MAGEN -> magen
            Mood.BLUES -> if (h == BLUES_12 || h == JAZZ_FUNCTIONAL || h == SOUL_7THS || h == FUNK_VAMP || h == POP_DIATONIC || h == COUNTRY) bluesMood else f.minor
        }
    }

    fun blues(minor: Boolean, third: Int, rng: Rng, final: Boolean): String {
        val c = rng.pick((if (minor) blues12Min else blues12Maj)[third])
        return if (final && third == 2) (if (minor) "bVI7 V7 i7 V7" else "ii7 V7 I7.V7/ii ii7.V7") else c
    }

    /** Every symbol of the tables, so a test can prove they all parse. */
    fun allCells(): List<String> {
        val fams = HarmonyId.entries.map { family(it) }.flatMap { listOf(it.major, it.minor) } + listOf(dorian, phryg, lyd, mixo, bluesMood, spanish, ukr, adonai, magen, frey)
        return fams.flatMap { it.open + it.half + it.close + it.bridge + it.loop } + blues12Maj.flatten() + blues12Min.flatten()
    }
}
