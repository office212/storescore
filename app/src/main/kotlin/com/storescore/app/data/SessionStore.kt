package com.storescore.app.data

import com.storescore.app.platform.logError
import com.storescore.engine.session.SessionCodec
import java.io.File

/** What is needed to go on after the process is gone. Written every few seconds while music plays. */
class SessionStore(file: File) {
    private val store = SafeFile(file)
    private var writtenDurably = 0L

    @Synchronized fun read(): StoredSession? = store.read { SessionCodec.decode(StoredSession.serializer(), it) }

    /** Position updates are flushed to the flash chip once a minute only; it would wear out for nothing otherwise. */
    @Synchronized fun write(s: StoredSession, durable: Boolean) {
        val now = System.nanoTime()
        val sync = durable || now - writtenDurably > 60_000_000_000L
        if (sync) writtenDurably = now
        try { store.write(SessionCodec.encode(StoredSession.serializer(), s), sync) } catch (e: Exception) { logError("session not saved", e) }
    }
}
