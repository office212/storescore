package com.storescore.app.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.storescore.app.MainActivity
import com.storescore.app.R
import com.storescore.app.data.isHebrew
import com.storescore.app.reliability.Notices
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.renderCover
import com.storescore.app.ui.visual.woods
import com.storescore.engine.model.StyleCatalog
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import java.io.ByteArrayOutputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What to say about the music, the same in the notification, on the lock screen and in the widget. */
class TrackWords(context: Context, s: EngineState) {
    val hebrew = context.isHebrew
    private val source = s.sourceTitle?.get(hebrew).orEmpty()
    val title: String = s.now?.title?.get(hebrew) ?: source.ifEmpty { context.getString(R.string.app_name) }
    /** Program block or session name; while resting, the reason. */
    val subtitle: String = when (s.pause) {
        PauseCause.INTERRUPTED -> context.getString(R.string.pb_rest_call)
        PauseCause.OUTPUT_LOST -> context.getString(R.string.pb_rest_speaker)
        PauseCause.TAKEN_OVER -> context.getString(R.string.pb_rest_other_app)
        else -> s.now?.blockName?.takeIf { it.isNotBlank() && it != source }?.let { if (source.isEmpty()) it else "$it · $source" } ?: source
    }
    val next: String? = s.next?.let { n ->
        // A change of block is worth more than the name of a tune nobody knows yet.
        val block = n.blockName?.takeIf { it.isNotBlank() && it != s.now?.blockName }
        val time = n.startsAt?.takeIf { block != null }?.atZone(ZoneId.systemDefault())?.format(TIME)
        val name = block ?: n.title.get(hebrew)
        if (time != null) context.getString(R.string.pb_next_at, name, time) else context.getString(R.string.pb_next, name)
    }

    companion object { val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm") }
}

/** Covers as bitmaps for everything drawn by the system, made once per style. */
class Artwork(private val catalog: () -> StyleCatalog) {
    private val bitmaps = LruCache<String, Bitmap>(12)
    private val pngs = LruCache<String, ByteArray>(3)

    fun key(styleId: String) = CoverKey(catalog().find(styleId)?.category ?: StyleCategory.CAFE, styleId)
    fun bitmap(styleId: String, size: Int = SIZE): Bitmap = picture("$styleId/$size", key(styleId), size)
    /** For the widget; without a style, the app's own picture. [corner] is a share of the size. */
    @Synchronized fun rounded(styleId: String?, size: Int, corner: Float): Bitmap = bitmaps.get("$styleId/$size/$corner") ?: run {
        val source = picture("$styleId/$size", if (styleId != null) key(styleId) else CoverKey(StyleCategory.CAFE, "storescore"), size)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * corner, size * corner, paint)
        out.also { bitmaps.put("$styleId/$size/$corner", it) }
    }
    @Synchronized private fun picture(id: String, key: CoverKey, size: Int): Bitmap = bitmaps.get(id) ?: renderCover(key, size, size, size / 320f).asAndroidBitmap().also { bitmaps.put(id, it) }
    @Synchronized fun png(styleId: String): ByteArray = pngs.get(styleId) ?: ByteArrayOutputStream().also { bitmap(styleId).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray().also { pngs.put(styleId, it) }
    fun colour(styleId: String): Int = key(styleId).woods()[0].toArgb()

    private companion object { const val SIZE = 480 }
}

class MusicNotification(private val context: Context, private val art: Artwork) {
    @OptIn(UnstableApi::class)
    fun build(s: EngineState, session: MediaSession?): Notification {
        val words = TrackWords(context, s)
        val playing = s.status == EngineStatus.PLAYING || s.status == EngineStatus.PREPARING
        val styleId = s.now?.request?.styleId ?: s.next?.request?.styleId
        val b = NotificationCompat.Builder(context, Notices.MUSIC)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(words.title)
            .setContentText(words.subtitle)
            .setSubText(words.next)
            .setContentIntent(open(context))
            .setDeleteIntent(command(context, PlaybackService.STOP))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setShowWhen(false).setOnlyAlertOnce(true).setSilent(true).setOngoing(playing)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                if (playing) NotificationCompat.Action(R.drawable.pb_pause, context.getString(R.string.pb_pause), command(context, PlaybackService.PAUSE))
                else NotificationCompat.Action(R.drawable.pb_play, context.getString(R.string.pb_play), command(context, PlaybackService.RESUME)),
            )
            .addAction(R.drawable.pb_next, context.getString(R.string.pb_skip), command(context, PlaybackService.NEXT))
            .addAction(R.drawable.pb_stop, context.getString(R.string.pb_stop), command(context, PlaybackService.STOP))
        if (styleId != null) b.setLargeIcon(art.bitmap(styleId)).setColor(art.colour(styleId)) else b.setColor(context.getColor(R.color.pb_brand))
        if (session != null) b.setStyle(MediaStyleNotificationHelper.MediaStyle(session).setShowActionsInCompactView(0, 1))
        return b.build()
    }

    companion object {
        fun open(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_PLAYER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun command(context: Context, action: String): PendingIntent =
            PendingIntent.getForegroundService(context, action.hashCode(), PlaybackService.intent(context, action), PendingIntent.FLAG_IMMUTABLE)
    }
}
