package com.storescore.app.ui.nav

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.storescore.app.core.LanguageChoice
import java.util.Locale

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
