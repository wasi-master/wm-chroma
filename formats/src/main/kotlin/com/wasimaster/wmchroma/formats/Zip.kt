package com.wasimaster.wmchroma.formats

// Zip reading and writing for the browser, which has no java.util.zip. Every read is checked
// against the end of the bytes, every copy against what is already written, and the output
// against a limit, so a hostile file can neither read outside itself nor grow without end.

/** Walks the local headers in order, as java.util.zip.ZipInputStream does. */
internal fun zipFindPortable(bytes: ByteArray, suffix: String, limit: Int): ByteArray? {
    var at = 0
    fun u16(i: Int): Int {
        if (i < 0 || i > bytes.size - 2) throw Truncated()
        return (bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
    }
    fun u32(i: Int): Long = u16(i).toLong() or (u16(i + 2).toLong() shl 16)

    while (at <= bytes.size - 30 && u32(at) == 0x04034B50L) {
        val flags = u16(at + 6)
        val method = u16(at + 8)
        val packed = u32(at + 18)
        val nameLength = u16(at + 26)
        val start = at + 30 + nameLength + u16(at + 28)
        if (start > bytes.size) throw Truncated()
        require(flags and 1 == 0) { "Encrypted" }
        val described = flags and 8 != 0
        val wanted = bytes.decodeToString(at + 30, at + 30 + nameLength).endsWith(suffix, ignoreCase = true)
        // Without its size up front, only a deflated entry says where it ends.
        require(!described || method == 8) { "No size" }
        if (!described && packed > bytes.size - start) throw Truncated()

        if (wanted || described) {
            // An entry passed over on the way counts against the limit too.
            val end = if (described) bytes.size else start + packed.toInt()
            val data: ByteArray
            val next: Int
            when (method) {
                0 -> {
                    if (packed > limit) throw TooBig()
                    data = bytes.copyOfRange(start, end)
                    next = end
                }
                8 -> {
                    val inflate = Inflate(bytes, start, end, limit)
                    data = inflate.run()
                    next = inflate.position
                }
                else -> throw IllegalArgumentException("Method $method")
            }
            if (wanted) return data
            // The sizes after the data, with or without their own signature.
            at = next + if (next <= bytes.size - 4 && u32(next) == 0x08074B50L) 16 else 12
        } else {
            at = start + packed.toInt()
        }
    }
    return null
}

/** One stored entry, its local header, the directory and the directory's end. */
internal fun zipOfPortable(name: String, data: ByteArray): ByteArray {
    val n = name.encodeToByteArray()
    val out = ByteSink()
    fun u16(v: Int) { out.add(v); out.add(v shr 8) }
    fun u32(v: Int) { u16(v); u16(v ushr 16) }
    val crc = crc32(data)
    fun common() {
        u16(20); u16(0x0800); u16(0); u16(0); u16(0x21)
        u32(crc); u32(data.size); u32(data.size); u16(n.size); u16(0)
    }
    u32(0x04034B50); common(); out.addAll(n); out.addAll(data)
    val directory = out.size
    u32(0x02014B50); u16(20); common()
    u16(0); u16(0); u16(0); u32(0); u32(0); out.addAll(n)
    val length = out.size - directory
    u32(0x06054B50); u16(0); u16(0); u16(1); u16(1); u32(length); u32(directory); u16(0)
    return out.toByteArray()
}

internal fun crc32(data: ByteArray): Int {
    var c = -1
    for (b in data) {
        c = c xor (b.toInt() and 0xFF)
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
    }
    return c.inv()
}

/** Bytes written one at a time or many, growing as needed. */
internal class ByteSink {
    private var b = ByteArray(256)
    var size = 0
        private set

    private fun room(n: Int) {
        if (size + n > b.size) b = b.copyOf(maxOf(b.size * 2, size + n))
    }

    operator fun get(i: Int): Byte = b[i]
    fun add(v: Int) { room(1); b[size++] = v.toByte() }
    fun addAll(v: ByteArray) { room(v.size); v.copyInto(b, size); size += v.size }
    fun toByteArray(): ByteArray = b.copyOf(size)
}

/** DEFLATE (RFC 1951) from [position] to [end], giving up with [TooBig] past [limit] bytes. */
internal class Inflate(private val src: ByteArray, start: Int, private val end: Int, private val limit: Int) {
    /** After [run], the first byte past the compressed data. */
    var position = start
        private set
    private var held = 0
    private var count = 0
    private val out = ByteSink()

    private fun bit(): Int {
        if (count == 0) {
            if (position >= end) throw Truncated()
            held = src[position++].toInt() and 0xFF
            count = 8
        }
        val v = held and 1
        held = held ushr 1
        count--
        return v
    }

    private fun bits(n: Int): Int {
        var v = 0
        for (i in 0 until n) v = v or (bit() shl i)
        return v
    }

    private fun put(v: Int) {
        if (out.size >= limit) throw TooBig()
        out.add(v)
    }

    fun run(): ByteArray {
        do {
            val last = bit() == 1
            when (bits(2)) {
                0 -> stored()
                1 -> block(FIXED_LENGTHS, FIXED_DISTANCES)
                2 -> dynamic()
                else -> throw IllegalArgumentException("Block type")
            }
        } while (!last)
        return out.toByteArray()
    }

    private fun stored() {
        count = 0
        val n = bits(16)
        require(bits(16) == n xor 0xFFFF) { "Stored length" }
        if (n > end - position) throw Truncated()
        repeat(n) { put(src[position++].toInt()) }
    }

    private fun dynamic() {
        val nLit = bits(5) + 257
        val nDist = bits(5) + 1
        val nCode = bits(4) + 4
        require(nLit <= 286 && nDist <= 30) { "Too many codes" }
        val codeLengths = IntArray(19)
        for (i in 0 until nCode) codeLengths[ORDER[i]] = bits(3)
        val codes = Codes(codeLengths)
        val lengths = IntArray(nLit + nDist)
        var i = 0
        while (i < lengths.size) {
            val s = symbol(codes)
            if (s < 16) {
                lengths[i++] = s
                continue
            }
            require(s != 16 || i > 0) { "Nothing to repeat" }
            val value = if (s == 16) lengths[i - 1] else 0
            val n = when (s) { 16 -> 3 + bits(2); 17 -> 3 + bits(3); else -> 11 + bits(7) }
            require(n <= lengths.size - i) { "Repeat too long" }
            repeat(n) { lengths[i++] = value }
        }
        require(lengths[256] != 0) { "No end code" }
        block(Codes(lengths.copyOfRange(0, nLit)), Codes(lengths.copyOfRange(nLit, lengths.size)))
    }

    private fun symbol(h: Codes): Int {
        var code = 0
        var first = 0
        var index = 0
        for (length in 1..15) {
            code = code or bit()
            val n = h.counts[length]
            if (code - n < first) return h.symbols[index + (code - first)]
            index += n
            first = (first + n) shl 1
            code = code shl 1
        }
        throw IllegalArgumentException("Code")
    }

    private fun block(lit: Codes, dist: Codes) {
        while (true) {
            val s = symbol(lit)
            if (s == 256) return
            if (s < 256) {
                put(s)
                continue
            }
            val l = s - 257
            require(l < LENGTH_BASE.size) { "Length code" }
            val length = LENGTH_BASE[l] + bits(LENGTH_EXTRA[l])
            val d = symbol(dist)
            require(d < DIST_BASE.size) { "Distance code" }
            val distance = DIST_BASE[d] + bits(DIST_EXTRA[d])
            require(distance <= out.size) { "Distance" }
            repeat(length) { put(out[out.size - distance].toInt()) }
        }
    }

    /** Canonical Huffman codes: how many of each length, and the symbols in code order. */
    private class Codes(lengths: IntArray) {
        val counts = IntArray(16)
        val symbols = IntArray(lengths.size)

        init {
            for (l in lengths) counts[l]++
            counts[0] = 0
            var left = 1
            for (l in 1..15) {
                left = (left shl 1) - counts[l]
                require(left >= 0) { "Too many codes of one length" }
            }
            val offsets = IntArray(16)
            for (l in 1 until 15) offsets[l + 1] = offsets[l] + counts[l]
            for (s in lengths.indices) if (lengths[s] != 0) symbols[offsets[lengths[s]]++] = s
        }
    }

    private companion object {
        val ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
        val LENGTH_BASE = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
        val LENGTH_EXTRA = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
        val DIST_BASE = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
        val DIST_EXTRA = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
        val FIXED_LENGTHS = Codes(IntArray(288) { if (it < 144) 8 else if (it < 256) 9 else if (it < 280) 7 else 8 })
        val FIXED_DISTANCES = Codes(IntArray(30) { 5 })
    }
}
