package com.storescore.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.components.*
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.engine.session.Format
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Asks for a name. The field starts with [initial] and an empty name is not accepted. */
@Composable
fun NameDialog(title: String, label: String, initial: String, confirm: String, onDismiss: () -> Unit, onName: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val done = { if (name.isNotBlank()) { onName(name.trim()); onDismiss() } }
    StoreDialog(title, confirm, done, onDismiss, dismiss = str(R.string.cancel)) {
        StoreTextField(name, { name = it.take(60) }, label, Modifier.fillMaxWidth(), onDone = done)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, minute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(Math.floorMod(minute, 1440) / 60, minute % 60, is24Hour())
    val c = StoreTheme.colors
    val colors = TimePickerDefaults.colors(clockDialColor = c.recessed, timeSelectorUnselectedContainerColor = c.recessed, selectorColor = c.primary, clockDialSelectedContentColor = c.onPrimary)
    StoreDialog(title, str(R.string.set_time), { onPick(state.hour * 60 + state.minute); onDismiss() }, onDismiss, dismiss = str(R.string.cancel)) {
        // The dial needs height; a phone on its side gets the number fields instead.
        Box(Modifier.fillMaxWidth(), Alignment.Center) { if (windowDp().height >= 600.dp) TimePicker(state, colors = colors) else TimeInput(state, colors = colors) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
    DatePickerDialog(onDismiss, {
        StoreButton(str(R.string.set_date), {
            state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; onDismiss()
        }, Modifier.padding(end = Space.md, bottom = Space.md))
    }, dismissButton = { StoreButton(str(R.string.cancel), onDismiss, style = ButtonStyle.Quiet) }) {
        DatePicker(state, title = null, showModeToggle = false, headline = {
            val day = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
            Text(day?.let { Format.date(it, isHebrew()) }.orEmpty(), Modifier.padding(start = Space.xl, end = Space.xl, top = Space.xl, bottom = Space.md), style = StoreTheme.type.title, color = StoreTheme.colors.ink)
        })
    }
}

/** One of a few. Choosing closes the dialog. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, text: String? = null, onPick: (T) -> Unit) {
    StoreDialog(title, str(R.string.cancel), onDismiss, onDismiss, text) {
        Column(Modifier.selectableGroup().weight(1f, false).verticalScroll(rememberScrollState())) {
            for ((value, label) in options) ChoiceRow(label, value == selected, { onPick(value); onDismiss() })
        }
    }
}

/** Minus, value, plus. For small whole numbers. */
@Composable
fun Stepper(label: String, value: String, onLess: (() -> Unit)?, onMore: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = Space.lg, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = StoreTheme.type.body, color = StoreTheme.colors.ink)
        StoreIconButton(StoreIcons.Minus, str(R.string.less, label), { onLess?.invoke() }, enabled = onLess != null)
        Text(value, Modifier.widthIn(min = 56.dp), style = StoreTheme.type.titleSmall, color = StoreTheme.colors.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StoreIconButton(StoreIcons.Add, str(R.string.more, label), { onMore?.invoke() }, enabled = onMore != null)
    }
}
