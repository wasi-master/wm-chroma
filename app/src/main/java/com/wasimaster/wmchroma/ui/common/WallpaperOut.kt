package com.wasimaster.wmchroma.ui.common

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.art.PixelSize
import com.wasimaster.wmchroma.engine.art.Scene
import com.wasimaster.wmchroma.engine.art.Shape
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Home
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Smartphone
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlin.random.Random

/** The screen's size in pixels, held upright: what a wallpaper is drawn at. */
fun screenPixels(context: Context): Pair<Int, Int> {
    val wm = context.getSystemService(WindowManager::class.java)
    val (w, h) = if (Build.VERSION.SDK_INT >= 30 && wm != null) {
        wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
    } else {
        val m = android.util.DisplayMetrics()
        @Suppress("DEPRECATION") wm?.defaultDisplay?.getRealMetrics(m)
        m.widthPixels to m.heightPixels
    }
    val short = minOf(w, h).coerceIn(480, 2160); val long = maxOf(w, h).coerceIn(800, 4096)
    return short to long
}

/** This device's screen in pixels, which a wallpaper is made for unless another size is chosen. */
fun deviceSize(context: Context): PixelSize = screenPixels(context).let { (w, h) -> PixelSize(w, h) }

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
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val k = maxOf(w.toDouble(), h / scene.aspect).toFloat()
    val tall = (k * scene.aspect).toFloat()
    c.save()
    c.translate((w - k) / 2, (h - tall) / 2)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (s in scene.shapes) {
        paint.shader = null
        when (s) {
            is Shape.Fill -> c.drawColor(s.colour.toArgb())
            is Shape.Poly -> {
                val p = Path()
                val pts = s.points
                p.moveTo((pts[0] * k).toFloat(), (pts[1] * k).toFloat())
                var i = 2
                while (i + 1 < pts.size) { p.lineTo((pts[i] * k).toFloat(), (pts[i + 1] * k).toFloat()); i += 2 }
                p.close()
                paint.color = s.colour.toArgb()
                c.drawPath(p, paint)
            }
            is Shape.Disc -> {
                val argb = s.colour.toArgb()
                val cx = (s.x * k).toFloat(); val cy = (s.y * k).toFloat(); val r = (s.r * k).toFloat().coerceAtLeast(1f)
                if (s.soft <= 0.0) {
                    paint.color = argb
                } else {
                    // Full colour out to where the softening starts, then down to nothing at the edge,
                    // in steps eased so the fade has no hard ring.
                    val inner = (1 - s.soft).toFloat().coerceIn(0f, 0.99f)
                    val stops = 6
                    val colours = IntArray(stops + 1) { i ->
                        val t = i.toFloat() / stops
                        val a = (1 - t * t * (3 - 2 * t))
                        (((argb ushr 24) * a).toInt() shl 24) or (argb and 0xFFFFFF)
                    }
                    val at = FloatArray(stops + 1) { i -> inner + (1 - inner) * i / stops }
                    paint.shader = RadialGradient(cx, cy, r, intArrayOf(argb) + colours, floatArrayOf(0f) + at, Shader.TileMode.CLAMP)
                    paint.color = android.graphics.Color.BLACK
                }
                c.drawCircle(cx, cy, r, paint)
            }
            is Shape.Linear -> {
                // Sampled in OKLab, so the blend between stops does not go grey the way sRGB would.
                val n = 16
                val stops = s.stops
                val colours = IntArray(n) { i ->
                    val t = i.toDouble() / (n - 1) * (stops.size - 1)
                    val j = t.toInt().coerceAtMost(stops.size - 2).coerceAtLeast(0)
                    if (stops.size == 1) stops[0].toArgb() else Mix.lerp(stops[j], stops[j + 1], t - j, Space.OKLAB).toArgb()
                }
                paint.shader = LinearGradient((s.x0 * k).toFloat(), (s.y0 * k).toFloat(), (s.x1 * k).toFloat(), (s.y1 * k).toFloat(), colours, null, Shader.TileMode.CLAMP)
                // A pixel over on each side, so rounding leaves no faint line along an edge.
                c.drawRect(-1f, -1f, k + 1, tall + 1, paint)
            }
            is Shape.Vertices -> {
                val verts = FloatArray(s.xs.size * 2) { if (it % 2 == 0) s.xs[it / 2] * k else s.ys[it / 2] * k }
                c.drawVertices(Canvas.VertexMode.TRIANGLES, verts.size, verts, 0, null, 0, s.argb, 0, s.indices, 0, s.indices.size, paint)
            }
        }
    }
    c.restore()
    if (grain) {
        val g = Paint().apply { shader = BitmapShader(grainTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), g)
    }
    return b
}

fun Bitmap.png(): ByteArray = ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

/** Which screens a wallpaper goes on: WallpaperManager's flags. */
enum class WallpaperTarget(val flags: Int, val label: Int) {
    HOME(WallpaperManager.FLAG_SYSTEM, R.string.wall_set_home),
    LOCK(WallpaperManager.FLAG_LOCK, R.string.wall_set_lock),
    BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK, R.string.wall_set_both),
}

/** Puts [bitmap] on the screens in [target]; false when the phone does not allow it. Slow: call off the main thread. */
fun applyWallpaper(context: Context, bitmap: Bitmap, target: WallpaperTarget): Boolean = runCatching {
    val wm = WallpaperManager.getInstance(context)
    if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) return false
    wm.setBitmap(bitmap, null, true, target.flags)
    true
}.getOrDefault(false)

/** Asks which screens a wallpaper should go on. [note] says what to know first, if anything. */
@Composable
fun WallpaperTargetDialog(onDismiss: () -> Unit, note: String? = null, onPick: (WallpaperTarget) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wall_set_title)) },
        text = {
            Column {
                if (note != null) Text(note)
                for (t in WallpaperTarget.entries) ListItem(
                    headlineContent = { Text(stringResource(t.label)) },
                    leadingContent = {
                        Icon(
                            when (t) { WallpaperTarget.HOME -> Icons.Outlined.Home; WallpaperTarget.LOCK -> Icons.Outlined.Lock; WallpaperTarget.BOTH -> Icons.Outlined.Smartphone },
                            null,
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { onDismiss(); onPick(t) },
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
