package com.storescore.app.ui.nav

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.storescore.app.core.AppGraph
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.LanguageChoice
import com.storescore.engine.model.Core
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.L10n
import java.time.Clock
import java.util.Locale
import kotlinx.serialization.Serializable

/** Implemented by the Application class. */
interface HasGraph { val graph: AppGraph }

/** Set by the Application class, before the first activity starts. The screens only need names and categories, never the sound. */
object Instruments {
    lateinit var bank: InstrumentBank
    val orNames: InstrumentBank get() = if (::bank.isInitialized) bank else NamesOnly
}

/** Stands in until the app provides the real bank: the core instruments, called by their ids. */
private object NamesOnly : InstrumentBank {
    override val all = Core.ids.map { id ->
        val name = id.removePrefix("kit_").replace('_', ' ').replaceFirstChar(Char::uppercase)
        InstrumentInfo(id, if (id.startsWith("kit_")) InstrumentCategory.DRUMS else InstrumentCategory.WORLD, L10n(name, name), 48, 84, false, id.startsWith("kit_"), "")
    }
    private val byId = all.associateBy { it.id }
    override fun info(id: String) = byId.getValue(id)
    override fun has(id: String) = id in byId
}

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("No app graph") }
val LocalInstruments = staticCompositionLocalOf<InstrumentBank> { Instruments.orNames }
/** A fixed clock in tests and screenshots. Also carries the time zone. */
val LocalClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }
val LocalNav = staticCompositionLocalOf<Nav> { error("No navigation") }

/** How much of the bottom of the page the bars cover. Pages that fill the whole window leave this free themselves. */
val LocalBarSpace = compositionLocalOf { 0.dp }

/** What a screen may ask of its surroundings. */
interface Nav {
    fun go(route: Route)
    fun back()
    /** From the first screen to the player, with the home screen waiting behind it. */
    fun welcomeDone()
    /** Opens the export sheet for [target]. */
    fun export(target: ExportTarget)
    /** A short message, with a way back when [onAction] is given. */
    fun say(text: String, action: String? = null, onAction: () -> Unit = {})
}

@Serializable
sealed interface Route {
    @Serializable data object Welcome : Route
    @Serializable data object Home : Route
    /** The stream of proposals. */
    @Serializable data object Create : Route
    @Serializable data object Styles : Route
    @Serializable data object Day : Route
    @Serializable data object Library : Route

    @Serializable data class Category(val name: String) : Route
    @Serializable data class Style(val id: String) : Route
    @Serializable data object Presets : Route
    @Serializable data object Favorites : Route
    /** With a [role], choosing an instrument replaces the one that plays that role now. */
    @Serializable data class Instruments(val role: String? = null) : Route

    /** The instruments of the recipe in the stream. */
    @Serializable data object Band : Route
    /** Its style. */
    @Serializable data object BandStyle : Route

    @Serializable data object NowPlaying : Route
    @Serializable data object Mixer : Route
    @Serializable data object Counter : Route
    @Serializable data class NewPiece(val styleId: String? = null) : Route
    @Serializable data class Playlist(val id: String) : Route

    @Serializable data object Settings : Route
    @Serializable data object Business : Route
    @Serializable data object Reliability : Route
    @Serializable data object Certificates : Route
    @Serializable data object About : Route
}

/**
 * The language chosen inside the app. From Android 13 the system keeps it, so the notification and the widget follow by themselves.
 * Before that every context that draws text must go through [wrap].
 */
object AppLanguage {
    private fun tag(choice: LanguageChoice) = when (choice) { LanguageChoice.SYSTEM -> null; LanguageChoice.ENGLISH -> "en"; LanguageChoice.HEBREW -> "he" }

    fun wrap(context: Context, choice: LanguageChoice): Context {
        val tag = tag(choice)
        if (Build.VERSION.SDK_INT >= 33 || tag == null) return context
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale)); config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    /** True when the system redraws the app by itself; otherwise the caller has to recreate the activity. */
    fun apply(context: Context, choice: LanguageChoice): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        context.getSystemService(LocaleManager::class.java).applicationLocales = tag(choice)?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
        return true
    }

    /** What the system has stored for this app, which the owner may also have changed in Android settings. Null before Android 13. */
    fun fromSystem(context: Context): LanguageChoice? {
        if (Build.VERSION.SDK_INT < 33) return null
        val set = context.getSystemService(LocaleManager::class.java).applicationLocales
        return if (set.isEmpty) LanguageChoice.SYSTEM else if (set[0].language in setOf("iw", "he")) LanguageChoice.HEBREW else LanguageChoice.ENGLISH
    }
}
