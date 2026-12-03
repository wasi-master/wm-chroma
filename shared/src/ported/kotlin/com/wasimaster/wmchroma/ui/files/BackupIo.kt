// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/files/BackupIo.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.files

import com.wasimaster.wmchroma.engine.platform.nowMillis
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.formats.Backup
import com.wasimaster.wmchroma.formats.Json
import com.wasimaster.wmchroma.prefs.PrefStore

/** Moves the library between the store and a [Backup] file. */
object BackupIo {
    fun gather(store: ChromaStore, prefs: PrefStore): Backup.Data {
        val folders = store.folders().associate { it.id to it.name }
        val palettes = store.palettes().filter { it.kind != Kind.TRAY }.map { p ->
            Backup.Pal(p.name, p.kind.name, p.note, p.pinned, p.tags, p.extra, p.swatches.map { Backup.Sw(it.name, it.colour, it.locked, it.note) }, folders[p.folderId].orEmpty())
        }
        val tray = store.swatches(store.trayId).map { Backup.Sw(it.name, it.colour, it.locked, it.note) }
        val history = store.history(100_000).map { Backup.Hist(it.ts, it.colour, it.source.name, it.ref) }
        val gradients = store.gradients().map { Backup.Grad(it.name, it.json) }
        @Suppress("UNCHECKED_CAST")
        val settings = Json.parseOrNull(prefs.exportJson().toString()) as? Map<String, Any?>
        return Backup.Data(palettes, tray, history, gradients, settings)
    }

    fun write(store: ChromaStore, prefs: PrefStore): ByteArray = Backup.write(gather(store, prefs), nowMillis()).encodeToByteArray()

    /**
     * Adds a backup to what is here: palettes are added (never replacing one), the tray gains
     * the backup's colours, history and gradients are added, and settings are applied when
     * [withSettings]. Returns how many palettes were added.
     */
    fun restore(store: ChromaStore, prefs: PrefStore, d: Backup.Data, withSettings: Boolean): Int {
        for (p in d.palettes.asReversed()) {
            val kind = runCatching { Kind.valueOf(p.kind) }.getOrDefault(Kind.PALETTE).takeIf { it != Kind.TRAY } ?: Kind.PALETTE
            val id = store.createPalette(p.name, p.swatches.map { it.colour }, kind = kind, extra = p.extra, names = p.swatches.map { it.name })
            if (p.note.isNotBlank()) store.setNote(id, p.note)
            if (p.pinned) store.setPinned(id, true)
            if (p.tags.isNotEmpty()) store.setTags(id, p.tags)
            if (p.folder.isNotBlank()) store.setFolder(listOf(id), store.folderNamed(p.folder))
            val made = store.swatches(id)
            for ((s, b) in made.zip(p.swatches)) if (b.locked) store.setLocked(s.id, true)
        }
        if (d.tray.isNotEmpty()) store.addSwatches(store.trayId, d.tray.map { it.colour }, d.tray.map { it.name })
        // Each pick keeps its own time, and all go in at once rather than one change per pick.
        store.restoreHistory(
            d.history.asReversed().map { h -> HistoryItem(0, h.ts, h.colour, runCatching { Source.valueOf(h.source) }.getOrDefault(Source.IMPORT), h.ref) },
            100_000,
        )
        for (g in d.gradients) store.saveGradient(null, g.name, g.json)
        if (withSettings && d.settings != null) runCatching { prefs.importJson(Json.write(d.settings, 0)) }
        return d.palettes.size
    }
}
