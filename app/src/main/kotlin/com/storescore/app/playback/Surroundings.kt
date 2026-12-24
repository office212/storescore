package com.storescore.app.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import com.storescore.engine.session.AudioEvent

/** Focus, calls, and speakers coming and going. Everything runs on [control]. */
class Surroundings(
    private val context: Context,
    private val control: Handler,
    private val route: () -> AudioDeviceInfo?,
    /** False: rest instead of playing quietly while another app speaks. */
    private val mayDuck: () -> Boolean,
    private val onEvent: (AudioEvent) -> Unit,
    private val onOutputReturned: () -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var hasFocus = false
    /** A call or another app has the sound for a moment, and nobody has given it back yet. */
    private var interrupted = false
    private var waiting = false
    private var watching = false
    private var lost: Speaker? = null

    /** Identifies a speaker as well as Android lets an app: the same type and name. */
    internal data class Speaker(val type: Int, val name: String) {
        constructor(d: AudioDeviceInfo) : this(d.type, d.productName?.toString().orEmpty())
    }

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioOutput.MUSIC)
        // We lower the music ourselves, with ramps that do not draw attention.
        .setWillPauseWhenDucked(true)
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> { hasFocus = true; interrupted = false; waiting = false; onEvent(AudioEvent.REGAINED) }
                AudioManager.AUDIOFOCUS_LOSS -> { hasFocus = false; waiting = false; onEvent(AudioEvent.TAKEN_OVER) }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { interrupted = true; onEvent(AudioEvent.INTERRUPT) }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onEvent(if (mayDuck()) AudioEvent.DUCK else AudioEvent.INTERRUPT)
            }
        }, control).build()

    /**
     * Call when music starts. During a phone call the system refuses or delays; the music then rests and comes back like after any call.
     * Returns false when the system said a plain no, in which case trying again a little later is right.
     */
    fun begin(): Boolean {
        watch(true)
        if (hasFocus && !interrupted || waiting) return true
        interrupted = false
        when (audio.requestAudioFocus(request)) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> hasFocus = true
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> { waiting = true; onEvent(AudioEvent.INTERRUPT) }
            else -> { onEvent(AudioEvent.INTERRUPT); return false }
        }
        return true
    }

    fun end() {
        watch(false)
        lost = null
        if (hasFocus || waiting) audio.abandonAudioFocusRequest(request)
        hasFocus = false; waiting = false; interrupted = false
    }

    /** For a speaker to come back, without music that needs the focus. */
    fun awaitSpeaker() = watch(true)

    /** Whether the music would come out of something else than the phone itself. */
    val hasSpeaker: Boolean get() = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any(::isExternal)

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            lost = route()?.takeIf(::isExternal)?.let(::Speaker)
            onEvent(AudioEvent.OUTPUT_LOST)
        }
    }

    private val devices = object : AudioDeviceCallback() {
        private var first = true
        override fun onAudioDevicesAdded(added: Array<AudioDeviceInfo>) {
            // The first call lists what is there already.
            if (first) { first = false; return }
            if (added.any { it.isSink && isExternal(it) && returns(Speaker(it), lost) }) onOutputReturned()
        }
    }

    private fun watch(on: Boolean) {
        if (on == watching) return
        watching = on
        if (on) {
            context.registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), null, control)
            audio.registerAudioDeviceCallback(devices, control)
        } else {
            context.unregisterReceiver(noisy)
            audio.unregisterAudioDeviceCallback(devices)
        }
    }

    internal companion object {
        /** An unknown lost speaker may be any; a known one has to be the same, so that somebody's headphones do not start the shop's music. */
        fun returns(added: Speaker, lost: Speaker?) = lost == null || added == lost

        fun isExternal(d: AudioDeviceInfo) = d.type !in BUILT_IN
        private val BUILT_IN = setOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, AudioDeviceInfo.TYPE_BUILTIN_MIC, AudioDeviceInfo.TYPE_TELEPHONY,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE, AudioDeviceInfo.TYPE_REMOTE_SUBMIX,
        )
    }
}
