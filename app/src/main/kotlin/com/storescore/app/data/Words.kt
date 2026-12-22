package com.storescore.app.data

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.storescore.app.core.LanguageChoice
import java.util.Locale

/** Resources in the language chosen inside the app, for texts drawn outside the activity. From Android 13 the system does this by itself. */
fun Context.inAppLanguage(choice: LanguageChoice): Context {
    val tag = when (choice) { LanguageChoice.SYSTEM -> null; LanguageChoice.ENGLISH -> "en"; LanguageChoice.HEBREW -> "iw" }
    if (tag == null || Build.VERSION.SDK_INT >= 33) return this
    val locale = Locale.forLanguageTag(tag)
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList(locale)); config.setLayoutDirection(locale)
    return createConfigurationContext(config)
}

val Context.isHebrew: Boolean get() = resources.configuration.locales[0].language.let { it == "iw" || it == "he" }
