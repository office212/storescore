package com.storescore.engine.catalog

import com.storescore.engine.model.AccompId as A
import com.storescore.engine.model.BassId as B
import com.storescore.engine.model.Core as I
import com.storescore.engine.model.EnergyCurve as C
import com.storescore.engine.model.FormId as F
import com.storescore.engine.model.HarmonyId as H
import com.storescore.engine.model.MelodyId as M
import com.storescore.engine.model.RhythmId as R
import com.storescore.engine.model.Role.*
import com.storescore.engine.model.ScaleId as S

internal fun CategoryBook.middleEastern() {
    base("cairo-cafe", "Cairo Cafe", "בית קפה בקהיר", "A small takht playing a warm Bayati over maqsum.", "תזמורת תח'ת קטנה בביאת חם על מקסום.",
        S.BAYATI, H.MAQAM, R.MAQSUM, 92..104, M.ORNAMENTED, A.HETEROPHONY, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.WAVES, x(48, 52, 60, 10, 24), "warm nostalgic",
        v(I.OUD, co = I.EASTERN_VIOLIN, ch = I.QANUN, bs = I.UPRIGHT_BASS, pc = I.KIT_DARBUKA),
        listOf(v(I.QANUN, ch = I.OUD), v(I.NEY), v(I.EASTERN_VIOLIN, co = I.NEY)),
        listOf(q(T.maqam("Rast", "ראסט", 1.12f), s = S.RAST, m = M.CALL_RESPONSE), q(T.on("wahda", "וואחדה", .86f, -8), r = R.WAHDA, b = B.PEDAL), q(T.maqam("Hijaz", "חיג'אז"), s = S.HIJAZ, f = F.TAQSIM_THEN_TUNE)))
    base("court-samai", "Court Samai", "סמאעי מלכותי", "The classical ten-beat samai, stately and unhurried.", "הסמאעי הקלאסי בעשר פעימות, אצילי ולא ממהר.",
        S.RAST, H.MAQAM, R.SAMAI_THAQIL, 84..96, M.ORNAMENTED, A.HETEROPHONY, B.PEDAL, F.RONDO, C.GENTLE_ARCH, x(38, 48, 58, 8, 28), "elegant spiritual",
        v(I.QANUN, co = I.OUD, ch = I.EASTERN_STRINGS, bs = I.CELLO, pc = I.KIT_RIQ),
        listOf(v(I.EASTERN_VIOLIN, ch = I.QANUN), v(I.NEY, ch = I.QANUN), v(I.OUD, ch = I.QANUN) no COUNTER),
        listOf(q(T.QUIET, a = A.DRONE, m = M.SPARSE), q(T.maqam("Suznak", "סוזנאק"), s = S.SUZNAK, m = M.CALL_RESPONSE), q(T.maqam("Bayati", "ביאת", 1.1f), s = S.BAYATI, b = B.EASTERN_OSTINATO)))
    base("dusk-taqsim", "Taqsim at Dusk", "תקסים בין ערביים", "A free improvisation in Saba, among the most sorrowful of the maqamat.", "אלתור חופשי בסבא, אחד המקאמים הנוגים ביותר.",
        S.SABA, H.MAQAM, R.RUBATO, 54..64, M.TAQSIM, A.DRONE, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(20, 34, 70, 5, 46), "wistful spiritual calm",
        v(I.NEY, ch = I.CELLO, bs = I.FRETLESS_BASS), listOf(v(I.OUD), v(I.EASTERN_VIOLIN), v(I.QANUN, ch = I.QANUN)),
        listOf(q(T.drum(1.15f), r = R.FRAME_DRUM_SLOW, f = F.TAQSIM_THEN_TUNE, pc = I.KIT_FRAME_DRUMS), q(T.maqam("Bayati", "ביאת"), s = S.BAYATI, a = A.SUSTAINED), q(T.maqam("Hijaz", "חיג'אז"), s = S.HIJAZ, m = M.CHANT)))
    base("open-desert", "Open Desert", "מדבר פתוח", "Wide-open Hijaz over a slow, heavy-footed wahda.", "חיג'אז רחב ידיים על וואחדה איטית וכבדה.",
        S.HIJAZ, H.MAQAM, R.WAHDA, 70..80, M.ORNAMENTED, A.DRONE, B.PEDAL, F.TAQSIM_THEN_TUNE, C.SLOW_BUILD, x(36, 40, 58, 8, 40), "mysterious warm",
        v(I.OUD, ch = I.DRONE, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.NEY), v(I.EASTERN_VIOLIN, ch = I.EASTERN_STRINGS), v(I.KEMENCHE)),
        listOf(q(T.on("maqsum", "מקסום", 1.2f), r = R.MAQSUM, a = A.HETEROPHONY), q(T.QUIET, r = R.FRAME_DRUM_SLOW, m = M.SPARSE, pc = I.KIT_FRAME_DRUMS), q(T.maqam("Saba", "סבא"), s = S.SABA, m = M.CHANT)))
    base("levant-ballad", "Levant Ballad", "בלדה לבנטינית", "A modern eastern ballad in Kurd, slow and heartfelt.", "בלדה מזרחית מודרנית במקאם כורד, איטית ומהלב.",
        S.KURD, H.POP_MINOR, R.POP_HALFTIME, 70..80, M.ORNAMENTED, A.ARP_WAVE, B.ROOTS_LONG, F.VERSE_CHORUS, C.SLOW_BUILD, x(40, 40, 48, 30, 36), "romantic wistful",
        v(I.EASTERN_VIOLIN, ch = I.GRAND_PIANO, pad = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, pc = I.KIT_DARBUKA), listOf(v(I.OUD), v(I.NEY, ch = I.NYLON_GUITAR), (v(I.MENS_CHOIR) was "voice")),
        listOf(q(T.QUIET, r = R.NONE, a = A.BROKEN_TENTHS), q(T.on("maqsum", "מקסום", 1.18f), r = R.MAQSUM, b = B.SYNCOPATED), q(T.maqam("Nahawand", "נהוואנד"), s = S.NAHAWAND, h = H.ROMANTIC)))
    base("alexandria-nights", "Alexandria Nights", "לילות אלכסנדריה", "Old seaside cinema glamour: Nahawand dressed as a tango.", "זוהר של קולנוע ישן על החוף: נהוואנד בלבוש של טנגו.",
        S.NAHAWAND, H.ROMANTIC, R.TANGO, 108..120, M.LYRICAL, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.SONG_AABA, C.WAVES, x(48, 46, 48, 32, 26), "romantic nostalgic elegant",
        v(I.EASTERN_VIOLIN, co = I.ACCORDION, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.ACCORDION, co = I.EASTERN_VIOLIN), v(I.QANUN), v(I.OUD, ch = I.ACCORDION)),
        listOf(q(T.CANDLE, r = R.RUMBA_BOLERO, a = A.ARP_WAVE), q(T.WALTZ, r = R.WALTZ, a = A.OOM_PAH), q(T.maqam("Hijaz Kar", "חיג'אז כאר"), s = S.HIJAZ_KAR, h = H.ANDALUSIAN)))
    base("gulf-evening", "Gulf Evening", "ערב במפרץ", "The rolling, off-centre khaliji lilt.", "המקצב החליג'י המתגלגל והמתנדנד.",
        S.HUSAYNI, H.MAQAM, R.KHALIJI, 88..98, M.CALL_RESPONSE, A.HETEROPHONY, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.WAVES, x(52, 48, 52, 8, 24), "groovy warm",
        v(I.OUD, co = I.EASTERN_STRINGS, ch = I.QANUN, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.EASTERN_VIOLIN), v(I.QANUN, ch = I.OUD), (v(I.MENS_CHOIR) was "voice")),
        listOf(q(T.SLOW, a = A.DRONE, m = M.ORNAMENTED), q(T.maqam("Sikah", "סיגה"), s = S.SIKAH, m = M.CHANT), q(T.maqam("Rast", "ראסט", 1.13f), s = S.RAST, f = F.GROOVE_LAYERS)))
    base("village-dabke", "Village Dabke", "דבקה בכפר", "Line-dance energy with big drums underneath.", "אנרגיה של מעגל דבקה, עם תופים גדולים מתחת.",
        S.BAYATI, H.MAQAM, R.DABKE, 116..130, M.FOLK_DANCE, A.HETEROPHONY, B.EASTERN_OSTINATO, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(74, 60, 45, 5, 15), "energetic festive",
        v(I.BUZUQ, ch = I.EASTERN_STRINGS, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.CLARINET), v(I.NEY, ch = I.BUZUQ), v(I.EASTERN_VIOLIN, ch = I.OUD)),
        listOf(q(T.on("malfuf", "מלפוף", .86f), r = R.MALFUF, f = F.STROPHIC_VARIATIONS), q(T.maqam("Sikah", "סיגה"), s = S.SIKAH, m = M.CALL_RESPONSE), q(T.maqam("Hijaz", "חיג'אז", 1.1f), s = S.HIJAZ, pc = I.KIT_DAVUL, m = M.RIFF)))
    base("bosphorus-ten", "Bosphorus Ten", "עשר על הבוספורוס", "Turkish-style curcuna in ten, light on its feet.", "ג'ורג'ונה בסגנון טורקי, עשר פעימות קלות רגליים.",
        S.HUSAYNI, H.MAQAM, R.CURCUNA, 144..160, M.FOLK_DANCE, A.HETEROPHONY, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.WAVES, x(56, 54, 48, 6, 20), "playful warm",
        v(I.SAZ, co = I.KEMENCHE, ch = I.QANUN, bs = I.FRETLESS_BASS, pc = I.KIT_RIQ), listOf(v(I.CLARINET), v(I.KEMENCHE, co = I.SAZ), v(I.NEY, ch = I.SAZ)),
        listOf(q(T.SLOW, a = A.DRONE, m = M.ORNAMENTED), q(T.maqam("Hijaz", "חיג'אז"), s = S.HIJAZ, f = F.TAQSIM_THEN_TUNE), q(T.maqam("Rast", "ראסט", 1.1f), s = S.RAST, pc = I.KIT_DARBUKA, m = M.CALL_RESPONSE)))
    base("persian-garden", "Persian Garden", "גן פרסי", "Persian colours in a graceful six.", "גוונים פרסיים במשקל שש חינני.",
        S.BAYATI, H.MODAL_DRONE, R.SLOW_6_8, 138..154, M.ORNAMENTED, A.OSTINATO, B.PEDAL, F.TAQSIM_THEN_TUNE, C.WAVES, x(40, 56, 56, 6, 36), "elegant wistful",
        v(I.SANTUR, ch = I.SANTUR, bs = I.FRETLESS_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.KEMENCHE), v(I.NEY), v(I.OUD)),
        listOf(q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.maqam("Husayni", "חוסייני", 1.12f), s = S.HUSAYNI, m = M.FOLK_DANCE), q(T.maqam("Nahawand", "נהוואנד"), s = S.NAHAWAND, a = A.ARP_WAVE)))
    base("baladi-street", "Baladi Street", "בלאדי ברחוב", "Earthy neighbourhood groove with a talkative soloist.", "גרוב שכונתי ואדמתי, עם סולן שלא מפסיק לדבר.",
        S.BAYATI, H.MODAL_DRONE, R.BALADI, 96..108, M.CALL_RESPONSE, A.DRONE, B.EASTERN_OSTINATO, F.GROOVE_LAYERS, C.SPARSE_TO_FULL, x(60, 52, 58, 5, 18), "groovy energetic",
        v(I.CLARINET, ch = I.EASTERN_STRINGS, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.EASTERN_VIOLIN), v(I.BUZUQ), v(I.NEY, ch = I.QANUN)),
        listOf(q(T.SLOW, m = M.TAQSIM, b = B.PEDAL), q(T.on("saidi", "סעידי", 1.1f), r = R.SAIDI, m = M.RIFF), q(T.maqam("Huzam", "הוזאם"), s = S.HUZAM, f = F.TAQSIM_THEN_TUNE)))
    base("upper-nile", "Upper Nile", "הנילוס העליון", "Proud Saidi rhythm with a raw lead and big frame drums.", "מקצב סעידי גאה, סולן מחוספס ותופים גדולים.",
        S.HUSAYNI, H.MODAL_DRONE, R.SAIDI, 100..112, M.RIFF, A.OSTINATO, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.STEADY, x(62, 50, 44, 4, 20), "energetic festive",
        v(I.KEMENCHE, ch = I.OUD, bs = I.FRETLESS_BASS, pc = I.KIT_DAVUL), listOf(v(I.NEY), v(I.BUZUQ), v(I.EASTERN_VIOLIN, co = I.NEY)),
        listOf(q(T.QUIET, m = M.ORNAMENTED, a = A.DRONE), q(T.maqam("Rast", "ראסט"), s = S.RAST, m = M.CALL_RESPONSE), q(T.on("ayoub", "איוב", 1.12f), r = R.AYOUB, m = M.CHANT)))
    base("shaded-courtyard", "Shaded Courtyard", "חצר מוצלת", "The honeyed sound of maqam Sikah on a slow afternoon.", "הצליל המתוק של מקאם סיגה, באחר צהריים איטי.",
        S.SIKAH, H.MAQAM, R.WAHDA, 78..88, M.ORNAMENTED, A.HETEROPHONY, B.PEDAL, F.TAQSIM_THEN_TUNE, C.GENTLE_ARCH, x(36, 46, 62, 6, 32), "warm spiritual",
        v(I.QANUN, co = I.NEY, ch = I.OUD, bs = I.UPRIGHT_BASS, pc = I.KIT_RIQ), listOf(v(I.OUD, ch = I.QANUN), v(I.EASTERN_VIOLIN, ch = I.QANUN), (v(I.MENS_CHOIR) was "voice")),
        listOf(q(T.maqam("Huzam", "הוזאם", .87f), s = S.HUZAM, a = A.DRONE), q(T.on("maqsum", "מקסום", 1.18f), r = R.MAQSUM, m = M.CALL_RESPONSE), q(T.maqam("Iraq", "עיראק"), s = S.IRAQ, m = M.CHANT)))
    base("aegean-nine", "Aegean Nine", "תשע על החוף", "Swaying karsilama in nine, half Turkish and half island.", "קרשילמה מתנדנדת במשקל תשע, חצי טורקית וחצי יוונית.",
        S.NIKRIZ, H.MAQAM, R.KARSILAMA, 138..154, M.FOLK_DANCE, A.HETEROPHONY, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.WAVES, x(60, 56, 50, 10, 18), "playful festive",
        v(I.CLARINET, ch = I.SAZ, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.EASTERN_VIOLIN, ch = I.OUD), v(I.BOUZOUKI), v(I.SAZ, ch = I.QANUN)),
        listOf(q(T.SLOW, a = A.DRONE, m = M.ORNAMENTED), q(T.maqam("Nahawand", "נהוואנד"), s = S.NAHAWAND, m = M.CALL_RESPONSE), q(T.maqam("Hijaz Kar", "חיג'אז כאר", 1.1f), s = S.HIJAZ_KAR, f = F.RONDO)))
    base("lantern-lounge", "Lantern Lounge", "לאונג' הפנסים", "Dim lamps, velvet cushions and a long chiftetelli.", "פנסים עמומים, כריות קטיפה וצ'יפטטלי ארוך.",
        S.HIJAZ_KAR, H.MAQAM, R.CHIFTETELLI, 72..82, M.ORNAMENTED, A.SUSTAINED, B.PEDAL, F.TAQSIM_THEN_TUNE, C.WAVES, x(36, 42, 62, 14, 38), "mysterious romantic",
        v(I.CLARINET, ch = I.EASTERN_STRINGS, bs = I.FRETLESS_BASS, pc = I.KIT_DARBUKA), listOf(v(I.OUD), v(I.KEMENCHE), v(I.QANUN, pad = I.WARM_PAD)),
        listOf(q(T.QUIET, r = R.FRAME_DRUM_SLOW, m = M.TAQSIM), q(T.on("maqsum", "מקסום", 1.2f), r = R.MAQSUM, b = B.EASTERN_OSTINATO), q(T.maqam("Hijaz", "חיג'אז"), s = S.HIJAZ, a = A.HETEROPHONY)))
    base("old-muwashah", "Old Muwashah", "מוואשח עתיק", "Poised courtly song from the Andalusian tradition.", "שירת חצר מאופקת מן המסורת האנדלוסית.",
        S.NAHAWAND, H.MAQAM, R.MASMOUDI, 84..94, M.CHANT, A.HETEROPHONY, B.PEDAL, F.RONDO, C.GENTLE_ARCH, x(40, 44, 52, 12, 34), "elegant nostalgic",
        v(I.EASTERN_VIOLIN, co = I.OUD, ch = I.QANUN, bs = I.CELLO, pc = I.KIT_RIQ), listOf(v(I.NEY), (v(I.MENS_CHOIR, ch = I.EASTERN_STRINGS) was "voice"), v(I.OUD, co = I.NEY)),
        listOf(q(T.on("samai", "סמאעי"), r = R.SAMAI_THAQIL, f = F.TAQSIM_THEN_TUNE), q(T.maqam("Rast", "ראסט", 1.1f), s = S.RAST, b = B.EASTERN_OSTINATO), q(T.maqam("Hijaz", "חיג'אז", .88f), s = S.HIJAZ, a = A.DRONE)))
    base("mizrahi-pop", "Mizrahi Pop", "פופ מזרחי", "Catchy Israeli-style eastern pop, made for singing along.", "פופ מזרחי ישראלי קליט, שקשה לא לשיר איתו.",
        S.KURD, H.POP_MINOR, R.MAQSUM, 98..110, M.HOOK, A.STRUM_POP, B.SYNCOPATED, F.VERSE_CHORUS, C.WAVES, x(66, 50, 45, 20, 16), "energetic festive",
        v(I.BOUZOUKI, ch = I.STEEL_GUITAR, pad = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, pc = I.KIT_DARBUKA), listOf(v(I.EASTERN_VIOLIN, ch = I.CLEAN_ELECTRIC), v(I.CLARINET), v(I.ACCORDION)),
        listOf(q(T.EVENING, r = R.WAHDA, a = A.ARP_WAVE), q(T.on("malfuf", "מלפוף", 1.14f), r = R.MALFUF, b = B.OCTAVES), q(T.maqam("Hijaz Kar", "חיג'אז כאר"), s = S.HIJAZ_KAR, h = H.GREEK)))
    base("jaffa-nights", "Jaffa Nights", "לילות יפו", "Sea air, old stone and a soft bolero.", "אוויר ים, אבן ישנה ובולרו רך.",
        S.NAHAWAND, H.POP_MINOR, R.RUMBA_BOLERO, 84..94, M.LYRICAL, A.ARP_WAVE, B.TUMBAO, F.VERSE_CHORUS, C.WAVES, x(42, 42, 50, 32, 30), "romantic wistful nostalgic",
        v(I.EASTERN_VIOLIN, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_DARBUKA), listOf(v(I.BOUZOUKI), v(I.ACCORDION), v(I.QANUN, ch = I.GRAND_PIANO)),
        listOf(q(T.QUIET, r = R.WAHDA, b = B.ROOTS_LONG), q(T.maqam("Kurd", "כורד"), s = S.KURD, h = H.ANDALUSIAN), q(T.LIVELY, r = R.MAQSUM, m = M.HOOK)))
    base("whirling-ney", "Whirling Ney", "ניי מסתחרר", "Circling devotional melody over deep frame drums.", "מנגינה דבקותית מסתובבת מעל תופי מסגרת עמוקים.",
        S.HUSAYNI, H.MODAL_DRONE, R.AYOUB, 80..90, M.CHANT, A.DRONE, B.PEDAL, F.GROOVE_LAYERS, C.SLOW_BUILD, x(42, 38, 48, 4, 48), "spiritual mysterious",
        v(I.NEY, ch = I.DRONE, bs = I.FRETLESS_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.KEMENCHE, co = I.NEY), v(I.MENS_CHOIR, co = I.NEY), v(I.OUD, co = I.NEY)),
        listOf(q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.maqam("Saba", "סבא"), s = S.SABA, m = M.ORNAMENTED), q(T.maqam("Rast", "ראסט", 1.12f), s = S.RAST, a = A.HETEROPHONY)))
    base("wedding-zaffa", "Wedding Zaffa", "תהלוכת חתונה", "A bright wedding procession in Ajam.", "תהלוכת חתונה זוהרת בעג'ם.",
        S.AJAM, H.FOLK_SIMPLE, R.MALFUF, 108..122, M.HOOK, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(74, 54, 38, 10, 18), "festive bright energetic",
        v(I.EASTERN_STRINGS, ch = I.QANUN, bs = I.FINGER_BASS, pc = I.KIT_DARBUKA), listOf(v(I.TRUMPET, co = I.EASTERN_STRINGS), v(I.CLARINET), v(I.ACCORDION, ch = I.OUD)),
        listOf(q(T.STEPPING, r = R.MARCH, pc = I.KIT_DAVUL, b = B.OOM), q(T.on("saidi", "סעידי"), r = R.SAIDI, m = M.CALL_RESPONSE), q(T.maqam("Nahawand", "נהוואנד"), s = S.NAHAWAND, h = H.POP_MINOR)))
    base("baghdad-evening", "Baghdad Evening", "ערב בבגדד", "Chamber music in the old Iraqi manner.", "מוזיקה קאמרית בסגנון העיראקי הישן.",
        S.IRAQ, H.MAQAM, R.CURCUNA, 120..134, M.ORNAMENTED, A.OSTINATO, B.PEDAL, F.STROPHIC_VARIATIONS, C.GENTLE_ARCH, x(42, 50, 58, 5, 30), "nostalgic wistful",
        v(I.SANTUR, co = I.KEMENCHE, ch = I.OUD, bs = I.UPRIGHT_BASS, pc = I.KIT_RIQ), listOf(v(I.KEMENCHE, co = I.SANTUR), v(I.OUD, ch = I.SANTUR), (v(I.MENS_CHOIR, ch = I.SANTUR) was "voice")),
        listOf(q(T.FREE, r = R.RUBATO, m = M.TAQSIM), q(T.maqam("Huzam", "הוזאם"), s = S.HUZAM, m = M.CHANT), q(T.maqam("Husayni", "חוסייני", 1.13f), s = S.HUSAYNI, m = M.FOLK_DANCE)))
    base("damascus-yard", "Damascus Yard", "חצר דמשקאית", "Suznak's sweet-and-sour colours beside a fountain.", "הגוונים החמוצים־מתוקים של סוזנאק ליד מזרקה.",
        S.SUZNAK, H.MAQAM, R.MAQSUM, 84..94, M.CALL_RESPONSE, A.HETEROPHONY, B.EASTERN_OSTINATO, F.TAQSIM_THEN_TUNE, C.WAVES, x(44, 50, 56, 8, 28), "warm elegant",
        v(I.OUD, co = I.QANUN, ch = I.EASTERN_STRINGS, bs = I.UPRIGHT_BASS, pc = I.KIT_RIQ), listOf(v(I.EASTERN_VIOLIN, co = I.OUD), v(I.QANUN, co = I.NEY), v(I.BUZUQ, ch = I.QANUN)),
        listOf(q(T.QUIET, r = R.WAHDA, a = A.DRONE), q(T.maqam("Rast", "ראסט", 1.12f), s = S.RAST, f = F.STROPHIC_VARIATIONS), q(T.maqam("Sikah", "סיגה"), s = S.SIKAH, m = M.ORNAMENTED)))
    base("marrakesh-market", "Marrakesh Market", "שוק במרקש", "Rolling twelve-beat trance with a low plucked bass.", "טראנס מתגלגל בשתים עשרה פעימות, עם בס פרוט ונמוך.",
        S.MINOR_PENTATONIC, H.MODAL_DRONE, R.AFRO_6_8, 126..142, M.CHANT, A.OSTINATO, B.EASTERN_OSTINATO, F.GROOVE_LAYERS, C.SLOW_BUILD, x(58, 44, 30, 6, 22), "groovy mysterious",
        v(I.OUD, ch = I.BUZUQ, bs = I.FRETLESS_BASS, pc = I.KIT_FRAME_DRUMS), listOf((v(I.MENS_CHOIR) was "voice"), v(I.EASTERN_VIOLIN), v(I.NEY, ch = I.OUD)),
        listOf(q(T.SLOW, m = M.SPARSE, a = A.DRONE), q(T.ELECTRIC, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT, bs = I.SYNTH_BASS), q(T.maqam("Bayati", "ביאת"), s = S.BAYATI, m = M.CALL_RESPONSE)))
    base("dune-electronica", "Dune Electronica", "אלקטרוניקה בדיונות", "Slow electronic sand with real quarter tones on top.", "חול אלקטרוני איטי, ומעליו רבעי טונים אמיתיים.",
        S.HIJAZ, H.MODAL_DRONE, R.DOWNTEMPO, 96..106, M.ORNAMENTED, A.SUSTAINED, B.SUB_SPARSE, F.GROOVE_LAYERS, C.SLOW_BUILD, x(50, 34, 50, 10, 40), "mysterious groovy",
        v(I.NEY, ch = I.WARM_PAD, bs = I.SUB_BASS, dr = I.KIT_ELECTRONIC, pc = I.KIT_DARBUKA), listOf(v(I.OUD), v(I.EASTERN_VIOLIN), v(I.QANUN)),
        listOf(q(T.DANCE, r = R.DEEP_HOUSE, b = B.HOUSE_OFFBEAT), q(T.maqam("Bayati", "ביאת"), s = S.BAYATI, m = M.CALL_RESPONSE), q(T.DEEP, s = S.SABA, a = A.DRONE)))
}

internal fun CategoryBook.hasidic() {
    base("dveykus-nigun", "Dveykus Nigun", "ניגון דבקות", "A slow, wordless melody that turns inward and climbs.", "ניגון איטי בלי מילים, שנכנס פנימה ומטפס.",
        S.MINOR, H.HASIDIC_MINOR, R.RUBATO, 56..66, M.NIGUN, A.SUSTAINED, B.PEDAL, F.NIGUN_PARTS, C.SLOW_BUILD, x(22, 32, 34, 28, 46), "spiritual calm wistful",
        v(I.VIOLA, ch = I.STRING_ENSEMBLE, bs = I.CELLO), listOf(v(I.VIOLIN), v(I.KLEZMER_CLARINET, ch = I.GRAND_PIANO), v(I.CELLO, ch = I.FELT_PIANO, bs = I.UPRIGHT_BASS)),
        listOf(q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.walking(1.13f), r = R.NIGUN_WALK, a = A.BLOCK_SOFT, pc = I.KIT_FRAME_DRUMS), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("tish-nigun", "Tish Nigun", "ניגון של טיש", "Friends around a long table, a hand tapping the wood.", "חברים סביב שולחן ארוך, ויד שמתופפת על העץ.",
        S.MINOR, H.HASIDIC_MINOR, R.NIGUN_WALK, 84..96, M.NIGUN, A.BLOCK_SOFT, B.ROOT_FIFTH, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(42, 42, 28, 18, 28), "spiritual warm",
        v(I.CELLO, ch = I.ACCORDION, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.KLEZMER_CLARINET), v(I.VIOLIN, co = I.CELLO), v(I.ACCORDION, ch = I.GRAND_PIANO)),
        listOf(q(T.SLOW, a = A.SUSTAINED, b = B.PEDAL), q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.mode("major", "מז'ור", 1.13f), s = S.MAJOR, h = H.HASIDIC_MAJOR)))
    base("hasidic-dance", "Hasidic Dance", "ריקוד חסידי", "Two-beat joy that pulls everyone into the circle.", "שמחה בשתי פעימות שמושכת את כולם למעגל.",
        S.HARMONIC_MINOR, H.HASIDIC_MINOR, R.HASIDIC_DANCE, 126..140, M.NIGUN, A.OOM_PAH, B.OOM, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(80, 62, 35, 15, 14), "festive energetic",
        v(I.KLEZMER_CLARINET, co = I.TRUMPET, ch = I.ACCORDION, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.VIOLIN), v(I.TRUMPET, co = I.TROMBONE), v(I.MENS_CHOIR, ch = I.GRAND_PIANO)),
        listOf(q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.mode("major", "מז'ור", 1.1f), s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.QUIET, a = A.BLOCK_SOFT, r = R.NIGUN_WALK)))
    base("bulgar", "Bulgar", "בולגר", "Three-three-two klezmer dance with laughing ornaments.", "ריקוד כליזמר בשלוש־שלוש־שתיים, עם קישוטים צוחקים.",
        S.AHAVA_RABA, H.KLEZMER, R.BULGAR, 144..160, M.KLEZMER, A.OOM_PAH, B.OOM, F.NIGUN_PARTS, C.WAVES, x(74, 64, 62, 14, 14), "festive playful energetic",
        v(I.KLEZMER_CLARINET, ch = I.ACCORDION, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.VIOLIN, bs = I.UPRIGHT_BASS), v(I.TRUMPET), v(I.MANDOLIN, bs = I.UPRIGHT_BASS)),
        listOf(q(T.SLOW, a = A.BLOCK_SOFT, b = B.ROOT_FIFTH), q(T.mode("Mi Sheberach", "מי שברך"), s = S.MI_SHEBERACH, f = F.RONDO), q(T.mode("major", "מז'ור", 1.09f), s = S.MAJOR, h = H.HASIDIC_MAJOR)))
    base("hasidic-waltz", "Hasidic Waltz", "ואלס חסידי", "A swaying three-beat nigun, eyes closed.", "ניגון מתנדנד בשלושה רבעים, בעיניים עצומות.",
        S.HARMONIC_MINOR, H.HASIDIC_MINOR, R.HASIDIC_WALTZ, 96..110, M.NIGUN, A.OOM_PAH, B.OOM, F.NIGUN_PARTS, C.WAVES, x(42, 44, 38, 26, 30), "spiritual romantic",
        v(I.VIOLIN, co = I.KLEZMER_CLARINET, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.KLEZMER_CLARINET, co = I.VIOLIN, ch = I.ACCORDION), v(I.MENS_CHOIR, ch = I.STRING_ENSEMBLE), v(I.CELLO)),
        listOf(q(T.SLOW, a = A.BROKEN_TENTHS, b = B.ROOTS_LONG), q(T.mode("major", "מז'ור"), s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.mode("Freygish", "פרייגיש", 1.13f), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH)))
    base("old-hora", "Old-Time Hora", "הורה של פעם", "Pioneer-era circle dance with a hand drum.", "ריקוד מעגל מימי החלוצים, עם תוף יד.",
        S.MINOR, H.FOLK_SIMPLE, R.HORA, 120..134, M.FOLK_DANCE, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.VERSE_CHORUS, C.SPARSE_TO_FULL, x(70, 54, 22, 10, 16), "festive nostalgic energetic",
        v(I.ACCORDION, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_DARBUKA), listOf(v(I.RECORDER, ch = I.ACCORDION), v(I.KLEZMER_CLARINET), v(I.MANDOLIN)),
        listOf(q(T.SLOW, m = M.LYRICAL, a = A.FINGERPICK), q(T.mode("Dorian", "גוון דורי"), s = S.DORIAN, m = M.CALL_RESPONSE), q(T.mode("Freygish", "פרייגיש", 1.12f), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH)))
    base("shabbat-table", "Shabbat Table", "שולחן שבת", "Candles, white cloth and a calm song everyone half-knows.", "נרות, מפה לבנה וזמר רגוע שכולם כמעט מכירים.",
        S.MAJOR, H.HASIDIC_MAJOR, R.NONE, 74..86, M.NIGUN, A.FINGERPICK, B.ROOTS_LONG, F.VERSE_CHORUS, C.GENTLE_ARCH, x(26, 36, 20, 28, 34), "warm calm spiritual",
        v(I.FLUTE, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN), (v(I.CHOIR_OO, ch = I.FELT_PIANO) was "voice"), v(I.KLEZMER_CLARINET, ch = I.GRAND_PIANO)),
        listOf(q(T.WALTZ, r = R.HASIDIC_WALTZ, a = A.ARP_WAVE), q(T.MINOR, s = S.MAGEN_AVOT, h = H.HASIDIC_MINOR), q(T.SUNNY, r = R.NIGUN_WALK, a = A.STRUM_FOLK, pc = I.KIT_SOFT_PERC)))
    base("klezmer-sigh", "Klezmer Sigh", "אנחה כליזמרית", "One voice that laughs and cries in the same breath.", "קול אחד שצוחק ובוכה באותה נשימה.",
        S.MI_SHEBERACH, H.KLEZMER, R.RUBATO, 58..68, M.KLEZMER, A.TREMOLO_BED, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(26, 40, 74, 18, 36), "wistful spiritual nostalgic",
        v(I.KLEZMER_CLARINET, ch = I.ACCORDION, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN, ch = I.STRING_ENSEMBLE), v(I.CELLO), v(I.TRUMPET_MUTED)),
        listOf(q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, a = A.DRONE), q(T.WALTZ, r = R.HASIDIC_WALTZ, a = A.OOM_PAH), q(T.MINOR, s = S.HARMONIC_MINOR, h = H.HASIDIC_MINOR, m = M.NIGUN)))
    base("wedding-joy", "Wedding Joy", "שמחת חתונה", "A full modern simcha band at the height of the dancing.", "להקת שמחות מודרנית בשיא הריקודים.",
        S.MINOR, H.HASIDIC_MINOR, R.DISCO, 126..136, M.HOOK, A.BLOCK_RHYTHMIC, B.OCTAVES, F.VERSE_CHORUS, C.WAVES, x(86, 58, 28, 25, 14), "festive energetic",
        v(I.BRASS_SECTION, ch = I.CLEAN_ELECTRIC, pad = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.KLEZMER_CLARINET, co = I.BRASS_SECTION), v(I.SYNTH_LEAD), v(I.VIOLIN, ch = I.GRAND_PIANO)),
        listOf(q(T.HALF, r = R.POP_HALFTIME, a = A.SUSTAINED), q(T.mode("major", "מז'ור"), s = S.MAJOR, h = H.HASIDIC_MAJOR, a = A.HOUSE_STABS, b = B.POP_EIGHTHS), q(T.TWO_STEP, r = R.HASIDIC_DANCE, b = B.OOM)))
    base("chuppah-walk", "Chuppah Walk", "בדרך לחופה", "Tender processional for the walk to the canopy.", "ליווי ענוג לצעדים אל החופה.",
        S.MAJOR, H.HASIDIC_MAJOR, R.NONE, 62..72, M.LYRICAL, A.BROKEN_TENTHS, B.ARCO_LINE, F.TERNARY, C.SLOW_BUILD, x(28, 34, 24, 42, 44), "romantic spiritual elegant",
        v(I.VIOLIN, ch = I.GRAND_PIANO, pad = I.STRING_ENSEMBLE, bs = I.CELLO), listOf(v(I.FLUTE, ch = I.HARP), v(I.KLEZMER_CLARINET), v(I.NYLON_GUITAR, ch = I.HARP)),
        listOf(q(T.WALTZ, r = R.NONE_3, a = A.ARP_WAVE), q(T.MINOR, s = S.HARMONIC_MINOR, h = H.HASIDIC_MINOR), q(T.VARIED, f = F.STROPHIC_VARIATIONS, r = R.NIGUN_WALK, pc = I.KIT_SOFT_PERC)))
    base("klezmer-set", "Klezmer Set", "מעגל כליזמרי", "A neat sher, with players trading phrases.", "ריקוד שר מסודר, שבו הנגנים מחליפים משפטים.",
        S.MINOR, H.KLEZMER, R.KLEZMER_SHER, 108..120, M.KLEZMER, A.OOM_PAH, B.OOM, F.RONDO, C.WAVES, x(62, 58, 52, 14, 18), "playful nostalgic",
        v(I.VIOLIN, co = I.KLEZMER_CLARINET, ch = I.ACCORDION, bs = I.UPRIGHT_BASS), listOf(v(I.KLEZMER_CLARINET, co = I.VIOLIN), v(I.MANDOLIN, co = I.VIOLIN), v(I.FLUTE, bs = I.TUBA)),
        listOf(q(T.LIVELY, r = R.BULGAR, b = B.ROOT_FIFTH, dr = I.KIT_ACOUSTIC), q(T.mode("Mi Sheberach", "מי שברך"), s = S.MI_SHEBERACH, m = M.CALL_RESPONSE), q(T.mode("Freygish", "פרייגיש", .88f), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH)))
    base("doina", "Doina", "דוינה", "Free shepherd's song before the dancing begins.", "שיר רועים חופשי, רגע לפני שהריקודים מתחילים.",
        S.MI_SHEBERACH, H.MODAL_DRONE, R.RUBATO, 60..70, M.TAQSIM, A.DRONE, B.PEDAL, F.TAQSIM_THEN_TUNE, C.SLOW_BUILD, x(28, 44, 78, 8, 34), "wistful mysterious",
        v(I.KLEZMER_CLARINET, ch = I.STRING_ENSEMBLE, bs = I.UPRIGHT_BASS), listOf(v(I.VIOLIN, ch = I.ACCORDION), (v(I.RECORDER) was "pan flute"), v(I.ACCORDION)),
        listOf(q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, m = M.KLEZMER), q(T.LIVELY, r = R.HORA, a = A.BLOCK_RHYTHMIC, pc = I.KIT_FRAME_DRUMS), q(T.MINOR, s = S.HARMONIC_MINOR, a = A.TREMOLO_BED)))
    base("yemenite-song", "Yemenite Song", "זמר תימני", "Hand drums and a supple Yemenite dance step.", "תופי יד וצעד ריקוד תימני גמיש.",
        S.HUSAYNI, H.MAQAM, R.YEMENITE_STEP, 100..112, M.CHANT, A.HETEROPHONY, B.EASTERN_OSTINATO, F.STROPHIC_VARIATIONS, C.SPARSE_TO_FULL, x(58, 48, 46, 5, 20), "festive groovy",
        v(I.NEY, ch = I.OUD, bs = I.FRETLESS_BASS, pc = I.KIT_FRAME_DRUMS), listOf((v(I.MENS_CHOIR) was "voice"), v(I.OUD, ch = I.QANUN), v(I.EASTERN_VIOLIN)),
        listOf(q(T.SLOW, r = R.FRAME_DRUM_SLOW, m = M.ORNAMENTED), q(T.maqam("Bayati", "ביאת"), s = S.BAYATI, m = M.CALL_RESPONSE), q(T.maqam("Hijaz", "חיג'אז", 1.12f), s = S.HIJAZ, pc = I.KIT_DARBUKA, f = F.NIGUN_PARTS)))
    base("yeshiva-march", "Yeshiva March", "מרש ישיבתי", "An upright marching nigun with square shoulders.", "ניגון לכת זקוף וגאה.",
        S.MAJOR, H.HASIDIC_MAJOR, R.MARCH, 108..120, M.NIGUN, A.OOM_PAH, B.OOM, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(64, 48, 20, 14, 20), "festive bright",
        v(I.TRUMPET, co = I.TROMBONE, ch = I.ACCORDION, bs = I.TUBA, dr = I.KIT_ACOUSTIC), listOf(v(I.MENS_CHOIR), v(I.KLEZMER_CLARINET, co = I.TRUMPET), v(I.FLUTE, co = I.KLEZMER_CLARINET)),
        listOf(q(T.QUIET, r = R.NIGUN_WALK, b = B.ROOT_FIFTH), q(T.MINOR, s = S.HARMONIC_MINOR, h = H.HASIDIC_MINOR), q(T.LIVELY, r = R.POLKA, m = M.FOLK_DANCE)))
    base("hasidic-pop", "Hasidic Pop", "פופ חסידי", "Contemporary, polished and heartfelt.", "עכשווי, מלוטש ומהלב.",
        S.MINOR, H.POP_MINOR, R.POP_STRAIGHT, 98..108, M.HOOK, A.ARP_UP, B.POP_EIGHTHS, F.VERSE_CHORUS, C.SLOW_BUILD, x(58, 46, 18, 32, 26), "warm energetic",
        v(I.CLEAN_ELECTRIC, ch = I.GRAND_PIANO, pad = I.STRING_ENSEMBLE, bs = I.FINGER_BASS, dr = I.KIT_ACOUSTIC), listOf(v(I.VIOLIN), (v(I.CHOIR_OO, ch = I.STEEL_GUITAR) was "voice"), v(I.KLEZMER_CLARINET)),
        listOf(q(T.SLOW, r = R.POP_HALFTIME, a = A.BROKEN_TENTHS), q(T.MAJOR, s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.DANCE, r = R.HOUSE, b = B.HOUSE_OFFBEAT, dr = I.KIT_HOUSE)))
    base("havdalah-glow", "Havdalah Glow", "אור של הבדלה", "The quiet minute when the braided candle goes out.", "הרגע השקט שבו נר ההבדלה כבה.",
        S.MAGEN_AVOT, H.HASIDIC_MINOR, R.NONE, 64..74, M.SPARSE, A.ARP_WAVE, B.ROOTS_LONG, F.TERNARY, C.DESCENDING, x(20, 26, 22, 32, 48), "calm spiritual wistful",
        v(I.NYLON_GUITAR, ch = I.NYLON_GUITAR, pad = I.WARM_PAD, bs = I.UPRIGHT_BASS), listOf(v(I.FLUTE), v(I.CELLO, ch = I.HARP), (v(I.CHOIR_OO, ch = I.FELT_PIANO) was "voice")),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.walking(1.13f), r = R.NIGUN_WALK, m = M.NIGUN, pc = I.KIT_SOFT_PERC), q(T.WALTZ, r = R.NONE_3, a = A.BROKEN_TENTHS)))
    base("melave-malka", "Melave Malka", "מלווה מלכה", "Saturday-night musicians warming up the week.", "נגנים של מוצאי שבת מחממים את השבוע.",
        S.ADONAI_MALACH, H.HASIDIC_MAJOR, R.NIGUN_WALK, 96..108, M.NIGUN, A.STRUM_FOLK, B.ROOT_FIFTH, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(50, 48, 30, 18, 22), "warm festive",
        v(I.KLEZMER_CLARINET, ch = I.STEEL_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_CAJON), listOf(v(I.VIOLIN, ch = I.ACCORDION), v(I.MANDOLIN), v(I.ACCORDION)),
        listOf(q(T.QUIET, r = R.NONE, a = A.FINGERPICK), q(T.LIVELY, r = R.HASIDIC_DANCE, b = B.OOM), q(T.MINOR, s = S.MINOR, h = H.HASIDIC_MINOR)))
    base("cantors-prayer", "Cantor's Prayer", "תפילת חזן", "Ornate prayer-hall phrases over a soft, still bed.", "סלסולי חזנות מעל מצע צלילים רך.",
        S.AHAVA_RABA, H.HASIDIC_FREYGISH, R.RUBATO, 52..62, M.TAQSIM, A.SUSTAINED, B.PEDAL, F.THROUGH_COMPOSED, C.WAVES, x(26, 36, 66, 22, 58), "spiritual wistful",
        v(I.VIOLA, ch = I.STRING_ENSEMBLE, bs = I.CELLO), listOf(v(I.CELLO, bs = I.UPRIGHT_BASS), v(I.VIOLIN, ch = I.STRING_ENSEMBLE), v(I.KLEZMER_CLARINET, ch = I.ORGAN_CHURCH)),
        listOf(q(T.mode("Magen Avot", "מגן אבות"), s = S.MAGEN_AVOT, h = H.HASIDIC_MINOR), q(T.mode("Malach", "שטייגר ה' מלך"), s = S.ADONAI_MALACH, h = H.HASIDIC_MAJOR), q(T.walking(1.15f), r = R.NIGUN_WALK, m = M.NIGUN, a = A.BLOCK_SOFT, pc = I.KIT_FRAME_DRUMS)))
    base("sephardi-piyut", "Sephardi Piyut", "פיוט ספרדי", "Synagogue poetry of the East, in true maqam.", "פיוט של קהילות המזרח, במקאם אמיתי.",
        S.HIJAZ, H.MAQAM, R.WAHDA, 76..86, M.CHANT, A.HETEROPHONY, B.PEDAL, F.NIGUN_PARTS, C.SPARSE_TO_FULL, x(38, 42, 56, 6, 32), "spiritual warm",
        v(I.EASTERN_VIOLIN, co = I.NEY, ch = I.QANUN, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.OUD, co = I.EASTERN_VIOLIN), v(I.EASTERN_VIOLIN, ch = I.OUD), v(I.NEY, co = I.EASTERN_VIOLIN)),
        listOf(q(T.maqam("Sikah", "סיגה"), s = S.SIKAH, m = M.ORNAMENTED), q(T.maqam("Rast", "ראסט", 1.15f), s = S.RAST, r = R.MAQSUM), q(T.maqam("Bayati", "ביאת", .87f), s = S.BAYATI, a = A.DRONE)))
    base("sephardi-romance", "Sephardi Romance", "רומנסה ספרדית", "An old love song carried from Spain to Salonika.", "שיר אהבה עתיק שנדד מספרד לסלוניקי.",
        S.PHRYGIAN_DOMINANT, H.ANDALUSIAN, R.SLOW_6_8, 126..140, M.ORNAMENTED, A.FINGERPICK, B.ROOTS_LONG, F.STROPHIC_VARIATIONS, C.WAVES, x(34, 42, 46, 20, 34), "romantic nostalgic",
        v(I.CELLO, ch = I.NYLON_GUITAR, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.OUD), v(I.VIOLIN), v(I.FLUTE, ch = I.HARP)),
        listOf(q(T.FREE, r = R.RUBATO, a = A.ARP_WAVE), q(T.MINOR, s = S.MINOR, h = H.FOLK_SIMPLE), q(T.LIVELY, r = R.KALAMATIANO, a = A.STRUM_FOLK)))
    base("judaica-shop", "Judaica Shop", "חנות יודאיקה", "Gentle Jewish melodies for browsing silver and books.", "מנגינות יהודיות עדינות, לדפדוף בספרים וכלי כסף.",
        S.MINOR, H.HASIDIC_MINOR, R.SOFT_BACKBEAT, 78..88, M.NIGUN, A.FINGERPICK, B.ROOTS_LONG, F.SONG_AABA, C.GENTLE_ARCH, x(32, 38, 22, 28, 28), "calm warm",
        v(I.KLEZMER_CLARINET, ch = I.NYLON_GUITAR, bs = I.ACOUSTIC_BASS, pc = I.KIT_SOFT_PERC), listOf(v(I.VIOLIN, ch = I.GRAND_PIANO), v(I.FLUTE), v(I.CELLO, ch = I.HARP)),
        listOf(q(T.MAJOR, s = S.MAJOR, h = H.HASIDIC_MAJOR), q(T.WALTZ, r = R.HASIDIC_WALTZ, a = A.OOM_PAH), q(T.QUIET, r = R.NONE, m = M.LYRICAL)))
    base("shtetl-evening", "Shtetl Evening", "ערב בשטעטל", "Village dance tunes drifting out of a wooden inn.", "מנגינות ריקוד שיוצאות מפונדק עץ קטן.",
        S.HARMONIC_MINOR, H.KLEZMER, R.HORA, 92..104, M.KLEZMER, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.STROPHIC_VARIATIONS, C.WAVES, x(52, 54, 56, 14, 22), "nostalgic warm",
        v(I.VIOLIN, ch = I.ACCORDION, bs = I.UPRIGHT_BASS), listOf(v(I.KLEZMER_CLARINET, co = I.VIOLIN), v(I.TROMBONE, ch = I.UPRIGHT_PIANO), v(I.MANDOLIN, ch = I.STEEL_GUITAR)),
        listOf(q(T.SLOW, r = R.HASIDIC_WALTZ, a = A.OOM_PAH), q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.LIVELY, r = R.KLEZMER_SHER, b = B.OOM)))
    base("jerusalem-stone", "Jerusalem Stone", "אבן ירושלמית", "Spacious and prayerful, like alleyways at dusk.", "מרווח ומלא כוונה, כמו סמטאות בין ערביים.",
        S.MINOR, H.CINEMATIC, R.FRAME_DRUM_SLOW, 70..80, M.LYRICAL, A.SUSTAINED, B.PEDAL, F.TERNARY, C.SLOW_BUILD, x(32, 32, 40, 32, 54), "spiritual mysterious calm",
        v(I.OUD, ch = I.STRING_ENSEMBLE, bs = I.UPRIGHT_BASS, pc = I.KIT_FRAME_DRUMS), listOf(v(I.VIOLIN), v(I.MENS_CHOIR), v(I.FLUTE, ch = I.HARP)),
        listOf(q(T.QUIET, r = R.NONE, a = A.ARP_WAVE), q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH), q(T.LIVELY, r = R.YEMENITE_STEP, m = M.CHANT)))
    base("yiddish-theatre", "Yiddish Theatre", "תיאטרון יידיש", "Theatre-pit melancholy with a proud tango step.", "מלנכוליה של במה ישנה, בצעד טנגו גאה.",
        S.HARMONIC_MINOR, H.ROMANTIC, R.TANGO, 112..124, M.LYRICAL, A.BLOCK_RHYTHMIC, B.ROOT_FIFTH, F.SONG_AABA, C.WAVES, x(48, 46, 42, 34, 24), "romantic nostalgic wistful",
        v(I.VIOLIN, co = I.ACCORDION, ch = I.GRAND_PIANO, bs = I.UPRIGHT_BASS), listOf(v(I.KLEZMER_CLARINET), v(I.ACCORDION, co = I.VIOLIN), v(I.CELLO, ch = I.NYLON_GUITAR)),
        listOf(q(T.SLOW, a = A.BROKEN_TENTHS, b = B.ROOTS_LONG), q(T.WALTZ, r = R.HASIDIC_WALTZ, a = A.OOM_PAH), q(T.mode("Freygish", "פרייגיש"), s = S.AHAVA_RABA, h = H.HASIDIC_FREYGISH)))
}
