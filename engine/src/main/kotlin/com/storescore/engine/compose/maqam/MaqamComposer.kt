package com.storescore.engine.compose.maqam

import com.storescore.engine.compose.Titles
import com.storescore.engine.compose.Tradition
import com.storescore.engine.model.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/** Composes the music of the maqam world: Arab, Turkish, Iraqi, Gulf and their neighbours, and the modern songs that grew out of it. */
internal object MaqamComposer : Tradition {
    override fun plays(style: StyleSpec) = style.scale.maqam || style.harmony == HarmonyId.MAQAM || style.category == StyleCategory.MIDDLE_EASTERN
    override fun compose(style: StyleSpec, request: PieceRequest): Piece = MaqamPiece(style, request)
}

internal class MaqamPiece(val style: StyleSpec, override val request: PieceRequest) : Piece {
    val band = Band(style)
    val plan: Plan = Planner(style, request.durationSec.toDouble(), request.seed, band).plan()
    override val totalFrames = request.durationSec.toLong() * SAMPLE_RATE
    override val space = style.space
    override val title: L10n = Titles.make(style, Rng.derive(request.seed, "title")).let { t ->
        // Players name these forms by their maqam: Samai Bayati, Longa Nahawand.
        val m = plan.maqam
        if (plan.form in setOf(Form.SAMAI, Form.LONGA, Form.BASHRAF, Form.TAHMILA, Form.TAQSIM) && m.home.jins != Jins.PLAIN && Rng(Rng.derive(request.seed, "named")).chance(0.4f) && t.en.count { it == ' ' } <= 3)
            L10n("${plan.form.en} ${m.name}: ${t.en}", "${plan.form.he} ${m.he}: ${t.he}") else t
    }

    private fun frame(sec: Double) = Math.round(sec * SAMPLE_RATE)
    override val sections: List<SectionInfo> = plan.sections.map { s ->
        SectionInfo(s.index, if (s.index == 0) 0 else frame(s.startSec), if (s.last) totalFrames else frame(plan.sections[s.index + 1].startSec), s.movement, s.label, s.qpm.toFloat(), s.level.toFloat(), Math.round(s.tonic).toInt())
    }

    private val themes = ConcurrentHashMap<Idea, Theme>()
    internal fun theme(i: Idea): Theme { if (themes.size > 64) themes.clear(); return themes.getOrPut(i) { Tune.write(i) } }

    override val parts: List<PartSpec> = Mix.parts(style, band)

    /** Pedals and doublings may go a little below the singing register, not below the strings there are. */
    private val floors: Map<Role, Double> = Role.entries.associateWith { r -> when (r) { Role.DRUMS, Role.PERC -> -1.0; Role.BASS -> 27.4; else -> band.all.firstOrNull { it.role == r }?.let { max(27.4, it.low - 5.1) } ?: 27.4 } }

    override fun events(index: Int): List<NoteEvent> {
        val s = plan.sections[index]; val info = sections[index]
        val notes = Takht(band, s, ::theme).write()
        val out = ArrayList<NoteEvent>(notes.size)
        val span = info.endFrame - info.startFrame
        val end = totalFrames - SAMPLE_RATE / 3
        val swing = style.swing.toDouble()
        fun time(q: Double): Double {
            if (swing <= 0.02) return q
            // Lazy sixteenths of the modern beats.
            val b = Math.floor(q * 2) / 2; val x = (q - b) * 2; val m = 0.5 + 0.12 * swing
            return b + 0.5 * (if (x < 0.5) x / 0.5 * m else m + (x - 0.5) / 0.5 * (1 - m))
        }
        for (role in Role.entries) {
            val r = Rng(Rng.derive(s.seed, "hands-$role"))
            val spread = when (role) { Role.DRUMS, Role.PERC -> 0.0025; Role.BASS -> 0.003; else -> 0.0045 }
            var drift = 0.0; var lastQ = -1.0; var noise = 0.0
            val mine = notes.filter { it.role == role }.sortedWith(compareBy({ it.q }, { it.late }, { it.pitch }))
            for (n in mine) {
                if (n.q != lastQ) { drift = drift * 0.8 + r.gaussian() * spread * 0.6; noise = r.gaussian() * spread * 0.5; lastQ = n.q }
                val a = time(n.q) * s.qSec + n.late + drift + noise
                val f = info.startFrame + frame(a).coerceIn(0, max(0, span - 1))
                val stop = min(f + frame(max(0.05, (time(n.q + n.dur) - time(n.q)) * s.qSec)), end - (if (n.q >= s.quarters - 1e-6) r.nextInt(6000) else 0))
                val len = (stop - f).toInt(); if (len < 700) continue
                val v = (n.vel * (1 + r.gaussian() * 0.035)).coerceIn(0.03, 1.0)
                out.add(NoteEvent(role, f, min(len, SAMPLE_RATE * 18), (n.pitch + if (n.pitch < floors.getValue(role)) 12 else 0).toFloat(), v.toFloat(), n.art, (n.glide + if (n.pitch < floors.getValue(role)) 12 else 0).toFloat()))
            }
        }
        out.sortWith(compareBy({ it.start }, { it.role.ordinal }, { it.pitch }))
        return out
    }
}

/** Starting balance: the tune in front, its shadows close behind, the drum as an equal partner, drones far back. */
internal object Mix {
    fun parts(style: StyleSpec, band: Band): List<PartSpec> {
        val dry = 0.05 + 0.55 * style.space; val first = band.voices.firstOrNull()?.role
        return Role.entries.filter { it in style.instruments }.map { r ->
            val p = band.all.firstOrNull { it.role == r }
            val gain = when (r) {
                Role.DRUMS -> (if (Role.PERC in style.instruments) -5.0 else -4.0) + 2.5 * style.energy
                Role.PERC -> (if (Role.DRUMS in style.instruments) -6.5 else -4.5) + 3.0 * style.energy
                Role.BASS -> -2.0
                Role.LEAD -> if (p?.hand == Hand.PAD) -6.0 else 0.0
                else -> when (p?.hand) { Hand.PAD -> -8.0; Hand.SECTION -> -4.0; Hand.BOW, Hand.WIND, Hand.REED -> -1.2; else -> if (r == first) 0.0 else -2.0 } - (if (band.chordal && r != Role.COUNTER && r != first) 2.5 else 0.0)
            }
            val pan = when (r) { Role.LEAD -> 0.04; Role.COUNTER -> 0.3; Role.CHORDS -> -0.3; Role.ARP -> 0.22; Role.PAD, Role.BASS -> 0.0; Role.DRUMS -> 0.0; Role.PERC -> if (Role.DRUMS in style.instruments) -0.25 else -0.1 }
            val send = when (r) { Role.LEAD -> 1.0; Role.COUNTER -> 1.1; Role.CHORDS -> 1.0; Role.ARP -> 1.0; Role.PAD -> 1.2; Role.BASS -> 0.2; Role.DRUMS -> 0.35; Role.PERC -> 0.55 }
            PartSpec(r, style.instruments.getValue(r), gain.toFloat(), pan.toFloat(), (dry * send).coerceIn(0.0, 1.0).toFloat())
        }
    }
}
