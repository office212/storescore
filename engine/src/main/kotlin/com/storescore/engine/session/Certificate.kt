package com.storescore.engine.session

import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.time.LocalDate

@Serializable
enum class CertificateKind(val title: L10n) {
    TRACK(L10n("Track", "קטע מוזיקלי")),
    LONG_FORM(L10n("Long piece", "יצירה ארוכה")),
    PLAYLIST(L10n("Playlist", "פלייליסט")),
    DAY_PROGRAM(L10n("Day program", "תוכנית יומית")),
    SESSION(L10n("Playing session", "רצף השמעה")),
}

/** Names from the catalog and the composer. */
interface MusicNames {
    fun style(styleId: String): L10n
    /** The composer's title for a piece, if it is at hand. */
    fun title(request: PieceRequest): L10n? = null
    fun instruments(request: PieceRequest): List<L10n> = emptyList()
}

@Serializable
data class CertificateRow(val number: Int, val title: String, val style: String, val seed: String, val duration: String, val instruments: String?)

/** A label and its value, ready to print in one language. */
@Serializable
data class CertificateField(val label: String, val value: String)

/** The whole text of the certificate in one language, in reading order. */
@Serializable
data class CertificateText(
    val hebrew: Boolean,
    val heading: String,
    val subject: String,
    val fields: List<CertificateField>,
    val columns: List<String>,
    val rows: List<CertificateRow>,
    val totalLabel: String,
    val total: String,
    /** Explains why the rows add up to more than the total; null when they do not. */
    val totalNote: String?,
    val termsHeading: String,
    val terms: List<String>,
    val verification: String,
)

@Serializable
data class ManifestItem(
    val title: L10n,
    val styleId: String,
    val style: L10n,
    /** Decimal. A string, because many JSON readers round 64-bit numbers. */
    val seed: String,
    val seedCode: String,
    /** Length to compose at. Needed, with style, seed and mixer, to get the same music again. */
    val pieceSeconds: Int,
    val startSeconds: Double,
    val playedSeconds: Double,
    val mixer: MixerState,
    val instruments: List<L10n> = emptyList(),
    /** What the owner chose, if the piece was made from a recipe. Also needed to get the same music again. */
    val recipe: MusicRecipe? = null,
)

@Serializable
data class CertificateManifest(
    val schema: Int = 1,
    val certificate: String,
    val kind: CertificateKind,
    val appVersion: String,
    val issued: @Serializable(LocalDateText::class) LocalDate,
    val subject: L10n,
    val business: String? = null,
    val totalSeconds: Double,
    val items: List<ManifestItem>,
    val terms: List<L10n>,
) {
    fun toJson(): String = SessionCodec.json.encodeToString(serializer(), this)

    /** True if nothing that the certificate number stands for was changed after issue. This is a checksum, not a signature. */
    fun numberMatches(): Boolean = certificate == CertificateNumber.of(this)

    companion object {
        fun parse(text: String): CertificateManifest? =
            runCatching { SessionCodec.json.decodeFromString(serializer(), text) }.getOrNull()
    }
}

class CertificateContent internal constructor(val number: String, val english: CertificateText, val hebrew: CertificateText, val manifest: CertificateManifest) {
    fun text(inHebrew: Boolean) = if (inHebrew) hebrew else english
}

class Certificates(private val names: MusicNames, private val appVersion: String) {

    /** [title] is the user's title for the piece, if any. */
    fun forPiece(request: PieceRequest, title: String?, business: String?, issued: LocalDate, longForm: Boolean = false): CertificateContent {
        val frames = request.durationSec.toLong() * SAMPLE_RATE
        val one = TimedTrack(PlannedTrack(request, 0, 0, frames), title)
        return build(if (longForm) CertificateKind.LONG_FORM else CertificateKind.TRACK, null, listOf(one), frames, business, issued)
    }

    /** For a playlist, a day, or part of an endless session; see [TimedSessions]. */
    fun forSession(kind: CertificateKind, session: TimedSession, business: String?, issued: LocalDate): CertificateContent =
        build(kind, session.name, session.tracks, session.totalFrames, business, issued)

    private fun build(
        kind: CertificateKind, name: String?, tracks: List<TimedTrack>, totalFrames: Long, business: String?, issued: LocalDate,
    ): CertificateContent {
        val items = tracks.mapIndexed { i, t ->
            val r = t.track.request
            ManifestItem(
                title = t.title?.takeIf { it.isNotBlank() }?.let { L10n(it, it) } ?: names.title(r) ?: L10n("Track ${i + 1}", "קטע ${i + 1}"),
                styleId = r.styleId, style = names.style(r.styleId),
                seed = r.seed.toString(), seedCode = SeedCode.of(r.seed),
                pieceSeconds = r.durationSec, startSeconds = seconds(t.track.startFrame), playedSeconds = seconds(t.track.playFrames),
                mixer = r.mixer, instruments = names.instruments(r), recipe = r.recipe,
            )
        }
        val subject = name?.takeIf { it.isNotBlank() }?.let { L10n(it, it) } ?: items.firstOrNull()?.title ?: kind.title
        val unnumbered = CertificateManifest(
            certificate = "", kind = kind, appVersion = appVersion, issued = issued, subject = subject,
            business = business?.trim()?.takeIf { it.isNotEmpty() }, totalSeconds = seconds(totalFrames), items = items,
            terms = CertificateWords.terms + CertificateWords.verification,
        )
        val manifest = unnumbered.copy(certificate = CertificateNumber.of(unnumbered))
        return CertificateContent(manifest.certificate, text(manifest, false), text(manifest, true), manifest)
    }

    private fun text(m: CertificateManifest, he: Boolean): CertificateText {
        val w = CertificateWords
        val overlapping = m.items.sumOf { it.playedSeconds } > m.totalSeconds + 0.5
        return CertificateText(
            hebrew = he,
            heading = w.heading.get(he),
            subject = m.subject.get(he),
            fields = listOfNotNull(
                CertificateField(w.number.get(he), m.certificate),
                m.business?.let { CertificateField(w.business.get(he), it) },
                CertificateField(w.issued.get(he), Format.date(m.issued, he)),
                CertificateField(w.covers.get(he), m.kind.title.get(he)),
                CertificateField(w.contents.get(he), Format.tracks(m.items.size, he)),
                CertificateField(w.version.get(he), "StoreScore ${m.appVersion}"),
            ),
            columns = w.columns.map { it.get(he) },
            rows = m.items.mapIndexed { i, item ->
                CertificateRow(
                    i + 1, item.title.get(he), item.style.get(he), item.seedCode, Format.duration(item.playedSeconds.toLong()),
                    item.instruments.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.get(he) },
                )
            },
            totalLabel = w.total.get(he),
            total = Format.duration(m.totalSeconds.toLong()),
            totalNote = if (overlapping) w.overlap.get(he) else null,
            termsHeading = w.termsHeading.get(he),
            terms = w.terms.map { it.get(he) },
            verification = w.verification.get(he),
        )
    }

    private fun seconds(frames: Long) = frames.toDouble() / SAMPLE_RATE
}

/** The wording. It states what StoreScore knows and grants, and nothing about what a court or an authority would decide. */
internal object CertificateWords {
    val heading = L10n("Certificate of Origin and Licence", "אישור מקור ורישיון שימוש")
    val number = L10n("Certificate number", "מספר אישור")
    val business = L10n("Business", "שם העסק")
    val issued = L10n("Date of issue", "תאריך הנפקה")
    val covers = L10n("Covers", "סוג התוכן")
    val contents = L10n("Contents", "היקף")
    val version = L10n("Composed with", "הולחן באמצעות")
    val total = L10n("Total running time", "משך כולל")
    val overlap = L10n(
        "Neighbouring tracks overlap while one fades into the next, so the total is shorter than the sum of the tracks.",
        "בכל מעבר בין קטעים יש חפיפה קצרה, ולכן המשך הכולל קצר מסכום משכי הקטעים.",
    )
    val columns = listOf(
        L10n("No.", "מס׳"), L10n("Title", "שם הקטע"), L10n("Style", "סגנון"), L10n("Seed", "קוד יצירה"), L10n("Duration", "משך"), L10n("Instruments", "כלים"),
    )
    val termsHeading = L10n("What this means", "מה זה אומר")

    val terms = listOf(
        L10n(
            "The music listed here was composed by the StoreScore software on this device. Each track was generated from the seed shown next to it.",
            "המוזיקה המפורטת כאן הולחנה על ידי תוכנת StoreScore במכשיר הזה. כל קטע נוצר מתוך קוד היצירה שמופיע לצידו.",
        ),
        L10n(
            "The maker of StoreScore claims no copyright in this music and no royalties for it.",
            "היוצרים של StoreScore אינם טוענים לזכויות יוצרים במוזיקה הזו ואינם דורשים עליה תמלוגים.",
        ),
        L10n(
            "The maker of StoreScore grants the holder of this certificate a perpetual, worldwide, royalty-free right to use this music for any purpose, " +
                "including commercial ones: playing it to the public in business premises, and using it in advertisements and videos.",
            "היוצרים של StoreScore מעניקים למחזיק האישור רשות להשתמש במוזיקה הזו לכל מטרה, גם מסחרית, בכל העולם, ללא הגבלת זמן וללא תמלוגים. " +
                "הרשות כוללת השמעה לקהל בבית העסק ושימוש בפרסומות ובסרטונים.",
        ),
        L10n(
            "StoreScore does not require a performance-royalty subscription for playing this music.",
            "StoreScore אינה דורשת מנוי או תשלום תמלוגים עבור השמעת המוזיקה הזו.",
        ),
        L10n(
            "StoreScore has not registered this music with any collecting society.",
            "StoreScore לא רשמה את המוזיקה הזו באף תאגיד תמלוגים.",
        ),
        L10n(
            "This certificate covers only music generated by StoreScore. It does not cover other music played on the premises, such as radio, streaming services or recordings.",
            "האישור חל רק על מוזיקה שנוצרה ב-StoreScore. הוא אינו חל על מוזיקה אחרת שמושמעת בבית העסק, למשל מהרדיו, משירותי סטרימינג או מהקלטות.",
        ),
        L10n(
            "Licences that local authorities or rights organisations require for playing other music are not affected by this certificate.",
            "האישור אינו משנה דבר לגבי רישיונות שרשויות או תאגידי תמלוגים דורשים עבור השמעת מוזיקה אחרת.",
        ),
        L10n(
            "This certificate states facts about where the music came from. It is not legal advice.",
            "האישור מפרט עובדות על מקור המוזיקה ואינו מהווה ייעוץ משפטי.",
        ),
    )

    val verification = L10n(
        "To verify: the same version of StoreScore, given the same style, length, settings and seed, generates the same music again.",
        "לאימות: אותה גרסה של StoreScore, עם אותו סגנון, אותו משך, אותן הגדרות ואותו קוד יצירה, תפיק שוב את אותה המוזיקה.",
    )
}

/** 32 symbols without I, L, O and U, so a code survives being read out over the phone. */
internal object Base32 {
    const val SYMBOLS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    fun value(c: Char): Int = when (val u = c.uppercaseChar()) {
        'O' -> 0
        'I', 'L' -> 1
        else -> SYMBOLS.indexOf(u)
    }
}

/** A seed as people see it, e.g. 7K2M-09QF-XB31C. Lossless. */
object SeedCode {
    fun of(seed: Long): String {
        val s = CharArray(13) { Base32.SYMBOLS[((seed ushr (60 - 5 * it)) and 31).toInt()] }.concatToString()
        return "${s.substring(0, 4)}-${s.substring(4, 8)}-${s.substring(8)}"
    }

    /** Accepts any case, spacing and the usual look-alikes; null if it is not a seed code. */
    fun parse(code: String): Long? {
        val values = code.filter { it != '-' && !it.isWhitespace() }.map(Base32::value)
        // 13 symbols hold 65 bits; the first may use only 4 of its 5.
        if (values.size != 13 || values.any { it < 0 } || values[0] > 15) return null
        return values.fold(0L) { acc, v -> (acc shl 5) or v.toLong() }
    }
}

internal object CertificateNumber {
    /** 60 bits of a SHA-256 over every stated fact, each field length-prefixed so that no two contents read the same. */
    fun of(m: CertificateManifest): String {
        val text = StringBuilder()
        fun put(v: Any?) { val s = v?.toString() ?: "-"; text.append(s.length).append(':').append(s) }
        put(m.schema); put(m.kind.name); put(m.appVersion); put(m.issued); put(m.subject.en); put(m.subject.he); put(m.business)
        put(Math.round(m.totalSeconds * SAMPLE_RATE)); put(m.items.size)
        for (i in m.items) {
            put(i.title.en); put(i.title.he); put(i.styleId); put(i.style.en); put(i.style.he); put(i.seed); put(i.seedCode); put(i.pieceSeconds)
            put(Math.round(i.startSeconds * SAMPLE_RATE)); put(Math.round(i.playedSeconds * SAMPLE_RATE))
            for ((role, p) in i.mixer.parts.entries.sortedBy { it.key }) {
                put(role.name); put(p.instrumentId); put(p.volume.toRawBits()); put(p.mute); put(p.solo)
            }
            put(i.instruments.size); for (n in i.instruments) { put(n.en); put(n.he) }
            // Numbers issued before there were recipes have to stay valid.
            i.recipe?.let { r ->
                put(r.styleId); put(r.instruments.size); r.instruments.forEach(::put); put(r.scale?.name); put(r.rhythm?.name); put(r.bpm); put(r.energy?.toRawBits())
            }
        }
        for (t in m.terms) { put(t.en); put(t.he) }
        val hash = MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray(Charsets.UTF_8))
        var bits = 0L
        for (i in 0 until 8) bits = (bits shl 8) or (hash[i].toLong() and 0xff)
        val s = CharArray(12) { Base32.SYMBOLS[((bits ushr (59 - 5 * it)) and 31).toInt()] }.concatToString()
        return "SS-${s.substring(0, 4)}-${s.substring(4, 8)}-${s.substring(8)}"
    }
}

/** Written out by hand because java.time's month names differ between Android versions, and a certificate must not. */
object Format {
    private val EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val HE = listOf("ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר")

    fun date(d: LocalDate, hebrew: Boolean): String =
        if (hebrew) "${d.dayOfMonth} ב${HE[d.monthValue - 1]} ${d.year}" else "${d.dayOfMonth} ${EN[d.monthValue - 1]} ${d.year}"

    /** h:mm:ss */
    fun duration(seconds: Long): String {
        fun two(n: Long) = n.toString().padStart(2, '0')
        return "${seconds / 3600}:${two(seconds / 60 % 60)}:${two(seconds % 60)}"
    }

    fun tracks(n: Int, hebrew: Boolean): String = when {
        hebrew -> when (n) { 1 -> "קטע אחד"; 2 -> "שני קטעים"; else -> "${grouped(n)} קטעים" }
        n == 1 -> "1 track"
        else -> "${grouped(n)} tracks"
    }

    private fun grouped(n: Int) = n.toString().reversed().chunked(3).joinToString(",").reversed()
}
