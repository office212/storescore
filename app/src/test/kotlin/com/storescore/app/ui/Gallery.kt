package com.storescore.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.storescore.app.R
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.components.*
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.FlowField
import com.storescore.app.ui.visual.FlowMode
import com.storescore.app.ui.visual.woods
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.StyleCategory
import java.time.DayOfWeek

/** Picks sample text by the language on screen. Sample text lives here, never in components. */
@Composable
fun l(en: String, he: String) = if (LocalConfiguration.current.locales[0].language in setOf("iw", "he")) he else en

@Composable
private fun he() = LocalConfiguration.current.locales[0].language in setOf("iw", "he")

private val cafe = CoverKey(StyleCategory.CAFE, "morning-cafe")
private val oud = CoverKey(StyleCategory.MIDDLE_EASTERN, "oud-evening")
private val spa = CoverKey(StyleCategory.SPA, "still-water")
private val jazz = CoverKey(StyleCategory.JAZZ, "late-trio")

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = Space.lg), Arrangement.spacedBy(Space.lg), content = content)

private val side = Modifier.padding(horizontal = 16.dp)

@Composable
fun navItems() = listOf(
    NavItem("home", l("Home", "בית"), StoreIcons.Home), NavItem("styles", l("Styles", "סגנונות"), StoreIcons.Library),
    NavItem("day", l("My day", "היום שלי"), StoreIcons.Calendar), NavItem("more", l("More", "עוד"), StoreIcons.More),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonsPage() = Page {
    Column(side, Arrangement.spacedBy(Space.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
            PlayButton(PlayState.Paused, {}); PlayButton(PlayState.Buffering, {}); PlayButton(PlayState.Playing, {})
        }
        TransportControls(PlayState.Playing, {}, {}, Modifier.align(Alignment.CenterHorizontally), onPrevious = {})
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            StoreButton(l("Start the music", "להתחיל את המוזיקה"), {}, icon = StoreIcons.Play)
            StoreButton(l("New version", "גרסה חדשה"), {}, style = ButtonStyle.Secondary, icon = StoreIcons.Dice)
            StoreButton(l("Not now", "לא עכשיו"), {}, style = ButtonStyle.Quiet)
            StoreButton(l("Delete", "מחיקה"), {}, style = ButtonStyle.Danger, icon = StoreIcons.Delete)
            StoreButton(l("Export", "ייצוא"), {}, enabled = false)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            StoreChip(l("Calm", "רגוע"), true, {}); StoreChip(l("Cheerful", "שמח"), false, {}); StoreChip(l("No drums", "בלי תופים"), false, {}, icon = StoreIcons.VolumeOff)
        }
        SearchField("", {}, l("Search styles, moods, instruments", "חיפוש סגנון, אווירה או כלי"))
        SearchField(l("oud", "עוד"), {}, "")
        StoreTextField(l("Friday morning", "שישי בבוקר"), {}, l("Name", "שם"))
        DaySelector(setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), {}, today = DayOfWeek.TUESDAY)
    }
    FilterBar(
        listOf(ChipItem("a", l("All", "הכול")), ChipItem("b", l("Favorites", "מועדפים"), StoreIcons.Heart), ChipItem("c", l("Recent", "אחרונים")), ChipItem("d", l("Slow", "איטי")), ChipItem("e", l("With oud", "עם עוד"))),
        setOf("a"), {}, activeFilters = 2, onOpenFilters = {},
    )
}

@Composable
fun CardsPage() = Page {
    SectionHeader(l("For your cafe", "לבית הקפה שלך"), side, action = l("See all", "לכל הסגנונות"))
    Row(side.height(IntrinsicSize.Min), Arrangement.spacedBy(Space.md)) {
        PresetCard(cafe, l("Morning Cafe", "בוקר בבית הקפה"), l("Soft guitar, light brushes", "גיטרה רכה ומברשות"), {}, Modifier.weight(1f).fillMaxHeight(), playing = true)
        PresetCard(oud, l("Evening with Oud", "ערב עם עוד"), l("Oud, qanun and frame drum", "עוד, קאנון ותוף מסגרת"), {}, Modifier.weight(1f).fillMaxHeight())
    }
    Row(side.height(IntrinsicSize.Min), Arrangement.spacedBy(Space.md)) {
        CategoryTile(l("Middle Eastern", "מזרחי"), StoreIcons.of(StyleCategory.MIDDLE_EASTERN), {}, Modifier.weight(1f).fillMaxHeight(), l("214 styles", "214 סגנונות"), oud)
        CategoryTile(l("Hasidic and Jewish", "חסידי ויהודי"), StoreIcons.of(StyleCategory.HASIDIC), {}, Modifier.weight(1f).fillMaxHeight(), l("186 styles", "186 סגנונות"), CoverKey(StyleCategory.HASIDIC, "x"))
    }
    Column {
        StyleRow(cafe, l("Sunlit Bossa in D", "בוסה שטופת שמש ברה"), l("Slow · nylon guitar", "איטי · גיטרת ניילון"), {}, {}, {}, favorite = true, playing = true)
        StyleRow(jazz, l("Late Trio with Muted Trumpet", "טריו לילי עם חצוצרה מעומעמת"), l("Medium · piano, bass, brushes", "בינוני · פסנתר, בס, מברשות"), {}, {}, {}, audition = AuditionState.Playing, auditionProgress = { 0.6f })
        StyleRow(spa, l("Still Water", "מים שקטים"), l("Very slow · harp and pads", "איטי מאוד · נבל ופדים"), {}, {}, {}, audition = AuditionState.Loading)
    }
    EmptyState(l("No favorites yet", "עדיין אין מועדפים"), l("Tap the heart next to a style and it will wait for you here.", "נגיעה בלב ליד סגנון תשמור אותו כאן."), spa, action = l("Browse styles", "לכל הסגנונות"))
}

@Composable
fun MixerPage() = Page {
    Column {
        InstrumentRow(StoreIcons.of(InstrumentCategory.EASTERN_STRINGS), l("Oud", "עוד"), l("Melody", "מנגינה"), 0.8f, {}, false, {}, false, {}, {})
        Seam()
        InstrumentRow(StoreIcons.of(InstrumentCategory.EASTERN_PERCUSSION), l("Darbuka and frame drums", "דרבוקה ותופי מסגרת"), l("Rhythm", "מקצב"), 0.45f, {}, true, {}, false, {}, {})
        Seam()
        InstrumentRow(StoreIcons.of(InstrumentCategory.BASS), l("Upright bass", "קונטרבס"), l("Bass", "בס"), 0.6f, {}, false, {}, true, {}, {})
    }
    DurationPicker(75, {}, side)
    Column(side, Arrangement.spacedBy(Space.lg)) {
        PlaybackProgress({ 0.34f }, { 0.52f }, TimeText.elapsed(431), TimeText.elapsed(1260), onSeek = {})
        MiniPlayer(cafe, l("Morning Cafe", "בוקר בבית הקפה"), l("Until 12:00, then Lunch", "עד 12:00, ואז צהריים"), PlayState.Playing, { 0.4f }, {}, {}, {})
    }
    Column {
        UpNextRow(oud, l("Evening with Oud", "ערב עם עוד"), l("Calmer, slower", "רגוע ואיטי יותר"), time = TimeText.clock(1080, is24Hour()))
        UpNextRow(jazz, l("Late Trio", "טריו לילי"), l("Piano, bass, brushes", "פסנתר, בס, מברשות"), time = TimeText.clock(1200, is24Hour()))
    }
}

@Composable
fun sampleDay() = listOf(
    TimeBlock("1", 450, 690, l("Quiet opening", "פתיחה שקטה"), l("Felt piano and soft pads", "פסנתר רך ופדים"), spa),
    TimeBlock("2", 690, 720, l("Coffee rush", "עומס הבוקר"), l("Bossa", "בוסה"), cafe),
    TimeBlock("3", 720, 900, l("Lunch", "צהריים"), l("Light jazz trio", "טריו ג׳אז קליל"), jazz),
    TimeBlock("4", 960, 1140, l("Evening with Oud", "ערב עם עוד"), l("Oud, qanun and frame drum", "עוד, קאנון ותוף מסגרת"), oud),
)

@Composable
fun DayPage() = Page {
    Column(side, Arrangement.spacedBy(Space.lg)) {
        DayStrip(sampleDay(), l("Today's program", "התוכנית להיום"), now = 800, fromHour = 7, toHour = 20)
        DayTimeline(sampleDay(), {}, now = 800, fromHour = 7, toHour = 20)
    }
}

@Composable
fun ListsPage() = Page {
    Column {
        ReorderableColumn(listOf(1, 2, 3), { it }, { _, _ -> }, Modifier.height(200.dp)) { _, i ->
            TrackRow(listOf(cafe, oud, jazz)[i - 1], l("Track $i", "רצועה $i"), l("30 min", "30 דק׳"), playing = i == 1)
        }
    }
    RowGroup(side) {
        SettingsRow(l("Language", "שפה"), icon = StoreIcons.Language, value = l("English", "עברית"), onClick = {}); Seam()
        SwitchRow(l("Keep playing after a restart", "להמשיך לנגן אחרי הפעלה מחדש"), true, {}, subtitle = l("The music returns by itself after a power cut.", "המוזיקה חוזרת לבד אחרי הפסקת חשמל."), icon = StoreIcons.Repeat); Seam()
        SwitchRow(l("Counter mode", "מצב דלפק"), false, {}, icon = StoreIcons.Counter); Seam()
        ChoiceRow(l("Follow the phone", "כמו בטלפון"), true, {}, icon = StoreIcons.Theme)
    }
    Column(side, Arrangement.spacedBy(Space.md)) {
        Banner(l("The phone may stop the music", "הטלפון עלול לעצור את המוזיקה"), kind = BannerKind.Warning, icon = StoreIcons.Battery, text = l("Battery saving can close StoreScore while the screen is off.", "חיסכון בסוללה עלול לסגור את StoreScore כשהמסך כבוי."), action = l("Let it keep playing", "לאפשר ניגון רציף"), onDismiss = {})
        Banner(l("This music is yours to use in the business", "המוזיקה שלך לשימוש בעסק"), kind = BannerKind.Success, text = l("Every track is composed on this device.", "כל רצועה מולחנת במכשיר הזה."))
        Snack(l("Track removed", "הרצועה הוסרה"), action = l("Undo", "ביטול"))
        DialogPanel(l("Delete Friday morning?", "למחוק את שישי בבוקר?"), l("Delete", "מחיקה"), {}, {}, l("The program and its 4 blocks will be removed. Your favorites stay.", "התוכנית וארבעת הקטעים שלה יימחקו. המועדפים יישארו."), l("Keep it", "להשאיר"), danger = true)
    }
    Box(Modifier.height(Space.lg))
    SheetPanel(l("Sleep timer", "טיימר כיבוי"), {}) { ChoiceRow(l("In 30 minutes", "בעוד 30 דקות"), true, {}); ChoiceRow(l("At closing time", "בשעת הסגירה"), false, {}) }
}

@Composable
fun CertificatePage() = Page {
    CertificateCard(
        l("Music licence certificate", "אישור רישיון למוזיקה"),
        l("This music was composed by StoreScore on this device. The business named here may play it in its premises and use it commercially, with no further payment.", "המוזיקה הזאת הולחנה באפליקציית StoreScore במכשיר הזה. העסק ששמו מופיע כאן רשאי להשמיע אותה בשטחו ולהשתמש בה באופן מסחרי, ללא תשלום נוסף."),
        listOf(CertificateLine(l("Business", "עסק"), l("Corner Cafe", "קפה הפינה")), CertificateLine(l("Track", "רצועה"), l("Morning Cafe, 60 min", "בוקר בבית הקפה, 60 דק׳")), CertificateLine(l("Certificate number", "מספר אישור"), ltr("SS-7F3A-91C2"))),
        cafe, side,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Icons(items: List<Pair<String, ImageVector>>) = FlowRow(side, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for ((n, i) in items) Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(i, null, Modifier.size(36.dp), tint = StoreTheme.colors.ink)
        Text(n.lowercase().take(12), style = StoreTheme.type.caption, color = StoreTheme.colors.inkMuted, maxLines = 1)
    }
}

@Composable
fun IconsPage() = Page {
    Icons(StoreIcons.general)
    Seam(); Icons(InstrumentCategory.entries.map { it.name to StoreIcons.of(it) })
    Seam(); Icons(StyleCategory.entries.map { it.name to StoreIcons.of(it) })
    Seam(); Icons(StoreIcons.businessKeys.map { it to StoreIcons.forBusiness(it) })
}

@Composable
fun CoversPage() = Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) {
    for (cat in StyleCategory.entries) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..6) CoverArt(CoverKey(cat, "sample-$i"), Modifier.weight(1f).height(112.dp), Shape.medium)
        CoverArt(CoverKey(cat, "sample-1"), Modifier.size(56.dp))
    }
}

@Composable
fun PlayerPage(mode: FlowMode, key: CoverKey) = Box(Modifier.fillMaxSize()) {
    FlowField({ floatArrayOf(0.7f, 0.5f, 0.4f, 0.3f, 0.5f, 0.2f) }, mode, Modifier.fillMaxSize(), key.woods())
    Column(Modifier.align(Alignment.TopStart).fillMaxWidth()) {
        StoreTopBar(l("Morning Cafe", "בוקר בבית הקפה"), onBack = {}) { StoreIconButton(StoreIcons.Counter, "", {}) }
    }
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
        MiniPlayer(key, l("Morning Cafe", "בוקר בבית הקפה"), l("Playing until 12:00", "מתנגן עד 12:00"), PlayState.Playing, { 0.4f }, {}, {}, {}, Modifier.padding(Space.sm))
        StoreNavBar(navItems(), "home", {})
    }
}

/** The launcher icon under the masks phones use, the themed version, the splash mark and the status bar icon at real size. */
@Composable
fun IconsOnLauncher() = Column(Modifier.padding(24.dp), Arrangement.spacedBy(24.dp)) {
    @Composable
    fun masked(shape: androidx.compose.ui.graphics.Shape, size: Int, mono: Boolean = false) = Box(Modifier.size(size.dp).clip(shape).background(if (mono) StoreTheme.colors.primarySoft else StoreTheme.colors.background), Alignment.Center) {
        // Launchers show the middle 72 of 108.
        val layer = Modifier.requiredSize((size * 1.5f).dp)
        if (!mono) Image(painterResource(R.drawable.ic_launcher_background), null, layer)
        Image(painterResource(if (mono) R.drawable.ic_launcher_monochrome else R.drawable.ic_launcher_foreground), null, layer, colorFilter = if (mono) ColorFilter.tint(StoreTheme.colors.onPrimarySoft) else null)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        masked(CircleShape, 120); masked(RoundedCornerShape(34.dp), 120); masked(CircleShape, 56); masked(CircleShape, 56, mono = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_splash), null, Modifier.size(160.dp))
        Icon(painterResource(R.drawable.ic_notification), null, Modifier.size(96.dp), tint = StoreTheme.colors.ink)
        Icon(painterResource(R.drawable.ic_notification), null, Modifier.size(24.dp), tint = StoreTheme.colors.ink)
    }
}
