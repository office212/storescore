package com.storescore.app.playback

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus

/** Shows the hub to the system: lock screen, Bluetooth buttons, watches, cars. There is a current track, perhaps a next one, and no seeking. */
@OptIn(UnstableApi::class)
class HubPlayer(private val context: () -> Context, private val hub: PlaybackHub, private val art: Artwork) : SimpleBasePlayer(Looper.getMainLooper()) {

    fun refresh() = invalidateState()

    override fun getState(): State {
        val s = hub.state.value
        val b = State.Builder().setAvailableCommands(COMMANDS).setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build())
        val now = s.now
        val active = s.status == EngineStatus.PLAYING || s.status == EngineStatus.PREPARING || s.status == EngineStatus.PAUSED
        b.setPlayWhenReady(s.status == EngineStatus.PLAYING || s.status == EngineStatus.PREPARING, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        if (!active) return b.setPlaybackState(Player.STATE_IDLE).build()
        val words = TrackWords(context(), s)
        val items = ArrayList<MediaItemData>()
        items += item("now-${now?.request?.seed}", words.title, words.subtitle, now?.durationMs, now?.request?.styleId ?: s.next?.request?.styleId)
        s.next?.let { items += item("next-${it.request.seed}", it.title.get(words.hebrew), it.blockName ?: "", null, null) }
        b.setPlaylist(items).setCurrentMediaItemIndex(0)
        b.setPlaybackState(if (s.status == EngineStatus.PREPARING) Player.STATE_BUFFERING else Player.STATE_READY)
        val at = now?.positionMs ?: 0
        b.setContentPositionMs(if (s.status == EngineStatus.PLAYING) PositionSupplier.getExtrapolating(at, 1f) else PositionSupplier.getConstant(at))
        return b.build()
    }

    private fun item(id: String, title: String, subtitle: String, durationMs: Long?, styleId: String?): MediaItemData {
        val meta = MediaMetadata.Builder().setTitle(title).setArtist(subtitle).setAlbumTitle("StoreScore")
        styleId?.let { meta.setArtworkData(art.png(it), MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        return MediaItemData.Builder(id).setMediaItem(MediaItem.Builder().setMediaId(id).build()).setMediaMetadata(meta.build())
            .setDurationUs(if (durationMs == null) C.TIME_UNSET else durationMs * 1000).setIsSeekable(false).build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> { if (playWhenReady) hub.resume() else hub.pause(); return Futures.immediateVoidFuture() }
    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()
    override fun handleStop(): ListenableFuture<*> { hub.stop(); return Futures.immediateVoidFuture() }
    /** The only commands allowed that arrive here are the two kinds of "next". */
    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> { hub.next(); return Futures.immediateVoidFuture() }
    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private companion object {
        val COMMANDS: Player.Commands = Player.Commands.Builder().addAll(
            COMMAND_PLAY_PAUSE, COMMAND_STOP, COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            COMMAND_GET_CURRENT_MEDIA_ITEM, COMMAND_GET_METADATA, COMMAND_GET_TIMELINE, COMMAND_GET_AUDIO_ATTRIBUTES, COMMAND_PREPARE, COMMAND_RELEASE,
        ).build()
    }
}
