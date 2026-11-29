package com.wasimaster.wmchroma

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.wasimaster.wmchroma.ui.files.Qr
import com.wasimaster.wmchroma.ui.files.qrBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The QR encoder against the reader the phone scans with. */
class QrTest {
    private fun read(qr: Qr): String {
        val scale = 4
        val px = (qr.size + 8) * scale
        val pixels = IntArray(px * px) { i -> if (qr.dark(i % px / scale - 4, i / px / scale - 4)) 0xFF000000.toInt() else -1 }
        return decode(pixels, px)
    }

    private fun decode(pixels: IntArray, px: Int): String {
        val picture = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(px, px, pixels)))
        return QRCodeReader().decode(picture, mapOf(DecodeHintType.PURE_BARCODE to true, DecodeHintType.CHARACTER_SET to "UTF-8")).text
    }

    @Test
    fun `every size of symbol reads back`() {
        val sizes = HashSet<Int>()
        // The most bytes level M holds is 2331, in version 40. Past 120, each version adds at least
        // 28 bytes, so steps of 20 land in every one.
        for (n in (1..120) + (121..2331 step 20) + 2331) {
            val text = buildString { for (i in 0 until n) append('!' + (i * 31 + n) % 90) }
            val qr = Qr.of(text.encodeToByteArray())!!
            sizes += qr.size
            assertEquals("$n bytes", text, read(qr))
        }
        assertEquals("all forty versions", 40, sizes.size)
    }

    @Test
    fun `text past ASCII reads back`() {
        val text = "https://wmchroma.pages.dev/p#Crème brûlée 🎨 ff8800-00ff88"
        assertEquals(text, read(Qr.of(text.encodeToByteArray())!!))
    }

    @Test
    fun `too much is refused`() {
        assertNull(Qr.of(ByteArray(2332)))
    }

    @Test
    fun `the picture itself reads back`() {
        val text = "wmchroma:1/Sunset/ff8800-aa3355"
        val b = qrBitmap(text)!!
        val pixels = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        assertEquals(text, decode(pixels, b.width))
    }
}
