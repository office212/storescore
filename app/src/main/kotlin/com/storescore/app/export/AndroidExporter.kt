package com.storescore.app.export

import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.system.ErrnoException
import android.system.OsConstants
import com.storescore.app.R
import com.storescore.app.core.Library
import com.storescore.app.data.isHebrew
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.play.EngineParts
import com.storescore.engine.session.CertificateContent
import java.io.OutputStream
import java.time.LocalDate

class RealExporter(
    context: Context,
    parts: EngineParts,
    bank: InstrumentBank,
    library: Library,
    /** Brings a foreground service up for the time of the job. */
    carry: () -> Unit,
    folder: OutputFolder = outputFolder(context),
    /** Android draws PDFs only on a device; tests on a computer put something else here. */
    writePdf: (CertificatePages, OutputStream) -> Unit = CertificatePages::writePdf,
    today: () -> LocalDate = LocalDate::now,
) : FileExporter(AndroidExportHelp(context, library, writePdf), parts, bank, library, carry, folder, today)

private class AndroidExportHelp(private val context: Context, private val library: Library, private val writePdf: (CertificatePages, OutputStream) -> Unit) : ExportHelp {
    private val lock by lazy { context.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StoreScore:export").apply { setReferenceCounted(false) } }
    private val words get() = AppLanguage.wrap(context, library.data.value.settings.language)

    override val hebrew get() = words.isHebrew
    override fun firstHour(name: String) = words.getString(R.string.pb_export_first_hour, name)
    override fun part(name: String, part: Int, of: Int) = words.getString(R.string.pb_export_part, name, part, of)
    /** Not so low that Android parks the thread on a slow core. */
    private val thread = ExportThread { Process.setThreadPriority(5) }
    override fun inTurn(job: suspend () -> Unit) = thread.run(job)
    override fun stayAwake() = lock.acquire(WAKE_MS)
    override fun mayRest() { if (lock.isHeld) lock.release() }
    override fun isFullDisk(e: Throwable) = (e is ErrnoException && e.errno == OsConstants.ENOSPC) || e.message?.contains("ENOSPC") == true
    override fun certificate(content: CertificateContent, hebrew: Boolean, cover: CoverKey?, out: OutputStream) = writePdf(CertificateDesign.pages(context, content, hebrew, cover), out)

    private companion object { const val WAKE_MS = 120_000L }
}
