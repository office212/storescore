package com.storescore.app.data

import android.content.Context
import android.util.Log
import com.storescore.engine.model.L10n
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.session.SessionSnapshot
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class StoredSession(val snapshot: SessionSnapshot, val title: L10n? = null)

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
        try { store.write(SessionCodec.encode(StoredSession.serializer(), s), sync) } catch (e: Exception) { Log.e("StoreScore", "session not saved", e) }
    }
}

/**
 * Everything lives in device-protected storage: a phone that restarts at night can then play in the morning before anybody has unlocked it.
 * That storage is encrypted too, only not with the owner's PIN, and it holds no secrets.
 */
object Storage {
    fun dir(context: Context): File = context.createDeviceProtectedStorageContext().filesDir
}
