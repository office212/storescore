package com.storescore.engine.catalog

import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Result of the audio proof test, stored as the resource catalog_proof.json. The UI may state a number of styles only
 * through [provenCount], so it can never claim more than a test rendered and compared.
 */
@Serializable
data class ProofFile(
    val engineVersion: String,
    val styleCount: Int,
    /** [catalogHash] of the catalog that was rendered. */
    val catalogHash: String,
    /** Style id to the hash of its rendered audio. */
    val audioHashes: Map<String, String>,
) {
    /** The number of proven styles, or null if this proof is not about [styleIds] or does not show them all distinct. */
    fun countFor(expectedHash: String, styleIds: Collection<String>): Int? {
        val sound = catalogHash == expectedHash &&
            styleCount == styleIds.size &&
            audioHashes.size == styleCount &&
            audioHashes.keys.containsAll(styleIds) &&
            audioHashes.values.toHashSet().size == styleCount
        return if (sound) styleCount else null
    }

    companion object {
        const val RESOURCE = "catalog_proof.json"
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): ProofFile? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
        fun encode(proof: ProofFile): String = json.encodeToString(serializer(), proof)

        fun load(): ProofFile? =
            ProofFile::class.java.classLoader?.getResourceAsStream(RESOURCE)?.use { parse(it.readBytes().decodeToString()) }

        /**
         * Hash of the current set of style ids together with their musical content, so that editing a recipe also
         * invalidates an old proof. Names and descriptions are left out; rewording needs no new render.
         */
        val catalogHash: String by lazy {
            val md = MessageDigest.getInstance("SHA-256")
            for (s in Styles.all.sortedBy { it.id }) {
                md.update(
                    buildString {
                        append(s.id).append('|').append(s.scale).append('|').append(s.harmony).append('|').append(s.rhythm)
                        append('|').append(s.bpmLow).append('|').append(s.bpmHigh).append('|').append(s.swing)
                        append('|').append(s.melody).append('|').append(s.accomp).append('|').append(s.bass).append('|').append(s.form).append('|').append(s.curve)
                        append('|').append(s.energy).append('|').append(s.density).append('|').append(s.ornament).append('|').append(s.color).append('|').append(s.space)
                        for ((role, id) in s.instruments.toSortedMap()) append('|').append(role).append('=').append(id)
                        append('|').append(s.tonics).append('\n')
                    }.toByteArray(),
                )
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }

        /** Null until a proof of exactly this catalog ships with the app. */
        val provenCount: Int? by lazy { load()?.countFor(catalogHash, Styles.all.map { it.id }) }
    }
}
