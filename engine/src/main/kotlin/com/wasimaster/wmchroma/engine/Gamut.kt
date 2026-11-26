package com.wasimaster.wmchroma.engine

import com.materialkolor.hct.Hct
import kotlin.math.sqrt

/** OKLab distance, the measure CSS gamut mapping stops on. */
fun deltaEOk(a: Colour, b: Colour): Double {
    val x = a.oklab; val y = b.oklab
    val dl = x.c1 - y.c1; val da = x.c2 - y.c2; val db = x.c3 - y.c3
    return sqrt(dl * dl + da * da + db * db)
}

/**
 * CSS Color 4 gamut mapping: hold lightness and hue in OKLCH and lower chroma until the clipped
 * colour is within a just noticeable difference of the reduced one. Clipping alone shifts hue;
 * this keeps the hue and gives up only what the screen cannot show.
 */
object GamutMap {
    private const val JND = 0.02
    private const val EPS = 0.0001

    fun clip(c: Colour, g: Gamut): Colour {
        val d = c.to(g.space)
        return Colour(g.space, d.c1.coerceIn(0.0, 1.0), d.c2.coerceIn(0.0, 1.0), d.c3.coerceIn(0.0, 1.0), c.alpha)
    }

    fun map(origin: Colour, g: Gamut): Colour {
        if (origin.space == g.space && origin.inGamut(g, 0.0)) return origin
        val ok = origin.oklch
        val l = ok.c1
        if (l >= 1.0) return Colour(g.space, 1.0, 1.0, 1.0, origin.alpha)
        if (l <= 0.0) return Colour(g.space, 0.0, 0.0, 0.0, origin.alpha)
        if (origin.inGamut(g, 0.0)) return origin.to(g.space)
        var current = ok
        var clipped = clip(current, g)
        if (deltaEOk(clipped, current) < JND) return clipped
        var min = 0.0
        var max = ok.c2
        var minInGamut = true
        while (max - min > EPS) {
            val chroma = (min + max) / 2
            current = current.copy(c2 = chroma)
            if (minInGamut && current.inGamut(g, 0.0)) {
                min = chroma
                continue
            }
            clipped = clip(current, g)
            val e = deltaEOk(clipped, current)
            if (e < JND) {
                if (JND - e < EPS) return clipped
                minInGamut = false
                min = chroma
            } else {
                max = chroma
            }
        }
        return clipped
    }
}

/** Where a gamut ends, for the fence drawn on a picker and the chroma a slider can reach. */
object GamutEdge {
    /** The largest OKLCH chroma at lightness [l] and hue [h] that [g] can show. */
    fun maxChroma(l: Double, h: Double, g: Gamut, limit: Double = 0.5): Double {
        if (l <= 0.0 || l >= 1.0) return 0.0
        val out = DoubleArray(3)
        var lo = 0.0
        var hi = limit
        repeat(24) {
            val mid = (lo + hi) / 2
            Convert.oklchToLinear(l, mid, h, g, out)
            if (inUnit(out)) lo = mid else hi = mid
        }
        return lo
    }

    /**
     * The fence at hue [h]: for each of [steps] lightness rows from top (L = 1) to bottom
     * (L = 0), the largest chroma in [g]. [out] gets [steps] values.
     */
    fun fence(h: Double, g: Gamut, steps: Int, out: DoubleArray) {
        for (i in 0 until steps) {
            val l = 1.0 - i.toDouble() / (steps - 1)
            out[i] = maxChroma(l, h, g)
        }
    }

    internal fun inUnit(rgbLinear: DoubleArray, eps: Double = 1e-7): Boolean =
        rgbLinear[0] >= -eps && rgbLinear[0] <= 1 + eps &&
            rgbLinear[1] >= -eps && rgbLinear[1] <= 1 + eps &&
            rgbLinear[2] >= -eps && rgbLinear[2] <= 1 + eps
}

/** Where sRGB ends in HCT, which is made from sRGB: the most chroma a hue has at each tone. */
object HctEdge {
    /** How far past the edge a chroma may be and still count as on it: HCT lands on 8-bit colours. */
    const val SLACK = 0.5

    /** The largest HCT chroma at [hue] and [tone] (0 to 100) that sRGB holds. */
    fun maxChroma(hue: Double, tone: Double): Double {
        if (tone <= 0.0 || tone >= 100.0) return 0.0
        // Asked for more chroma than there is, Material's solver gives the most there is at that hue and tone.
        return Hct.from(hue, 200.0, tone).chroma
    }
}
