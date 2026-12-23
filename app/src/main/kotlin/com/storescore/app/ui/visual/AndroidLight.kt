package com.storescore.app.ui.visual

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.PathParser
import com.storescore.app.R
import kotlin.math.roundToInt

// Everything the pictures need from Android. The desktop module has the same names in DesktopLight.kt.

internal typealias Picture = Bitmap
internal fun newPicture(width: Int, height: Int): Picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
internal fun Picture.fill(pixels: IntArray, width: Int, height: Int) = setPixels(pixels, 0, width, 0, 0, width, height)
internal fun Picture.opaque() = setHasAlpha(false)
internal fun Picture.asImage(): ImageBitmap = asImageBitmap()

@Composable
internal fun OpenTextures() { LocalContext.current.let { c -> remember(c) { LightTextures.attach(c); true } } }

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun runsLightProgram(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** The screen's own density already keeps the moving picture small enough. */
internal const val MOVING_PIXELS = Float.MAX_VALUE

/** Milliseconds between two pictures of moving light: about thirty in a second. */
internal fun lightPause() = 26L

/** One window's program with its brush. Made only where [runsLightProgram]. */
@SuppressLint("NewApi")
internal class LightShader(kind: Int) {
    private val program = LightProgram.compile(kind)
    private val brush = ShaderBrush(program)
    fun brush(v: LightView, width: Float, height: Float): ShaderBrush { LightProgram.set(program, v, width, height); return brush }
}

/** The pictures the light is computed from. Loaded once and kept: about 0.9 MB for each window in use. */
internal object LightTextures {
    private lateinit var resources: android.content.res.Resources
    private val windows = HashMap<Int, Bitmap>()
    private val fields = HashMap<Int, IntArray>()
    private val shaders = HashMap<Int, BitmapShader>()

    const val NOISE = 128
    const val WIDTH = 448
    const val HEIGHT = 512

    fun attach(context: Context) { if (!::resources.isInitialized) resources = context.applicationContext.resources }

    private fun load(id: Int): Bitmap = BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false })!!
    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    val noise: IntArray by lazy { pixels(load(R.drawable.light_noise)) }
    @Synchronized fun window(v: LightView): IntArray { val id = v.windowId(); return fields.getOrPut(id) { pixels(windows.getOrPut(id) { load(id) }) } }

    @get:RequiresApi(Build.VERSION_CODES.TIRAMISU)
    val noiseShader: BitmapShader @Synchronized get() = shaders.getOrPut(R.drawable.light_noise) { LightProgram.buffer(load(R.drawable.light_noise), Shader.TileMode.REPEAT) }
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    @Synchronized fun windowShader(v: LightView): BitmapShader { val id = v.windowId(); return shaders.getOrPut(id) { LightProgram.buffer(windows.getOrPut(id) { load(id) }, Shader.TileMode.CLAMP) } }
}

/** [LightText] on Android's graphics chip. */
internal object LightProgram {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun compile(kind: Int) = RuntimeShader(LightText.source(kind))

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun set(s: RuntimeShader, v: LightView, width: Float, height: Float) {
        LightText.uniforms(v, width, height, object : Uniforms {
            override fun invoke(name: String, a: Float) = s.setFloatUniform(name, a)
            override fun invoke(name: String, a: Float, b: Float) = s.setFloatUniform(name, a, b)
            override fun invoke(name: String, a: Float, b: Float, c: Float) = s.setFloatUniform(name, a, b, c)
        })
        s.setInputBuffer("tn", LightTextures.noiseShader); s.setInputBuffer("tg", LightTextures.windowShader(v))
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun buffer(b: Bitmap, tile: Shader.TileMode) = BitmapShader(b, tile, tile).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
}

/** Where res/raw/instruments.txt is read from. */
internal typealias DrawingsFile = Context
@Composable internal fun drawingsFile(): DrawingsFile = LocalContext.current
internal fun drawingsText(file: DrawingsFile): String = file.resources.openRawResource(R.raw.instruments).bufferedReader().use { it.readText() }
internal fun pathOf(data: String): Path = PathParser.createPathFromPathData(data)!!.asComposePath()

/** Older versions cannot blur on the graphics chip and would drop the shadow altogether. */
internal fun Paint.blur(radius: Float) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) asFrameworkPaint().maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) }

internal fun Color.turned(degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt(), hsv)
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}
