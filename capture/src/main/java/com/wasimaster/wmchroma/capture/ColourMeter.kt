package com.wasimaster.wmchroma.capture

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.wasimaster.wmchroma.engine.image.CameraMaths

/**
 * Reads the colour under the reticle from each camera frame. Frames arrive as RGBA_8888 (asked
 * for on the analysis use case, so CameraX does the YUV conversion with the camera's own
 * range and matrix), and the window is averaged in linear light.
 *
 * [onReading] gets three linear sRGB channels per frame. A frozen frame, when asked for with
 * [freeze], comes to [onFrozen] upright, as a software bitmap.
 */
class ColourMeter(
    private val window: () -> Int,
    private val onReading: (DoubleArray) -> Unit,
    private val onFrozen: (Bitmap) -> Unit,
) : ImageAnalysis.Analyzer {
    @Volatile private var wantFrame = false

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
            if (wantFrame) {
                wantFrame = false
                val bmp = img.toBitmap()
                val rot = img.imageInfo.rotationDegrees
                val upright = if (rot == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
                onFrozen(upright.copy(Bitmap.Config.ARGB_8888, false))
            }
        }
    }
}
