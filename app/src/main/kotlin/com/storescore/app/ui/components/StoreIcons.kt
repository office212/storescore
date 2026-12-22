package com.storescore.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.StyleCategory

/**
 * Our own icon set: 24 grid, 3 unit margin, one 1.5 stroke, round caps and joins, as thin as the bars of a window.
 * Only transport controls are solid. Only [Back], [Chevron], [VolumeUp] and [VolumeOff] mirror in Hebrew.
 */
object StoreIcons {
    private const val STROKE = 1.5f

    private fun o(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"
    private fun dot(x: Float, y: Float) = "M$x ${y}h.01"

    private fun icon(vararg paths: String, solid: Boolean = false, mirror: Boolean = false): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.NONE) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f, autoMirror = mirror).apply {
            for (p in paths) addPath(
                pathData = addPathNodes(p),
                fill = if (solid) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black), strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    // Transport. Solid, never mirrored: they show the direction of tape, not of reading.
    val Play by icon("M8 5.2l11 6.8l-11 6.8z", solid = true)
    val Pause by icon("M7.3 5.5h2.2v13h-2.2z", "M14.5 5.5h2.2v13h-2.2z", solid = true)
    val Stop by icon("M6.8 6.8h10.4v10.4h-10.4z", solid = true)
    val Next by icon("M5.5 6l9 6l-9 6z", "M18.5 6v12", solid = true)
    val Previous by icon("M18.5 6l-9 6l9 6z", "M5.5 6v12", solid = true)
    val Skip by icon("M4 6.5l7 5.5l-7 5.5z", "M13 6.5l7 5.5l-7 5.5z", solid = true)
    val Shuffle by icon("M3.5 7h3c5 0 6 10 11 10h3", "M3.5 17h3c1.8 0 3-1.3 4-3", "M13 10c1-1.7 2.4-3 4.5-3h3", "M18 4.5l2.5 2.5l-2.5 2.5", "M18 14.5l2.5 2.5l-2.5 2.5")
    val Repeat by icon("M4 11.5v-1a4 4 0 0 1 4-4h12", "M17.5 4l2.5 2.5l-2.5 2.5", "M20 12.5v1a4 4 0 0 1-4 4h-12", "M6.5 20l-2.5-2.5l2.5-2.5")
    val RepeatOne by icon("M4 11.5v-1a4 4 0 0 1 4-4h12", "M17.5 4l2.5 2.5l-2.5 2.5", "M20 12.5v1a4 4 0 0 1-4 4h-12", "M6.5 20l-2.5-2.5l2.5-2.5", "M11 10.8l1.4-.8v4.2")

    private const val HEART = "M12 19.5c-4.8-3.4-8.3-6.4-8.3-10.1a4.4 4.4 0 0 1 8.3-2.1a4.4 4.4 0 0 1 8.3 2.1c0 3.7-3.5 6.7-8.3 10.1z"
    val Heart by icon(HEART)
    val HeartFilled by icon(HEART, solid = true)

    // Everyday
    val Search by icon(o(10.5f, 10.5f, 6.5f), "M15.4 15.4l5.1 5.1")
    val Filter by icon("M4 7h16", "M7 12h10", "M10 17h4")
    val Home by icon("M4 11l8-6.8l8 6.8v8.5h-5.5v-5.5h-5v5.5h-5.5z")
    /** The slanted window that our light falls through: the mark of the app, and of its styles. */
    val Window by icon("M4.500 4h9.500l5.500 16h-9.500z", "M9.250 4l5.500 16", "M7.200 11.900h9.600")
    /** A tune being drawn. */
    val Create by icon("M3 15.500c1.800-7 4-7.500 5.700-2.600c1.600 4.800 3.500 5.300 5-.600c.900-3.500 2-5 3.800-5.300", "M18.500 13.500v6", "M15.500 16.500h6")
    val Library by icon("M4.5 4.5v15", "M9 4.5v15", "M13.2 5.3l4.6 14.2")
    val Playlist by icon("M4 6.5h16", "M4 11.5h9", "M4 16.5h9", "M17 11.8l4 2.6l-4 2.6z")
    val Queue by icon("M4 6.5h16", "M4 12h16", "M4 17.5h10")
    val Calendar by icon("M4 6h16v14h-16z", "M4 10.5h16", "M8.5 3.5v4", "M15.5 3.5v4", "M10.5 15.2l1.4 1.4l2.6-2.9")
    val Week by icon("M4 6h16v14h-16z", "M4 10.5h16", "M8.5 3.5v4", "M15.5 3.5v4", dot(8f, 15.2f), dot(12f, 15.2f), dot(16f, 15.2f))
    val Clock by icon(o(12f, 12f, 8.5f), "M12 7v5.2l3.4 2")
    val SleepTimer by icon("M19.8 14.3a8.2 8.2 0 1 1-10.1-10.1a6.6 6.6 0 0 0 10.1 10.1z", "M15 4.5h4.5l-4.5 5h4.5")
    val Counter by icon("M7 3.5h10v13h-10z", "M4.5 20.5h15", "M12 16.5v4", "M12 7.2v3l1.7 1.2")
    val Share by icon("M12 14.5v-11", "M8 7.2l4-3.9l4 3.9", "M7.5 11h-2.5v9.5h14v-9.5h-2.5")
    val Export by icon("M12 3.5v11", "M8 10.8l4 3.9l4-3.9", "M4.5 16v4.5h15v-4.5")
    val Certificate by icon("M20 12.5v-8h-16v12h7", "M7.5 8.5h9", "M7.5 12h4", o(16.5f, 14.8f, 2.9f), "M14.8 17.3v4l1.7-1.1l1.7 1.1v-4")
    val Settings by icon("M12 3.2l7.6 4.4v8.8l-7.6 4.4l-7.6-4.4v-8.8z", o(12f, 12f, 3f))
    val Mixer by icon("M6 4v16", "M12 4v16", "M18 4v16", "M4 15h4", "M10 8.5h4", "M16 12.5h4")
    val Swap by icon("M4 8.5h15", "M15.5 5l3.5 3.5l-3.5 3.5", "M20 15.5h-15", "M8.5 12l-3.5 3.5l3.5 3.5")
    val VolumeUp by icon("M4 9.5h3.5l5-4.2v13.4l-5-4.2h-3.5z", "M15.8 9c1.6 1.7 1.6 4.3 0 6", "M18.5 6.4c3 3.1 3 8.1 0 11.2", mirror = true)
    val VolumeOff by icon("M4 9.5h3.5l5-4.2v13.4l-5-4.2h-3.5z", "M16 9.7l4.6 4.6", "M20.6 9.7l-4.6 4.6", mirror = true)
    /** One channel standing out of the row. */
    val Solo by icon("M9 4h6v16h-6z", "M4.5 10.5v3", "M19.5 10.5v3")
    val Audition by icon("M4 13.5v-1.5a8 8 0 0 1 16 0v1.5", "M4 13.5h3.4v6h-1.4a2 2 0 0 1-2-2z", "M20 13.5h-3.4v6h1.4a2 2 0 0 0 2-2z")
    val DragHandle by icon("M5 9.5h14", "M5 14.5h14")
    val Duplicate by icon("M8.5 8.5h11.5v11.5h-11.5z", "M15.5 5.5v-1.5h-11.5v11.5h1.5")
    val Delete by icon("M4 6.5h16", "M9 6.5v-3h6v3", "M6 6.5l1 14h10l1-14", "M10.2 10.5v6", "M13.8 10.5v6")
    val Add by icon("M12 5v14", "M5 12h14")
    /** A bookmark: this very track is kept. */
    val Save by icon("M6.500 3.500h11v17l-5.500-4.500l-5.500 4.500z")
    val Minus by icon("M5 12h14")
    val Edit by icon("M4 20l.9-4.3l10.9-10.9a2.4 2.4 0 0 1 3.4 3.4l-10.9 10.9z", "M13.6 7l3.4 3.4")
    val More by icon(o(5.5f, 12f, .6f), o(12f, 12f, .6f), o(18.5f, 12f, .6f), solid = true)
    val Check by icon("M4.5 12.5l5 5l10-10.5")
    val Close by icon("M6 6l12 12", "M18 6l-12 12")
    val Back by icon("M20 12h-15.5", "M10.5 5.5l-6.5 6.5l6.5 6.5", mirror = true)
    val Chevron by icon("M9.5 5.5l6.5 6.5l-6.5 6.5", mirror = true)
    val ChevronDown by icon("M5.5 9.5l6.5 6.5l6.5-6.5")
    val ArrowUp by icon("M12 19.5v-15", "M5.5 10.5l6.5-6.5l6.5 6.5")
    val ArrowDown by icon("M12 4.5v15", "M5.5 13.5l6.5 6.5l6.5-6.5")
    val Battery by icon("M3 8h15.5v8h-15.5z", "M21 11v2", "M6.3 11v2", "M9.6 11v2")
    val Warning by icon("M12 4l9 15.8h-18z", "M12 10v4.5", dot(12f, 17f))
    val Info by icon(o(12f, 12f, 8.5f), "M12 11.3v5", dot(12f, 7.9f))
    val Dice by icon("M4.5 4.5h15v15h-15z", o(8.6f, 8.6f, .35f), o(15.4f, 8.6f, .35f), o(12f, 12f, .35f), o(8.6f, 15.4f, .35f), o(15.4f, 15.4f, .35f))
    val Seed by icon("M12 20.5v-8", "M12 12.5c0-4 2.5-6.8 7.5-7c.2 4.8-2.5 7.2-7.5 7z", "M12 16c0-3-2-5.2-6.5-5.5c0 3.8 2.2 5.7 6.5 5.5z")
    val Template by icon("M4 4.5h16v5h-16z", "M4 13.5h6.5v6h-6.5z", "M14.5 13.5h5.5v6h-5.5z")
    val Star by icon("M12 3.8l2.5 5.3l5.8 .800l-4.2 4l1 5.8l-5.1-2.8l-5.1 2.8l1-5.8l-4.2-4l5.8-.8z")
    val Theme by icon(o(12f, 12f, 8.5f), "M12 3.5v17", "M12 8.5h7.5", "M12 12h8.3", "M12 15.5h7.5")
    val Language by icon("M3.5 5.5h9", "M8 3.5v2", "M11 5.5c-.8 4-3.5 7-7 8.5", "M5.5 8.5c1.2 2.5 3 4.2 5.5 5.3", "M11.5 20.5l4.2-10.5l4.3 10.5", "M13 17h5.5")

    // Instrument categories
    private val Piano by icon("M3.5 5h17v14h-17z", "M9.17 19v-5.5", "M14.83 19v-5.5", "M7.6 5v8.5h3.1v-8.5", "M13.3 5v8.5h3.1v-8.5")
    private val Strings by icon(
        "M10 9.5c-2 0-3.2 1-3.2 2.6c0 1 .7 1.4 .7 2.1c0 .9-1.5 1.3-1.5 3.2c0 2.1 1.7 3.4 4 3.4s4-1.3 4-3.4c0-1.9-1.5-2.3-1.5-3.2c0-.7 .7-1.1 .7-2.1c0-1.6-1.2-2.6-3.2-2.6z",
        "M10 14.5v-11.5", "M8 4.5h4", "M8.6 17.4h2.8", "M19.5 3.5l-2.5 17",
    )
    private val EasternStrings by icon("M12 9.5c-1.2 1.6-5.5 2.9-5.5 6.7c0 2.9 2.4 4.8 5.5 4.8s5.5-1.9 5.5-4.8c0-3.8-4.3-5.1-5.5-6.7z", "M12 9.5v-5l4.5-1.5", o(12f, 15f, 1.6f), "M10.2 18.7h3.6")
    private val Winds by icon("M10.3 3h3.4v12.5l2.3 5.5h-8l2.3-5.5z", dot(12f, 7f), dot(12f, 10.2f), dot(12f, 13.4f))
    private val Brass by icon("M3 9.5v3.5", "M3 11.2h10c3.2 0 5.5-1.7 8-4.7v9.5c-2.5-3-4.8-4.8-8-4.8", "M6.5 11.2v3.3a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2v-3.2", "M7.7 11v-3.8", "M10.5 11v-3.8", "M13.3 11v-3.8")
    private val Guitar by icon("M12 10.2c-2.4 0-3.5 1-3.5 2.3c0 1.2-2.3 1.7-2.3 4.5c0 2.5 2.5 4 5.8 4s5.8-1.5 5.8-4c0-2.8-2.3-3.3-2.3-4.5c0-1.3-1.1-2.3-3.5-2.3z", "M12 13.8v-10.8", "M10 3h4", o(12f, 15.6f, 1.8f))
    private val Bass by icon("M6.7 9.6c-.5-3 1.8-5.1 4.8-5.1c3.2 0 5.2 2.2 5.2 5.3c0 5-4 8.5-10.2 10.2", o(8.2f, 9.4f, 1.2f), dot(20f, 7.5f), dot(20f, 12f))
    private val Drums by icon("M4 11c0-1.7 3.6-3 8-3s8 1.3 8 3s-3.6 3-8 3s-8-1.3-8-3z", "M4 11v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6", "M12.5 10.5l7.5-7", "M9.5 10.5l-5-6")
    private val EasternPercussion by icon("M5 5.5c0-1.1 3.1-2 7-2s7 .9 7 2s-3.1 2-7 2s-7-.9-7-2z", "M5 5.5c0 4.5 4.5 5.5 4.5 9.5l-1.8 5.5h8.6l-1.8-5.5c0-4 4.5-5 4.5-9.5")
    private val Synth by icon("M3 9c3-5 6-5 9 0s6 5 9 0", "M3 15.5c3-5 6-5 9 0s6 5 9 0")
    private val Choir by icon(o(8.5f, 8f, 3.3f), "M3 19.5c0-3.5 2.4-5.5 5.5-5.5s5.5 2 5.5 5.5", "M15.3 5.5c1.4 1.5 1.4 3.7 0 5.2", "M18.3 3.5c2.5 2.6 2.5 6.6 0 9.2")
    private val Mallets by icon("M3.2 5h3v14h-3z", "M8.3 6.5h3v11h-3z", "M13.4 8h3v8h-3z", "M18.5 9.5h2.5v5h-2.5z")
    private val Gong by icon("M4 20.5v-16.5h16v16.5", o(12f, 13f, 4.8f), o(12f, 13f, 1.3f), "M9.5 4v4.9", "M14.5 4v4.9")

    fun of(category: InstrumentCategory): ImageVector = when (category) {
        InstrumentCategory.PIANO_KEYS -> Piano
        InstrumentCategory.STRINGS -> Strings
        InstrumentCategory.EASTERN_STRINGS -> EasternStrings
        InstrumentCategory.WINDS -> Winds
        InstrumentCategory.BRASS -> Brass
        InstrumentCategory.GUITAR_PLUCKED -> Guitar
        InstrumentCategory.BASS -> Bass
        InstrumentCategory.DRUMS -> Drums
        InstrumentCategory.EASTERN_PERCUSSION -> EasternPercussion
        InstrumentCategory.SYNTH_PADS -> Synth
        InstrumentCategory.CHOIR -> Choir
        InstrumentCategory.BELLS_MALLETS -> Mallets
        InstrumentCategory.WORLD -> Gong
    }

    // Style categories, shared with business types where the idea is the same
    private val Cup by icon("M4.5 9.5h12v4.5a5 5 0 0 1-5 5h-2a5 5 0 0 1-5-5z", "M16.5 11h1.3a2.3 2.3 0 0 1 0 4.6h-1.5", "M8.5 6.5c-.9-1.1 .9-1.9 0-3", "M12.5 6.5c-.9-1.1 .9-1.9 0-3")
    private val Hanger by icon("M12 9v-1c0-1.2 2-1.4 2-3a2 2 0 0 0-4 0", "M12 9l8.2 6.3c1.2 .9 .6 2.7-.9 2.7h-14.6c-1.5 0-2.1-1.8-.9-2.7z")
    private val Lotus by icon("M12 19c-2.6-2.2-4-4.8-4-7.3s1.4-4.9 4-6.7c2.6 1.8 4 4.2 4 6.7s-1.4 5.1-4 7.3z", "M8 10.8c-1.6-.7-3.2-.9-5-.6c.8 5.2 4 8.5 9 8.8c5-.3 8.2-3.6 9-8.8c-1.8-.3-3.4-.1-5 .6")
    private val HotelBell by icon("M4 16.5a8 8 0 0 1 16 0z", "M3 20h18", "M12 8.5v-3", "M10 5h4")
    private val Desk by icon("M5.5 5.5h13v9.5h-13z", "M3 18.5h18")
    private val Balloon by icon("M12 15.5c-3.3-1.6-5.5-4-5.5-7a5.5 5.5 0 0 1 11 0c0 3-2.2 5.4-5.5 7z", "M12 15.5c-1.6 1.9 1.6 3.3 0 5.5", "M14.6 8.2a2.5 2.5 0 0 0-2.2-2.2")
    private val EightStar by icon("M6.5 6.5h11v11h-11z", "M12 4.2l7.8 7.8l-7.8 7.8l-7.8-7.8z")
    private val Candles by icon("M6 11h4v7h-4z", "M14 11h4v7h-4z", "M3.5 20.5h17", "M8 8.2c-1.6-1.3-1-2.8 0-4.7c1 1.9 1.6 3.4 0 4.7z", "M16 8.2c-1.6-1.3-1-2.8 0-4.7c1 1.9 1.6 3.4 0 4.7z")
    private val SunSea by icon("M7 12.5a5 5 0 0 1 10 0", "M12 4.8v-1.5", "M5.9 7.4l-1.1-1.1", "M18.1 7.4l1.1-1.1", "M3 16c1.5-1.3 3-1.3 4.5 0s3 1.3 4.5 0s3-1.3 4.5 0s3 1.3 4.5 0", "M3 20c1.5-1.3 3-1.3 4.5 0s3 1.3 4.5 0s3-1.3 4.5 0s3 1.3 4.5 0")
    private val Sax by icon("M19 3.5h-2.3c-1.1 0-1.8 .7-2 1.8l-1.9 9.5c-.3 1.7-2.8 1.5-2.8-.3v-1.5h-5.5c.2 4.9 2.2 7.5 6 7.5c3.5 0 5.3-2 6-5.6l1.5-7.9", dot(15.8f, 8.6f), dot(15.1f, 12f))
    private val Column by icon("M5 4.5h14", "M6.5 7.5h11", "M8 7.5v9.5", "M12 7.5v9.5", "M16 7.5v9.5", "M6.5 17h11", "M5 20h14")
    private val Cassette by icon("M3 6h18v12h-18z", o(8.3f, 11.2f, 1.7f), o(15.7f, 11.2f, 1.7f), "M7.5 18l1.2-2.8h6.6l1.2 2.8")
    private val SquareWave by icon("M3 12h3v-5.5h6v11h6v-5.5h3")
    private val SoundHole by icon(o(12f, 12f, 7f), "M9 3v18", "M12 3v18", "M15 3v18")
    private val Globe by icon(o(12f, 12f, 8.5f), "M3.5 12h17", "M12 3.5c4.7 5 4.7 12 0 17c-4.7-5-4.7-12 0-17z")
    private val Snowflake by icon("M12 3v18", "M4.2 7.5l15.6 9", "M19.8 7.5l-15.6 9", "M9.7 4.5l2.3 2.2l2.3-2.2", "M9.7 19.5l2.3-2.2l2.3 2.2", "M4.4 10.9l3-.9l-.7-3.1", "M19.6 13.1l-3 .9l.7 3.1", "M19.6 10.9l-3-.9l.7-3.1", "M4.4 13.1l3 .9l-.7 3.1")

    fun of(category: StyleCategory): ImageVector = when (category) {
        StyleCategory.CAFE -> Cup
        StyleCategory.RETAIL -> Hanger
        StyleCategory.SPA -> Lotus
        StyleCategory.HOTEL -> HotelBell
        StyleCategory.OFFICE -> Desk
        StyleCategory.KIDS -> Balloon
        StyleCategory.MIDDLE_EASTERN -> EightStar
        StyleCategory.HASIDIC -> Candles
        StyleCategory.MEDITERRANEAN -> SunSea
        StyleCategory.JAZZ -> Sax
        StyleCategory.CLASSICAL -> Column
        StyleCategory.LOFI -> Cassette
        StyleCategory.ELECTRONIC -> SquareWave
        StyleCategory.ACOUSTIC -> SoundHole
        StyleCategory.WORLD -> Globe
        StyleCategory.SEASONAL -> Snowflake
    }

    // Business types
    private val Cutlery by icon("M7.5 3v18", "M4.5 3v4.5a3 3 0 0 0 6 0v-4.5", "M17 21v-18c-2.3 1.3-3.5 4-3.5 7.5c0 1.7 1 2.5 3.5 2.5")
    private val Briefcase by icon("M3.5 8h17v11.5h-17z", "M8.5 8v-3h7v3", "M3.5 13h17", "M12 12v2.2")
    private val Cross by icon("M9.3 4h5.4v5.3h5.3v5.4h-5.3v5.3h-5.4v-5.3h-5.3v-5.4h5.3z")
    private val Bread by icon("M6.5 19.5v-7.5c-2-.7-3-1.9-3-3.3c0-2.1 1.8-3.7 4.5-3.7h8c2.7 0 4.5 1.6 4.5 3.7c0 1.4-1 2.6-3 3.3v7.5z", "M10.3 9.5l-.6 3", "M14.3 9.5l-.6 3")
    private val Book by icon("M12 6.5c-2.3-1.5-5-2-8.5-2v13.5c3.5 0 6.2 .5 8.5 2c2.3-1.5 5-2 8.5-2v-13.5c-3.5 0-6.2 .5-8.5 2z", "M12 6.5v13.5")
    private val Dumbbell by icon("M8.5 12h7", "M8.5 6v12", "M5.5 8v8", "M15.5 6v12", "M18.5 8v8", "M3 11v2", "M21 11v2")
    private val Scissors by icon(o(6.3f, 7f, 2.8f), o(6.3f, 17f, 2.8f), "M8.7 8.5l11.8 8.5", "M8.7 15.5l11.8-8.5")
    private val WineGlass by icon("M8 3.5h8l.9 5.7a4.9 4.9 0 0 1-9.8 0z", "M12 14v6.5", "M8.5 20.5h7", "M7.2 8.5h9.6")
    private val Tagine by icon("M3.5 15.5h17l-1.8 5h-13.4z", "M6 15.5c.4-4.2 4.5-5.2 5-9.5h2c.5 4.3 4.6 5.3 5 9.5", "M10.5 3.5h3v2.5h-3z")
    private val SixStar by icon("M12 3.2l7.6 13.2h-15.2z", "M12 20.8l-7.6-13.2h15.2z")
    private val Cart by icon("M2.5 4.5h2.8l2.2 11h10.5l2.5-8h-14.5", o(9f, 19.3f, 1.2f), o(16.5f, 19.3f, 1.2f))
    private val Stage by icon("M3 4.5h18", "M4.5 4.5c0 6-.2 9.5-1.2 15h4.7c2-4.5 3-9 3-15", "M19.5 4.5c0 6 .2 9.5 1.2 15h-4.7c-2-4.5-3-9-3-15")
    val Shop by icon("M4.5 4.5h15l1.5 5a3 3 0 0 1-6 0a3 3 0 0 1-6 0a3 3 0 0 1-6 0z", "M5 13v7h14v-7", "M10 20v-4.5h4v4.5")

    private val Gift by icon("M4 9h16v3.5h-16z", "M5.5 12.5v7.5h13v-7.5", "M12 9v11", "M12 9c-1.2-3.2-5-4.6-5.6-2.4c-.5 1.8 2.6 2.4 5.6 2.4c3 0 6.100-.6 5.600-2.4c-.6-2.200-4.400-.8-5.600 2.400z")
    private val Lamp by icon("M8.500 4h7l3 8.500h-13z", "M12 12.500v7.500", "M8 20h8")

    /** Keys a business type may use; anything unknown gets the plain shop front. */
    val businessKeys = listOf(
        "cafe", "restaurant", "fashion", "spa", "hotel", "office", "clinic", "bakery", "bookshop", "kids", "active",
        "hair_salon", "wine_bar", "eastern_restaurant", "judaica", "supermarket", "event_hall",
    )

    fun forBusiness(key: String): ImageVector = when (key) {
        "cafe", "coffee" -> Cup
        "restaurant" -> Cutlery
        "fashion", "hanger" -> Hanger
        "spa" -> Lotus
        "hotel" -> HotelBell
        "office" -> Briefcase
        "clinic" -> Cross
        "bakery" -> Bread
        "bookshop", "book" -> Book
        "kids", "toy" -> Balloon
        "active", "gym" -> Dumbbell
        "hair_salon", "scissors" -> Scissors
        "wine_bar", "wine" -> WineGlass
        "eastern_restaurant", "eastern_food" -> Tagine
        "judaica" -> SixStar
        "supermarket", "cart" -> Cart
        "event_hall", "party" -> Stage
        "gift" -> Gift
        "lamp" -> Lamp
        else -> Shop
    }

    /** Everything except categories and business types, by name. For the icon sheet. */
    internal val general: List<Pair<String, ImageVector>> by lazy(LazyThreadSafetyMode.NONE) {
        listOf(
            "Play" to Play, "Pause" to Pause, "Stop" to Stop, "Next" to Next, "Previous" to Previous, "Skip" to Skip, "Shuffle" to Shuffle, "Repeat" to Repeat,
            "RepeatOne" to RepeatOne, "Heart" to Heart, "HeartFilled" to HeartFilled, "Search" to Search, "Filter" to Filter, "Home" to Home, "Window" to Window, "Create" to Create, "Library" to Library,
            "Playlist" to Playlist, "Queue" to Queue, "Calendar" to Calendar, "Week" to Week, "Clock" to Clock, "SleepTimer" to SleepTimer, "Counter" to Counter,
            "Share" to Share, "Export" to Export, "Certificate" to Certificate, "Settings" to Settings, "Mixer" to Mixer, "Swap" to Swap, "VolumeUp" to VolumeUp,
            "VolumeOff" to VolumeOff, "Solo" to Solo, "Audition" to Audition, "DragHandle" to DragHandle, "Duplicate" to Duplicate, "Delete" to Delete, "Add" to Add, "Minus" to Minus, "Save" to Save,
            "Edit" to Edit, "More" to More, "Check" to Check, "Close" to Close, "Back" to Back, "Chevron" to Chevron, "ChevronDown" to ChevronDown,
            "ArrowUp" to ArrowUp, "ArrowDown" to ArrowDown, "Battery" to Battery, "Warning" to Warning, "Info" to Info, "Dice" to Dice, "Seed" to Seed,
            "Template" to Template, "Star" to Star, "Theme" to Theme, "Language" to Language, "Shop" to Shop,
        )
    }
}
