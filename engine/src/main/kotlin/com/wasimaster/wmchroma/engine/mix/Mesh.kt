package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.engine.platform.fixed

/**
 * A mesh gradient: a grid of [cols] by [rows] points, each with a place ([xs], [ys], from 0 to 1
 * across and down) and a colour. Points are stored row by row. Moving a point bends the grid
 * around it; the colour between points is smoothed in OKLab.
 */
class Mesh(val cols: Int, val rows: Int, val xs: DoubleArray, val ys: DoubleArray, val colours: List<Colour>) {
    init {
        require(cols in 2..6 && rows in 2..6) { "grid $cols by $rows" }
        require(xs.size == cols * rows && ys.size == cols * rows && colours.size == cols * rows) { "one place and colour per point" }
    }

    val size get() = cols * rows

    fun moved(i: Int, x: Double, y: Double): Mesh = Mesh(cols, rows, xs.copyOf().also { it[i] = x.coerceIn(0.0, 1.0) }, ys.copyOf().also { it[i] = y.coerceIn(0.0, 1.0) }, colours)

    fun recoloured(i: Int, c: Colour): Mesh = Mesh(cols, rows, xs, ys, colours.toMutableList().also { it[i] = c })

    /**
     * The same points with their colours moved round so that no point keeps the colour it had,
     * where the colours allow it (when one colour fills most points, as few keep it as can).
     */
    fun shuffled(random: kotlin.random.Random = kotlin.random.Random.Default): Mesh {
        fun key(c: Colour) = com.wasimaster.wmchroma.engine.format.Formats.Hex.write(c)
        var best = colours; var bestSame = Int.MAX_VALUE
        repeat(200) {
            val next = colours.shuffled(random)
            val same = next.indices.count { key(next[it]) == key(colours[it]) }
            if (same < bestSame) { best = next; bestSame = same }
            if (same == 0) return Mesh(cols, rows, xs, ys, next)
        }
        return Mesh(cols, rows, xs, ys, best)
    }

    /** One line of text that [parse] reads back: the grid size, then each point's place and colour. */
    fun text(): String = "${cols}x$rows|" + (0 until size).joinToString("|") { "${num(xs[it])},${num(ys[it])},${Formats.Oklch.write(colours[it])}" }

    companion object {
        /** An even grid, coloured from [palette] in turn (or greys when it is empty). */
        fun grid(cols: Int, rows: Int, palette: List<Colour>): Mesh {
            val n = cols * rows
            val fill = palette.ifEmpty { listOf(Colour.White, Colour.Black) }
            return Mesh(
                cols, rows,
                DoubleArray(n) { (it % cols) / (cols - 1.0) },
                DoubleArray(n) { (it / cols) / (rows - 1.0) },
                List(n) { fill[it % fill.size] },
            )
        }

        fun parse(text: String): Mesh? = runCatching {
            val parts = text.split('|')
            val (c, r) = parts[0].split('x').map { it.toInt() }
            val pts = parts.drop(1).map { p ->
                val f = p.split(',', limit = 3)
                Triple(f[0].toDouble(), f[1].toDouble(), Parse.colour(f[2])!!)
            }
            Mesh(c, r, DoubleArray(pts.size) { pts[it].first }, DoubleArray(pts.size) { pts[it].second }, pts.map { it.third })
        }.getOrNull()

        private fun num(v: Double) = fixed(v, 4).trimEnd('0').trimEnd('.')
    }
}

/** Triangles ready to draw: places in the unit square, sRGB colours as ARGB, and three indices per triangle. */
class Tessellation(val xs: FloatArray, val ys: FloatArray, val argb: IntArray, val indices: ShortArray)

/**
 * The mesh cut into small triangles, [sub] by [sub] per cell of the grid. Places and colours
 * follow Catmull-Rom curves through the points, so the surface passes exactly through every
 * point and bends smoothly between them; colours are worked out in OKLab, then clipped to sRGB.
 * Fine enough that drawing each triangle with straight colour blending shows no seams.
 */
fun Mesh.tessellate(sub: Int = 12): Tessellation {
    val w = (cols - 1) * sub + 1
    val h = (rows - 1) * sub + 1
    val lab = colours.map { it.to(Space.OKLAB) }
    val chan = arrayOf(xs, ys, DoubleArray(size) { lab[it].c1 }, DoubleArray(size) { lab[it].c2 }, DoubleArray(size) { lab[it].c3 })
    val vx = FloatArray(w * h); val vy = FloatArray(w * h); val argb = IntArray(w * h)
    val out = DoubleArray(5)
    for (j in 0 until h) for (i in 0 until w) {
        val u = i.toDouble() / sub; val v = j.toDouble() / sub
        for (k in 0 until 5) out[k] = sample(chan[k], u, v)
        val at = j * w + i
        vx[at] = out[0].toFloat(); vy[at] = out[1].toFloat()
        argb[at] = Colour(Space.OKLAB, out[2], out[3], out[4]).toArgb()
    }
    val idx = ShortArray((w - 1) * (h - 1) * 6)
    var n = 0
    for (j in 0 until h - 1) for (i in 0 until w - 1) {
        val a = j * w + i; val b = a + 1; val c = a + w; val d = c + 1
        idx[n++] = a.toShort(); idx[n++] = b.toShort(); idx[n++] = c.toShort()
        idx[n++] = b.toShort(); idx[n++] = d.toShort(); idx[n++] = c.toShort()
    }
    return Tessellation(vx, vy, argb, idx)
}

/** A value on the grid at (u, v), in grid units, by Catmull-Rom across and then down, edges held. */
private fun Mesh.sample(values: DoubleArray, u: Double, v: Double): Double {
    val ci = u.toInt().coerceIn(0, cols - 2); val ri = v.toInt().coerceIn(0, rows - 2)
    val tu = u - ci; val tv = v - ri
    fun at(c: Int, r: Int) = values[r.coerceIn(0, rows - 1) * cols + c.coerceIn(0, cols - 1)]
    fun row(r: Int) = catmull(at(ci - 1, r), at(ci, r), at(ci + 1, r), at(ci + 2, r), tu)
    return catmull(row(ri - 1), row(ri), row(ri + 1), row(ri + 2), tv)
}

private fun catmull(p0: Double, p1: Double, p2: Double, p3: Double, t: Double): Double {
    val t2 = t * t; val t3 = t2 * t
    return 0.5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (3 * p1 - p0 - 3 * p2 + p3) * t3)
}
