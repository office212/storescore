package com.storescore.engine.session

import com.storescore.engine.model.MixerState
import java.time.DayOfWeek
import java.time.LocalTime

/** Every edit returns a new object. Unknown ids and out-of-range positions change nothing or are clamped. */
object Edit {
    // Playlists

    fun add(p: Playlist, item: PlayItem, at: Int = p.items.size): Playlist =
        p.copy(items = p.items.toMutableList().apply { add(at.coerceIn(0, size), item) })

    fun remove(p: Playlist, itemId: String): Playlist = p.copy(items = p.items.filter { it.id != itemId })

    /** Drag and drop: [to] is the item's position in the resulting list. An item keeps its music wherever it goes. */
    fun move(p: Playlist, from: Int, to: Int): Playlist {
        if (from !in p.items.indices) return p
        val items = p.items.toMutableList()
        val item = items.removeAt(from)
        items.add(to.coerceIn(0, items.size), item)
        return p.copy(items = items)
    }

    /** The copy lands after the original. A copied style or preset gets its own seed, otherwise the same music would play twice in a row. */
    fun duplicate(p: Playlist, itemId: String, ids: Ids): Playlist {
        val i = p.items.indexOfFirst { it.id == itemId }
        return if (i < 0) p else add(p, renew(p.items[i], ids, longForms = false), i + 1)
    }

    /** For a long-form piece only [ItemLimit.Minutes] applies, and it makes it a different piece. A saved track has the length it has. */
    fun setLimit(p: Playlist, itemId: String, limit: ItemLimit): Playlist = change(p, itemId) {
        when (it) {
            is PlayItem.Style -> it.copy(limit = limit)
            is PlayItem.Preset -> it.copy(limit = limit)
            is PlayItem.LongForm -> if (limit is ItemLimit.Minutes) it.copy(request = it.request.copy(durationSec = limit.minutes * 60)) else it
            is PlayItem.SavedTrack -> it
        }
    }

    fun setMixer(p: Playlist, itemId: String, mixer: MixerState): Playlist = change(p, itemId) { withMixer(it, mixer) }

    fun withMixer(item: PlayItem, mixer: MixerState): PlayItem = when (item) {
        is PlayItem.Style -> item.copy(mixer = mixer)
        is PlayItem.Preset -> item.copy(mixer = mixer)
        is PlayItem.LongForm -> item.copy(request = item.request.copy(mixer = mixer))
        is PlayItem.SavedTrack -> item.copy(request = item.request.copy(mixer = mixer))
    }

    fun change(p: Playlist, itemId: String, f: (PlayItem) -> PlayItem): Playlist =
        p.copy(items = p.items.map { if (it.id == itemId) f(it) else it })

    fun saveAsTemplate(p: Playlist, name: String, ids: Ids): Playlist = p.copy(id = ids.id(), name = name, template = true)

    /** New ids and new music. Saved tracks stay the tracks that were saved. */
    fun instantiate(p: Playlist, name: String, ids: Ids): Playlist = renew(p, ids).copy(name = name, template = false)

    // Day programs

    /** Blocks stay sorted by time. */
    fun putBlock(d: DayProgram, block: Block): DayProgram =
        d.copy(blocks = (d.blocks.filter { it.id != block.id } + block).sortedBy { it.second })

    fun removeBlock(d: DayProgram, blockId: String): DayProgram = d.copy(blocks = d.blocks.filter { it.id != blockId })

    fun moveBlock(d: DayProgram, blockId: String, start: LocalTime, nextDay: Boolean = false): DayProgram =
        d.blocks.find { it.id == blockId }?.let { putBlock(d, it.copy(start = start, nextDay = nextDay)) } ?: d

    /** A closing time at or before the opening is taken to mean the next day, which is what "18:00 to 02:00" says. */
    fun setClosing(d: DayProgram, closesAt: LocalTime): DayProgram {
        val open = d.blocks.minOfOrNull { it.second } ?: 0
        return d.copy(closesAt = closesAt, closesNextDay = closesAt.toSecondOfDay() <= open)
    }

    fun saveAsTemplate(d: DayProgram, name: String, ids: Ids): DayProgram = d.copy(id = ids.id(), name = name, template = true)

    fun instantiate(d: DayProgram, name: String, ids: Ids): DayProgram = renew(d, ids).copy(name = name, template = false)

    /** Brings embedded copies of an edited playlist up to date, matched by playlist id. */
    fun refreshPlaylist(d: DayProgram, playlist: Playlist): DayProgram = d.copy(blocks = d.blocks.map { b ->
        val c = b.content
        if (c is BlockContent.OfPlaylist && c.playlist.id == playlist.id) b.copy(content = BlockContent.OfPlaylist(playlist)) else b
    })

    fun refreshPlaylist(w: WeekProgram, playlist: Playlist): WeekProgram = w.copy(
        days = w.days.mapValues { refreshPlaylist(it.value, playlist) },
        exceptions = w.exceptions.map { e -> e.copy(program = e.program?.let { refreshPlaylist(it, playlist) }) },
    )

    // Weeks

    /** Null closes the day. */
    fun setDay(w: WeekProgram, day: DayOfWeek, program: DayProgram?): WeekProgram =
        w.copy(days = if (program == null) w.days - day else w.days + (day to program))

    /** Each copy is independent of the original. Copying a closed day closes the targets. */
    fun duplicateDay(w: WeekProgram, from: DayOfWeek, to: Set<DayOfWeek>, ids: Ids): WeekProgram {
        val source = w.days[from]
        return (to - from).sorted().fold(w) { acc, day -> setDay(acc, day, source?.let { duplicate(it, ids) }) }
    }

    fun putException(w: WeekProgram, e: DateException): WeekProgram = w.copy(exceptions = w.exceptions.filter { it.id != e.id } + e)

    fun removeException(w: WeekProgram, id: String): WeekProgram = w.copy(exceptions = w.exceptions.filter { it.id != id })

    /** Embedded playlists keep their ids, so [refreshPlaylist] still finds them. The date already gives every day its own music. */
    private fun duplicate(d: DayProgram, ids: Ids) = d.copy(id = ids.id(), blocks = d.blocks.map { it.copy(id = ids.id()) })

    private fun renew(d: DayProgram, ids: Ids): DayProgram = d.copy(
        id = ids.id(),
        blocks = d.blocks.map { b ->
            b.copy(id = ids.id(), content = when (val c = b.content) {
                is BlockContent.OfItem -> BlockContent.OfItem(renew(c.item, ids))
                is BlockContent.OfPlaylist -> BlockContent.OfPlaylist(renew(c.playlist, ids))
            })
        },
        closing = d.closing.copy(music = d.closing.music?.let { renew(it, ids) }),
    )

    private fun renew(p: Playlist, ids: Ids): Playlist = p.copy(id = ids.id(), items = p.items.map { renew(it, ids) })

    private fun renew(item: PlayItem, ids: Ids, longForms: Boolean = true): PlayItem = when (item) {
        is PlayItem.Style -> item.copy(id = ids.id(), seed = ids.seed())
        is PlayItem.Preset -> item.copy(id = ids.id(), seed = ids.seed())
        is PlayItem.LongForm -> item.copy(id = ids.id(), request = if (longForms) item.request.copy(seed = ids.seed()) else item.request)
        is PlayItem.SavedTrack -> item.copy(id = ids.id())
    }
}
