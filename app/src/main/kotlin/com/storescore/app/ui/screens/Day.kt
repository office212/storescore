package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.storescore.app.platform.uiLocale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.AppGraph
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.restored
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalClock
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.engine.catalog.*
import com.storescore.engine.session.*
import java.time.DayOfWeek
import java.time.LocalDate

/** The program being looked at: a weekday, or a special date by its id. */
internal sealed interface Target {
    val key: String
    data class Weekday(val day: DayOfWeek) : Target { override val key get() = day.name }
    data class Special(val id: String) : Target { override val key get() = "x$id" }
}

private fun target(key: String): Target = if (key.startsWith("x")) Target.Special(key.drop(1)) else Target.Weekday(DayOfWeek.valueOf(key))

private fun WeekProgram.at(t: Target): DayProgram? = when (t) { is Target.Weekday -> days[t.day]; is Target.Special -> exceptions.find { it.id == t.id }?.program }

private fun WeekProgram.with(t: Target, p: DayProgram?): WeekProgram = when (t) {
    is Target.Weekday -> Edit.setDay(this, t.day, p)
    is Target.Special -> exceptions.find { it.id == t.id }?.let { e -> copy(exceptions = exceptions.map { if (it.id == t.id) e.copy(program = p) else it }) } ?: this
}

private fun AppGraph.setWeek(w: WeekProgram?) = library.update { it.copy(week = w) }
/** For "undo": what was done to other days since then stays. */
private fun AppGraph.week(change: (WeekProgram) -> WeekProgram) = library.update { d -> d.copy(week = d.week?.let(change)) }

@Composable
fun DayScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val week by library { it.week }
    val now by rememberNow()
    var key by rememberSaveable { mutableStateOf(now.dayOfWeek.name) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = catalogReady()
    val w = week
    // A special day may have been deleted while it was open.
    val at = target(key).let { t -> if (t is Target.Special && w?.exceptions?.any { it.id == t.id } != true) Target.Weekday(now.dayOfWeek) else t }

    // A phone on its side has no room for anything that stays put: the week goes up beside the title.
    val low = windowDp().height < 480.dp; val beside = low && LocalDensity.current.fontScale < 1.3f
    val days = @Composable { m: Modifier -> DaySelector(if (at is Target.Weekday) setOf(at.day) else emptySet(), { key = it.name }, m, now.dayOfWeek) }
    Page(str(R.string.day_program), back = false, actions = {
        if (w != null && ready && beside) days(Modifier.width(380.dp))
        if (w != null) StoreIconButton(StoreIcons.Template, str(R.string.day_templates), { sheet = "templates" })
    }) {
        if (!ready) return@Page
        if (w == null) { FirstDay(); return@Page }
        if (!low) days(Modifier.padding(horizontal = Space.md).column())
        if (windowDp().width >= 840.dp) Row(Modifier.fillMaxSize().padding(horizontal = Space.lg), Arrangement.spacedBy(Space.xl)) {
            Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()).padding(vertical = Space.md), Arrangement.spacedBy(Space.md)) { if (low && !beside) days(Modifier); ProgramPane(w, at) { sheet = it } }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Space.md), Arrangement.spacedBy(Space.md)) { SidePane(w, at, { key = it }) { sheet = it } }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.md).column(), Arrangement.spacedBy(Space.md)) {
            if (low && !beside) days(Modifier)
            ProgramPane(w, at) { sheet = it }
            SidePane(w, at, { key = it }) { sheet = it }
        }
        sheet?.let { s -> DaySheets(s, w, at, { key = it }, { sheet = it }) }
    }
}

/** Nothing planned yet: ready days for this business, each usable as it is. */
@Composable
private fun ColumnScope.FirstDay() {
    val graph = LocalGraph.current; val c = StoreTheme.colors; val he = isHebrew()
    val type by library { it.settings.type ?: BusinessType.CAFE }
    val title = str(R.string.day_mine)
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        androidx.compose.foundation.lazy.grid.GridCells.Adaptive(300.dp), Modifier.weight(1f), contentPadding = PaddingValues(Space.lg),
        horizontalArrangement = Arrangement.spacedBy(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Text(str(R.string.day_first_text), style = StoreTheme.type.body, color = c.inkMuted)
        }
        val all = DayTemplates.forBusiness(type)
        items(all.size, key = { all[it].id }) { i -> TemplateCard(all[i], str(R.string.use_template)) { graph.setWeek(all[i].week(he)) } }
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            StoreButton(str(R.string.day_empty_start), {
                val block = Block(fresh.id(), timeOf(540), BlockContent.OfItem(PlayItem.Preset(fresh.id(), Presets.firstFor(type).id, fresh.seed())))
                val week = WeekProgram(fresh.id(), title, DayOfWeek.entries.associateWith { DayProgram(fresh.id(), title, listOf(block.copy(id = fresh.id())), timeOf(1140)) })
                graph.setWeek(week)
            }, style = ButtonStyle.Quiet)
        }
    }
}

@Composable
private fun TemplateCard(t: DayTemplate, action: String, modifier: Modifier = Modifier, quiet: Boolean = true, onUse: () -> Unit) {
    val c = StoreTheme.colors
    val day = remember(t) { t.program(DayOfWeek.MONDAY, false)!! }
    Column(modifier.fillMaxWidth().clip(Shape.medium).background(c.surface).padding(horizontal = Space.lg, vertical = Space.md), Arrangement.spacedBy(Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name.text(), Modifier.weight(1f), style = StoreTheme.type.titleSmall, color = c.ink)
            Text(TimeText.range(day.openMinute, day.closeMinute, is24Hour()), style = StoreTheme.type.label, color = c.inkMuted)
        }
        ProgramStrip(day, null)
        Text(t.slots.mapNotNull { Presets.find(it.presetId)?.name?.text() }.distinct().joinToString(" · "), style = StoreTheme.type.bodySmall, color = c.inkMuted)
        Text(t.week.title.text(), style = StoreTheme.type.bodySmall, color = c.inkMuted)
        StoreButton(action, onUse, Modifier.padding(top = Space.xs), if (quiet) ButtonStyle.Secondary else ButtonStyle.Primary)
    }
}

@Composable
private fun ProgramPane(w: WeekProgram, at: Target, open: (String) -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors
    val locale = uiLocale(); val he = isHebrew()
    val now by rememberNow()
    val today = now.toLocalDate()
    val special = (at as? Target.Special)?.let { t -> w.exceptions.find { it.id == t.id } }
    val program = w.at(at)
    val heldBy = w.exceptions.lastOrNull { today in it.from..it.to }
    val isToday = if (special != null) heldBy?.id == special.id else (at as Target.Weekday).day == now.dayOfWeek && heldBy == null
    val name = special?.name ?: (at as Target.Weekday).day.title(locale)
    val undo = str(R.string.undo); val closedText = str(R.string.day_closed_done, name)
    val running by player { it.source is SessionSource.Week && (it.active || it.status == PlayerStatus.WAITING) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (isToday && special == null) str(R.string.today_is, name) else name, Modifier.semantics { heading() }, style = StoreTheme.type.title, color = c.ink)
            val hours = program?.let { TimeText.range(it.openMinute, it.closeMinute, is24Hour()) } ?: str(R.string.closed)
            Text(if (special != null) dates(special, he) + " · " + hours else hours, style = StoreTheme.type.bodySmall, color = c.inkMuted)
        }
        val low = windowDp().height < 480.dp
        if (low && isToday && running) Fact(StoreIcons.Check, str(R.string.day_running), Modifier, c.success)
        MoreMenu(name, buildList {
            if (special != null) add(MenuAction(R.string.edit_dates, StoreIcons.Edit) { open("special") })
            if (at is Target.Weekday) add(MenuAction(R.string.day_copy_to, StoreIcons.Duplicate) { open("copy") })
            if (program != null) {
                add(MenuAction(R.string.save_as_template, StoreIcons.Template) { open("save") })
                add(MenuAction(R.string.export_day, StoreIcons.Export) {
                    val date = special?.from ?: today.with(java.time.temporal.TemporalAdjusters.nextOrSame((at as Target.Weekday).day))
                    nav.export(ExportTarget.Session(SessionSource.Day(program), name, date))
                })
                add(MenuAction(R.string.day_close, StoreIcons.Close, danger = true) { graph.setWeek(w.with(at, null)); nav.say(closedText, undo) { graph.week { it.with(at, program) } } })
            }
            if (special != null) add(MenuAction(R.string.special_delete, StoreIcons.Delete, danger = true) { graph.setWeek(Edit.removeException(w, special.id)); nav.say(closedText, undo) { graph.week { it.copy(exceptions = it.exceptions.restored(w.exceptions) { e -> e.id == special.id }) } } })
        })
    }

    if (heldBy != null && special == null && (at as Target.Weekday).day == now.dayOfWeek) Banner(str(R.string.special_today, heldBy.name), text = str(R.string.special_today_text))

    if (program == null) {
        Column(Modifier.fillMaxWidth().clip(Shape.medium).background(c.surface).padding(Space.lg), Arrangement.spacedBy(Space.md)) {
            Text(str(R.string.closed_text), style = StoreTheme.type.body, color = c.inkMuted)
            StoreButton(str(R.string.day_open), {
                val model = w.days.values.firstOrNull()?.let { Edit.instantiate(it, it.name, fresh) }
                    ?: DayTemplates.forBusiness(graph.business()).first().program(DayOfWeek.MONDAY, he)
                graph.setWeek(w.with(at, model))
            }, style = ButtonStyle.Secondary, icon = StoreIcons.Add)
        }
        return
    }

    val problems = remember(program, w) { Validation.check(program) + if (at is Target.Weekday) Validation.check(w).filter { it is Problem.DaysOverlap && (it.day == at.day || it.next == at.day) } else emptyList() }
    for (p in problems.distinct().take(3)) Banner(problemText(p, locale), kind = BannerKind.Warning)

    // An edit is stored at once. If the player still follows the plan it was started with, the owner decides when to switch.
    val followed by player { (it.source as? SessionSource.Week)?.program }
    if (running && followed != w) Banner(str(R.string.day_changed), action = str(R.string.day_use_now), onAction = { graph.startWeek(w) })

    if (isToday) {
        if (running && windowDp().height < 480.dp) Unit
        else if (running) Fact(StoreIcons.Check, str(R.string.day_running), Modifier.heightIn(min = Space.touch), c.success)
        else StoreButton(str(R.string.day_start), { graph.startWeek(w) }, Modifier.fillMaxWidth(), icon = StoreIcons.Play, enabled = problems.none { it is Problem.EndBeforeStart || it is Problem.NoBlocks })
    }

    DayTimeline(
        program.rememberBlocks(), { open(if (it.id == CLOSING) "closing" else "b" + it.id) },
        now = now.toLocalTime().minuteOfDay.takeIf { isToday }, fromHour = program.openMinute / 60, toHour = ((program.closeMinute + 59) / 60).coerceAtLeast(program.openMinute / 60 + 1),
    )
    StoreButton(str(R.string.block_add), {
        val last = program.blocks.maxOf { it.minute }
        // Halfway through what is left of the day, on a quarter hour.
        val minute = ((last + (program.closeMinute - last) / 2) / 15 * 15).coerceAtLeast(last + 15)
        val used = program.blocks.mapNotNull { ((it.content as? BlockContent.OfItem)?.item as? PlayItem.Preset)?.presetId }
        val preset = Presets.forBusiness(graph.business()).firstOrNull { it.id !in used } ?: Presets.firstFor(graph.business())
        val block = Block(fresh.id(), timeOf(minute), BlockContent.OfItem(PlayItem.Preset(fresh.id(), preset.id, fresh.seed())), minute >= 1440)
        graph.setWeek(w.with(at, Edit.putBlock(program, block)))
        open("b" + block.id)
    }, Modifier.fillMaxWidth(), ButtonStyle.Secondary, StoreIcons.Add, enabled = program.closeMinute - (program.blocks.maxOfOrNull { it.minute } ?: 0) > 30 && program.blocks.isNotEmpty())
}

private fun dates(e: DateException, he: Boolean): String = if (e.from == e.to) Format.date(e.from, he) else Format.date(e.from, he) + " – " + Format.date(e.to, he)

/** Closing time, what happens by itself, and special dates. */
@Composable
private fun SidePane(w: WeekProgram, at: Target, onTarget: (String) -> Unit, open: (String) -> Unit) {
    val graph = LocalGraph.current; val c = StoreTheme.colors; val he = isHebrew()
    val auto by library { it.settings.autoStartProgram }
    w.at(at)?.let { p ->
        SectionHeader(str(R.string.closing))
        RowGroup {
            SettingsRow(str(R.string.closing_time), icon = StoreIcons.Clock, value = TimeText.clock(p.closeMinute, is24Hour()), subtitle = if (p.closesNextDay) str(R.string.after_midnight) else null, onClick = { open("close") })
            Seam()
            SettingsRow(str(R.string.closing_fade), icon = StoreIcons.VolumeUp, value = fadeText(p.closing.fadeSec), onClick = { open("fade") })
            Seam()
            SettingsRow(str(R.string.closing_music), subtitle = p.closing.music?.let { str(R.string.closing_music_last, it.name(he), durationText(p.closing.musicMinutes)) } ?: str(R.string.closing_music_none), icon = StoreIcons.SleepTimer, onClick = { open("closing") })
        }
    }
    RowGroup { SwitchRow(str(R.string.set_autostart), auto, { on -> graph.setting { it.copy(autoStartProgram = on) } }, subtitle = str(R.string.set_autostart_text), icon = StoreIcons.Calendar) }

    SectionHeader(str(R.string.specials))
    if (w.exceptions.isEmpty()) Text(str(R.string.specials_text), style = StoreTheme.type.bodySmall, color = c.inkMuted)
    else RowGroup {
        w.exceptions.sortedBy { it.from }.forEachIndexed { i, e ->
            if (i > 0) Seam()
            SettingsRow(e.name, subtitle = dates(e, he), icon = StoreIcons.Star, value = e.program?.let { TimeText.range(it.openMinute, it.closeMinute, is24Hour()) } ?: str(R.string.closed), onClick = { onTarget("x" + e.id) })
        }
    }
    for (p in Validation.check(w).filter { it is Problem.ExceptionsOverlap }.take(1)) Banner(problemText(p, uiLocale()), kind = BannerKind.Warning)
    StoreButton(str(R.string.special_add), { open("newspecial") }, Modifier.fillMaxWidth(), ButtonStyle.Secondary, StoreIcons.Add)
}

private val FADES = listOf(0, 20, 60, 180, 300, 600)

@Composable
private fun fadeText(sec: Int): String = when {
    sec == 0 -> str(R.string.fade_none)
    sec < 60 -> plural(R.plurals.seconds, sec)
    else -> durationText(sec / 60)
}

@Composable
private fun DaySheets(sheet: String, w: WeekProgram, at: Target, onTarget: (String) -> Unit, open: (String?) -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val he = isHebrew(); val undo = str(R.string.undo)
    val program = w.at(at)
    val close = { open(null) }
    fun save(p: DayProgram) = graph.setWeek(w.with(at, p))
    when {
        sheet == "templates" -> StoreSheet(str(R.string.day_templates), close) { TemplateChooser(w, at, close) }
        sheet == "newspecial" || sheet == "special" -> SpecialDialog((at as? Target.Special)?.takeIf { sheet == "special" }?.let { t -> w.exceptions.find { it.id == t.id } }, close) { name, from, to, closed, old ->
            val e = if (old != null) old.copy(name = name, from = from, to = to, program = if (closed) null else old.program ?: model(w, from))
            else DateException(fresh.id(), name, from, to, if (closed) null else model(w, from))
            graph.setWeek(Edit.putException(w, e)); onTarget("x" + e.id)
        }
        sheet == "copy" && at is Target.Weekday -> CopyDialog(at.day, close) { days ->
            graph.setWeek(Edit.duplicateDay(w, at.day, days, fresh))
        }
        program == null -> Unit
        sheet == "save" -> {
            val done = str(R.string.template_saved)
            NameDialog(str(R.string.save_as_template), str(R.string.name), program.name, str(R.string.save), close) { name ->
                val t = Edit.saveAsTemplate(program, name, fresh); graph.library.update { it.copy(programs = it.programs + t) }; nav.say(done)
            }
        }
        sheet == "close" -> TimeDialog(str(R.string.closing_time), program.closeMinute, close) { save(Edit.setClosing(program, timeOf(it))) }
        sheet == "fade" -> {
            // Built here because the labels are composed text.
            val options = FADES.map { it to fadeText(it) }
            ChoiceDialog(str(R.string.closing_fade), options, program.closing.fadeSec, close, str(R.string.closing_fade_text)) { save(program.copy(closing = program.closing.copy(fadeSec = it))) }
        }
        sheet == "closing" -> ClosingSheet(program, close, ::save)
        sheet.startsWith("b") -> program.blocks.find { it.id == sheet.drop(1) }?.let { b ->
            val gone = str(R.string.block_removed, b.name ?: b.content.name(he))
            BlockSheet(b, program, close, ::save) { save(Edit.removeBlock(program, b.id)); close(); nav.say(gone, undo) { graph.week { it.with(at, program) } } }
        }
    }
}

/** A special date starts as the ordinary program of its weekday, ready to be changed. */
private fun model(w: WeekProgram, date: LocalDate): DayProgram? = (w.days[date.dayOfWeek] ?: w.days.values.firstOrNull())?.let { Edit.instantiate(it, it.name, fresh) }

@Composable
internal fun BlockSheet(block: Block, program: DayProgram, onDismiss: () -> Unit, onChange: (DayProgram) -> Unit, onDelete: () -> Unit) =
    StoreSheet(str(R.string.block), onDismiss) { BlockEditor(block, program, onChange, onDelete, onDismiss) }

@Composable
internal fun ColumnScope.BlockEditor(block: Block, program: DayProgram, onChange: (DayProgram) -> Unit, onDelete: () -> Unit, onDone: () -> Unit) {
    val he = isHebrew(); val c = StoreTheme.colors
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable(block.id) { mutableStateOf(block.name.orEmpty()) }
    /** A time before the opening means the night after it, if the place is open past midnight; otherwise it becomes the opening. */
    fun move(to: Int) {
        val clock = Math.floorMod(to, 1440)
        val others = program.blocks.filter { it.id != block.id }
        val opening = others.minOfOrNull { it.minute } ?: 0
        val night = others.isNotEmpty() && clock < opening && program.closeMinute > 1440 && clock < program.closeMinute - 1440
        onChange(Edit.moveBlock(program, block.id, timeOf(clock), night))
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Space.lg), Arrangement.spacedBy(Space.md)) {
        Text(str(R.string.starts_at), style = StoreTheme.type.label, color = c.inkMuted)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.sm), Alignment.CenterVertically) {
            StoreIconButton(StoreIcons.Minus, str(R.string.earlier), { move(block.minute - 15) })
            StoreButton(TimeText.clock(block.minute, is24Hour()), { dialog = "time" }, Modifier.weight(1f), ButtonStyle.Secondary, StoreIcons.Clock)
            StoreIconButton(StoreIcons.Add, str(R.string.later), { move(block.minute + 15) })
        }
        if (block.nextDay) Text(str(R.string.after_midnight), style = StoreTheme.type.bodySmall, color = c.accent)
        RowGroup(fill = c.background) {
            UpNextRow(block.content.cover(), block.content.name(he), str(R.string.block_change_music), onClick = { dialog = "music" }) {
                androidx.compose.material3.Icon(StoreIcons.Chevron, null, Modifier.size(20.dp), tint = c.inkMuted)
            }
        }
        StoreTextField(name, { t -> name = t.take(40); onChange(Edit.putBlock(program, block.copy(name = name.ifBlank { null }))) }, str(R.string.block_name), Modifier.fillMaxWidth(), str(R.string.block_name_hint))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.sm, Alignment.End)) {
            if (program.blocks.size > 1) StoreButton(str(R.string.block_delete), onDelete, style = ButtonStyle.Quiet, icon = StoreIcons.Delete)
            StoreButton(str(R.string.done), onDone)
        }
    }
    if (dialog == "time") TimeDialog(str(R.string.starts_at), block.minute, { dialog = null }) { move(it) }
    if (dialog == "music") MusicPicker(str(R.string.choose_music), PickKind.entries.toSet(), { dialog = null }) { onChange(Edit.putBlock(program, block.copy(content = it.content()))); dialog = null }
}

@Composable
private fun ClosingSheet(p: DayProgram, onDismiss: () -> Unit, onChange: (DayProgram) -> Unit) = StoreSheet(str(R.string.closing_music), onDismiss) { ClosingPanel(p, onDismiss, onChange) }

@Composable
internal fun ClosingPanel(p: DayProgram, onDismiss: () -> Unit, onChange: (DayProgram) -> Unit) {
    val he = isHebrew(); val c = StoreTheme.colors
    var picking by rememberSaveable { mutableStateOf(false) }
    val closing = p.closing
    Column(Modifier.padding(horizontal = Space.lg), Arrangement.spacedBy(Space.md)) {
        Text(str(R.string.closing_music_text), style = StoreTheme.type.body, color = c.inkMuted)
        val music = closing.music
        if (music == null) StoreButton(str(R.string.closing_music_pick), { picking = true }, icon = StoreIcons.Add)
        else {
            RowGroup(fill = c.background) {
                UpNextRow(music.cover(), music.name(he), str(R.string.block_change_music), onClick = { picking = true })
                Seam()
                val m = closing.musicMinutes
                Stepper(str(R.string.closing_length), durationText(m), { onChange(p.copy(closing = closing.copy(musicMinutes = m - 5))) }.takeIf { m > 5 }, { onChange(p.copy(closing = closing.copy(musicMinutes = m + 5))) }.takeIf { m < 60 })
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.sm, Alignment.End)) {
                StoreButton(str(R.string.closing_music_remove), { onChange(p.copy(closing = closing.copy(music = null))) }, style = ButtonStyle.Quiet)
                StoreButton(str(R.string.done), onDismiss)
            }
        }
    }
    if (picking) MusicPicker(str(R.string.closing_music), setOf(PickKind.PRESETS, PickKind.STYLES, PickKind.RECIPES, PickKind.PIECES), { picking = false }) { onChange(p.copy(closing = closing.copy(music = it.item()))); picking = false }
}

@Composable
private fun CopyDialog(from: DayOfWeek, onDismiss: () -> Unit, onCopy: (Set<DayOfWeek>) -> Unit) {
    val locale = uiLocale()
    var days by remember { mutableStateOf(emptySet<DayOfWeek>()) }
    StoreDialog(str(R.string.day_copy_title, from.title(locale)), str(R.string.copy), { onCopy(days); onDismiss() }, onDismiss, str(R.string.day_copy_text), str(R.string.cancel)) {
        DaySelector(days, { d -> if (d != from) days = if (d in days) days - d else days + d }, today = from)
        StoreButton(str(R.string.all_days), { days = DayOfWeek.entries.toSet() - from }, style = ButtonStyle.Quiet)
    }
}

@Composable
private fun SpecialDialog(old: DateException?, onDismiss: () -> Unit, onSave: (String, LocalDate, LocalDate, Boolean, DateException?) -> Unit) {
    val today = LocalDate.now(LocalClock.current); val he = isHebrew()
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var from by rememberSaveable { mutableLongStateOf((old?.from ?: today.plusDays(1)).toEpochDay()) }
    var to by rememberSaveable { mutableLongStateOf((old?.to ?: today.plusDays(1)).toEpochDay()) }
    var closed by rememberSaveable { mutableStateOf(old?.let { it.program == null } ?: true) }
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val fallback = str(R.string.special_default_name)
    StoreDialog(str(if (old == null) R.string.special_add else R.string.edit_dates), str(R.string.save), {
        onSave(name.trim().ifEmpty { fallback }, LocalDate.ofEpochDay(from), LocalDate.ofEpochDay(to), closed, old); onDismiss()
    }, onDismiss, dismiss = str(R.string.cancel)) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Space.md)) {
            StoreTextField(name, { name = it.take(40) }, str(R.string.name), Modifier.fillMaxWidth(), fallback)
            RowGroup(fill = StoreTheme.colors.background) {
                SettingsRow(str(R.string.from_date), value = Format.date(LocalDate.ofEpochDay(from), he), onClick = { pick = "from" })
                Seam()
                SettingsRow(str(R.string.to_date), value = Format.date(LocalDate.ofEpochDay(to), he), onClick = { pick = "to" })
                Seam()
                SwitchRow(str(R.string.special_closed), closed, { closed = it }, subtitle = if (closed) null else str(R.string.special_open_text))
            }
        }
    }
    pick?.let { p ->
        DateDialog(LocalDate.ofEpochDay(if (p == "from") from else to), { pick = null }) { d ->
            // Moving one end past the other takes the other along, so the range is never backwards.
            if (p == "from") { from = d.toEpochDay(); to = maxOf(to, from) } else { to = d.toEpochDay(); from = minOf(from, to) }
        }
    }
}

@Composable
internal fun ColumnScope.TemplateChooser(w: WeekProgram, at: Target, onDismiss: () -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val he = isHebrew()
    val type = graph.business()
    val mine by library { d -> d.programs.filter { it.template } }
    var whole by rememberSaveable { mutableStateOf(false) }
    val done = str(R.string.template_used); val undo = str(R.string.undo)
    fun use(week: WeekProgram) { val all = whole; graph.setWeek(week); onDismiss(); nav.say(done, undo) { if (all) graph.setWeek(w) else graph.week { it.with(at, w.at(at)) } } }
    Row(Modifier.padding(horizontal = Space.lg), Arrangement.spacedBy(Space.sm)) {
        StoreChip(str(R.string.apply_day), !whole, { whole = false })
        StoreChip(str(R.string.apply_week), whole, { whole = true })
    }
    Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm), Arrangement.spacedBy(Space.md)) {
        for (p in mine) Column(Modifier.fillMaxWidth().clip(Shape.medium).background(StoreTheme.colors.background).padding(horizontal = Space.lg, vertical = Space.md)) {
            val gone = str(R.string.removed_named, p.name)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, Modifier.weight(1f), style = StoreTheme.type.titleSmall)
                StoreIconButton(StoreIcons.Delete, str(R.string.delete_named, p.name), {
                    val before = graph.library.data.value.programs
                    graph.library.update { it.copy(programs = it.programs.filter { x -> x.id != p.id }) }
                    // Closed first, because a message with its undo would be hidden under the sheet.
                    onDismiss(); nav.say(gone, undo) { graph.library.update { d -> d.copy(programs = d.programs.restored(before) { it.id == p.id }) } }
                }, tint = StoreTheme.colors.inkMuted)
            }
            ProgramStrip(p, null)
            StoreButton(str(R.string.use_template), {
                use(if (whole) w.days.keys.fold(w) { acc, d -> Edit.setDay(acc, d, Edit.instantiate(p, p.name, fresh)) } else w.with(at, Edit.instantiate(p, p.name, fresh)))
            }, style = ButtonStyle.Secondary)
        }
        for (t in DayTemplates.forBusiness(type)) TemplateCard(t, str(R.string.use_template), Modifier.clip(Shape.medium).background(StoreTheme.colors.background)) {
            use(if (whole) t.week(he).copy(id = w.id, exceptions = w.exceptions) else w.with(at, t.program(if (at is Target.Weekday && t.week.closingMinute(at.day, t) != null) at.day else DayOfWeek.MONDAY, he)))
        }
    }
}

/** A day program that somebody sends: seen first, then used or not. It takes the place of the present one only with a yes, and that can be undone. */
@Composable
internal fun OfferedWeek(w: WeekProgram, onDismiss: () -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val locale = com.storescore.app.platform.uiLocale()
    val old by library { it.week }
    val done = str(R.string.template_used); val undo = str(R.string.undo)
    if (!catalogReady()) return
    val first = if (isHebrew()) DayOfWeek.SUNDAY else java.time.temporal.WeekFields.of(locale).firstDayOfWeek
    StoreDialog(
        str(R.string.link_day), str(R.string.link_day_use),
        { val before = old; graph.setWeek(w.copy(exceptions = before?.exceptions.orEmpty())); onDismiss(); nav.say(done, undo) { graph.setWeek(before) } },
        onDismiss, str(if (old == null) R.string.link_day_text else R.string.link_day_replaces), str(R.string.cancel),
    ) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Space.md)) {
            // Days that are alike stand together.
            for ((_, days) in w.days.entries.sortedBy { (it.key.value - first.value + 7) % 7 }.groupBy { (_, p) -> p.blocks.map { it.start to it.content.name(false) } to p.closesAt }) {
                Text(if (days.size == 7) str(R.string.link_every_day) else days.joinToString(", ") { it.key.title(locale) }, style = StoreTheme.type.titleSmall, color = StoreTheme.colors.ink)
                ProgramStrip(days.first().value, null)
                for (b in days.first().value.rememberBlocks()) Text(TimeText.clock(b.start, is24Hour()) + "  " + b.title, style = StoreTheme.type.bodySmall, color = StoreTheme.colors.inkMuted)
            }
        }
    }
}
