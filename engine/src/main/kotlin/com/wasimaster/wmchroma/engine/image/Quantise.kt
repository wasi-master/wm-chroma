package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Space
import kotlin.math.cbrt
import kotlin.random.Random

/** A colour found in an image: its centre, how much of the image it covers, and a pixel that shows it. */
data class Cluster(val colour: Colour, val share: Double, val x: Int, val y: Int)

/**
 * Palettes from pictures: k-means in OKLab, where distance follows sight, seeded by k-means++
 * from a fixed random so the same photo always gives the same pins.
 */
object Quantise {
    fun palette(argb: IntArray, w: Int, h: Int, count: Int, maxSamples: Int = 24_000): List<Cluster> {
        require(argb.size >= w * h && count > 0)
        val step = maxOf(1, kotlin.math.sqrt((w.toDouble() * h) / maxSamples).toInt())
        val xs = ArrayList<Int>(); val ys = ArrayList<Int>()
        val pts = ArrayList<DoubleArray>()
        val o = DoubleArray(3)
        var y = step / 2
        while (y < h) {
            var x = step / 2
            while (x < w) {
                val p = argb[y * w + x]
                if ((p ushr 24) >= 128) {
                    oklabOf(p, o)
                    pts += o.copyOf(); xs += x; ys += y
                }
                x += step
            }
            y += step
        }
        if (pts.isEmpty()) return emptyList()
        val k = minOf(count, pts.size)
        val rnd = Random(1)
        val centres = ArrayList<DoubleArray>()
        centres += pts[rnd.nextInt(pts.size)].copyOf()
        val d2 = DoubleArray(pts.size) { Double.MAX_VALUE }
        while (centres.size < k) {
            val last = centres.last()
            var sum = 0.0
            for (i in pts.indices) { d2[i] = minOf(d2[i], dist(pts[i], last)); sum += d2[i] }
            if (sum <= 0) break
            var pick = rnd.nextDouble() * sum
            var chosen = pts.size - 1
            for (i in pts.indices) { pick -= d2[i]; if (pick <= 0) { chosen = i; break } }
            centres += pts[chosen].copyOf()
        }
        val label = IntArray(pts.size)
        for (round in 0 until 16) {
            var moved = false
            for (i in pts.indices) {
                var best = 0; var bd = Double.MAX_VALUE
                for (c in centres.indices) { val d = dist(pts[i], centres[c]); if (d < bd) { bd = d; best = c } }
                if (label[i] != best) { label[i] = best; moved = true }
            }
            val sums = Array(centres.size) { DoubleArray(4) }
            for (i in pts.indices) { val s = sums[label[i]]; s[0] += pts[i][0]; s[1] += pts[i][1]; s[2] += pts[i][2]; s[3] += 1.0 }
            for (c in centres.indices) if (sums[c][3] > 0) centres[c] = doubleArrayOf(sums[c][0] / sums[c][3], sums[c][1] / sums[c][3], sums[c][2] / sums[c][3])
            if (!moved) break
        }
        val counts = IntArray(centres.size)
        for (i in pts.indices) counts[label[i]]++
        // A pin belongs inside its colour, not on an edge where the sample window would mix in a
        // neighbour. Measure, on the sample grid, how far each point is from the nearest point of
        // another colour (or the picture's edge); among points that match the colour well, take
        // the one deepest inside.
        val cols = (w - step / 2 + step - 1) / step
        val rows = (h - step / 2 + step - 1) / step
        val grid = IntArray(cols * rows) { -1 }
        for (i in pts.indices) grid[(ys[i] / step).coerceAtMost(rows - 1) * cols + (xs[i] / step).coerceAtMost(cols - 1)] = i
        val depth = IntArray(cols * rows) { Int.MAX_VALUE }
        val queue = ArrayDeque<Int>()
        for (cell in grid.indices) {
            val i = grid[cell]
            val gx = cell % cols; val gy = cell / cols
            val edge = i < 0 || gx == 0 || gy == 0 || gx == cols - 1 || gy == rows - 1 ||
                listOf(cell - 1, cell + 1, cell - cols, cell + cols).any { n -> grid[n].let { j -> j < 0 || label[j] != label[i] } }
            if (edge) { depth[cell] = 0; queue.addLast(cell) }
        }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val gx = cell % cols; val gy = cell / cols
            for ((nx, ny) in listOf(gx - 1 to gy, gx + 1 to gy, gx to gy - 1, gx to gy + 1)) {
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue
                val n = ny * cols + nx
                if (depth[n] > depth[cell] + 1) { depth[n] = depth[cell] + 1; queue.addLast(n) }
            }
        }
        val cellOf = IntArray(pts.size) { (ys[it] / step).coerceAtMost(rows - 1) * cols + (xs[it] / step).coerceAtMost(cols - 1) }
        val dist = DoubleArray(pts.size) { dist(pts[it], centres[label[it]]) }
        val rep = IntArray(centres.size) { -1 }
        for (c in centres.indices) {
            val members = pts.indices.filter { label[it] == c }
            if (members.isEmpty()) continue
            val best = members.minOf { dist[it] }
            // Close to the centre colour: within a just-noticeable step of the best match.
            val good = members.filter { dist[it] <= best + 0.0004 }.ifEmpty { members }
            rep[c] = good.maxWith(compareBy<Int> { depth[cellOf[it]] }.thenBy { -dist[it] })
        }
        return centres.indices.filter { counts[it] > 0 }.map { c ->
            val cc = centres[c]
            Cluster(Colour(Space.OKLAB, cc[0], cc[1], cc[2]).to(Space.SRGB), counts[c].toDouble() / pts.size, xs[rep[c]], ys[rep[c]])
        }.sortedByDescending { it.share }
    }

    /** The average colour of a square of side [size] centred on (x, y), averaged in linear light. */
    fun sample(argb: IntArray, w: Int, h: Int, x: Int, y: Int, size: Int): Colour? {
        val r = size / 2
        var n = 0
        val acc = DoubleArray(3)
        for (yy in (y - r)..(y + r)) {
            if (yy !in 0 until h) continue
            for (xx in (x - r)..(x + r)) {
                if (xx !in 0 until w) continue
                val p = argb[yy * w + xx]
                acc[0] += Convert.srgbToLinear(((p shr 16) and 0xFF) / 255.0)
                acc[1] += Convert.srgbToLinear(((p shr 8) and 0xFF) / 255.0)
                acc[2] += Convert.srgbToLinear((p and 0xFF) / 255.0)
                n++
            }
        }
        if (n == 0) return null
        return Colour(Space.SRGB_LINEAR, acc[0] / n, acc[1] / n, acc[2] / n).to(Space.SRGB)
    }

    private fun dist(a: DoubleArray, b: DoubleArray): Double {
        val x = a[0] - b[0]; val y = a[1] - b[1]; val z = a[2] - b[2]
        return x * x + y * y + z * z
    }

    private val LUT = DoubleArray(256) { Convert.srgbToLinear(it / 255.0) }

    private fun oklabOf(p: Int, out: DoubleArray) {
        val r = LUT[(p shr 16) and 0xFF]; val g = LUT[(p shr 8) and 0xFF]; val b = LUT[p and 0xFF]
        Convert.mul(Convert.LIN_SRGB_TO_XYZ, r, g, b, out)
        Convert.mul(Convert.XYZ_TO_LMS, out[0], out[1], out[2], out)
        Convert.mul(Convert.LMS_TO_OKLAB, cbrt(out[0]), cbrt(out[1]), cbrt(out[2]), out)
    }
}
