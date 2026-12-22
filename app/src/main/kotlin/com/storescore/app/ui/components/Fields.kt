package com.storescore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

/** A small label sits above the box, so it stays readable while typing. */
@Composable
fun StoreTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    onDone: () -> Unit = {},
) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(label, Modifier.clearAndSetSemantics { }, style = type.caption, color = if (error) c.danger else c.inkMuted)
        BasicTextField(
            value, onValueChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, enabled = enabled, singleLine = singleLine,
            textStyle = type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent), interactionSource = source,
            keyboardOptions = keyboard, keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onDone() }),
            decorationBox = { inner ->
                Box(
                    Modifier.heightIn(min = Space.touch).background(c.surface, Shape.medium)
                        .border(if (focused || error) 2.dp else 1.dp, if (error) c.danger else if (focused) c.primary else c.edge, Shape.medium)
                        .padding(horizontal = Space.md, vertical = Space.sm),
                    Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder != null) Text(placeholder, style = type.body, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
    }
}

@Composable
fun FieldError(text: String, modifier: Modifier = Modifier) {
    val c = StoreTheme.colors
    Row(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Icon(StoreIcons.Warning, null, Modifier.size(18.dp), tint = c.danger)
        Text(text, style = StoreTheme.type.bodySmall, color = c.danger)
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onSearch: () -> Unit = {}) {
    val c = StoreTheme.colors; val type = StoreTheme.type
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    BasicTextField(
        value, onValueChange, modifier.fillMaxWidth().semantics { contentDescription = placeholder }, singleLine = true,
        textStyle = type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent), interactionSource = source,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSearch() }),
        decorationBox = { inner ->
            Row(
                Modifier.heightIn(min = 52.dp).background(c.recessed, Shape.medium)
                    .then(if (focused) Modifier.border(2.dp, c.primary, Shape.medium) else Modifier).padding(start = Space.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(StoreIcons.Search, null, Modifier.size(22.dp), tint = c.inkMuted)
                Box(Modifier.weight(1f).padding(horizontal = Space.md, vertical = Space.sm), Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, Modifier.clearAndSetSemantics { }, style = type.body, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (value.isNotEmpty()) StoreIconButton(StoreIcons.Close, stringResource(R.string.cmp_clear_search), { onValueChange("") }, tint = c.inkMuted)
            }
        },
    )
}
