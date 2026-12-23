package com.storescore.web.player

import com.storescore.engine.export.AudioEncoder
import com.storescore.engine.export.ByteSink
import com.storescore.engine.export.Id3Tag
import com.storescore.engine.export.Mp3Encoder
import com.storescore.engine.export.WavWriter
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.OfflineRender
import com.storescore.engine.session.SessionSource
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** Collects small writes; the encoders write a few hundred bytes at a time. */
private class FileSink : ByteSink {
    private val buf = ByteArray(1 shl 16); private var n = 0; private var at = 0L
    override val canPatch get() = true
    override fun write(data: ByteArray, offset: Int, length: Int) {
        var o = offset; val end = offset + length
        while (o < end) { val m = minOf(end - o, buf.size - n); data.copyInto(buf, n, o, o + m); n += m; o += m; if (n == buf.size) flush() }
    }
    override fun patch(position: Long, data: ByteArray) { flush(); writeFile(position, data, 0, data.size) }
    fun flush() { if (n > 0) writeFile(at, buf, 0, n); at += n; n = 0 }
}

/** Runs in a worker of its own, so that the music goes on. */
fun toFile(scope: CoroutineScope, parts: EngineParts, a: Ask.ToFile) {
    fun say(t: Tell) = tell(Wire.encodeToString(Tell.serializer(), t))
    fileOpen(a.name) {
        scope.launch {
            try {
                val render = OfflineRender(parts); val ceiling = if (a.mp3) -1.5 else -1.0
                val piece = a.piece; val source = a.source
                val session = when {
                    piece != null -> render.piece(piece, a.title, ceiling)
                    source is SessionSource.OfPlaylist -> render.playlist(source.playlist, ceiling, 3600)
                    source is SessionSource.Day -> render.day(source.program, LocalDate.parse(a.date!!), ZoneId.systemDefault(), ceiling)
                    else -> null
                } ?: throw IllegalArgumentException("nothing to write")
                val sink = FileSink(); val encoder: AudioEncoder = if (a.mp3) Mp3Encoder(sink, 192, tag = Id3Tag(a.title)) else WavWriter(sink)
                var done = 0L; var said = 0L
                while (true) {
                    while (true) { val d = Fetching.missing() ?: break; d.done.await() }
                    Fetching.step()
                    val n = session.writeTo(encoder, 4410) { true }; done += n
                    if (done - said > 44100) { said = done; say(Tell.Progress((done.toFloat() / session.expectedFrames).coerceAtMost(1f))); breath() }
                    if (n < 4410) break
                }
                encoder.finish(); sink.flush()
                fileClose(a.name, if (a.mp3) "audio/mpeg" else "audio/wav")
            } catch (t: Throwable) { warn(t.stackTraceToString()); say(Tell.Problem("file: ${t.message}", true)) }
        }
    }
}
