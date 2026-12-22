package com.storescore.app.export

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.storescore.app.R
import com.storescore.app.core.ExportState
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.di.app
import com.storescore.app.playback.MusicNotification
import com.storescore.app.reliability.Notices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Lets a long export finish while the phone is used for something else, and shows how far it is. The work is done by [RealExporter]. */
class ExportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val exporter get() = app.graph.exporter
    private lateinit var words: Context

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        words = AppLanguage.wrap(this, app.library.data.value.settings.language)
        Notices.channels(words)
        if (intent?.action == CANCEL) exporter.cancel()
        // Android 15 has a type made for this; before that, "data sync" is the closest.
        val type = when { Build.VERSION.SDK_INT >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING; Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC; else -> 0 }
        // Not through ServiceCompat: it does not know the newest type and quietly turns it into none, which Android then refuses.
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(Notices.EXPORT_ID, progress(0f), type) else startForeground(Notices.EXPORT_ID, progress(0f)) } catch (e: IllegalStateException) { Log.w("StoreScore", "export without foreground", e); stopSelf(); return START_NOT_STICKY }
        scope.launch {
            var shown = -1
            exporter.state.collect { s ->
                if (s is ExportState.Running) { val p = (s.progress * 100).toInt(); if (p != shown) { shown = p; post(Notices.EXPORT_ID, progress(s.progress)) } }
                else { if (s !is ExportState.Idle) post(Notices.EXPORT_DONE_ID, result(s)); ServiceCompat.stopForeground(this@ExportService, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf() }
            }
        }
        return START_NOT_STICKY
    }

    /** Six hours a day is what Android 15 allows. Better no file than half of one. */
    override fun onTimeout(startId: Int, fgsType: Int) { exporter.cancel(); stopSelf() }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    @SuppressLint("MissingPermission") // dropped silently without it
    private fun post(id: Int, n: Notification) = NotificationManagerCompat.from(this).notify(id, n)

    private fun base() = NotificationCompat.Builder(words, Notices.EXPORT).setSmallIcon(R.drawable.ic_notification).setColor(getColor(R.color.pb_brand)).setContentIntent(MusicNotification.open(this)).setSilent(true)

    private fun progress(p: Float) = base().setContentTitle(words.getString(R.string.pb_export_running)).setProgress(100, (p * 100).toInt(), p == 0f).setOngoing(true)
        .addAction(R.drawable.pb_stop, words.getString(R.string.pb_export_cancel), android.app.PendingIntent.getService(this, 1, Intent(this, ExportService::class.java).setAction(CANCEL), android.app.PendingIntent.FLAG_IMMUTABLE))
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).build()

    private fun result(s: ExportState) = base().setAutoCancel(true).setContentTitle(words.getString(if (s is ExportState.Done) R.string.pb_export_done else R.string.pb_export_failed))
        .setContentText((s as? ExportState.Done)?.files?.firstOrNull()?.name ?: words.getString(if ((s as? ExportState.Failed)?.noSpace == true) R.string.pb_export_no_space else R.string.pb_export_failed_text)).build()

    companion object {
        private const val CANCEL = "cancel"
        fun carry(context: Context) {
            // Exports begin in the app, where this is always allowed. If not, the export still runs, only without protection.
            try { ContextCompat.startForegroundService(context, Intent(context, ExportService::class.java)) } catch (e: IllegalStateException) { Log.w("StoreScore", "export service refused", e) }
        }
    }
}
