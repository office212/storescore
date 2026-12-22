package com.storescore.engine.synth

import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.L10n

/** Every instrument of the app. Definitions are grouped by category in the Bank*.kt files. */
object SynthBank : InstrumentBank {
    private val instruments: List<Instrument> = BankBuilder().apply {
        keys(); strings(); easternStrings(); winds(); brass(); guitars(); basses(); drums(); easternPercussion(); synths(); choirs(); bells(); world()
    }.done()
    private val byId = instruments.associateBy { it.info.id }

    override val all: List<InstrumentInfo> = instruments.map { it.info }
    override fun info(id: String): InstrumentInfo = byId.getValue(id).info
    override fun has(id: String): Boolean = id in byId
    internal fun instrument(id: String): Instrument? = byId[id]
}

internal class BankBuilder {
    private val list = ArrayList<Instrument>()
    lateinit var category: InstrumentCategory

    fun done(): List<Instrument> {
        check(list.distinctBy { it.info.id }.size == list.size) { "duplicate id" }
        return list
    }

    private fun add(id: String, en: String, he: String, range: IntRange, sustained: Boolean, kit: Boolean, source: String, patch: Patch) {
        val r = Recorded.of(id)
        list += Instrument(InstrumentInfo(id, category, L10n(en, he), range.first, range.last, sustained, kit, r?.source ?: source), patch, list.size, r?.patch)
    }

    fun pluck(id: String, en: String, he: String, range: IntRange, what: String, m: Pluck, rel: Double = 160.0, vib: Double = 0.0, vibHz: Double = 5.0, glide: Double = 70.0, wow: Double = 0.0, trem: Double = 11.0, width: Double = 0.12, motion: Motion? = null) =
        add(id, en, he, range, false, false, "Modal string model: $what", StruckPatch(3, 3, rel, glide, vib, vibHz, wow, trem, m::build).also { it.width = width.toFloat(); it.motion = motion })

    fun piano(id: String, en: String, he: String, range: IntRange, what: String, m: Piano, rel: Double = 170.0, wow: Double = 0.0, width: Double = 0.24, motion: Motion? = null) =
        add(id, en, he, range, false, false, "Modal piano model: $what", StruckPatch(4, 2, rel, wowCents = wow, model = m::build).also { it.width = width.toFloat(); it.motion = motion })

    fun electro(id: String, en: String, he: String, range: IntRange, what: String, m: Electro, rel: Double = 140.0, width: Double = 0.16, motion: Motion? = null) =
        add(id, en, he, range, false, false, "Electromechanical model: $what", StruckPatch(4, 3, rel, model = m::build).also { it.width = width.toFloat(); it.motion = motion })

    fun bar(id: String, en: String, he: String, range: IntRange, what: String, m: Bar, rel: Double = 900.0, wow: Double = 0.0, trem: Double = 12.0, width: Double = 0.2, motion: Motion? = null) =
        add(id, en, he, range, false, false, "Modal percussion model: $what", StruckPatch(3, 3, rel, wowCents = wow, tremoloHz = trem, model = m::build).also { it.width = width.toFloat(); it.motion = motion })

    /** Anything decaying that the families above do not cover, written out by hand. */
    fun custom(id: String, en: String, he: String, range: IntRange, what: String, rel: Double = 200.0, width: Double = 0.18, wow: Double = 0.0, motion: Motion? = null, model: (Strike, Double, Double) -> Unit) =
        add(id, en, he, range, false, false, what, StruckPatch(3, 3, rel, wowCents = wow, model = model).also { it.width = width.toFloat(); it.motion = motion })

    fun tone(id: String, en: String, he: String, range: IntRange, what: String, p: SusPatch, width: Double = 0.0, motion: Motion? = null, body: List<Biquad> = emptyList(), held: Boolean = true) =
        add(id, en, he, range, held, false, "Synthesised tone: $what", p.also { it.width = width.toFloat(); it.motion = motion; it.body = body })

    fun kit(id: String, en: String, he: String, what: String, k: Kit, width: Double = 0.10) =
        add(id, en, he, 0..com.storescore.engine.model.DrumSound.entries.size - 1, false, true, "Synthesised strokes: $what", KitPatch(k).also { it.width = width.toFloat() })
}
