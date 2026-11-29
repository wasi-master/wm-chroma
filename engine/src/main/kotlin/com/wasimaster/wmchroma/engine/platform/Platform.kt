package com.wasimaster.wmchroma.engine.platform

import com.wasimaster.wmchroma.engine.image.Fast
import kotlin.math.roundToLong

// What the engine took from java.*, for every target. Where a result could differ, the JVM keeps
// Java's own call, so the phone's output stays as it was, and the browser uses the portable one
// here. PortableTest holds the portable ones to Java's results.

/** [v] with [places] decimals, as Java's `"%.nf"` in the root locale. */
expect fun fixed(v: Double, places: Int): String

/** Runs [band] for each number below [n], across the cores where there are threads. */
expect fun forBands(n: Int, band: (Int) -> Unit)

/** How many bands can run at once. */
expect val cores: Int

expect fun nowMillis(): Long

/** As `Math.toRadians`: one multiplication, by the same constant. */
fun toRadians(degrees: Double): Double = degrees * 0.017453292519943295

/** As `Math.toDegrees`. */
fun toDegrees(radians: Double): Double = radians * 57.29577951308232

/** As `Math.round`, which gives 0 for NaN where Kotlin's own rounding throws. */
fun roundLong(v: Double): Long = if (v.isNaN()) 0L else v.roundToLong()

/** [f] as IEEE half-precision bits, rounded to nearest even, as `android.util.Half.toHalf` does. */
fun halfBits(f: Float): Short = Fast.half(f)

/** [v]'s 32 bits in hex, at least [width] digits. */
fun hexDigits(v: Int, width: Int, upper: Boolean = false): String =
    v.toUInt().toString(16).padStart(width, '0').let { if (upper) it.uppercase() else it }

/** [n] bytes from [at] as ISO-8859-1, which also reads any ASCII. */
fun latin1(bytes: ByteArray, at: Int = 0, n: Int = bytes.size - at): String {
    require(at >= 0 && n >= 0 && n <= bytes.size - at)
    return CharArray(n) { (bytes[at + it].toInt() and 0xFF).toChar() }.concatToString()
}

/** [n] bytes from [at] as UTF-16BE. An odd last byte or half of a surrogate pair reads as U+FFFD. */
fun utf16be(bytes: ByteArray, at: Int = 0, n: Int = bytes.size - at): String {
    require(at >= 0 && n >= 0 && n <= bytes.size - at)
    val out = StringBuilder(n / 2 + 1)
    var i = 0
    fun unit(k: Int) = (((bytes[at + k].toInt() and 0xFF) shl 8) or (bytes[at + k + 1].toInt() and 0xFF)).toChar()
    while (i + 1 < n) {
        val c = unit(i)
        i += 2
        when {
            c.isHighSurrogate() && i + 1 < n && unit(i).isLowSurrogate() -> { out.append(c).append(unit(i)); i += 2 }
            c.isSurrogate() -> out.append('�')
            else -> out.append(c)
        }
    }
    if (i < n) out.append('�')
    return out.toString()
}

/** Reads bytes in order, and throws an ordinary exception at the end on every target. */
class ByteCursor(private val bytes: ByteArray) {
    var position = 0
        private set
    val remaining: Int get() = bytes.size - position

    fun u8(): Int {
        require(position < bytes.size) { "Out of bytes" }
        return bytes[position++].toInt() and 0xFF
    }

    fun s16(): Int = ((u8() shl 8) or u8()).toShort().toInt()

    fun s32(): Int = (u8() shl 24) or (u8() shl 16) or (u8() shl 8) or u8()

    fun take(n: Int): ByteArray {
        require(n in 0..remaining) { "Out of bytes" }
        return bytes.copyOfRange(position, position + n).also { position += n }
    }
}

/**
 * A heap with java.util.PriorityQueue's sifting, so that things which compare equal come out in
 * the same order as they did there.
 */
class Heap<T>(private val order: Comparator<in T>) : Iterable<T> {
    private val items = ArrayList<T>()

    operator fun plusAssign(item: T) {
        items.add(item)
        var k = items.lastIndex
        while (k > 0) {
            val parent = (k - 1) ushr 1
            if (order.compare(item, items[parent]) >= 0) break
            items[k] = items[parent]
            k = parent
        }
        items[k] = item
    }

    fun poll(): T? {
        if (items.isEmpty()) return null
        val top = items[0]
        val last = items.removeAt(items.lastIndex)
        val n = items.size
        if (n > 0) {
            var k = 0
            while (k < n ushr 1) {
                var child = 2 * k + 1
                if (child + 1 < n && order.compare(items[child], items[child + 1]) > 0) child++
                if (order.compare(last, items[child]) <= 0) break
                items[k] = items[child]
                k = child
            }
            items[k] = last
        }
        return top
    }

    override fun iterator(): Iterator<T> = items.iterator()
}

/**
 * [fixed] without Java: the shortest decimal that reads back as [v], rounded half up, which is
 * what Java's formatter does.
 */
fun fixedPortable(v: Double, places: Int): String {
    if (v.isNaN()) return "NaN"
    val negative = v < 0 || (v == 0.0 && 1 / v < 0)
    val sign = if (negative) "-" else ""
    if (v.isInfinite()) return sign + "Infinity"
    // digits × 10^-scale
    val text = kotlin.math.abs(v).toString().lowercase()
    val mantissa = text.substringBefore('e')
    val exponent = text.substringAfter('e', "0").toInt()
    var digits = mantissa.replace(".", "")
    var scale = mantissa.substringAfter('.', "").length - exponent
    if (scale < 0) { digits += "0".repeat(-scale); scale = 0 }
    if (digits.length <= scale) digits = digits.padStart(scale + 1, '0')
    if (scale > places) {
        val cut = digits.length - (scale - places)
        val up = digits[cut] >= '5'
        digits = digits.substring(0, cut)
        if (up) digits = increment(digits)
    } else {
        digits += "0".repeat(places - scale)
    }
    if (digits.length <= places) digits = digits.padStart(places + 1, '0')
    val whole = digits.substring(0, digits.length - places).trimStart('0').ifEmpty { "0" }
    return if (places == 0) sign + whole else sign + whole + "." + digits.substring(digits.length - places)
}

private fun increment(digits: String): String {
    val c = digits.toCharArray()
    var i = c.lastIndex
    while (i >= 0 && c[i] == '9') c[i--] = '0'
    if (i < 0) return "1" + c.concatToString()
    c[i] = c[i] + 1
    return c.concatToString()
}
