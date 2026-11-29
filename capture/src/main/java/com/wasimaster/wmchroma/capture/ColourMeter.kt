package com.wasimaster.wmchroma.capture

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.wasimaster.wmchroma.engine.image.CameraMaths
import com.wasimaster.wmchroma.engine.image.Cells

/**
 * Reads the colour under the reticle from each camera frame. Frames arrive as RGBA_8888 (asked
 * for on the analysis use case, so CameraX does the YUV conversion with the camera's own
 * range and matrix), and the window is averaged in linear light.
 *
 * [onReading] gets three linear sRGB channels per frame. [onSample] gets the window itself, as
 * cells to draw, with the upright frame's size so the window can be drawn to scale over the
 * preview. A frozen frame, when asked for with [freeze], comes to [onFrozen] upright, as a
 * software bitmap.
 *
 * Every few frames [onBackdrop] gets the relative luminance behind each of [backdrops], so what
 * is drawn over the preview can pick ink that reads on it.
 */
class ColourMeter(
    private val window: () -> Int,
    private val onReading: (DoubleArray) -> Unit,
    private val onFrozen: (Bitmap) -> Unit,
    private val onSample: ((Sample) -> Unit)? = null,
    private val onBackdrop: ((DoubleArray) -> Unit)? = null,
) : ImageAnalysis.Analyzer {
    /** The sample window as cells, and the frame it came from, both upright. */
    class Sample(val cells: Cells, val frameWidth: Int, val frameHeight: Int)

    /** Parts of the upright frame, as fractions of its width and height, for [onBackdrop]. */
    @Volatile var backdrops: List<RectF> = emptyList()

    @Volatile private var wantFrame = false
    private var frames = 0

    fun freeze() {
        wantFrame = true
    }

    override fun analyze(image: ImageProxy) {
        image.use { img ->
            val plane = img.planes.firstOrNull() ?: return
            val buf = plane.buffer
            val bytes = ByteArray(buf.remaining())
            buf.get(bytes)
            buf.rewind()
            // The sample window is a share of the frame's short side, so it covers the same
            // part of the scene at any analysis resolution.
            val short = minOf(img.width, img.height)
            val size = (window() * short / 480).coerceAtLeast(1)
            val linear = CameraMaths.windowMean(bytes, img.width, img.height, plane.rowStride, img.width / 2, img.height / 2, size)
            onReading(linear)
            onSample?.let { send ->
                val rot = img.imageInfo.rotationDegrees
                val cells = CameraMaths.windowCells(bytes, img.width, img.height, plane.rowStride, img.width / 2, img.height / 2, size, CELLS, rot)
                val turned = rot % 180 != 0
                send(Sample(cells, if (turned) img.height else img.width, if (turned) img.width else img.height))
            }
            val areas = backdrops
            if (onBackdrop != null && areas.isNotEmpty() && frames++ % BACKDROP_EVERY == 0) {
                val rot = img.imageInfo.rotationDegrees
                onBackdrop.invoke(DoubleArray(areas.size) { i ->
                    val a = areas[i]
                    CameraMaths.areaLuminance(bytes, img.width, img.height, plane.rowStride, a.left, a.top, a.right, a.bottom, rot) ?: -1.0
                })
            }
            if (wantFrame) {
                wantFrame = false
                val bmp = img.toBitmap()
                val rot = img.imageInfo.rotationDegrees
                val upright = if (rot == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
                onFrozen(upright.copy(Bitmap.Config.ARGB_8888, false))
            }
        }
    }

    private companion object {
        /** Cells a side at most: enough to see texture in the window, few enough to draw each frame. */
        const val CELLS = 9
        /** Frames between backdrop readings: often enough to follow a pan, rarely enough to cost nothing. */
        const val BACKDROP_EVERY = 4
    }
}
