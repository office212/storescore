package com.storescore.app.testing

import com.storescore.app.data.StoredSession
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.Block
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PlannedTrack
import com.storescore.engine.session.SessionSnapshot
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.SessionStatus
import com.storescore.engine.session.WeekProgram
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

val ENDLESS = SessionSource.Endless(PlayItem.Preset("a", Presets.beginner.first().id, 42))

fun day(id: String = "d", from: String = "08:00", noon: String = "12:00", to: String = "19:00") = DayProgram(
    id, "Shop day",
    listOf(
        Block("1", LocalTime.parse(from), BlockContent.OfItem(PlayItem.Preset("p1", Presets.beginner[0].id, 1))),
        Block("2", LocalTime.parse(noon), BlockContent.OfItem(PlayItem.Preset("p2", Presets.beginner[1].id, 2))),
        Block("3", LocalTime.parse("16:00"), BlockContent.OfItem(PlayItem.Preset("p3", Presets.beginner[2].id, 3))),
    ), LocalTime.parse(to),
)

fun week(d: DayProgram = day()) = WeekProgram("w", "", DayOfWeek.entries.associateWith { d })

/** Stopped 40 seconds into a track at [savedAt]. */
fun stored(source: SessionSource, savedAt: Instant, status: SessionStatus = SessionStatus.PLAYING, mixer: MixerState = MixerState()): StoredSession {
    val style = Presets.beginner.first().styles.first().styleId
    val track = PlannedTrack(PieceRequest(style, 7, 240), 0, 0, 240L * SAMPLE_RATE, crossfadeOutFrames = 6L * SAMPLE_RATE)
    return StoredSession(SessionSnapshot(source, savedAt.minusSeconds(40), track, 40L * SAMPLE_RATE, savedAt, status, mixer), L10n("Morning", "בוקר"))
}
