package com.wasimaster.wmchroma.ui.files

import com.wasimaster.wmchroma.compat.Bitmap
import kotlin.math.abs

/**
 * A QR image of [text], black on white, with a quiet zone, for scanning with a phone; null when
 * it is too long for one. Error correction is level M, as on the phone.
 */
fun qrBitmap(text: String, size: Int = 768): Bitmap? {
    val qr = Qr.of(text.encodeToByteArray()) ?: return null
    val across = qr.size + 4
    val scale = maxOf(1, size / across)
    val px = across * scale
    val pixels = IntArray(px * px) { i ->
        if (qr.dark(i % px / scale - 2, i / px / scale - 2)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    return Bitmap.createBitmap(pixels, px, px, Bitmap.Config.ARGB_8888)
}

/** ISO/IEC 18004, as far as bytes at level M: version [version], which is [size] modules across. */
internal class Qr private constructor(private val version: Int, data: ByteArray) {
    val size = version * 4 + 17
    private val modules = Array(size) { BooleanArray(size) }

    /** Modules that are part of the symbol itself, which no mask changes. */
    private val fixed = Array(size) { BooleanArray(size) }

    /** Whether the module at column [x] and row [y] is dark; outside the symbol, none is. */
    fun dark(x: Int, y: Int): Boolean = x in 0 until size && y in 0 until size && modules[y][x]

    init {
        drawPatterns()
        drawData(withCorrection(data))
        val best = (0 until 8).minBy { mask ->
            applyMask(mask)
            drawFormat(mask)
            penalty().also { applyMask(mask) }
        }
        applyMask(best)
        drawFormat(best)
    }

    private fun set(x: Int, y: Int, dark: Boolean) {
        modules[y][x] = dark
        fixed[y][x] = true
    }

    private fun drawPatterns() {
        for (i in 0 until size) {
            set(6, i, i % 2 == 0)
            set(i, 6, i % 2 == 0)
        }
        for ((cx, cy) in listOf(3 to 3, size - 4 to 3, 3 to size - 4)) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx
                val y = cy + dy
                if (x in 0 until size && y in 0 until size) set(x, y, maxOf(abs(dx), abs(dy)).let { it != 2 && it != 4 })
            }
        }
        val at = alignment()
        for (i in at.indices) for (j in at.indices) {
            val onFinder = (i == 0 && j == 0) || (i == 0 && j == at.lastIndex) || (i == at.lastIndex && j == 0)
            if (!onFinder) for (dy in -2..2) for (dx in -2..2) set(at[i] + dx, at[j] + dy, maxOf(abs(dx), abs(dy)) != 1)
        }
        // Holds the format's place until a mask is chosen.
        drawFormat(0)
        if (version >= 7) {
            var rem = version
            repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
            val bits = (version shl 12) or rem
            for (i in 0 until 18) {
                val dark = (bits ushr i) and 1 != 0
                set(size - 11 + i % 3, i / 3, dark)
                set(i / 3, size - 11 + i % 3, dark)
            }
        }
    }

    private fun alignment(): IntArray {
        if (version == 1) return IntArray(0)
        val count = version / 7 + 2
        val step = if (version == 32) 26 else (version * 4 + count * 2 + 1) / (count * 2 - 2) * 2
        return IntArray(count) { if (it == 0) 6 else size - 7 - (count - 1 - it) * step }
    }

    private fun drawFormat(mask: Int) {
        // Level M is 00, so the data is the mask alone.
        var rem = mask
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = ((mask shl 10) or rem) xor 0x5412
        fun bit(i: Int) = (bits ushr i) and 1 != 0
        for (i in 0..5) set(8, i, bit(i))
        set(8, 7, bit(6))
        set(8, 8, bit(7))
        set(7, 8, bit(8))
        for (i in 9 until 15) set(14 - i, 8, bit(i))
        for (i in 0 until 8) set(size - 1 - i, 8, bit(i))
        for (i in 8 until 15) set(8, size - 15 + i, bit(i))
        set(8, size - 8, true)
    }

    private fun drawData(words: ByteArray) {
        var i = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) for (j in 0..1) {
                val x = right - j
                val y = if ((right + 1) and 2 == 0) size - 1 - vert else vert
                if (!fixed[y][x] && i < words.size * 8) {
                    modules[y][x] = (words[i ushr 3].toInt() ushr (7 - (i and 7))) and 1 != 0
                    i++
                }
            }
            right -= 2
        }
    }

    private fun applyMask(mask: Int) {
        for (y in 0 until size) for (x in 0 until size) {
            val flip = when (mask) {
                0 -> (x + y) % 2
                1 -> y % 2
                2 -> x % 3
                3 -> (x + y) % 3
                4 -> (x / 3 + y / 2) % 2
                5 -> x * y % 2 + x * y % 3
                6 -> (x * y % 2 + x * y % 3) % 2
                else -> ((x + y) % 2 + x * y % 3) % 2
            } == 0
            if (flip && !fixed[y][x]) modules[y][x] = !modules[y][x]
        }
    }

    /** How hard the symbol would be to read: lower is better. */
    private fun penalty(): Int {
        var total = 0
        for (turned in listOf(false, true)) {
            fun at(line: Int, i: Int) = if (turned) modules[i][line] else modules[line][i]
            for (line in 0 until size) {
                var run = 1
                for (i in 1..size) {
                    if (i < size && at(line, i) == at(line, i - 1)) run++ else {
                        if (run >= 5) total += run - 2
                        run = 1
                    }
                }
                // Anything that looks like a corner mark with white beside it.
                for (i in 0..size - 11) {
                    if (LIKE_FINDER.indices.all { at(line, i + it) == LIKE_FINDER[it] }) total += 40
                    if (LIKE_FINDER.indices.all { at(line, i + it) == LIKE_FINDER[10 - it] }) total += 40
                }
            }
        }
        for (y in 0 until size - 1) for (x in 0 until size - 1) {
            val c = modules[y][x]
            if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) total += 3
        }
        val dark = modules.sumOf { row -> row.count { it } }
        return total + abs(dark * 20 - size * size * 10) / (size * size) * 10
    }

    /** [data] in its blocks, each with its correction words, one word of each block at a time. */
    private fun withCorrection(data: ByteArray): ByteArray {
        val blocks = BLOCKS[version]
        val ecc = WORDS[version]
        val raw = rawWords(version)
        val short = blocks - raw % blocks
        val shortSize = raw / blocks
        val generator = generator(ecc)
        var k = 0
        val made = List(blocks) { i ->
            val part = data.copyOfRange(k, k + shortSize - ecc + if (i < short) 0 else 1)
            k += part.size
            part to remainder(part, generator)
        }
        val out = ByteArray(raw)
        var n = 0
        for (i in 0..shortSize - ecc) for ((part, _) in made) if (i < part.size) out[n++] = part[i]
        for (i in 0 until ecc) for ((_, extra) in made) out[n++] = extra[i]
        return out
    }

    companion object {
        private val LIKE_FINDER = booleanArrayOf(true, false, true, true, true, false, true, false, false, false, false)

        /** Correction words in each block, by version, at level M. */
        private val WORDS = intArrayOf(
            0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26,
            26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28,
        )

        /** Blocks, by version, at level M. */
        private val BLOCKS = intArrayOf(
            0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16,
            17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49,
        )

        /** The smallest symbol that holds [bytes], or null past the largest. */
        fun of(bytes: ByteArray): Qr? {
            for (version in 1..40) {
                val room = rawWords(version) - WORDS[version] * BLOCKS[version]
                val countBits = if (version < 10) 8 else 16
                if (4 + countBits + bytes.size * 8 > room * 8) continue
                val out = ByteArray(room)
                var at = 0
                fun put(value: Int, bits: Int) {
                    for (i in bits - 1 downTo 0) {
                        if ((value ushr i) and 1 != 0) out[at ushr 3] = (out[at ushr 3].toInt() or (0x80 ushr (at and 7))).toByte()
                        at++
                    }
                }
                put(4, 4)
                put(bytes.size, countBits)
                for (b in bytes) put(b.toInt() and 0xFF, 8)
                // Up to four zeros to end on, then zeros to a whole word: all there already.
                at = (minOf(at + 4, room * 8) + 7) / 8 * 8
                var pad = 0xEC
                while (at < room * 8) {
                    put(pad, 8)
                    pad = pad xor 0xEC xor 0x11
                }
                return Qr(version, out)
            }
            return null
        }

        /** Words of data and correction a version holds. */
        private fun rawWords(version: Int): Int {
            var bits = (16 * version + 128) * version + 64
            if (version >= 2) {
                val count = version / 7 + 2
                bits -= (25 * count - 10) * count - 55
                if (version >= 7) bits -= 36
            }
            return bits / 8
        }

        private fun times(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor (((y ushr i) and 1) * x)
            }
            return z
        }

        private fun generator(degree: Int): IntArray {
            val out = IntArray(degree)
            out[degree - 1] = 1
            var root = 1
            repeat(degree) {
                for (j in out.indices) out[j] = times(out[j], root) xor if (j + 1 < degree) out[j + 1] else 0
                root = times(root, 2)
            }
            return out
        }

        private fun remainder(data: ByteArray, generator: IntArray): ByteArray {
            val out = IntArray(generator.size)
            for (b in data) {
                val factor = (b.toInt() and 0xFF) xor out[0]
                out.copyInto(out, 0, 1)
                out[out.lastIndex] = 0
                for (i in out.indices) out[i] = out[i] xor times(generator[i], factor)
            }
            return ByteArray(out.size) { out[it].toByte() }
        }
    }
}
