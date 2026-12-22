package com.storescore.app.playback

import android.content.res.AssetManager
import com.storescore.engine.synth.PackSource
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** The recorded instruments, mapped straight out of the installed app. They are stored uncompressed (see noCompress), so only the notes that are played are ever read. */
class AssetPacks(private val assets: AssetManager) : PackSource {
    override fun open(name: String): ByteBuffer? = try {
        assets.openFd("$name.ssp").use { fd -> fd.createInputStream().use { it.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength) } }
    } catch (_: IOException) { null }
}
