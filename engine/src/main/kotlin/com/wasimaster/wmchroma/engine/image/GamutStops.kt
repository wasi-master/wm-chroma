package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Where a lightness or chroma slider of OKLCH or CIE LCH leaves a gamut, for its thumb to stop
 * at. Each stop is the last value a person would read off the slider that is still inside: a
 * thousandth in OKLCH, a tenth in CIE LCH, rounded towards the inside. So the colour a stop
 * gives is always one the gamut holds.
 *
 * A search, if a short one: ask once at the start of a drag, not on every move.
 */
object GamutStops {
    /**
     * The stops along [channel] of [colour]'s space, lowest first, for every one of [gamuts]. None
     * for a hue, for any other space, and where the slider never leaves a gamut or is never in it.
     */
    fun of(colour: Colour, channel: Int, gamuts: List<Gamut>): DoubleArray {
        val space = colour.space
        if ((space != Space.OKLCH && space != Space.LCH) || channel !in 0..1) return DoubleArray(0)
        val base = if (colour.c3.isNaN()) colour.copy(c3 = 0.0) else colour
        if (listOf(base.c1, base.c2, base.c3).any { !it.isFinite() }) return DoubleArray(0)
        val ch = space.channels[channel]
        val perUnit = if (space == Space.LCH) 10.0 else 1000.0
        val found = ArrayList<Double>()
        for (g in gamuts) {
            val inside = { v: Double -> base.with(channel, v).inGamut(g, 0.0) }
            fun look(from: Double, to: Double) {
                // Past the slider's end there is nothing to stop.
                if (to <= ch.min || to >= ch.max) return
                last(from, to, perUnit, inside)?.let { if (it > ch.min && it < ch.max) found += it }
            }
            if (channel == 1) {
                look(0.0, Slices.maxChroma(space, base.c1, base.c3, g))
            } else {
                val r = toRadians(base.c3)
                val range = DoubleArray(2)
                if (base.c2 <= 0.0 || !Slices.lightnessRange(space, base.c2, cos(r), sin(r), g, range)) continue
                val middle = (range[0] + range[1]) / 2
                look(middle, range[0])
                look(middle, range[1])
            }
        }
        return found.distinct().sorted().toDoubleArray()
    }

    /**
     * The last value that is [inside] on the way from [from], which must be, to [to], which need
     * not quite be: the searches [to] comes from allow a hair that is plain to see near black. In
     * whole steps of 1/[perUnit], rounded back towards [from]; null when there is no such step.
     */
    private fun last(from: Double, to: Double, perUnit: Double, inside: (Double) -> Boolean): Double? {
        if (!inside(from)) return null
        var near = from
        if (inside(to)) near = to else {
            var far = to
            repeat(30) {
                val m = (near + far) / 2
                if (inside(m)) near = m else far = m
            }
        }
        val step = if (to > from) floor(near * perUnit) / perUnit else ceil(near * perUnit) / perUnit
        val between = if (to > from) step > from else step < from
        return step.takeIf { between && inside(it) }
    }
}
