package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.CameraMaths
import com.wasimaster.wmchroma.engine.image.Rolling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraMathsTest {
    private fun rgba(w: Int, h: Int, stride: Int, r: Int, g: Int, b: Int): ByteArray {
        val out = ByteArray(stride * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * stride + x * 4
            out[i] = r.toByte(); out[i + 1] = g.toByte(); out[i + 2] = b.toByte(); out[i + 3] = -1
        }
        return out
    }

    @Test fun windowMeanHonoursRowStride() {
        val w = 10; val h = 8; val stride = 48 // padded rows
        val buf = rgba(w, h, stride, 200, 100, 50)
        val c = CameraMaths.colour(CameraMaths.windowMean(buf, w, h, stride, 5, 4, 5))
        assertEquals("#c86432", Formats.Hex.write(c))
    }

    @Test fun meanIsInLinearLight() {
        // Half black, half white averages to linear 0.5, which is #bcbcbc, not #808080.
        val w = 2; val h = 1
        val buf = byteArrayOf(0, 0, 0, -1, -1, -1, -1, -1)
        val c = CameraMaths.colour(CameraMaths.windowMean(buf, w, h, 8, 0, 0, 3))
        assertEquals("#bcbcbc", Formats.Hex.write(c))
    }

    @Test fun windowClampsAtEdges() {
        val argb = IntArray(4) { 0xFF336699.toInt() }
        val c = CameraMaths.colour(CameraMaths.windowMean(argb, 2, 2, 0, 0, 25))
        assertEquals("#336699", Formats.Hex.write(c))
    }

    @Test fun aBalancedPictureReadsAsTheBalancedReading() {
        val gains = CameraMaths.whiteGains(doubleArrayOf(0.80, 0.70, 0.50))!!
        for (p in listOf(0xFFC8B496, 0xFF336699, 0xFF000000, 0xFFFFFFFF).map { it.toInt() }) {
            val px = intArrayOf(p)
            val live = CameraMaths.colour(CameraMaths.windowMean(px, 1, 1, 0, 0, 1), gains)
            CameraMaths.balance(px, gains)
            assertEquals(Formats.Hex.write(live), Formats.Hex.write(Colour.fromArgb(px[0])))
        }
    }

    @Test fun whiteCardNeutralises() {
        val warmWhite = doubleArrayOf(0.80, 0.70, 0.50)
        val g = CameraMaths.whiteGains(warmWhite)!!
        val balanced = CameraMaths.colour(warmWhite, g).to(Space.OKLCH)
        assertTrue("chroma ${balanced.c2}", balanced.c2 < 0.005)
        // A grey under the same light comes out grey too.
        val grey = doubleArrayOf(0.20, 0.175, 0.125)
        assertTrue(CameraMaths.colour(grey, g).to(Space.OKLCH).c2 < 0.005)
    }

    @Test fun refusesWhatIsNotAWhiteCard() {
        assertNull(CameraMaths.whiteGains(doubleArrayOf(0.02, 0.02, 0.02)))
        assertNull(CameraMaths.whiteGains(doubleArrayOf(0.9, 0.1, 0.1)))
    }

    @Test fun rollingSteadiness() {
        val r = Rolling(4)
        assertEquals(0.0, r.steadiness(), 0.0)
        repeat(4) { r.add(doubleArrayOf(0.3, 0.3, 0.3)) }
        assertEquals(1.0, r.steadiness(), 1e-9)
        r.add(doubleArrayOf(0.9, 0.1, 0.1))
        assertTrue(r.steadiness() < 0.5)
        assertEquals(4, r.size)
    }
    @Test fun cellsAverageBlocksAndTurnUpright() {
        // A 4×4 frame: left half red, right half blue. Two cells a side, each a 2×2 block.
        val w = 4; val h = 4; val stride = 16
        val buf = ByteArray(stride * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * stride + x * 4
            if (x < 2) buf[i] = -1 else buf[i + 2] = -1
            buf[i + 3] = -1
        }
        val red = 0xFFFF0000.toInt(); val blue = 0xFF0000FF.toInt()
        val flat = CameraMaths.windowCells(buf, w, h, stride, 2, 2, 4, 2)
        assertEquals(2, flat.side)
        assertEquals(listOf(red, blue, red, blue), flat.argb.toList())
        // Turned a quarter clockwise, the left (red) column becomes the top row.
        val turned = CameraMaths.windowCells(buf, w, h, stride, 2, 2, 4, 2, rotation = 90)
        assertEquals(listOf(red, red, blue, blue), turned.argb.toList())
    }

    @Test fun cellsNeverOutnumberPixels() {
        val buf = rgba(3, 3, 12, 10, 20, 30)
        val c = CameraMaths.windowCells(buf, 3, 3, 12, 1, 1, 3, 12)
        assertEquals(3, c.side)
        assertEquals(3, c.pixels)
        assertEquals("#0a141e", Formats.Hex.write(Colour.fromArgb(c.argb[4])))
    }

    /** A 4×2 frame, padded rows, white on its left half and black on its right. */
    private fun halves(): ByteArray {
        val stride = 20
        val buf = ByteArray(stride * 2)
        for (y in 0 until 2) for (x in 0 until 4) {
            val i = y * stride + x * 4
            val v: Byte = if (x < 2) -1 else 0
            buf[i] = v; buf[i + 1] = v; buf[i + 2] = v; buf[i + 3] = -1
        }
        return buf
    }

    @Test fun areaLuminanceReadsThePartAsked() {
        val buf = halves()
        assertEquals(1.0, CameraMaths.areaLuminance(buf, 4, 2, 20, 0f, 0f, 0.5f, 1f, step = 1)!!, 1e-9)
        assertEquals(0.0, CameraMaths.areaLuminance(buf, 4, 2, 20, 0.5f, 0f, 1f, 1f, step = 1)!!, 1e-9)
        assertEquals(0.5, CameraMaths.areaLuminance(buf, 4, 2, 20, 0f, 0f, 1f, 1f, step = 1)!!, 1e-9)
    }

    @Test fun areaLuminanceIsGivenUpright() {
        // Turned a quarter clockwise, the white left half is the top half.
        val buf = halves()
        assertEquals(1.0, CameraMaths.areaLuminance(buf, 4, 2, 20, 0f, 0f, 1f, 0.5f, rotation = 90, step = 1)!!, 1e-9)
        assertEquals(0.0, CameraMaths.areaLuminance(buf, 4, 2, 20, 0f, 0.5f, 1f, 1f, rotation = 90, step = 1)!!, 1e-9)
        // Turned the other way, it is the bottom half.
        assertEquals(1.0, CameraMaths.areaLuminance(buf, 4, 2, 20, 0f, 0.5f, 1f, 1f, rotation = 270, step = 1)!!, 1e-9)
    }

    @Test fun areaLuminanceOfNothingIsNull() {
        assertNull(CameraMaths.areaLuminance(halves(), 4, 2, 20, 0.3f, 0.3f, 0.3f, 0.9f))
    }
}
