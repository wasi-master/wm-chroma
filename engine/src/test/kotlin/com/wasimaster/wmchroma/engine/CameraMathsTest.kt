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
}
