package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.deltaEOk
import kotlin.math.pow

/**
 * The maths behind a camera reading, kept apart from the camera so it can be tested: the mean
 * of a window of RGBA pixels taken in linear light, a rolling average over frames with a
 * measure of how steady it is, and white-card balance by per-channel gains (von Kries in
 * linear sRGB). A balanced reading is "balanced to your white card", not a calibrated value.
 */
object CameraMaths {
    private val toLinear = DoubleArray(256) { i ->
        val v = i / 255.0
        if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    /**
     * Mean colour, in linear sRGB, of the [size]×[size] window centred on ([cx], [cy]) in an
     * RGBA_8888 buffer with [rowStride] bytes per row. Returns three linear channels.
     */
    fun windowMean(rgba: ByteArray, width: Int, height: Int, rowStride: Int, cx: Int, cy: Int, size: Int): DoubleArray {
        val half = size / 2
        val x0 = (cx - half).coerceIn(0, width - 1); val x1 = (cx + half).coerceIn(0, width - 1)
        val y0 = (cy - half).coerceIn(0, height - 1); val y1 = (cy + half).coerceIn(0, height - 1)
        var r = 0.0; var g = 0.0; var b = 0.0; var n = 0
        for (y in y0..y1) {
            val row = y * rowStride
            for (x in x0..x1) {
                val i = row + x * 4
                if (i + 2 >= rgba.size) continue
                r += toLinear[rgba[i].toInt() and 0xFF]
                g += toLinear[rgba[i + 1].toInt() and 0xFF]
                b += toLinear[rgba[i + 2].toInt() and 0xFF]
                n++
            }
        }
        if (n == 0) return doubleArrayOf(0.0, 0.0, 0.0)
        return doubleArrayOf(r / n, g / n, b / n)
    }

    /**
     * The window [windowMean] reads, as a grid to look at: at most [cells]×[cells] opaque sRGB
     * ARGB ints, each the linear-light mean of the pixels it covers, turned upright by
     * [rotation] degrees clockwise (a camera frame's rotationDegrees). Averaging the cells gives
     * the same colour as [windowMean] when the window divides evenly.
     */
    fun windowCells(rgba: ByteArray, width: Int, height: Int, rowStride: Int, cx: Int, cy: Int, size: Int, cells: Int, rotation: Int = 0): Cells {
        val half = size / 2
        val x0 = (cx - half).coerceIn(0, width - 1); val x1 = (cx + half).coerceIn(0, width - 1)
        val y0 = (cy - half).coerceIn(0, height - 1); val y1 = (cy + half).coerceIn(0, height - 1)
        val mw = x1 - x0 + 1; val mh = y1 - y0 + 1
        val n = minOf(cells.coerceAtLeast(1), mw, mh)
        val grid = IntArray(n * n)
        for (j in 0 until n) for (i in 0 until n) {
            var r = 0.0; var g = 0.0; var b = 0.0; var k = 0
            for (y in y0 + j * mh / n until y0 + (j + 1) * mh / n) {
                val row = y * rowStride
                for (x in x0 + i * mw / n until x0 + (i + 1) * mw / n) {
                    val p = row + x * 4
                    if (p + 2 >= rgba.size) continue
                    r += toLinear[rgba[p].toInt() and 0xFF]; g += toLinear[rgba[p + 1].toInt() and 0xFF]; b += toLinear[rgba[p + 2].toInt() and 0xFF]
                    k++
                }
            }
            grid[j * n + i] = if (k == 0) 0xFF000000.toInt() else encode(r / k, g / k, b / k)
        }
        val up = IntArray(n * n)
        for (v in 0 until n) for (u in 0 until n) {
            // Where upright cell (u, v) sits in the frame as the sensor delivered it.
            val (x, y) = when (((rotation % 360) + 360) % 360) {
                90 -> v to n - 1 - u
                180 -> n - 1 - u to n - 1 - v
                270 -> n - 1 - v to u
                else -> u to v
            }
            up[v * n + u] = grid[y * n + x]
        }
        return Cells(n, up, maxOf(mw, mh))
    }

    /**
     * Relative luminance, 0 to 1 in linear light, of part of an RGBA_8888 frame, for choosing
     * what reads over it. The part is given as fractions of the frame turned upright by
     * [rotation] degrees clockwise (a camera frame's rotationDegrees), so it can come straight
     * from where something is drawn over the preview. Every [step]th pixel each way is read;
     * null when the part holds none.
     */
    fun areaLuminance(
        rgba: ByteArray, width: Int, height: Int, rowStride: Int,
        left: Float, top: Float, right: Float, bottom: Float, rotation: Int = 0, step: Int = 4,
    ): Double? {
        // The same part, in the frame as the sensor delivered it.
        val (l, r, t, b) = when (((rotation % 360) + 360) % 360) {
            90 -> floatArrayOf(top, bottom, 1 - right, 1 - left)
            180 -> floatArrayOf(1 - right, 1 - left, 1 - bottom, 1 - top)
            270 -> floatArrayOf(1 - bottom, 1 - top, left, right)
            else -> floatArrayOf(left, right, top, bottom)
        }
        val x0 = (l.coerceIn(0f, 1f) * width).toInt(); val x1 = (r.coerceIn(0f, 1f) * width).toInt()
        val y0 = (t.coerceIn(0f, 1f) * height).toInt(); val y1 = (b.coerceIn(0f, 1f) * height).toInt()
        val s = step.coerceAtLeast(1)
        var sum = 0.0; var n = 0
        for (y in y0 until y1 step s) {
            val row = y * rowStride
            for (x in x0 until x1 step s) {
                val i = row + x * 4
                if (i + 2 >= rgba.size) continue
                sum += 0.2126 * toLinear[rgba[i].toInt() and 0xFF] + 0.7152 * toLinear[rgba[i + 1].toInt() and 0xFF] + 0.0722 * toLinear[rgba[i + 2].toInt() and 0xFF]
                n++
            }
        }
        return if (n == 0) null else sum / n
    }

    private fun encode(r: Double, g: Double, b: Double): Int {
        fun ch(v: Double) = (Convert.linearToSrgb(v.coerceIn(0.0, 1.0)) * 255.0 + 0.5).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** Same as [windowMean], for ARGB ints such as a bitmap's pixels. */
    fun windowMean(argb: IntArray, width: Int, height: Int, cx: Int, cy: Int, size: Int): DoubleArray {
        val half = size / 2
        var r = 0.0; var g = 0.0; var b = 0.0; var n = 0
        for (y in (cy - half).coerceIn(0, height - 1)..(cy + half).coerceIn(0, height - 1)) {
            for (x in (cx - half).coerceIn(0, width - 1)..(cx + half).coerceIn(0, width - 1)) {
                val p = argb[y * width + x]
                r += toLinear[(p shr 16) and 0xFF]; g += toLinear[(p shr 8) and 0xFF]; b += toLinear[p and 0xFF]
                n++
            }
        }
        if (n == 0) return doubleArrayOf(0.0, 0.0, 0.0)
        return doubleArrayOf(r / n, g / n, b / n)
    }

    /**
     * Gains that turn [white], the card as the camera saw it, neutral while keeping its
     * brightness. Null when the reading is too dark or too coloured to be a white card.
     */
    fun whiteGains(white: DoubleArray): DoubleArray? {
        val y = 0.2126 * white[0] + 0.7152 * white[1] + 0.0722 * white[2]
        if (y < 0.08) return null
        if (white.any { it < 1e-4 }) return null
        val g = DoubleArray(3) { y / white[it] }
        // A card that needs more than a 2.5× correction on any channel is not white.
        if (g.any { it > 2.5 || it < 0.4 }) return null
        return g
    }

    /** Balances a whole picture's ARGB pixels in place, each to the colour [colour] gives its reading with [gains]. */
    fun balance(argb: IntArray, gains: DoubleArray) {
        val to = Array(3) { c -> IntArray(256) { v -> encode(toLinear[v] * gains[c], 0.0, 0.0) shr 16 and 0xFF } }
        for (i in argb.indices) {
            val p = argb[i]
            argb[i] = (p and 0xFF000000.toInt()) or (to[0][p shr 16 and 0xFF] shl 16) or (to[1][p shr 8 and 0xFF] shl 8) or to[2][p and 0xFF]
        }
    }

    /** A linear reading as a colour, with [gains] applied when the reading is balanced. */
    fun colour(linear: DoubleArray, gains: DoubleArray? = null): Colour {
        val l = if (gains == null) linear else DoubleArray(3) { linear[it] * gains[it] }
        return Colour(Space.SRGB_LINEAR, l[0].coerceIn(0.0, 1.0), l[1].coerceIn(0.0, 1.0), l[2].coerceIn(0.0, 1.0)).to(Space.SRGB)
    }
}

/**
 * A sample window drawn as [side]×[side] cells, row by row, as opaque ARGB; [pixels] is how many
 * frame pixels the window spans on a side.
 */
class Cells(val side: Int, val argb: IntArray, val pixels: Int)

/**
 * The last [capacity] readings, averaged in linear light, and how steady they are: 1 when the
 * readings agree to under a just-noticeable difference, falling toward 0 as they spread.
 */
class Rolling(val capacity: Int) {
    private val buf = ArrayDeque<DoubleArray>()

    fun add(linear: DoubleArray) {
        buf.addLast(linear)
        while (buf.size > capacity.coerceAtLeast(1)) buf.removeFirst()
    }

    fun clear() = buf.clear()

    val size: Int get() = buf.size

    /** The readings held, oldest first, as linear channels. */
    fun readings(): List<DoubleArray> = buf.toList()

    fun mean(): DoubleArray {
        if (buf.isEmpty()) return doubleArrayOf(0.0, 0.0, 0.0)
        val o = DoubleArray(3)
        for (v in buf) for (i in 0..2) o[i] += v[i]
        for (i in 0..2) o[i] /= buf.size
        return o
    }

    /** 0 to 1: how full the window is, times how tightly the readings sit around their mean. */
    fun steadiness(): Double {
        if (buf.isEmpty()) return 0.0
        val m = CameraMaths.colour(mean())
        val spread = buf.maxOf { deltaEOk(CameraMaths.colour(it), m) }
        val fill = buf.size.toDouble() / capacity.coerceAtLeast(1)
        val tight = (1.0 - (spread - 0.01) / 0.04).coerceIn(0.0, 1.0)
        return fill * tight
    }
}
