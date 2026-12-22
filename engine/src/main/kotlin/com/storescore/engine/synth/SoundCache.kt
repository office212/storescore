package com.storescore.engine.synth

import com.storescore.engine.model.Rng
import kotlin.math.roundToInt

/** Prepared notes and tables, shared by all renderers in the process and bounded in memory. */
internal object SoundCache {
    const val CAP_BYTES = 24L * 1024 * 1024
    private val map = LinkedHashMap<Long, Any>(256, 0.75f, true)

    fun size(o: Any): Int = when (o) { is LazySample -> o.bytes; is TableSet -> o.bytes; else -> 0 }

    @Synchronized fun bytes(): Long { var n = 0L; for (o in map.values) n += size(o); return n }
    @Synchronized fun clear() = map.clear()

    @Synchronized private fun get(key: Long): Any? = map[key]
    @Synchronized private fun put(key: Long, o: Any): Any {
        map[key]?.let { return it }
        map[key] = o
        // Voices keep their own references, so evicting a sounding note is harmless.
        var total = bytes()
        val it = map.entries.iterator()
        while (total > CAP_BYTES && it.hasNext()) {
            val e = it.next()
            if (e.key == key) break
            total -= size(e.value); it.remove()
        }
        return o
    }

    fun layerVelocity(layer: Int, layers: Int): Double = if (layers == 1) 0.7 else 0.3 + 0.62 * layer / (layers - 1)
    fun layerOf(v: Float, layers: Int): Int = if (layers == 1) 0 else ((v - 0.3) / 0.62 * (layers - 1)).roundToInt().coerceIn(0, layers - 1)

    fun struck(ins: Instrument, p: StruckPatch, anchor: Int, layer: Int): LazySample {
        val key = (ins.index.toLong() shl 32) or (anchor.toLong() shl 8) or layer.toLong()
        get(key)?.let { return it as LazySample }
        // The layers of a note share their random detail, so playing louder does not sound like another string.
        val s = Strike(Rng.derive(0x51A7L, ins.info.id).let { Rng.derive(it, anchor.toLong()) })
        p.model(s, midiHz(anchor.toDouble()), layerVelocity(layer, p.layers))
        return put(key, LazySample(s, true)) as LazySample
    }

    fun drum(ins: Instrument, p: KitPatch, sound: Int, layer: Int, variant: Int): LazySample {
        val key = (ins.index.toLong() shl 32) or (sound.toLong() shl 16) or (layer.toLong() shl 8) or variant.toLong()
        get(key)?.let { return it as LazySample }
        return put(key, p.kit.hit(ins.info.id, sound, layerVelocity(layer, Kit.LAYERS), variant)) as LazySample
    }

    fun tables(ins: Instrument, p: SusPatch, zone: Int): TableSet {
        val key = (ins.index.toLong() shl 32) or zone.toLong()
        get(key)?.let { return it as TableSet }
        val hz = midiHz(zone.toDouble())
        val seed = Rng.derive(0x7AB1E, ins.info.id)
        return put(key, if (p.pad > 0) TableBuilder.pad(p.spec, hz, p.pad, seed) else TableBuilder.cycle(p.spec, hz, seed)) as TableSet
    }
}
