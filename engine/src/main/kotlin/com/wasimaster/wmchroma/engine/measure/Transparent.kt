package com.wasimaster.wmchroma.engine.measure

import com.wasimaster.wmchroma.engine.Colour
import kotlin.math.abs

/**
 * A translucent colour that looks like a solid one over a given background.
 *
 * [colour] is 8-bit sRGB with 8-bit alpha, and [background] and [solid] are the 8-bit colours it
 * was found for. [result] is what it makes over [background], rounded to 8 bits a channel, and
 * [off] is how many levels (of 255) its worst channel lands from [solid]. [gap] is the same
 * before rounding: half a level or less rounds away, though a renderer that rounds in another
 * order can land one level off.
 */
data class Transparent(
    val colour: Colour,
    val solid: Colour,
    val background: Colour,
    val result: Colour,
    val off: Int,
    val gap: Double,
) {
    companion object {
        /**
         * The sRGB colour with the lowest alpha that makes [solid] over [background]. Both are
         * taken as opaque 8-bit sRGB, mapped in first when they lie outside it.
         *
         * Every alpha is tried from 0 up. At each, a channel needs one particular value, which
         * must fit in 0 to 255 and, once rounded, still blend to the right level. Opaque always
         * works, so there is always an answer. Whole numbers throughout, so nothing hangs on how
         * a double rounds: 255 is odd, so no blend lands exactly between two levels.
         */
        fun over(solid: Colour, background: Colour): Transparent {
            val s = solid.copy(alpha = 1.0).toArgb()
            val b = background.copy(alpha = 1.0).toArgb()
            for (a in 0..255) {
                val r = channel(level(s, 16), level(b, 16), a)
                val g = channel(level(s, 8), level(b, 8), a)
                val bl = channel(level(s, 0), level(b, 0), a)
                val made = argb(255, blend(r, level(b, 16), a), blend(g, level(b, 8), a), blend(bl, level(b, 0), a))
                if (made != s) continue
                return answer(argb(a, r, g, bl), s, b)
            }
            return answer(s, s, b)
        }

        private fun answer(c: Int, s: Int, b: Int): Transparent {
            val a = level(c, 24)
            var off = 0
            var gap = 0.0
            var made = 255
            for (shift in intArrayOf(16, 8, 0)) {
                val f = level(c, shift)
                val want = level(s, shift)
                val got = blend(f, level(b, shift), a)
                made = (made shl 8) or got
                off = maxOf(off, abs(got - want))
                gap = maxOf(gap, abs(exact(f, level(b, shift), a) - 255 * want) / 255.0)
            }
            return Transparent(Colour.fromArgb(c), Colour.fromArgb(s), Colour.fromArgb(b), Colour.fromArgb(made), off, gap)
        }

        /** The channel value at alpha [a] over [b] that comes nearest [s], within 0 to 255. */
        private fun channel(s: Int, b: Int, a: Int): Int {
            if (a == 0) return s
            val down = Math.floorDiv(255 * s - b * (255 - a), a)
            val lo = down.coerceIn(0, 255)
            val hi = (down + 1).coerceIn(0, 255)
            return if (abs(exact(hi, b, a) - 255 * s) < abs(exact(lo, b, a) - 255 * s)) hi else lo
        }

        /** [f] at alpha [a] over [b], 255 times as large, so it stays a whole number. */
        private fun exact(f: Int, b: Int, a: Int): Int = f * a + b * (255 - a)

        /** The same, rounded to the nearest level. */
        private fun blend(f: Int, b: Int, a: Int): Int = (2 * exact(f, b, a) + 255) / 510

        private fun level(argb: Int, shift: Int): Int = (argb ushr shift) and 0xFF

        private fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
