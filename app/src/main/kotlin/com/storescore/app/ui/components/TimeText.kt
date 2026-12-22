package com.storescore.app.ui.components

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import com.storescore.app.R
import java.util.Locale

/**
 * Times and numbers read left to right even inside Hebrew. Without the marks, "09:00–12:00" would be shown
 * as "12:00–09:00" in a right-to-left line.
 */
fun ltr(text: String) = "\u200E$text\u200E"

object TimeText {
    /** Minute of day to "09:30" or "9:30 AM". 1440 is shown as midnight. */
    fun clock(minuteOfDay: Int, is24: Boolean): String {
        val m = Math.floorMod(minuteOfDay, 1440); val h = m / 60; val min = m % 60
        return ltr(if (is24) String.format(Locale.ROOT, "%02d:%02d", h, min) else String.format(Locale.ROOT, "%d:%02d %s", (h + 11) % 12 + 1, min, if (h < 12) "AM" else "PM"))
    }

    /** A full hour for a ruler: "09:00" or "9 AM". */
    fun hour(hour: Int, is24: Boolean): String = clock(hour * 60, is24).let { if (is24) it else it.replace(":00", "") }

    /** "09:00–12:00", "9:00–11:30 AM". AM or PM is said once when both ends share it. */
    fun range(from: Int, to: Int, is24: Boolean): String {
        val a = clock(from, is24); val b = clock(to, is24)
        val shared = !is24 && Math.floorMod(from, 1440) / 720 == Math.floorMod(to, 1440) / 720
        return ltr((if (shared) a.substringBefore(' ') else a) + "–" + b)
    }

    /** Seconds to "3:07" or "1:02:09". */
    fun elapsed(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return ltr(if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60))
    }
}

@Composable
fun is24Hour(): Boolean = DateFormat.is24HourFormat(LocalContext.current)

/** "30 min", "2 hours", "1 h 15 min". */
@Composable
fun durationText(minutes: Int): String = when {
    minutes < 60 -> pluralStringResource(R.plurals.cmp_minutes, minutes, minutes)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.cmp_hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.cmp_hours_minutes, minutes / 60, minutes / 60, minutes % 60)
}
