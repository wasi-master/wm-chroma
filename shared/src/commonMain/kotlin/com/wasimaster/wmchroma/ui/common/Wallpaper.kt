package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.wasimaster.wmchroma.compat.Bitmap
import com.wasimaster.wmchroma.compat.Context
import com.wasimaster.wmchroma.compat.asImageBitmap
import com.wasimaster.wmchroma.compat.displayPixels
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.art.PixelSize
import com.wasimaster.wmchroma.engine.art.Scene
import com.wasimaster.wmchroma.engine.art.Shape
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.ui.files.drawPicture
import com.wasimaster.wmchroma.ui.pickers.drawTriangles
import kotlin.math.roundToInt
import kotlin.random.Random

// The phone's Wallpaper.kt and WallpaperOut.kt: the same pictures, drawn with Compose. Reading
// and setting the system's own wallpaper is left to the phone.

@Suppress("UNUSED_PARAMETER")
fun wallpaperColours(context: Context): List<Colour> = emptyList()

/** A tall phone's screen in pixels, for a phone's home and lock screens. */
@Suppress("UNUSED_PARAMETER")
fun screenPixels(context: Context): Pair<Int, Int> = 1440 to 3200

/**
 * This device's own screen in pixels, which a wallpaper is made for unless another size is
 * chosen. A tall phone's where it cannot be read.
 */
fun deviceSize(context: Context): PixelSize {
    val (w, h) = displayPixels()?.takeIf { minOf(it.first, it.second) >= 240 } ?: screenPixels(context)
    return PixelSize(w, h)
}

/** Draws [content] at the sizes it would have on a phone whose screen is [w] pixels across. */
@Composable
fun PhoneDensity(w: Int, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides remember(w) { Density(w / 411f) }, content = content)
}

/** A fine grey grain, a tile to repeat over a picture: breaks up banding in smooth blends. */
private val grainTile: Bitmap by lazy {
    val n = 128
    val rnd = Random(11)
    val px = IntArray(n * n) {
        val v = rnd.nextInt(256)
        (rnd.nextInt(10, 22) shl 24) or (v shl 16) or (v shl 8) or v
    }
    Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
}

/**
 * Draws [scene] [w] pixels wide, with [grain] over it if asked. Its height follows its aspect
 * unless [h] says otherwise; then the scene fills the picture and what does not fit is cut
 * evenly from both sides.
 */
fun drawScene(scene: Scene, w: Int, grain: Boolean = false, h: Int = (w * scene.aspect).roundToInt().coerceAtLeast(1)): Bitmap {
    val k = maxOf(w.toDouble(), h / scene.aspect).toFloat()
    val tall = (k * scene.aspect).toFloat()
    // All of the scene, and a pixel over on each side, so rounding leaves no faint line along an edge.
    val corner = Offset(-1f, -1f)
    val whole = Size(k + 2, tall + 2)
    return Bitmap(drawPicture(w, h) {
        // Shapes side by side each soften the edge they share, which left alone is a little
        // see-through. Templates with no ground of their own need something solid behind them.
        scene.shapes.firstOrNull()?.let { drawRect(Color(it.colour.toArgb()).copy(alpha = 1f)) }
        translate((w - k) / 2, (h - tall) / 2) { for (s in scene.shapes) when (s) {
            is Shape.Fill -> drawRect(Color(s.colour.toArgb()), corner, whole)
            is Shape.Poly -> {
                val p = Path()
                val pts = s.points
                p.moveTo((pts[0] * k).toFloat(), (pts[1] * k).toFloat())
                var i = 2
                while (i + 1 < pts.size) { p.lineTo((pts[i] * k).toFloat(), (pts[i + 1] * k).toFloat()); i += 2 }
                p.close()
                drawPath(p, Color(s.colour.toArgb()))
            }
            is Shape.Disc -> {
                val argb = s.colour.toArgb()
                val centre = Offset((s.x * k).toFloat(), (s.y * k).toFloat())
                val r = (s.r * k).toFloat().coerceAtLeast(1f)
                if (s.soft <= 0.0) drawCircle(Color(argb), r, centre) else {
                    // Full colour out to where the softening starts, then down to nothing at the edge,
                    // in steps eased so the fade has no hard ring.
                    val inner = (1 - s.soft).toFloat().coerceIn(0f, 0.99f)
                    val stops = 6
                    val fade = Array(stops + 1) { i ->
                        val t = i.toFloat() / stops
                        val a = (1 - t * t * (3 - 2 * t))
                        inner + (1 - inner) * t to Color((((argb ushr 24) * a).toInt() shl 24) or (argb and 0xFFFFFF))
                    }
                    drawCircle(Brush.radialGradient(0f to Color(argb), *fade, center = centre, radius = r, tileMode = TileMode.Clamp), r, centre)
                }
            }
            is Shape.Linear -> {
                // Sampled in OKLab, so the blend between stops does not go grey the way sRGB would.
                val n = 16
                val stops = s.stops
                val colours = List(n) { i ->
                    val t = i.toDouble() / (n - 1) * (stops.size - 1)
                    val j = t.toInt().coerceAtMost(stops.size - 2).coerceAtLeast(0)
                    Color(if (stops.size == 1) stops[0].toArgb() else Mix.lerp(stops[j], stops[j + 1], t - j, Space.OKLAB).toArgb())
                }
                drawRect(Brush.linearGradient(colours, Offset((s.x0 * k).toFloat(), (s.y0 * k).toFloat()), Offset((s.x1 * k).toFloat(), (s.y1 * k).toFloat()), TileMode.Clamp), corner, whole)
            }
            is Shape.Vertices -> drawTriangles(FloatArray(s.xs.size * 2) { if (it % 2 == 0) s.xs[it / 2] * k else s.ys[it / 2] * k }, s.argb, s.indices)
        } }
        if (grain) drawRect(ShaderBrush(ImageShader(grainTile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)))
    })
}
