package com.storescore.app.playback

import android.media.AudioTrack
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAudioTrack

/** Robolectric's own stand-in knows bytes only; ours takes 16-bit samples, a few times faster than real time. */
@Implements(AudioTrack::class)
class SpeakerShadow : ShadowAudioTrack() {
    @Volatile private var frames = 0

    @Implementation fun native_write_short(data: ShortArray, offset: Int, size: Int, format: Int, blocking: Boolean): Int {
        Thread.sleep(10)
        heard(data, offset, size)
        frames += size / 2
        return size
    }

    @Implementation override fun getPlaybackHeadPosition(): Int = frames

    companion object { @Volatile var heard: (ShortArray, Int, Int) -> Unit = { _, _, _ -> } }
}
