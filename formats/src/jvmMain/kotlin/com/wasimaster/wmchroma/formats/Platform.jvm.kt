package com.wasimaster.wmchroma.formats

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal actual fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")

internal actual fun urlDecode(text: String): String = URLDecoder.decode(text, "UTF-8")

internal actual fun zipFind(bytes: ByteArray, suffix: String, limit: Int): ByteArray? {
    ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
        while (true) {
            val e = z.nextEntry ?: return null
            if (!e.name.endsWith(suffix, ignoreCase = true)) continue
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val n = z.read(chunk)
                if (n < 0) return buf.toByteArray()
                buf.write(chunk, 0, n)
                if (buf.size() > limit) throw TooBig()
            }
        }
    }
}

internal actual fun zipOf(name: String, data: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { z ->
        z.putNextEntry(ZipEntry(name))
        z.write(data)
        z.closeEntry()
    }
    return out.toByteArray()
}
