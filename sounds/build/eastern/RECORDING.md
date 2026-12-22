# Recording real notes with a phone

The app has no cleanly released recording of a real oud, qanun or ney. An hour with one player fixes that. New notes replace the built ones in minutes (see the last section).

## The room and the phone

- A small furnished room: carpet, curtains, sofa. No fan, fridge, air conditioner, clock or street noise. Phone in flight mode.
- Phone on a stand or a book, not in the hand, 40 cm from the instrument. Oud and qanun: microphone towards the bridge side. Ney: 50 cm away and a little to the side, out of the air stream.
- Record WAV (or lossless / highest quality), 44.1 or 48 kHz. Turn off "voice enhancement", noise removal and automatic level.
- Loudest note first: if the level touches the top, move the phone back. Then change nothing until the end.
- Start with 10 seconds of silence. Say nothing between notes.

## How to play

Tune carefully and check again halfway. One note at a time. **Let it ring until you cannot hear it, then wait one second.** Hands off the other strings, no ornament, no vibrato. A bad note: play it again, do not stop the recording.

For every note in the list: **3 soft, 3 medium, 3 loud**. The three should be separate, natural plucks.

| Instrument | Notes | Extra |
|---|---|---|
| Oud | Every open string, then every second semitone (whole tone) on each string up to the neck joint, on the top string up to the highest comfortable note. About 20 notes from low F to high E. | Two notes per string with up-strokes. Five short damped notes. Ten seconds of tremolo on three notes. Five slides up and five down. |
| Qanun | Every second string from the lowest to the highest, all three strings of the course together, one hand. About 25 notes. | Tremolo with both hands on three notes. One slow glissando up, one down. |
| Ney | Every note of the lowest register, then the overblown registers, as far as comfortable. Each note 5 seconds, straight, then once more with your own vibrato. | Ten short notes. Five notes with a slide into them. Ten seconds of breath without a tone. |

Name each file: instrument, player, date. Example: `oud_lastname_2027-01-15.wav`. Do not send the files through a chat app that compresses sound; use a cable or a drive.

## Permission text

The player (and whoever records, if that is another person) writes, signs and sends back, together with the files:

> I played and recorded the attached sounds myself on ______ (date). They are single notes and short effects, not a copy of any other recording. I release them under Creative Commons CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/): anyone may use, change and distribute them, also commercially and inside software, without asking and without payment. I may be credited as: ______ (or: no name).
> Name, date, signature: ______

Keep the signed page with the sources; without it the notes cannot go into the app.

## Putting them in

Put the WAV in its own folder and run `python3 -I solo.py <id> <file.wav> [more.wav]` from this folder. It finds the notes, measures their pitch, cleans and layers them, checks the tuning and writes `raw/<id>/` with its manifest. Fill in player and permission in the manifest, then pack as usual.

---

<div dir="rtl">

# הקלטת צלילים אמיתיים בטלפון

אין באפליקציה הקלטה נקייה מזכויות של עוד, קאנון או ניי אמיתיים. שעה אחת עם נגן פותרת את זה. הצלילים החדשים מחליפים את הבנויים בתוך דקות.

## החדר והטלפון

- חדר קטן ומרוהט: שטיח, וילונות, ספה. בלי מאוורר, מקרר, מזגן, שעון או רעש מהרחוב. טלפון במצב טיסה.
- הטלפון על מעמד או על ספר, לא ביד, במרחק 40 ס"מ מהכלי. עוד וקאנון: המיקרופון לכיוון הגשר. ניי: 50 ס"מ, מעט מהצד, מחוץ לזרם האוויר.
- הקלטה בקובץ WAV (או באיכות הגבוהה ביותר, ללא דחיסה), 44.1 או 48 קילוהרץ. לכבות "שיפור קול", סינון רעשים ועוצמה אוטומטית.
- קודם הצליל החזק ביותר: אם העוצמה מגיעה לקצה, להרחיק את הטלפון. אחר כך לא לשנות דבר עד הסוף.
- להתחיל בעשר שניות של שקט. לא לדבר בין הצלילים.

## איך לנגן

לכוון היטב, ולבדוק שוב באמצע. צליל אחד בכל פעם. **לתת לו לצלצל עד שלא שומעים אותו, ואז לחכות עוד שנייה.** בלי לגעת במיתרים האחרים, בלי קישוטים ובלי ויברטו. צליל לא טוב: לנגן שוב, בלי לעצור את ההקלטה.

לכל צליל ברשימה: **3 חלשים, 3 בינוניים, 3 חזקים**, כל אחד פריטה נפרדת וטבעית.

| כלי | צלילים | תוספות |
|---|---|---|
| עוד | כל מיתר פתוח, ואז כל טון שלם על כל מיתר עד חיבור הצוואר, ובמיתר העליון עד הצליל הגבוה ביותר שנוח. בערך 20 צלילים, מפה נמוך עד מי גבוה. | שני צלילים בכל מיתר בפריטה כלפי מעלה. חמישה צלילים קצרים ומעומעמים. עשר שניות טרמולו על שלושה צלילים. חמש החלקות למעלה וחמש למטה. |
| קאנון | כל מיתר שני, מהנמוך עד הגבוה, שלושת מיתרי הצליל יחד, ביד אחת. בערך 25 צלילים. | טרמולו בשתי ידיים על שלושה צלילים. גליסנדו איטי אחד למעלה ואחד למטה. |
| ניי | כל צלילי המשלב הנמוך, ואז המשלבים הגבוהים, כמה שנוח. כל צליל 5 שניות, ישר, ואז פעם נוספת עם הוויברטו שלך. | עשרה צלילים קצרים. חמישה צלילים עם החלקה לתוכם. עשר שניות נשיפה בלי צליל. |

שם לכל קובץ: כלי, נגן, תאריך. לא לשלוח באפליקציית מסרים שדוחסת קול; להעביר בכבל או בכונן.

## נוסח הרשאה

הנגן (וגם מי שהקליט, אם זה אדם אחר) כותב, חותם ושולח יחד עם הקבצים:

> ניגנתי והקלטתי בעצמי את הצלילים המצורפים בתאריך ______. אלה צלילים בודדים ואפקטים קצרים, ולא העתק של הקלטה אחרת. אני משחרר/ת אותם ברישיון Creative Commons CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/): כל אחד רשאי להשתמש בהם, לשנות ולהפיץ אותם, גם באופן מסחרי ובתוך תוכנה, בלי לבקש רשות ובלי תשלום. אפשר לתת לי קרדיט בשם: ______ (או: בלי שם).
> שם, תאריך, חתימה: ______

לשמור את הדף החתום עם המקורות. בלעדיו אי אפשר להכניס את הצלילים לאפליקציה.

</div>
