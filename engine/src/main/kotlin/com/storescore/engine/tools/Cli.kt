package com.storescore.engine.tools

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.export.ExportFormat
import com.storescore.engine.export.PieceExporter
import com.storescore.engine.master.LoudnessMeter
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.Mastering
import com.storescore.engine.master.TruePeakMeter
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.synth.SynthRendererFactory
import java.io.File
import kotlin.system.exitProcess

/** The finished sound of a piece, exactly as the app plays it from the start. */
fun mastered(piece: Piece): AudioSource =
    Mastering(SynthRendererFactory.create(piece, piece.request.mixer), MasterConfig(totalFrames = piece.totalFrames))

/** Developer tool: list styles, render pieces, measure them. Not reachable from the app. */
fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "list" -> Styles.search(args.drop(1).joinToString(" ")).take(60).forEach { println("${it.id}\t${it.name.en}\t${it.name.he}") }
        "render" -> {
            if (args.size < 5) usage()
            val style = Styles.get(args[1])
            val piece = ProceduralComposer.compose(style, PieceRequest(style.id, args[2].toLong(), args[3].toInt()))
            println("${piece.title.en} / ${piece.title.he}, ${style.name.en}")
            piece.parts.forEach { println("  ${it.role} ${it.instrumentId} ${it.gainDb} dB") }
            piece.sections.forEach { println("  %7.1f s  mvt %d  %-8s %5.1f bpm  energy %.2f".format(it.startFrame.toDouble() / SAMPLE_RATE, it.movement, it.label, it.bpm, it.energy)) }
            val out = File(args[4]).absoluteFile.apply { parentFile.mkdirs() }
            val meter = LoudnessMeter(); val peak = TruePeakMeter()
            val source = mastered(piece)
            val metered = object : AudioSource {
                override fun render(out: FloatArray, offset: Int, frames: Int): Int =
                    source.render(out, offset, frames).also { if (it > 0) { meter.process(out, offset, it); peak.process(out, offset, it) } }
            }
            val t = System.nanoTime()
            PieceExporter(if (out.extension == "mp3") ExportFormat.MP3 else ExportFormat.WAV).export(metered, piece.totalFrames, out)
            val sec = (System.nanoTime() - t) / 1e9
            println("%.2f LUFS, %.2f dBTP, %.0fx real time -> %s".format(meter.integrated, peak.dbtp, args[3].toInt() / sec, out))
        }
        else -> usage()
    }
}

private fun usage(): Nothing { println("list <words> | render <styleId> <seed> <seconds> <file.wav|mp3>"); exitProcess(2) }
