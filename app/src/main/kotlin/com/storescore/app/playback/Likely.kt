package com.storescore.app.playback

import com.storescore.app.core.LibraryData
import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.Rng
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PlayState
import com.storescore.engine.session.Resolver
import com.storescore.engine.session.SessionSource
import java.time.Instant
import java.time.ZoneId

/** What the owner will most probably play next, best guess first: the program that is due, then the presets of the business and the favourites. */
internal fun likely(d: LibraryData, now: Instant, zone: ZoneId): List<SessionSource> {
    fun preset(id: String) = SessionSource.Endless(PlayItem.Preset("ready", id, Rng.derive(now.toEpochMilli(), id)))
    val type = BusinessType.entries.firstOrNull { it.name == d.settings.businessType } ?: return BusinessType.entries.map { Presets.firstFor(it).id }.distinct().map(::preset)
    val week = d.week?.let { SessionSource.Week(it) }?.takeIf { Resolver.resolve(it, now, now, zone).state == PlayState.PLAYING }
    return listOfNotNull(week) + (listOf(Presets.firstFor(type).id) + d.favoritePresets.filter { Presets.find(it) != null }.take(2) + Presets.forBusiness(type).map { it.id }).distinct().map(::preset)
}
