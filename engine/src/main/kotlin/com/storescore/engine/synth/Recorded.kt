package com.storescore.engine.synth

/** Which instruments of the bank are played from recordings, and how. Everything not listed here is synthetic and says so in its source line. */
internal object Recorded {
    class Rec(val source: String, val patch: Patch)

    private val map = LinkedHashMap<String, Rec>()
    fun of(id: String): Rec? = map[id]
    val ids: Set<String> get() = map.keys
    /** Every pack some instrument asks for. */
    val packs: Set<String> by lazy { map.values.flatMap { r -> when (val p = r.patch) { is RecPatch -> setOf(p.pack); is RecKitPatch -> p.packs; else -> emptySet() } }.toSortedSet() }

    private fun rec(id: String, source: String, patch: RecPatch, width: Double = 0.0, body: List<Biquad> = emptyList(), motion: Motion? = null) {
        check(id !in map) { id }
        map[id] = Rec(source, patch.also { it.width = width.toFloat(); it.body = body; it.motion = motion })
    }

    init {
        rec("grand_piano", "Recorded: Steinway B grand piano, 43 notes in three dynamics with key releases", RecPatch("grand_steinway"))
        rec("violin", "Recorded: solo violin with the player's own vibrato, short bows and tremolo", RecPatch("violin", held = true), width = 0.1)
        rec("upright_bass", "Recorded: 1958 double bass, plucked, four dynamics with four takes each", RecPatch("upright_bass"))
    }
}
