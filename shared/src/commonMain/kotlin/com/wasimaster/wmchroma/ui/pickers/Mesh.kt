package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.VertexMode
import kotlin.math.roundToInt

/**
 * Android's `drawBitmapMesh`: [bitmap] cut into [cols] by [rows] pieces, with the corner at
 * column `i` and row `j` moved to the x and y in [mesh] from `(j * (cols + 1) + i) * 2`.
 */
internal fun DrawScope.drawMesh(bitmap: ImageBitmap, cols: Int, rows: Int, mesh: FloatArray, alpha: Float) {
    val across = cols + 1
    val texture = FloatArray(across * (rows + 1) * 2)
    val indices = ShortArray(cols * rows * 6)
    var n = 0
    for (j in 0..rows) for (i in 0..cols) {
        val a = j * across + i
        texture[a * 2] = i * bitmap.width.toFloat() / cols
        texture[a * 2 + 1] = j * bitmap.height.toFloat() / rows
        if (i < cols && j < rows) {
            for (v in intArrayOf(a, a + 1, a + across, a + 1, a + across + 1, a + across)) indices[n++] = v.toShort()
        }
    }
    val shader = bitmap.asSkiaBitmap().makeShader(
        FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE), null,
    )
    val paint = Paint().apply {
        this.shader = shader
        this.alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
    }
    drawContext.canvas.skiaCanvas.drawVertices(VertexMode.TRIANGLES, mesh, null, texture, indices, BlendMode.SRC_OVER, paint)
}

/** Triangles with a colour at each corner, smoothed between them, as Android's `drawVertices`. */
internal fun DrawScope.drawTriangles(xy: FloatArray, colours: IntArray, indices: ShortArray) {
    // Android wants as many colours as there are coordinates and reads the first half; Skia wants
    // one for each corner and no more.
    val corners = if (colours.size == xy.size / 2) colours else colours.copyOf(xy.size / 2)
    // DST keeps the corners' own colours and leaves the paint's out.
    drawContext.canvas.skiaCanvas.drawVertices(VertexMode.TRIANGLES, xy, corners, null, indices, BlendMode.DST, Paint().apply { isAntiAlias = true })
}
