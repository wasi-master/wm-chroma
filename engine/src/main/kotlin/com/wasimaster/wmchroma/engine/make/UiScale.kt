package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference

/** What each of the twelve steps of a [UiScale] is for, in order. */
enum class UiUse {
    APP_BACKGROUND, SUBTLE_BACKGROUND, COMPONENT, HOVER, ACTIVE,
    SUBTLE_BORDER, BORDER, STRONG_BORDER,
    SOLID, SOLID_HOVER,
    LOW_TEXT, HIGH_TEXT,
}

/**
 * Twelve steps of one hue for building an interface, each made for a job. [steps] are in the
 * order of [UiUse]: five backgrounds, three borders, a solid with its hover, and two text
 * colours. Every step but the base is 8-bit sRGB, and its contrast is measured on those 8 bits,
 * after gamut mapping, so what passes here passes once copied as hex.
 *
 * - The text steps read on all five backgrounds: [LOW_TEXT] or better, and [HIGH_TEXT] or better.
 * - The strong border reaches [STRONG_BORDER] on the two page backgrounds, so it can be the only
 *   outline a control has.
 * - The solid is the base colour itself when [baseUsed]. A base too close to the app background
 *   to see as a button is moved, keeping its hue, until it reaches [STRONG_BORDER] on it.
 * - [label], white or black, reads at 4.5:1 or better on the solid and on its hover.
 */
class UiScale private constructor(val dark: Boolean, val steps: List<Colour>, val baseUsed: Boolean, val label: Colour) {
    operator fun get(use: UiUse): Colour = steps[use.ordinal]

    /** The backgrounds a step is promised to read or show on, or none. */
    fun groundsFor(use: UiUse): List<Colour> = when (use) {
        UiUse.LOW_TEXT, UiUse.HIGH_TEXT -> steps.take(BACKGROUNDS)
        UiUse.STRONG_BORDER -> steps.take(PAGES)
        else -> emptyList()
    }

    /** The least contrast [use] has with any of [groundsFor] it, or null when nothing is promised. */
    fun worst(use: UiUse): Double? = groundsFor(use).minOfOrNull { Contrast.wcag(this[use], it) }

    /** The least contrast [label] has on the solid and its hover. */
    val labelContrast: Double get() = minOf(Contrast.wcag(label, this[UiUse.SOLID]), Contrast.wcag(label, this[UiUse.SOLID_HOVER]))

    companion object {
        /** What low-contrast text reaches, at least, on steps 1 to 5: WCAG AA for body text. */
        const val LOW_TEXT = 4.5

        /** What high-contrast text reaches, at least, on steps 1 to 5: WCAG AAA. */
        const val HIGH_TEXT = 7.0

        /** What the strong border reaches, at least, on steps 1 and 2: WCAG's 3:1 for controls. */
        const val STRONG_BORDER = 3.0

        private const val BACKGROUNDS = 5
        private const val PAGES = 2

        /** Closer to the app background than either of these, a solid would not stand out from it. */
        private const val CLEAR_RATIO = 1.2
        private const val CLEAR_DE = 12.0

        // OKLCH lightness of steps 1 to 7. The gaps widen from the page to the border, and are
        // wider in the dark, where a small step shows less.
        private val LIGHT = doubleArrayOf(0.992, 0.978, 0.955, 0.932, 0.906, 0.868, 0.815)
        private val DARK = doubleArrayOf(0.175, 0.205, 0.245, 0.280, 0.315, 0.365, 0.430)

        /** The share of the base's chroma those steps take: a trace on the page, half on the border. */
        private val TINT = doubleArrayOf(0.04, 0.08, 0.16, 0.24, 0.32, 0.40, 0.50)

        /** The scale grown from [base], opaque, for a light or a [dark] interface. */
        fun of(base: Colour, dark: Boolean): UiScale {
            val solidBase = base.copy(alpha = 1.0)
            val ok = solidBase.mapped(Gamut.SRGB).oklch
            val hue = ok.hueOr(0.0)
            val chroma = ok.c2
            val away = if (dark) 1 else -1

            fun at(l: Double, c: Double): Colour {
                val x = l.coerceIn(0.0, 1.0)
                return Colour.fromArgb(Colour.oklch(x, minOf(c, GamutEdge.maxChroma(x, hue, Gamut.SRGB)), hue).toArgb())
            }

            // The first lightness from [from], going away from the page, that reaches [target] on
            // all of [on]. Black or white ends it, and one of them always does reach it.
            fun reach(from: Double, c: Double, on: List<Colour>, target: Double): Colour {
                var l = from.coerceIn(0.0, 1.0)
                while (true) {
                    val made = at(l, c)
                    val end = if (dark) l >= 1.0 else l <= 0.0
                    if (end || on.all { Contrast.wcag(made, it) >= target }) return made
                    l = (l + away * 0.005).coerceIn(0.0, 1.0)
                }
            }

            val levels = if (dark) DARK else LIGHT
            val quiet = levels.indices.map { at(levels[it], chroma * TINT[it]) }
            val page = quiet.first()
            val strong = reach(if (dark) 0.5 else 0.72, chroma * 0.65, quiet.take(PAGES), STRONG_BORDER)

            fun clear(c: Colour) = Contrast.wcag(c, page) >= CLEAR_RATIO && Difference.de2000(c.mapped(Gamut.SRGB), page) >= CLEAR_DE
            val baseUsed = clear(solidBase)
            val solid = if (baseUsed) solidBase else reach(ok.c1, chroma, listOf(page), STRONG_BORDER)

            // The hover moves away from the label, so the label only gets easier to read, unless
            // there is no room that way or it would sink into the page.
            val solidOk = solid.mapped(Gamut.SRGB).oklch
            fun best(vararg on: Colour): Colour =
                listOf(Colour.White, Colour.Black).maxBy { ink -> on.minOf { Contrast.wcag(ink, it) } }
            fun shade(lighter: Boolean): Pair<Double, Colour> {
                // Near black a small step up would not show, so it starts from a dark grey.
                val l = if (lighter) maxOf(solidOk.c1 + 0.05, 0.17) else solidOk.c1 - 0.05
                return l to at(l, solidOk.c2)
            }
            val lighten = best(solid) == Colour.Black
            val (l, first) = shade(lighten)
            val hover = if (l in 0.1..0.97 && clear(first)) first else shade(!lighten).second

            val low = reach(if (dark) 0.74 else 0.56, minOf(chroma * 0.85, 0.17), quiet.take(BACKGROUNDS), LOW_TEXT)
            val lowL = low.oklch.c1
            val high = reach(if (dark) maxOf(0.93, lowL + 0.08) else minOf(0.29, lowL - 0.1), minOf(chroma * 0.35, 0.06), quiet.take(BACKGROUNDS), HIGH_TEXT)
            return UiScale(dark, quiet + listOf(strong, solid, hover, low, high), baseUsed, best(solid, hover))
        }
    }
}
