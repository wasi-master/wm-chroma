package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.abs

/** The colours code is drawn in: one for each kind of word an editor tells apart. */
data class Syntax(
    val keyword: Colour,
    val function: Colour,
    val string: Colour,
    val number: Colour,
    val constant: Colour,
    val type: Colour,
    val variable: Colour,
    val parameter: Colour,
    val property: Colour,
    val operator: Colour,
    val punctuation: Colour,
    val tag: Colour,
    val attribute: Colour,
    val comment: Colour,
)

/**
 * An editor and terminal theme made from a palette: the ground, the text, the sixteen colours
 * a terminal names, and a colour for each kind of word in code. Every colour that carries text
 * reads on [background]: [Syntax] and the terminal's colours at [textContrast] or better by
 * WCAG 2, comments at [mutedContrast]. All are inside sRGB, since that is what editors take.
 */
data class CodeScheme(
    val dark: Boolean,
    val background: Colour,
    /** Panels, side bars and status bars, a step off the background. */
    val surface: Colour,
    /** The line the cursor is on. */
    val line: Colour,
    val selection: Colour,
    val border: Colour,
    val foreground: Colour,
    /** Comments, line numbers and hints. */
    val muted: Colour,
    val cursor: Colour,
    /** The palette's lead colour, for buttons and badges, and the text that reads on it. */
    val accent: Colour,
    val onAccent: Colour,
    /** Black, red, green, yellow, blue, magenta, cyan, white, then the eight bright ones. */
    val ansi: List<Colour>,
    val syntax: Syntax,
    val error: Colour,
    val warning: Colour,
    val info: Colour,
    val hint: Colour,
    val added: Colour,
    val changed: Colour,
    val removed: Colour,
    val textContrast: Double,
    val mutedContrast: Double,
) {
    companion object {
        /** OKLCH hues of the six terminal colours, in ANSI order: red, green, yellow, blue, magenta, cyan. */
        val ANSI_HUES = doubleArrayOf(27.0, 145.0, 95.0, 255.0, 330.0, 200.0)

        /** How far (degrees) a palette colour's hue may sit from a terminal colour's and still stand in for it. */
        private const val TAKE_WITHIN = 32.0

        /** Below this OKLCH chroma a colour counts as grey: no hue to lend. */
        private const val GREY = 0.035

        /**
         * A scheme from [palette], [dark] or light. [high] asks for AAA text (7:1) instead of AA
         * (4.5:1). The palette's own colours are used wherever they can be: its darkest grey as a
         * dark background, its colours for the terminal colours whose hue they share, and its
         * most colourful colours for keywords, functions and types. What it lacks is made in its
         * manner, at its usual lightness and colourfulness, so a two-colour palette still gives
         * a whole theme.
         */
        fun of(palette: List<Colour>, dark: Boolean, high: Boolean = false): CodeScheme {
            val text = if (high) 7.0 else 4.5
            val mutedTarget = if (high) 4.5 else 3.0
            val colours = palette.map { it.mapped(Gamut.SRGB).oklch.copy(alpha = 1.0) }
            val accents = colours.filter { it.c2 >= GREY }.sortedByDescending { it.c2 }
            val lead = accents.firstOrNull() ?: colours.firstOrNull()?.takeIf { it.c2 > 0.005 } ?: Colour.oklch(0.6, 0.12, 250.0)
            val keyHue = lead.hueOr(250.0)
            val tint = minOf(0.022, lead.c2 * 0.18)

            // The ground: the palette's own when it has one dark (or light) and quiet enough.
            val ownGround = colours.filter { it.c2 < 0.07 && if (dark) it.c1 < 0.3 else it.c1 > 0.92 }
                .minByOrNull { if (dark) it.c1 else -it.c1 }
            val bg = ownGround?.let { g -> if (dark) g.copy(c1 = g.c1.coerceIn(0.16, 0.27)) else g.copy(c1 = g.c1.coerceIn(0.94, 0.99)) }
                ?: Colour.oklch(if (dark) 0.205 else 0.975, tint, keyHue)
            val gHue = bg.hueOr(keyHue)
            val gC = bg.c2
            fun ground(dl: Double, c: Double = gC) = inside(Colour.oklch((bg.c1 + dl).coerceIn(0.0, 1.0), c, gHue))
            val surface = ground(if (dark) -0.03 else -0.035)
            val line = ground(if (dark) 0.035 else -0.03)
            val border = ground(if (dark) 0.11 else -0.11)

            // Aimed a little past the target, so the colour still passes once it is written as hex.
            fun readable(c: Colour, target: Double = text): Colour {
                var out = inside(c)
                var aim = target + 0.06
                repeat(4) {
                    if (Contrast.wcag(out, bg) >= aim) return out
                    out = inside(Contrast.fix(out, bg, aim, Method.WCAG) ?: return out)
                    aim += 0.06
                }
                return out
            }
            val fg = readable(Colour.oklch(if (dark) 0.9 else 0.27, minOf(0.02, gC + 0.005), gHue), maxOf(text, 7.0))
            val muted = readable(Colour.oklch(if (dark) 0.6 else 0.56, minOf(0.03, gC + 0.01), gHue), mutedTarget)

            // How the palette's colours tend to look, for the ones that must be made up.
            val fillL = (accents.map { it.c1 }.average().takeIf { !it.isNaN() } ?: 0.65).let { if (dark) it.coerceIn(0.66, 0.82) else it.coerceIn(0.42, 0.56) }
            val fillC = (accents.map { it.c2 }.average().takeIf { !it.isNaN() } ?: 0.12).coerceIn(0.07, 0.17)
            fun made(h: Double) = inside(Colour.oklch(fillL, minOf(fillC, GamutEdge.maxChroma(fillL, h, Gamut.SRGB)), h))

            // The terminal's six colours: a palette colour of that hue where there is one.
            val ansiSix = ANSI_HUES.map { h ->
                val own = accents.filter { hueGap(it.hueOr(0.0), h) <= TAKE_WITHIN }.minByOrNull { hueGap(it.hueOr(0.0), h) }
                readable(own ?: made(h))
            }
            fun brighter(c: Colour): Colour {
                val o = c.oklch
                return readable(Colour.oklch((o.c1 + if (dark) 0.07 else -0.05).coerceIn(0.0, 1.0), o.c2 * 1.08, o.c3))
            }
            val black = inside(Colour.oklch(if (dark) bg.c1 + 0.13 else 0.3, gC, gHue))
            val brightBlack = muted
            val white = if (dark) readable(Colour.oklch(0.8, gC, gHue)) else readable(Colour.oklch(0.5, gC, gHue))
            val brightWhite = if (dark) readable(Colour.oklch(0.97, gC * 0.5, gHue)) else readable(Colour.oklch(0.4, gC, gHue))
            val ansi = listOf(black) + ansiSix + listOf(white) + listOf(brightBlack) + ansiSix.map(::brighter) + listOf(brightWhite)
            val red = ansiSix[0]; val green = ansiSix[1]; val yellow = ansiSix[2]; val blue = ansiSix[3]; val cyan = ansiSix[5]

            // Code: the palette's colours, most colourful first, filled out to five hues.
            val hues = spread(accents.map { it.hueOr(0.0) }, 5)
            val ownHues = hues.filter { h -> accents.any { hueGap(it.hueOr(0.0), h) < 1e-6 } }.toSet()
            fun ofHue(h: Double): Colour = readable(accents.firstOrNull { hueGap(it.hueOr(0.0), h) < 1e-6 } ?: made(h))
            val picks = hues.map(::ofHue)
            val madePicks = hues.indices.filter { hues[it] !in ownHues }.map { picks[it] }
            fun hueOf(c: Colour) = c.oklch.hueOr(0.0)
            // Keywords are what a theme is known by, so they take the palette's lead colour.
            val keyword = picks[0]
            // Strings are green and numbers warm in most themes: a palette colour near those hues
            // takes the part, or else the made-up colour nearest them, so the palette's own
            // colours stay free for functions and types.
            val stringC = accents.filter { hueGap(it.hueOr(0.0), 140.0) <= 45 }.map(::readable).filter { it != keyword }.maxByOrNull { it.oklch.c2 }
                ?: madePicks.filter { it != keyword }.minByOrNull { hueGap(hueOf(it), 140.0) } ?: picks[2]
            val numberC = accents.filter { hueGap(it.hueOr(0.0), 55.0) <= 40 }.map(::readable).filter { it != keyword && hueGap(hueOf(it), hueOf(stringC)) > 1 }.maxByOrNull { it.oklch.c2 }
                ?: madePicks.filter { it != keyword && it != stringC }.minByOrNull { hueGap(hueOf(it), 55.0) } ?: picks.last { it != keyword && it != stringC }
            // The rest, most colourful first: functions, then types.
            val rest = picks.drop(1).filter { it != stringC && it != numberC }
            val function = rest.getOrElse(0) { picks[1] }
            val type = rest.getOrElse(1) { picks[3] }
            val constant = readable(Mix.lerp(numberC, keyword, 0.35, Space.OKLAB))
            val syntax = Syntax(
                keyword = keyword,
                function = function,
                string = stringC,
                number = numberC,
                constant = constant,
                type = type,
                variable = fg,
                parameter = readable(Mix.lerp(fg, numberC, 0.45, Space.OKLAB)),
                property = readable(Mix.lerp(fg, function, 0.5, Space.OKLAB)),
                operator = readable(Mix.lerp(fg, keyword, 0.4, Space.OKLAB)),
                punctuation = readable(Mix.lerp(fg, muted, 0.5, Space.OKLAB)),
                tag = keyword,
                attribute = type,
                comment = muted,
            )
            val accent = inside(lead)
            val onAccent = if (Contrast.wcag(Colour.White, accent) >= Contrast.wcag(Colour.Black, accent)) Colour.White else Colour.Black
            return CodeScheme(
                dark = dark,
                background = inside(bg), surface = surface, line = line,
                selection = inside(Mix.lerp(bg, lead, if (dark) 0.32 else 0.24, Space.OKLAB)),
                border = border, foreground = fg, muted = muted,
                cursor = readable(lead, 3.0),
                accent = accent, onAccent = onAccent,
                ansi = ansi, syntax = syntax,
                error = red, warning = yellow, info = blue, hint = cyan,
                added = green, changed = blue, removed = red,
                textContrast = text, mutedContrast = mutedTarget,
            )
        }

        private fun inside(c: Colour): Colour = c.mapped(Gamut.SRGB).to(Space.SRGB).copy(alpha = 1.0)

        /** Degrees between two hues, the short way round. */
        fun hueGap(a: Double, b: Double): Double = abs(((a - b) % 360.0 + 540.0) % 360.0 - 180.0)

        /**
         * [n] hues: those given, in order, with near-repeats (within 25°) left out, then made-up
         * ones each in the middle of the widest gap left, so they stay as far apart as they can.
         */
        fun spread(given: List<Double>, n: Int): List<Double> {
            val out = ArrayList<Double>()
            for (h in given) if (out.size < n && out.none { hueGap(it, h) < 25.0 }) out += normHue(h)
            if (out.isEmpty()) out += 250.0
            while (out.size < n) {
                val sorted = out.sorted()
                var bestAt = 0.0; var bestGap = -1.0
                for (i in sorted.indices) {
                    val a = sorted[i]; val b = if (i == sorted.lastIndex) sorted[0] + 360.0 else sorted[i + 1]
                    if (b - a > bestGap) { bestGap = b - a; bestAt = a + (b - a) / 2 }
                }
                out += normHue(bestAt)
            }
            return out
        }
    }
}
