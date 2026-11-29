package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.platform.hexDigits

// As engine/platform/Platform.kt: Java's own on the JVM, the portable ones in the browser.

/** [text] as a query value: UTF-8, spaces as `+`. */
internal expect fun urlEncode(text: String): String

/** Undoes [urlEncode]. Throws IllegalArgumentException on a broken escape. */
internal expect fun urlDecode(text: String): String

/** The first entry whose name ends with [suffix] in any case, or null. Throws [TooBig] past [limit] bytes. */
internal expect fun zipFind(bytes: ByteArray, suffix: String, limit: Int): ByteArray?

/** A zip file holding [data] as [name]. */
internal expect fun zipOf(name: String, data: ByteArray): ByteArray

internal class TooBig : Exception()

internal fun urlEncodePortable(text: String): String = buildString {
    for (b in text.encodeToByteArray()) {
        val v = b.toInt() and 0xFF
        val c = v.toChar()
        when {
            c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in ".-*_" -> append(c)
            c == ' ' -> append('+')
            else -> append('%').append(hexDigits(v, 2, upper = true))
        }
    }
}

internal fun urlDecodePortable(text: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < text.length) {
        when (val c = text[i]) {
            '+' -> { out.append(' '); i++ }
            '%' -> {
                // A run of escapes is decoded together, since one character may take several.
                val run = ArrayList<Byte>()
                while (i < text.length && text[i] == '%') {
                    require(i + 3 <= text.length) { "Broken escape" }
                    val hi = text[i + 1].digitToIntOrNull(16)
                    val lo = text[i + 2].digitToIntOrNull(16)
                    require(hi != null && lo != null) { "Broken escape" }
                    run += (hi * 16 + lo).toByte()
                    i += 3
                }
                out.append(run.toByteArray().decodeToString())
            }
            else -> { out.append(c); i++ }
        }
    }
    return out.toString()
}
