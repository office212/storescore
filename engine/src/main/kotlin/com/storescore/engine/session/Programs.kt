package com.storescore.engine.session

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

const val MAX_CLOSING_FADE_SEC = 30 * 60

/** What a block plays. Contents are embedded copies, so a program is complete by itself; see [Edit.refreshPlaylist]. */
@Serializable
sealed interface BlockContent {
    @Serializable @SerialName("playlist") data class OfPlaylist(val playlist: Playlist) : BlockContent
    @Serializable @SerialName("item") data class OfItem(val item: PlayItem) : BlockContent
}

/**
 * Plays from [start] until the next block or closing. A block never falls silent: finite content starts over with new music.
 * [nextDay] marks a time after midnight in an overnight program.
 */
@Serializable
data class Block(
    val id: String,
    @Serializable(LocalTimeText::class) val start: LocalTime,
    val content: BlockContent,
    val nextDay: Boolean = false,
    val name: String? = null,
) {
    internal val second: Int get() = programSecond(start, nextDay)
}

/** The music fades to silence exactly at closing time. [music], if any, takes over the last [musicMinutes] before it. */
@Serializable
data class Closing(val fadeSec: Int = 20, val music: PlayItem? = null, val musicMinutes: Int = 10)

@Serializable
data class DayProgram(
    val id: String,
    val name: String,
    val blocks: List<Block>,
    @Serializable(LocalTimeText::class) val closesAt: LocalTime,
    /** True for a bar open 18:00 to 02:00, and for closing at midnight sharp. */
    val closesNextDay: Boolean = false,
    val closing: Closing = Closing(),
    val template: Boolean = false,
) {
    internal val closeSecond: Int get() = programSecond(closesAt, closesNextDay)
}

/** From [from] to [to], both included. A null [program] means closed. When exceptions overlap, the last in the list wins. */
@Serializable
data class DateException(
    val id: String,
    val name: String,
    @Serializable(LocalDateText::class) val from: LocalDate,
    @Serializable(LocalDateText::class) val to: LocalDate,
    val program: DayProgram? = null,
)

/** A weekday missing from [days] is closed. */
@Serializable
data class WeekProgram(
    val id: String,
    val name: String,
    val days: Map<@Serializable(DayOfWeekText::class) DayOfWeek, DayProgram> = emptyMap(),
    val exceptions: List<DateException> = emptyList(),
) {
    fun programOn(date: LocalDate): DayProgram? {
        val special = exceptions.lastOrNull { !date.isBefore(it.from) && !date.isAfter(it.to) }
        return if (special != null) special.program else days[date.dayOfWeek]
    }
}

/** What a session plays. */
@Serializable
sealed interface SessionSource {
    /** One tap store mode: plays [item] until stopped, whatever its limit says. */
    @Serializable @SerialName("endless") data class Endless(val item: PlayItem) : SessionSource

    /**
     * [startItemId] is the item the user tapped, or null for the beginning. With [RepeatRule.ONE] it is the one repeated.
     * [salt] 0 plays the playlist's own tracks, the ones an export or certificate lists; any other value gives fresh ones.
     */
    @Serializable @SerialName("playlist")
    data class OfPlaylist(val playlist: Playlist, val startItemId: String? = null, val salt: Long = 0) : SessionSource

    /** The same program every day. */
    @Serializable @SerialName("day") data class Day(val program: DayProgram) : SessionSource
    @Serializable @SerialName("week") data class Week(val program: WeekProgram) : SessionSource

    val scheduled: Boolean get() = this is Day || this is Week
}

internal fun programSecond(t: LocalTime, nextDay: Boolean) = t.toSecondOfDay() + if (nextDay) 86_400 else 0
