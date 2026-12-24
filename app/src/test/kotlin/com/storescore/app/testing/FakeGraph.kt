package com.storescore.app.testing

import com.storescore.app.core.*
import com.storescore.engine.catalog.*
import com.storescore.engine.model.*
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Jerusalem")
/** Tuesday, 22 December 2026, 10:24 in the shop. */
val SHOP_TIME: ZonedDateTime = ZonedDateTime.of(2026, 12, 22, 10, 24, 0, 0, SHOP_ZONE)
val SHOP_CLOCK: Clock = Clock.fixed(SHOP_TIME.toInstant(), SHOP_ZONE)
fun at(hour: Int, minute: Int = 0) = SHOP_TIME.withHour(hour).withMinute(minute).toInstant()

class FakeLibrary(data: LibraryData = LibraryData()) : Library {
    override val data = MutableStateFlow(data)
    override fun update(change: (LibraryData) -> LibraryData) = data.update(change)
}

/** Records what it was asked, and behaves just enough like a player for the screens to react. */
class FakePlayer(state: PlayerState = PlayerState()) : Player {
    override val state = MutableStateFlow(state)
    val calls = ArrayList<String>()
    var played: SessionSource? = null
    var expected: SessionSource? = null
    var proposals: List<PieceRequest> = emptyList()
    override fun expect(proposals: List<PieceRequest>) { this.proposals = proposals }
    override fun levels() = floatArrayOf(0.7f, 0.5f, 0.4f, 0.3f, 0.5f, 0.2f)
    override fun expect(source: SessionSource) { expected = source }
    override fun play(source: SessionSource, title: L10n) {
        calls += "play"; played = source
        state.update { it.copy(status = PlayerStatus.PLAYING, source = source, sourceTitle = title) }
    }
    override fun pause() { calls += "pause"; state.update { it.copy(status = PlayerStatus.PAUSED) } }
    override fun resume() { calls += "resume"; state.update { it.copy(status = PlayerStatus.PLAYING) } }
    override fun stop() { calls += "stop"; state.value = PlayerState() }
    override fun next() { calls += "next" }
    override fun seek(piece: PieceRequest, positionMs: Long) {
        val now = state.value.now?.takeIf { it.request.sameMusic(piece) } ?: return
        calls += "seek ${positionMs / 1000}"; state.update { it.copy(now = now.copy(positionMs = positionMs)) }
    }
    override fun continueLast() { calls += "continueLast" }
    override fun setMixer(mixer: MixerState) { calls += "setMixer"; state.update { it.copy(mixer = mixer) } }
    override fun setVolume(volume: Float) { state.update { it.copy(volume = volume) } }
    override fun setSleepTimer(minutes: Int?) { calls += "sleep $minutes" }
    override fun audition(styleId: String) { calls += "audition $styleId"; state.update { it.copy(audition = if (it.audition?.styleId == styleId) null else Audition(styleId, progress = 0.4f)) } }
    override fun auditionInstrument(instrumentId: String) { calls += "instrument $instrumentId"; state.update { it.copy(audition = Audition("", instrumentId, 0.4f)) } }
    override fun stopAudition() { state.update { it.copy(audition = null) } }
}

class FakeExporter(state: ExportState = ExportState.Idle) : Exporter {
    override val state = MutableStateFlow(state)
    val calls = ArrayList<String>()
    override fun export(target: ExportTarget, format: ExportFormat, withCertificate: Boolean) { calls += "$format $withCertificate"; state.value = ExportState.Running(target, 0f) }
    override fun certificate(target: ExportTarget) { calls += "certificate" }
    override fun cancel() { state.value = ExportState.Idle }
    override fun dismiss() { state.value = ExportState.Idle }
}

class FakeHealth(state: DeviceHealth = DeviceHealth(true, true, true, null, 0)) : Health {
    override val state = MutableStateFlow(state)
    override fun refresh() = Unit
    override fun requestBatteryExemption() = Unit
    override fun requestExactAlarms() = Unit
    override fun openMakerSettings() = Unit
}

class FakeGraph(val library: FakeLibrary = FakeLibrary(), val player: FakePlayer = FakePlayer(), val exporter: FakeExporter = FakeExporter(), val health: FakeHealth = FakeHealth()) {
    private val parts = com.storescore.engine.play.EngineParts(Styles, com.storescore.engine.compose.ProceduralComposer, com.storescore.engine.synth.SynthRendererFactory, com.storescore.app.di.CatalogPresets)
    val graph = AppGraph(library, player, exporter, health, RealStudio(library, player, parts.recipes, newSeed = { 1 }), Tunes(parts::piece))
}

/** The core instruments under the names the catalog itself uses for them. */
object FakeBank : InstrumentBank {
    private val from = listOf(
        Core.GRAND_PIANO to InstrumentCategory.PIANO_KEYS, Core.VIOLIN to InstrumentCategory.STRINGS, Core.OUD to InstrumentCategory.EASTERN_STRINGS, Core.FLUTE to InstrumentCategory.WINDS,
        Core.TRUMPET to InstrumentCategory.BRASS, Core.NYLON_GUITAR to InstrumentCategory.GUITAR_PLUCKED, Core.UPRIGHT_BASS to InstrumentCategory.BASS, Core.KIT_ACOUSTIC to InstrumentCategory.DRUMS,
        Core.KIT_DARBUKA to InstrumentCategory.EASTERN_PERCUSSION, Core.WARM_PAD to InstrumentCategory.SYNTH_PADS, Core.CHOIR_AH to InstrumentCategory.CHOIR, Core.VIBRAPHONE to InstrumentCategory.BELLS_MALLETS, Core.KOTO to InstrumentCategory.WORLD,
    )
    private val voices = Class.forName("com.storescore.engine.catalog.Voices")
    private val of = voices.getMethod("of", String::class.java)
    private fun name(id: String): L10n {
        val v = of.invoke(voices.getField("INSTANCE").get(null), id)
        return L10n((v.javaClass.getMethod("getEn").invoke(v) as String).replaceFirstChar(Char::uppercase), v.javaClass.getMethod("getHe").invoke(v) as String)
    }

    override val all: List<InstrumentInfo> = Core.ids.runningFold<String, Pair<String, InstrumentCategory>?>(null) { last, id -> id to (from.firstOrNull { it.first == id }?.second ?: last!!.second) }
        .filterNotNull().map { (id, c) -> InstrumentInfo(id, c, name(id), 40, 84, false, id.startsWith("kit_"), com.storescore.engine.synth.SynthBank.all.firstOrNull { it.id == id }?.source.orEmpty()) }
    private val byId = all.associateBy { it.id }
    override fun info(id: String) = byId.getValue(id)
    override fun has(id: String) = id in byId
}

/** A shop in the middle of an ordinary day. Every screen has something to show. */
object Shop {
    private val request = PieceRequest("dinner-jazz", 77L, 263)

    fun now(styleId: String = "bossa-cafe", block: String? = null, seconds: Int = 263, at: Int = 95, composed: Float = 1f): NowPlaying {
        val s = Styles.get(styleId)
        return NowPlaying(request.copy(styleId = styleId, durationSec = seconds), L10n("Slow Light", "אור איטי"), styleId, block, seconds * 1000L, at * 1000L, s.instruments.entries.sortedBy { it.key }.map { it.key to it.value }, composed)
    }

    fun week(he: Boolean = false): WeekProgram {
        val t = DayTemplates.all.first { it.id == "cafe-classic" }
        var ids = 1L
        fun day(close: Int): DayProgram = DayProgram(
            "d${ids++}", t.name.get(he),
            t.slots.filter { it.startMinute < close }.map { Block("b${ids++}", LocalTime.of(it.startMinute / 60, it.startMinute % 60), BlockContent.OfItem(PlayItem.Preset("i${ids++}", it.presetId, ids))) }, LocalTime.of(close / 60, close % 60),
            closing = Closing(60, PlayItem.Preset("c${ids++}", "lobby-piano", 5), 15),
        )
        val days = DayOfWeek.entries.mapNotNull { d -> t.week.closingMinute(d, t)?.let { d to day(it) } }.toMap()
        return WeekProgram(
            "w", t.name.get(he), days,
            listOf(
                DateException("e1", if (he) "ערב פסח" else "Passover eve", LocalDate.of(2027, 4, 21), LocalDate.of(2027, 4, 21), day(14 * 60)),
                DateException("e2", if (he) "פסח" else "Passover", LocalDate.of(2027, 4, 22), LocalDate.of(2027, 4, 28)),
            ),
        )
    }

    fun playlist(he: Boolean = false) = Playlist(
        "p1", if (he) "ערב שישי" else "Friday evening",
        listOf(
            PlayItem.Preset("1", "mediterranean-sun", 1, ItemLimit.Minutes(60)), PlayItem.Style("2", "dinner-jazz", 2, ItemLimit.Minutes(45)),
            PlayItem.LongForm("3", PieceRequest("grand-lobby", 3, 1800), if (he) "פסנתר לקינוח" else "Piano for dessert"), PlayItem.Preset("4", "soft-jazz", 4, ItemLimit.Tracks(6)),
        ),
    )

    fun library(he: Boolean = false, program: Boolean = true) = LibraryData(
        settings = Settings(theme = ThemeChoice.SYSTEM, businessType = "CAFE", businessName = if (he) "קפה תמר" else "Tamar Coffee"),
        favoriteStyles = listOf("dinner-jazz", "havana-table"), favoritePresets = listOf("lofi-afternoon"), recentStyles = listOf("havana-table", "dinner-jazz", "grand-lobby", "wine-bar"),
        favoriteInstruments = listOf(Core.OUD),
        pieces = listOf(
            SavedPiece("s1", if (he) "פסנתר לקינוח, חצי שעה" else "Piano for dessert, half an hour", PieceRequest("grand-lobby", 3, 1800), 0, true),
            SavedPiece("s2", if (he) "אור איטי" else "Slow Light", PieceRequest("bossa-cafe", 77, 263), 0),
            SavedPiece("s3", if (he) "שעה של עוּד" else "An hour of oud", PieceRequest("havana-table", 9, 3600), 0, true),
        ),
        playlists = listOf(playlist(he), Playlist("p2", if (he) "אירוע השקה" else "Launch event", listOf(PlayItem.Preset("9", "reception", 1, ItemLimit.Endless)))),
        week = if (program) week(he) else null,
    )

    /** The day program at 10:24: morning music, lunch next, closing at eight. */
    fun playingDay(he: Boolean = false) = PlayerState(
        PlayerStatus.PLAYING, SessionSource.Week(week(he)), L10n("Day program", "תוכנית יומית"), now(block = if (he) "קפה של בוקר" else "Morning Cafe"),
        UpNext(L10n("Bistro Lunch", "צהריים בביסטרו"), "havana-table", if (he) "צהריים בביסטרו" else "Bistro Lunch", at(11)), endsAt = at(20),
    )

    fun playingPreset() = PlayerState(
        PlayerStatus.PLAYING, SessionSource.Endless(PlayItem.Preset("x", "morning-cafe", 1)), L10n("Morning Cafe", "קפה של בוקר"), now(),
        UpNext(L10n("Window Seat", "ליד החלון"), "dinner-jazz", null, null),
    )

    fun graph(he: Boolean = false, player: PlayerState = playingDay(he), program: Boolean = true) = FakeGraph(FakeLibrary(library(he, program)), FakePlayer(player))
}
