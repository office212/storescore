package com.storescore.app.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.vector.PathParser
import com.storescore.app.R
import com.storescore.app.platform.Files
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

// The same names as in AndroidLight.kt, on Skia, which also draws the rest of the window.

internal typealias Picture = Bitmap
private fun info(width: Int, height: Int, alpha: ColorAlphaType) = ImageInfo(width, height, ColorType.BGRA_8888, alpha, ColorSpace.sRGB)
internal fun newPicture(width: Int, height: Int): Picture = Bitmap().apply { allocPixels(info(width, height, ColorAlphaType.UNPREMUL)) }
internal fun Picture.fill(pixels: IntArray, width: Int, height: Int) { installPixels(info(width, height, ColorAlphaType.UNPREMUL), bytes(pixels, width * height), width * 4) }
internal fun Picture.opaque() { setAlphaType(ColorAlphaType.OPAQUE) }
internal fun Picture.asImage(): ImageBitmap = asComposeImageBitmap()

/** ARGB numbers in the order of a little-endian machine are blue, green, red, alpha in memory. */
private fun bytes(pixels: IntArray, n: Int): ByteArray = ByteArray(n * 4).also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels, 0, n) }

@Composable
internal fun OpenTextures() = Unit

/** Set by the window: without a graphics chip the light is painted in slow steps, as on older phones. */
object Graphics { var shaded by mutableStateOf(false) }
internal fun runsLightProgram(): Boolean = Graphics.shaded

/** A window can fill a monitor of eight million pixels. The light is soft, so a tenth of them is enough, and the cheapest chip keeps up. */
internal const val MOVING_PIXELS = 800_000f

/** Milliseconds between two pictures of moving light. Without a graphics chip every one of them costs the processor the whole window. */
internal fun lightPause() = if (Graphics.shaded) 26L else 80L

internal class LightShader(kind: Int) {
    private val builder = RuntimeShaderBuilder(RuntimeEffect.makeForShader(LightText.source(kind)))
    private val uniforms = object : Uniforms {
        override fun invoke(name: String, a: Float) = builder.uniform(name, a)
        override fun invoke(name: String, a: Float, b: Float) = builder.uniform(name, a, b)
        override fun invoke(name: String, a: Float, b: Float, c: Float) = builder.uniform(name, a, b, c)
    }
    private var window = 0

    fun brush(v: LightView, width: Float, height: Float): ShaderBrush {
        if (window != v.windowId()) {
            window = v.windowId()
            builder.child("tn", LightTextures.noiseShader); builder.child("tg", LightTextures.windowShader(v))
        }
        LightText.uniforms(v, width, height, uniforms)
        return ShaderBrush(builder.makeShader())
    }
}

/** The pictures the light is computed from. Loaded once and kept: about 0.9 MB for each window in use. */
internal object LightTextures {
    private val fields = HashMap<Int, IntArray>()
    private val shaders = HashMap<Int, Shader>()

    const val NOISE = 128
    const val WIDTH = 448
    const val HEIGHT = 512

    private fun load(id: Int): IntArray {
        val image = Image.makeFromEncoded(Files.resource(id).use { it.readBytes() })
        val b = Bitmap().apply { allocPixels(info(image.width, image.height, ColorAlphaType.UNPREMUL)) }
        check(image.readPixels(b))
        val raw = b.readPixels()!!
        return IntArray(raw.size / 4).also { ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(it) }
    }

    private fun shader(pixels: IntArray, width: Int, height: Int, tile: FilterTileMode): Shader =
        Image.makeRaster(info(width, height, ColorAlphaType.OPAQUE), bytes(pixels, pixels.size), width * 4).makeShader(tile, tile, SamplingMode.LINEAR)

    val noise: IntArray by lazy { load(R.drawable.light_noise) }
    @Synchronized fun window(v: LightView): IntArray { val id = v.windowId(); return fields.getOrPut(id) { load(id) } }

    val noiseShader: Shader @Synchronized get() = shaders.getOrPut(R.drawable.light_noise) { shader(noise, NOISE, NOISE, FilterTileMode.REPEAT) }
    @Synchronized fun windowShader(v: LightView): Shader = shaders.getOrPut(v.windowId()) { shader(window(v), WIDTH, HEIGHT, FilterTileMode.CLAMP) }
}

/** Where raw/instruments.txt is read from: always the program itself. */
internal typealias DrawingsFile = Unit
@Composable internal fun drawingsFile(): DrawingsFile = Unit
internal fun drawingsText(@Suppress("unused") file: DrawingsFile): String = Files.resource(R.raw.instruments).bufferedReader().use { it.readText() }
internal fun pathOf(data: String): Path = PathParser().parsePathString(data).toPath()

/** Android gives the reach of the blur, Skia wants its standard deviation; this is Android's own conversion. */
internal fun Paint.blur(radius: Float) { asFrameworkPaint().maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, radius * 0.57735f + 0.5f) }

internal fun Color.turned(degrees: Float): Color {
    val hi = maxOf(red, green, blue); val lo = minOf(red, green, blue); val d = hi - lo
    if (d == 0f) return copy(alpha = 1f)
    val h = 60f * when (hi) { red -> ((green - blue) / d + 6f) % 6f; green -> (blue - red) / d + 2f; else -> (red - green) / d + 4f }
    return Color.hsv((h + degrees + 360f) % 360f, abs(d / hi).coerceIn(0f, 1f), hi)
}
