package com.storescore.engine.play

import com.storescore.engine.catalog.Styles
import com.storescore.engine.master.TestSource
import com.storescore.engine.model.*
import com.storescore.engine.session.JLM
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.WeightedStyle
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

val STYLES = Styles.all.take(5).map { it.id }

object FakePresets : PresetSource {
    override fun styles(presetId: String) = STYLES.map { WeightedStyle(it) }
    override val fallbackStyleId = STYLES[0]
}

class FakePiece(override val request: PieceRequest) : Piece {
    override val title = L10n("T${request.seed}", "ט${request.seed}")
    override val totalFrames = request.durationSec.toLong() * SAMPLE_RATE
    override val parts = listOf(PartSpec(Role.LEAD, Core.OUD, 0f, 0f, 0f), PartSpec(Role.BASS, Core.UPRIGHT_BASS, 0f, 0f, 0f))
    override val space = 0f
    override val sections = List(maxOf(1, request.durationSec / 15)) {
        SectionInfo(it, it * 15L * SAMPLE_RATE, minOf(totalFrames, (it + 1) * 15L * SAMPLE_RATE), 0, if (it == 0) "Intro" else "A", 90f, if (it < 2) 0.3f else 0.8f, 60)
    }
    override fun events(index: Int) = emptyList<NoteEvent>()
}

class FakeEngine(var broken: (PieceRequest) -> Boolean = { false }) {
    val composed = ArrayList<PieceRequest>()
    val rendered = ArrayList<Triple<PieceRequest, MixerState, Long>>()
    var renderFails: (Piece, Long) -> Boolean = { _, _ -> false }

    /** A tone whose pitch tells the seed, with a three second ring-out. The melody part's volume is its level. */
    val parts = EngineParts(
        Styles,
        object : Composer {
            override fun compose(style: StyleSpec, request: PieceRequest): Piece {
                if (broken(request)) error("cannot compose $request")
                synchronized(composed) { composed += request }
                return FakePiece(request)
            }
        },
        object : ScoreRendererFactory {
            override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource {
                synchronized(rendered) { rendered += Triple(piece.request, mixer, startFrame) }
                val f = freq(piece.request.seed); val g = 0.2f * mixer.gain(Role.LEAD)
                val ring = piece.totalFrames - 3L * SAMPLE_RATE
                return TestSource(piece.totalFrames, startFrame) { o, off, n, p ->
                    if (renderFails(piece, p)) error("cannot render at $p")
                    for (i in 0 until n) {
                        val t = p + i
                        val env = if (t < ring) 1f else exp(-(t - ring) / (0.35f * SAMPLE_RATE))
                        val v = (g * env * sin(2 * PI * f * t / SAMPLE_RATE)).toFloat()
                        o[2 * (off + i)] = v; o[2 * (off + i) + 1] = v
                    }
                }
            }
        },
        FakePresets,
    )
    fun freq(seed: Long) = 200.0 + Math.floorMod(seed, 40L) * 20
}

/** The engine with simulated time: nothing runs unless [run] advances the clock. */
class Sim(start: Instant, val fake: FakeEngine = FakeEngine(), val latency: Long = 0, patient: Boolean = false) {
    var now: Instant = start
    var steady = 1_000_000L
    var zone = JLM
    /** Seconds of rendering allowed per simulated second. */
    var speed = Double.MAX_VALUE
    var fed = 0L
    val problems = ArrayList<Throwable>()
    /** Whether the owner lets the music be made anew from this place on. */
    var may: (SessionEngine.Start) -> Boolean = { true }
    val engine = SessionEngine(fake.parts, { now }, { steady }, { zone }, { if (fed > 0) latency else 0 }, threaded = false, bufferSec = 20.0, patient = patient, mayRefresh = { may(it) }, onProblem = { problems += it })
    val pcm = ShortArray(2 * STEP)
    /** Called with each 100 ms block that was played. */
    var listen: (ShortArray, Int) -> Unit = { _, _ -> }
    var silent = 0L

    fun run(d: Duration, tickEvery: Int = 2) {
        repeat((d.toMillis() / 100).toInt()) { i ->
            val a = engine.buffer
            var budget = speed / 10 * SAMPLE_RATE
            while (budget > 0 && a != null && a.pump()) budget -= 2048
            val n = if (engine.isSounding) engine.read(pcm, 0, STEP) else 0
            fed += n
            if (n < STEP) silent += STEP - n
            listen(pcm, n)
            now = now.plusMillis(100); steady += 100
            if (i % tickEvery == 0) engine.tick()
        }
        engine.tick()
    }
    fun sec(s: Int) = run(Duration.ofSeconds(s.toLong()))

    companion object { const val STEP = SAMPLE_RATE / 10 }
}
