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
import com.google.common.util.concurrent.SettableFuture
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.shouldPlay

/** Shows the hub to the system: lock screen, Bluetooth buttons, watches, cars. There is a current track, in which one can go to another place, and perhaps a next one. */
@OptIn(UnstableApi::class)
class HubPlayer(private val context: () -> Context, private val hub: PlaybackHub, private val art: Artwork) : SimpleBasePlayer(Looper.getMainLooper()) {

    fun refresh() = invalidateState()

    override fun getState(): State {
        val s = hub.state.value
        val now = s.now
        // Between two tries the music is still meant to play. A player that rests for ten minutes costs the service its place in the foreground on newer
        // versions of Android 16 and on 17 (known from Android's source), and then nothing would try again.
        val wanted = s.status.shouldPlay; val active = wanted || s.status == EngineStatus.PAUSED
        val b = State.Builder().setAvailableCommands(if (active && now != null) WITH_PLACE else COMMANDS).setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build())
        b.setPlayWhenReady(wanted, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        if (!active) return b.setPlaybackState(Player.STATE_IDLE).build()
        val words = TrackWords(context(), s)
        val items = ArrayList<MediaItemData>()
        items += item("now-${now?.request?.seed}", words.title, words.subtitle, now?.durationMs, now?.request?.styleId ?: s.next?.request?.styleId)
        s.next?.let { items += item("next-${it.request.seed}", it.title.get(words.hebrew), it.blockName ?: "", null, null) }
        b.setPlaylist(items).setCurrentMediaItemIndex(0)
        b.setPlaybackState(if (wanted && s.status != EngineStatus.PLAYING) Player.STATE_BUFFERING else Player.STATE_READY)
        val at = now?.positionMs ?: 0
        b.setContentPositionMs(if (s.status == EngineStatus.PLAYING) PositionSupplier.getExtrapolating(at, 1f) else PositionSupplier.getConstant(at))
        return b.build()
    }

    /** Only the track that is heard has a length, and only in that one can the place be moved. */
    private fun item(id: String, title: String, subtitle: String, durationMs: Long?, styleId: String?): MediaItemData {
        val meta = MediaMetadata.Builder().setTitle(title).setArtist(subtitle).setAlbumTitle("StoreScore")
        styleId?.let { meta.setArtworkData(art.png(it), MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        return MediaItemData.Builder(id).setMediaItem(MediaItem.Builder().setMediaId(id).build()).setMediaMetadata(meta.build())
            .setDurationUs(if (durationMs == null) C.TIME_UNSET else durationMs * 1000).setIsSeekable(durationMs != null).build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> { if (playWhenReady) hub.resume() else hub.pause(); return Futures.immediateVoidFuture() }
    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()
    override fun handleStop(): ListenableFuture<*> { hub.stop(); return Futures.immediateVoidFuture() }
    /**
     * Only the command tells "next" from "there": where no next track is known, "next" comes without an index. The system names a place but no piece, so it is
     * taken for the one that is heard now.
     */
    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val now = hub.state.value.now
        if (seekCommand != Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) hub.next()
        else if (now != null && positionMs != C.TIME_UNSET) {
            hub.seek(now.request, positionMs)
            // Until the hub has come to it, its state tells the old place, and the bar would jump back there. As long as this is open, Media3 shows the new one.
            return SettableFuture.create<Unit>().also { done -> hub.afterCommands { done.set(Unit) } }
        }
        return Futures.immediateVoidFuture()
    }

    /** Media3 would call that moment "loading", although the music goes on. */
    override fun getPlaceholderState(suggestedPlaceholderState: State): State =
        if (suggestedPlaceholderState.playbackState == Player.STATE_BUFFERING && playbackState == Player.STATE_READY) suggestedPlaceholderState.buildUpon().setPlaybackState(Player.STATE_READY).build()
        else suggestedPlaceholderState

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private companion object {
        val COMMANDS: Player.Commands = Player.Commands.Builder().addAll(
            COMMAND_PLAY_PAUSE, COMMAND_STOP, COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            COMMAND_GET_CURRENT_MEDIA_ITEM, COMMAND_GET_METADATA, COMMAND_GET_TIMELINE, COMMAND_GET_AUDIO_ATTRIBUTES, COMMAND_PREPARE, COMMAND_RELEASE,
        ).build()
        /** Without steps back and forward: a held key in a car would make the music anew several times a second. */
        val WITH_PLACE: Player.Commands = COMMANDS.buildUpon().add(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM).build()
    }
}
