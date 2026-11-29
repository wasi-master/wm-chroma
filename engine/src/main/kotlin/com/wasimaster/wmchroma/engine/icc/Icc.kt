package com.wasimaster.wmchroma.engine.icc

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.latin1
import com.wasimaster.wmchroma.engine.platform.utf16be
import kotlin.math.min
import kotlin.math.pow

/** Why a profile cannot be used, worded for the person who chose the file. */
class IccException(message: String) : Exception(message)

/**
 * A printer's ICC output profile, such as FOGRA39 or GRACoL: what colour each mix of cyan,
 * magenta, yellow and black ink prints as on one press and paper, and which inks print a given
 * colour. Ink amounts run from 0 (none) to 1 (solid).
 *
 * Every conversion is relative colorimetric, with no black-point compensation. The paper is the
 * white, so no ink comes out at or near L 100 and every other colour is measured against it; the
 * deepest black stays where the profile puts it. The A2B1 and B2A1 tables are used, or the
 * perceptual A2B0 and B2A0 when a profile has no colorimetric ones. A colour the press cannot
 * print gets whatever inks the profile's own table gives it, which is the profile maker's gamut
 * mapping, not the app's.
 *
 * Reads ICC versions 2 and 4: lut8Type, lut16Type, lutAToBType and lutBToAType tables, with their
 * curves (sampled, gamma and the five parametric kinds), matrices and colour grids. The profile
 * connection space is D50, so a Lab profile answers in [Space.LAB] and an XYZ one in
 * [Space.XYZ_D50]. Nothing changes after [parse], so one profile can serve any number of threads.
 */
class IccProfile private constructor(
    /** The profile's own description, or "ICC profile" when it has none. */
    val name: String,
    /** The ICC major version, 2 or 4. */
    val version: Int,
    /** Inks per colour: always 4, as only CMYK profiles are accepted. */
    val channels: Int,
    private val space: Space,
    private val toPcs: Lut,
    private val fromPcs: Lut,
) {

    /** The colour ink amounts [c], [m], [y] and [k] print as, each from 0 to 1 (clamped). */
    fun toColour(c: Double, m: Double, y: Double, k: Double, alpha: Double = 1.0): Colour {
        val v = toPcs.encoding.decode(toPcs.run(doubleArrayOf(unit(c), unit(m), unit(y), unit(k))))
        return Colour(space, v[0], v[1], v[2], alpha)
    }

    /**
     * Cyan, magenta, yellow and black from 0 to 1 that print [colour], or the profile's nearest
     * match when the press cannot reach it. The colour goes in as it is, without mapping it into
     * sRGB first; only the PCS encoding's own range bounds it.
     */
    fun cmykOf(colour: Colour): DoubleArray {
        val p = colour.to(space)
        val ink = fromPcs.run(fromPcs.encoding.encode(p.c1, p.c2, p.c3))
        return DoubleArray(4) { unit(ink[it]) }
    }

    companion object {
        /** Reads the bytes of an .icc or .icm file. Throws [IccException] with the reason when the profile cannot be used. */
        fun parse(bytes: ByteArray): IccProfile {
            if (bytes.size < 132 || latin1(bytes, 36, 4) != "acsp") {
                throw IccException("This file is not an ICC colour profile.")
            }
            val declared = Reader(bytes, bytes.size).u32(0)
            if (declared < 132) throw IccException("This file is not an ICC colour profile.")
            if (declared > bytes.size) {
                throw IccException("The profile is cut short: it should be $declared bytes, but the file has ${bytes.size}.")
            }
            val r = Reader(bytes, declared.toInt())
            val version = r.u8(8)
            if (version != 2 && version != 4) {
                throw IccException("This is an ICC version $version profile; only versions 2 and 4 can be read.")
            }
            if (r.sig(12) == "link") {
                throw IccException("This is a device link, which converts from one device straight to another. Choose a printer's CMYK profile instead.")
            }
            val data = r.sig(16)
            if (data != "CMYK") {
                throw IccException("This is a profile for ${spaceName(data)}, not CMYK. Choose a printer's CMYK profile.")
            }
            val lab = when (r.sig(20)) {
                "Lab " -> true
                "XYZ " -> false
                else -> throw IccException("This profile connects through a colour space other than Lab or XYZ, so its colours cannot be read.")
            }
            val tags = tagTable(r)
            val toPcs = lut(r, tags, "A2B1", "A2B0", aToB = true, lab)
                ?: throw IccException("This profile has no table from ink to colour (A2B1 or A2B0), so it cannot show what CMYK prints as.")
            val fromPcs = lut(r, tags, "B2A1", "B2A0", aToB = false, lab)
                ?: throw IccException("This profile has no table from colour to ink (B2A1 or B2A0), so it can read CMYK but not write it.")
            return IccProfile(description(r, tags) ?: "ICC profile", version, 4, if (lab) Space.LAB else Space.XYZ_D50, toPcs, fromPcs)
        }
    }
}

/** 0 to 1, with NaN as 0. */
private fun unit(v: Double): Double = if (v.isNaN()) 0.0 else v.coerceIn(0.0, 1.0)

private fun spaceName(sig: String): String = when (sig) {
    "RGB " -> "RGB"
    "GRAY" -> "greyscale"
    "CMY " -> "CMY without black"
    "Lab " -> "Lab"
    "XYZ " -> "XYZ"
    else -> "the ${sig.filter { it in ' '..'~' }.trim().ifEmpty { "unknown" }} colour space"
}

/**
 * How a table writes PCS colours as numbers from 0 to 1. The constants are the ones that go wrong
 * most often: lut16Type keeps version 2's Lab even inside a version 4 profile.
 */
private enum class Encoding {
    /** lut16Type's Lab: 0xFF00 is L 100 and 0x8000 is a 0, so a step is 1/256 of a unit. */
    LAB_LEGACY {
        override fun decode(n: DoubleArray) = doubleArrayOf(n[0] * 65535 / 65280 * 100, n[1] * 65535 / 256 - 128, n[2] * 65535 / 256 - 128)
        override fun encode(x: Double, y: Double, z: Double) = doubleArrayOf(x / 100 * 65280 / 65535, (y + 128) * 256 / 65535, (z + 128) * 256 / 65535)
    },

    /** Version 4's Lab, which lut8Type's 8 bits also follow: 0xFFFF (0xFF) is L 100 and 0x8080 (0x80) is a 0. */
    LAB {
        override fun decode(n: DoubleArray) = doubleArrayOf(n[0] * 100, n[1] * 255 - 128, n[2] * 255 - 128)
        override fun encode(x: Double, y: Double, z: Double) = doubleArrayOf(x / 100, (y + 128) / 255, (z + 128) / 255)
    },

    /** XYZ as u1Fixed15: 0x8000 is 1, so the top of the scale is 1 + 32767/32768. */
    XYZ {
        override fun decode(n: DoubleArray) = DoubleArray(3) { n[it] * 65535 / 32768 }
        override fun encode(x: Double, y: Double, z: Double) = doubleArrayOf(x * 32768 / 65535, y * 32768 / 65535, z * 32768 / 65535)
    };

    abstract fun decode(n: DoubleArray): DoubleArray
    abstract fun encode(x: Double, y: Double, z: Double): DoubleArray
}

/** One step of a table, from values 0 to 1 to values 0 to 1. */
private fun interface Stage {
    fun run(x: DoubleArray): DoubleArray
}

/** One direction of a profile: its stages in order, and how its PCS end is encoded. */
private class Lut(val encoding: Encoding, private val stages: List<Stage>) {
    fun run(x: DoubleArray): DoubleArray {
        var v = x
        for (s in stages) v = s.run(v)
        return DoubleArray(v.size) { unit(v[it]) }
    }
}

private fun interface Curve {
    fun at(x: Double): Double
}

/** A curve given as evenly spaced samples, read between them in a straight line. */
private class Sampled(private val v: DoubleArray) : Curve {
    override fun at(x: Double): Double {
        val p = x * (v.size - 1)
        val i = min(p.toInt(), v.size - 2)
        return v[i] + (v[i + 1] - v[i]) * (p - i)
    }
}

/** One curve per channel. Inputs and outputs are held to 0..1, as the next stage expects. */
private class Curves(private val curves: Array<Curve>) : Stage {
    override fun run(x: DoubleArray) = DoubleArray(curves.size) { unit(curves[it].at(unit(x[it]))) }
}

/** A 3 × 3 matrix, row by row, then an offset added to each row. */
private class Matrix(private val m: DoubleArray, private val offset: DoubleArray) : Stage {
    override fun run(x: DoubleArray) = DoubleArray(3) { r -> m[3 * r] * x[0] + m[3 * r + 1] * x[1] + m[3 * r + 2] * x[2] + offset[r] }
}

/**
 * A colour grid with [grid] points along each input, first input varying slowest, [outputs]
 * values a point. Read by multilinear interpolation between the 2ⁿ corners of a cell.
 */
private class Grid(private val grid: IntArray, private val outputs: Int, private val values: FloatArray) : Stage {
    private val strides = IntArray(grid.size).also {
        var s = outputs
        for (d in grid.indices.reversed()) {
            it[d] = s
            s *= grid[d]
        }
    }

    override fun run(x: DoubleArray): DoubleArray {
        val n = grid.size
        val frac = DoubleArray(n)
        var origin = 0
        for (d in 0 until n) {
            val p = unit(x[d]) * (grid[d] - 1)
            val i = min(p.toInt(), grid[d] - 2)
            origin += i * strides[d]
            frac[d] = p - i
        }
        val out = DoubleArray(outputs)
        for (corner in 0 until (1 shl n)) {
            var w = 1.0
            var at = origin
            for (d in 0 until n) {
                if ((corner shr d) and 1 == 1) {
                    w *= frac[d]
                    at += strides[d]
                } else {
                    w *= 1 - frac[d]
                }
            }
            if (w == 0.0) continue
            for (o in 0 until outputs) out[o] += w * values[at + o]
        }
        return out
    }
}

/** Big-endian reads that throw [IccException] instead of running past [end]. */
private class Reader(private val bytes: ByteArray, private val end: Int) {
    fun need(at: Long, n: Long) {
        if (at < 0 || n < 0 || at + n > end) throw IccException("The profile is cut short: part of a table is missing from the file.")
    }

    fun u8(at: Int): Int {
        need(at.toLong(), 1)
        return bytes[at].toInt() and 0xFF
    }

    fun u16(at: Int): Int {
        need(at.toLong(), 2)
        return ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)
    }

    fun u32(at: Int): Long {
        need(at.toLong(), 4)
        var v = 0L
        for (i in 0 until 4) v = (v shl 8) or (bytes[at + i].toLong() and 0xFF)
        return v
    }

    fun s15Fixed16(at: Int): Double = u32(at).toInt() / 65536.0

    /** A 1- or 2-byte value as a fraction of its largest. */
    fun fraction(at: Int, size: Int): Double = if (size == 1) u8(at) / 255.0 else u16(at) / 65535.0

    fun sig(at: Int): String = text(at, 4)

    fun text(at: Int, n: Int): String {
        need(at.toLong(), n.toLong())
        return latin1(bytes, at, n)
    }

    fun utf16(at: Int, n: Int): String {
        need(at.toLong(), n.toLong())
        return utf16be(bytes, at, n)
    }

    /** [base] + [offset], once it is known to be inside the profile. */
    fun at(base: Int, offset: Long): Int {
        need(base + offset, 0)
        return (base + offset).toInt()
    }
}

private class Tag(val at: Int, val size: Long)

/** Tag signature to where its data is. A tag that points outside the file only matters if it is used. */
private fun tagTable(r: Reader): Map<String, Tag> {
    val count = r.u32(128)
    r.need(132, count * 12)
    val tags = HashMap<String, Tag>()
    for (i in 0 until count.toInt()) {
        val e = 132 + 12 * i
        val offset = r.u32(e + 4)
        if (offset > Int.MAX_VALUE) continue
        val sig = r.sig(e)
        if (sig !in tags) tags[sig] = Tag(offset.toInt(), r.u32(e + 8))
    }
    return tags
}

/** The table [first] names, or [second] when there is no [first]; null when neither is there. */
private fun lut(r: Reader, tags: Map<String, Tag>, first: String, second: String, aToB: Boolean, lab: Boolean): Lut? {
    val name = if (first in tags) first else if (second in tags) second else return null
    val tag = tags.getValue(name)
    r.need(tag.at.toLong(), tag.size)
    val inputs = if (aToB) 4 else 3
    val outputs = if (aToB) 3 else 4
    return when (val type = r.sig(tag.at)) {
        "mft1" -> lutN(r, tag.at, name, 1, inputs, outputs, matrix = !aToB && !lab, if (lab) Encoding.LAB else Encoding.XYZ)
        "mft2" -> lutN(r, tag.at, name, 2, inputs, outputs, matrix = !aToB && !lab, if (lab) Encoding.LAB_LEGACY else Encoding.XYZ)
        "mAB " -> if (aToB) lutAB(r, tag.at, name, true, inputs, outputs, if (lab) Encoding.LAB else Encoding.XYZ) else unreadable(name, type)
        "mBA " -> if (!aToB) lutAB(r, tag.at, name, false, inputs, outputs, if (lab) Encoding.LAB else Encoding.XYZ) else unreadable(name, type)
        else -> unreadable(name, type)
    }
}

private fun unreadable(name: String, type: String): Nothing {
    val shown = type.filter { it in ' '..'~' }.trim()
    throw IccException("The profile's $name table is of a kind this app cannot read" + (if (shown.isEmpty()) "." else " ('$shown')."))
}

private fun checkChannels(name: String, i: Int, o: Int, inputs: Int, outputs: Int) {
    if (i != inputs || o != outputs) {
        throw IccException("The profile's $name table turns $i channels into $o, but a CMYK profile needs $inputs into $outputs.")
    }
}

/**
 * lut8Type ([size] 1) or lut16Type ([size] 2): an optional matrix, a curve per input, a grid with
 * the same number of points along every input, and a curve per output. The matrix is used only
 * when the input is XYZ ([matrix]); the spec has it be the identity everywhere else.
 */
private fun lutN(r: Reader, at: Int, name: String, size: Int, inputs: Int, outputs: Int, matrix: Boolean, encoding: Encoding): Lut {
    checkChannels(name, r.u8(at + 8), r.u8(at + 9), inputs, outputs)
    val points = r.u8(at + 10)
    val stages = ArrayList<Stage>()
    if (matrix) {
        val m = DoubleArray(9) { r.s15Fixed16(at + 12 + 4 * it) }
        if (!m.contentEquals(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0))) stages += Matrix(m, DoubleArray(3))
    }
    val inEntries = if (size == 1) 256 else r.u16(at + 48)
    val outEntries = if (size == 1) 256 else r.u16(at + 50)
    if (inEntries < 2 || outEntries < 2) throw IccException("The profile's $name table has curves with too few points to use.")
    var p = at + if (size == 1) 48 else 52
    stages += Curves(Array(inputs) { sampled(r, p, inEntries, size).also { p += inEntries * size } })
    val grid = IntArray(inputs) { points }
    stages += grid(r, p, grid, outputs, size, name)
    p += (grid.fold(outputs.toLong()) { n, g -> n * g } * size).toInt()
    stages += Curves(Array(outputs) { sampled(r, p, outEntries, size).also { p += outEntries * size } })
    return Lut(encoding, stages)
}

/**
 * lutAToBType or lutBToAType. Both list their parts' offsets in the same order (B curves, matrix,
 * M curves, grid, A curves), any of them 0 when absent; ink to colour runs A, grid, M, matrix, B,
 * and colour to ink runs B, matrix, M, grid, A. B and M curves and the matrix sit on the PCS side.
 */
private fun lutAB(r: Reader, at: Int, name: String, aToB: Boolean, inputs: Int, outputs: Int, encoding: Encoding): Lut {
    checkChannels(name, r.u8(at + 8), r.u8(at + 9), inputs, outputs)
    fun part(i: Int): Int? = r.u32(at + 12 + 4 * i).takeIf { it != 0L }?.let { r.at(at, it) }
    val pcsSide = if (aToB) outputs else inputs
    val inkSide = if (aToB) inputs else outputs
    val b = part(0)?.let { Curves(curves(r, it, pcsSide, name)) }
    val matrix = part(1)?.let { m -> Matrix(DoubleArray(9) { r.s15Fixed16(m + 4 * it) }, DoubleArray(3) { r.s15Fixed16(m + 36 + 4 * it) }) }
    val m = part(2)?.let { Curves(curves(r, it, pcsSide, name)) }
    val g = part(3) ?: throw IccException("The profile's $name table has no colour grid, so it cannot convert between ink and colour.")
    val precision = r.u8(g + 16)
    if (precision != 1 && precision != 2) throw IccException("The profile's $name table stores its grid in a way this app cannot read.")
    val grid = grid(r, g + 20, IntArray(inputs) { r.u8(g + it) }, outputs, precision, name)
    val a = part(4)?.let { Curves(curves(r, it, inkSide, name)) }
    val order = if (aToB) listOf(a, grid, m, matrix, b) else listOf(b, matrix, m, grid, a)
    return Lut(encoding, order.filterNotNull())
}

private fun grid(r: Reader, at: Int, grid: IntArray, outputs: Int, size: Int, name: String): Grid {
    if (grid.any { it < 2 }) throw IccException("The profile's $name table has too few grid points to use.")
    val count = grid.fold(outputs.toLong()) { n, g -> n * g }
    r.need(at.toLong(), count * size)
    return Grid(grid, outputs, FloatArray(count.toInt()) { r.fraction(at + it * size, size).toFloat() })
}

private fun sampled(r: Reader, at: Int, n: Int, size: Int): Curve {
    r.need(at.toLong(), n.toLong() * size)
    return Sampled(DoubleArray(n) { r.fraction(at + it * size, size) })
}

/** [count] curveType or parametricCurveType curves one after another, each padded to 4 bytes. */
private fun curves(r: Reader, at: Int, count: Int, name: String): Array<Curve> {
    var p = at
    return Array(count) {
        val (curve, size) = curve(r, p, name)
        p = r.at(p, (size + 3) / 4 * 4)
        curve
    }
}

private val parameterCounts = intArrayOf(1, 3, 4, 5, 7)

/** One curve and the bytes it takes. */
private fun curve(r: Reader, at: Int, name: String): Pair<Curve, Long> = when (r.sig(at)) {
    "curv" -> {
        val n = r.u32(at + 8)
        r.need(at + 12L, n * 2)
        val curve = when (n) {
            0L -> Curve { it }
            1L -> (r.u16(at + 12) / 256.0).let { g -> Curve { x -> x.pow(g) } }
            else -> sampled(r, at + 12, n.toInt(), 2)
        }
        curve to 12 + n * 2
    }
    "para" -> {
        val type = r.u16(at + 8)
        if (type > 4) throw IccException("The profile's $name table uses a kind of curve this app cannot read (parametric type $type).")
        val p = DoubleArray(parameterCounts[type]) { r.s15Fixed16(at + 12 + 4 * it) }
        parametric(type, p) to 12L + 4 * p.size
    }
    else -> unreadable(name, r.sig(at))
}

/**
 * The ICC's five parametric curves: γ alone; then (aX + b)^γ with a floor, an offset c, a straight
 * piece cX below d, and offsets e and f on each piece.
 */
private fun parametric(type: Int, p: DoubleArray): Curve {
    val g = p[0]
    fun pw(base: Double) = if (base > 0) base.pow(g) else 0.0
    return when (type) {
        0 -> Curve { x -> pw(x) }
        1 -> Curve { x -> if (p[1] != 0.0 && x >= -p[2] / p[1]) pw(p[1] * x + p[2]) else 0.0 }
        2 -> Curve { x -> if (p[1] != 0.0 && x >= -p[2] / p[1]) pw(p[1] * x + p[2]) + p[3] else p[3] }
        3 -> Curve { x -> if (x >= p[4]) pw(p[1] * x + p[2]) else p[3] * x }
        else -> Curve { x -> if (x >= p[4]) pw(p[1] * x + p[2]) + p[5] else p[3] * x + p[6] }
    }
}

/**
 * The 'desc' tag: version 2's textDescriptionType, version 4's multiLocalizedUnicodeType (the
 * first English record, else the first), or plain text. Null when it is missing, empty or
 * unreadable; a broken name is no reason to refuse a profile.
 */
private fun description(r: Reader, tags: Map<String, Tag>): String? {
    val at = tags["desc"]?.at ?: return null
    return try {
        when (r.sig(at)) {
            "desc" -> r.text(at + 12, r.u32(at + 8).coerceAtMost(4096).toInt())
            "text" -> r.text(at + 8, (tags.getValue("desc").size - 8).coerceIn(0, 4096).toInt())
            "mluc" -> {
                val count = r.u32(at + 8).coerceAtMost(1024).toInt()
                val recordSize = r.u32(at + 12).toInt()
                val records = (0 until count).map { at + 16 + it * recordSize }
                val pick = records.firstOrNull { r.text(it, 2) == "en" } ?: records.firstOrNull() ?: return null
                r.utf16(r.at(at, r.u32(pick + 8)), r.u32(pick + 4).coerceAtMost(8192).toInt())
            }
            else -> null
        }?.substringBefore('\u0000')?.trim()?.ifEmpty { null }
    } catch (_: IccException) {
        null
    }
}
