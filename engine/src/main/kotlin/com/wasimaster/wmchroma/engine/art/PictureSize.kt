package com.wasimaster.wmchroma.engine.art

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A picture's width and height in pixels. */
data class PixelSize(val w: Int, val h: Int) {
    val short: Int get() = minOf(w, h)
    val long: Int get() = maxOf(w, h)
    val wide: Boolean get() = w > h

    /** The height for a width of 1, as a [Scene] is measured. */
    val aspect: Double get() = h.toDouble() / w

    /** The same size on its side ([wide]) or upright. */
    fun turned(wide: Boolean): PixelSize = if (wide) PixelSize(long, short) else PixelSize(short, long)

    /** The same shape, as large as fits in [short] by [long] pixels, whichever way up it is. */
    fun within(short: Int, long: Int): PixelSize {
        val k = minOf(short.toDouble() / this.short, long.toDouble() / this.long)
        return PixelSize((w * k).roundToInt().coerceAtLeast(1), (h * k).roundToInt().coerceAtLeast(1))
    }

    /** Whether [other] has this shape, give or take the pixel a side is rounded by. */
    fun sameShape(other: PixelSize): Boolean = abs(aspect / other.aspect - 1) < 0.005
}

/** The shapes a wallpaper comes in: this device's screen, a ratio of [long] to [short], or any size typed in. */
enum class Frame(val id: String, val long: Double = 0.0, val short: Double = 0.0) {
    SCREEN("screen"),
    R20_9("20-9", 20.0, 9.0),
    R195_9("19.5-9", 19.5, 9.0),
    R16_9("16-9", 16.0, 9.0),
    R16_10("16-10", 16.0, 10.0),
    R3_2("3-2", 3.0, 2.0),
    R4_3("4-3", 4.0, 3.0),
    SQUARE("1-1", 1.0, 1.0),
    R21_9("21-9", 21.0, 9.0),
    R32_9("32-9", 32.0, 9.0),
    CUSTOM("custom");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: SCREEN
    }
}

/** The sizes a wallpaper can be made at. */
object PictureSizes {
    const val MIN_SIDE = 240
    const val MAX_SIDE = 5120

    /** A 5K screen. More than this, and a phone may not have the memory to write the file. */
    const val MAX_PIXELS = 5120 * 2880

    /** The short sides screens are sold with: HD, Full HD, QHD and 4K. */
    private val COMMON = listOf(720, 1080, 1440, 2160)

    fun allowed(s: PixelSize): Boolean = s.short >= MIN_SIDE && s.long <= MAX_SIDE && s.w.toLong() * s.h <= MAX_PIXELS

    /** [s], or the largest size of its shape that is allowed. */
    fun fitted(s: PixelSize): PixelSize {
        if (s.long <= MAX_SIDE && s.w.toLong() * s.h <= MAX_PIXELS) return s
        val k = minOf(MAX_SIDE.toDouble() / s.long, sqrt(MAX_PIXELS / (s.w.toDouble() * s.h)))
        return PixelSize((s.w * k).toInt(), (s.h * k).toInt())
    }

    /** The sizes [frame] comes in, upright, smallest first. This screen's own short side is always among those tried. */
    fun choices(frame: Frame, screen: PixelSize): List<PixelSize> {
        val own = fitted(screen).turned(wide = false)
        return (COMMON + own.short).distinct().sorted().map { upright(frame, it, own) }.filter(::allowed)
    }

    private fun upright(frame: Frame, short: Int, own: PixelSize): PixelSize {
        val long = when {
            frame == Frame.SCREEN || frame == Frame.CUSTOM -> if (short == own.short) own.long else even(short * own.long.toDouble() / own.short)
            // Screens sold as 21:9 are only near it.
            frame == Frame.R21_9 && short == 1080 -> 2560
            frame == Frame.R21_9 && short == 1440 -> 3440
            frame == Frame.R21_9 && short == 2160 -> 5120
            frame == Frame.SQUARE -> short
            else -> even(short * frame.long / frame.short)
        }
        return PixelSize(short, long)
    }

    private fun even(x: Double): Int = (x / 2).roundToInt() * 2
}

/**
 * The size chosen for a wallpaper: a shape, its short side in pixels (0 for this screen's own)
 * and which way up it is. [custom] is used only by [Frame.CUSTOM].
 */
data class SizeChoice(
    val frame: Frame = Frame.SCREEN,
    val short: Int = 0,
    val wide: Boolean = false,
    val custom: PixelSize = PixelSize(1080, 1920),
) {
    /** The size in pixels on a device whose screen is [screen]. */
    fun size(screen: PixelSize): PixelSize {
        if (frame == Frame.CUSTOM) return custom
        val own = PictureSizes.fitted(screen)
        val all = PictureSizes.choices(frame, screen)
        val want = if (short == 0) own.short else short
        // A shape too long for that many pixels takes the most it can have.
        val found = all.lastOrNull { it.short <= want } ?: all.firstOrNull() ?: own
        return found.turned(wide)
    }
}
