package com.storescore.engine.session

import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

val JLM: ZoneId = ZoneId.of("Asia/Jerusalem")
const val SR = SAMPLE_RATE.toLong()

object TestPresets : PresetSource {
    override val fallbackStyleId = "fallback"
    override fun styles(presetId: String) = when (presetId) {
        "duo" -> listOf("d1", "d2").map { WeightedStyle(it) }
        "cafe" -> (1..5).map { WeightedStyle("c$it", it.toFloat()) }
        "broken" -> listOf(WeightedStyle("x", 0f), WeightedStyle("y", Float.NaN))
        else -> emptyList()
    }
}

object TestNames : MusicNames {
    override fun style(styleId: String) = L10n("Style $styleId", "סגנון $styleId")
}

val planner = TrackPlanner(TestPresets)
val sessions = TimedSessions(TestPresets)

fun at(text: String, zone: ZoneId = JLM): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()
fun t(text: String): LocalTime = LocalTime.parse(text)
fun style(id: String, limit: ItemLimit = ItemLimit.Endless, seed: Long = id.hashCode().toLong()) = PlayItem.Style(id, "s-$id", seed, limit)
fun preset(id: String, preset: String = "cafe", limit: ItemLimit = ItemLimit.Endless) = PlayItem.Preset(id, preset, 77, limit)
fun saved(id: String, sec: Int) = PlayItem.SavedTrack(id, PieceRequest("saved", 5, sec), "Saved $id")
fun playlist(vararg items: PlayItem, id: String = "p") = Playlist(id, "List $id", items.toList())
fun block(id: String, start: String, item: PlayItem = preset("i-$id"), nextDay: Boolean = false) =
    Block(id, t(start), BlockContent.OfItem(item), nextDay)
fun day(vararg blocks: Block, close: String, nextDay: Boolean = false, closing: Closing = Closing()) =
    DayProgram("d", "Day", blocks.toList(), t(close), nextDay, closing)

val normalDay = day(block("morning", "09:00"), block("noon", "12:00"), block("evening", "16:00"), close = "20:00")
val friday = day(block("friday", "08:30"), close = "14:00").copy(id = "f")
val shopWeek = WeekProgram(
    "w", "Week",
    DayOfWeek.values().filter { it != DayOfWeek.SATURDAY }.associateWith { if (it == DayOfWeek.FRIDAY) friday else normalDay },
)
val bar = day(block("early", "18:00"), block("late", "22:30"), block("after", "00:30", nextDay = true), close = "02:00", nextDay = true)

object Random {
    fun item(r: Rng, id: String): PlayItem {
        val limit = when (r.nextInt(5)) {
            0 -> ItemLimit.Endless
            1, 2 -> ItemLimit.Tracks(r.range(1, 6))
            else -> ItemLimit.Minutes(r.range(1, 90))
        }
        return when (r.nextInt(6)) {
            0 -> PlayItem.SavedTrack(id, PieceRequest("sv", r.nextLong(), r.range(60, 900)), "S")
            1 -> PlayItem.LongForm(id, PieceRequest("lf", r.nextLong(), r.range(600, 14400)))
            2, 3 -> PlayItem.Style(id, "st", r.nextLong(), limit)
            else -> PlayItem.Preset(id, r.pick(listOf("cafe", "duo", "unknown", "broken")), r.nextLong(), limit)
        }
    }

    fun playlist(r: Rng) = Playlist(
        "p${r.nextInt(100)}", "P", List(r.nextInt(6)) { item(r, "i$it") }, r.range(4, 8), r.chance(.5f), r.pick(RepeatRule.values().toList()),
    )

    /** Often invalid on purpose. */
    fun day(r: Rng) = DayProgram(
        "d", "D",
        List(r.nextInt(6)) {
            Block(
                "b$it", LocalTime.ofSecondOfDay(r.nextInt(86400).toLong() / 60 * 60),
                if (r.chance(.5f)) BlockContent.OfItem(item(r, "x$it")) else BlockContent.OfPlaylist(playlist(r)), r.chance(.2f),
            )
        },
        LocalTime.ofSecondOfDay(r.nextInt(1440) * 60L), r.chance(.5f),
        Closing(r.nextInt(900), if (r.chance(.3f)) item(r, "close") else null, r.range(1, 40)),
    )

    fun week(r: Rng): WeekProgram {
        val from = LocalDate.of(2026, 3, 20).plusDays(r.nextInt(20).toLong())
        return WeekProgram(
            "w", "W", DayOfWeek.values().filter { r.chance(.8f) }.associateWith { day(r) },
            if (r.chance(.5f)) listOf(DateException("e", "E", from, from.plusDays(r.nextInt(4).toLong()), if (r.chance(.5f)) day(r) else null)) else emptyList(),
        )
    }

    fun source(r: Rng): SessionSource = when (r.nextInt(4)) {
        0 -> SessionSource.Endless(item(r, "e"))
        1 -> SessionSource.OfPlaylist(playlist(r), if (r.chance(.4f)) "i${r.nextInt(5)}" else null, r.nextInt(2).toLong())
        2 -> SessionSource.Day(day(r))
        else -> SessionSource.Week(week(r))
    }

    /** Around the spring change of 2026 in Israel (27 March). */
    fun instant(r: Rng): Instant = at("2026-03-22T00:00").plusMillis((r.nextDouble() * 12 * 86_400_000).toLong())
}
