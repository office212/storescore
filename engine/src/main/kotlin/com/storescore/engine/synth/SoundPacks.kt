package com.storescore.engine.synth

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap

/** Where the recorded instruments come from. The engine only sees bytes; Android hands over its mapped assets. */
fun interface PackSource {
    /** The whole pack [name], ideally memory-mapped, or null when there is none. */
    fun open(name: String): ByteBuffer?
}

/** Folder with .ssp files, for tests and the command line. */
class FolderPacks(private val dir: File) : PackSource {
    override fun open(name: String): ByteBuffer? {
        val f = File(dir, "$name.ssp")
        if (!f.isFile) return null
        return RandomAccessFile(f, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) }
    }
}

/** Recorded instruments. A pack that is missing or damaged is reported as absent, and the instrument plays its synthetic version. */
object SoundPacks {
    private val none = Any()
    private val open = ConcurrentHashMap<String, Any>()

    @Volatile var source: PackSource = FolderPacks(findFolder())
        set(value) { field = value; open.clear() }

    private fun findFolder(): File {
        System.getProperty("storescore.packs")?.let { return File(it) }
        var d: File? = File("").absoluteFile
        while (d != null) { val f = File(d, "sounds/packs"); if (f.isDirectory) return f; d = d.parentFile }
        return File("sounds/packs")
    }

    fun has(name: String): Boolean = get(name) != null

    internal fun get(name: String): Pack? {
        val p = open[name] ?: (try { source.open(name)?.let { Pack(name, it) } } catch (_: Exception) { null } ?: none).let { open.putIfAbsent(name, it) ?: it }
        return p as? Pack
    }

    /** Reads the directories of all packs ahead of time; the sound itself is read when it is played. */
    fun warm() { TakeReader(); for (n in Recorded.packs) get(n) }
}

/** One recording inside a pack. */
internal class Take(
    @JvmField val vel: Int, @JvmField val turn: Int, @JvmField val stereo: Boolean,
    /** True sounding pitch. */
    @JvmField val key: Float, @JvmField val gain: Float, @JvmField val pan: Float,
    @JvmField val frames: Int, /** Playback returns here from the end; -1 for a sound that dies away. */ @JvmField val loop: Int,
    /** Where a tied note enters, past the attack. */
    @JvmField val attack: Int,
    @JvmField val dataA: Int, @JvmField val dataB: Int, @JvmField val indexA: Int, @JvmField val indexB: Int, @JvmField val env: Int,
) {
    /** Gain at every [Ringing.STEP] frames for a take that dies too early, or null. */
    @JvmField var lift: FloatArray? = null

    fun lifted(frame: Int): Float {
        val l = lift ?: return 1f
        // A point stands for the middle of its window.
        val at = frame - Ringing.STEP / 2; if (at <= 0) return l[0]
        val i = at / Ringing.STEP; if (i >= l.size - 1) return l[l.size - 1]
        return l[i] + (l[i + 1] - l[i]) * ((at - i * Ringing.STEP) / Ringing.STEP.toFloat())
    }
}

/** Takes of one articulation, or of one drum sound: keys low to high, then layers soft to loud, then round robins. */
internal class Takes(all: List<Take>) {
    @JvmField val keys: FloatArray
    @JvmField val at: Array<Array<Array<Take>>>
    /** The loudest recorded dynamic of any note. */
    @JvmField val top: Int

    init {
        // Written out in loops: this runs before the first note of a cold app, where every helper would have to be loaded first.
        val l = all.toTypedArray()
        var most = 0; for (t in l) most = maxOf(most, t.vel); top = most
        for (i in 1 until l.size) { val t = l[i]; var j = i; while (j > 0 && l[j - 1].key > t.key) { l[j] = l[j - 1]; j-- }; l[j] = t }
        // The same note is never tuned exactly alike in two takes, so keys within half a semitone are one zone.
        val from = IntArray(l.size + 1); var zones = 0
        for (i in l.indices) if (i == 0 || l[i].key - l[from[zones - 1]].key >= 0.6f) from[zones++] = i
        from[zones] = l.size
        keys = FloatArray(zones) { z -> var x = 0.0; for (i in from[z] until from[z + 1]) x += l[i].key; (x / (from[z + 1] - from[z])).toFloat() }
        at = Array(zones) { z ->
            val count = IntArray(128); for (i in from[z] until from[z + 1]) count[l[i].vel]++
            var layers = 0; for (c in count) if (c > 0) layers++
            var vel = -1
            Array(layers) {
                do vel++ while (count[vel] == 0)
                var next = from[z]; val row = Array(count[vel]) { while (l[next].vel != vel) next++; l[next++] }
                for (i in 1 until row.size) { val t = row[i]; var j = i; while (j > 0 && row[j - 1].turn > t.turn) { row[j] = row[j - 1]; j-- }; row[j] = t }
                row
            }
        }
    }

    fun zone(pitch: Float): Int {
        var best = 0; var d = Float.MAX_VALUE
        for (i in keys.indices) { val x = kotlin.math.abs(keys[i] - pitch); if (x < d) { d = x; best = i } }
        return best
    }
}

/** The directory of an .ssp file (written by sounds/build/pack.py) over its mapped bytes. */
internal class Pack(val name: String, bytes: ByteBuffer) {
    private val data: ByteBuffer
    private val base: Int
    private val index: IntArray
    private val envs: ByteArray
    val arts: Map<String, Takes>

    // How a player of this instrument treats it; see PLAYER in pack.py.
    val vibCents: Float; val vibHz: Float; val vibDelayMs: Float; val vibAmp: Float; val releaseMs: Float; val glideMs: Float; val tremoloHz: Float
    val scoopCents: Float; val attackMs: Float; val legatoMs: Float; val swell: Float

    init {
        val b = bytes.duplicate().order(ByteOrder.LITTLE_ENDIAN); b.position(0)
        require(b.int == 0x31505353) { "$name is not a sound pack" }
        base = b.int
        val count = b.short.toInt() and 0xFFFF; val artCount = b.get().toInt(); val params = b.get().toInt()
        val nameBytes = b.int; val indexSize = b.int; val envBytes = b.int
        val p = FloatArray(maxOf(params, 12)) { if (it < params) b.float else 0f }
        vibCents = p[0]; vibHz = p[1]; vibDelayMs = p[2]; vibAmp = p[3]; releaseMs = p[4]; glideMs = p[5]; tremoloHz = p[6]; scoopCents = p[7]
        attackMs = p[8]; legatoMs = p[9]; swell = p[10]
        val after = b.position() + nameBytes
        val names = List(artCount) { ByteArray(b.get().toInt()).also { n -> b.get(n) }.toString(Charsets.US_ASCII) }
        b.position(after)
        val lists = List(artCount) { ArrayList<Take>() }
        var before = -1; var labelBefore = 0f
        repeat(count) {
            val art = b.get().toInt(); val vel = b.get().toInt(); val turn = b.get().toInt(); val ch = b.get().toInt()
            val label = b.float; val same = art * 65536 + vel * 256 + turn; val again = same == before && label == labelBefore; before = same; labelBefore = label
            lists[art] += Take(vel, turn, ch == 2, Labels.key(name, names[art], label, vel, turn, again), b.float, b.float, b.int, b.int, b.int, b.int, b.int, b.int, b.int, b.int)
        }
        index = IntArray(indexSize) { b.int }
        envs = ByteArray(envBytes); b.get(envs)
        arts = names.indices.associate { names[it] to Takes(if (names[it] == "pluck") Ringing.even(lists[it].filterNot { t -> Labels.spoiled(name, t.key, t.vel) }, ::curve) else lists[it]) }
        data = bytes.duplicate()
    }

    /** Position of key block [i] of a segment. */
    fun key(segment: Int, i: Int): Int = index[segment + i]

    /** Level at [frame] against the loudest moment of the take, linear and coarse. Known without decoding anything. */
    fun level(t: Take, frame: Int): Float {
        val n = (envs[t.env].toInt() and 255) or ((envs[t.env + 1].toInt() and 255) shl 8)
        val i = minOf(frame shr 12, n - 1)
        return DB[envs[t.env + 2 + i].toInt() and 255]
    }

    private fun curve(t: Take): FloatArray {
        val n = (envs[t.env].toInt() and 255) or ((envs[t.env + 1].toInt() and 255) shl 8)
        return FloatArray(n) { (envs[t.env + 2 + it].toInt() and 255) / -2f }
    }

    /** Where in the file the byte [at] of the sound lies. */
    fun place(at: Int): Int = base + at

    /** Copies bytes; several renderers may read one pack at the same time. */
    fun read(at: Int, into: ByteArray, count: Int) {
        val from = base + at
        synchronized(data) { data.position(from); data.get(into, 0, minOf(count, data.capacity() - from)) }
    }

    private companion object { val DB = FloatArray(256) { StrictMath.pow(10.0, -it / 40.0).toFloat() } }
}
