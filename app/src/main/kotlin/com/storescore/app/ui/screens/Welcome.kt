package com.storescore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.LanguageChoice
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.StyleCategory
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Known without touching the catalog, which may still be loading when the first screen is drawn. */
internal val BusinessType.picture: CoverKey get() = CoverKey(
    when (this) {
        BusinessType.CAFE, BusinessType.RESTAURANT, BusinessType.BAKERY -> StyleCategory.CAFE
        BusinessType.WINE_BAR -> StyleCategory.JAZZ
        BusinessType.EASTERN_RESTAURANT -> StyleCategory.MIDDLE_EASTERN
        BusinessType.FASHION, BusinessType.SUPERMARKET -> StyleCategory.RETAIL
        BusinessType.BOOKSHOP -> StyleCategory.LOFI
        BusinessType.GIFTS -> StyleCategory.SEASONAL
        BusinessType.HOME_DESIGN -> StyleCategory.ACOUSTIC
        BusinessType.KIDS_STORE -> StyleCategory.KIDS
        BusinessType.JUDAICA -> StyleCategory.HASIDIC
        BusinessType.HAIR_SALON -> StyleCategory.MEDITERRANEAN
        BusinessType.SPA -> StyleCategory.SPA
        BusinessType.CLINIC -> StyleCategory.CLASSICAL
        BusinessType.OFFICE -> StyleCategory.OFFICE
        BusinessType.HOTEL -> StyleCategory.HOTEL
        BusinessType.GYM -> StyleCategory.ELECTRONIC
        BusinessType.EVENT_HALL -> StyleCategory.WORLD
    }, name,
)

/** The first screen of a new installation. One tap here and music plays. */
@Composable
fun WelcomeScreen(onLanguage: (LanguageChoice) -> Unit) {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf<BusinessType?>(null) }
    val hebrew = isHebrew()
    BusinessGrid(chosen, { type ->
        if (chosen == null) {
            chosen = type
            // Undispatched: with the catalog ready, which it nearly always is by now, the music starts within the tap itself.
            scope.launch(Dispatchers.Main.immediate, CoroutineStart.UNDISPATCHED) {
                Catalog.await()
                graph.setting { it.copy(businessType = type.name) }
                graph.playPreset(Presets.firstFor(type))
                nav.welcomeDone()
            }
        }
    }, Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), WindowInsets.safeDrawing.asPaddingValues()) {
        Column(Modifier.padding(top = Space.sm, bottom = Space.md), Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(Space.sm), Alignment.CenterVertically) {
                    PlayingMark()
                    Text(str(R.string.app_name), style = StoreTheme.type.titleSmall, color = StoreTheme.colors.accent)
                }
                // Offered in its own language, for a phone that is set to the other one.
                StoreButton(if (hebrew) "English" else "עברית", { onLanguage(if (hebrew) LanguageChoice.ENGLISH else LanguageChoice.HEBREW) }, style = ButtonStyle.Quiet, icon = StoreIcons.Language)
            }
            Text(str(R.string.welcome_title), Modifier.semantics { heading() }, style = StoreTheme.type.headline, color = StoreTheme.colors.ink)
            Text(str(R.string.welcome_text), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
        }
    }
}

/** The same choice later, from the settings. It changes what is offered, not what is playing. */
@Composable
fun BusinessScreen() {
    val graph = LocalGraph.current; val nav = LocalNav.current
    val type by library { it.settings.type }
    Page(str(R.string.set_business_type)) {
        BusinessGrid(type, { t -> graph.setting { it.copy(businessType = t.name) }; nav.back() }) {
            Text(str(R.string.business_change_text), Modifier.padding(bottom = Space.sm), style = StoreTheme.type.body, color = StoreTheme.colors.inkMuted)
        }
    }
}

@Composable
private fun BusinessGrid(selected: BusinessType?, onPick: (BusinessType) -> Unit, modifier: Modifier = Modifier, insets: PaddingValues = PaddingValues(), header: @Composable () -> Unit) {
    val c = StoreTheme.colors
    LazyVerticalGrid(
        GridCells.Adaptive(textual(if (windowDp().width >= 600.dp) 148.dp else 104.dp)), modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.lg, end = Space.lg, top = insets.calculateTopPadding(), bottom = insets.calculateBottomPadding() + Space.lg),
        horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { header() }
        items(BusinessType.entries, key = { it.name }) { type ->
            val on = type == selected
            Column(
                Modifier.clip(Shape.medium).background(c.surface).then(if (on) Modifier.border(2.dp, c.metal, Shape.medium) else Modifier)
                    .clickable(role = Role.Button) { onPick(type) }.semantics { if (selected != null) this.selected = on },
            ) {
                CoverArt(type.picture, Modifier.fillMaxWidth().aspectRatio(1.7f), RectangleShape)
                Column(Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(horizontal = Space.xs, vertical = Space.sm), Arrangement.spacedBy(Space.xs, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    Icon(StoreIcons.forBusiness(type.icon), null, Modifier.size(22.dp), tint = c.accent)
                    Text(type.title.text(), style = StoreTheme.type.label, color = c.ink, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
