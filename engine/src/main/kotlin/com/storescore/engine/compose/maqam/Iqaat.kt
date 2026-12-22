package com.storescore.engine.compose.maqam

import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.RhythmId.*

/**
 * An iqa': its strokes on a grid of sixteenths. D dum and T tak are the pillars, the same in every bar and under every ornament;
 * d, t and k are the drummer's own filling, R a roll, S a slap. [fills] end a section, [answer] is what a second drummer adds.
 */
internal class Iqa(
    val name: String, /** Quarters in a cycle. */ val quarters: Double, plain: String, dressed: String, fills: String, val answer: String,
    /** Beats grouped in three eighths. */ val ternary: Boolean = false, /** Strokes of the bass: capital letters fall on dums, small ones between. */ val slow: Boolean = false,
) {
    val steps = Math.round(quarters * 4).toInt()
    private fun p(s: String) = s.trim().split("|").map { it.replace(" ", "").also { x -> require(x.length == steps) { "$name: $x is ${x.length} of $steps" } } }
    val plain = p(plain); val dressed = p(dressed); val fills = p(fills)
    init { p(answer) }
    /** Quarters at which the dums fall, and the main taks. */
    val dums: List<Double> = this.plain[0].indices.filter { this.plain[0][it] == 'D' }.map { it / 4.0 }
    val taks: List<Double> = this.plain[0].indices.filter { this.plain[0][it] == 'T' }.map { it / 4.0 }

    /** Eighths in one unit of the tune, and cycles that make it. */
    val unitEighths: Int = when (steps) { 8 -> 8; 32 -> 8; 6, 12 -> 12; else -> steps / 2 }
}

internal object Iqaat {
    val maqsum = Iqa("maqsum", 4.0, "D.T. ..T. D... T...|D.T. ..T. D... T.k.|D.T. k.T. D.k. T...",
        "D.Tk ..T. D.kk T.k.|D.T. kkT. D.k. T.kk|D.Tk .kT. D.kk T.tk|D.Tk tkTk D.k. T.kk", "D.T. k.T. D.kk TkTk|D.T. ..T. Dktk RkS.|D.T. DDT. D.k. SkS.|D.Tk tkTk tktk TkS.", "..k. k... ..k. ..k.")
    val baladi = Iqa("baladi", 4.0, "D.D. ..T. D... T...|D.D. ..T. D.k. T.k.|D.D. k.T. D... T.kk",
        "D.D. kkT. D.kk T.k.|D.Dk .kT. D.kk T.tk|D.Dk tkT. D.k. T.kk", "D.D. ..T. DkTk TkS.|D.D. k.T. D.tk RkS.|D.Dk tkTk D.kk SkS.", "..k. k... ..k. ..k.")
    val saidi = Iqa("saidi", 4.0, "D.T. ..D. D... T...|D.T. ..D. D.k. T.k.|D.T. k.D. D... T.kk",
        "D.Tk ..D. D.kk T.k.|D.T. kkD. D.k. T.kk|D.Tk .kD. D.kk T.tk", "D.T. ..D. D.Tk TkS.|D.T. ..D. D.D. SkS.|D.Tk tkD. DkTk RkS.", "..k. k... ..k. ..k.")
    /** Tak first, and the dum just after it: that is what makes dancers stamp. */
    val nawari = Iqa("nawari", 4.0, "T.D. ..T. D... T...|T.D. ..T. D.k. T...|T.D. k.T. D... T.k.",
        "T.Dk .kT. D.kk T.k.|T.D. kkT. D.k. T.kk|T.Dk tkT. D.kk T.tk", "T.D. ..T. D.D. SkSk|T.D. DDT. DkTk TkS.|T.D. D.D. DkTk RkS.", "..k. ..k. ..k. ..k.")
    val wahda = Iqa("wahda", 4.0, "D... ..T. ..k. T...|D... ..T. ..k. T.k.|D... k.T. ..k. T...",
        "D..k k.T. k.k. T.k.|D.kk ..T. ..kk T.k.|D..k kkT. k.kk T.kk", "D... k.T. k.k. TkTk|D... ..T. D.kk RkS.|D..k k.T. tktk TkS.", "..k. ..k. ..k. ..k.", slow = true)
    val malfuf = Iqa("malfuf", 2.0, "D..T ..T.|D..T k.T.|D..T ..Tk", "D.kT k.Tk|D.kT kkT.|DkkT k.Tk", "D..T RkS.|D..T TkS.|DkkT tkS.", "..k. ..k.")
    val ayyub = Iqa("ayyub", 2.0, "D..k D.T.|D..k D.Tk", "D.kk D.Tk|Dkkk D.T.|D.kk DkTk", "D..k TkS.|D..k RkS.", "..k. ..k.")
    val khaliji = Iqa("khaliji", 2.0, "D..D ..T.|D..D k.T.|D..D ..Tk", "D.kD k.Tk|D.kD kkT.|DkkD ..Tk", "D..D TkS.|D..D RkS.", "..k. k.k.")
    val masmudi = Iqa("masmudi", 8.0, "D... D... .... T... D... .... T... T...|D... D... ..k. T... D... ..k. T... T.k.|D... D... ..kk T.k. D... ..k. T... T...",
        "D..k D.k. ..kk T.k. D.k. ..k. T.k. T.kk|D.kk D.k. k.k. T.kk D..k k.k. T.k. T.k.", "D... D... ..k. T... D... T.T. TkTk S...|D..k D.k. ..kk T... D.k. T.kk RkTk S...", "..k. ..k. ..k. ..k. ..k. ..k. ..k. ..k.", slow = true)
    val ciftetelli = Iqa("ciftetelli", 8.0, "D... T.T. ..T. T... D... D... T... ....|D..k T.T. ..T. T.k. D... D... T... k.k.|D... T.T. k.T. T... D.k. D... T... ..k.",
        "D..k T.T. k.T. T.kk D.k. D.k. T..k k.k.|D.kk T.Tk ..T. T.k. D.kk D.k. T.kk k.k.", "D... T.T. ..T. T... D... D.T. TkTk S...|D..k T.T. k.T. T.k. D.D. D.T. RkTk S...", "..k. ..k. ..k. ..k. ..k. ..k. ..k. ..k.", slow = true)
    /** 10/8, D - - T - D D T - - */
    val samai = Iqa("samai thaqil", 5.0, "D..... T... D.D. T.....|D...k. T... D.D. T...k.|D...k. T.k. D.D. T.k...",
        "D...kk T.k. D.D. T.k.k.|D.k.k. T.kk D.D. T.k.kk|D..kk. T.k. D.D. Tkk.k.", "D..... T... D.D. TkTkS.|D...k. T.k. D.D. R...S.|D...kk T.k. DkDk TkTkS.", "..k.k. ..k. .... ..k.k.", slow = true)
    /** The quick 10 of Iraq, Kurdistan and Turkey: 3 + 2 + 2 + 3. */
    val jurjina = Iqa("jurjina", 5.0, "D...T. T... D... T.....|D...T. T... D... T...k.|D.k.T. T.k. D... T...k.",
        "D.k.T. T.k. D.k. T.k.k.|D..kT. T.k. D.k. T...kk", "D...T. T... D.T. T.T.S.|D...T. T.k. D.D. T.kkS.", "..k.k. ..k. ..k. ..k.k.")
    /** 9/8 as 2 + 2 + 2 + 3 */
    val karsilama = Iqa("karsilama", 4.5, "D... T... D... T.T.T.|D... T... D.k. T.T.T.|D.k. T... D.k. T.T.T.",
        "D.kk T.k. D.kk T.T.Tk|D.k. T.kk D.k. TkT.T.", "D... T... D.T. TkTkS.|D.k. T.k. D.D. T.S.S.", "..k. ..k. ..k. ..k.k.")
    /** 6/8 of the last khana and of Persian and Yemenite songs. */
    val yuruk = Iqa("yuruk semai", 3.0, "D.T.T. D.T...|D.T.T. D.T.k.|D...T. D.T...", "D.TkT. D.T.kk|D.k.T. D.T.k.|D.TkTk D.T.k.", "D.T.T. DkTkS.|D.T.T. R...S.", "..k.k. ..k.k.", ternary = true)
    /** Sama'i darij, 3/4 */
    val darij = Iqa("samai darij", 3.0, "D... T... T...|D... T.k. T...|D..k T... T.k.", "D.k. T.k. T.kk|D.kk T.k. T.k.", "D... T.T. TkS.|D.k. T.kk RkS.", "..k. ..k. ..k.")
    /** 7/8 as 3 + 2 + 2 */
    val dawrHindi = Iqa("dawr hindi", 3.5, "D.T.T. D... T...|D.T.T. D.k. T...|D...T. D... T.k.", "D.TkT. D.k. T.k.|D.k.T. D.kk T.k.", "D.T.T. D.T. TkS.|D.T.T. D.kk S.S.", "..k.k. ..k. ..k.")
    /** 12/8 of the Maghreb, two threes against three twos. */
    val gnawa = Iqa("gnawa", 6.0, "D...T. ..T.D. ..D.T. ..T...|D...T. k.T.D. ..D.T. k.T.k.", "D.k.T. k.T.D. k.D.T. k.T.kk|D.kkT. k.T.D. kkD.T. k.T.k.", "D...T. ..T.D. ..D.T. TkTkS.", "..k... k...k. ..k... k...k.", ternary = true)
    /** The dragging Yemenite step. */
    val yemenite = Iqa("daasa", 4.0, "D... ..D. T... T...|D... k.D. T.k. T...|D... ..D. T... T.k.", "D.k. k.D. T.kk T.k.|D.kk ..D. T.k. T.kk", "D... ..D. TkTk S...|D.k. D.D. T.kk S...", "..k. ..k. ..k. ..k.")
    val frame = Iqa("slow frame drum", 4.0, "D... .... ..k. T...|D... ..k. .... T...|D... .... D.k. T...", "D..k ..k. D.k. T.k.|D... k.k. ..k. T.k.", "D... k.k. D.k. T.T.|D... ..k. D.D. T...", "..k. .... ..k. ....", slow = true)
    val rumba = Iqa("rumba", 4.0, "D... ..T. .... D...|D... ..T. k.k. D...|D..k ..T. .... D.k.", "D.kk k.T. k.k. D.k.|D.k. ..Tk k.k. D.kk", "D..T ..T. D.D. TkS.|D..T k.T. DkTk S...", "..k. ..k. ..k. ..k.")
    val march = Iqa("march", 4.0, "D... T... D... T...|D... T.k. D... T...", "D.k. T.k. D.k. T.kk|D..k T.k. D.kk T.k.", "D... T... D.T. TkS.|D... T.k. RkTk S...", "..k. ..k. ..k. ..k.")
    val zeibek = Iqa("aptalikos", 9.0, "D... T.T. T... D... T... T... D... T... T...|D.k. T.T. T... D... T.k. T... D... T... T.k.", "D.kk T.T. T.k. D.k. T.k. T.k. D.kk T.k. T.kk", "D... T.T. T... D... T... T... D.D. TkTk S...", "..k. ..k. ..k. ..k. ..k. ..k. ..k. ..k. ..k.", slow = true)

    /** Rhythms from other shelves lend their beat; a hand drum gives them its strokes. */
    fun of(id: RhythmId): Iqa = when (id) {
        MAQSUM, INDIAN_KEHERWA, POP_STRAIGHT, SOFT_BACKBEAT, FUNK, SOUL -> maqsum
        BALADI, AFROBEAT, BREAKBEAT_SOFT -> baladi
        SAIDI -> saidi; DABKE, HORA, FOLK_STOMP -> nawari
        WAHDA, POP_HALFTIME, HIPHOP_CHILL, TRIPHOP, LOFI_SWUNG, DOWNTEMPO, SWING_BALLAD, REGGAE_ONE_DROP, NONE, RUBATO -> wahda
        MALFUF, POLKA, HASIDIC_DANCE, KLEZMER_SHER -> malfuf
        AYOUB -> ayyub; KHALIJI -> khaliji; MASMOUDI -> masmudi; CHIFTETELLI -> ciftetelli; SAMAI_THAQIL -> samai; CURCUNA -> jurjina; KARSILAMA -> karsilama; ZEIBEKIKO -> zeibek
        JIG, SLOW_6_8, TARANTELLA -> yuruk
        WALTZ, JAZZ_WALTZ, NONE_3, HASIDIC_WALTZ -> darij
        KALAMATIANO -> dawrHindi; AFRO_6_8, BULERIA -> gnawa; YEMENITE_STEP -> yemenite; FRAME_DRUM_SLOW, TAIKO_SLOW -> frame
        RUMBA_BOLERO, TANGO, BOSSA, SON_CLAVE, CHA_CHA, SAMBA, RUMBA_FLAMENCA, SYRTOS, BULGAR -> rumba
        else -> march
    }

    /** Free of a beat altogether. */
    fun free(id: RhythmId) = id == RUBATO || id == NONE || id == NONE_3

    /** Rhythms that take turns with this one in a longer suite. They keep its unit, so tunes pass between them. */
    fun relatives(i: Iqa): List<Iqa> = when (i) {
        maqsum -> listOf(wahda, baladi, malfuf, masmudi, saidi); baladi -> listOf(maqsum, saidi, wahda, malfuf); saidi -> listOf(baladi, maqsum, malfuf, nawari)
        wahda -> listOf(masmudi, maqsum, wahda, ayyub); malfuf -> listOf(ayyub, maqsum, saidi); ayyub -> listOf(malfuf, wahda, maqsum); khaliji -> listOf(khaliji, malfuf, maqsum)
        masmudi -> listOf(wahda, maqsum, samai); ciftetelli -> listOf(wahda, maqsum, masmudi); nawari -> listOf(malfuf, saidi, maqsum); samai -> listOf(darij, yuruk, wahda, maqsum)
        jurjina -> listOf(yuruk, malfuf, jurjina); karsilama -> listOf(maqsum, malfuf, karsilama); yuruk -> listOf(malfuf, yuruk); yemenite -> listOf(malfuf, yemenite, wahda)
        else -> listOf(i)
    }
}
