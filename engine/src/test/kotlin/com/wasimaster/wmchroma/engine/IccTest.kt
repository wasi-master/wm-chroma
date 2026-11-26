package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.icc.IccException
import com.wasimaster.wmchroma.engine.icc.IccProfile
import com.wasimaster.wmchroma.engine.parse.Cmyk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

class IccTest {

    // The PCS encodings, each pinned by raw values from the ICC spec.

    @Test fun lut16LabIsTheLegacyEncodingEvenInVersion4() {
        // 0xFF00 is L 100, 0x8000 is a 0, 0 is -128, 0xFFFF is 127 + 255/256.
        val a2b = lut(16, 4, 3, 2) { doubleArrayOf(0xFF00 / 65535.0, 0x8000 / 65535.0, 0.0) }
        val p = IccProfile.parse(profile("A2B0" to a2b, "B2A0" to passThrough(16), version = 4))
        assertLab(100.0, 0.0, -128.0, p.toColour(0.2, 0.4, 0.6, 0.8))
        assertArrayEquals(doubleArrayOf(0xFF00 / 65535.0, 0x8000 / 65535.0, 0xFFFF / 65535.0, 0.0), p.cmykOf(Colour(Space.LAB, 100.0, 0.0, 127.99609375)), 1e-6)
    }

    @Test fun lut8LabIsLTimes255Over100AndAPlus128() {
        val a2b = lut(8, 4, 3, 2) { doubleArrayOf(1.0, 0x80 / 255.0, 0x20 / 255.0) }
        val p = IccProfile.parse(profile("A2B0" to a2b, "B2A0" to passThrough(8)))
        assertLab(100.0, 0.0, -96.0, p.toColour(0.0, 0.0, 0.0, 0.0))
        assertArrayEquals(doubleArrayOf(0.5, 0x80 / 255.0, 0x28 / 255.0, 0.0), p.cmykOf(Colour(Space.LAB, 50.0, 0.0, -88.0)), 1e-6)
    }

    @Test fun lutAToBLabIsTheVersion4Encoding() {
        // 0xFFFF is L 100 and 0x8080 is a 0.
        val a2b = lutAB(true, 4, 3, b = List(3) { identity }, a = List(4) { identity }, grid = intArrayOf(2, 2, 2, 2)) {
            doubleArrayOf(1.0, 0x8080 / 65535.0, 0.0)
        }
        val b2a = lutAB(false, 3, 4, b = List(3) { identity }, a = List(4) { identity }, grid = intArrayOf(2, 2, 2)) { u -> doubleArrayOf(u[0], u[1], u[2], 0.0) }
        val p = IccProfile.parse(profile("A2B0" to a2b, "B2A0" to b2a, version = 4))
        assertLab(100.0, 0.0, -128.0, p.toColour(1.0, 1.0, 1.0, 1.0))
        assertArrayEquals(doubleArrayOf(1.0, 0x8080 / 65535.0, 1.0, 0.0), p.cmykOf(Colour(Space.LAB, 100.0, 0.0, 127.0)), 1e-6)
    }

    @Test fun xyzIsU1Fixed15() {
        // 0x8000 is 1 and 0xFFFF is 1 + 32767/32768, in lut16Type and lutAToBType alike.
        val half = 0x8000 / 65535.0
        val lut16 = IccProfile.parse(profile("A2B0" to lut(16, 4, 3, 2) { doubleArrayOf(half, half, 1.0) }, "B2A0" to passThrough(16), pcs = "XYZ "))
        val c = lut16.toColour(0.5, 0.5, 0.5, 0.5)
        assertEquals(Space.XYZ_D50, c.space)
        assertArrayEquals(doubleArrayOf(1.0, 1.0, 65535 / 32768.0), doubleArrayOf(c.c1, c.c2, c.c3), 1e-6)
        assertArrayEquals(doubleArrayOf(half, half / 2, 0.0, 0.0), lut16.cmykOf(Colour(Space.XYZ_D50, 1.0, 0.5, 0.0)), 1e-6)
        val a2b = lutAB(true, 4, 3, b = List(3) { identity }, a = List(4) { identity }, grid = intArrayOf(2, 2, 2, 2)) { doubleArrayOf(half, 0.0, 1.0) }
        val b2a = lutAB(false, 3, 4, b = List(3) { identity }, a = List(4) { identity }, grid = intArrayOf(2, 2, 2)) { u -> doubleArrayOf(u[0], u[1], u[2], 0.0) }
        val ab = IccProfile.parse(profile("A2B0" to a2b, "B2A0" to b2a, version = 4, pcs = "XYZ "))
        val d = ab.toColour(0.0, 0.0, 0.0, 0.0)
        assertArrayEquals(doubleArrayOf(1.0, 0.0, 65535 / 32768.0), doubleArrayOf(d.c1, d.c2, d.c3), 1e-6)
    }

    // Whole profiles built from the naive formula, so every answer is known. Grid points must come
    // out as built, to the precision they were stored in. Between them the naive formula bends
    // more than a 9- or 17-point grid follows, so those limits are looser, and looser again for
    // XYZ, which spaces a grid unevenly in lightness.

    @Test fun lut16LabProfile() = checkNaive(naiveLut(16, Space.LAB), node = 0.01, nodeInk = 1e-4, between = 3.0, roundTrip = 3.0, inkRoundTrip = 0.1)

    @Test fun lut8LabProfile() = checkNaive(naiveLut(8, Space.LAB), node = 0.6, nodeInk = 0.003, between = 3.0, roundTrip = 3.0, inkRoundTrip = 0.1)

    @Test fun lut16XyzProfileWithAMatrix() = checkNaive(naiveLut(16, Space.XYZ_D50, matrix = true), node = 2e-4, nodeInk = 1e-4, between = 3.0, roundTrip = 5.0, inkRoundTrip = 0.3)

    @Test fun lutAToBLabProfileWithCurvesAndAMatrix() = checkNaive(naiveAB(Space.LAB), node = 0.01, nodeInk = 0.005, between = 3.0, roundTrip = 3.5, inkRoundTrip = 0.15)

    @Test fun lutAToBXyzProfile() = checkNaive(naiveAB(Space.XYZ_D50), node = 2e-4, nodeInk = 0.005, between = 7.0, roundTrip = 7.0, inkRoundTrip = 0.25)

    @Test fun theNameComesFromTheDescriptionTag() {
        val tables = arrayOf("A2B0" to lut(16, 4, 3, 2) { DoubleArray(3) }, "B2A0" to passThrough(16))
        val v2 = IccProfile.parse(profile("desc" to desc("Naive press"), *tables))
        assertEquals("Naive press", v2.name)
        assertEquals(2, v2.version)
        assertEquals(4, v2.channels)
        val v4 = IccProfile.parse(profile("desc" to mluc("frFR" to "Presse naïve", "enGB" to "Naive press"), *tables, version = 4))
        assertEquals("Naive press", v4.name)
        assertEquals(4, v4.version)
        assertEquals("Presse naïve", IccProfile.parse(profile("desc" to mluc("frFR" to "Presse naïve"), *tables, version = 4)).name)
        assertEquals("ICC profile", IccProfile.parse(profile(*tables)).name)
    }

    @Test fun filesThatCannotBeUsedSayWhy() {
        val a2b = lut(16, 4, 3, 2) { DoubleArray(3) }
        val b2a = passThrough(16)
        assertReason("not an ICC", ByteArray(0))
        assertReason("not an ICC", "GIF89a".toByteArray() + ByteArray(300))
        assertReason("for RGB, not CMYK", profile("A2B0" to a2b, "B2A0" to b2a, data = "RGB "))
        assertReason("other than Lab or XYZ", profile("A2B0" to a2b, "B2A0" to b2a, pcs = "RGB "))
        assertReason("version 5", profile("A2B0" to a2b, "B2A0" to b2a, version = 5))
        assertReason("device link", profile("A2B0" to a2b, "B2A0" to b2a, deviceClass = "link"))
        assertReason("(B2A1 or B2A0)", profile("A2B0" to a2b))
        assertReason("(A2B1 or A2B0)", profile("B2A0" to b2a))
        assertReason("('mpet')", profile("A2B0" to Bytes().sig("mpet").zeros(40).toByteArray(), "B2A0" to b2a))
        assertReason("3 channels into 4", profile("A2B1" to b2a, "B2A0" to b2a))
        assertReason("('mBA')", profile("A2B0" to lutAB(false, 3, 4, a = List(4) { identity }, grid = intArrayOf(2, 2, 2)) { DoubleArray(4) }, "B2A0" to b2a))
        val para7 = Curve(Bytes().sig("para").zeros(4).u16(7).u16(0).s15(1.0).toByteArray()) { it }
        assertReason("parametric type 7", profile("A2B0" to lutAB(true, 4, 3, b = List(3) { para7 }, grid = intArrayOf(2, 2, 2, 2)) { DoubleArray(3) }, "B2A0" to b2a))
        val threeBytes = lutAB(true, 4, 3, grid = intArrayOf(2, 2, 2, 2)) { DoubleArray(3) }.also { it[32 + 16] = 3 }
        assertReason("stores its grid", profile("A2B0" to threeBytes, "B2A0" to b2a))
        val noGrid = Bytes().sig("mAB ").zeros(4).u8(4).u8(3).u16(0).zeros(20).toByteArray()
        assertReason("no colour grid", profile("A2B0" to noGrid, "B2A0" to b2a))
    }

    @Test fun cutShortFilesSayWhy() {
        val whole = profile("desc" to desc("Short"), "A2B0" to lut(16, 4, 3, 5) { DoubleArray(3) }, "B2A0" to passThrough(16))
        assertReason("cut short", whole.copyOf(whole.size - 100))
        // With the size in the header fixed up to match, the table itself runs off the end.
        assertReason("cut short", whole.copyOf(whole.size - 100).also { putU32(it, 0, it.size) })
        // A grid that claims more points than the file holds.
        val big = lut(16, 4, 3, 5) { DoubleArray(3) }.also { it[10] = 40 }
        assertReason("cut short", profile("A2B0" to big, "B2A0" to passThrough(16)))
        // A table offset past the end.
        val far = lutAB(true, 4, 3, grid = intArrayOf(2, 2, 2, 2)) { DoubleArray(3) }.also { putU32(it, 24, 1 shl 30) }
        assertReason("cut short", profile("A2B0" to far, "B2A0" to passThrough(16)))
    }

    /** Apple's own printer profile, read in place on macOS (it is not ours to ship); skipped elsewhere. */
    @Test fun macOsGenericCmykProfile() {
        val file = File("/System/Library/ColorSync/Profiles/Generic CMYK Profile.icc")
        assumeTrue("only on macOS", file.isFile)
        val p = IccProfile.parse(file.readBytes())
        assertEquals(4, p.channels)
        assertTrue(p.name, p.name.contains("CMYK"))
        val paper = p.toColour(0.0, 0.0, 0.0, 0.0)
        assertEquals(Space.LAB, paper.space)
        assertTrue("paper is L ${paper.c1}", paper.c1 > 90)
        val black = p.toColour(0.0, 0.0, 0.0, 1.0)
        assertTrue("black is L ${black.c1}", black.c1 < 35)
        val cyan = p.toColour(1.0, 0.0, 0.0, 0.0)
        assertTrue("cyan is a ${cyan.c2} b ${cyan.c3}", cyan.c2 < 0 && cyan.c3 < 0)
        val colour = Colour.fromArgb(0xFF4A7A9C.toInt())
        val ink = p.cmykOf(colour)
        val e = deltaE(colour, p.toColour(ink[0], ink[1], ink[2], ink[3]))
        assertTrue("#4a7a9c comes back ΔE $e away", e < 2)
    }

    /** With a profile in use, the cmyk() format, the parser and palette files' CMYK all go through it. */
    @Test fun cmykFollowsTheProfileInUse() {
        val p = IccProfile.parse(naiveLut(16, Space.LAB).bytes)
        val colour = Colour.fromArgb(0xFF4A7A9C.toInt())
        val plain = com.wasimaster.wmchroma.engine.format.Formats.Cmyk.write(colour)
        assertEquals("CMYK (approximate)", com.wasimaster.wmchroma.engine.format.Formats.Cmyk.label)
        Cmyk.profile = p
        try {
            assertTrue(com.wasimaster.wmchroma.engine.format.Formats.Cmyk.label.startsWith("CMYK ("))
            assertFalse(com.wasimaster.wmchroma.engine.format.Formats.Cmyk.label.contains("approximate"))
            assertArrayEquals(p.cmykOf(colour), Cmyk.of(colour), 0.0)
            val read = com.wasimaster.wmchroma.engine.parse.Parse.colour("cmyk(50%, 20%, 0%, 30%)")!!
            assertEquals(Space.LAB, read.space)
            assertTrue(deltaE(read, p.toColour(0.5, 0.2, 0.0, 0.3)) < 1e-9)
            // Written and read back through the profile, the colour holds within a grid's error.
            val back = com.wasimaster.wmchroma.engine.parse.Parse.colour(com.wasimaster.wmchroma.engine.format.Formats.Cmyk.write(colour, com.wasimaster.wmchroma.engine.format.FormatOptions(precision = 4)))!!
            assertTrue("ΔE ${deltaE(colour, back)}", deltaE(colour, back) < 3)
        } finally {
            Cmyk.profile = null
        }
        assertEquals(plain, com.wasimaster.wmchroma.engine.format.Formats.Cmyk.write(colour))
    }

    // Checking a synthetic profile against the formula it was built from.

    private fun checkNaive(s: Synthetic, node: Double, nodeInk: Double, between: Double, roundTrip: Double, inkRoundTrip: Double) {
        val p = IccProfile.parse(s.bytes)
        for (ink in s.inkNodes) {
            val got = p.toColour(ink[0], ink[1], ink[2], ink[3], 0.5)
            val want = printed(ink, s.space)
            assertEquals(s.space, got.space)
            assertEquals(0.5, got.alpha, 0.0)
            for (i in 0..2) if (abs(want[i] - got[i]) > node) assertEquals("grid point ${ink.toList()}", want[i], got[i], node)
        }
        for (pcs in s.pcsNodes) {
            val got = p.cmykOf(Colour(s.space, pcs[0], pcs[1], pcs[2]))
            val want = inks(pcs, s.space)
            for (i in 0..3) if (abs(want[i] - got[i]) > nodeInk) assertEquals("grid point ${pcs.toList()}", want[i], got[i], nodeInk)
        }
        val random = Random(7)
        repeat(500) {
            val ink = DoubleArray(4) { random.nextDouble() }
            val e = deltaE(p.toColour(ink[0], ink[1], ink[2], ink[3]), printed(ink, s.space))
            assertTrue("between grid points at ${ink.toList()}: ΔE $e", e < between)
        }
        for (colour in samples) {
            val ink = p.cmykOf(colour)
            val e = deltaE(colour, p.toColour(ink[0], ink[1], ink[2], ink[3]))
            assertTrue("$colour there and back: ΔE $e", e < roundTrip)
            // The naive inks for a colour come back as themselves, as the profile's black generation is the formula's.
            val naive = Cmyk.plainOf(colour)
            assertArrayEquals("$colour as ink and back", naive, p.cmykOf(p.toColour(naive[0], naive[1], naive[2], naive[3])), inkRoundTrip)
        }
    }

    /**
     * Colours well inside sRGB and away from black. Near black the naive formula divides by almost
     * nothing, and near sRGB's edge it bends sharply, so no grid could follow it there.
     */
    private val samples: List<Colour> = buildList {
        for (r in 0..2) for (g in 0..2) for (b in 0..2) add(Colour.srgb(0.3 + r * 0.25, 0.3 + g * 0.25, 0.3 + b * 0.25))
        listOf(0xFF4A7A9C, 0xFF808080, 0xFFB07A5A, 0xFF6A8F4E, 0xFF9C6AA8).forEach { add(Colour.fromArgb(it.toInt())) }
    }

    /** A profile's bytes, and the inks and PCS colours that sit exactly on its grid points. */
    private class Synthetic(val bytes: ByteArray, val space: Space, val inkNodes: List<DoubleArray>, val pcsNodes: List<DoubleArray>)

    /** What the naive formula prints [ink] as, in [space]. */
    private fun printed(ink: DoubleArray, space: Space): Colour = Cmyk.plainColour(ink[0], ink[1], ink[2], ink[3]).to(space)

    /** The naive formula's inks for [pcs], a colour in [space]. */
    private fun inks(pcs: DoubleArray, space: Space): DoubleArray = Cmyk.plainOf(Colour(space, pcs[0], pcs[1], pcs[2]))

    private fun Colour.values() = doubleArrayOf(c1, c2, c3)

    /**
     * A version 2 profile of lut16Type or lut8Type tables. For XYZ, the colour-to-ink table's input
     * curves crowd its grid towards black, as a real one's would, and with [matrix] it first turns
     * XYZ round (X to Y, Y to Z, Z to X). Its grid is filled to undo both.
     */
    private fun naiveLut(bits: Int, space: Space, matrix: Boolean = false): Synthetic {
        val xyz = space == Space.XYZ_D50
        val enc = when {
            xyz -> Encoding.XYZ
            bits == 16 -> Encoding.LEGACY
            else -> Encoding.V4
        }
        val input = if (xyz) sampled { n -> ln(1 + 30 * n) / ln(31.0) } else identity
        fun pcsAt(u: DoubleArray): DoubleArray {
            val n = DoubleArray(3) { input.inverse(u[it]) }
            return enc.decode(if (matrix) doubleArrayOf(n[1], n[2], n[0]) else n)
        }
        val a2b = lut(bits, 4, 3, 9) { ink -> enc.encode(printed(ink, space).values()) }
        val b2a = lut(bits, 3, 4, 17, if (matrix) TURN else IDENTITY, input) { u -> inks(pcsAt(u), space) }
        return Synthetic(
            profile("desc" to desc("Naive"), "A2B0" to a2b, "B2A0" to b2a, pcs = if (xyz) "XYZ " else "Lab "),
            space,
            nodes(IntArray(4) { 9 }) { it },
            nodes(IntArray(3) { 17 }, ::pcsAt),
        )
    }

    /**
     * A version 4 profile of lutAToBType and lutBToAType tables. Ink to colour has every part:
     * A curves, a grid with a different number of points along each ink, M curves, a matrix that
     * swaps and flips channels, and B curves, mixing sampled, gamma and all five parametric
     * curves. Colour to ink has only B curves, an 8-bit grid and A curves, as most real ones do.
     * For XYZ, the B curves on both sides are cube-like, so the grids are spaced roughly evenly in
     * lightness. Each grid is filled by undoing the curves and matrix around it.
     */
    private fun naiveAB(space: Space): Synthetic {
        val enc = if (space == Space.LAB) Encoding.V4 else Encoding.XYZ
        val a = listOf(toe, bend, gamma125, identity)
        val m = listOf(
            para(1, 1.0, 1.1, -0.1),
            para(2, 2.0, 0.618034, 0.5, -0.25),
            para(4, 2.0, 0.9, 0.1, 0.361, 0.1, 0.0, 0.0),
        )
        val b = if (space == Space.LAB) listOf(para(0, 1.5), bend, identity) else List(3) { para(0, 3.0) }
        // Rows: out 0 = in 2, out 1 = 1 - in 0, out 2 = in 1.
        val matrix = doubleArrayOf(0.0, 0.0, 1.0, -1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 1.0, 0.0)
        val a2bGrid = intArrayOf(9, 7, 8, 9)
        fun inkAt(u: DoubleArray) = DoubleArray(4) { a[it].inverse(u[it]) }
        val a2b = lutAB(true, 4, 3, b, matrix, m, a, a2bGrid) { u ->
            val t = enc.encode(printed(inkAt(u), space).values())
            val s = DoubleArray(3) { b[it].inverse(t[it]) }
            val q = doubleArrayOf(1 - s[1], s[2], s[0])
            DoubleArray(3) { m[it].inverse(q[it]) }
        }
        val b2aB = if (space == Space.LAB) listOf(identity, toe, bend) else List(3) { para(1, 1.0 / 3, 2.0, 0.0) }
        val b2aA = listOf(para(0, 1.5), gamma125, identity, bend)
        val b2aGrid = intArrayOf(17, 13, 15)
        fun pcsAt(u: DoubleArray) = enc.decode(DoubleArray(3) { b2aB[it].inverse(u[it]) })
        val b2a = lutAB(false, 3, 4, b2aB, a = b2aA, grid = b2aGrid, precision = 1) { u ->
            val ink = inks(pcsAt(u), space)
            DoubleArray(4) { b2aA[it].inverse(ink[it]) }
        }
        val pcs = if (space == Space.LAB) "Lab " else "XYZ "
        return Synthetic(
            profile("desc" to mluc("enUS" to "Naive v4"), "A2B1" to a2b, "B2A1" to b2a, version = 4, pcs = pcs),
            space,
            nodes(a2bGrid, ::inkAt),
            nodes(b2aGrid, ::pcsAt),
        )
    }

    /** The PCS encodings, written out from the spec. */
    private enum class Encoding(val encode: (DoubleArray) -> DoubleArray, val decode: (DoubleArray) -> DoubleArray) {
        LEGACY(
            { v -> doubleArrayOf(v[0] / 100 * 0xFF00 / 0xFFFF, (v[1] + 128) * 0x100 / 0xFFFF, (v[2] + 128) * 0x100 / 0xFFFF) },
            { n -> doubleArrayOf(n[0] * 0xFFFF / 0xFF00 * 100, n[1] * 0xFFFF / 0x100 - 128, n[2] * 0xFFFF / 0x100 - 128) },
        ),
        V4(
            { v -> doubleArrayOf(v[0] / 100, (v[1] + 128) / 255, (v[2] + 128) / 255) },
            { n -> doubleArrayOf(n[0] * 100, n[1] * 255 - 128, n[2] * 255 - 128) },
        ),
        XYZ({ v -> DoubleArray(3) { v[it] * 0x8000 / 0xFFFF } }, { n -> DoubleArray(3) { n[it] * 0xFFFF / 0x8000 } }),
    }

    // Writing ICC files.

    /** Big-endian bytes, as ICC files are written. */
    private class Bytes {
        private val out = ByteArrayOutputStream()
        val size get() = out.size()
        fun u8(v: Int) = apply { out.write(v) }
        fun u16(v: Int) = apply { u8(v ushr 8).u8(v and 0xFF) }
        fun u32(v: Long) = apply { u16((v ushr 16).toInt() and 0xFFFF).u16((v and 0xFFFF).toInt()) }
        fun s15(v: Double) = u32(Math.round(v * 65536) and 0xFFFFFFFFL)
        fun sig(s: String) = apply { s.forEach { u8(it.code) } }
        fun bytes(b: ByteArray) = apply { out.write(b) }
        fun zeros(n: Int) = apply { repeat(n) { u8(0) } }
        fun pad() = apply { while (size % 4 != 0) u8(0) }
        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private fun profile(vararg tags: Pair<String, ByteArray>, version: Int = 2, data: String = "CMYK", pcs: String = "Lab ", deviceClass: String = "prtr"): ByteArray {
        val start = 132 + 12 * tags.size
        val body = Bytes()
        val offsets = tags.map { (_, b) -> (start + body.size).also { body.bytes(b).pad() } }
        val w = Bytes().u32((start + body.size).toLong()).zeros(4).u8(version).u8(if (version == 4) 0x30 else 0x10).u16(0)
            .sig(deviceClass).sig(data).sig(pcs).zeros(12).sig("acsp").zeros(28)
            .s15(0.9642).s15(1.0).s15(0.8249).zeros(48)
            .u32(tags.size.toLong())
        tags.forEachIndexed { i, (sig, b) -> w.sig(sig).u32(offsets[i].toLong()).u32(b.size.toLong()) }
        return w.bytes(body.toByteArray()).toByteArray()
    }

    private fun desc(text: String) = Bytes().sig("desc").zeros(4).u32(text.length + 1L).sig(text).u8(0).zeros(4 + 4 + 2 + 1 + 67).toByteArray()

    /** multiLocalizedUnicodeType from language-and-country codes ("enGB") to text. */
    private fun mluc(vararg records: Pair<String, String>): ByteArray {
        val w = Bytes().sig("mluc").zeros(4).u32(records.size.toLong()).u32(12)
        var offset = 16 + 12 * records.size
        for ((code, text) in records) {
            w.sig(code).u32(text.length * 2L).u32(offset.toLong())
            offset += text.length * 2
        }
        for ((_, text) in records) text.forEach { w.u16(it.code) }
        return w.toByteArray()
    }

    private fun putU32(b: ByteArray, at: Int, v: Int) {
        for (i in 0 until 4) b[at + i] = (v ushr (24 - 8 * i)).toByte()
    }

    /** Values from 0 to 1, written in [bits] bits each. */
    private fun Bytes.values(v: DoubleArray, bits: Int) = v.forEach {
        val q = Math.round(it.coerceIn(0.0, 1.0) * (if (bits == 8) 255 else 65535)).toInt()
        if (bits == 8) u8(q) else u16(q)
    }

    /**
     * lut8Type or lut16Type with [points] grid points along each input, [input] as the input curves
     * and straight output curves (256 entries in, 18 out for lut16Type, so a straight curve is
     * exact). The grid holds [at] of each grid point's position, inputs from 0 to 1.
     */
    private fun lut(
        bits: Int, inputs: Int, outputs: Int, points: Int,
        matrix: DoubleArray = IDENTITY, input: Curve = identity, at: (DoubleArray) -> DoubleArray,
    ): ByteArray {
        val w = Bytes().sig(if (bits == 8) "mft1" else "mft2").zeros(4).u8(inputs).u8(outputs).u8(points).u8(0)
        matrix.forEach { w.s15(it) }
        val inEntries = 256
        val outEntries = if (bits == 8) 256 else 18
        if (bits == 16) w.u16(inEntries).u16(outEntries)
        repeat(inputs) { w.values(DoubleArray(inEntries) { input.f(it / (inEntries - 1.0)) }, bits) }
        nodes(IntArray(inputs) { points }) { u -> w.values(at(u), bits) }
        repeat(outputs) { w.values(DoubleArray(outEntries) { it / (outEntries - 1.0) }, bits) }
        return w.toByteArray()
    }

    /** A lut table from colour to ink that hands the encoded PCS values straight out as C, M and Y. */
    private fun passThrough(bits: Int) = lut(bits, 3, 4, 2) { u -> doubleArrayOf(u[0], u[1], u[2], 0.0) }

    /** lutAToBType or lutBToAType; parts left null are absent (offset 0). */
    private fun lutAB(
        aToB: Boolean, inputs: Int, outputs: Int,
        b: List<Curve>? = null, matrix: DoubleArray? = null, m: List<Curve>? = null, a: List<Curve>? = null,
        grid: IntArray, precision: Int = 2, at: (DoubleArray) -> DoubleArray,
    ): ByteArray {
        val body = Bytes()
        fun place(write: () -> Unit): Long = (32L + body.size).also { write(); body.pad() }
        fun curves(list: List<Curve>?) = list?.let { place { it.forEach { c -> body.bytes(c.bytes).pad() } } } ?: 0L
        val bAt = curves(b)
        val matrixAt = matrix?.let { place { it.forEach { v -> body.s15(v) } } } ?: 0L
        val mAt = curves(m)
        val gridAt = place {
            grid.forEach { body.u8(it) }
            body.zeros(16 - grid.size).u8(precision).zeros(3)
            nodes(grid) { u -> body.values(at(u), precision * 8) }
        }
        val aAt = curves(a)
        return Bytes().sig(if (aToB) "mAB " else "mBA ").zeros(4).u8(inputs).u8(outputs).u16(0)
            .u32(bAt).u32(matrixAt).u32(mAt).u32(gridAt).u32(aAt).bytes(body.toByteArray()).toByteArray()
    }

    /** A curve's bytes and the function it stands for, which must rise from 0 to 1. */
    private class Curve(val bytes: ByteArray, val f: (Double) -> Double) {
        fun inverse(y: Double): Double {
            var lo = 0.0
            var hi = 1.0
            repeat(60) {
                val mid = (lo + hi) / 2
                if (f(mid) < y) lo = mid else hi = mid
            }
            return (lo + hi) / 2
        }
    }

    private fun curv(vararg v: Int) = Bytes().sig("curv").zeros(4).u32(v.size.toLong()).apply { v.forEach { u16(it) } }.toByteArray()

    /** A curve stored as 256 samples of [f], and what a reader makes of it: straight lines between them. */
    private fun sampled(f: (Double) -> Double): Curve {
        val v = IntArray(256) { Math.round(f(it / 255.0).coerceIn(0.0, 1.0) * 65535).toInt() }
        return Curve(curv(*v)) { x ->
            val p = x * 255
            val i = minOf(p.toInt(), 254)
            (v[i] + (v[i + 1] - v[i]) * (p - i)) / 65535
        }
    }

    private val identity = Curve(curv()) { it }
    private val gamma125 = Curve(curv(320)) { it.pow(1.25) }
    private val bend = sampled { 0.8 * it + 0.2 * it * it }
    /** A straight foot below 0.05, then a power curve that meets it: parametric type 3. */
    private val toe = para(3, 1.2, 0.95, 0.05, 0.0975.pow(1.2) / 0.05, 0.05)

    /** parametricCurveType, with the function written out from the spec at the stored precision. */
    private fun para(type: Int, vararg raw: Double): Curve {
        val p = raw.map { Math.round(it * 65536) / 65536.0 }
        fun pw(v: Double) = if (v > 0) v.pow(p[0]) else 0.0
        val f: (Double) -> Double = when (type) {
            0 -> { x -> pw(x) }
            1 -> { x -> if (x >= -p[2] / p[1]) pw(p[1] * x + p[2]) else 0.0 }
            2 -> { x -> if (x >= -p[2] / p[1]) pw(p[1] * x + p[2]) + p[3] else p[3] }
            3 -> { x -> if (x >= p[4]) pw(p[1] * x + p[2]) else p[3] * x }
            else -> { x -> if (x >= p[4]) pw(p[1] * x + p[2]) + p[5] else p[3] * x + p[6] }
        }
        return Curve(Bytes().sig("para").zeros(4).u16(type).u16(0).apply { p.forEach { s15(it) } }.toByteArray(), f)
    }

    /** Every grid point's position, first input slowest, as ICC grids are laid out. */
    private fun <T> nodes(grid: IntArray, f: (DoubleArray) -> T): List<T> {
        val total = grid.fold(1) { n, g -> n * g }
        val i = IntArray(grid.size)
        return List(total) { n ->
            var rest = n
            for (d in grid.indices.reversed()) {
                i[d] = rest % grid[d]
                rest /= grid[d]
            }
            f(DoubleArray(grid.size) { i[it] / (grid[it] - 1.0) })
        }
    }

    private fun assertReason(fragment: String, bytes: ByteArray) {
        val message = assertThrows(IccException::class.java) { IccProfile.parse(bytes) }.message.orEmpty()
        assertTrue("expected '$fragment' in: $message", message.contains(fragment))
    }

    private fun assertLab(l: Double, a: Double, b: Double, c: Colour) {
        assertEquals(Space.LAB, c.space)
        assertArrayEquals(doubleArrayOf(l, a, b), c.values(), 1e-4)
    }

    private fun deltaE(x: Colour, y: Colour): Double {
        val p = x.to(Space.LAB)
        val q = y.to(Space.LAB)
        return sqrt((p.c1 - q.c1).pow(2) + (p.c2 - q.c2).pow(2) + (p.c3 - q.c3).pow(2))
    }

    private companion object {
        val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        /** X to Y, Y to Z, Z to X: rows out 0 = in 2, out 1 = in 0, out 2 = in 1. */
        val TURN = doubleArrayOf(0.0, 0.0, 1.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0)
    }
}
