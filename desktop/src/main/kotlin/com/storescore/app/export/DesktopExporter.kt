package com.storescore.app.export

import com.storescore.app.R
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.Library
import com.storescore.app.platform.Words
import com.storescore.app.platform.isHebrew
import com.storescore.app.system.Computer
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.play.EngineParts
import com.storescore.engine.session.CertificateContent
import java.time.LocalDate
import java.util.Locale

/** The language of the program: the one chosen in it, or that of the computer. */
fun LanguageChoice.locale(): Locale = when (this) { LanguageChoice.SYSTEM -> Locale.getDefault(); LanguageChoice.ENGLISH -> Locale.ENGLISH; LanguageChoice.HEBREW -> Locale.forLanguageTag("he") }

fun desktopExporter(parts: EngineParts, bank: InstrumentBank, library: Library, folder: OutputFolder = DesktopFolder(Computer.musicDir), stayAwake: (Boolean) -> Unit = {}, today: () -> LocalDate = LocalDate::now) =
    FileExporter(DesktopExportHelp(library, stayAwake), parts, bank, library, {}, folder, today)

private class DesktopExportHelp(private val library: Library, private val awake: (Boolean) -> Unit) : ExportHelp {
    private val locale get() = library.data.value.settings.language.locale()
    override val hebrew get() = locale.isHebrew
    override fun firstHour(name: String) = Words.text(locale, R.string.pb_export_first_hour, name)
    override fun part(name: String, part: Int, of: Int) = Words.text(locale, R.string.pb_export_part, name, part, of)
    private val thread = ExportThread { Thread.currentThread().priority = Thread.NORM_PRIORITY - 2 }
    override fun inTurn(job: suspend () -> Unit) = thread.run(job)
    override fun stayAwake() = awake(true)
    override fun mayRest() = awake(false)
    /** Windows, macOS and Linux each say it in their own words, and Java only passes the words on. The folder itself is a better witness. */
    override fun isFullDisk(e: Throwable) = e is java.io.IOException && (e.message?.contains("No space left") == true || Computer.musicDir.let { it.isDirectory && it.usableSpace < 1_000_000 })
    override fun certificate(content: CertificateContent, hebrew: Boolean, cover: CoverKey?, out: java.io.OutputStream) = certificatePages(content, hebrew, cover).writePdf(out)
}
