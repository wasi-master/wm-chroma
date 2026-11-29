package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.platform.utf16be

/** One named colour in a file. */
data class Entry(val name: String, val colour: Colour)

/** A palette as a file holds it: a name and its colours in order. */
data class PaletteFile(val name: String, val entries: List<Entry>) {
    val colours: List<Colour> get() = entries.map { it.colour }
}

/** What reading a file came to. Readers never throw; a bad file is a [Bad] with a reason. */
sealed interface ReadResult {
    data class Ok(val palettes: List<PaletteFile>) : ReadResult
    data class Bad(val reason: Reason) : ReadResult
}

enum class Reason { EMPTY, TOO_BIG, NOT_THIS_FORMAT, TRUNCATED, NO_COLOURS, UNSUPPORTED }

/** Limits that keep a hostile file from costing more than a palette should. */
object Limits {
    const val MAX_BYTES = 8 * 1024 * 1024
    const val MAX_COLOURS = 20_000
    const val MAX_NAME = 200
    const val MAX_PALETTES = 500
}

internal class Truncated : Exception()

/**
 * A big-endian reader over bytes that checks every read against the end, so a short or lying
 * file stops with [Truncated] instead of reading past it.
 */
internal class Reader(private val b: ByteArray) {
    var pos = 0
        private set
    val left: Int get() = b.size - pos

    private fun need(n: Int) { if (n < 0 || pos + n > b.size) throw Truncated() }

    fun u8(): Int { need(1); return b[pos++].toInt() and 0xFF }
    fun u16(): Int { need(2); return ((b[pos++].toInt() and 0xFF) shl 8) or (b[pos++].toInt() and 0xFF) }
    fun s16(): Int = u16().let { if (it >= 0x8000) it - 0x10000 else it }
    fun u32(): Long { need(4); var v = 0L; repeat(4) { v = (v shl 8) or (b[pos++].toLong() and 0xFF) }; return v }
    fun f32(): Float = Float.fromBits(u32().toInt())
    fun bytes(n: Int): ByteArray { need(n); return b.copyOfRange(pos, pos + n).also { pos += n } }
    fun skip(n: Int) { need(n); pos += n }

    /** UTF-16BE text of [chars] code units, dropping a trailing NUL. */
    fun utf16(chars: Int): String {
        if (chars < 0 || chars > 4096) throw Truncated()
        val raw = bytes(chars * 2)
        return utf16be(raw).trimEnd('\u0000')
    }
}

/** A big-endian writer. */
internal class Writer {
    private val out = ByteSink()
    fun u8(v: Int) = out.add(v)
    fun u16(v: Int) { out.add(v shr 8); out.add(v) }
    fun u32(v: Long) { for (s in intArrayOf(24, 16, 8, 0)) out.add((v shr s).toInt()) }
    fun f32(v: Float) = u32(v.toBits().toLong() and 0xFFFFFFFFL)
    fun bytes(b: ByteArray) = out.addAll(b)

    /** Half of a surrogate pair is written as U+FFFD, as Java's encoder does. */
    fun utf16(s: String) = s.forEachIndexed { i, c ->
        val whole = when {
            c.isHighSurrogate() -> i < s.lastIndex && s[i + 1].isLowSurrogate()
            c.isLowSurrogate() -> i > 0 && s[i - 1].isHighSurrogate()
            else -> true
        }
        u16(if (whole) c.code else 0xFFFD)
    }
    fun toByteArray(): ByteArray = out.toByteArray()
}

internal fun clean(name: String): String = name.replace(Regex("[\\u0000-\\u001f]"), " ").trim().take(Limits.MAX_NAME)
