package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space

/**
 * The whole library as one JSON file the person keeps: palettes with their swatches, tags,
 * notes and folder, the tray, history, gradients and portable settings. Colours are written in the space
 * they were made in, so nothing is rounded on the way out or back.
 */
object Backup {
    const val FORMAT = "wmchroma-backup"
    const val VERSION = 1

    data class Sw(val name: String, val colour: Colour, val locked: Boolean = false, val note: String = "")
    data class Pal(val name: String, val kind: String, val note: String, val pinned: Boolean, val tags: List<String>, val extra: String, val swatches: List<Sw>, val folder: String = "")
    data class Hist(val ts: Long, val colour: Colour, val source: String, val ref: String)
    data class Grad(val name: String, val json: String)
    data class Data(
        val palettes: List<Pal>,
        val tray: List<Sw>,
        val history: List<Hist>,
        val gradients: List<Grad>,
        val settings: Map<String, Any?>? = null,
    )

    fun colourJson(c: Colour): Map<String, Any?> = mapOf("space" to c.space.id, "c" to listOf(c.c1, c.c2, c.c3).map { if (it.isNaN()) null else it }, "a" to c.alpha)

    fun colourOf(v: Any?): Colour? {
        val m = v as? Map<*, *> ?: return null
        val space = Space.of(m["space"] as? String ?: return null) ?: return null
        val c = (m["c"] as? List<*>)?.map { (it as? Double) ?: Double.NaN } ?: return null
        if (c.size != 3) return null
        if (c.withIndex().any { (i, x) -> x.isNaN() && i != space.hueIndex }) return null
        return Colour(space, c[0], c[1], c[2], ((m["a"] as? Double) ?: 1.0).coerceIn(0.0, 1.0))
    }

    private fun sw(s: Sw) = mapOf("name" to s.name, "colour" to colourJson(s.colour), "locked" to s.locked, "note" to s.note)

    fun write(d: Data, createdAt: Long): String = Json.write(
        mapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "created" to createdAt,
            "palettes" to d.palettes.map { p ->
                mapOf("name" to p.name, "kind" to p.kind, "note" to p.note, "pinned" to p.pinned, "tags" to p.tags, "extra" to p.extra, "swatches" to p.swatches.map(::sw), "folder" to p.folder)
            },
            "tray" to d.tray.map(::sw),
            "history" to d.history.map { h -> mapOf("ts" to h.ts, "colour" to colourJson(h.colour), "source" to h.source, "ref" to h.ref) },
            "gradients" to d.gradients.map { g -> mapOf("name" to g.name, "json" to g.json) },
            "settings" to d.settings,
        ),
    )

    private fun swOf(v: Any?): Sw? {
        val m = v as? Map<*, *> ?: return null
        val c = colourOf(m["colour"]) ?: return null
        return Sw(clean(m["name"] as? String ?: ""), c, m["locked"] == true, (m["note"] as? String).orEmpty().take(4000))
    }

    /** The backup in [text], or null when it is not one of ours. */
    fun read(text: String): Data? {
        if (text.length > Limits.MAX_BYTES * 4) return null
        val m = Json.parseOrNull(text) as? Map<*, *> ?: return null
        if (m["format"] != FORMAT) return null
        val pals = (m["palettes"] as? List<*>).orEmpty().take(Limits.MAX_PALETTES * 10).mapNotNull { v ->
            val p = v as? Map<*, *> ?: return@mapNotNull null
            Pal(
                clean(p["name"] as? String ?: "Palette").ifBlank { "Palette" },
                p["kind"] as? String ?: "PALETTE",
                (p["note"] as? String).orEmpty().take(4000),
                p["pinned"] == true,
                (p["tags"] as? List<*>).orEmpty().mapNotNull { (it as? String)?.let(::clean) }.filter { it.isNotBlank() }.take(50),
                (p["extra"] as? String) ?: "{}",
                (p["swatches"] as? List<*>).orEmpty().take(Limits.MAX_COLOURS).mapNotNull(::swOf),
                clean(p["folder"] as? String ?: "").take(80),
            )
        }
        val tray = (m["tray"] as? List<*>).orEmpty().take(1000).mapNotNull(::swOf)
        val hist = (m["history"] as? List<*>).orEmpty().take(Limits.MAX_COLOURS).mapNotNull { v ->
            val h = v as? Map<*, *> ?: return@mapNotNull null
            Hist(((h["ts"] as? Double) ?: 0.0).toLong(), colourOf(h["colour"]) ?: return@mapNotNull null, h["source"] as? String ?: "IMPORT", (h["ref"] as? String).orEmpty())
        }
        val grads = (m["gradients"] as? List<*>).orEmpty().take(1000).mapNotNull { v ->
            val g = v as? Map<*, *> ?: return@mapNotNull null
            Grad(clean(g["name"] as? String ?: "Gradient"), g["json"] as? String ?: return@mapNotNull null)
        }
        @Suppress("UNCHECKED_CAST")
        return Data(pals, tray, hist, grads, m["settings"] as? Map<String, Any?>)
    }

    /** A backup's palettes, for the import screen's preview. */
    fun palettesOf(m: Map<*, *>): List<PaletteFile> = read(Json.write(m, 0))?.palettes.orEmpty().map { p -> PaletteFile(p.name, p.swatches.map { Entry(it.name, it.colour) }) }
}
