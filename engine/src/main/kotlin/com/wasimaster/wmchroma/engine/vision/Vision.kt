package com.wasimaster.wmchroma.engine.vision

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference

/** Kinds of colour vision a preview can show. */
enum class Kind(val id: String) { NONE("none"), PROTAN("protan"), DEUTAN("deutan"), TRITAN("tritan"), ACHROMA("achroma");
    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** One way of seeing: a [kind], and how strong it is, from 0 to 1. */
data class Sight(val kind: Kind, val severity: Double = 1.0) {
    companion object {
        /**
         * [kind] at the [severity] a slider gives. Seeing no colour has no milder form here and
         * no slider, so it is always at full strength, wherever the slider was left.
         */
        fun of(kind: Kind, severity: Double) = Sight(kind, if (kind == Kind.ACHROMA) 1.0 else severity.coerceIn(0.0, 1.0))
    }
}

/**
 * Colour-vision simulation with the matrices of Machado, Oliveira and Fernandes (2009) at full
 * severity, applied to linear sRGB. Milder severities blend toward the identity, which is an
 * approximation of the paper's own per-severity tables; the app says "approximately" where it
 * shows a severity below full.
 */
object Vision {
    private val PROTAN = doubleArrayOf(
        0.152286, 1.052583, -0.204868,
        0.114503, 0.786281, 0.099216,
        -0.003882, -0.048116, 1.051998,
    )
    private val DEUTAN = doubleArrayOf(
        0.367322, 0.860646, -0.227968,
        0.280085, 0.672501, 0.047413,
        -0.011820, 0.042940, 0.968881,
    )
    private val TRITAN = doubleArrayOf(
        1.255528, -0.076749, -0.178779,
        -0.078411, 0.930809, 0.147602,
        0.004733, 0.691367, 0.303900,
    )
    private val ACHROMA = doubleArrayOf(
        0.2126729, 0.7151522, 0.0721750,
        0.2126729, 0.7151522, 0.0721750,
        0.2126729, 0.7151522, 0.0721750,
    )
    private val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

    /** The 3×3 matrix on linear sRGB for [kind] at [severity] (0 to 1), row by row. */
    fun matrix(kind: Kind, severity: Double = 1.0): DoubleArray {
        val full = when (kind) {
            Kind.NONE -> return IDENTITY
            Kind.PROTAN -> PROTAN
            Kind.DEUTAN -> DEUTAN
            Kind.TRITAN -> TRITAN
            Kind.ACHROMA -> ACHROMA
        }
        val s = severity.coerceIn(0.0, 1.0)
        return DoubleArray(9) { IDENTITY[it] + (full[it] - IDENTITY[it]) * s }
    }

    fun simulate(c: Colour, kind: Kind, severity: Double = 1.0): Colour {
        if (kind == Kind.NONE) return c
        val lin = c.mapped(Gamut.SRGB).to(Space.SRGB_LINEAR)
        val o = DoubleArray(3)
        Convert.mul(matrix(kind, severity), lin.c1, lin.c2, lin.c3, o)
        return Colour(Space.SRGB_LINEAR, o[0].coerceIn(0.0, 1.0), o[1].coerceIn(0.0, 1.0), o[2].coerceIn(0.0, 1.0), c.alpha).to(Space.SRGB)
    }

    fun simulate(c: Colour, sight: Sight): Colour = simulate(c, sight.kind, sight.severity)

    /**
     * Pairs in [palette] that someone with [kind] at [severity] would find hard to tell apart
     * (ΔE 2000 under [threshold]).
     */
    fun confusable(palette: List<Colour>, kind: Kind, threshold: Double = 6.0, severity: Double = 1.0): List<Pair<Int, Int>> {
        // Turned to Lab once each: every pair measures there.
        val real = palette.map { it.to(Space.LAB) }
        val sim = palette.map { simulate(it, kind, severity).to(Space.LAB) }
        val out = ArrayList<Pair<Int, Int>>()
        for (i in palette.indices) for (j in i + 1 until palette.size) {
            // Only pairs that are distinct to typical vision count: two near-identical colours are the palette's own choice.
            if (Difference.de2000(sim[i], sim[j]) < threshold && Difference.de2000(real[i], real[j]) >= threshold) out += i to j
        }
        return out
    }
}
