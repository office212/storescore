package com.storescore.app.ui.visual

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The same light as [LightProgram], worked out on the processor: covers, the widget, the notification, and the living wall on Android 8 to 12,
 * where it paints a small picture now and then and the screen fades from one to the next. Not thread safe; one instance per thread.
 */
internal class LightPainter {
    private lateinit var noise: IntArray
    private lateinit var window: IntArray
    // Results of the last look into a texture; functions that return three numbers would have to allocate.
    private var r = 0f; private var g = 0f; private var b = 0f

    /** [grain] off leaves plaster and single specks of dust away, which a coarse picture cannot hold. */
    fun paint(v: LightView, width: Int, height: Int, grain: Boolean = true, into: Bitmap? = null): Bitmap {
        val px = IntArray(width * height)
        paint(v, width, height, grain, px)
        val out = into ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, width, 0, 0, width, height)
        return out
    }

    fun paint(v: LightView, width: Int, height: Int, grain: Boolean, px: IntArray) {
        noise = LightTextures.noise; window = LightTextures.window(v)
        val k = v.world.kind; val day = v.day; val p = v.palette
        val u = v.unit(width.toFloat(), height.toFloat())
        val wu = width / u; val hu = height / u
        val sR = p.shade.red; val sG = p.shade.green; val sB = p.shade.blue
        val lR = p.light.red; val lG = p.light.green; val lB = p.light.blue
        val gR = p.glow.red; val gG = p.glow.green; val gB = p.glow.blue
        val wR = p.bounce.red; val wG = p.bounce.green; val wB = p.bounce.blue
        val t = v.time; val seed = v.seed; val bass = v.bass; val mid = v.mid; val high = v.high
        val cx = wu - v.across; val cy = v.centre; val srcX = cx + 0.66f; val srcY = cy - 0.78f
        val turn = v.tilt + 0.012f * sin(t * 0.07f); val ts = sin(turn); val tc = cos(turn)
        val swayX = (sin(t * 0.31f + seed) + 0.5f * sin(t * 0.47f + 1f)) * 0.012f
        val tint = k == 5 || k == 15; val cover = v.calmBottom > 3f
        for (y in 0 until height) {
            val py = (y + 0.5f) / u
            val calmTop = 1f - (1f - sm(v.calmTop - 0.02f, v.calmTop + 0.20f, py)) * 0.80f
            val calm = calmTop * (1f - sm(v.calmBottom - 0.42f, v.calmBottom + 0.05f, py) * 0.90f)
            val foot = sm(0.55f * hu, hu, py) * if (cover) 0.35f else 0.8f
            val lift = if (cover) 0f else sm(0.40f * hu, 0.85f * hu, py)
            for (x in 0 until width) {
                var pxu = (x + 0.5f) / u
                if (v.flip) pxu = wu - pxu
                val vx = pxu - srcX; val vy = py - srcY; val dist = sqrt(vx * vx + vy * vy)
                noise(pxu * 1.7f + t * 0.021f + seed * 7f, py * 1.7f - t * 0.016f + seed * 7f)
                val a1 = r; val a2 = g; val a3 = b
                noise(pxu * 4.3f - t * 0.03f + seed * 3f, py * 4.3f + t * 0.024f + seed * 3f)
                val airX = a1 * 0.65f + r * 0.35f - 0.5f; val airY = a2 * 0.65f + g * 0.35f - 0.5f; val flow = a3 * 0.65f + b * 0.35f
                var qx = pxu - cx; var qy = py - cy
                val along = qx * -0.646f + qy * 0.763f
                val rx = tc * qx - ts * qy; qy = ts * qx + tc * qy; qx = rx + qy * 0.20f
                val persp = (1f + 0.34f * along) * v.zoom; qx /= persp; qy /= persp
                val w = 0.012f + 0.020f * mid; qx += airX * w; qy += airY * w
                if (k == 1 && v.flip) qx = -qx
                val far = clamp((dist - 0.35f) / 1.35f)
                val soft = (0.0030f + (if (day) 0.017f else 0.036f) * far * far) / v.zoom
                window(qx, qy); val d0 = (0.5f - r) * 0.16f; val hue = b
                var m = so(d0, soft)
                window(qx + 0.020f * (0.5f + far), qy - 0.014f * (0.5f + far))
                var ghost = so((0.5f - r) * 0.16f, soft * 2.2f + 0.006f)
                val sway = swayX * (if (k == 13) 1.6f else 1f) * (0.4f - qy)
                window(qx + sway + airX * 0.012f, qy + swayX * 0.35f + airY * 0.012f)
                val shadow = so((0.5f - g) * 0.16f, soft * 1.5f + 0.004f)
                var through = 1f
                when (k) {
                    2 -> {
                        var ux = qx * 5.2f + seed * 2f; var uy = qy * 5.2f + seed * 2f
                        noise(ux * 0.9f + t * 0.09f, uy * 0.9f - t * 0.06f)
                        ux += (r - 0.5f) * 2.6f; uy += (g - 0.5f) * 2.6f; val body = 0.55f + 0.8f * b
                        noise(ux * 1.25f - t * 0.10f, uy * 1.25f + t * 0.07f); val r1 = max(1f - abs(r - g) * (3.6f - 1.7f * far), 0f)
                        noise(ux * 2.1f + t * 0.12f + 7f, uy * 2.1f + t * 0.05f + 7f); val r2 = max(1f - abs(r - g) * (3.0f - 1.4f * far), 0f)
                        val e = 7f - 4.5f * far
                        through = min((r1.pow(e) + 0.55f * r2.pow(e)) * body + 0.10f, 1.15f); ghost = through * 0.7f
                    }
                    10 -> {
                        val fx = (qx - (if (qx < 0) -1f else 1f) * qy * 0.16f) * 52f
                        val f = 0.5f + 0.5f * sin(fx + 2.2f * sin(qy * 2f + fx * 0.21f) + airX * 2f)
                        through = max(m, f * f * 0.30f * sm(0.62f, 0f, abs(qy + 0.05f)) * sm(0.72f, 0.35f, abs(qx))); m = 1f; ghost = max(ghost, through)
                    }
                    12 -> {
                        val a = 0.5f + 0.5f * sin(qx * 62f); val e = 0.5f + 0.5f * sin(qx * 56f + qy * 7f + t * 0.10f + airX * 3f)
                        through = sm(0.30f - soft * 3f, 0.52f + soft * 3f, a * e); ghost = through
                    }
                }
                m *= through * (1f - shadow * 0.93f); ghost *= 1f - shadow * 0.9f
                val ex = (pxu - cx) * 1.05f; val ey = (py - cy) * 0.86f
                val env = sm(1.02f * v.spread, 0.30f * v.spread, sqrt(ex * ex + ey * ey)) * calm
                val ox = (pxu - cx) * 0.95f; val oy = (py - cy) * 0.78f
                val pool = sm(1.35f + 0.25f * bass, 0f, sqrt(ox * ox + oy * oy)) * (0.55f + 0.45f * flow)
                var li = sm(0.25f, 1.45f, dist + (flow - 0.5f) * 0.7f)
                if (tint) li = if (hue < 0.25f) 0f else if (hue < 0.75f) 1f else 0.5f
                var tR = lR + (gR - lR) * li; var tG = lG + (gG - lG) * li; var tB = lB + (gB - lB) * li
                if (k == 5 && hue > 0.75f) { tR = wR * 0.35f + 0.62f; tG = wG * 0.35f + 0.66f; tB = wB * 0.35f + 0.62f }
                val a = clamp(m * env); val gh = clamp(ghost * env)
                val inv = 1f / max(dist, 0.001f); val side = (vx * 0.763f + vy * 0.646f) * inv
                noise(side * 11f + seed, t * 0.05f); val ray0 = r
                noise(side * 29f, 3f + t * 0.06f); val ray = ray0 * 0.55f + g * 0.45f
                val beam = sm(0.56f, 0.05f, abs(side - 0.02f)) * exp(-dist * 0.95f) * (0.35f + 1.1f * ray) * calm
                var cR: Float; var cG: Float; var cB: Float
                if (!day) {
                    val n = 0.62f + 0.38f * sm(1.7f, 0.3f, dist)
                    val near = clamp(pool * (0.62f + 0.55f * bass))
                    cR = sR * n; cG = sG * n; cB = sB * n
                    cR += (wR - cR) * near; cG += (wG - cG) * near; cB += (wB - cB) * near
                    cR += (sR * 0.55f - cR) * foot; cG += (sG * 0.55f - cG) * foot; cB += (sB * 0.55f - cB) * foot
                    val halo = gh * 0.13f; val rim = max(gh - a, 0f) * 0.05f
                    cR += gR * halo + lR * rim; cG += gG * halo + lG * rim; cB += gB * halo + lB * rim
                    val power = 1.06f - 0.22f * far; val cover0 = a * (0.95f - 0.12f * far)
                    cR += (tR * power - cR) * cover0; cG += (tG * power - cG) * cover0; cB += (tB * power - cB) * cover0
                    val add = 0.40f * a * (1f - a) * (0.3f + far) + pool * calm * 0.05f; val air = beam * (0.42f + 0.25f * mid)
                    cR += gR * add + (lR + (gR - lR) * 0.45f) * air; cG += gG * add + (lG + (gG - lG) * 0.45f) * air; cB += gB * add + (lB + (gB - lB) * 0.45f) * air
                } else {
                    val low = 1f - calm
                    val near = clamp(pool * (0.55f + 0.45f * bass)) * 0.26f
                    cR = sR + (wR - sR) * near; cG = sG + (wG - sG) * near; cB = sB + (wB - sB) * near
                    val deep = sm(1.15f, 0.25f, dist) * 0.55f
                    cR += (sR * 0.9f - cR) * deep; cG += (sG * 0.9f - cG) * deep; cB += (sB * 0.9f - cB) * deep
                    val clean = clamp(max(low * 1.05f, lift))
                    cR += (wR - cR) * clean; cG += (wG - cG) * clean; cB += (wB - cB) * clean
                    val rim = max(gh - a, 0f) * 0.22f
                    cR += (wR - cR) * rim; cG += (wG - cG) * rim; cB += (wB - cB) * rim
                    if (!tint) { val s = sm(0.75f, 1.7f, dist) * 0.38f; tR = lR + (gR - lR) * s; tG = lG + (gG - lG) * s; tB = lB + (gB - lB) * s }
                    val pale = clamp(low * 1.1f)
                    tR += (wR * 0.5f + 0.5f - tR) * pale; tG += (wG * 0.5f + 0.5f - tG) * pale; tB += (wB * 0.5f + 0.5f - tB) * pale
                    cR += (tR - cR) * a; cG += (tG - cG) * a; cB += (tB - cB) * a
                    if (!tint) { val e = (1f - low) * a * (1f - a) * 4f * (0.26f + 0.12f * far); cR += (gR - cR) * e; cG += (gG - cG) * e; cB += (gB - cB) * e }
                    val haze = min(beam * 0.30f, 0.5f)
                    cR += (1f - cR) * haze; cG += (1f - cG) * haze; cB += (1f - cB) * haze
                }
                if (grain) {
                    noise(pxu * 31f, py * 31f); val n0 = r; noise(pxu * 230f, py * 230f)
                    val n = 1f + (n0 * 0.6f + g * 0.4f - 0.5f) * if (day) 0.022f else 0.075f
                    cR *= n; cG *= n; cB *= n
                    for (l in 0..2) {
                        val s = 0.060f + 0.045f * l
                        val ux = pxu / s + v.flow * (0.05f + 0.03f * l) + l * 9.3f + airX * 1.3f; val uy = py / s - v.flow * (0.08f + 0.02f * l) + airY * 1.3f
                        val ix = kotlin.math.floor(ux); val iy = kotlin.math.floor(uy)
                        noise(ix + 0.5f + l * 31f, iy + 0.5f + l * 31f)
                        if (r < 0.5f) continue
                        val dx = ux - ix - (g * 0.6f + 0.2f); val dy = uy - iy - (b * 0.6f + 0.2f)
                        val z = r * 17.3f; val r2 = z - kotlin.math.floor(z); val sz = 0.0011f + 0.0034f * r2 * r2 * (1f + l * 0.45f)
                        val dd = sqrt(dx * dx + dy * dy) * s
                        if (dd > sz * 1.8f) continue
                        val speck = sm(sz * 1.8f, sz * 0.15f, dd) * (0.55f + 0.45f * sin(t * 0.6f + r * 60f))
                        val lit = clamp(beam * 2.2f + env * 0.35f * (0.3f + 0.7f * a))
                        val e = clamp(speck * v.dust * (0.10f + lit) * (0.45f + 0.75f * high))
                        val to = if (day) 1f else 0.35f
                        cR += (lR + (1f - lR) * to - cR) * e; cG += (lG + (1f - lG) * to - cG) * e; cB += (lB + (1f - lB) * to - cB) * e
                    }
                }
                noise((x + 0.5f) * 0.77f, (y + 0.5f) * 0.77f); val dither = (r - 0.5f) * 0.012f
                px[y * width + x] = -0x1000000 or (byte(cR + dither) shl 16) or (byte(cG + dither) shl 8) or byte(cB + dither)
            }
        }
    }

    private fun byte(v: Float) = (clamp(v) * 255f + 0.5f).toInt()
    private fun clamp(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v
    private fun so(d: Float, b: Float) = clamp(0.5f - d / (2f * b))
    private fun sm(a: Float, b: Float, x: Float): Float { val t = clamp((x - a) / (b - a)); return t * t * (3f - 2f * t) }

    /** Three independent fields of smooth noise. */
    private fun noise(x: Float, y: Float) {
        val ix = kotlin.math.floor(x); val iy = kotlin.math.floor(y)
        var fx = x - ix; var fy = y - iy; fx = fx * fx * (3f - 2f * fx); fy = fy * fy * (3f - 2f * fy)
        val n = LightTextures.NOISE - 1; val x0 = ix.toInt() and n; val y0 = iy.toInt() and n; val x1 = (x0 + 1) and n; val y1 = (y0 + 1) and n
        blend(noise[y0 * (n + 1) + x0], noise[y0 * (n + 1) + x1], noise[y1 * (n + 1) + x0], noise[y1 * (n + 1) + x1], fx, fy)
    }

    private fun window(qx: Float, qy: Float) {
        val w = LightTextures.WIDTH; val h = LightTextures.HEIGHT
        val x = ((qx / 1.4f + 0.5f) * w - 0.5f).coerceIn(0f, w - 1.001f); val y = ((qy / 1.6f + 0.5f) * h - 0.5f).coerceIn(0f, h - 1.001f)
        val x0 = x.toInt(); val y0 = y.toInt(); val i = y0 * w + x0
        blend(window[i], window[i + 1], window[i + w], window[i + w + 1], x - x0, y - y0)
    }

    private fun blend(a: Int, bb: Int, c: Int, d: Int, fx: Float, fy: Float) {
        val wa = (1 - fx) * (1 - fy) / 255f; val wb = fx * (1 - fy) / 255f; val wc = (1 - fx) * fy / 255f; val wd = fx * fy / 255f
        r = (a shr 16 and 255) * wa + (bb shr 16 and 255) * wb + (c shr 16 and 255) * wc + (d shr 16 and 255) * wd
        g = (a shr 8 and 255) * wa + (bb shr 8 and 255) * wb + (c shr 8 and 255) * wc + (d shr 8 and 255) * wd
        b = (a and 255) * wa + (bb and 255) * wb + (c and 255) * wc + (d and 255) * wd
    }
}
