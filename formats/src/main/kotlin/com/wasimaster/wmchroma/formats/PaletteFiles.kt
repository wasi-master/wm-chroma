package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.parse.Cmyk
import com.wasimaster.wmchroma.engine.parse.Parse
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/** A palette file format: how it is named, recognised, read and written. */
enum class FileFormat(val id: String, val label: String, val extension: String, val mime: String) {
    ASE("ase", "Adobe Swatch Exchange", "ase", "application/octet-stream"),
    ACO("aco", "Photoshop swatches", "aco", "application/octet-stream"),
    GPL("gpl", "GIMP / Inkscape palette", "gpl", "text/plain"),
    PROCREATE("swatches", "Procreate swatches", "swatches", "application/zip"),
    TOKENS("tokens", "Design tokens (JSON)", "json", "application/json"),
    TEXT("text", "Text or CSS", "txt", "text/plain"),
}

/**
 * Reads and writes palette files. Every reader checks sizes before it allocates, stops at the
 * end of the bytes, and answers with a [ReadResult] rather than an exception.
 */
object PaletteFiles {
    /** Guesses the format from the first bytes, then the file name. */
    fun detect(bytes: ByteArray, fileName: String = ""): FileFormat {
        fun at(i: Int) = if (i < bytes.size) bytes[i].toInt() and 0xFF else -1
        if (at(0) == 'A'.code && at(1) == 'S'.code && at(2) == 'E'.code && at(3) == 'F'.code) return FileFormat.ASE
        if (at(0) == 'P'.code && at(1) == 'K'.code) return FileFormat.PROCREATE
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "aco" || (at(0) == 0 && (at(1) == 1 || at(1) == 2) && bytes.size >= 4)) return FileFormat.ACO
        val head = String(bytes, 0, minOf(bytes.size, 64), Charsets.UTF_8).trimStart('﻿').trimStart()
        if (head.startsWith("GIMP Palette")) return FileFormat.GPL
        if (head.startsWith("{") || head.startsWith("[")) return FileFormat.TOKENS
        return FileFormat.TEXT
    }

    fun read(bytes: ByteArray, fileName: String = ""): ReadResult {
        if (bytes.isEmpty()) return ReadResult.Bad(Reason.EMPTY)
        if (bytes.size > Limits.MAX_BYTES) return ReadResult.Bad(Reason.TOO_BIG)
        val base = fileName.substringBeforeLast('.').ifBlank { "Imported" }
        val r = try {
            when (detect(bytes, fileName)) {
                FileFormat.ASE -> readAse(bytes, base)
                FileFormat.ACO -> readAco(bytes, base)
                FileFormat.GPL -> readGpl(String(bytes, Charsets.UTF_8), base)
                FileFormat.PROCREATE -> readProcreate(bytes, base)
                FileFormat.TOKENS -> readTokens(String(bytes, Charsets.UTF_8), base)
                FileFormat.TEXT -> readText(String(bytes, Charsets.UTF_8), base)
            }
        } catch (_: Truncated) {
            ReadResult.Bad(Reason.TRUNCATED)
        } catch (_: Json.Bad) {
            readText(String(bytes, Charsets.UTF_8), base)
        } catch (_: Exception) {
            ReadResult.Bad(Reason.NOT_THIS_FORMAT)
        }
        return if (r is ReadResult.Ok && r.palettes.all { it.entries.isEmpty() }) ReadResult.Bad(Reason.NO_COLOURS) else r
    }

    private fun ok(list: List<PaletteFile>) = ReadResult.Ok(list.filter { it.entries.isNotEmpty() }.take(Limits.MAX_PALETTES))

    // ---- ASE ----

    private fun readAse(bytes: ByteArray, base: String): ReadResult {
        val r = Reader(bytes)
        if (String(r.bytes(4), Charsets.US_ASCII) != "ASEF") return ReadResult.Bad(Reason.NOT_THIS_FORMAT)
        r.u16(); r.u16()
        val blocks = r.u32()
        if (blocks > Limits.MAX_COLOURS * 3L) return ReadResult.Bad(Reason.TOO_BIG)
        val out = ArrayList<PaletteFile>()
        var group: String? = null
        var current = ArrayList<Entry>()
        val loose = ArrayList<Entry>()
        var total = 0
        for (k in 0 until blocks) {
            if (r.left < 6) break
            val type = r.u16()
            val len = r.u32()
            if (len > r.left) throw Truncated()
            val body = Reader(r.bytes(len.toInt()))
            when (type) {
                0xC001 -> {
                    val n = body.u16()
                    group = clean(body.utf16(n)); current = ArrayList()
                }
                0xC002 -> {
                    if (group != null) out += PaletteFile(group, current)
                    group = null
                }
                0x0001 -> {
                    val n = body.u16()
                    val name = clean(body.utf16(n))
                    val model = String(body.bytes(4), Charsets.US_ASCII)
                    val c = when (model) {
                        "RGB " -> Colour.srgb(body.f32().toDouble(), body.f32().toDouble(), body.f32().toDouble())
                        "CMYK" -> Cmyk.toColour(body.f32().toDouble(), body.f32().toDouble(), body.f32().toDouble(), body.f32().toDouble())
                        "LAB " -> Colour(Space.LAB, body.f32() * 100.0, body.f32().toDouble(), body.f32().toDouble())
                        "Gray" -> body.f32().toDouble().let { Colour.srgb(it, it, it) }
                        else -> null
                    } ?: continue
                    if (++total > Limits.MAX_COLOURS) break
                    (if (group != null) current else loose) += Entry(name, c)
                }
            }
        }
        if (group != null) out += PaletteFile(group, current)
        if (loose.isNotEmpty()) out.add(0, PaletteFile(base, loose))
        return ok(out)
    }

    fun writeAse(palettes: List<PaletteFile>): ByteArray {
        val w = Writer()
        w.bytes("ASEF".toByteArray(Charsets.US_ASCII)); w.u16(1); w.u16(0)
        w.u32(palettes.sumOf { it.entries.size + 2 }.toLong())
        fun name(s: String): ByteArray { val b = Writer(); b.u16(s.length + 1); b.utf16(s); b.u16(0); return b.toByteArray() }
        for (p in palettes) {
            val n = name(p.name)
            w.u16(0xC001); w.u32(n.size.toLong()); w.bytes(n)
            for (e in p.entries) {
                val s = e.colour.mapped()
                val b = Writer()
                b.bytes(name(e.name.ifBlank { Formats.Hex.write(e.colour) }))
                b.bytes("RGB ".toByteArray(Charsets.US_ASCII))
                b.f32(s.c1.toFloat()); b.f32(s.c2.toFloat()); b.f32(s.c3.toFloat())
                b.u16(2)
                val body = b.toByteArray()
                w.u16(0x0001); w.u32(body.size.toLong()); w.bytes(body)
            }
            w.u16(0xC002); w.u32(0)
        }
        return w.toByteArray()
    }

    // ---- ACO ----

    private fun acoColour(space: Int, w: Int, x: Int, y: Int, z: Int): Colour? = when (space) {
        0 -> Colour.srgb(w / 65535.0, x / 65535.0, y / 65535.0)
        1 -> Colour(Space.HSV, w / 65535.0 * 360.0, x / 65535.0, y / 65535.0)
        2 -> Cmyk.toColour(1 - w / 65535.0, 1 - x / 65535.0, 1 - y / 65535.0, 1 - z / 65535.0)
        7 -> Colour(Space.LAB, w / 100.0, (if (x >= 0x8000) x - 0x10000 else x) / 100.0, (if (y >= 0x8000) y - 0x10000 else y) / 100.0)
        8 -> (1 - w / 10000.0).let { Colour.srgb(it, it, it) }
        else -> null
    }

    private fun readAco(bytes: ByteArray, base: String): ReadResult {
        val r = Reader(bytes)
        var version = r.u16()
        var count = r.u16()
        if (version != 1 && version != 2) return ReadResult.Bad(Reason.NOT_THIS_FORMAT)
        if (version == 1) {
            // Version 1 holds colours only; names, when present, follow in a version 2 section.
            val v1 = ArrayList<Colour?>()
            repeat(count) { v1 += acoColour(r.u16(), r.u16(), r.u16(), r.u16(), r.u16()) }
            if (r.left >= 4) { version = r.u16(); count = r.u16() }
            if (version != 2 || r.left < 10) return ok(listOf(PaletteFile(base, v1.filterNotNull().map { Entry("", it) })))
        }
        if (count > Limits.MAX_COLOURS) return ReadResult.Bad(Reason.TOO_BIG)
        val out = ArrayList<Entry>()
        repeat(count) {
            val c = acoColour(r.u16(), r.u16(), r.u16(), r.u16(), r.u16())
            val len = r.u32()
            if (len > 4096) throw Truncated()
            val name = clean(r.utf16(len.toInt()))
            if (c != null) out += Entry(name, c)
        }
        return ok(listOf(PaletteFile(base, out)))
    }

    fun writeAco(p: PaletteFile): ByteArray {
        val w = Writer()
        fun colour(c: Colour) {
            val s = c.mapped()
            w.u16(0)
            w.u16((s.c1 * 65535).roundToInt().coerceIn(0, 65535)); w.u16((s.c2 * 65535).roundToInt().coerceIn(0, 65535)); w.u16((s.c3 * 65535).roundToInt().coerceIn(0, 65535)); w.u16(0)
        }
        w.u16(1); w.u16(p.entries.size)
        p.entries.forEach { colour(it.colour) }
        w.u16(2); w.u16(p.entries.size)
        for (e in p.entries) {
            colour(e.colour)
            val name = e.name.ifBlank { Formats.Hex.write(e.colour) }
            w.u32(name.length + 1L); w.utf16(name); w.u16(0)
        }
        return w.toByteArray()
    }

    // ---- GPL ----

    private fun readGpl(text: String, base: String): ReadResult {
        var name = base
        val out = ArrayList<Entry>()
        for (raw in text.lineSequence().take(Limits.MAX_COLOURS + 50)) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("GIMP Palette") || line.startsWith("Columns:")) continue
            if (line.startsWith("Name:")) { name = clean(line.removePrefix("Name:")).ifBlank { base }; continue }
            val parts = line.split(Regex("\\s+"), limit = 4)
            if (parts.size < 3) continue
            val rgb = parts.take(3).map { it.toIntOrNull() ?: return@map null }
            if (rgb.any { it == null || it !in 0..255 }) continue
            out += Entry(clean(parts.getOrElse(3) { "" }), Colour.srgb(rgb[0]!! / 255.0, rgb[1]!! / 255.0, rgb[2]!! / 255.0))
        }
        return ok(listOf(PaletteFile(name, out)))
    }

    fun writeGpl(p: PaletteFile): ByteArray = buildString {
        append("GIMP Palette\nName: ").append(p.name.replace('\n', ' ')).append("\nColumns: ").append(minOf(16, maxOf(1, p.entries.size))).append("\n#\n")
        for (e in p.entries) {
            val a = e.colour.toArgb()
            append("%3d %3d %3d\t%s\n".format(java.util.Locale.ROOT, (a shr 16) and 255, (a shr 8) and 255, a and 255, e.name.ifBlank { Formats.Hex.write(e.colour) }))
        }
    }.toByteArray(Charsets.UTF_8)

    // ---- Procreate ----

    private fun readProcreate(bytes: ByteArray, base: String): ReadResult {
        var json: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name.endsWith("Swatches.json", ignoreCase = true)) {
                    val buf = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (true) {
                        val n = z.read(chunk)
                        if (n < 0) break
                        buf.write(chunk, 0, n)
                        if (buf.size() > Limits.MAX_BYTES) return ReadResult.Bad(Reason.TOO_BIG)
                    }
                    json = buf.toString("UTF-8")
                    break
                }
            }
        }
        val root = Json.parse(json ?: return ReadResult.Bad(Reason.NOT_THIS_FORMAT))
        val sets = (root as? List<*>) ?: listOf(root)
        val out = sets.mapNotNull { s ->
            val m = s as? Map<*, *> ?: return@mapNotNull null
            val entries = (m["swatches"] as? List<*>).orEmpty().mapNotNull { sw ->
                val x = sw as? Map<*, *> ?: return@mapNotNull null
                val h = (x["hue"] as? Double ?: return@mapNotNull null) * 360.0
                val sat = x["saturation"] as? Double ?: return@mapNotNull null
                val v = x["brightness"] as? Double ?: return@mapNotNull null
                val a = x["alpha"] as? Double ?: 1.0
                Entry("", Colour(Space.HSV, h, sat, v, a).to(Space.SRGB))
            }
            PaletteFile(clean(m["name"] as? String ?: base).ifBlank { base }, entries)
        }
        return ok(out)
    }

    fun writeProcreate(p: PaletteFile): ByteArray {
        val swatches = p.entries.take(30).map { e ->
            val hsv = e.colour.mapped().to(Space.HSV)
            mapOf("hue" to (if (hsv.c1.isNaN()) 0.0 else hsv.c1 / 360.0), "saturation" to hsv.c2, "brightness" to hsv.c3, "alpha" to 1, "origin" to 1, "colorSpace" to 0, "colorModel" to 0, "brightnessAppPerceptual" to 1)
        }
        val json = Json.write(listOf(mapOf("name" to p.name, "swatches" to swatches)), indent = 0)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("Swatches.json"))
            z.write(json.toByteArray(Charsets.UTF_8))
            z.closeEntry()
        }
        return out.toByteArray()
    }

    // ---- Design tokens ----

    /**
     * Reads W3C design tokens (`{"$type": "color", "$value": ...}`), Style Dictionary
     * (`{"value": ...}`), a flat `{"name": "#hex"}` map, a list of colour strings, or a
     * WM Chroma backup's palettes. Groups become palettes; nested names join with dots.
     */
    private fun readTokens(text: String, base: String): ReadResult {
        val root = Json.parse(text)
        (root as? Map<*, *>)?.let { m ->
            if (m["format"] == "wmchroma-backup") return ok(Backup.palettesOf(m))
        }
        val groups = LinkedHashMap<String, ArrayList<Entry>>()
        var count = 0
        fun colourOf(v: Any?): Colour? = when (v) {
            is String -> Parse.colour(v)
            is Map<*, *> -> (v["\$value"] ?: v["value"])?.let { inner ->
                when (inner) {
                    is String -> Parse.colour(inner)
                    is Map<*, *> -> {
                        // DTCG 2025: {"colorSpace": "srgb", "components": [r, g, b], "alpha": 1}
                        val space = Space.of(inner["colorSpace"] as? String ?: "srgb")
                        val comps = (inner["components"] as? List<*>)?.map { (it as? Double) ?: Double.NaN }
                        if (space != null && comps != null && comps.size == 3) Colour(space, comps[0], comps[1], comps[2], inner["alpha"] as? Double ?: 1.0) else (inner["hex"] as? String)?.let { Parse.colour(it) }
                    }
                    else -> null
                }
            }
            else -> null
        }
        fun walk(v: Any?, path: List<String>, depth: Int) {
            if (depth > 12 || count > Limits.MAX_COLOURS) return
            val c = colourOf(v)
            if (c != null && (v is String || (v as? Map<*, *>)?.let { it.containsKey("\$value") || it.containsKey("value") } == true)) {
                val group = if (path.size > 1) path.dropLast(1).joinToString(".") else base
                groups.getOrPut(group) { ArrayList() } += Entry(clean(path.lastOrNull().orEmpty()), c)
                count++
                return
            }
            when (v) {
                is Map<*, *> -> for ((k, x) in v) if (k is String && !k.startsWith("\$")) walk(x, path + k, depth + 1)
                is List<*> -> v.forEachIndexed { i, x -> walk(x, path + (i + 1).toString(), depth + 1) }
            }
        }
        walk(root, emptyList(), 0)
        return ok(groups.map { (k, v) -> PaletteFile(clean(k), v) })
    }

    // ---- Text and CSS ----

    /** Every colour written in the text, in order, each once; CSS custom properties keep their names. */
    fun readText(text: String, base: String = "Imported"): ReadResult {
        val found = Parse.all(text, Limits.MAX_COLOURS)
        val seen = HashSet<String>()
        val out = ArrayList<Entry>()
        for (f in found) {
            val key = Formats.Oklch.write(f.colour)
            if (!seen.add(key)) continue
            // `--brand-red: #c00;` names the colour brand-red.
            val before = text.substring(maxOf(0, f.start - 80), f.start)
            val name = Regex("(--[A-Za-z0-9_-]+|\\$[A-Za-z0-9_-]+|[A-Za-z][A-Za-z0-9_.-]*)\\s*[:=]\\s*['\"]?\\s*$").find(before)?.groupValues?.get(1)?.trimStart('-', '$').orEmpty()
            out += Entry(clean(name), f.colour)
        }
        return ok(listOf(PaletteFile(base, out)))
    }
}
