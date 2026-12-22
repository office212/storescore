package com.storescore.engine.recipe

import com.storescore.engine.model.AccompId
import com.storescore.engine.model.BassId
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.InstrumentCategory.*
import com.storescore.engine.model.InstrumentInfo
import com.storescore.engine.model.Role

/** How an instrument makes its tone, as far as accompaniment patterns care. */
internal enum class Touch { KEYS, STRUMMED, PLUCKED, STRUCK, /** Holds chords. */ HELD, /** One note at a time. */ SINGLE, LOW, KIT }

/**
 * What a musician would ask an instrument to do: 0 never, 1 this is what it is for. Read from category, name and range, so that instruments
 * added to the bank later are placed sensibly without a table entry.
 */
internal class Nature(
    val touch: Touch, val lead: Float, val counter: Float, val chords: Float, val arp: Float, val pad: Float, val bass: Float,
    /** Can play a tune and its own accompaniment at once, as a pianist or a guitarist does. */
    val twoHanded: Boolean = false,
) {
    fun fits(role: Role): Float = when (role) {
        Role.LEAD -> lead; Role.COUNTER -> counter; Role.CHORDS -> chords; Role.ARP -> arp; Role.PAD -> pad; Role.BASS -> bass
        Role.DRUMS, Role.PERC -> if (touch == Touch.KIT) 1f else 0f
    }

    companion object {
        fun of(i: InstrumentInfo): Nature {
            if (i.kit) return Nature(Touch.KIT, 0f, 0f, 0f, 0f, 0f, 0f)
            fun has(vararg words: String) = words.any { it in i.id }
            val reachesDown = i.low <= 45
            return when (i.category) {
                PIANO_KEYS -> when {
                    has("organ", "harmonium", "accordion") -> Nature(Touch.HELD, .7f, .6f, .95f, .45f, .8f, if (reachesDown) .4f else 0f, true)
                    has("melodica") -> single(.95f, .9f)
                    has("celesta", "toy") -> Nature(Touch.STRUCK, .65f, .7f, .55f, .95f, .1f, 0f, true)
                    else -> Nature(Touch.KEYS, .85f, .6f, 1f, .85f, .2f, .5f, true)
                }
                STRINGS -> when {
                    has("harp") && !has("harpsi") -> Nature(Touch.PLUCKED, .65f, .55f, .85f, 1f, .15f, .4f, true)
                    has("pizz", "col_legno") -> Nature(Touch.PLUCKED, .45f, .6f, .6f, .85f, 0f, if (reachesDown) .5f else 0f)
                    has("contrabass", "strings_low") -> Nature(Touch.LOW, .3f, .4f, 0f, 0f, .35f, 1f)
                    has("ensemble", "strings") -> Nature(Touch.HELD, .65f, .7f, .7f, .1f, 1f, .1f)
                    has("cello", "gamba") -> single(.9f, .95f, bass = .75f)
                    has("harmonics") -> single(.5f, .7f)
                    has("viola") -> single(.8f, 1f)
                    else -> single(1f, .9f)
                }
                EASTERN_STRINGS -> when {
                    has("oud_bass") -> Nature(Touch.LOW, .4f, .4f, .2f, .2f, 0f, .95f)
                    has("strings") -> Nature(Touch.HELD, .65f, .85f, .75f, 0f, .85f, .1f)
                    has("qanun", "santur") -> Nature(Touch.PLUCKED, .8f, .85f, 1f, .95f, 0f, .2f, true)
                    i.sustained -> single(1f, .95f)
                    else -> Nature(Touch.STRUMMED, .95f, .85f, .85f, .6f, 0f, if (reachesDown) .45f else 0f, true)
                }
                WINDS -> when {
                    has("ensemble", "section") -> Nature(Touch.HELD, .7f, .8f, .7f, 0f, .7f, 0f)
                    has("bassoon", "bass_clarinet", "baritone") -> single(.7f, .8f, bass = .7f)
                    else -> single(1f, .9f)
                }
                BRASS -> when {
                    has("section", "trombones", "synth_brass", "brass_") -> Nature(Touch.HELD, .7f, .8f, .75f, 0f, .55f, 0f)
                    has("shofar", "alphorn") -> single(.6f, .6f)
                    has("trombone", "euphonium", "horn") && !has("flugel") -> single(.8f, .95f, bass = .35f)
                    else -> single(1f, .85f)
                }
                GUITAR_PLUCKED -> when {
                    has("lead_guitar", "pedal_steel", "hawaiian") -> Nature(Touch.STRUMMED, 1f, .85f, .5f, .4f, .3f, 0f)
                    has("mandolin", "baglamas", "bouzouki", "banjo") -> Nature(Touch.STRUMMED, .95f, .85f, .8f, .8f, 0f, 0f, true)
                    has("harp", "zither", "lute") -> Nature(Touch.PLUCKED, .7f, .6f, .85f, .95f, 0f, if (reachesDown) .4f else 0f, true)
                    else -> Nature(Touch.STRUMMED, .8f, .65f, 1f, .85f, if (has("ambient")) .5f else 0f, if (reachesDown) .45f else 0f, true)
                }
                BASS -> Nature(Touch.LOW, if (has("fretless", "guitarron", "gimbri", "piano", "tuba")) .4f else .3f, .3f, 0f, 0f, 0f, 1f)
                DRUMS, EASTERN_PERCUSSION -> Nature(Touch.STRUCK, .25f, .3f, 0f, .45f, 0f, .6f) // tuned drums
                SYNTH_PADS -> when {
                    has("drone") -> Nature(Touch.HELD, .1f, .1f, .55f, 0f, .85f, .8f)
                    has("lead", "theremin", "voice") -> single(1f, .85f)
                    has("pluck", "sync", "seq") -> Nature(Touch.STRUCK, .7f, .7f, .7f, 1f, 0f, if (has("seq")) .4f else 0f, true)
                    has("poly", "stab") -> Nature(Touch.HELD, .55f, .5f, 1f, .5f, .5f, 0f)
                    else -> Nature(Touch.HELD, .3f, .4f, .8f, 0f, 1f, .1f)
                }
                CHOIR -> when {
                    has("throat") -> Nature(Touch.HELD, .3f, .3f, .2f, 0f, .7f, .6f)
                    has("voice_") -> single(1f, .85f)
                    else -> Nature(Touch.HELD, .7f, .8f, .75f, 0f, 1f, 0f)
                }
                BELLS_MALLETS -> when {
                    has("chimes", "gong") -> Nature(Touch.STRUCK, .1f, .3f, .2f, .5f, .3f, if (has("gong")) .3f else 0f)
                    has("bowl", "church", "glass_harp", "bowed") -> Nature(Touch.STRUCK, .45f, .6f, .6f, .5f, .7f, 0f)
                    has("marimba_bass") -> Nature(Touch.LOW, .4f, .4f, .3f, .4f, 0f, .9f)
                    has("vibra", "marimba", "balafon", "kalimba", "mbira") -> Nature(Touch.STRUCK, .8f, .75f, .8f, 1f, .1f, 0f, true)
                    else -> Nature(Touch.STRUCK, .65f, .7f, .4f, .95f, .1f, 0f)
                }
                WORLD -> when {
                    has("tanpura", "didgeridoo") -> Nature(Touch.HELD, .1f, .1f, .5f, 0f, .8f, .8f)
                    has("handpan", "tongue") -> Nature(Touch.STRUCK, .75f, .65f, .7f, .95f, 0f, if (reachesDown) .3f else 0f, true)
                    has("steel_pan", "cimbalom") -> Nature(Touch.STRUCK, .85f, .75f, .8f, .9f, 0f, 0f, true)
                    i.sustained -> single(1f, .85f)
                    has("kora", "koto", "guzheng", "charango", "cuatro") -> Nature(Touch.PLUCKED, .85f, .75f, .85f, 1f, 0f, if (reachesDown) .3f else 0f, true)
                    else -> Nature(Touch.PLUCKED, .95f, .8f, .65f, .7f, 0f, if (reachesDown) .3f else 0f, true)
                }
            }
        }

        private fun single(lead: Float, counter: Float, bass: Float = 0f) = Nature(Touch.SINGLE, lead, counter, 0f, 0f, .15f, bass)
    }
}

/** Whether the player's hands can do it, 0..1. */
internal fun AccompId.suits(t: Touch): Float = when (t) {
    Touch.KEYS -> when (this) {
        AccompId.STRUM_FOLK, AccompId.STRUM_POP, AccompId.RASGUEADO, AccompId.TREMOLO_BED -> 0f
        AccompId.BOSSA_GUITAR, AccompId.FINGERPICK -> .5f
        else -> 1f
    }
    Touch.STRUMMED -> when (this) {
        AccompId.STRIDE, AccompId.ALBERTI, AccompId.BROKEN_TENTHS, AccompId.MUSIC_BOX_FIGURE, AccompId.HOUSE_STABS -> .2f
        AccompId.SUSTAINED -> .4f
        else -> 1f
    }
    Touch.PLUCKED -> when (this) {
        AccompId.STRIDE, AccompId.RASGUEADO, AccompId.STRUM_POP, AccompId.HOUSE_STABS, AccompId.JAZZ_COMP -> .2f
        AccompId.SUSTAINED, AccompId.FUNK_STABS, AccompId.SKANK, AccompId.STRUM_FOLK -> .4f
        else -> 1f
    }
    Touch.STRUCK -> when (this) {
        AccompId.STRUM_FOLK, AccompId.STRUM_POP, AccompId.RASGUEADO, AccompId.STRIDE -> 0f
        AccompId.SUSTAINED, AccompId.JAZZ_COMP, AccompId.FINGERPICK, AccompId.BOSSA_GUITAR -> .4f
        else -> 1f
    }
    Touch.HELD -> when (this) {
        AccompId.SUSTAINED, AccompId.DRONE, AccompId.BLOCK_SOFT, AccompId.HETEROPHONY -> 1f
        AccompId.OOM_PAH, AccompId.SKANK, AccompId.FUNK_STABS, AccompId.HOUSE_STABS, AccompId.BLOCK_RHYTHMIC, AccompId.TREMOLO_BED -> .8f
        AccompId.OSTINATO -> .5f
        else -> 0f
    }
    else -> 0f
}

/** [own] is a real bass player; otherwise somebody covers the ground with the left hand or the low strings. */
internal fun BassId.suits(own: Boolean, held: Boolean): Float = when {
    this == BassId.NONE -> 0f
    own && held -> when (this) { BassId.FUNK, BassId.TUMBAO, BassId.POP_EIGHTHS, BassId.WALKING -> .3f; else -> 1f }
    own -> if (this == BassId.ARCO_LINE) .3f else 1f
    else -> when (this) {
        BassId.ROOTS_LONG, BassId.ROOT_FIFTH, BassId.PEDAL, BassId.OOM, BassId.EASTERN_OSTINATO -> 1f
        BassId.FUNK, BassId.SUB_SPARSE, BassId.HOUSE_OFFBEAT, BassId.REGGAE, BassId.ARCO_LINE -> .2f
        else -> .7f
    }
}

internal val InstrumentCategory.eastern get() = this == EASTERN_STRINGS || this == EASTERN_PERCUSSION
