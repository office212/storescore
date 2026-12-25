package com.storescore.engine.tools

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.compose.notes
import com.storescore.engine.export.ExportFormat
import com.storescore.engine.export.FileSink
import com.storescore.engine.export.PieceExporter
import com.storescore.engine.export.WavWriter
import com.storescore.engine.master.LoudnessMeter
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.Mastering
import com.storescore.engine.master.TruePeakMeter
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MusicRecipe
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.OfflineRender
import com.storescore.engine.recipe.EnsembleRenderers
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.WeightedStyle
import com.storescore.engine.share.CatalogFiles
import com.storescore.engine.share.Link
import com.storescore.engine.share.Shared
import com.storescore.engine.share.feed
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import java.io.File
import java.io.RandomAccessFile
import kotlin.system.exitProcess

/** The finished sound of a piece, exactly as the app plays it from the start. */
fun mastered(piece: Piece): AudioSource =
    Mastering(EnsembleRenderers(SynthRendererFactory).create(piece, piece.request.mixer), MasterConfig(totalFrames = piece.totalFrames))

/** Developer tool: list styles, render pieces, measure them. Not reachable from the app. */
fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "list" -> Styles.search(args.drop(1).joinToString(" ")).take(60).forEach { println("${it.id}\t${it.name.en}\t${it.name.he}") }
        "render" -> {
            if (args.size < 5) usage()
            val style = Styles.get(args[1])
            render(ProceduralComposer.compose(style, PieceRequest(style.id, args[2].toLong(), args[3].toInt())), style.name.en, File(args[4]))
        }
        // Every note as text, to compare two builds of the composer.
        "notes" -> { if (args.size < 4) usage(); println(notes(ProceduralComposer.compose(Styles.get(args[1]), PieceRequest(args[1], args[2].toLong(), args[3].toInt())))) }
        // The very file that an export writes; web/test compares the browser's with it.
        "file" -> {
            if (args.size < 5) usage()
            val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, object : PresetSource { override fun styles(presetId: String) = emptyList<WeightedStyle>(); override val fallbackStyleId = Styles.all.first().id })
            RandomAccessFile(File(args[4]).absoluteFile.apply { parentFile.mkdirs(); delete() }, "rw").use { f ->
                val wav = WavWriter(FileSink(f)); OfflineRender(parts).piece(PieceRequest(args[1], args[2].toLong(), args[3].toInt()), "x", -1.3).writeTo(wav) { true }; wav.finish()
            }
        }
        // What the app shows for a recipe, and one of those proposals as sound.
        "propose" -> {
            if (args.size < 5) usage()
            val feed = recipes.feed(recipe(args[1], args[2]), args[3].toLong())
            for (i in 0 until args[4].toInt()) feed.at(i).let { println("$i  ${it.title.en} / ${it.title.he}\n   ${it.character.en} / ${it.character.he}\n   ${it.bpm} bpm ${it.instruments}") }
        }
        "proposal" -> {
            if (args.size < 7) usage()
            val p = recipes.feed(recipe(args[1], args[2]), args[3].toLong(), args[5].toInt()).at(args[4].toInt())
            println(p.character.en)
            render(recipes.compose(p.request), recipes.name(p.request.recipe!!).en, File(args[6]))
        }
        // What a link opens, and if a file is named, the piece itself.
        "link" -> {
            if (args.size < 2) usage()
            val r = Link.read(args[1]); if (r.missed.isNotEmpty()) println("not understood: ${r.missed.joinToString()}")
            when (val s = r.shared) {
                null -> println("no music in this link")
                is Shared.Days -> s.week.days.forEach { (day, p) -> println("$day " + p.blocks.joinToString { b -> "${b.start} ${(b.content as? BlockContent.OfItem)?.item?.let { i -> (i as? PlayItem.Preset)?.presetId ?: (i as? PlayItem.Style)?.styleId }}" } + ", closes ${p.closesAt}") }
                is Shared.Music -> {
                    val p = recipes.feed(s).at(s.index)
                    println("${p.title.en} / ${p.title.he}\n${p.character.en}\n${Styles.get(p.request.styleId).name.en}, ${p.bpm} bpm, ${p.request.durationSec} s, ${p.instruments}\n${Link.PAGE}?${Link.of(s)}")
                    if (args.size > 2) render(recipes.compose(p.request), recipes.name(p.request.recipe!!).en, File(args[2]))
                }
            }
        }
        "catalog" -> { if (args.size < 2) usage(); CatalogFiles.all().forEach { (name, text) -> File(args[1], name).apply { absoluteFile.parentFile.mkdirs() }.writeText(text) } }
        else -> usage()
    }
}

private val recipes = Recipes(Styles, SynthBank, ProceduralComposer)

/** Instruments separated by commas; "-" for the style's own. */
private fun recipe(style: String, instruments: String) = MusicRecipe(Styles.get(style).id, if (instruments == "-") emptyList() else instruments.split(','))

private fun render(piece: Piece, from: String, file: File) {
    println("${piece.title.en} / ${piece.title.he}, ${from}")
    piece.parts.forEach { println("  ${it.role} ${it.instrumentId} ${it.gainDb} dB") }
    piece.sections.forEach { println("  %7.1f s  mvt %d  %-8s %5.1f bpm  energy %.2f".format(it.startFrame.toDouble() / SAMPLE_RATE, it.movement, it.label, it.bpm, it.energy)) }
    val out = file.absoluteFile.apply { parentFile.mkdirs() }
    val meter = LoudnessMeter(); val peak = TruePeakMeter()
    val source = mastered(piece)
    val metered = object : AudioSource {
        override fun render(out: FloatArray, offset: Int, frames: Int): Int =
            source.render(out, offset, frames).also { if (it > 0) { meter.process(out, offset, it); peak.process(out, offset, it) } }
    }
    val t = System.nanoTime()
    PieceExporter(if (out.extension == "mp3") ExportFormat.MP3 else ExportFormat.WAV).export(metered, piece.totalFrames, out)
    val sec = (System.nanoTime() - t) / 1e9
    println("%.2f LUFS, %.2f dBTP, %.0fx real time -> %s".format(meter.integrated, peak.dbtp, piece.request.durationSec / sec, out))
}

private fun usage(): Nothing {
    println("list <words> | render <styleId> <seed> <seconds> <file.wav|mp3> | notes <styleId> <seed> <seconds> | file <styleId> <seed> <seconds> <file.wav> | propose <styleId> <instruments|-> <feedSeed> <count> | link <address or query> [file] | proposal <styleId> <instruments|-> <feedSeed> <index> <seconds> <file>")
    exitProcess(2)
}
