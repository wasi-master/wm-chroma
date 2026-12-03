package com.wasimaster.wmchroma.data

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The store's tables. Every version's steps are kept, so any old database climbs to the newest. */
object Schema {
    const val VERSION = 2

    private val V1 = listOf(
        """CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT)""",
        """CREATE TABLE IF NOT EXISTS session(key TEXT PRIMARY KEY, value TEXT NOT NULL, ts INTEGER NOT NULL)""",
        """CREATE TABLE IF NOT EXISTS palette(
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, note TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL DEFAULT 'PALETTE',
            ord INTEGER NOT NULL DEFAULT 0, pinned INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL, modified INTEGER NOT NULL,
            deleted INTEGER NOT NULL DEFAULT 0, extra TEXT NOT NULL DEFAULT '{}')""",
        """CREATE TABLE IF NOT EXISTS swatch(
            id INTEGER PRIMARY KEY AUTOINCREMENT, palette_id INTEGER NOT NULL, ord INTEGER NOT NULL DEFAULT 0,
            space TEXT NOT NULL, c1 REAL, c2 REAL, c3 REAL, alpha REAL NOT NULL DEFAULT 1,
            argb INTEGER NOT NULL, ok_l REAL NOT NULL, ok_a REAL NOT NULL, ok_b REAL NOT NULL,
            name TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '', locked INTEGER NOT NULL DEFAULT 0,
            created INTEGER NOT NULL, modified INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""",
        """CREATE INDEX IF NOT EXISTS swatch_palette ON swatch(palette_id, deleted, ord)""",
        """CREATE TABLE IF NOT EXISTS tag(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)""",
        """CREATE TABLE IF NOT EXISTS tagging(tag_id INTEGER NOT NULL, palette_id INTEGER NOT NULL, PRIMARY KEY(tag_id, palette_id))""",
        """CREATE TABLE IF NOT EXISTS history(
            id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, space TEXT NOT NULL, c1 REAL, c2 REAL, c3 REAL,
            alpha REAL NOT NULL DEFAULT 1, argb INTEGER NOT NULL, source TEXT NOT NULL, ref TEXT NOT NULL DEFAULT '', deleted INTEGER NOT NULL DEFAULT 0)""",
        """CREATE INDEX IF NOT EXISTS history_ts ON history(deleted, ts)""",
        """CREATE TABLE IF NOT EXISTS gradient(
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, json TEXT NOT NULL, created INTEGER NOT NULL,
            modified INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""",
        """CREATE TABLE IF NOT EXISTS library(
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, source TEXT NOT NULL DEFAULT '', imported INTEGER NOT NULL)""",
        """CREATE TABLE IF NOT EXISTS library_colour(
            library_id INTEGER NOT NULL, name TEXT NOT NULL, code TEXT NOT NULL DEFAULT '', argb INTEGER NOT NULL,
            ok_l REAL NOT NULL, ok_a REAL NOT NULL, ok_b REAL NOT NULL)""",
        """CREATE INDEX IF NOT EXISTS library_colour_lib ON library_colour(library_id)""",
    )

    /**
     * Folders, and a word index for search. The index is two FTS4 tables kept in step by
     * triggers, so no write in the store can forget it: a palette's name, note and tags, and a
     * swatch's name and hex. Rows of soft-deleted things stay until the row itself goes; the
     * queries leave them out.
     */
    private val V2 = listOf(
        """CREATE TABLE IF NOT EXISTS folder(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, ord INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL)""",
        """ALTER TABLE palette ADD COLUMN folder_id INTEGER""",
        """CREATE INDEX IF NOT EXISTS palette_folder ON palette(folder_id)""",
        """CREATE VIRTUAL TABLE IF NOT EXISTS palette_fts USING fts4(name, note, tags, tokenize=unicode61)""",
        """CREATE VIRTUAL TABLE IF NOT EXISTS swatch_fts USING fts4(name, hex, tokenize=unicode61)""",
        """INSERT INTO palette_fts(docid, name, note, tags) SELECT p.id, p.name, p.note,
            coalesce((SELECT group_concat(t.name, ' ') FROM tagging g JOIN tag t ON t.id = g.tag_id WHERE g.palette_id = p.id), '') FROM palette p""",
        """INSERT INTO swatch_fts(docid, name, hex) SELECT id, name, printf('%06x', argb & 16777215) FROM swatch""",
        """CREATE TRIGGER IF NOT EXISTS palette_fts_ai AFTER INSERT ON palette BEGIN
            INSERT INTO palette_fts(docid, name, note, tags) VALUES(new.id, new.name, new.note, ''); END""",
        """CREATE TRIGGER IF NOT EXISTS palette_fts_au AFTER UPDATE OF name, note ON palette BEGIN
            UPDATE palette_fts SET name = new.name, note = new.note WHERE docid = new.id; END""",
        """CREATE TRIGGER IF NOT EXISTS palette_fts_ad AFTER DELETE ON palette BEGIN
            DELETE FROM palette_fts WHERE docid = old.id; END""",
        """CREATE TRIGGER IF NOT EXISTS tagging_fts_ai AFTER INSERT ON tagging BEGIN
            UPDATE palette_fts SET tags = coalesce((SELECT group_concat(t.name, ' ') FROM tagging g JOIN tag t ON t.id = g.tag_id WHERE g.palette_id = new.palette_id), '')
            WHERE docid = new.palette_id; END""",
        """CREATE TRIGGER IF NOT EXISTS tagging_fts_ad AFTER DELETE ON tagging BEGIN
            UPDATE palette_fts SET tags = coalesce((SELECT group_concat(t.name, ' ') FROM tagging g JOIN tag t ON t.id = g.tag_id WHERE g.palette_id = old.palette_id), '')
            WHERE docid = old.palette_id; END""",
        """CREATE TRIGGER IF NOT EXISTS swatch_fts_ai AFTER INSERT ON swatch BEGIN
            INSERT INTO swatch_fts(docid, name, hex) VALUES(new.id, new.name, printf('%06x', new.argb & 16777215)); END""",
        """CREATE TRIGGER IF NOT EXISTS swatch_fts_au AFTER UPDATE OF name, argb ON swatch BEGIN
            UPDATE swatch_fts SET name = new.name, hex = printf('%06x', new.argb & 16777215) WHERE docid = new.id; END""",
        """CREATE TRIGGER IF NOT EXISTS swatch_fts_ad AFTER DELETE ON swatch BEGIN
            DELETE FROM swatch_fts WHERE docid = old.id; END""",
    )

    val steps: List<List<String>> = listOf(V1, V2)

    fun migrate(sql: Sql) {
        sql.exec("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT)")
        val current = sql.one("SELECT value FROM meta WHERE key = 'schema'") { it.string(0) }?.toIntOrNull() ?: 0
        if (current >= VERSION) return
        sql.transaction {
            for (v in current until VERSION) steps[v].forEach { sql.exec(it) }
            sql.exec("INSERT OR REPLACE INTO meta(key, value) VALUES('schema', ?)", VERSION.toString())
        }
    }
}

/** What kind of collection a palette is; the tray is the one the person is working from. */
enum class Kind { PALETTE, SCALE, THEME, IMAGE, GENERATED, TRAY }

data class Swatch(
    val id: Long,
    val paletteId: Long,
    val ord: Int,
    val colour: Colour,
    val name: String = "",
    val note: String = "",
    val locked: Boolean = false,
    val created: Long = 0,
)

data class Palette(
    val id: Long,
    val name: String,
    val note: String,
    val kind: Kind,
    val ord: Int,
    val pinned: Boolean,
    val created: Long,
    val modified: Long,
    val extra: String,
    val tags: List<String>,
    val swatches: List<Swatch>,
    /** The folder it is kept in, or null for none. */
    val folderId: Long? = null,
)

/** A folder of palettes, one level deep, with how many it holds. */
data class Folder(val id: Long, val name: String, val count: Int)

/** Where a colour in history came from. */
enum class Source { EDITOR, CAMERA, PHOTO, SCREEN, PASTE, IMPORT, SHARED, TOOL }

data class HistoryItem(val id: Long, val ts: Long, val colour: Colour, val source: Source, val ref: String)

data class ReferenceColour(val library: String, val name: String, val code: String, val colour: Colour, val distance: Double)

/** Palettes are wanted with a colour near [colour]: no further than [within] from it in OKLab. */
data class Near(val colour: Colour, val within: Double)

/** A change that can be taken back. */
class Undo(val run: () -> Unit)

/**
 * Palettes, swatches, the tray, history and the session, over [Sql]. Every write bumps
 * [changes], which screens watch to read again. Deletes are soft for as long as an Undo can
 * reach them, and purged on the next start.
 */
class ChromaStore(private val sql: Sql, private val now: () -> Long = ::nowMillis) {
    private val _changes = MutableStateFlow(0L)
    val changes: StateFlow<Long> = _changes

    val trayId: Long

    init {
        Schema.migrate(sql)
        // Anything deleted in an earlier run is beyond Undo now.
        sql.transaction {
            sql.exec("DELETE FROM swatch WHERE deleted = 1 OR palette_id IN (SELECT id FROM palette WHERE deleted = 1)")
            sql.exec("DELETE FROM tagging WHERE palette_id IN (SELECT id FROM palette WHERE deleted = 1)")
            sql.exec("DELETE FROM palette WHERE deleted = 1")
            sql.exec("DELETE FROM history WHERE deleted = 1")
            sql.exec("DELETE FROM gradient WHERE deleted = 1")
        }
        trayId = sql.long("SELECT id FROM palette WHERE kind = 'TRAY' ORDER BY id LIMIT 1")
            ?: sql.insert("INSERT INTO palette(name, kind, created, modified) VALUES('Tray', 'TRAY', ?, ?)", now(), now())
    }

    private fun bump() {
        _changes.value = _changes.value + 1
    }

    /** Has every screen read again, when something other than this store changed the database. */
    fun reread() = bump()

    // ---- colour columns ----
    private fun cols(c: Colour): Array<Any?> {
        val ok = c.oklab
        return arrayOf(c.space.id, c.c1.orNull(), c.c2.orNull(), c.c3.orNull(), c.alpha, c.toArgb().toLong(), ok.c1, ok.c2, ok.c3)
    }

    private fun Double.orNull(): Double? = if (isNaN() || isInfinite()) null else this

    private fun colourAt(r: Row, i: Int): Colour {
        val space = Space.of(r.string(i) ?: "srgb") ?: Space.SRGB
        return Colour(space, r.doubleOrNull(i + 1) ?: Double.NaN, r.doubleOrNull(i + 2) ?: Double.NaN, r.doubleOrNull(i + 3) ?: Double.NaN, r.double(i + 4))
    }

    // ---- palettes ----
    private val SWATCH_COLS = "id, palette_id, ord, space, c1, c2, c3, alpha, name, note, locked, created"

    private fun swatchOf(r: Row) = Swatch(r.long(0), r.long(1), r.int(2), colourAt(r, 3), r.string(8).orEmpty(), r.string(9).orEmpty(), r.bool(10), r.long(11))

    fun swatches(paletteId: Long): List<Swatch> =
        sql.query("SELECT $SWATCH_COLS FROM swatch WHERE palette_id = ? AND deleted = 0 ORDER BY ord, id", paletteId) { swatchOf(it) }

    fun swatch(id: Long): Swatch? = sql.one("SELECT $SWATCH_COLS FROM swatch WHERE id = ?", id) { swatchOf(it) }

    private fun tagsOf(paletteId: Long): List<String> =
        sql.query("SELECT t.name FROM tag t JOIN tagging g ON g.tag_id = t.id WHERE g.palette_id = ? ORDER BY t.name COLLATE NOCASE", paletteId) { it.string(0).orEmpty() }

    private val PALETTE_COLS = "id, name, note, kind, ord, pinned, created, modified, extra, folder_id"

    private fun paletteOf(r: Row, withSwatches: Boolean): Palette {
        val id = r.long(0)
        return Palette(
            id, r.string(1).orEmpty(), r.string(2).orEmpty(), runCatching { Kind.valueOf(r.string(3)!!) }.getOrDefault(Kind.PALETTE),
            r.int(4), r.bool(5), r.long(6), r.long(7), r.string(8) ?: "{}", tagsOf(id), if (withSwatches) swatches(id) else emptyList(), r.longOrNull(9),
        )
    }

    fun palette(id: Long): Palette? = sql.one("SELECT $PALETTE_COLS FROM palette WHERE id = ? AND deleted = 0", id) { paletteOf(it, true) }

    /**
     * Every palette but the tray: pinned first, then the person's order, newest first among
     * equals. [folder] keeps to one folder. [query] is looked up as words, each matching a word
     * or the start of one in a palette's name, note or tags or in a colour's name or hex; when no
     * palette has them all, it is looked for as any run of letters, as it was before the index.
     * [near] then keeps those of them with a colour near one: it only ever takes palettes away.
     */
    fun palettes(tag: String? = null, query: String = "", folder: Long? = null, near: Near? = null): List<Palette> {
        if (near != null) {
            val ids = palettesNear(near)
            return if (ids.isEmpty()) emptyList() else palettes(tag, query, folder).filter { it.id in ids }
        }
        val q = query.trim()
        val words = searchWords(q)
        if (words.isNotEmpty()) {
            val found = palettesWhere(tag, folder, words.joinToString("") { WORD_MATCH }, words.flatMap { listOf(it, it) })
            if (found.isNotEmpty()) return found
        }
        return if (q.isEmpty()) palettesWhere(tag, folder, "", emptyList()) else palettesWhere(tag, folder, LIKE_MATCH, List(3) { "%$q%" })
    }

    private fun palettesWhere(tag: String?, folder: Long?, match: String, matchArgs: List<String>): List<Palette> = sql.query(
        "SELECT $PALETTE_COLS FROM palette p WHERE deleted = 0 AND kind != 'TRAY'" +
            (if (tag != null) " AND id IN (SELECT g.palette_id FROM tagging g JOIN tag t ON t.id = g.tag_id WHERE t.name = ? COLLATE NOCASE)" else "") +
            (if (folder != null) " AND folder_id = ?" else "") + match +
            " ORDER BY pinned DESC, ord, modified DESC",
        *(listOfNotNull<Any>(tag, folder) + matchArgs).toTypedArray(),
    ) { paletteOf(it, true) }

    // ---- folders ----
    /** Folders in the order they were made, each with how many palettes it holds. */
    fun folders(): List<Folder> = sql.query(
        "SELECT f.id, f.name, (SELECT COUNT(*) FROM palette p WHERE p.folder_id = f.id AND p.deleted = 0) FROM folder f ORDER BY f.ord, f.id",
    ) { Folder(it.long(0), it.string(1).orEmpty(), it.int(2)) }

    /** The folder called [name], made if there is none. */
    fun folderNamed(name: String): Long {
        val n = name.trim().take(80)
        return sql.long("SELECT id FROM folder WHERE name = ? COLLATE NOCASE", n)
            ?: sql.insert("INSERT INTO folder(name, ord, created) VALUES(?, (SELECT coalesce(MAX(ord), 0) + 1 FROM folder), ?)", n, now()).also { bump() }
    }

    fun renameFolder(id: Long, name: String) { sql.exec("UPDATE folder SET name = ? WHERE id = ?", name.trim().take(80), id); bump() }

    /** Removes the folder. Its palettes stay, in no folder. */
    fun deleteFolder(id: Long): Undo {
        val row = sql.one("SELECT name, ord, created FROM folder WHERE id = ?", id) { Triple(it.string(0).orEmpty(), it.int(1), it.long(2)) } ?: return Undo {}
        val inside = sql.query("SELECT id FROM palette WHERE folder_id = ?", id) { it.long(0) }
        sql.transaction {
            sql.exec("UPDATE palette SET folder_id = NULL WHERE folder_id = ?", id)
            sql.exec("DELETE FROM folder WHERE id = ?", id)
        }
        bump()
        return Undo {
            sql.transaction {
                sql.exec("INSERT OR IGNORE INTO folder(id, name, ord, created) VALUES(?, ?, ?, ?)", id, row.first, row.second, row.third)
                inside.forEach { sql.exec("UPDATE palette SET folder_id = ? WHERE id = ?", id, it) }
            }
            bump()
        }
    }

    /** Puts palettes in [folderId], or with null in no folder. */
    fun setFolder(paletteIds: List<Long>, folderId: Long?): Undo {
        val before = paletteIds.map { it to sql.long("SELECT folder_id FROM palette WHERE id = ?", it) }
        sql.transaction { paletteIds.forEach { sql.exec("UPDATE palette SET folder_id = ? WHERE id = ?", folderId, it) } }
        bump()
        return Undo { sql.transaction { before.forEach { (p, f) -> sql.exec("UPDATE palette SET folder_id = ? WHERE id = ?", f, p) } }; bump() }
    }

    fun createPalette(name: String, colours: List<Colour> = emptyList(), kind: Kind = Kind.PALETTE, extra: String = "{}", names: List<String> = emptyList()): Long = sql.transaction {
        val t = now()
        val minOrd = sql.long("SELECT MIN(ord) FROM palette WHERE kind != 'TRAY'") ?: 0
        val id = sql.insert("INSERT INTO palette(name, kind, ord, created, modified, extra) VALUES(?, ?, ?, ?, ?, ?)", name.take(200), kind.name, minOrd - 1, t, t, extra)
        colours.forEachIndexed { i, c -> insertSwatch(id, c, i, names.getOrNull(i).orEmpty()) }
        id
    }.also { bump() }

    private fun insertSwatch(paletteId: Long, c: Colour, ord: Int, name: String = ""): Long {
        val t = now()
        return sql.insert(
            "INSERT INTO swatch(palette_id, ord, space, c1, c2, c3, alpha, argb, ok_l, ok_a, ok_b, name, created, modified) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            paletteId, ord, *cols(c), name.take(200), t, t,
        )
    }

    private fun touch(paletteId: Long) = sql.exec("UPDATE palette SET modified = ? WHERE id = ?", now(), paletteId)

    fun renamePalette(id: Long, name: String) { sql.exec("UPDATE palette SET name = ?, modified = ? WHERE id = ?", name.take(200), now(), id); bump() }
    fun setNote(id: Long, note: String) { sql.exec("UPDATE palette SET note = ?, modified = ? WHERE id = ?", note.take(4000), now(), id); bump() }
    fun setPinned(id: Long, pinned: Boolean) { sql.exec("UPDATE palette SET pinned = ? WHERE id = ?", pinned, id); bump() }
    fun setExtra(id: Long, extra: String) { sql.exec("UPDATE palette SET extra = ? WHERE id = ?", extra, id); bump() }

    fun setTags(id: Long, tags: List<String>) = sql.transaction {
        sql.exec("DELETE FROM tagging WHERE palette_id = ?", id)
        for (t in tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }) {
            sql.exec("INSERT OR IGNORE INTO tag(name) VALUES(?)", t)
            val tagId = sql.long("SELECT id FROM tag WHERE name = ? COLLATE NOCASE", t) ?: continue
            sql.exec("INSERT OR IGNORE INTO tagging(tag_id, palette_id) VALUES(?, ?)", tagId, id)
        }
        sql.exec("DELETE FROM tag WHERE id NOT IN (SELECT tag_id FROM tagging)")
    }.also { bump() }

    fun tags(): List<String> = sql.query("SELECT name FROM tag WHERE id IN (SELECT g.tag_id FROM tagging g JOIN palette p ON p.id = g.palette_id WHERE p.deleted = 0) ORDER BY name COLLATE NOCASE") { it.string(0).orEmpty() }

    fun deletePalette(id: Long): Undo {
        require(id != trayId) { "The tray cannot be deleted." }
        sql.exec("UPDATE palette SET deleted = 1 WHERE id = ?", id); bump()
        return Undo { sql.exec("UPDATE palette SET deleted = 0 WHERE id = ?", id); bump() }
    }

    fun duplicatePalette(id: Long, suffix: String = " copy"): Long? {
        val p = palette(id) ?: return null
        val newId = createPalette(p.name + suffix, p.swatches.map { it.colour }, if (p.kind == Kind.TRAY) Kind.PALETTE else p.kind, p.extra, p.swatches.map { it.name })
        if (p.tags.isNotEmpty()) setTags(newId, p.tags)
        if (p.folderId != null) setFolder(listOf(newId), p.folderId)
        return newId
    }

    fun reorderPalettes(ids: List<Long>): Undo {
        val before = sql.query("SELECT id, ord FROM palette WHERE deleted = 0 AND kind != 'TRAY'") { it.long(0) to it.int(1) }
        sql.transaction { ids.forEachIndexed { i, id -> sql.exec("UPDATE palette SET ord = ?, pinned = pinned WHERE id = ?", i, id) } }
        bump()
        return Undo { sql.transaction { before.forEach { (id, o) -> sql.exec("UPDATE palette SET ord = ? WHERE id = ?", o, id) } }; bump() }
    }

    // ---- swatches ----
    fun addSwatch(paletteId: Long, c: Colour, name: String = "", at: Int? = null): Long = sql.transaction {
        val list = swatches(paletteId)
        val index = (at ?: list.size).coerceIn(0, list.size)
        // Keep ords dense so inserting at an index means what it says.
        list.forEachIndexed { i, s -> sql.exec("UPDATE swatch SET ord = ? WHERE id = ?", if (i < index) i else i + 1, s.id) }
        touch(paletteId)
        insertSwatch(paletteId, c, index, name)
    }.also { bump() }

    fun addSwatches(paletteId: Long, colours: List<Colour>, names: List<String> = emptyList()) = sql.transaction {
        val start = swatches(paletteId).size
        colours.forEachIndexed { i, c -> insertSwatch(paletteId, c, start + i, names.getOrNull(i).orEmpty()) }
        touch(paletteId)
    }.also { bump() }

    fun updateSwatch(id: Long, c: Colour): Undo {
        val before = swatch(id) ?: return Undo {}
        sql.exec("UPDATE swatch SET space = ?, c1 = ?, c2 = ?, c3 = ?, alpha = ?, argb = ?, ok_l = ?, ok_a = ?, ok_b = ?, modified = ? WHERE id = ?", *cols(c), now(), id)
        touch(before.paletteId); bump()
        return Undo { sql.exec("UPDATE swatch SET space = ?, c1 = ?, c2 = ?, c3 = ?, alpha = ?, argb = ?, ok_l = ?, ok_a = ?, ok_b = ?, modified = ? WHERE id = ?", *cols(before.colour), now(), id); bump() }
    }

    fun renameSwatch(id: Long, name: String) { sql.exec("UPDATE swatch SET name = ?, modified = ? WHERE id = ?", name.take(200), now(), id); bump() }
    fun setLocked(id: Long, locked: Boolean) { sql.exec("UPDATE swatch SET locked = ? WHERE id = ?", locked, id); bump() }

    fun deleteSwatch(id: Long): Undo {
        sql.exec("UPDATE swatch SET deleted = 1 WHERE id = ?", id); bump()
        return Undo { sql.exec("UPDATE swatch SET deleted = 0 WHERE id = ?", id); bump() }
    }

    fun clearPalette(paletteId: Long): Undo {
        val ids = swatches(paletteId).map { it.id }
        sql.transaction { ids.forEach { sql.exec("UPDATE swatch SET deleted = 1 WHERE id = ?", it) } }
        bump()
        return Undo { sql.transaction { ids.forEach { sql.exec("UPDATE swatch SET deleted = 0 WHERE id = ?", it) } }; bump() }
    }

    /** Puts the swatches of [paletteId] in the order of [ids]; ids not listed keep their place after them. */
    fun reorderSwatches(paletteId: Long, ids: List<Long>): Undo {
        val before = swatches(paletteId).map { it.id to it.ord }
        val rest = before.map { it.first }.filter { it !in ids }
        sql.transaction { (ids + rest).forEachIndexed { i, id -> sql.exec("UPDATE swatch SET ord = ? WHERE id = ? AND palette_id = ?", i, id, paletteId) } }
        touch(paletteId); bump()
        return Undo { sql.transaction { before.forEach { (id, o) -> sql.exec("UPDATE swatch SET ord = ? WHERE id = ?", o, id) } }; bump() }
    }

    /** Moves a swatch to [toPalette] at [index] (copying is [addSwatch]). */
    fun moveSwatch(id: Long, toPalette: Long, index: Int): Undo {
        val s = swatch(id) ?: return Undo {}
        val fromOrder = swatches(s.paletteId).map { it.id }
        sql.transaction {
            sql.exec("UPDATE swatch SET palette_id = ? WHERE id = ?", toPalette, id)
            val target = swatches(toPalette).map { it.id }.filter { it != id }.toMutableList()
            target.add(index.coerceIn(0, target.size), id)
            target.forEachIndexed { i, sid -> sql.exec("UPDATE swatch SET ord = ? WHERE id = ?", i, sid) }
            touch(toPalette)
        }
        bump()
        return Undo {
            sql.transaction {
                sql.exec("UPDATE swatch SET palette_id = ? WHERE id = ?", s.paletteId, id)
                fromOrder.forEachIndexed { i, sid -> sql.exec("UPDATE swatch SET ord = ? WHERE id = ?", i, sid) }
            }
            bump()
        }
    }

    /** Replaces a palette's swatches wholesale, as the generator saves; the old ones come back on Undo. */
    fun replaceSwatches(paletteId: Long, colours: List<Colour>): Undo {
        val old = swatches(paletteId).map { it.id }
        val added = sql.transaction {
            old.forEach { sql.exec("UPDATE swatch SET deleted = 1 WHERE id = ?", it) }
            colours.mapIndexed { i, c -> insertSwatch(paletteId, c, i) }.also { touch(paletteId) }
        }
        bump()
        return Undo {
            sql.transaction {
                added.forEach { sql.exec("DELETE FROM swatch WHERE id = ?", it) }
                old.forEach { sql.exec("UPDATE swatch SET deleted = 0 WHERE id = ?", it) }
            }
            bump()
        }
    }

    // ---- search ----
    /**
     * Saved swatches whose name or hex has [q], the newest first: as words through the index, and
     * when that finds nothing, anywhere in the name or the hex.
     */
    fun searchSwatches(q: String, limit: Int = 100): List<Swatch> {
        val t = q.trim().removePrefix("#")
        if (t.isEmpty()) return emptyList()
        val words = searchWords(t)
        if (words.isNotEmpty()) {
            val found = sql.query(
                "SELECT $SWATCH_COLS FROM swatch WHERE deleted = 0 AND palette_id IN (SELECT id FROM palette WHERE deleted = 0) " +
                    "AND id IN (SELECT docid FROM swatch_fts WHERE swatch_fts MATCH ?) ORDER BY modified DESC LIMIT ?",
                words.joinToString(" "), limit,
            ) { swatchOf(it) }
            if (found.isNotEmpty()) return found
        }
        val hex = t.lowercase().takeIf { it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } && it.length <= 6 }
        val all = sql.query(
            "SELECT $SWATCH_COLS, argb FROM swatch WHERE deleted = 0 AND palette_id IN (SELECT id FROM palette WHERE deleted = 0) AND (name LIKE ?${if (hex != null) " OR 1" else ""}) ORDER BY modified DESC LIMIT 5000",
            "%$t%",
        ) { swatchOf(it) to it.long(12) }
        return all.filter { (s, argb) ->
            s.name.contains(t, ignoreCase = true) || (hex != null && hexDigits((argb and 0xFFFFFF).toInt(), 6).contains(hex))
        }.map { it.first }.take(limit)
    }

    /** Saved swatches nearest to [c] in OKLab. */
    fun similar(c: Colour, limit: Int = 24): List<Swatch> {
        val ok = c.oklab
        return sql.query(
            "SELECT $SWATCH_COLS FROM swatch WHERE deleted = 0 AND palette_id IN (SELECT id FROM palette WHERE deleted = 0) " +
                "ORDER BY (ok_l - ?) * (ok_l - ?) + (ok_a - ?) * (ok_a - ?) + (ok_b - ?) * (ok_b - ?) LIMIT ?",
            ok.c1, ok.c1, ok.c2, ok.c2, ok.c3, ok.c3, limit,
        ) { swatchOf(it) }
    }

    /**
     * The palettes with at least one colour [near] enough. Every swatch of every palette is looked
     * at, unlike [similar], whose few nearest can all be in one palette. Opacity plays no part.
     */
    fun palettesNear(near: Near): Set<Long> {
        val ok = near.colour.oklab
        // A hair over, so a colour right at the distance asked for counts as within it.
        val limit = near.within.coerceAtLeast(0.0) + 1e-9
        return sql.query(
            "SELECT DISTINCT palette_id FROM swatch WHERE deleted = 0 " +
                "AND (ok_l - ?) * (ok_l - ?) + (ok_a - ?) * (ok_a - ?) + (ok_b - ?) * (ok_b - ?) <= ?",
            ok.c1, ok.c1, ok.c2, ok.c2, ok.c3, ok.c3, limit * limit,
        ) { it.long(0) }.toSet()
    }

    // ---- history ----
    /**
     * Adds a pick to history. With [coalesceMs] over zero, a pick of the same colour from the
     * same source within that time replaces the last one instead of adding a row. Old rows past
     * [limit] are dropped.
     */
    fun addHistory(c: Colour, source: Source, ref: String = "", coalesceMs: Long = 60_000, limit: Int = 1000) {
        val t = now()
        sql.transaction {
            val last = sql.one("SELECT id, ts, argb, source FROM history WHERE deleted = 0 ORDER BY ts DESC, id DESC LIMIT 1") { arrayOf<Any?>(it.long(0), it.long(1), it.long(2), it.string(3)) }
            val argb = c.toArgb().toLong()
            val same = last != null && last[2] == argb && last[3] == source.name && t - (last[1] as Long) <= coalesceMs
            if (same) sql.exec("UPDATE history SET ts = ? WHERE id = ?", t, last!![0])
            else sql.insert("INSERT INTO history(ts, space, c1, c2, c3, alpha, argb, source, ref) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)", t, *cols(c).take(6).toTypedArray<Any?>(), source.name, ref.take(400))
            sql.exec("DELETE FROM history WHERE id IN (SELECT id FROM history WHERE deleted = 0 ORDER BY ts DESC, id DESC LIMIT -1 OFFSET ?)", limit.coerceAtLeast(1))
        }
        bump()
    }

    /**
     * Puts picks back from a backup, each at its own time, in the order given (oldest first, so
     * picks at the same moment keep their order). One transaction and one change for them all:
     * a backup can hold many thousands. Their ids are not used. Old rows past [limit] are dropped.
     */
    fun restoreHistory(items: List<HistoryItem>, limit: Int = 1000) {
        if (items.isEmpty()) return
        sql.transaction {
            for (h in items) {
                sql.insert("INSERT INTO history(ts, space, c1, c2, c3, alpha, argb, source, ref) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)", h.ts, *cols(h.colour).take(6).toTypedArray<Any?>(), h.source.name, h.ref.take(400))
            }
            sql.exec("DELETE FROM history WHERE id IN (SELECT id FROM history WHERE deleted = 0 ORDER BY ts DESC, id DESC LIMIT -1 OFFSET ?)", limit.coerceAtLeast(1))
        }
        bump()
    }

    fun history(limit: Int = 500, source: Source? = null): List<HistoryItem> = sql.query(
        "SELECT id, ts, space, c1, c2, c3, alpha, source, ref FROM history WHERE deleted = 0" + (if (source != null) " AND source = ?" else "") + " ORDER BY ts DESC, id DESC LIMIT ?",
        *listOfNotNull<Any>(source?.name, limit).toTypedArray(),
    ) { HistoryItem(it.long(0), it.long(1), colourAt(it, 2), runCatching { Source.valueOf(it.string(7)!!) }.getOrDefault(Source.EDITOR), it.string(8).orEmpty()) }

    fun deleteHistory(id: Long): Undo {
        sql.exec("UPDATE history SET deleted = 1 WHERE id = ?", id); bump()
        return Undo { sql.exec("UPDATE history SET deleted = 0 WHERE id = ?", id); bump() }
    }

    fun clearHistory(): Undo {
        val ids = sql.query("SELECT id FROM history WHERE deleted = 0") { it.long(0) }
        sql.exec("UPDATE history SET deleted = 1 WHERE deleted = 0"); bump()
        return Undo { sql.transaction { ids.forEach { sql.exec("UPDATE history SET deleted = 0 WHERE id = ?", it) } }; bump() }
    }

    // ---- gradients ----
    data class GradientRow(val id: Long, val name: String, val json: String, val modified: Long)

    fun gradients(): List<GradientRow> = sql.query("SELECT id, name, json, modified FROM gradient WHERE deleted = 0 ORDER BY modified DESC") { GradientRow(it.long(0), it.string(1).orEmpty(), it.string(2) ?: "{}", it.long(3)) }

    fun saveGradient(id: Long?, name: String, json: String): Long {
        val t = now()
        val out = if (id == null) sql.insert("INSERT INTO gradient(name, json, created, modified) VALUES(?, ?, ?, ?)", name.take(200), json, t, t)
        else { sql.exec("UPDATE gradient SET name = ?, json = ?, modified = ? WHERE id = ?", name.take(200), json, t, id); id }
        bump()
        return out
    }

    fun deleteGradient(id: Long): Undo {
        sql.exec("UPDATE gradient SET deleted = 1 WHERE id = ?", id); bump()
        return Undo { sql.exec("UPDATE gradient SET deleted = 0 WHERE id = ?", id); bump() }
    }

    // ---- reference libraries the person imports (paint charts, brand books) ----
    fun importLibrary(name: String, source: String, colours: List<Triple<String, String, Colour>>): Long = sql.transaction {
        val id = sql.insert("INSERT INTO library(name, source, imported) VALUES(?, ?, ?)", name.take(200), source.take(400), now())
        for ((n, code, c) in colours.take(50_000)) {
            val ok = c.oklab
            sql.exec("INSERT INTO library_colour(library_id, name, code, argb, ok_l, ok_a, ok_b) VALUES(?, ?, ?, ?, ?, ?, ?)", id, n.take(200), code.take(60), c.toArgb().toLong(), ok.c1, ok.c2, ok.c3)
        }
        id
    }.also { bump() }

    fun libraries(): List<Triple<Long, String, Int>> =
        sql.query("SELECT l.id, l.name, (SELECT COUNT(*) FROM library_colour c WHERE c.library_id = l.id) FROM library l ORDER BY l.name COLLATE NOCASE") { Triple(it.long(0), it.string(1).orEmpty(), it.int(2)) }

    fun deleteLibrary(id: Long) = sql.transaction {
        sql.exec("DELETE FROM library_colour WHERE library_id = ?", id)
        sql.exec("DELETE FROM library WHERE id = ?", id)
    }.also { bump() }

    /** The nearest colours to [c] in every imported library. */
    fun nearestReference(c: Colour, limit: Int = 5): List<ReferenceColour> {
        val ok = c.oklab
        return sql.query(
            "SELECT l.name, c.name, c.code, c.argb, (c.ok_l - ?) * (c.ok_l - ?) + (c.ok_a - ?) * (c.ok_a - ?) + (c.ok_b - ?) * (c.ok_b - ?) AS d " +
                "FROM library_colour c JOIN library l ON l.id = c.library_id ORDER BY d LIMIT ?",
            ok.c1, ok.c1, ok.c2, ok.c2, ok.c3, ok.c3, limit,
        ) { ReferenceColour(it.string(0).orEmpty(), it.string(1).orEmpty(), it.string(2).orEmpty(), Colour.fromArgb(it.long(3).toInt()), kotlin.math.sqrt(it.double(4)) * 100) }
    }

    // ---- session ----
    fun sessionGet(key: String): String? = sql.one("SELECT value FROM session WHERE key = ?", key) { it.string(0) }

    fun sessionPut(key: String, value: String) = sql.exec("INSERT OR REPLACE INTO session(key, value, ts) VALUES(?, ?, ?)", key, value, now())

    fun counts(): Triple<Int, Int, Int> = Triple(
        (sql.long("SELECT COUNT(*) FROM palette WHERE deleted = 0 AND kind != 'TRAY'") ?: 0).toInt(),
        (sql.long("SELECT COUNT(*) FROM swatch WHERE deleted = 0 AND palette_id IN (SELECT id FROM palette WHERE deleted = 0)") ?: 0).toInt(),
        (sql.long("SELECT COUNT(*) FROM history WHERE deleted = 0") ?: 0).toInt(),
    )
}

/**
 * [q] as index queries, one a word: its letters and digits in lower case (so none reads as an
 * operator) with a star, which matches the word and anything that starts with it.
 */
internal fun searchWords(q: String): List<String> = q.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(8).map { "$it*" }

private const val WORD_MATCH = " AND (id IN (SELECT docid FROM palette_fts WHERE palette_fts MATCH ?) OR id IN " +
    "(SELECT palette_id FROM swatch WHERE deleted = 0 AND id IN (SELECT docid FROM swatch_fts WHERE swatch_fts MATCH ?)))"
private const val LIKE_MATCH = " AND (name LIKE ? OR note LIKE ? OR id IN (SELECT palette_id FROM swatch WHERE deleted = 0 AND name LIKE ?))"

/** A colour as one line of text for the session table: space and coordinates, a powerless hue as "none". */
object ColourText {
    fun encode(c: Colour): String = listOf(c.space.id, c.c1, c.c2, c.c3, c.alpha).joinToString(";") { if (it is Double && it.isNaN()) "none" else it.toString() }

    fun decode(s: String): Colour? = runCatching {
        val p = s.split(';')
        require(p.size == 5)
        fun d(x: String) = if (x == "none") Double.NaN else x.toDouble()
        Colour(Space.of(p[0])!!, d(p[1]), d(p[2]), d(p[3]), d(p[4]))
    }.getOrNull()?.takeIf { it.isValid }
}
