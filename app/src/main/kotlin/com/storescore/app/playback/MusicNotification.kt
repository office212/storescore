package com.storescore.app.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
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
import com.storescore.app.ui.theme.world
import com.storescore.app.ui.visual.CoverKey
import com.storescore.app.ui.visual.LightPainter
import com.storescore.app.ui.visual.renderCover
import com.storescore.app.ui.visual.wall
import com.storescore.engine.model.StyleCatalog
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.play.shouldPlay
import java.io.ByteArrayOutputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What to say about the music, the same in the notification, on the lock screen and in the widget. */
class TrackWords(context: Context, s: EngineState) {
    val hebrew = context.isHebrew
    private val source = s.sourceTitle?.get(hebrew).orEmpty()
    val title: String = s.now?.title?.get(hebrew) ?: source.ifEmpty { context.getString(R.string.app_name) }
    /** Program block or session name; while nothing sounds, the reason. */
    val subtitle: String = if (s.status == EngineStatus.ERROR) context.getString(R.string.pb_retry) else when (s.pause) {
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
class Artwork(private val hebrew: () -> Boolean = { false }, private val catalog: () -> StyleCatalog) {
    private val bitmaps = LruCache<String, Bitmap>(12)
    private val pngs = LruCache<String, ByteArray>(3)

    fun key(styleId: String) = CoverKey(catalog().find(styleId)?.category ?: StyleCategory.CAFE, styleId)
    fun bitmap(styleId: String, size: Int = SIZE): Bitmap = picture("$styleId/$size/${hebrew()}", key(styleId), size)
    /** For the widget; without a style, the app's own picture. [corner] is a share of the size. */
    @Synchronized fun rounded(styleId: String?, size: Int, corner: Float): Bitmap = bitmaps.get("$styleId/$size/$corner/${hebrew()}") ?: run {
        val source = picture("$styleId/$size/${hebrew()}", if (styleId != null) key(styleId) else CoverKey(StyleCategory.CAFE, "storescore"), size)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * corner, size * corner, paint)
        out.also { bitmaps.put("$styleId/$size/$corner/${hebrew()}", it) }
    }
    /**
     * The whole widget as one wall with light on it. Words stand at the reading start, or at the foot when [tall]; there the wall stays dark enough for them.
     * Without a style it shows the light the shop starts with.
     */
    @Synchronized fun scene(styleId: String?, width: Int, height: Int, corner: Float, rtl: Boolean, hebrew: Boolean, tall: Boolean): Bitmap {
        val id = "$styleId/$width/$height/$rtl/$hebrew/$tall"
        bitmaps.get(id)?.let { return it }
        val key = if (styleId != null) key(styleId) else CoverKey(StyleCategory.CAFE, "storescore")
        val w = width; val h = height
        val source = LightPainter().paint(key.wall(w, h, rtl, hebrew), w, h)
        val shade = key.category.world.night.shade.toArgb() and 0xFFFFFF
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888); val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(android.graphics.Matrix().apply { setScale(width / w.toFloat(), height / h.toFloat()) }) }
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
        val steps = intArrayOf(shade or (0xF0 shl 24), shade or (0xD8 shl 24), shade)
        paint.shader = if (tall) LinearGradient(0f, height.toFloat(), 0f, 0f, steps, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        else LinearGradient(if (rtl) width.toFloat() else 0f, 0f, if (rtl) 0f else width.toFloat(), 0f, intArrayOf(steps[0], steps[0], steps[2]), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
        return out.also { bitmaps.put(id, it) }
    }
    @Synchronized private fun picture(id: String, key: CoverKey, size: Int): Bitmap = bitmaps.get(id) ?: paint(key, size).also { bitmaps.put(id, it) }
    @Synchronized fun png(styleId: String): ByteArray = pngs.get("$styleId/${hebrew()}") ?: ByteArrayOutputStream().also { bitmap(styleId).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray().also { pngs.put("$styleId/${hebrew()}", it) }
    fun colour(styleId: String): Int = key(styleId).category.world.night.shade.toArgb()

    /** Soft light loses nothing by being painted smaller and stretched, and a weak phone is done in half the time. */
    private fun paint(key: CoverKey, size: Int): Bitmap = renderCover(key, minOf(size, 300), minOf(size, 300), hebrew()).asAndroidBitmap().let { if (size <= 300) it else Bitmap.createScaledBitmap(it, size, size, true) }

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
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            // Between two tries too: "clear all" would otherwise count as "stop".
            .setShowWhen(false).setOnlyAlertOnce(true).setSilent(true).setOngoing(s.status.shouldPlay)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                if (playing) NotificationCompat.Action(R.drawable.pb_pause, context.getString(R.string.pb_pause), command(context, PlaybackService.PAUSE))
                else NotificationCompat.Action(R.drawable.pb_play, context.getString(R.string.pb_play), command(context, PlaybackService.RESUME)),
            )
        // Between two tries nothing plays that could be skipped. And whoever tidies up, which newer phones allow for such a notification, does not mean "stop trying".
        if (s.status != EngineStatus.ERROR) b.setDeleteIntent(command(context, PlaybackService.STOP)).addAction(R.drawable.pb_next, context.getString(R.string.pb_skip), command(context, PlaybackService.NEXT))
        b.addAction(R.drawable.pb_stop, context.getString(R.string.pb_stop), command(context, PlaybackService.STOP))
        if (styleId != null) b.setLargeIcon(art.bitmap(styleId)).setColor(art.colour(styleId)) else b.setColor(context.getColor(R.color.pb_brand))
        // Android takes the card of a player that has not played for ten minutes off the lock screen. An ordinary notification stays, with its text and its buttons.
        if (session != null && s.status != EngineStatus.ERROR) b.setStyle(MediaStyleNotificationHelper.MediaStyle(session).setShowActionsInCompactView(0, 1))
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
