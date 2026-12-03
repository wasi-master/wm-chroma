package com.wasimaster.wmchroma.engine.art

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.Mesh
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.mix.tessellate
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * One thing to draw, in scene units: the picture is 1 wide and [Scene.aspect] tall, x across
 * from the left and y down from the top. Drawn in order, each over the ones before.
 */
sealed interface Shape {
    val colour: Colour

    /** The whole picture in one colour. */
    data class Fill(override val colour: Colour) : Shape

    /** A closed polygon; [points] runs x0, y0, x1, y1 and so on. */
    class Poly(val points: DoubleArray, override val colour: Colour) : Shape

    /** A circle. [soft] 0 has a hard edge; 1 fades from the centre to nothing at the edge. */
    data class Disc(val x: Double, val y: Double, val r: Double, override val colour: Colour, val soft: Double = 0.0) : Shape

    /** The whole picture as a gradient from (x0, y0) to (x1, y1) through [stops], evenly spaced. */
    class Linear(val x0: Double, val y0: Double, val x1: Double, val y1: Double, val stops: List<Colour>) : Shape {
        override val colour: Colour get() = stops.first()
    }

    /** Triangles with a colour at each corner, blended across: [ys] already in scene units. */
    class Vertices(val xs: FloatArray, val ys: FloatArray, val argb: IntArray, val indices: ShortArray) : Shape {
        override val colour: Colour get() = Colour.fromArgb(argb.firstOrNull() ?: 0)
    }
}

/** A picture to draw: what it is made of and how tall it is for a width of 1. */
class Scene(val aspect: Double, val shapes: List<Shape>)

/** What fills behind a wallpaper's shapes: a dark or light one made from the palette, or its most colourful colour. */
enum class Ground(val id: String) {
    DARK("dark"), LIGHT("light"), COLOUR("colour");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: DARK
    }
}

/**
 * The kinds of wallpaper. [detail] says how many pieces (blobs, bands, tiles); [shape] is each
 * template's own second control, and [usesGround] whether it has a ground behind its shapes.
 */
enum class Template(val id: String, val usesGround: Boolean, val detail: Double, val shape: Double) {
    BLOBS("blobs", true, 0.4, 0.7),
    WAVES("waves", true, 0.45, 0.5),
    HILLS("hills", true, 0.5, 0.5),
    STRIPES("stripes", false, 0.35, 0.25),
    ARCS("arcs", true, 0.25, 0.5),
    TILES("tiles", true, 0.35, 0.6),
    FACETS("facets", false, 0.4, 0.6),
    MESH("mesh", false, 0.3, 0.5),
    SUNSET("sunset", true, 0.45, 0.5),
    CONTOURS("contours", true, 0.5, 0.45),
    TERRAZZO("terrazzo", true, 0.45, 0.4),
    RIBBONS("ribbons", true, 0.4, 0.5),
    RAYS("rays", false, 0.4, 0.3),
    DOTS("dots", true, 0.45, 0.5);

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: BLOBS
    }
}

/**
 * A wallpaper's settings: [seed] places things, [order] turns which colour goes where, [detail]
 * and [shape] run from 0 to 1.
 */
data class WallpaperSpec(
    val template: Template,
    val seed: Long,
    val detail: Double = template.detail,
    val shape: Double = template.shape,
    val ground: Ground = Ground.DARK,
    val order: Int = 0,
)

/**
 * Wallpapers from a palette. Every template is drawn only from the palette's colours (and
 * blends between them, and the ground made from them), placed by a seeded random, so the same
 * settings always give the same picture and a new seed a new one.
 */
object Wallpaper {
    fun scene(spec: WallpaperSpec, palette: List<Colour>, aspect: Double): Scene {
        // From 5:1 on its side to 5:1 upright; a longer picture shows the middle of one of these.
        val a = aspect.coerceIn(0.2, 5.0)
        val pal = palette.map { it.mapped(Gamut.SRGB).copy(alpha = 1.0) }.distinctBy { Formats.Hex.write(it) }
            .ifEmpty { listOf(Colour.oklch(0.55, 0.14, 250.0), Colour.oklch(0.85, 0.08, 200.0)) }
        val rnd = Random(spec.seed)
        val ground = groundOf(spec.ground, pal)
        // The colours the shapes take: the palette, turned by [order]; the ground's own colour
        // leaves the list when there are others, so shapes do not vanish into it.
        val withoutGround = pal.filter { Formats.Hex.write(it) != Formats.Hex.write(ground) }.ifEmpty { pal }
        val shapesPal = turn(if (spec.template.usesGround) withoutGround else pal, spec.order)
        val d = spec.detail.coerceIn(0.0, 1.0)
        val s = spec.shape.coerceIn(0.0, 1.0)
        val shapes = when (spec.template) {
            Template.BLOBS -> blobs(rnd, a, d, s, ground, shapesPal)
            Template.WAVES -> waves(rnd, a, d, s, ground, shapesPal)
            Template.HILLS -> hills(rnd, a, d, s, ground, shapesPal)
            Template.STRIPES -> stripes(rnd, a, d, s, shapesPal)
            Template.ARCS -> arcs(rnd, a, d, s, ground, shapesPal)
            Template.TILES -> tiles(rnd, a, d, s, ground, shapesPal)
            Template.FACETS -> facets(rnd, a, d, s, shapesPal)
            Template.MESH -> mesh(rnd, a, d, s, shapesPal)
            Template.SUNSET -> sunset(rnd, a, d, s, ground, shapesPal)
            Template.CONTOURS -> contours(rnd, a, d, s, ground, shapesPal)
            Template.TERRAZZO -> terrazzo(rnd, a, d, s, ground, shapesPal)
            Template.RIBBONS -> ribbons(rnd, a, d, s, ground, shapesPal)
            Template.RAYS -> rays(rnd, a, d, s, shapesPal)
            Template.DOTS -> dots(rnd, a, d, s, ground, shapesPal)
        }
        return Scene(a, shapes)
    }

    /** The ground: the palette's darkest (or lightest) colour, pushed dark (or light) enough to sit behind. */
    fun groundOf(g: Ground, pal: List<Colour>): Colour = when (g) {
        Ground.DARK -> pal.minBy { it.oklch.c1 }.oklch.let { if (it.c1 <= 0.3) it else Colour(Space.OKLCH, 0.22, it.c2 * 0.6, it.c3) }
        Ground.LIGHT -> pal.maxBy { it.oklch.c1 }.oklch.let { if (it.c1 >= 0.9) it else Colour(Space.OKLCH, 0.95, it.c2 * 0.35, it.c3) }
        Ground.COLOUR -> pal.maxBy { it.oklch.c2 }
    }.mapped(Gamut.SRGB)

    /**
     * How large a template's pieces are drawn. They are sized for an upright picture, by its
     * width; one on its side sizes them by its height, so they fit in it.
     */
    private fun unit(a: Double): Double = minOf(1.0, a)

    private fun turn(l: List<Colour>, by: Int): List<Colour> = if (l.isEmpty()) l else List(l.size) { l[(it + by).mod(l.size)] }

    private fun lerp(a: Colour, b: Colour, t: Double) = Mix.lerp(a, b, t, Space.OKLAB).mapped(Gamut.SRGB)

    // ---- the templates ----

    /** Soft round shapes, overlapping, on the ground. */
    private fun blobs(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val n = 3 + (d * 7).roundToInt()
        val soft = 0.3 + s * 0.7
        val size = (1.25 - d * 0.55) * unit(a)
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (i in 0 until n) {
            val r = (0.28 + rnd.nextDouble() * 0.4) * size
            out += Shape.Disc(rnd.nextDouble(-0.15, 1.15), rnd.nextDouble(-0.1, 1.1) * a, r, pal[i % pal.size], soft)
        }
        return out
    }

    /** Bands with wavy tops, one over the other from the top down. */
    private fun waves(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val k = 3 + (d * 6).roundToInt()
        val u = unit(a)
        val amp = (0.015 + s * 0.11) * u
        val cols = pal.sortedByDescending { it.oklch.c1 }.let { if (ground.oklch.c1 > 0.6) it.reversed() else it }
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (i in 0 until k) {
            val base = a * (0.18 + 0.78 * (i + 1) / (k + 1))
            val f1 = (0.5 + rnd.nextDouble() * 1.2) / u; val p1 = rnd.nextDouble()
            val f2 = (1.6 + rnd.nextDouble() * 2.0) / u; val p2 = rnd.nextDouble()
            out += Shape.Poly(underCurve(a) { x -> base + amp * sin(2 * PI * (f1 * x + p1)) + amp * 0.4 * sin(2 * PI * (f2 * x + p2)) }, cols[i % cols.size])
        }
        return out
    }

    /** Ridges one behind the other, hazier the farther they are, under a sky in the ground's colour. */
    private fun hills(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val k = 3 + (d * 5).roundToInt()
        val lightest = pal.maxBy { it.oklch.c1 }
        val sky = lerp(ground, lightest, 0.45)
        val out = ArrayList<Shape>()
        out += Shape.Linear(0.0, 0.0, 0.0, a, listOf(ground, sky))
        val near = pal.sortedBy { it.oklch.c1 }.let { if (ground.oklch.c1 > 0.6) it else it.reversed() }
        val rough = 0.3 + s * 0.4
        val u = unit(a)
        for (i in 0 until k) {
            val far = 1.0 - i.toDouble() / (k - 1).coerceAtLeast(1)
            val colour = lerp(near[i % near.size], sky, 0.55 * far)
            val base = a * (0.42 + 0.5 * i / k)
            val height = (0.06 + 0.2 * far) * u
            val noise = Ridge(rnd, (1.2 + i * 0.6) / u, rough)
            out += Shape.Poly(underCurve(a) { x -> base - height * noise.at(x) }, colour)
        }
        return out
    }

    /** Straight bands across the picture, at an angle. */
    private fun stripes(rnd: Random, a: Double, d: Double, s: Double, pal: List<Colour>): List<Shape> {
        val n = 4 + (d * 16).roundToInt()
        val angle = (-90.0 + s * 180.0) * PI / 180
        val diag = hypot(1.0, a)
        val widths = List(n) { 0.55 + rnd.nextDouble() * 0.9 }
        val total = widths.sum()
        val cx = 0.5; val cy = a / 2
        // u runs across the stripes, v along them; both centred on the picture.
        val ux = cos(angle); val uy = sin(angle); val vx = -uy; val vy = ux
        var u = -diag / 2
        val out = ArrayList<Shape>()
        widths.forEachIndexed { i, w ->
            val u1 = u + w / total * diag
            fun pt(uu: Double, vv: Double) = doubleArrayOf(cx + uu * ux + vv * vx, cy + uu * uy + vv * vy)
            val p = pt(u, -diag) + pt(u1, -diag) + pt(u1, diag) + pt(u, diag)
            out += Shape.Poly(p, pal[i % pal.size])
            u = u1
        }
        return out
    }

    /** Square cells, each with rings drawn from one of its corners. */
    private fun arcs(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val cols = ((2 + (d * 3).roundToInt()) / unit(a)).roundToInt()
        val side = 1.0 / cols
        val rows = ceil(a / side).toInt()
        val rings = 2 + (s * 4).roundToInt()
        val all = listOf(ground) + pal
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (row in 0 until rows) for (col in 0 until cols) {
            val x0 = col * side; val y0 = row * side
            val bg = all[rnd.nextInt(all.size)]
            out += Shape.Poly(doubleArrayOf(x0, y0, x0 + side, y0, x0 + side, y0 + side, x0, y0 + side), bg)
            val corner = rnd.nextInt(4)
            val cxp = x0 + if (corner == 1 || corner == 2) side else 0.0
            val cyp = y0 + if (corner >= 2) side else 0.0
            val start = 90.0 * ((corner + 0) % 4)
            var last = bg
            for (k in 0 until rings) {
                val r = side * (1.0 - k.toDouble() / rings)
                val c = pickOther(rnd, all, last, bg, k)
                out += Shape.Poly(sector(cxp, cyp, r, start), c)
                last = c
            }
        }
        return out
    }

    /** A grid of tiles, each a plain square or with a circle, half circle, quarter or triangle on it. */
    private fun tiles(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val cols = ((3 + (d * 5).roundToInt()) / unit(a)).roundToInt()
        val side = 1.0 / cols
        val rows = ceil(a / side).toInt()
        val all = listOf(ground) + pal
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (row in 0 until rows) for (col in 0 until cols) {
            val x0 = col * side; val y0 = row * side
            val bg = all[rnd.nextInt(all.size)]
            val fg = pickOther(rnd, all, bg, bg, 0)
            out += Shape.Poly(doubleArrayOf(x0, y0, x0 + side, y0, x0 + side, y0 + side, x0, y0 + side), bg)
            if (rnd.nextDouble() > 0.25 + s * 0.75) continue
            val turn = rnd.nextInt(4)
            out += when (rnd.nextInt(5)) {
                0 -> Shape.Disc(x0 + side / 2, y0 + side / 2, side * 0.42, fg)
                1 -> Shape.Poly(halfDisc(x0, y0, side, turn), fg)
                2 -> {
                    val cxp = x0 + if (turn == 1 || turn == 2) side else 0.0
                    val cyp = y0 + if (turn >= 2) side else 0.0
                    Shape.Poly(sector(cxp, cyp, side, 90.0 * turn), fg)
                }
                3 -> Shape.Poly(triangle(x0, y0, side, turn), fg)
                else -> Shape.Poly(doubleArrayOf(x0 + side / 2, y0 + side * 0.12, x0 + side * 0.88, y0 + side / 2, x0 + side / 2, y0 + side * 0.88, x0 + side * 0.12, y0 + side / 2), fg)
            }
        }
        return out
    }

    /** Small triangles, coloured along a gradient through the palette, each a little lighter or darker. */
    private fun facets(rnd: Random, a: Double, d: Double, s: Double, pal: List<Colour>): List<Shape> {
        val cols = ((4 + (d * 10).roundToInt()) / unit(a)).roundToInt()
        val side = 1.0 / cols
        val rows = ceil(a / side).toInt()
        val jitter = s * 0.8
        val xs = Array(rows + 1) { DoubleArray(cols + 1) }
        val ys = Array(rows + 1) { DoubleArray(cols + 1) }
        for (j in 0..rows) for (i in 0..cols) {
            val edgeX = i == 0 || i == cols; val edgeY = j == 0 || j == rows
            xs[j][i] = i * side + if (edgeX) 0.0 else (rnd.nextDouble() - 0.5) * side * jitter
            ys[j][i] = (j * side).coerceAtMost(a) + if (edgeY) 0.0 else (rnd.nextDouble() - 0.5) * side * jitter
            if (j == rows) ys[j][i] = a
        }
        val ramp = ramp(pal, 48)
        val angle = rnd.nextDouble() * 2 * PI
        val dx = cos(angle); val dy = sin(angle)
        // Project the picture's corners on the direction, to map a point to 0..1 along it.
        val proj = listOf(0.0 to 0.0, 1.0 to 0.0, 0.0 to a, 1.0 to a).map { (x, y) -> x * dx + y * dy }
        val lo = proj.min(); val hi = proj.max()
        val out = ArrayList<Shape>()
        fun tri(x1: Double, y1: Double, x2: Double, y2: Double, x3: Double, y3: Double) {
            val cxp = (x1 + x2 + x3) / 3; val cyp = (y1 + y2 + y3) / 3
            val t = ((cxp * dx + cyp * dy) - lo) / (hi - lo)
            val base = ramp[(t * (ramp.size - 1)).roundToInt().coerceIn(0, ramp.size - 1)].oklch
            val c = Colour(Space.OKLCH, (base.c1 + (rnd.nextDouble() - 0.5) * 0.07).coerceIn(0.0, 1.0), base.c2, base.c3).mapped(Gamut.SRGB)
            out += Shape.Poly(doubleArrayOf(x1, y1, x2, y2, x3, y3), c)
        }
        for (j in 0 until rows) for (i in 0 until cols) {
            val ax = xs[j][i]; val ay = ys[j][i]; val bx = xs[j][i + 1]; val by = ys[j][i + 1]
            val cx2 = xs[j + 1][i]; val cy2 = ys[j + 1][i]; val ex = xs[j + 1][i + 1]; val ey = ys[j + 1][i + 1]
            if ((i + j) % 2 == 0) { tri(ax, ay, bx, by, ex, ey); tri(ax, ay, ex, ey, cx2, cy2) }
            else { tri(ax, ay, bx, by, cx2, cy2); tri(bx, by, ex, ey, cx2, cy2) }
        }
        return out
    }

    /** A mesh gradient with its points nudged off the grid. */
    private fun mesh(rnd: Random, a: Double, d: Double, s: Double, pal: List<Colour>): List<Shape> {
        val n = if (d < 0.5) 3 else 4
        val colours = List(n * n) { pal[rnd.nextInt(pal.size)] }.let { l ->
            // Every palette colour at least once, where there are points enough.
            l.mapIndexed { i, c -> if (i < pal.size && pal.size <= n * n) pal[i] else c }.shuffled(rnd)
        }
        var m = Mesh.grid(n, n, colours)
        val step = 1.0 / (n - 1)
        for (j in 1 until n - 1) for (i in 1 until n - 1) {
            val at = j * n + i
            m = m.moved(at, m.xs[at] + (rnd.nextDouble() - 0.5) * step * s * 0.9, m.ys[at] + (rnd.nextDouble() - 0.5) * step * s * 0.9)
        }
        val t = m.tessellate(24)
        val ys = FloatArray(t.ys.size) { (t.ys[it] * a).toFloat() }
        return listOf(Shape.Fill(colours[0]), Shape.Vertices(t.xs, ys, t.argb, t.indices))
    }

    /**
     * A sun sinking behind a horizon, cut into bars that thin towards the bottom, over bands of
     * sea or land, under a sky from the ground to the sun's glow.
     */
    private fun sunset(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val sunColour = pal.maxBy { it.oklch.c2 + it.oklch.c1 * 0.3 }
        val horizon = a * (0.55 + rnd.nextDouble() * 0.12)
        val glow = lerp(ground, sunColour, 0.45)
        val out = ArrayList<Shape>()
        out += Shape.Linear(0.0, 0.0, 0.0, horizon, listOf(ground, glow))
        // A little smaller than the other templates' pieces, so the whole sun is under the top edge.
        val u = unit(a / 1.1)
        out += Shape.Disc(0.5, horizon, 0.62 * u, sunColour.copy(alpha = 1.0), soft = 1.0)
        val r = (0.26 + s * 0.16) * u
        val cy = horizon - r * 0.35
        // The sun in bars: whole above its middle, then slices with widening gaps.
        val bars = 4 + (d * 6).roundToInt()
        val top = cy - r
        val mid = cy
        slice(0.5, cy, r, top, mid)?.let { out += Shape.Poly(it, sunColour) }
        val span = horizon - mid
        for (i in 0 until bars) {
            val y0 = mid + span * i / bars
            val gap = span / bars * (0.12 + 0.5 * i / bars)
            slice(0.5, cy, r, y0 + gap, mid + span * (i + 1) / bars)?.let { out += Shape.Poly(it, sunColour) }
        }
        // Below the horizon: bands from the lightest of the rest to the darkest, nearer ones thicker.
        val land = pal.filter { it != sunColour }.ifEmpty { pal }.sortedByDescending { it.oklch.c1 }.let { if (ground.oklch.c1 > 0.6) it.reversed() else it }
        val k = 3 + (d * 4).roundToInt()
        for (i in 0 until k) {
            val y = horizon + (a - horizon) * (i.toDouble() / k).pow(1.5)
            out += Shape.Poly(doubleArrayOf(-0.02, y, 1.02, y, 1.02, a + 0.02, -0.02, a + 0.02), land[i % land.size])
        }
        return out
    }

    /** Rings like a contour map: a hill of wobbly outlines around a point, coloured from the ground up. */
    private fun contours(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val n = 6 + (d * 16).roundToInt()
        val cx = 0.2 + rnd.nextDouble() * 0.6
        val cy = a * (0.25 + rnd.nextDouble() * 0.5)
        val reach = hypot(maxOf(cx, 1 - cx), maxOf(cy, a - cy)) * 1.25
        val wobble = 0.04 + s * 0.3
        val waves = List(4) { Triple(2 + rnd.nextInt(5), rnd.nextDouble() * 2 * PI, rnd.nextDouble(0.4, 1.0)) }
        // Outer rings in colours near the ground's, the peak furthest from it.
        val colours = ramp(listOf(ground) + pal, n).let { if (ground.oklch.c1 > 0.6) it.reversed() else it }
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (k in 0 until n) {
            val r0 = reach * (1.0 - k.toDouble() / n)
            val drift = k * 0.13
            val steps = 96
            val pts = DoubleArray(steps * 2)
            for (i in 0 until steps) {
                val t = 2 * PI * i / steps
                var w = 0.0
                for ((f, ph, amp) in waves) w += amp * sin(f * t + ph + drift)
                val rr = r0 * (1 + wobble * w / waves.size)
                pts[i * 2] = cx + rr * cos(t); pts[i * 2 + 1] = cy + rr * sin(t)
            }
            out += Shape.Poly(pts, colours[k])
        }
        return out
    }

    /** Chips of stone set in the ground, as in a terrazzo floor: a few large, many small. */
    private fun terrazzo(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val n = (30 + d * 170).roundToInt()
        val scale = (0.5 + s * 1.6) * unit(a)
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (i in 0 until n) {
            val big = rnd.nextDouble() < 0.08
            val r = (if (big) 0.05 + rnd.nextDouble() * 0.05 else 0.008 + rnd.nextDouble() * 0.028) * scale
            val x = rnd.nextDouble(-0.05, 1.05); val y = rnd.nextDouble(-0.05, a + 0.05)
            val corners = 4 + rnd.nextInt(4)
            val turn = rnd.nextDouble() * 2 * PI
            val pts = DoubleArray(corners * 2)
            for (k in 0 until corners) {
                val t = turn + 2 * PI * (k + rnd.nextDouble() * 0.6) / corners
                val rr = r * (0.55 + rnd.nextDouble() * 0.6)
                pts[k * 2] = x + rr * cos(t); pts[k * 2 + 1] = y + rr * sin(t)
            }
            out += Shape.Poly(pts, pal[rnd.nextInt(pal.size)])
        }
        return out
    }

    /** Broad ribbons flowing across, each with a lighter edge where it turns towards the light. */
    private fun ribbons(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val k = 2 + (d * 5).roundToInt()
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        val u = unit(a)
        val steps = (80 / u).roundToInt()
        for (i in 0 until k) {
            val base = a * (0.12 + 0.8 * (i + 0.5) / k) + (rnd.nextDouble() - 0.5) * a * 0.08
            val amp = a * (0.04 + s * 0.14)
            val f = (0.4 + rnd.nextDouble() * 0.9) / u; val ph = rnd.nextDouble() * 2 * PI
            val thick = a * (0.05 + rnd.nextDouble() * 0.06) * (1.4 - d * 0.6)
            val tf = (0.7 + rnd.nextDouble() * 1.2) / u; val tph = rnd.nextDouble() * 2 * PI
            fun centre(x: Double) = base + amp * sin(2 * PI * f * x + ph)
            fun half(x: Double) = thick * (0.45 + 0.55 * (0.5 + 0.5 * sin(2 * PI * tf * x + tph)))
            val colour = pal[i % pal.size]
            fun band(lift: Double, scale: Double): DoubleArray {
                val pts = DoubleArray((steps + 1) * 4)
                for (j in 0..steps) {
                    val x = -0.05 + 1.1 * j / steps
                    pts[j * 2] = x; pts[j * 2 + 1] = centre(x) - half(x) * scale - lift
                }
                for (j in 0..steps) {
                    val x = 1.05 - 1.1 * j / steps
                    val at = (steps + 1 + j) * 2
                    pts[at] = x; pts[at + 1] = centre(x) + half(x) * scale - lift
                }
                return pts
            }
            out += Shape.Poly(band(0.0, 1.0), colour)
            out += Shape.Poly(band(thick * 0.35, 0.45), lerp(colour, Colour.White, 0.18))
        }
        return out
    }

    /** Rays from a point, as in a sunburst; [s] from even rays to rays of many widths. */
    private fun rays(rnd: Random, a: Double, d: Double, s: Double, pal: List<Colour>): List<Shape> {
        val n = 10 + (d * 30).roundToInt()
        val cx = rnd.nextDouble(0.1, 0.9)
        val cy = if (rnd.nextBoolean()) a * rnd.nextDouble(0.75, 1.05) else a * rnd.nextDouble(-0.05, 0.3)
        val far = 4.0 + a
        val widths = List(n) { 1.0 + s * (rnd.nextDouble() * 2.4 - 0.8) }.map { it.coerceAtLeast(0.15) }
        val total = widths.sum()
        var t = rnd.nextDouble() * 2 * PI
        val out = ArrayList<Shape>()
        out += Shape.Fill(pal[0])
        widths.forEachIndexed { i, w ->
            val t1 = t + 2 * PI * w / total
            out += Shape.Poly(doubleArrayOf(cx, cy, cx + far * cos(t), cy + far * sin(t), cx + far * cos(t1), cy + far * sin(t1)), pal[(i % pal.size)])
            t = t1
        }
        out += Shape.Disc(cx, cy, 0.5 * unit(a), pal.maxBy { it.oklch.c1 }, soft = 1.0)
        return out
    }

    /** A halftone screen: dots in rows, growing towards one point and coloured along the palette. */
    private fun dots(rnd: Random, a: Double, d: Double, s: Double, ground: Colour, pal: List<Colour>): List<Shape> {
        val cols = ((8 + (d * 22).roundToInt()) / unit(a)).roundToInt()
        val side = 1.0 / cols
        // Rows sit closer together than columns, so it takes more of them to reach the bottom.
        val rows = ceil(a / (side * 0.866)).toInt() + 1
        val fx = rnd.nextDouble(); val fy = rnd.nextDouble() * a
        val reach = hypot(maxOf(fx, 1 - fx), maxOf(fy, a - fy))
        val colours = ramp(pal, 32)
        val out = ArrayList<Shape>()
        out += Shape.Fill(ground)
        for (row in 0 until rows) for (col in 0..cols) {
            // Every other row sits half a step over, as on a printed screen.
            val x = (col + if (row % 2 == 1) 0.5 else 0.0) * side
            val y = row * side * 0.866
            if (y > a + side) continue
            val t = 1.0 - (hypot(x - fx, y - fy) / reach).coerceIn(0.0, 1.0)
            val r = side * 0.5 * (0.08 + 0.92 * t.pow(0.4 + (1 - s) * 1.6))
            if (r < side * 0.04) continue
            out += Shape.Disc(x, y, r, colours[(t * (colours.size - 1)).roundToInt()])
        }
        return out
    }

    // ---- pieces ----

    /** The part of the circle at (cx, cy), radius [r], between heights [y0] and [y1]. */
    private fun slice(cx: Double, cy: Double, r: Double, y0: Double, y1: Double, steps: Int = 12): DoubleArray? {
        val lo = y0.coerceIn(cy - r, cy + r); val hi = y1.coerceIn(cy - r, cy + r)
        if (hi <= lo) return null
        fun w(y: Double) = kotlin.math.sqrt((r * r - (y - cy) * (y - cy)).coerceAtLeast(0.0))
        val pts = DoubleArray((steps + 1) * 4)
        for (i in 0..steps) { val y = lo + (hi - lo) * i / steps; pts[i * 2] = cx - w(y); pts[i * 2 + 1] = y }
        for (i in 0..steps) { val y = hi - (hi - lo) * i / steps; val at = (steps + 1 + i) * 2; pts[at] = cx + w(y); pts[at + 1] = y }
        return pts
    }

    /** The polygon under the curve [y] from edge to edge, down past the bottom. */
    private fun underCurve(a: Double, steps: Int = (72 / unit(a)).roundToInt(), y: (Double) -> Double): DoubleArray {
        val pts = DoubleArray((steps + 1) * 2 + 4)
        for (i in 0..steps) {
            val x = -0.02 + 1.04 * i / steps
            pts[i * 2] = x; pts[i * 2 + 1] = y(x)
        }
        val n = (steps + 1) * 2
        pts[n] = 1.02; pts[n + 1] = a + 0.02
        pts[n + 2] = -0.02; pts[n + 3] = a + 0.02
        return pts
    }

    /** A quarter disc of radius [r] at a cell corner (cx, cy), opening into the cell from [start] degrees. */
    private fun sector(cx: Double, cy: Double, r: Double, start: Double, steps: Int = 24): DoubleArray {
        // Corner 0 (top left) opens to 0..90°, 1 (top right) 90..180°, 2 (bottom right) 180..270°, 3 (bottom left) 270..360°.
        val pts = DoubleArray((steps + 2) * 2)
        pts[0] = cx; pts[1] = cy
        for (i in 0..steps) {
            val t = (start + 90.0 * i / steps) * PI / 180
            pts[2 + i * 2] = cx + r * cos(t)
            pts[3 + i * 2] = cy + r * sin(t)
        }
        return pts
    }

    /** Half a disc standing on one side of a cell. */
    private fun halfDisc(x0: Double, y0: Double, side: Double, turn: Int, steps: Int = 24): DoubleArray {
        val r = side / 2
        val (cx, cy, start) = when (turn) {
            0 -> Triple(x0 + r, y0 + side, 180.0)
            1 -> Triple(x0, y0 + r, 270.0)
            2 -> Triple(x0 + r, y0, 0.0)
            else -> Triple(x0 + side, y0 + r, 90.0)
        }
        val pts = DoubleArray((steps + 1) * 2)
        for (i in 0..steps) {
            val t = (start + 180.0 * i / steps) * PI / 180
            pts[i * 2] = cx + r * cos(t); pts[i * 2 + 1] = cy + r * sin(t)
        }
        return pts
    }

    /** Half a cell, cut along a diagonal. */
    private fun triangle(x0: Double, y0: Double, side: Double, turn: Int): DoubleArray {
        val c = listOf(x0 to y0, x0 + side to y0, x0 + side to y0 + side, x0 to y0 + side)
        val p = listOf(c[turn], c[(turn + 1) % 4], c[(turn + 2) % 4])
        return doubleArrayOf(p[0].first, p[0].second, p[1].first, p[1].second, p[2].first, p[2].second)
    }

    /** A colour from [all] that is neither [a] nor [b], where the palette has one. */
    private fun pickOther(rnd: Random, all: List<Colour>, a: Colour, b: Colour, k: Int): Colour {
        val choices = all.filter { it != a && it != b }
        return if (choices.isEmpty()) all[(k + 1) % all.size] else choices[rnd.nextInt(choices.size)]
    }

    /** [n] colours running through [pal] from darkest to lightest, mixed in OKLab. */
    private fun ramp(pal: List<Colour>, n: Int): List<Colour> {
        val sorted = pal.sortedBy { it.oklch.c1 }
        if (sorted.size == 1) return List(n) { sorted[0] }
        return List(n) { i ->
            val t = i.toDouble() / (n - 1) * (sorted.size - 1)
            val k = t.toInt().coerceAtMost(sorted.size - 2)
            lerp(sorted[k], sorted[k + 1], t - k)
        }
    }

    /** Ridge-like noise along x: a few octaves of smoothed random values, from 0 to about 1. */
    private class Ridge(rnd: Random, val freq: Double, val rough: Double) {
        private val values = DoubleArray(64) { rnd.nextDouble() }
        private val shift = rnd.nextDouble() * 16

        private fun smooth(x: Double): Double {
            val i = kotlin.math.floor(x).toInt()
            val f = x - i
            val u = f * f * (3 - 2 * f)
            val v0 = values[i.mod(values.size)]; val v1 = values[(i + 1).mod(values.size)]
            return v0 + (v1 - v0) * u
        }

        fun at(x: Double): Double {
            var sum = 0.0; var amp = 1.0; var f = freq; var norm = 0.0
            repeat(4) {
                sum += amp * smooth(x * f + shift); norm += amp
                amp *= rough; f *= 2.1
            }
            return sum / norm
        }
    }
}
