package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.platform.roundLong
import kotlin.math.abs

/**
 * A curve as CSS's cubic-bezier() draws it: from (0, 0) to (1, 1), bent by two handles. Every
 * number is from 0 to 1. CSS lets the heights go past that, but a blend cannot overshoot its end
 * colour; kept in, the curve never turns back, so each colour lies between the two ends.
 */
data class Bezier(val x1: Double, val y1: Double, val x2: Double, val y2: Double) {

    /** How high the curve is when it is [x] of the way across: x is what is solved for, not the curve's own parameter. */
    fun at(x: Double): Double = when {
        x.isNaN() || x <= 0.0 -> 0.0
        x >= 1.0 -> 1.0
        else -> axis(paramAt(x), y1, y2)
    }

    /** The parameter that puts the curve [x] across, for an [x] between 0 and 1. */
    private fun paramAt(x: Double): Double {
        // Newton's steps inside a bracket that always holds the answer. Where the curve stands
        // still, and a step would fly off, the bracket is halved instead.
        var lo = 0.0
        var hi = 1.0
        var t = x
        repeat(80) {
            val miss = axis(t, x1, x2) - x
            if (abs(miss) < 1e-13) return t
            if (miss > 0) hi = t else lo = t
            val slope = slope(t, x1, x2)
            val next = if (slope > 1e-9) t - miss / slope else -1.0
            t = if (next > lo && next < hi) next else (lo + hi) / 2
        }
        return t
    }

    /** The same curve run backwards: what a gap needs when its gradient is reversed. */
    fun reversed(): Bezier = Bezier(tidy(1 - x2), tidy(1 - y2), tidy(1 - x1), tidy(1 - y1))

    /**
     * The curve cut in two [x] of the way across, each half stretched back to fill its own
     * square, so a gap split there keeps its shape. A curve whose first handle reaches well past
     * its second can need one outside the square; that one is brought to the edge, which changes
     * the shape.
     */
    fun split(x: Double): Pair<Bezier, Bezier> {
        val t = paramAt(x.coerceIn(1e-6, 1 - 1e-6))
        val (xa, xb) = cut(x1, x2, t)
        val (ya, yb) = cut(y1, y2, t)
        return Bezier(xa.first, ya.first, xa.second, ya.second) to Bezier(xb.first, yb.first, xb.second, yb.second)
    }

    /** The four numbers as CSS writes them between the brackets of cubic-bezier(). */
    val text: String get() = listOf(x1, y1, x2, y2).joinToString(", ") { num(it, 3) }

    companion object {
        /** Reads four numbers from 0 to 1, with or without cubic-bezier( ) round them; null for anything else. */
        fun parse(text: String): Bezier? {
            val inside = text.trim().removePrefix("cubic-bezier").trim().removePrefix("(").removeSuffix(";").trim().removeSuffix(")").trim()
            val v = inside.split(Regex("[,\\s]+")).map { it.toDoubleOrNull() ?: return null }
            return if (v.size == 4) of(v) else null
        }

        /** A curve from its four numbers, or null when one is missing or not from 0 to 1. */
        fun of(v: List<Double>): Bezier? =
            if (v.size != 4 || v.any { it.isNaN() || it !in 0.0..1.0 }) null else Bezier(tidy(v[0]), tidy(v[1]), tidy(v[2]), tidy(v[3]))

        /** Three decimals: finer than a finger or an eye, and what [text] writes, so it reads back the same. */
        private fun tidy(v: Double) = roundLong(v * 1000) / 1000.0

        /** One coordinate of the curve at parameter [t], its handles at [a] and [b]. */
        private fun axis(t: Double, a: Double, b: Double): Double {
            val s = 1 - t
            return 3 * s * s * t * a + 3 * s * t * t * b + t * t * t
        }

        private fun slope(t: Double, a: Double, b: Double): Double {
            val s = 1 - t
            return 3 * s * s * a + 6 * s * t * (b - a) + 3 * t * t * (1 - b)
        }

        /** One coordinate of both halves at parameter [t] (de Casteljau's cut): each half's two handles, from 0 to 1. */
        private fun cut(a: Double, b: Double, t: Double): Pair<Pair<Double, Double>, Pair<Double, Double>> {
            fun mix(p: Double, q: Double) = p + (q - p) * t
            val p = mix(0.0, a); val q = mix(a, b); val r = mix(b, 1.0)
            val pq = mix(p, q); val qr = mix(q, r)
            val m = mix(pq, qr)
            fun share(v: Double, from: Double, to: Double) = tidy(if (to - from < 1e-12) 0.5 else ((v - from) / (to - from)).coerceIn(0.0, 1.0))
            return (share(p, 0.0, m) to share(pq, 0.0, m)) to (share(qr, m, 1.0) to share(r, m, 1.0))
        }
    }
}

/** The easings offered by name, with CSS's own curves for the first three. [CUSTOM] starts on CSS's `ease`. */
enum class EaseKind(val id: String, val curve: Bezier) {
    IN("in", Bezier(0.42, 0.0, 1.0, 1.0)),
    OUT("out", Bezier(0.0, 0.0, 0.58, 1.0)),
    IN_OUT("in-out", Bezier(0.42, 0.0, 0.58, 1.0)),
    CUSTOM("custom", Bezier(0.25, 0.1, 0.25, 1.0)),
    ;

    companion object {
        fun of(id: String): EaseKind? = entries.firstOrNull { it.id == id }
    }
}

/** How a blend runs from its start to its end. [kind] is kept beside the [curve], so a custom one stays custom while it happens to match another. */
data class Ease(val kind: EaseKind, val curve: Bezier = kind.curve) {
    fun reversed(): Ease = when (kind) {
        EaseKind.IN -> Ease(EaseKind.OUT)
        EaseKind.OUT -> Ease(EaseKind.IN)
        EaseKind.IN_OUT -> this
        EaseKind.CUSTOM -> Ease(EaseKind.CUSTOM, curve.reversed())
    }
}
