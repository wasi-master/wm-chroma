package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.deltaEOk
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/** The parts of a screen a palette is made for. */
enum class PaletteRole { BACKGROUND, SURFACE, TEXT, PRIMARY, ON_PRIMARY, ACCENT }

/** How strong a [RolePalette]'s colours are. */
enum class Vigour { CALM, STANDARD, BOLD }

/**
 * What a palette should meet between two parts. With [contrast], [min] is a WCAG 2 ratio and
 * comes first: 4.5 where one part is text on the other (links are drawn in the primary), 3 where
 * it is an icon or a shape. Without, it is the least OKLab distance that keeps the two apart.
 */
enum class RoleGoal(val of: PaletteRole, val on: PaletteRole, val min: Double, val contrast: Boolean) {
    TEXT_BACKGROUND(PaletteRole.TEXT, PaletteRole.BACKGROUND, 4.5, true),
    TEXT_SURFACE(PaletteRole.TEXT, PaletteRole.SURFACE, 4.5, true),
    ON_PRIMARY_PRIMARY(PaletteRole.ON_PRIMARY, PaletteRole.PRIMARY, 4.5, true),
    PRIMARY_BACKGROUND(PaletteRole.PRIMARY, PaletteRole.BACKGROUND, 4.5, true),
    PRIMARY_SURFACE(PaletteRole.PRIMARY, PaletteRole.SURFACE, 4.5, true),
    ACCENT_BACKGROUND(PaletteRole.ACCENT, PaletteRole.BACKGROUND, 3.0, true),
    ACCENT_SURFACE(PaletteRole.ACCENT, PaletteRole.SURFACE, 3.0, true),
    SURFACE_APART(PaletteRole.SURFACE, PaletteRole.BACKGROUND, 0.012, false),
    ACCENT_APART(PaletteRole.ACCENT, PaletteRole.PRIMARY, 0.06, false),
    PRIMARY_APART(PaletteRole.PRIMARY, PaletteRole.TEXT, 0.08, false),
}

/** A goal a palette misses, and how near it came. */
data class RoleMiss(val goal: RoleGoal, val reached: Double)

/**
 * How a palette does against every [RoleGoal]. [ruledOut] is true only when the locked colours
 * are proven to be the reason: two of them miss a goal between themselves, or no colours at all
 * for the other parts could meet every contrast goal on a screen that light or dark.
 */
data class RoleReport(val missed: List<RoleMiss>, val ruledOut: Boolean)

/**
 * Palettes for the parts of a screen, light or dark.
 *
 * WCAG contrast depends only on luminance, and equal ratios are equal steps of ln(Y + 0.05). So
 * the search works on that line: a goal of 4.5 is "at least ln 4.5 apart". The places nearest a
 * colour that meet all its goals can then be worked out rather than hunted for, and the places
 * for the background and surface can be tried in turn to see whether any suit the locked colours.
 *
 * Each try draws lightness, chroma and hues at random from the ranges for its [Vigour], then
 * moves whatever misses a contrast goal just far enough to meet it. Background and surface come
 * first and stay light or dark, as asked, unless one of them is locked and decides it. The other
 * parts may leave their ranges to be read. The first try that meets everything is used, or else
 * the best of [TRIES].
 */
object RolePalette {
    /** Tries before the best so far is used: what bounds the time, whatever is locked. */
    private const val TRIES = 24

    /** Places a free background or surface is tried at, from the darkest it may be to the lightest. */
    private const val PLACES = 40

    /** How far past a ratio to aim, as a step of ln, so that rounding to 8 bits stays past it. */
    private const val MARGIN = 0.012

    /** Below this OKLCH chroma a locked colour lends no hue. */
    private const val GREY = 0.03

    /** The luminance black and white read equally well on. */
    private const val HALFWAY = 0.179

    /** Smaller than this, a miss is only how doubles round. */
    private const val TINY = 1e-9

    // Black and white, the ends of the contrast line, as [Contrast] measures them.
    private val BOTTOM = ln(Contrast.luminance(Colour.Black) + 0.05)
    private val TOP = ln(Contrast.luminance(Colour.White) + 0.05)

    /**
     * A palette for a light or a [dark] screen. [locked] parts come back exactly as given; the
     * rest are opaque 8-bit sRGB. The same arguments always give the same palette.
     */
    fun shuffle(locked: Map<PaletteRole, Colour>, dark: Boolean, vigour: Vigour, seed: Long): Map<PaletteRole, Colour> {
        if (locked.size == PaletteRole.entries.size) return locked
        val random = Random(seed)
        val grounds = Grounds(locked, dark)
        // On a locked background or surface, the rest is drawn for how light or dark that is.
        val held = locked[PaletteRole.BACKGROUND] ?: locked[PaletteRole.SURFACE]
        val night = if (held != null) Contrast.luminance(held) < HALFWAY else dark
        var best: Map<PaletteRole, Colour> = emptyMap()
        var bestMiss = Double.MAX_VALUE
        for (n in 0 until TRIES) {
            val made = once(random, locked, grounds, night, vigour)
            val miss = shortfall(made, locked, night, vigour)
            if (miss < bestMiss - TINY) { bestMiss = miss; best = made }
            if (miss <= TINY) break
        }
        return best
    }

    /** How [colours] do, all six parts given, with the parts in [locked] held as they are. */
    fun check(colours: Map<PaletteRole, Colour>, locked: Set<PaletteRole>, dark: Boolean): RoleReport {
        val missed = RoleGoal.entries.mapNotNull { g ->
            val reached = reach(g, colours)
            if (reached < g.min) RoleMiss(g, reached) else null
        }
        if (missed.isEmpty() || locked.isEmpty()) return RoleReport(missed, ruledOut = false)
        val between = missed.any { it.goal.of in locked && it.goal.on in locked }
        val held = colours.filterKeys { it in locked }
        return RoleReport(missed, between || missed.any { it.goal.contrast } && noneCan(held, dark))
    }

    private fun reach(g: RoleGoal, colours: Map<PaletteRole, Colour>): Double {
        val of = colours.getValue(g.of)
        val on = colours.getValue(g.on)
        return if (g.contrast) Contrast.wcag(of, on) else deltaEOk(of, on)
    }

    // ---- one try ----

    /** The OKLCH lightness and chroma a part is drawn from. */
    private class Span(val l0: Double, val l1: Double, val c0: Double, val c1: Double)

    private fun span(role: PaletteRole, dark: Boolean, v: Vigour): Span = when (role) {
        PaletteRole.BACKGROUND, PaletteRole.SURFACE -> if (dark) when (v) {
            Vigour.CALM -> Span(0.17, 0.21, 0.0, 0.008)
            Vigour.STANDARD -> Span(0.16, 0.23, 0.006, 0.02)
            Vigour.BOLD -> Span(0.17, 0.28, 0.02, 0.05)
        } else when (v) {
            Vigour.CALM -> Span(0.965, 0.985, 0.0, 0.006)
            Vigour.STANDARD -> Span(0.955, 0.99, 0.003, 0.012)
            Vigour.BOLD -> Span(0.92, 0.97, 0.012, 0.035)
        }
        PaletteRole.TEXT, PaletteRole.ON_PRIMARY -> if (dark) when (v) {
            Vigour.CALM -> Span(0.88, 0.94, 0.0, 0.01)
            Vigour.STANDARD -> Span(0.91, 0.96, 0.004, 0.015)
            Vigour.BOLD -> Span(0.93, 0.97, 0.01, 0.03)
        } else when (v) {
            Vigour.CALM -> Span(0.22, 0.30, 0.0, 0.015)
            Vigour.STANDARD -> Span(0.19, 0.29, 0.008, 0.03)
            Vigour.BOLD -> Span(0.18, 0.29, 0.03, 0.07)
        }
        PaletteRole.PRIMARY -> if (dark) when (v) {
            Vigour.CALM -> Span(0.72, 0.82, 0.04, 0.08)
            Vigour.STANDARD -> Span(0.70, 0.82, 0.09, 0.14)
            Vigour.BOLD -> Span(0.68, 0.82, 0.14, 0.24)
        } else when (v) {
            Vigour.CALM -> Span(0.42, 0.54, 0.04, 0.08)
            Vigour.STANDARD -> Span(0.42, 0.55, 0.10, 0.16)
            Vigour.BOLD -> Span(0.42, 0.56, 0.17, 0.27)
        }
        PaletteRole.ACCENT -> if (dark) when (v) {
            Vigour.CALM -> Span(0.72, 0.84, 0.04, 0.09)
            Vigour.STANDARD -> Span(0.70, 0.84, 0.09, 0.15)
            Vigour.BOLD -> Span(0.68, 0.84, 0.14, 0.24)
        } else when (v) {
            Vigour.CALM -> Span(0.50, 0.63, 0.04, 0.09)
            Vigour.STANDARD -> Span(0.50, 0.64, 0.10, 0.17)
            Vigour.BOLD -> Span(0.50, 0.65, 0.16, 0.27)
        }
    }

    /** Degrees from the primary's hue to the accent's, before a little random play. */
    private fun turns(v: Vigour): DoubleArray = when (v) {
        Vigour.CALM -> doubleArrayOf(45.0, -45.0, 70.0, -70.0)
        Vigour.STANDARD -> doubleArrayOf(60.0, -60.0, 120.0, -120.0, 150.0, -150.0, 180.0)
        Vigour.BOLD -> doubleArrayOf(90.0, -90.0, 120.0, -120.0, 150.0, -150.0, 180.0)
    }

    /** Degrees from a locked background's hue to the primary's. */
    private val FROM_GROUND = doubleArrayOf(0.0, 180.0, 30.0, -30.0, 150.0, -150.0)

    private fun once(random: Random, locked: Map<PaletteRole, Colour>, grounds: Grounds, dark: Boolean, v: Vigour): Map<PaletteRole, Colour> {
        fun draw(s: Span): Pair<Double, Double> {
            val l = s.l0 + (s.l1 - s.l0) * random.nextDouble()
            return l to s.c0 + (s.c1 - s.c0) * random.nextDouble()
        }
        // Everything is drawn whether or not it is needed, so a seed always means the same draws.
        val turn = turns(v).let { it[random.nextInt(it.size)] } + (random.nextDouble() - 0.5) * 20
        val fromGround = FROM_GROUND[random.nextInt(FROM_GROUND.size)]
        val spin = random.nextDouble() * 360
        val side = random.nextDouble()
        val step = random.nextDouble()
        val share = 0.5 + 0.5 * random.nextDouble()
        val page = draw(span(PaletteRole.BACKGROUND, dark, v))
        val ink = draw(span(PaletteRole.TEXT, dark, v))
        val lead = draw(span(PaletteRole.PRIMARY, dark, v))
        val extra = draw(span(PaletteRole.ACCENT, dark, v))

        // Hues follow a locked colour where there is one.
        val ownPrimary = hueOf(locked[PaletteRole.PRIMARY])
        val ownAccent = hueOf(locked[PaletteRole.ACCENT])
        val ownGround = hueOf(locked[PaletteRole.BACKGROUND]) ?: hueOf(locked[PaletteRole.SURFACE])
        val primaryHue = normHue(ownPrimary ?: ownAccent?.let { it - turn } ?: ownGround?.let { it + fromGround } ?: spin)
        val accentHue = normHue(ownAccent ?: (primaryHue + turn))
        val toAccent = when (v) {
            Vigour.CALM -> 0.0
            Vigour.STANDARD -> 0.3
            Vigour.BOLD -> 0.5
        }
        val groundHue = normHue(ownGround ?: if (side < toAccent) accentHue else primaryHue)

        // The page, then a card on it: lighter in the dark, and nearer white in the light while
        // there is room. A locked one sets where the other starts.
        val heldPage = locked[PaletteRole.BACKGROUND]?.oklch
        val heldCard = locked[PaletteRole.SURFACE]?.oklch
        val pageL = heldPage?.c1 ?: heldCard?.let { if (dark || it.c1 < 0.9) it.c1 - 0.045 else it.c1 } ?: page.first
        val groundC = heldPage?.c2 ?: heldCard?.c2 ?: page.second
        val cardL = when {
            dark -> pageL + 0.03 + 0.035 * step
            pageL < 0.975 && step > 0.25 -> pageL + 0.015 + 0.025 * step
            else -> pageL - 0.02 - 0.02 * step
        }
        val (pageU, cardU) = grounds.near(pageL, minOf(1.0, cardL))

        val out = HashMap(locked)
        val bg = out.getOrPut(PaletteRole.BACKGROUND) { atU(pageU, groundC, groundHue) }
        val card = out.getOrPut(PaletteRole.SURFACE) { atU(cardU, groundC * share, groundHue) }
        val bgU = uOf(bg)
        val surfaceU = uOf(card)

        val primary = out.getOrPut(PaletteRole.PRIMARY) {
            place(lead.first, lead.second, primaryHue, asks(PaletteRole.PRIMARY, bgU, surfaceU, locked))
        }
        out.getOrPut(PaletteRole.ON_PRIMARY) {
            // The label starts as a near-white or a near-black, whichever reads better.
            val light = made(0.985, 0.01, primaryHue)
            val deep = made(0.2, 0.03, primaryHue)
            val l = if (Contrast.wcag(light, primary) >= Contrast.wcag(deep, primary)) 0.985 else 0.2
            place(l, 0.01, primaryHue, listOf(Ask(uOf(primary), ln(RoleGoal.ON_PRIMARY_PRIMARY.min), 1.0)))
        }
        out.getOrPut(PaletteRole.TEXT) {
            val need = asks(PaletteRole.TEXT, bgU, surfaceU, locked)
            var text = place(ink.first, ink.second, groundHue, need)
            // Links are drawn in the primary, so text that comes out too like it starts elsewhere.
            for (l in ELSEWHERE) {
                val apart = deltaEOk(text, primary)
                if (apart >= RoleGoal.PRIMARY_APART.min) break
                val other = place(l, ink.second, groundHue, need)
                if (cost(uOf(other), need, 0.0) <= cost(uOf(text), need, 0.0) + TINY && deltaEOk(other, primary) > apart) text = other
            }
            text
        }
        out.getOrPut(PaletteRole.ACCENT) {
            place(extra.first, extra.second, accentHue, asks(PaletteRole.ACCENT, bgU, surfaceU, locked))
        }
        return out
    }

    /** Lightnesses text may start at instead, the likeliest first. */
    private val ELSEWHERE = doubleArrayOf(0.12, 0.97, 0.4, 0.8, 0.0, 1.0)

    /**
     * How far [colours] fall short, 0 when they meet everything. Contrast weighs most, then the
     * parts keeping apart, then a free primary or accent keeping the chroma its [Vigour] asks for.
     */
    private fun shortfall(colours: Map<PaletteRole, Colour>, locked: Map<PaletteRole, Colour>, dark: Boolean, v: Vigour): Double {
        var sum = 0.0
        for (g in RoleGoal.entries) {
            val reached = reach(g, colours)
            if (reached >= g.min) continue
            // A button whose label cannot be read is worse than a faint link.
            val weight = if (g == RoleGoal.ON_PRIMARY_PRIMARY) 400 else 100
            sum += if (g.contrast) weight * ln(g.min / reached) else 10 * (1 - reached / g.min)
        }
        for (role in listOf(PaletteRole.PRIMARY, PaletteRole.ACCENT)) {
            if (role in locked) continue
            val want = span(role, dark, v).c0 * 0.85
            val c = colours.getValue(role).oklch.c2
            if (c < want) sum += 1 - c / want
        }
        return sum
    }

    private fun hueOf(c: Colour?): Double? = c?.oklch?.takeIf { it.c2 >= GREY }?.hueOr(0.0)

    // ---- the contrast line ----

    /** Keep at least [gap] from [at] on the contrast line. Where not all can be kept, a heavier [weight] wins. */
    private class Ask(val at: Double, val gap: Double, val weight: Double)

    /** Where a colour, taken as opaque, sits on the contrast line. */
    private fun uOf(c: Colour): Double = ln(Contrast.luminance(c) + 0.05)

    /** What [role] must keep from the background, the surface and, for the primary, a locked label on it. */
    private fun asks(role: PaletteRole, bg: Double, surface: Double, locked: Map<PaletteRole, Colour>): List<Ask> {
        val ratio = ln(if (role == PaletteRole.ACCENT) RoleGoal.ACCENT_BACKGROUND.min else RoleGoal.TEXT_BACKGROUND.min)
        val out = mutableListOf(Ask(bg, ratio, 1.5), Ask(surface, ratio, 1.0))
        val label = locked[PaletteRole.ON_PRIMARY]
        // The label has to be read, so no gain elsewhere makes up for missing it, even by a hair of rounding.
        if (role == PaletteRole.PRIMARY && label != null) out += Ask(uOf(label), ln(RoleGoal.ON_PRIMARY_PRIMARY.min), 1e6)
        return out
    }

    private fun cost(u: Double, asks: List<Ask>, slack: Double): Double =
        asks.sumOf { it.weight * maxOf(0.0, it.gap + slack - abs(u - it.at)) }

    /**
     * The places worth trying: both ends of the line, and where each ask is only just met. The
     * cost is made of straight pieces that turn upward only at these, so its least value is at
     * one of them, and a place that meets every ask exists only if one of them does.
     */
    private fun spots(asks: List<Ask>, slack: Double): List<Double> =
        (listOf(BOTTOM, TOP) + asks.flatMap { listOf(it.at - it.gap - slack, it.at + it.gap + slack) }).filter { it in BOTTOM..TOP }

    private fun made(l: Double, c: Double, h: Double): Colour {
        val x = l.coerceIn(0.0, 1.0)
        return Colour.fromArgb(Colour.oklch(x, minOf(c, GamutEdge.maxChroma(x, h, Gamut.SRGB)), h).toArgb())
    }

    /** The colour of hue [h], with chroma [c] where sRGB has it, at [u] on the contrast line. */
    private fun atU(u: Double, c: Double, h: Double): Colour {
        if (u >= TOP - TINY) return Colour.White
        if (u <= BOTTOM + TINY) return Colour.Black
        val y = exp(u) - 0.05
        var lo = 0.0
        var hi = 1.0
        repeat(24) {
            val l = (lo + hi) / 2
            val here = Contrast.luminance(Colour.oklch(l, minOf(c, GamutEdge.maxChroma(l, h, Gamut.SRGB)), h))
            if (here < y) lo = l else hi = l
        }
        return made((lo + hi) / 2, c, h)
    }

    /**
     * The colour at [l], [c] and [h], moved along the contrast line only as far as [asks] need.
     * When they cannot all be met, it goes where they are missed by least.
     */
    private fun place(l: Double, c: Double, h: Double, asks: List<Ask>): Colour {
        val start = made(l, c, h)
        val from = uOf(start)
        if (cost(from, asks, 0.0) <= 0.0) return start
        val slack = if (spots(asks, MARGIN).any { cost(it, asks, MARGIN) <= TINY }) MARGIN else 0.0
        val open = spots(asks, slack)
        val least = open.minOf { cost(it, asks, slack) }
        val to = open.filter { cost(it, asks, slack) <= least + TINY }.minBy { abs(it - from) }
        // Rounding to 8 bits can still land a hair short, so the places beside it are tried too.
        var best = atU(to, c, h)
        var bestCost = cost(uOf(best), asks, 0.0)
        for (d in NUDGES) {
            if (bestCost <= 0.0) break
            val next = atU((to + d).coerceIn(BOTTOM, TOP), c, h)
            val nextCost = cost(uOf(next), asks, 0.0)
            if (nextCost < bestCost - 1e-12) { best = next; bestCost = nextCost }
        }
        return best
    }

    private val NUDGES = doubleArrayOf(0.004, -0.004, 0.008, -0.008, 0.016, -0.016)

    // ---- the background and surface ----

    /** The places one of the two may be, [step] apart on the contrast line. A locked one has only its own. */
    private class Places(val at: DoubleArray, val step: Double)

    /**
     * Where [role] may be. Free, it stays light or dark as asked. When the other one is locked it
     * stays near that instead, as a card and its page belong together.
     */
    private fun places(role: PaletteRole, locked: Map<PaletteRole, Colour>, dark: Boolean): Places {
        locked[role]?.let { return Places(doubleArrayOf(uOf(it)), 0.0) }
        val other = locked[if (role == PaletteRole.BACKGROUND) PaletteRole.SURFACE else PaletteRole.BACKGROUND]
        val (from, to) = when {
            other != null -> {
                val l = greyL(uOf(other))
                (l - 0.1).coerceAtLeast(0.0).pow(3) to (l + 0.1).coerceAtMost(1.0).pow(3)
            }
            dark -> 0.0035 to 0.03
            else -> 0.72 to 1.0
        }
        val a = ln(from + 0.05)
        val step = (ln(to + 0.05) - a) / (PLACES - 1)
        return Places(DoubleArray(PLACES) { a + step * it }, step)
    }

    /** The OKLCH lightness of a grey at [u] on the contrast line. */
    private fun greyL(u: Double): Double = cbrt((exp(u) - 0.05).coerceIn(0.0, 1.0))

    /** The least the text, primary and accent can together miss with the background and surface there. */
    private fun missAt(bg: Double, surface: Double, locked: Map<PaletteRole, Colour>, slack: Double): Double {
        var sum = 0.0
        for (role in listOf(PaletteRole.TEXT, PaletteRole.PRIMARY, PaletteRole.ACCENT)) {
            val need = asks(role, bg, surface, locked)
            val held = locked[role]
            sum += if (held != null) cost(uOf(held), need, slack) else spots(need, slack).minOf { cost(it, need, slack) }
        }
        return sum
    }

    /**
     * True when no colours for the free parts can meet every contrast goal. A free label always
     * can: black or white reads at 4.58:1 or better on anything. A place between two tried is at
     * most half a step from one of them, which changes a ratio by no more than that on the line,
     * so a palette that misses even with that much given back is missed everywhere. A locked
     * translucent colour looks different on each background, so nothing is claimed of it.
     */
    private fun noneCan(locked: Map<PaletteRole, Colour>, dark: Boolean): Boolean {
        if (locked.values.any { it.alpha < 1.0 }) return false
        val pages = places(PaletteRole.BACKGROUND, locked, dark)
        val cards = places(PaletteRole.SURFACE, locked, dark)
        val slack = -maxOf(pages.step, cards.step) / 2 - TINY
        return pages.at.all { b -> cards.at.all { s -> missAt(b, s, locked, slack) > 0.0 } }
    }

    /** Every pair of places for the background and surface, and how well each suits the locked colours. */
    private class Grounds(locked: Map<PaletteRole, Colour>, dark: Boolean) {
        private val pages = places(PaletteRole.BACKGROUND, locked, dark).at
        private val cards = places(PaletteRole.SURFACE, locked, dark).at
        private val pageL = DoubleArray(pages.size) { greyL(pages[it]) }
        private val cardL = DoubleArray(cards.size) { greyL(cards[it]) }
        private val miss = Array(pages.size) { i -> DoubleArray(cards.size) { j -> missAt(pages[i], cards[j], locked, MARGIN) } }
        private val someFit = miss.any { row -> row.any { it <= TINY } }

        /**
         * The pair nearest these lightnesses that suits the locked colours, with a step between
         * them that shows. Where no pair suits them, the one that misses by least.
         */
        fun near(page: Double, card: Double): Pair<Double, Double> {
            var best = Double.MAX_VALUE
            var at = pages[0] to cards[0]
            for (i in pages.indices) for (j in cards.indices) {
                if (someFit && miss[i][j] > TINY) continue
                // Near black, a step that counts as lightness is still too dark to see.
                val shows = if (minOf(pageL[i], cardL[j]) < 0.1) 0.08 else 0.016
                val flat = if (abs(pageL[i] - cardL[j]) < shows) 20.0 else 0.0
                val score = (if (someFit) 0.0 else miss[i][j] * 100) + flat + abs(pageL[i] - page) + abs(cardL[j] - card)
                if (score < best) { best = score; at = pages[i] to cards[j] }
            }
            return at
        }
    }
}
