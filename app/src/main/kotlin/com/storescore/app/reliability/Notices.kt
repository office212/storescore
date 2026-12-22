package com.storescore.app.reliability

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.storescore.app.R
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.di.app
import com.storescore.app.playback.PlaybackService

/** Channels, and the one message that must never be missing: the music could not start by itself. */
class Notices(base: Context) {
    private val context = AppLanguage.wrap(base, base.app.library.data.value.settings.language)
    private val manager = context.getSystemService(NotificationManager::class.java)

    enum class Why(val text: Int) { REFUSED(R.string.pb_tap_text), CRASHES(R.string.pb_tap_crashes) }

    init { channels(context) }

    @SuppressLint("MissingPermission") // without the permission the system drops it silently
    fun tapToStart(why: Why) {
        val start = PendingIntent.getForegroundService(context, 7, PlaybackService.intent(context, PlaybackService.RESUME), PendingIntent.FLAG_IMMUTABLE)
        NotificationManagerCompat.from(context).notify(TAP_ID, NotificationCompat.Builder(context, ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.pb_brand))
            .setContentTitle(context.getString(R.string.pb_tap_title))
            .setContentText(context.getString(why.text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(why.text)))
            .setContentIntent(start).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(R.drawable.pb_play, context.getString(R.string.pb_start), start)
            .build())
    }

    fun clearTap() = manager.cancel(TAP_ID)

    companion object {
        /** Has to run before any service of ours goes to the foreground: a notification without its channel is a crash. Repeating it only renames. */
        fun channels(words: Context) = words.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            NotificationChannel(MUSIC, words.getString(R.string.pb_channel_music), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
            NotificationChannel(ALERTS, words.getString(R.string.pb_channel_alerts), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(EXPORT, words.getString(R.string.pb_channel_export), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        ))

        const val MUSIC = "music"; const val ALERTS = "alerts"; const val EXPORT = "export"
        const val MUSIC_ID = 1; const val TAP_ID = 2; const val EXPORT_ID = 3; const val EXPORT_DONE_ID = 4
    }
}
