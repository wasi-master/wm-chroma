package com.wasimaster.wmchroma.formats

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/** The browser's zip and URL code reads what Java writes, and Java reads what it writes. */
class PortableZipTest {
    private val limit = 1 shl 20

    private fun javaZip(level: Int, vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.setLevel(level)
            for ((name, data) in entries) {
                z.putNextEntry(ZipEntry(name))
                z.write(data)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun samples(): List<ByteArray> {
        val r = Random(5)
        return listOf(
            ByteArray(0),
            "a".toByteArray(),
            ByteArray(70_000) { 7 },
            r.nextBytes(100_000),
            ByteArray(200_000) { r.nextInt(4).toByte() },
            """{"hue":0.5,"saturation":1}""".repeat(2_000).toByteArray(),
        )
    }

    @Test fun readsEveryLevelPastOtherEntries() {
        for (data in samples()) for (level in listOf(Deflater.NO_COMPRESSION, Deflater.BEST_SPEED, Deflater.DEFAULT_COMPRESSION, Deflater.BEST_COMPRESSION)) {
            val zip = javaZip(level, "Thumbnail.png" to Random(1).nextBytes(5_000), "a/swatches.JSON" to data)
            assertArrayEquals(data, zipFindPortable(zip, "Swatches.json", limit))
            assertNull(zipFindPortable(zip, "missing", limit))
        }
    }

    @Test fun javaReadsWhatItWrites() {
        for (data in samples()) {
            val zip = zipOfPortable("Swatches.json", data)
            assertArrayEquals(data, zipFind(zip, "Swatches.json", limit))
            assertArrayEquals(data, zipFindPortable(zip, "Swatches.json", limit))
            // The directory too, which the streaming reader above never looks at.
            val file = java.io.File.createTempFile("chroma", ".zip")
            try {
                file.writeBytes(zip)
                java.util.zip.ZipFile(file).use { z ->
                    assertArrayEquals(data, z.getInputStream(z.getEntry("Swatches.json")).readBytes())
                }
            } finally {
                file.delete()
            }
        }
    }

    @Test fun stopsAtTheLimit() {
        val bomb = javaZip(Deflater.BEST_COMPRESSION, "Swatches.json" to ByteArray(limit + 1))
        assertThrows(TooBig::class.java) { zipFindPortable(bomb, "Swatches.json", limit) }
        assertThrows(TooBig::class.java) { zipFindPortable(zipOfPortable("Swatches.json", ByteArray(limit + 1)), "Swatches.json", limit) }
    }

    /** Damaged files end in one of the exceptions [PaletteFiles.read] catches, never past an array's end. */
    @Test fun damagedFilesFailCleanly() {
        val good = javaZip(Deflater.DEFAULT_COMPRESSION, "Other" to ByteArray(300) { it.toByte() }, "Swatches.json" to samples().last())
        val r = Random(9)
        fun attempt(bytes: ByteArray) {
            try {
                zipFindPortable(bytes, "Swatches.json", limit)
            } catch (_: Truncated) {
            } catch (_: TooBig) {
            } catch (_: IllegalArgumentException) {
            }
        }
        for (n in good.indices) attempt(good.copyOf(n))
        repeat(5_000) {
            val bad = good.copyOf()
            repeat(1 + r.nextInt(6)) { bad[r.nextInt(bad.size)] = r.nextInt().toByte() }
            attempt(bad)
        }
        repeat(5_000) { attempt(byteArrayOf(0x50, 0x4B, 3, 4) + r.nextBytes(r.nextInt(120))) }
    }

    @Test fun urlsMatchJava() {
        for (s in listOf("", "Wide & bright", "a+b/c?d=e#f%", "Café 日本 😀", "~.-*_")) {
            assertEquals(URLEncoder.encode(s, "UTF-8"), urlEncodePortable(s))
            assertEquals(s, urlDecodePortable(URLEncoder.encode(s, "UTF-8")))
        }
        assertEquals(URLDecoder.decode("%E6%97%A5x+%20", "UTF-8"), urlDecodePortable("%E6%97%A5x+%20"))
        for (bad in listOf("%", "%4", "%zz")) assertThrows(IllegalArgumentException::class.java) { urlDecodePortable(bad) }
    }
}
