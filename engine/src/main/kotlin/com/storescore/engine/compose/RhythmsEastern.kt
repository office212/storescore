package com.storescore.engine.compose

import com.storescore.engine.compose.Grooves.Spec
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.RhythmId.*

/**
 * Iqa'at and Jewish dance rhythms. In stroke lines (E) D is dum, T tek, S slap: these are the skeleton that names the rhythm and never move.
 * d, t, k, R are the player's filling and differ between variations.
 */
internal object EasternRhythms {
    fun of(id: RhythmId): Spec? = when (id) {
        // D T - T D - T -
        MAQSUM -> Spec("E D.T. k.T. D.k. T.k.", "E D.Tk .kTk D.kt T.kk", "E DkTk tkTk DktR TkTk", "E D.T. k.T. TkTk SkTk", "J 6.4. 4.5. 6.4. 5.44;T .... ..5. .... 5...", "7... ..5. 6... 5...")
        // D D - T D - T -
        BALADI -> Spec("E D.D. k.T. D.k. T.k.", "E D.Dk .kTk D.kk T.tk", "E D.Dk tkTk DktR T.Tk", "E D.D. k.T. DkTk TkSk", "J 5.5. 4.6. 5.4. 6.44;sg .... ..4. .... 4...", "7.6. ..5. 6... 5...")
        // D T - D D - T -
        SAIDI -> Spec("E D.T. ..D. D.k. T.k.", "E D.Tk .kD. D.kk T.kk", "E DkTk tkD. DktR T.Tk", "E D.T. ..D. DkTk SkTk", "J 5.6. 4.5. 5.4. 6.4.;vt ...3 .... ...3 ....", "6.7. ..5. 6... 5...")
        WAHDA -> Spec("E D... k.T. ..k. T.k.", "E D..k k.T. k.kt T.kk", "E D.kt k.Tk tktk T.tk", "E D... k.T. ktkt SkTk", "J 6... 3.4. 3... 5.3.;dr .... .... 3... ....", "7... .... ..5. ....")
        MALFUF -> Spec("E D..T ..T.", "E D.kT k.Tk", "E DkkT kkTk", "E D..T kTSk", "J 6.35 3.5.;sg ...4 ..4.", "7..5 ..5.", Feel.DANCE)
        AYOUB -> Spec("E D..k D.T.", "E D.tk D.Tk", "E DktK DkTR", "E D..k TkSk", "J 6.33 6.5.;dd 5... 4...", "7... 6.5.", Feel.DANCE)
        KHALIJI -> Spec("E D..D ..T.", "E D.kD k.Tk", "E DkkD kkTR", "E D..D TkSk", "C ..4. .4.4;J 5.3. 3.5.", "7..6 ..5.", Feel.DANCE, true, 0.2)
        // 10/8: D--T-DDT--
        SAMAI_THAQIL -> Spec("E D..... T... D.D. T.....", "E D...k. T.k. D.D. T.k.k.", "E D.k.tk T.kk D.D. T.tkkk", "E D...k. T.k. D.D. TkTkSk", "J 5...3. 5... 4.4. 5.3.3.;sg 3..... .... .... 3.....", "7..... 5... 5.5. 6.....")
        CHIFTETELLI -> Spec(
            "E D... T.k. T... T... D... D... T... ..k.", "E D..k T.tk T.k. T.k. D.k. D.k. T..k k.kk", "E D.kk TkTk T.tk T.kk D.kk D.tk TRk. tktk", "E D... T.k. T... T... D... D.TT TkTk SkSk",
            "J 5... 3.3. 4... 4... 5... 4... 5... 3.3.", "7... .... 5... .... 6... 5... 5... ....",
        )
        MASMOUDI -> Spec(
            "E D... D... ..k. T... D... ..k. T... T.k.", "E D..k D.k. ..kk T.k. D.k. .kk. T.k. T.kk", "E D.kk D.tk tktk T.kk D.tk tktk T.kk TkTk", "E D... D... ..k. T... D... T.T. TkTk SkTk",
            "J 5... 5... 3.3. 5... 5... 3.3. 5... 4.4.;dd 4... .... .... .... 4... .... .... ....", "7... 6... .... 5... 6... .... 5... ....",
        )
        KARSILAMA -> Spec("E D... T... D... T...T.", "E D.k. T.k. D.k. T.k.T.", "E D.tk T.tk D.tk TkkkTk", "E D... T... D.T. T.TkSk", "J 5.3. 5.3. 5.3. 5.4.5.;vd 4... .... 4... ......", "6... 6... 6... 7...5.", Feel.DANCE)
        CURCUNA -> Spec("E D..... T... D... T.....", "E D...k. T.k. D.k. T.k.k.", "E D.k.tk T.tk D.tk TkT.k.", "E D..... T.k. D.T. TkTkSk", "J 6.3.3. 5.3. 5.3. 6.3.3.;vd 4..... .... 4... ......", "7..... 6... 6... 6.....", Feel.DANCE)
        DABKE -> Spec("vd 9... ..7. 8... ....;vt .... 7... .... 7.6.;ka ..3. ...3 ..3. ....", "vd 9... ..7. 8... ....;vt ..4. 7... ..4. 7.64", "vd 9... ..7. 8.6. ....;vt ..44 7... ..44 7.66;C .... 4... .... 4...", "vd 9... ..7. 8... ....;vt 5.5. 7.5. 5566 7777", "J 5.4. 7.4. 5.4. 7.4.;C .... 5... .... 5...", "7... ..7. 7... 6...", Feel.DANCE)
        FRAME_DRUM_SLOW -> Spec("bd 7... .... ..4. ....;dr .... 3... .... 3...", "bd 7... .... ..4. ..3.;bk .... 3... .... 3.2.", "dd 7... ...3 4... ....;dr .... 3... .... 3...;J .... ..2. .... ..2.", "bd 7... .... 4.4. 4...;RL .... .... .... 3...", "J 3... 2... 3... 2...", "7... .... .... ....", Feel.LAID_BACK)

        HASIDIC_DANCE -> Spec("K 9... 8...;S ..7. ..7.;tb ..4. ..4.", "K 9... 8...;S ..7. ..75;h 4.4. 4.4.", "K 9..4 8...;S ..73 ..75;cr .... ....;tb 4.6. 4.6.", "K 9... 8...;S 5.7. 7777;t2 .... ....", "tb 5363 5363;C ..4. ..4.", "..8. ..7.", Feel.DANCE)
        HASIDIC_WALTZ -> Spec("k 7... .... ....;bs .... 4... 4...;R .... .... 3...", "k 7... .... ....;R .... 4... 4...;sh 3.2. 3.2. 3.2.", "k 7... .... ..3.;g .... 3.3. 4...;tb .... 3... 3...", "g .... 4.4. 4.55;k 7... .... ....", "tb .... 3... 3.2.", "4... 5... 6...")
        NIGUN_WALK -> Spec("k 7... .... 6... ....;R .... 4... .... 4...", "k 7... .... 6... ..3.;C .... 3... .... 3...", "k 7... 3... 6... 3...;tb .... 4... .... 4.3.", "R .... 4... 4.4. 4.4.;k 7... .... 6... ....", "tb .... 3... .... 3...", "6... 5... 6... 5...")
        // 8/8 = 3+3+2
        BULGAR -> Spec("K 9..... 8..... 7...;S ....5. ....5. 7...;h 4.4.4. 4.4.4. 4.4.", "K 9..... 8..... 7...;S ..4.5. ..4.5. 7.5.", "K 9..... 8..... 7...;S ..445. ..445. 7.55;wb 5..... 5..... 5...", "S 5.5.6. 5.5.6. 7777;K 9..... 8..... ....", "tb 6.3.4. 6.3.4. 6.4.", "7..... 7..... 7...", Feel.DANCE)
        KLEZMER_SHER -> Spec("K 8... 6...;S ..5. .55.;wb 4... 4...", "K 8... 6...;S ..5. 5.5.;h 3.3. 3.3.", "K 8..4 6...;S ..55 .55.;tb ..4. ..4.", "K 8... 6...;S 5.55 5566;wb 4... ....", "wb 5.35 .35.", "..6. .56.", Feel.DANCE)
        // Yemenite step: a dragging, syncopated short-short-long
        YEMENITE_STEP -> Spec("D 8... ..6. .... ....;T .... .... 7... 5...;ka ..3. .... ..3. ..3.;C .... .... 4... ....", "D 8... ..6. .... ..4.;T ..3. .... 7... 5.4.", "D 8..4 ..6. .... ....;T .... 4... 7.4. 5.44;J 4.3. 4.3. 4.3. 4.3.", "D 8... ..6. .... ....;T ..4. .... 7.5. 6666", "C .... 3... 5... 3...;tb 3.3. 4.3. 5.3. 4.3.", "7... ..6. 6... ....", Feel.LAID_BACK, drag = 0.006)
        else -> null
    }
}
